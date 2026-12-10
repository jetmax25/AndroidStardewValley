package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry.Birthday
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry.Bookseller
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry.Festival
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry.KrobusSpecial
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry.NightMarket
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry.QueenOfSauce
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry.ShopClosure
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry.TravelingCart
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.advancedOneDay
import com.pickledgames.stardewvalleyguide.guidedata.BooksellerVisitRow
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.QueenOfSauceRow
import com.pickledgames.stardewvalleyguide.guidedata.QueenOfSauceRulesRow
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopClosureRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopExtraClosure
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.pickledgames.stardewvalleyguide.guidedata.Birthday as BirthdayRow

/**
 * ASV-122: ports iOS `CalendarEngineTests.swift` (fixture rows, `Fixtures.swift`) and `CalendarRealDataTests.swift`
 * at `034ccf35`, plus the ticket's real-table cases (expected values read from the pinned tables with the iOS rule).
 * ASV-501 adds iOS `CalendarScheduleTests.swift` (against the engine) and `CalendarRealDataTests.testTheTablesLoaded`.
 */
class CalendarEngineTest {

    // Fixtures (iOS `Fixtures.swift`)

    /** Also read by [CalendarFiltersTest] (ASV-501). */
    internal object Fixtures {
        const val SPRING_FOUR_BIRTHDAY = "Vera"
        const val RECIPE_YEAR_1 = "(O)1001"
        const val RECIPE_YEAR_2 = "(O)2002"
        const val RECIPE_LATER = "(O)1003"

        fun villager(name: String, season: String?, day: Int?) = VillagerRow(
            id = name, name = name, birthday = day?.let { BirthdayRow(season, it) },
            marriageable = false, giftable = true, events = emptyList(),
        )

        val villagers = listOf(
            villager(SPRING_FOUR_BIRTHDAY, "spring", 4),
            villager("Otto", "fall", 4),
            villager("Nobody", null, null),
        )

        fun festival(id: String, season: String, days: List<Int>, shopsClosed: Boolean, order: Int) = FestivalRow(
            id = id, name = id, season = season, days = days, startTime = "09:00", endTime = "14:00",
            location = "Town", summary = "", shopsClosed = shopsClosed, inGameOrder = order,
            minigameTips = emptyList(), bringList = emptyList(), shopStock = emptyList(),
        )

        // Listed out of order: the engine sorts by inGameOrder.
        val festivals = listOf(
            festival("open-fest", "summer", listOf(20, 21), shopsClosed = false, order = 3),
            festival("shut-fest", "spring", listOf(13), shopsClosed = true, order = 1),
            festival("late-spring", "spring", listOf(24), shopsClosed = true, order = 2),
            festival("winter-fest", "winter", listOf(25), shopsClosed = true, order = 4),
        )

        val airings = listOf(
            QueenOfSauceRow("qos-y1-spring-7", 1, "spring", 7, RECIPE_YEAR_1),
            QueenOfSauceRow("qos-y1-spring-14", 1, "spring", 14, RECIPE_LATER),
            QueenOfSauceRow("qos-y2-spring-7", 2, "spring", 7, RECIPE_YEAR_2),
        )

        val rules = QueenOfSauceRulesRow("queenOfSauce", "wednesday", rerunIsRandom = true, scheduleYears = 2, note = "")

        val bookseller = listOf(BooksellerVisitRow("spring", "spring", listOf(11, 12), 2, true))

        val cart = RecurringEventRow("traveling-cart", "travelingCart", listOf("friday", "sunday"), null, emptyList(), null, "")
        val recurring = listOf(
            cart,
            RecurringEventRow("krobus-special", "krobusSpecial", listOf("friday"), null, emptyList(), "(O)645", ""),
            RecurringEventRow("night-market", "nightMarket", emptyList(), "winter", listOf(15, 16, 17), null, ""),
            RecurringEventRow("other-thing", "other", listOf("monday"), null, emptyList(), null, ""),
        )

        val shops = listOf(
            ShopClosureRow("tuesday-shop", "Tuesday Shop", listOf("tuesday"), true, emptyList(), null),
            ShopClosureRow(
                "festival-shop", "Festival Shop", emptyList(), true,
                listOf(ShopExtraClosure("spring", 13, "check-up")), null,
            ),
            ShopClosureRow(
                "open-shop", "Open Shop", emptyList(), false,
                listOf(ShopExtraClosure("summer", 3, "check-up")), null,
            ),
        )

        fun engine(
            recurring: List<RecurringEventRow> = Fixtures.recurring,
            rules: QueenOfSauceRulesRow? = Fixtures.rules,
            airings: List<QueenOfSauceRow> = Fixtures.airings,
        ) = CalendarEngine(villagers, festivals, airings, rules, bookseller, recurring, shops)
    }

    private fun context(season: Season, day: Int, year: Int = 1) =
        FarmContext.NEW_FARM_DEFAULT.copy(season = season, day = day, year = year)

    private val engine = Fixtures.engine()

    private fun days(season: Season, entry: CalendarEntry, year: Int = 1, engine: CalendarEngine = this.engine) =
        engine.month(season, year).filter { entry in it.entries }.map { it.day }

    private val rerun = QueenOfSauce(recipeItemId = null, isRerun = true)

    // iOS CalendarEngineTests: weekdays, cart, birthday

    @Test
    fun monthHas28DaysFromMondayToSunday() {
        for (season in Season.entries) {
            val month = engine.month(season, 1)
            assertEquals((1..28).toList(), month.map { it.day })
            assertEquals(FarmWeekday.MONDAY, month.first().weekday)
            assertEquals(FarmWeekday.SUNDAY, month.last().weekday)
            assertTrue(month.all { it.season == season && it.year == 1 })
        }
    }

    @Test
    fun weekdayIsFarmDates() {
        for (day in engine.month(Season.FALL, 3)) {
            assertEquals(FarmDate(day = day.day, season = Season.FALL, year = 3).weekday, day.weekday)
        }
    }

    @Test
    fun everyFridayAndSundayCarriesTheTravelingCart() {
        for (season in Season.entries) {
            assertEquals("$season", listOf(5, 7, 12, 14, 19, 21, 26, 28), days(season, TravelingCart))
        }
        assertEquals(listOf(5, 12, 19, 26), days(Season.SPRING, KrobusSpecial))
    }

    @Test
    fun theCartFollowsItsRecurringEventsRow() {
        val moved = Fixtures.cart.copy(weekdays = listOf("monday"))
        val engine = Fixtures.engine(recurring = listOf(moved))
        assertEquals(listOf(1, 8, 15, 22), days(Season.SUMMER, TravelingCart, engine = engine))
        assertEquals(emptyList<Int>(), days(Season.SUMMER, KrobusSpecial, engine = engine))
        val none = Fixtures.engine(recurring = emptyList())
        assertTrue(none.month(Season.SUMMER, 1).all { it.entriesOf(CalendarEntryKind.TRAVELING_CART).isEmpty() })
    }

    @Test
    fun aSpringFourBirthdayAppearsOnSpringFourOnly() {
        val birthday = Birthday(Fixtures.SPRING_FOUR_BIRTHDAY)
        for (season in Season.entries) {
            val expected = if (season == Season.SPRING) listOf(4) else emptyList()
            assertEquals("$season", expected, days(season, birthday))
            assertEquals("$season y2", expected, days(season, birthday, year = 2))
        }
        assertEquals(listOf(Birthday("Otto")), engine.day(Season.FALL, 4, 1).entriesOf(CalendarEntryKind.BIRTHDAY))
    }

    // Shop closures

    @Test
    fun aShopsClosedFestivalClosesTheShopsThatCloseForFestivals() {
        val festivalDay = engine.day(Season.SPRING, 13, 1) // a Saturday
        assertEquals(listOf(Festival("shut-fest")), festivalDay.entriesOf(CalendarEntryKind.FESTIVAL))
        assertEquals(
            "Festival Shop is also on an extra closure that day: still one entry",
            listOf(ShopClosure("Tuesday Shop"), ShopClosure("Festival Shop")),
            festivalDay.entriesOf(CalendarEntryKind.SHOP_CLOSURE),
        )
        val openFestival = engine.day(Season.SUMMER, 20, 1)
        assertEquals(listOf(Festival("open-fest")), openFestival.entriesOf(CalendarEntryKind.FESTIVAL))
        assertEquals(emptyList<CalendarEntry>(), openFestival.entriesOf(CalendarEntryKind.SHOP_CLOSURE))
        assertEquals(listOf(25), days(Season.WINTER, ShopClosure("Festival Shop")))
    }

    @Test
    fun aWeekdayClosureAppearsOnEveryMatchingWeekday() {
        for (season in Season.entries) {
            val expected = when (season) {
                Season.SPRING -> listOf(2, 9, 13, 16, 23, 24)
                Season.WINTER -> listOf(2, 9, 16, 23, 25)
                else -> listOf(2, 9, 16, 23)
            }
            assertEquals("$season", expected, days(season, ShopClosure("Tuesday Shop")))
        }
        assertEquals(listOf(3), days(Season.SUMMER, ShopClosure("Open Shop")))
        assertEquals(emptyList<Int>(), days(Season.SPRING, ShopClosure("Open Shop")))
    }

    // Queen of Sauce

    @Test
    fun queenOfSauceRowsDifferBetweenYearOneAndYearTwo() {
        fun airing(year: Int) = engine.day(Season.SPRING, 7, year).entriesOf(CalendarEntryKind.QUEEN_OF_SAUCE)
        assertEquals(listOf(QueenOfSauce(Fixtures.RECIPE_YEAR_1, false)), airing(1))
        assertEquals(listOf(QueenOfSauce(Fixtures.RECIPE_YEAR_2, false)), airing(2))
        assertEquals("the 2-year schedule starts over", airing(1), airing(3))
        assertEquals(airing(2), airing(4))
        assertEquals(
            "year 2 has no Spring 14 row in the fixture",
            emptyList<CalendarEntry>(), engine.day(Season.SPRING, 14, 2).entriesOf(CalendarEntryKind.QUEEN_OF_SAUCE),
        )
    }

    @Test
    fun reruns() {
        assertEquals("no rerun before the first airing (Spring 7)", listOf(10, 17, 24), days(Season.SPRING, rerun))
        assertEquals(listOf(3, 10, 17, 24), days(Season.SPRING, rerun, year = 2))
        assertEquals(listOf(3, 10, 17, 24), days(Season.WINTER, rerun))
        assertEquals(emptyList<Int>(), days(Season.SPRING, rerun, engine = Fixtures.engine(rules = null)))
        val thursday = Fixtures.rules.copy(rerunWeekday = "thursday")
        assertEquals(listOf(4, 11, 18, 25), days(Season.SUMMER, rerun, engine = Fixtures.engine(rules = thursday)))
    }

    @Test
    fun noRerunsWithoutAnyAiringEvenInYearTwoOrLater() {
        val bare = Fixtures.engine(airings = emptyList())
        for (year in 1..3) {
            assertEquals("year $year: rules but no airings", emptyList<Int>(), days(Season.SPRING, rerun, year, bare))
        }
    }

    // Other kinds

    @Test
    fun booksellerAndNightMarketDaysComeFromTheirRows() {
        assertEquals(listOf(11, 12), days(Season.SPRING, Bookseller))
        assertEquals(listOf(11, 12), days(Season.SPRING, Bookseller, year = 5))
        assertEquals(emptyList<Int>(), days(Season.SUMMER, Bookseller))
        assertEquals(listOf(15, 16, 17), days(Season.WINTER, NightMarket))
        assertEquals(emptyList<Int>(), days(Season.FALL, NightMarket))
    }

    @Test
    fun otherRecurringEventsAreNotShown() {
        assertEquals(emptyList<CalendarEntry>(), engine.day(Season.SPRING, 1, 1).entries)
    }

    @Test
    fun entriesAreOrderedByKind() {
        assertEquals(listOf(Bookseller, TravelingCart, KrobusSpecial), engine.day(Season.SPRING, 12, 1).entries)
        for (day in engine.month(Season.SPRING, 1)) {
            val indices = day.entries.map { it.kind.ordinal }
            assertEquals("Spring ${day.day}", indices.sorted(), indices)
        }
    }

    @Test
    fun rowsWithAnUnknownSeasonOrWeekdayAreDropped() {
        val engine = CalendarEngine(
            villagers = listOf(Fixtures.villager("Odd", "monsoon", 4)),
            festivals = listOf(Fixtures.festival("odd-fest", "monsoon", listOf(4), shopsClosed = true, order = 1)),
            airings = emptyList(),
            rules = Fixtures.rules.copy(rerunWeekday = "someday"),
            bookseller = emptyList(),
            recurring = listOf(Fixtures.cart.copy(weekdays = listOf("friday", "someday"))),
            closures = listOf(ShopClosureRow("odd", "Odd Shop", listOf("monday", "someday"), true, emptyList(), null)),
        )
        assertTrue(Season.entries.all { s -> engine.month(s, 1).all { it.entries.isEmpty() } })
    }

    // next / days(after)

    @Test
    fun nextFestivalOnWinter28IsTheFirstSpringFestivalOfTheNextYear() {
        val next = engine.next(CalendarEntryKind.FESTIVAL, context(Season.WINTER, 28))!!
        assertEquals(Triple(Season.SPRING, 13, 2), Triple(next.season, next.day, next.year))
        assertEquals(listOf(Festival("shut-fest")), next.entriesOf(CalendarEntryKind.FESTIVAL))
    }

    @Test
    fun nextLooksAfterTodayAndAcrossSeasons() {
        val fromFestival = engine.next(CalendarEntryKind.FESTIVAL, context(Season.SPRING, 13))!!
        assertEquals(Season.SPRING to 24, fromFestival.season to fromFestival.day)
        val market = engine.next(CalendarEntryKind.NIGHT_MARKET, context(Season.WINTER, 17))!!
        assertEquals(Triple(Season.WINTER, 15, 2), Triple(market.season, market.day, market.year))
        assertNull(Fixtures.engine(recurring = emptyList()).next(CalendarEntryKind.NIGHT_MARKET, context(Season.SPRING, 1)))
    }

    @Test
    fun daysAfterCrossesTheYear() {
        val days = engine.days(after = context(Season.WINTER, 26), count = 4)
        assertEquals(
            listOf("winter 27 y1", "winter 28 y1", "spring 1 y2", "spring 2 y2"),
            days.map { "${it.season.raw} ${it.day} y${it.year}" },
        )
    }

    @Test
    fun daysAndNextClampSpring29ToSpring28() {
        val spring29 = context(Season.SPRING, 29)
        assertEquals(
            listOf("summer 1 y1", "summer 2 y1"),
            engine.days(after = spring29, count = 2).map { "${it.season.raw} ${it.day} y${it.year}" },
        )
        val next = engine.next(CalendarEntryKind.FESTIVAL, spring29)!!
        assertEquals(Triple(Season.SUMMER, 20, 1), Triple(next.season, next.day, next.year))
    }

    @Test
    fun daysAndNextClampDayZeroToDayOne() {
        val day0 = context(Season.SPRING, 0)
        assertEquals(
            listOf("spring 2 y1", "spring 3 y1"),
            engine.days(after = day0, count = 2).map { "${it.season.raw} ${it.day} y${it.year}" },
        )
        // Day 0 is Spring 1 (a Monday), so a Monday cart's next day is Spring 8, not Spring 1 itself.
        val mondayCart = Fixtures.engine(recurring = listOf(Fixtures.cart.copy(weekdays = listOf("monday"))))
        val next = mondayCart.next(CalendarEntryKind.TRAVELING_CART, day0)!!
        assertEquals(Triple(Season.SPRING, 8, 1), Triple(next.season, next.day, next.year))
    }

    // ASV-501: iOS CalendarScheduleTests, against the engine. iOS's fake farm advances its `FarmContext` with
    // `advancedOneDay()`; `CalendarSchedule.today` is `day(for:filters:)`, `upcoming(days:)` is `days(after:count:filters:)`
    // and `next(kind:)` is `next(kind:after:)`, each read from the farm's current context.

    private fun label(day: CalendarDay) = "${day.season.raw} ${day.day} y${day.year}"

    @Test
    fun upcomingFollowsADayAdvance() {
        var farm = context(Season.SPRING, 10)
        assertEquals("spring 10 y1", label(engine.day(farm)))
        val before = engine.days(after = farm, count = 7)
        assertEquals((11..17).map { "spring $it y1" }, before.map(::label))

        farm = farm.advancedOneDay()
        assertEquals("spring 11 y1", label(engine.day(farm)))
        assertEquals(before[0], engine.day(farm))
        val after = engine.days(after = farm, count = 7)
        assertEquals((12..18).map { "spring $it y1" }, after.map(::label))
        assertEquals(before.drop(1), after.take(6))
        assertTrue("Spring 13 is now 2 days out", Festival("shut-fest") in after[1].entries)
    }

    @Test
    fun upcomingCrossesIntoTheNextYearAfterAdvancing() {
        val farm = context(Season.WINTER, 27, year = 1).advancedOneDay()
        assertEquals(listOf("spring 1 y2", "spring 2 y2"), engine.days(after = farm, count = 2).map(::label))
        assertEquals(7, engine.days(after = farm, count = 7).size)
    }

    @Test
    fun nextFestivalFromWinter28ThroughTheFarm() {
        val farm = context(Season.WINTER, 27, year = 3).advancedOneDay()
        assertEquals("winter 28 y3", label(engine.day(farm)))
        val next = engine.next(CalendarEntryKind.FESTIVAL, after = farm)
        assertNotNull(next)
        assertEquals("spring 13 y4", label(next!!))
    }

    @Test
    fun filtersApplyToTodayAndUpcomingButNotNext() {
        val farm = context(Season.SPRING, 11)
        val filters = CalendarFilters().withEnabled(CalendarEntryKind.FESTIVAL, false)
        assertEquals(emptyList<CalendarEntry>(), engine.days(farm, 3, filters)[1].entriesOf(CalendarEntryKind.FESTIVAL))
        val next = engine.next(CalendarEntryKind.FESTIVAL, after = farm)
        assertEquals("spring 13 y1", label(next!!))
        assertEquals(
            "next ignores filters: the day keeps its entries",
            listOf(Festival("shut-fest")), next.entriesOf(CalendarEntryKind.FESTIVAL),
        )
        assertEquals("next keeps every kind of the day, not only its own", engine.day(context(Season.SPRING, 13)), next)
        assertEquals(
            listOf(Festival("shut-fest")),
            engine.days(farm, 3, CalendarFilters())[1].entriesOf(CalendarEntryKind.FESTIVAL),
        )
        // "Today": the same filters on the festival's own day (iOS `CalendarSchedule.today` is `day(for:filters:)`).
        val festivalDay = context(Season.SPRING, 13)
        assertEquals(emptyList<CalendarEntry>(), engine.day(festivalDay, filters).entriesOf(CalendarEntryKind.FESTIVAL))
        assertEquals(listOf(Festival("shut-fest")), engine.day(festivalDay).entriesOf(CalendarEntryKind.FESTIVAL))
    }

    // Real tables (iOS CalendarRealDataTests + the ticket's cases)

    private val real: CalendarEngine by lazy { runBlocking { CalendarEngine.from(GuideDataTestFiles.guideData()) } }

    private fun realDays(season: Season, entry: CalendarEntry, year: Int = 1) = days(season, entry, year, real)

    /** ASV-501: iOS `CalendarRealDataTests.testTheTablesLoaded`. */
    @Test
    fun theTablesLoaded() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val tables = CalendarTables(guideData)
        assertFalse(guideData.villagers().rows.isEmpty())
        assertFalse(guideData.festivals().rows.isEmpty())
        assertFalse(tables.recurringEvents().isEmpty())
        assertNotNull(tables.queenOfSauceRules())
        assertTrue(guideData.packLoadErrors().toString(), guideData.packLoadErrors().isEmpty())
    }

    @Test
    fun realBirthdayAndLuau() {
        assertEquals(listOf(13), realDays(Season.FALL, Birthday("Abigail")))
        for (season in listOf(Season.SPRING, Season.SUMMER, Season.WINTER)) {
            assertEquals("$season", emptyList<Int>(), realDays(season, Birthday("Abigail")))
        }
        assertEquals(listOf(11), realDays(Season.SUMMER, Festival("luau")))
        val luau = real.day(Season.SUMMER, 11, 1)
        assertTrue("Luau shuts shops", ShopClosure("Pierre's General Store") in luau.entries)
        assertFalse(ShopClosure("Ice Cream Stand") in luau.entries)
    }

    @Test
    fun realRecurringDays() {
        for (season in Season.entries) {
            assertEquals("$season", listOf(5, 7, 12, 14, 19, 21, 26, 28), realDays(season, TravelingCart))
            assertEquals("$season", listOf(5, 12, 19, 26), realDays(season, KrobusSpecial))
        }
        assertEquals(listOf(15, 16, 17), realDays(Season.WINTER, NightMarket))
        assertEquals(emptyList<Int>(), realDays(Season.FALL, NightMarket))
        assertFalse(
            "Night Market only from RecurringEvents",
            real.month(Season.WINTER, 1).flatMap { it.entries }.contains(Festival("night-market")),
        )
        assertEquals(listOf(11, 12, 21, 22, 25), realDays(Season.SPRING, Bookseller))
        assertTrue(Bookseller !in real.day(Season.SPRING, 7, 1).entries)
        assertTrue(NightMarket in real.day(Season.WINTER, 15, 1).entries)
    }

    @Test
    fun realQueenOfSauceYearsAndReruns() {
        fun spring7(year: Int) = real.day(Season.SPRING, 7, year).entriesOf(CalendarEntryKind.QUEEN_OF_SAUCE)
        assertEquals(listOf(QueenOfSauce("(O)606", false)), spring7(1)) // Stir Fry
        assertEquals(listOf(QueenOfSauce("(O)206", false)), spring7(2))
        assertEquals(spring7(1), spring7(3))
        assertEquals(listOf(10, 17, 24), realDays(Season.SPRING, rerun))
        assertEquals(listOf(3, 10, 17, 24), realDays(Season.SUMMER, rerun, year = 2))
        val sundays = real.month(Season.FALL, 1).filter { it.weekday == FarmWeekday.SUNDAY }
        assertTrue("a new airing every Sunday", sundays.all { it.entriesOf(CalendarEntryKind.QUEEN_OF_SAUCE).size == 1 })
    }

    @Test
    fun realShopRules() {
        assertEquals(listOf(6, 13, 20, 24, 27), realDays(Season.SPRING, ShopClosure("Harvey's Clinic")))
        assertEquals(listOf(15, 16, 17), realDays(Season.WINTER, ShopClosure("Desert Trader")))
    }

    @Test
    fun realSpring13EggFestivalClosesTenShopsInTableOrder() {
        val day = real.day(Season.SPRING, 13, 1)
        assertEquals(FarmWeekday.SATURDAY, day.weekday)
        assertEquals(listOf(Festival("egg-festival")), day.entriesOf(CalendarEntryKind.FESTIVAL))
        assertEquals(
            listOf(
                "Adventurer's Guild", "Blacksmith", "Carpenter's Shop", "Fish Shop", "Harvey's Clinic", "JojaMart",
                "Marnie's Ranch", "Pierre's General Store", "The Stardrop Saloon", "Wizard's Tower",
            ).map(::ShopClosure),
            day.entriesOf(CalendarEntryKind.SHOP_CLOSURE),
        )
    }

    @Test
    fun realSpring5And6() {
        val friday = real.day(Season.SPRING, 5, 1)
        assertEquals(FarmWeekday.FRIDAY, friday.weekday)
        assertEquals(listOf(ShopClosure("Blacksmith")), friday.entriesOf(CalendarEntryKind.SHOP_CLOSURE))
        assertTrue(TravelingCart in friday.entries)
        assertTrue(KrobusSpecial in friday.entries)
        val saturday = real.day(Season.SPRING, 6, 1)
        assertEquals(FarmWeekday.SATURDAY, saturday.weekday)
        assertFalse(TravelingCart in saturday.entries)
    }

    @Test
    fun realSpring7StirFryAndCart() {
        val sunday = real.day(Season.SPRING, 7, 1)
        assertEquals(FarmWeekday.SUNDAY, sunday.weekday)
        assertEquals(listOf(QueenOfSauce("(O)606", isRerun = false)), sunday.entriesOf(CalendarEntryKind.QUEEN_OF_SAUCE))
        assertTrue(TravelingCart in sunday.entries)
        val stirFry = runBlocking { GuideDataTestFiles.guideData().items().rows.single { it.id == "(O)606" } }
        assertEquals("Stir Fry", stirFry.name)
    }

    @Test
    fun realWednesdayReruns() {
        val spring3 = real.day(Season.SPRING, 3, 1)
        assertEquals(FarmWeekday.WEDNESDAY, spring3.weekday)
        assertEquals(emptyList<CalendarEntry>(), spring3.entriesOf(CalendarEntryKind.QUEEN_OF_SAUCE))
        val spring10 = real.day(Season.SPRING, 10, 1)
        assertEquals(FarmWeekday.WEDNESDAY, spring10.weekday)
        assertEquals(listOf(rerun), spring10.entriesOf(CalendarEntryKind.QUEEN_OF_SAUCE))
    }

    @Test
    fun realSummer28JelliesAndBread() {
        val day = real.day(Season.SUMMER, 28, 1)
        assertEquals(listOf(Festival("dance-of-the-moonlight-jellies")), day.entriesOf(CalendarEntryKind.FESTIVAL))
        assertEquals(listOf(QueenOfSauce("(O)216", isRerun = false)), day.entriesOf(CalendarEntryKind.QUEEN_OF_SAUCE))
        val bread = runBlocking { GuideDataTestFiles.guideData().items().rows.single { it.id == "(O)216" } }
        assertEquals("Bread", bread.name)
    }

    @Test
    fun realNextFestivalFromWinter28() {
        val next = real.next(CalendarEntryKind.FESTIVAL, context(Season.WINTER, 28))
        assertNotNull(next)
        assertEquals(Triple(Season.SPRING, 13, 2), Triple(next!!.season, next.day, next.year))
        assertEquals(listOf(Festival("egg-festival")), next.entriesOf(CalendarEntryKind.FESTIVAL))
    }

    // ASV-409 (BACKLOG 8.2.5)

    /**
     * No engine edit: [CalendarEngine.from] reads the loader's villagers, so with the `test` fixture pack on, its villager
     * "Pack Fixture" (`Packs/test/Villagers.json`: Summer 9) has a birthday on Summer 9; with it off, none. Today builds
     * the engine per load, and reloads on the pack generation (TodayViewModelTest).
     */
    @Test
    fun aPackVillagersBirthdayShowsWhileItsPackIsOn() = runBlocking {
        val guideData = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = true)
        val packVillager = Birthday("Pack Fixture")
        assertFalse(CalendarEngine.from(guideData).day(Season.SUMMER, 9, 1).entries.contains(packVillager))

        assertTrue(guideData.setActivePacks(listOf("test")))
        assertTrue(CalendarEngine.from(guideData).day(Season.SUMMER, 9, 1).entries.contains(packVillager))
        assertFalse(CalendarEngine.from(guideData).day(Season.SUMMER, 10, 1).entries.contains(packVillager))

        assertTrue(guideData.setActivePacks(emptyList()))
        assertFalse(CalendarEngine.from(guideData).day(Season.SUMMER, 9, 1).entries.contains(packVillager))
    }
}
