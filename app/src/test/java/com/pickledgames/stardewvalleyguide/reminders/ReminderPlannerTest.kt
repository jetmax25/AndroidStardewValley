package com.pickledgames.stardewvalleyguide.reminders

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.today.TodayAggregator
import com.pickledgames.stardewvalleyguide.today.TodayBundleItemSource
import com.pickledgames.stardewvalleyguide.today.TodayCalendarDay
import com.pickledgames.stardewvalleyguide.today.TodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayFestival
import com.pickledgames.stardewvalleyguide.today.TodayGoalItem
import com.pickledgames.stardewvalleyguide.today.TodayHarvest
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import com.pickledgames.stardewvalleyguide.today.TodayQueenOfSauce
import com.pickledgames.stardewvalleyguide.today.TodaySnapshot
import com.pickledgames.stardewvalleyguide.today.TodaySpecialOrder
import com.pickledgames.stardewvalleyguide.today.TodayTodo
import com.pickledgames.stardewvalleyguide.today.TodayVillager
import com.pickledgames.stardewvalleyguide.today.TodayVillagerLocation
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class StubSource : TodayDataSource {
    var villagerRows: List<TodayVillager> = emptyList()
    var giftable: Set<String> = emptySet()
    var calendarDays: Map<FarmDate, TodayCalendarDay> = emptyMap()
    var cartCount = 0
    var todoRows: List<TodayTodo> = emptyList()

    override suspend fun gingerIslandUnlocked() = false
    override suspend fun villagers() = villagerRows
    override suspend fun canGift(villagerId: String, day: FarmDate) = villagerId in giftable
    override suspend fun calendar(day: FarmDate) = calendarDays[day] ?: TodayCalendarDay.EMPTY
    override suspend fun stillNeededCartItemCount() = cartCount
    override suspend fun villagerLocations(day: FarmDate, time: Int) = emptyList<TodayVillagerLocation>()
    override suspend fun openBundleItems() = emptyList<TodayBundleItemSource>()
    override suspend fun harvests(day: FarmDate) = emptyList<TodayHarvest>()
    override suspend fun activeSpecialOrders(day: FarmDate) = emptyList<TodaySpecialOrder>()
    override suspend fun todos(day: FarmDate) = todoRows
    override suspend fun goalItems(day: FarmDate) = emptyList<TodayGoalItem>()
}

private fun calendarDay(
        festivals: List<TodayFestival> = emptyList(),
        travelingCart: Boolean = false,
        queenOfSauce: List<TodayQueenOfSauce> = emptyList(),
) = TodayCalendarDay(festivals, emptyList(), travelingCart, queenOfSauce, booksellerMayVisit = false)

/**
 * A port of iOS `ReminderPlannerTests.swift` at `034ccf35`: the planner over tomorrow's snapshot, built by
 * [TodayAggregator] from a stub data source. Game facts cite their wiki page.
 */
class ReminderPlannerTest {

    private val source = StubSource()
    private val on = ReminderSettings(isEnabled = true)

    /** Tomorrow's snapshot for a farm on [season] [day]. */
    private fun tomorrow(season: Season, day: Int): TodaySnapshot = runBlocking {
        TodayAggregator(source).snapshotForTomorrow(FarmDate(day = day, season = season, year = 1), TodayAggregator.EARLIEST_TIME)
    }

    private fun date(season: Season, day: Int) = FarmDate(day = day, season = season, year = 1)

    private fun List<ReminderRequest>.of(category: ReminderCategory) = firstOrNull { it.category == category }

    private fun planned(season: Season, day: Int, category: ReminderCategory) =
            ReminderPlanner.plan(tomorrow(season, day), on).of(category)

    /** Abigail's birthday is Fall 13 and she loves Amethyst (wiki page "Abigail"). */
    private fun seedAbigail() {
        source.villagerRows = listOf(
                TodayVillager(
                        "Abigail", "Abigail", Birthday("fall", 13),
                        listOf(TodayVillager.Gift(TodayItemRef("(O)66", "Amethyst"), Season.entries.toSet()))
                )
        )
        source.giftable = setOf("Abigail")
    }

    @Test
    fun aFarmOnFall12GetsABirthdayReminderNamingAbigailAndALovedGift() {
        seedAbigail()
        val birthday = planned(Season.FALL, 12, ReminderCategory.BIRTHDAYS)!!
        assertEquals("Birthday", birthday.title)
        assertEquals("Tomorrow: Abigail's birthday — loves Amethyst", birthday.body)
        assertEquals("reminder.birthdays", birthday.id)
        assertEquals(
                ReminderFacts.Birthdays(listOf(ReminderBirthday("Abigail", "Abigail", TodayItemRef("(O)66", "Amethyst")))),
                birthday.facts
        )
        assertNull("Fall 14 is nobody's birthday here", planned(Season.FALL, 13, ReminderCategory.BIRTHDAYS))
    }

    @Test
    fun twoBirthdaysShareOneReminderAndOneWithoutAGiftIsOnlyNamed() {
        seedAbigail()
        source.villagerRows += TodayVillager("Extra", "Extra", Birthday("fall", 13), emptyList())
        val birthday = planned(Season.FALL, 12, ReminderCategory.BIRTHDAYS)!!
        assertEquals("Birthdays", birthday.title)
        assertEquals("Tomorrow: Abigail's birthday — loves Amethyst; Extra's birthday", birthday.body)
    }

    /** The cart comes Fridays and Sundays (wiki page "Traveling Cart"); a farm on Spring 4 hears about Friday. */
    @Test
    fun spring4GetsATravelingCartReminderWithTheStillNeededCount() {
        source.calendarDays = mapOf(date(Season.SPRING, 5) to calendarDay(travelingCart = true))
        source.cartCount = 3
        val cart = planned(Season.SPRING, 4, ReminderCategory.TRAVELING_CART)!!
        assertEquals("Traveling Cart", cart.title)
        assertEquals("Traveling Cart tomorrow — 3 bundle items you still need may be in stock", cart.body)
        assertEquals("reminder.travelingCart", cart.id)
        assertNull("Saturday: no cart", planned(Season.SPRING, 5, ReminderCategory.TRAVELING_CART))
    }

    @Test
    fun theCartBodySaysMayBeInStockAndNeverHas() {
        val expected = mapOf(
                0 to "Traveling Cart tomorrow",
                1 to "Traveling Cart tomorrow — 1 bundle item you still need may be in stock",
                2 to "Traveling Cart tomorrow — 2 bundle items you still need may be in stock",
                7 to "Traveling Cart tomorrow — 7 bundle items you still need may be in stock",
        )
        for ((count, body) in expected) {
            val rendered = ReminderStrings.render(ReminderFacts.TravelingCart(count)).body
            assertEquals(body, rendered)
            val words = rendered.lowercase().split(Regex("[^a-z]+"))
            assertFalse(rendered, "has" in words || "have" in words)
        }
    }

    @Test
    fun aCategoryToggledOffProducesNoRequestAndRemindersOffProduceNone() {
        seedAbigail()
        source.calendarDays = mapOf(date(Season.FALL, 13) to calendarDay(travelingCart = true))
        val snapshot = tomorrow(Season.FALL, 12)
        assertEquals(
                listOf(ReminderCategory.BIRTHDAYS, ReminderCategory.TRAVELING_CART),
                ReminderPlanner.plan(snapshot, on).map { it.category }
        )
        val noBirthdays = ReminderSettings(isEnabled = true, disabled = setOf(ReminderCategory.BIRTHDAYS))
        assertEquals(listOf(ReminderCategory.TRAVELING_CART), ReminderPlanner.plan(snapshot, noBirthdays).map { it.category })
        assertEquals(emptyList<ReminderRequest>(), ReminderPlanner.plan(snapshot, ReminderSettings(isEnabled = false)))
    }

    /** Egg Festival Spring 13; the Queen of Sauce's new recipe on Sunday Spring 7 and a rerun on Wednesday (wiki). */
    @Test
    fun festivalQueenOfSauceAndToDoBodies() {
        source.calendarDays = mapOf(
                date(Season.SPRING, 13) to calendarDay(festivals = listOf(TodayFestival("egg-festival", "Egg Festival"))),
                date(Season.SPRING, 7) to calendarDay(
                        queenOfSauce = listOf(TodayQueenOfSauce(TodayItemRef("(O)196", "Salad"), isRerun = false))),
                date(Season.SPRING, 10) to calendarDay(queenOfSauce = listOf(TodayQueenOfSauce(null, isRerun = true))),
        )
        val festival = planned(Season.SPRING, 12, ReminderCategory.FESTIVALS)!!
        assertEquals("Festival", festival.title)
        assertEquals("Tomorrow: Egg Festival", festival.body)
        assertEquals(ReminderFacts.Festivals(listOf(TodayFestival("egg-festival", "Egg Festival"))), festival.facts)
        assertEquals("Queen of Sauce tomorrow: Salad", planned(Season.SPRING, 6, ReminderCategory.QUEEN_OF_SAUCE)?.body)
        assertEquals("Queen of Sauce tomorrow: a rerun", planned(Season.SPRING, 9, ReminderCategory.QUEEN_OF_SAUCE)?.body)
        assertEquals(
                "Queen of Sauce tomorrow: a new recipe",
                ReminderStrings.render(ReminderFacts.QueenOfSauce(recipe = null, isRerun = false)).body
        )
        assertEquals(
                "Tomorrow: A and B",
                ReminderStrings.render(ReminderFacts.Festivals(listOf(TodayFestival("a", "A"), TodayFestival("b", "B")))).body
        )

        source.todoRows = listOf(
                TodayTodo("a", "Water crops", isOverdue = false, isDueToday = true, linkedItem = null),
                TodayTodo("b", "Late", isOverdue = true, isDueToday = false, linkedItem = null),
                TodayTodo("c", "Someday", isOverdue = false, isDueToday = false, linkedItem = null),
        )
        val one = planned(Season.SPRING, 1, ReminderCategory.TODOS)!!
        assertEquals("To-dos", one.title)
        assertEquals("overdue and undated to-dos are not due tomorrow", "To-do due tomorrow: Water crops", one.body)
        source.todoRows += TodayTodo("d", "Ship melons", isOverdue = false, isDueToday = true, linkedItem = null)
        assertEquals("2 to-dos due tomorrow: Water crops, and more", planned(Season.SPRING, 1, ReminderCategory.TODOS)?.body)
    }

    /** Tomorrow's snapshot can flag a to-do both due and overdue: it is not "due tomorrow". */
    @Test
    fun aToDoBothDueAndOverdueIsLeftOut() {
        source.todoRows = listOf(TodayTodo("a", "Late and due", isOverdue = true, isDueToday = true, linkedItem = null))
        assertNull(planned(Season.SUMMER, 2, ReminderCategory.TODOS))
    }

    @Test
    fun theFirstLovedGiftIsTheOneNamed() {
        source.villagerRows = listOf(
                TodayVillager(
                        "Abigail", "Abigail", Birthday("fall", 13),
                        listOf(
                                TodayVillager.Gift(TodayItemRef("(O)66", "Amethyst"), Season.entries.toSet()),
                                TodayVillager.Gift(TodayItemRef("(O)128", "Pufferfish"), Season.entries.toSet()),
                        )
                )
        )
        assertEquals("Tomorrow: Abigail's birthday — loves Amethyst",
                planned(Season.FALL, 12, ReminderCategory.BIRTHDAYS)!!.body)
    }

    @Test
    fun aQuietDayPlansNothingAndIdsAreReminderDotCategory() {
        assertEquals(emptyList<ReminderRequest>(), ReminderPlanner.plan(tomorrow(Season.SUMMER, 2), on))
        assertEquals(
                listOf("reminder.birthdays", "reminder.festivals", "reminder.travelingCart", "reminder.queenOfSauce",
                        "reminder.todos"),
                ReminderCategory.entries.map { it.requestId }
        )
        assertEquals(
                listOf("Birthdays", "Festivals", "Traveling Cart", "Queen of Sauce", "To-dos due"),
                ReminderCategory.entries.map { it.title }
        )
    }

    @Test
    fun deliveryIsTheNextOccurrenceOfTheChosenTime() {
        fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 11, day, hour, minute)
        val seven = 19 * 60
        val zone = ZoneId.of("America/New_York")
        fun next(now: LocalDateTime, minutes: Int) =
                ReminderPlanner.deliveryTime(now.atZone(zone).toInstant(), zone, minutes)
        assertEquals(at(17, 19), next(at(16, 20), seven))
        assertEquals(at(16, 19), next(at(16, 18), seven))
        assertEquals("exactly 19:00 → tomorrow", at(17, 19), next(at(16, 19), seven))
        assertEquals(at(16, 9, 15), next(at(16, 9, 14), 9 * 60 + 15))
        assertEquals(at(17, 19), next(at(16, 19).plusSeconds(1), seven))
    }
}
