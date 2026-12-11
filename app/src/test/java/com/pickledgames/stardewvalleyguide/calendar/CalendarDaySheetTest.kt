package com.pickledgames.stardewvalleyguide.calendar

import android.app.Application
import com.pickledgames.stardewvalleyguide.calendar.CalendarEngineTest.Fixtures
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-505: the Calendar's day sheet on [CalendarModel] over the ASV-504 [CalendarTestBed]. Ports iOS
 * `CalendarViewModelTests` (`CalendarFeatureTests/CalendarViewModelTests.swift:67-89, 137-173, 198-244` at `034ccf35`)
 * and `CalendarRealDataScreenTests.testTheRealCartAndTheBlacksmithsQualifiedClosure` (`CalendarScreenTests.swift:
 * 299-325`, a model test over the real tables) by name. Fixture dates: day 1 of a season is a Monday, so Spring 4 is a
 * Thursday, the fixture villager Vera's birthday. Every wait's predicate is the asserted condition.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CalendarDaySheetTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private fun bed(season: Season = Season.SPRING, day: Int = 4, year: Int = 1) =
        CalendarTestBed(room, "calendar-day-sheet-test", season to day, year)

    private fun CalendarModel.assertShowing(kind: CalendarEntryKind, days: List<Int>, message: String = "") =
        state.assertEventually(days, message) { s -> if (s.isLoaded) s.days(showing = kind) else null }

    private fun CalendarModel.awaitLoaded() = state.assertEventually(true) { it.isLoaded }

    private val CalendarDaySheet?.rowTitles: List<String>? get() = this?.rows?.map { it.title }

    // AC2: a hidden kind leaves every cell and the day sheet

    @Test
    fun hidingAKindRemovesItsIconsFromEveryCellAndItsRowsFromTheSheet() {
        val model = bed().model()
        model.assertShowing(CalendarEntryKind.BIRTHDAY, listOf(4))
        model.select(4)
        model.assertSheet(listOf("Vera's birthday")) { it.rowTitles }

        model.choose("Hide birthdays", "Birthdays")
        model.assertShowing(CalendarEntryKind.BIRTHDAY, emptyList(), "a birthday icon is still drawn")
        model.assertSheet(
            emptyList<String>() to listOf(CalendarDaySheet.NOTHING), "the open sheet still lists the birthday",
        ) { it.rowTitles to it?.facts }
        // A day opened after hiding, from the grid or from Upcoming, leaves it out too.
        model.closeSheet()
        model.assertSheet(null) { it }
        model.select(4)
        model.assertSheet(emptyList<String>(), "a sheet opened after hiding lists the birthday") { it.rowTitles }
        // Other kinds are untouched.
        assertEquals(listOf(5, 7, 12, 14, 19, 21, 26, 28), model.state.value.days(showing = CalendarEntryKind.TRAVELING_CART))
        assertEquals(listOf(13, 24), model.state.value.days(showing = CalendarEntryKind.FESTIVAL))

        model.choose("Show birthdays", "Birthdays")
        model.assertShowing(CalendarEntryKind.BIRTHDAY, listOf(4))
    }

    // AC3: the sheet's rows go where they say

    @Test
    fun aBirthdayRowShowsTheVillagerAndARecipeRowOpensItsItem() {
        val bed = bed()
        val model = bed.model()
        model.awaitLoaded()
        model.select(4)
        model.assertSheet(listOf("Vera's birthday")) { it.rowTitles }
        val birthday = model.daySheet.value!!.rows.first()
        assertEquals(CalendarDaySheet.Target.Villager("Vera"), birthday.target)
        assertEquals("a day with only rows has no facts", emptyList<String>(), model.daySheet.value!!.facts)
        model.perform(birthday)
        assertEquals(listOf("Vera"), bed.villagersShown)
        model.assertSheet(null, "the sheet stayed open over the pushed detail") { it }

        model.select(7)
        model.assertSheet(listOf("Queen of Sauce: ${CalendarTestBed.RECIPE_NAME}")) { it.rowTitles }
        model.perform(model.daySheet.value!!.rows.first())
        assertEquals(listOf(Fixtures.RECIPE_YEAR_1), bed.itemsOpened)
        assertEquals("the recipe row reached the villager route", listOf("Vera"), bed.villagersShown)
        model.assertSheet(null) { it }
    }

    /** The implementer's case (review N2): a second tap on a row before the sheet's next value pushes nothing. */
    @Test
    fun twoQuickTapsOnARowPushOnce() {
        val bed = bed()
        val model = bed.model()
        model.awaitLoaded()
        model.select(4)
        model.assertSheet(listOf("Vera's birthday")) { it.rowTitles }
        val birthday = model.daySheet.value!!.rows.first()
        model.perform(birthday)
        model.perform(birthday)
        assertEquals(listOf("Vera"), bed.villagersShown)
        model.assertSheet(null) { it }
    }

    @Test
    fun aRerunAndAFestivalWithoutItsDetailAreFactsNotRows() {
        val bed = bed()
        val model = bed.model()
        model.awaitLoaded()
        model.select(10)
        model.assertSheet(
            emptyList<String>() to listOf("Queen of Sauce rerun · An earlier recipe, chosen at random"),
            "a rerun names no recipe, so it opens nothing",
        ) { it.rowTitles to it?.facts }
        model.select(13)
        model.assertSheet(emptyList<String>() to "shut-fest") { it.rowTitles to it?.facts?.first() }

        val withDetail = bed.model(showsFestivals = true)
        withDetail.awaitLoaded()
        withDetail.select(13)
        withDetail.assertSheet(listOf("shut-fest")) { it.rowTitles }
        val festival = withDetail.daySheet.value!!.rows.first()
        assertEquals("shut-fest", festival.title)
        assertEquals("Town", festival.subtitle)
        withDetail.perform(festival)
        assertEquals(listOf("shut-fest"), bed.festivalsShown)
    }

    // AC5 (gate): a closure shows its ShopClosures note

    @Test
    fun aClosureShowsItsShopsNoteAndTheDaysNote() {
        val model = bed().model()
        model.awaitLoaded()
        model.select(2)
        model.assertSheet(listOf("Tuesday Shop closed · ${CalendarTestBed.TUESDAY_SHOP_NOTE}")) { it?.facts }
        model.select(13)
        model.assertSheet(
            listOf(
                "shut-fest",
                "Tuesday Shop closed · ${CalendarTestBed.TUESDAY_SHOP_NOTE}",
                // No shop note on this one: its dated note alone.
                "Festival Shop closed · check-up",
            ),
        ) { it?.facts }
    }

    // Exit demo step 6: Fridays and Sundays show the cart, on the screen's cells

    @Test
    fun fridaysAndSundaysDrawTheCart() {
        val model = bed().model()
        model.assertShowing(CalendarEntryKind.TRAVELING_CART, listOf(5, 7, 12, 14, 19, 21, 26, 28))
        assertTrue(
            model.state.value.cells.filter { CalendarEntryKind.TRAVELING_CART in it.kinds }
                .all { it.weekday == FarmWeekday.FRIDAY || it.weekday == FarmWeekday.SUNDAY },
        )
        model.select(5)
        model.assertSheet(listOf("Traveling Cart · ${CalendarTestBed.CART_NOTE}", "Krobus's special")) { it?.facts }
    }

    /**
     * The implementer's case (review N6): a fact's note comes from the row the engine's kind decoder maps to that entry;
     * a row of an unknown kind, an `other` row or another kind's row listed first gives none, and a later row of the
     * same kind is not read.
     */
    @Test
    fun aFactsNoteComesFromTheRowOfItsOwnKind() {
        val bed = bed()
        fun event(kind: String, note: String) = RecurringEventRow(kind, kind, listOf("friday"), null, emptyList(), null, note)
        val events = listOf(
            event("TravelingCart", "wrong case"), event("other", "other's"), event("krobusSpecial", "Krobus's own"),
            event("travelingCart", "the cart's own"),
            // A second row of the same kind (S7a close-out): the first row of the kind gives the note.
            event("travelingCart", "a second cart row"),
        )
        val model = CalendarModel(
            Fixtures.engine(), FestivalTables.of(Fixtures.festivals), CalendarTestBed.NOTED_SHOPS, events,
            CalendarTestBed::itemName, bed.farmBed.store, bed.displayOptions, room.scope(Dispatchers.Default),
        )
        model.awaitLoaded()
        model.select(5)
        model.assertSheet(listOf("Traveling Cart · the cart's own", "Krobus's special · Krobus's own")) { it?.facts }
    }

    // Upcoming 7 days

    @Test
    fun upcomingListsTheNextSevenDaysThatHaveSomethingOn() {
        val bed = bed()
        val model = bed.model()
        model.state.assertEventually(listOf(5, 7, 9, 10, 11), "days 6 and 8 have nothing on") { s ->
            s.upcoming.map { it.day.day }
        }
        assertEquals("Spring 5 · Friday", model.state.value.upcoming.first().title)
        assertEquals("Traveling Cart, Krobus's special", model.state.value.upcoming.first().subtitle)
        model.open(model.state.value.upcoming.last())
        model.assertSheet("Spring 11 · Thursday" to true) {
            it?.title to it?.facts?.first()?.startsWith("Bookseller may visit")
        }

        bed.advanceDay()
        model.state.assertEventually(listOf(7, 9, 10, 11, 12), "upcoming did not follow the new day") { s ->
            s.upcoming.map { it.day.day }
        }
        model.choose("Hide Traveling Cart", "Traveling Cart")
        model.state.assertEventually(false, "a hidden kind is still upcoming") { s ->
            s.filters.isEnabled(CalendarEntryKind.TRAVELING_CART) || s.upcoming.any { "Traveling Cart" in it.subtitle }
        }
        for (kind in CalendarEntryKind.entries) model.setShown(false, kind)
        model.state.assertEventually(emptyList<CalendarUpcomingDay>()) { it.upcoming }
    }

    /** The implementer's case: an Upcoming day past the season's end opens that season's day, not the grid's. */
    @Test
    fun anUpcomingDayInTheNextSeasonOpensThatDaysSheet() {
        val model = bed(Season.SPRING, 26).model()
        model.state.assertEventually(true) { s -> s.upcoming.any { it.day.season == Season.SUMMER && it.day.day == 3 } }
        model.open(model.state.value.upcoming.first { it.day.season == Season.SUMMER && it.day.day == 3 })
        model.assertSheet(
            "Summer 3 · Wednesday" to
                listOf("Open Shop closed · check-up", "Queen of Sauce rerun · An earlier recipe, chosen at random"),
        ) { it?.title to it?.facts }
        assertEquals("Spring · Year 1", model.state.value.monthTitle)
    }

    // Over the real tables (iOS CalendarRealDataScreenTests)

    @Test
    fun theRealCartAndTheBlacksmithsQualifiedClosure() {
        val bed = bed(Season.SPRING, 1)
        val guideData = GuideDataTestFiles.guideData()
        val (engine, festivals, tables) = runBlocking {
            Triple(CalendarEngine.from(guideData), FestivalTables.load(guideData), CalendarTables(guideData))
        }
        val (shops, events) = runBlocking { tables.shopClosures() to tables.recurringEvents() }
        // As iOS's: no festival opener, so a festival is a fact.
        val model = CalendarModel(
            engine, festivals, shops, events, { null }, bed.farmBed.store, bed.displayOptions,
            room.scope(Dispatchers.Default),
        )
        model.assertShowing(CalendarEntryKind.TRAVELING_CART, listOf(5, 7, 12, 14, 19, 21, 26, 28))
        model.select(5)
        model.assertSheet(true) { sheet ->
            val facts = sheet?.facts.orEmpty()
            "Blacksmith closed · The Friday closure starts only after the Community Center is restored." in facts &&
                facts.any { it.startsWith("Traveling Cart · Parked in Cindersap Forest") }
        }
        // A festival by its name, never its id.
        model.showNextSeason()
        model.state.assertEventually("Summer · Year 1") { it.monthTitle }
        model.select(11)
        val luau = festivals.festival("luau")?.name
        assertNotNull(luau)
        model.assertSheet(luau) { it?.facts?.first() }

        // The implementer's cases over the same tables: Krobus's and the Night Market's facts carry their table notes,
        // and with a festival opener the Luau is a row that opens the festival by its id.
        fun noted(kind: String, name: String) =
            listOf(name, events.first { it.kind == kind }.note).filter { it.isNotEmpty() }.joinToString(" · ")
        model.showPreviousSeason()
        model.state.assertEventually("Spring · Year 1") { it.monthTitle }
        model.select(5)
        model.assertSheet(true, "no Krobus fact with its note") { noted("krobusSpecial", "Krobus's special") in it?.facts.orEmpty() }
        repeat(3) { model.showNextSeason() }
        model.state.assertEventually("Winter · Year 1") { it.monthTitle }
        model.select(15)
        model.assertSheet(true, "no Night Market fact with its note") { noted("nightMarket", "Night Market") in it?.facts.orEmpty() }
        model.showFestival = {}
        model.showPreviousSeason()
        model.showPreviousSeason()
        model.state.assertEventually("Summer · Year 1") { it.monthTitle }
        model.select(11)
        model.assertSheet(CalendarDaySheet.Target.Festival("luau")) { sheet -> sheet?.rows?.firstOrNull { it.title == luau }?.target }
    }

    // ASV-504 review carries (the orchestrator's): paging and the filter saves, pinned here

    @Test
    fun showTodayFollowsTheFarmAgain() {
        val model = bed().model()
        model.awaitLoaded()
        model.showNextSeason()
        assertFalse(model.followsFarm)
        model.state.assertEventually("Summer · Year 1") { it.monthTitle }
        model.showToday()
        assertTrue("showToday left the grid paged", model.followsFarm)
        model.state.assertEventually("Spring · Year 1" to false) { it.monthTitle to it.isPagedAway }
    }

    /** iOS keeps `followsFarm` false when the farm's date walks into the page: the page is no longer away. */
    @Test
    fun theFarmsDateMovingIntoAKeptPageIsNotPagedAwayButStillPaged() {
        val bed = bed(Season.SPRING, 28)
        val model = bed.model()
        model.awaitLoaded()
        model.showNextSeason()
        model.state.assertEventually("Summer · Year 1" to true) { it.monthTitle to it.isPagedAway }
        bed.advanceDay()
        model.state.assertEventually(Triple("Summer · Year 1", false, listOf(1))) {
            Triple(it.monthTitle, it.isPagedAway, it.todayDays)
        }
        assertFalse("the page became following without a page or Back to today", model.followsFarm)
    }

    @Test
    fun canGoBackIsFalseOnAPagedSpringOfYearOneAndTrueOnYearTwo() {
        val model = bed(Season.SUMMER, 3).model()
        model.awaitLoaded()
        model.showPreviousSeason()
        model.state.assertEventually(Triple("Spring · Year 1", true, false)) {
            Triple(it.monthTitle, it.isPagedAway, it.canGoBack)
        }
        repeat(4) { model.showNextSeason() }
        model.state.assertEventually(Triple("Spring · Year 2", true, true)) {
            Triple(it.monthTitle, it.isPagedAway, it.canGoBack)
        }
    }

    @Test
    fun twoQuickFilterChoicesAreBothSaved() {
        val bed = bed()
        val model = bed.model()
        model.awaitLoaded()
        // Hold every build mid-way, so the second choice cannot read the first from a state built in between.
        val gate = java.util.concurrent.CountDownLatch(1)
        bed.dueGate = gate
        try {
            model.choose("Hide birthdays", "Birthdays")
            model.choose("Hide festivals", "Festivals")
            assertEquals(mapOf("filter.birthday" to "off", "filter.festival" to "off"), bed.savedExtras())
        } finally {
            gate.countDown()
            bed.dueGate = null
        }
        model.state.assertEventually(emptyList<Int>() to emptyList<Int>()) {
            it.days(showing = CalendarEntryKind.BIRTHDAY) to it.days(showing = CalendarEntryKind.FESTIVAL)
        }
    }
}
