package com.pickledgames.stardewvalleyguide.today

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * A data source of fixed values (iOS `StubTodayDataSource`). Calendar days and locations are looked up by date (and
 * time), as the real calendar engine and schedule resolver answer them, so the aggregator's own rules are what the
 * tests see.
 */
private class FakeTodayDataSource : TodayDataSource {
    var island = false
    var villagerRows: List<TodayVillager> = emptyList()
    var giftable: Set<String> = emptySet()
    var calendarDays: MutableMap<FarmDate, TodayCalendarDay> = mutableMapOf()
    var cartCount = 0

    /** villager → [(time, place)] for every day, ascending. */
    var schedules: List<Triple<String, String, List<Pair<Int, String>>>> = emptyList()
    var bundleItems: List<TodayBundleItemSource> = emptyList()
    var harvestsByDay: MutableMap<FarmDate, List<TodayHarvest>> = mutableMapOf()
    var orders: List<Triple<String, String, Int>> = emptyList()
    var todoRows: List<TodayTodo> = emptyList()

    /** What the host gives for a Pro user with a goal (the Pro check is the host's). */
    var goalRows: List<TodayGoalItem> = emptyList()
    val locationTimes = mutableListOf<Int>()

    override suspend fun gingerIslandUnlocked() = island
    override suspend fun villagers() = villagerRows
    override suspend fun canGift(villagerId: String, day: FarmDate) = villagerId in giftable
    override suspend fun calendar(day: FarmDate) = calendarDays[day] ?: TodayCalendarDay.EMPTY
    override suspend fun stillNeededCartItemCount() = cartCount
    override suspend fun villagerLocations(day: FarmDate, time: Int): List<TodayVillagerLocation> {
        locationTimes += time
        return schedules.map { (id, name, entries) ->
            TodayVillagerLocation(id, name, location = entries.lastOrNull { it.first <= time }?.second)
        }
    }
    override suspend fun openBundleItems() = bundleItems
    override suspend fun harvests(day: FarmDate) = harvestsByDay[day].orEmpty()
    override suspend fun activeSpecialOrders(day: FarmDate) =
            orders.map { (id, name, due) -> TodaySpecialOrder(id, name, dueDay = due, daysLeft = due - day.absoluteDay) }
    override suspend fun todos(day: FarmDate) = todoRows
    override suspend fun goalItems(day: FarmDate) = goalRows
}

private fun calendarDay(
        festivals: List<TodayFestival> = emptyList(),
        shopClosures: List<String> = emptyList(),
        travelingCart: Boolean = false,
        queenOfSauce: List<TodayQueenOfSauce> = emptyList(),
        booksellerMayVisit: Boolean = false,
) = TodayCalendarDay(festivals, shopClosures, travelingCart, queenOfSauce, booksellerMayVisit)

/**
 * A 1:1 port of iOS `TodayAggregatorTests.swift` at `034ccf35` (lines 72-283): the 16 cases, by name, over a fake
 * data source. Game facts are cited where a test states one.
 */
class TodayAggregatorTest {

    private lateinit var source: FakeTodayDataSource

    @Before
    fun setUp() {
        source = FakeTodayDataSource()
    }

    private fun snapshot(season: Season, day: Int, year: Int = 1, time: Int = 900): TodaySnapshot = runBlocking {
        TodayAggregator(source).snapshot(FarmDate(day = day, season = season, year = year), time)
    }

    private fun date(season: Season, day: Int, year: Int = 1) = FarmDate(day = day, season = season, year = year)

    private val melon = TodayItemRef(id = "(O)254", name = "Melon")
    private val parsnip = TodayItemRef(id = "(O)24", name = "Parsnip")

    private val goalItem = TodayGoalItem(
            goalKind = "communityCenter", goalTitle = "Community Center", id = "Spring Crops Bundle|Parsnip",
            title = "Parsnip", group = "Spring Crops Bundle", item = TodayItemRef(id = "(O)24", name = "Parsnip")
    )

    @Test
    fun sliderTimesAre121StepsFrom600To2600() {
        assertEquals(121, TodayAggregator.sliderTimes.size)
        assertEquals(600, TodayAggregator.sliderTimes.first())
        assertEquals(2600, TodayAggregator.sliderTimes.last())
    }

    // Birthdays

    /**
     * Kent's birthday is Spring 4 (Villagers.json row `Kent`); he is away in Year 1 and home from Spring 1, Year 2
     * (`FriendshipRules.KENT_RETURNS_ON_DAY` = 112).
     */
    @Test
    fun testKentsBirthdayIsListedInYear2AndNotInYear1() {
        source.villagerRows = listOf(TodayVillager("Kent", "Kent", Birthday("spring", 4), emptyList()))
        source.giftable = setOf("Kent")
        val year2 = snapshot(Season.SPRING, 4, year = 2)
        assertEquals(listOf("Kent"), year2.birthdays.map { it.name })
        assertTrue(year2.birthdays.first().canGiftToday)

        val year1 = snapshot(Season.SPRING, 4, year = 1)
        assertEquals("Kent is away in Year 1", emptyList<TodayBirthday>(), year1.birthdays)
        assertEquals("the section stays for the \"No birthdays today.\" line", TodaySectionKind.BIRTHDAYS, year1.kinds.first())
        assertEquals("not his birthday", emptyList<TodayBirthday>(), snapshot(Season.SPRING, 5, year = 2).birthdays)
    }

    /** Leo (Villagers.json row `Leo`, birthday summer 26) is around only once Ginger Island is unlocked. */
    @Test
    fun testLeoNeedsGingerIsland() {
        source.villagerRows = listOf(TodayVillager("Leo", "Leo", Birthday("summer", 26), emptyList()))
        assertEquals(emptyList<TodayBirthday>(), snapshot(Season.SUMMER, 26, year = 2).birthdays)
        source.island = true
        assertEquals(listOf("Leo"), snapshot(Season.SUMMER, 26, year = 2).birthdays.map { it.name })
    }

    @Test
    fun testLovedGiftsObtainableThisSeasonComeFirstAndGiftAvailabilityIsCarried() {
        source.villagerRows = listOf(TodayVillager(
                "Abigail", "Abigail", Birthday("fall", 13),
                listOf(TodayVillager.Gift(melon, setOf(Season.SUMMER)), TodayVillager.Gift(parsnip, setOf(Season.FALL, Season.SPRING)))
        ))
        val birthday = snapshot(Season.FALL, 13).birthdays.first()
        assertEquals(listOf("Parsnip", "Melon"), birthday.lovedGifts.map { it.item.name })
        assertEquals(listOf(true, false), birthday.lovedGifts.map { it.inSeason })
        assertFalse("gifted already: the source says no", birthday.canGiftToday)
    }

    // Calendar-backed sections

    /**
     * The calendar's rows decide; the aggregator applies no weekday rule. Rows as the calendar engine gives them: Egg
     * Festival Spring 13; the cart Friday/Sunday (Spring 5 is a Friday, Spring 6 a Saturday); the Queen of Sauce's
     * first airing Spring 7, Year 1 and no rerun before it, a rerun on Wednesday Spring 10.
     */
    @Test
    fun testCalendarSectionsFollowTheCalendarsRows() {
        source.calendarDays = mutableMapOf(
                date(Season.SPRING, 13) to calendarDay(
                        festivals = listOf(TodayFestival("egg-festival", "Egg Festival")),
                        shopClosures = listOf("Pierre's General Store")
                ),
                date(Season.SPRING, 5) to calendarDay(travelingCart = true),
                date(Season.SPRING, 7) to calendarDay(
                        travelingCart = true,
                        queenOfSauce = listOf(TodayQueenOfSauce(TodayItemRef("(O)196", "Salad"), isRerun = false))
                ),
                date(Season.SPRING, 10) to calendarDay(
                        queenOfSauce = listOf(TodayQueenOfSauce(null, isRerun = true)), booksellerMayVisit = true
                ),
        )
        source.cartCount = 3

        val egg = snapshot(Season.SPRING, 13)
        assertEquals(listOf("Egg Festival"), egg.festivals.map { it.name })
        assertEquals(listOf("Pierre's General Store"), egg.shopClosures)

        assertEquals(TodayCart(stillNeededItemCount = 3), snapshot(Season.SPRING, 5).travelingCart)
        assertNull("Saturday: no cart row", snapshot(Season.SPRING, 6).travelingCart)
        assertEquals("may be in stock", TodayCart.STOCK_LABEL)

        assertEquals(
                listOf(TodayQueenOfSauce(TodayItemRef("(O)196", "Salad"), isRerun = false)),
                snapshot(Season.SPRING, 7).queenOfSauce
        )
        assertEquals("no rerun before the first Year-1 airing", emptyList<TodayQueenOfSauce>(), snapshot(Season.SPRING, 3).queenOfSauce)
        assertEquals(listOf(TodayQueenOfSauce(null, isRerun = true)), snapshot(Season.SPRING, 10).queenOfSauce)
        assertTrue(snapshot(Season.SPRING, 10).booksellerMayVisit)
        assertEquals("may visit", TodaySection.BOOKSELLER_LABEL)
        assertFalse(snapshot(Season.SPRING, 7).booksellerMayVisit)
    }

    // Where is everyone

    @Test
    fun testLocationsFollowTheGameTimeAndAVillagerNotOutYetIsKept() {
        source.schedules = listOf(
                Triple("Pierre", "Pierre", listOf(800 to "Pierre's General Store", 1700 to "Saloon")),
                Triple("Linus", "Linus", listOf(600 to "Tent")),
        )
        val morning = assertNotNull(snapshot(Season.SPRING, 10, time = 900).locations)
        val evening = assertNotNull(snapshot(Season.SPRING, 10, time = 1800).locations)
        assertEquals(900, morning.time)
        assertEquals("Pierre's General Store", morning.villagers.first().locationText)
        assertEquals("Saloon", evening.villagers.first().locationText)
        assertNotEquals(morning.villagers.first().location, evening.villagers.first().location)

        val early = assertNotNull(snapshot(Season.SPRING, 10, time = 700).locations)
        assertEquals("never dropped", listOf("Pierre", "Linus"), early.villagers.map { it.name })
        assertNull(early.villagers[0].location)
        assertEquals("Not out yet", early.villagers[0].locationText)
        assertEquals("Sunny-day schedule", TodayLocations.SCHEDULE_LABEL)
    }

    @Test
    fun testTheGameTimeIsClampedAndSnappedToTenMinutes() {
        assertEquals(600, TodayAggregator.gameTime(300))
        assertEquals(2_600, TodayAggregator.gameTime(2_750))
        assertEquals(1_340, TodayAggregator.gameTime(1_347))
        assertEquals(1_050, TodayAggregator.gameTime(1_075))
        source.schedules = listOf(Triple("Pierre", "Pierre", listOf(800 to "Pierre's General Store")))
        assertEquals(2_600, snapshot(Season.SPRING, 1, time = 2_900).time)
        assertEquals("the source is asked at the clamped time", listOf(2_600), source.locationTimes)
    }

    // Bundle items

    @Test
    fun testASummerOnlyItemIsListedInSummerAndAnItemWithNoSourceNever() {
        source.bundleItems = listOf(
                TodayBundleItemSource(melon, "Summer Crops Bundle", setOf(Season.SUMMER)),
                TodayBundleItemSource(TodayItemRef("(O)766", "Slime"), "Adventurer's Bundle", emptySet()),
        )
        assertEquals(emptyList<TodayBundleItem>(), snapshot(Season.SPRING, 10).bundleItems)
        assertFalse(snapshot(Season.SPRING, 10).kinds.contains(TodaySectionKind.BUNDLE_ITEMS))
        assertEquals(listOf("Melon"), snapshot(Season.SUMMER, 10).bundleItems.map { it.item.name })
        assertEquals("Summer Crops Bundle", snapshot(Season.SUMMER, 10).bundleItems.first().bundleName)
    }

    // Crops ready

    @Test
    fun testHarvestsAreTheSourcesForTheDay() {
        val row = TodayHarvest(plantingId = "p1", crop = parsnip, quantity = 10)
        source.harvestsByDay = mutableMapOf(date(Season.SPRING, 12) to listOf(row), date(Season.SPRING, 13) to listOf(row))
        assertEquals(emptyList<TodayHarvest>(), snapshot(Season.SPRING, 11).cropsReady)
        assertEquals(listOf(row), snapshot(Season.SPRING, 12).cropsReady)
        assertEquals(listOf(row), snapshot(Season.SPRING, 13).cropsReady)
    }

    // Special orders

    @Test
    fun testAnOrderUnderWayCountsDownAndAnExpiredOneIsGone() {
        val due = date(Season.SPRING, 15).absoluteDay
        source.orders = listOf(Triple("Pierre", "Crop Order", due))
        assertEquals(listOf(5), snapshot(Season.SPRING, 10).specialOrders.map { it.daysLeft })
        assertEquals(listOf(1), snapshot(Season.SPRING, 14).specialOrders.map { it.daysLeft })
        assertEquals("0 days left: expired", emptyList<TodaySpecialOrder>(), snapshot(Season.SPRING, 15).specialOrders)
    }

    // To-dos

    @Test
    fun testOverdueAndDueTodayToDosAppearOverdueFirst() {
        source.todoRows = listOf(
                TodayTodo("a", "Water crops", isOverdue = false, isDueToday = true, linkedItem = null),
                TodayTodo("b", "Someday", isOverdue = false, isDueToday = false, linkedItem = null),
                TodayTodo("c", "Ship parsnips", isOverdue = true, isDueToday = false, linkedItem = parsnip),
        )
        assertEquals(listOf("Ship parsnips", "Water crops"), snapshot(Season.SPRING, 4).todos.map { it.title })
    }

    // Farm context, empty sections, tomorrow

    /** Only the farm's season changes; the snapshot follows it (the date is the farm's, not the device's). */
    @Test
    fun testChangingOnlyTheSeasonChangesTheSnapshot() {
        source.bundleItems = listOf(TodayBundleItemSource(melon, "Summer Crops Bundle", setOf(Season.SUMMER)))
        assertNotEquals(snapshot(Season.SPRING, 10), snapshot(Season.SUMMER, 10))
        assertEquals(Season.SUMMER, snapshot(Season.SUMMER, 10).date.season)
    }

    @Test
    fun testAnEmptySourceGivesOnlyTheBirthdaysSection() {
        val empty = snapshot(Season.SPRING, 1)
        assertEquals(listOf(TodaySectionKind.BIRTHDAYS), empty.kinds)
        assertEquals(emptyList<TodayBirthday>(), empty.birthdays)
    }

    @Test
    fun testSectionsKeepTheTablesOrder() {
        source.villagerRows = listOf(TodayVillager("Kent", "Kent", Birthday("spring", 4), emptyList()))
        source.calendarDays[date(Season.SPRING, 4, year = 2)] = calendarDay(
                festivals = listOf(TodayFestival("f", "F")), shopClosures = listOf("S"), travelingCart = true,
                queenOfSauce = listOf(TodayQueenOfSauce(null, isRerun = true)), booksellerMayVisit = true
        )
        source.schedules = listOf(Triple("Pierre", "Pierre", listOf(600 to "Shop")))
        source.bundleItems = listOf(TodayBundleItemSource(parsnip, "Spring Crops Bundle", setOf(Season.SPRING)))
        source.harvestsByDay[date(Season.SPRING, 4, year = 2)] = listOf(TodayHarvest("p", parsnip, quantity = null))
        source.orders = listOf(Triple("o", "Order", date(Season.SPRING, 10, year = 2).absoluteDay))
        source.todoRows = listOf(TodayTodo("t", "T", isOverdue = true, isDueToday = false, linkedItem = null))
        source.goalRows = listOf(goalItem)
        assertEquals(TodaySectionKind.entries, snapshot(Season.SPRING, 4, year = 2).kinds)
    }

    // Goal: today

    /** The host's goal items are the last section, as given; none (not Pro, or no goal: the host's call) leaves it out. */
    @Test
    fun testGoalItemsAreTheLastSectionAndAbsentWhenNone() {
        assertFalse(snapshot(Season.SPRING, 1).kinds.contains(TodaySectionKind.GOALS))
        source.goalRows = listOf(goalItem)
        source.todoRows = listOf(TodayTodo("t", "T", isOverdue = true, isDueToday = false, linkedItem = null))
        val shown = snapshot(Season.SPRING, 1)
        assertEquals(listOf(TodaySectionKind.BIRTHDAYS, TodaySectionKind.TODOS, TodaySectionKind.GOALS), shown.kinds)
        assertEquals(listOf(goalItem), shown.goalItems)
        assertEquals("Community Center · Spring Crops Bundle", goalItem.subtitle)
        // iOS also asserts `TodayText.title(.goals) == "Goal: today"`; `TodayText.swift` is the screen's copy, not this
        // ticket's files (the view model, ASV-126).
    }

    /** The pure path (built off the main thread) agrees with the data source path. */
    @Test
    fun testGoalItemsSurviveTheOffMainBuild() {
        source.goalRows = listOf(goalItem)
        val day = date(Season.SPRING, 1)
        val inputs = runBlocking { TodayAggregator(source).inputs(day, listOf(900)) }
        assertEquals(listOf(goalItem), inputs.goalItems)
        assertEquals(listOf(goalItem), TodayAggregator.snapshot(inputs, day, 900).goalItems)
    }

    @Test
    fun testTomorrowIsTheNextFarmDayAcrossASeasonEnd() = runBlocking {
        val aggregator = TodayAggregator(source)
        val tomorrow = aggregator.snapshotForTomorrow(date(Season.SPRING, 28), 900)
        assertEquals(date(Season.SUMMER, 1), tomorrow.date)
        assertEquals(date(Season.SPRING, 1, year = 2), aggregator.snapshotForTomorrow(date(Season.WINTER, 28), 900).date)
    }

    private fun <T> assertNotNull(value: T?): T {
        org.junit.Assert.assertNotNull(value)
        return value!!
    }
}
