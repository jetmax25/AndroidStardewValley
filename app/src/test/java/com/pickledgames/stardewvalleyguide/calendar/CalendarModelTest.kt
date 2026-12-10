package com.pickledgames.stardewvalleyguide.calendar

import android.app.Application
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-504: [CalendarModel] over a Room `FarmStore`, [CalendarEngineTest.Fixtures]' engine and the five
 * [FestivalFixtures]. Ports iOS `CalendarViewModelTests` (`CalendarFeatureTests/CalendarViewModelTests.swift` at
 * `034ccf35`) and `FestivalViewModelTests.testTheCalendarsFestivalsRowNamesTheNextAndOpensTheList` by name; the day
 * sheet's cases are ASV-505's. Fixture dates: day 1 of a season is a Monday, so Spring 4 is a Thursday, the fixture
 * villager Vera's birthday.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CalendarModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private fun bed(season: Season = Season.SPRING, day: Int = 4, year: Int = 1) =
        CalendarTestBed(room, "calendar-model-test", season to day, year)

    /** Waits until the model shows [title] with [today] highlighted, then asserts both. */
    private fun CalendarModel.assertMonth(title: String, today: List<Int>, message: String = "") =
        state.assertEventually(title to today, message) { s -> if (s.isLoaded) s.monthTitle to s.todayDays else null }

    private fun CalendarModel.assertShowing(kind: CalendarEntryKind, days: List<Int>, message: String = "") =
        state.assertEventually(days, message) { s -> if (s.isLoaded) s.days(showing = kind) else null }

    // AC1: the farm's season, its day highlighted, the highlight moving on a new day

    @Test
    fun theGridOpensOnTheFarmsSeasonAndHighlightsTheFarmsDay() {
        val model = bed(Season.SUMMER, 10, year = 2).model()
        model.assertMonth("Summer · Year 2", listOf(10), "exactly the farm's day is today")
        val state = model.state.value
        assertEquals(Season.SUMMER, state.season)
        assertEquals(2, state.year)
        assertEquals((1..28).toList(), state.cells.map { it.day })
        assertTrue(state.cells[9].label, state.cells[9].label.startsWith("Summer 10, Wednesday, today"))
        assertFalse(state.cells[8].label.contains("today"))
        assertFalse(state.isPagedAway)
    }

    @Test
    fun aNewDayMovesTheHighlightAndCarriesTheGridIntoTheNextSeason() {
        val bed = bed(Season.SUMMER, 27, year = 2)
        val model = bed.model()
        model.assertMonth("Summer · Year 2", listOf(27))
        bed.advanceDay()
        model.assertMonth("Summer · Year 2", listOf(28), "the highlight did not follow the new day")
        bed.advanceDay()
        model.assertMonth("Fall · Year 2", listOf(1), "the grid stayed on the old season")
    }

    @Test
    fun pagingAwayShowsNoTodayAndStaysPutOnANewDay() {
        val bed = bed()
        val model = bed.model()
        model.assertMonth("Spring · Year 1", listOf(4))
        assertFalse("there is no season before Spring of year 1", model.state.value.canGoBack)
        model.showPreviousSeason()
        assertNull(model.pagedTo.value)
        model.assertMonth("Spring · Year 1", listOf(4))
        model.showNextSeason()
        model.state.assertEventually(Triple("Summer · Year 1", true, emptyList<Int>()), "another season has no today") {
            Triple(it.monthTitle, it.isPagedAway, it.todayDays)
        }
        // The new day reaches the model (Upcoming moves from Spring 5 to Spring 7), and the page stays.
        bed.advanceDay()
        model.state.assertEventually("Summer · Year 1" to 7, "a new day pulled the page back") {
            it.monthTitle to it.upcoming.firstOrNull()?.day?.day
        }
        model.showToday()
        model.assertMonth("Spring · Year 1", listOf(5))
        repeat(4) { model.showNextSeason() }
        model.assertMonth("Spring · Year 2", emptyList(), "Winter's next is Spring of the next year")
        model.showPreviousSeason()
        model.assertMonth("Winter · Year 1", emptyList())
        // Paging back onto the farm's season follows the farm again.
        repeat(3) { model.showPreviousSeason() }
        model.state.assertEventually(Triple("Spring · Year 1", false, listOf(5))) {
            Triple(it.monthTitle, it.isPagedAway, it.todayDays)
        }
        assertTrue(model.followsFarm)
    }

    // AC2: a hidden kind is saved device-wide

    @Test
    fun aHiddenKindIsSavedDeviceWideUnderTheCalendarListId() {
        val bed = bed()
        val model = bed.model()
        model.assertShowing(CalendarEntryKind.BIRTHDAY, listOf(4))
        assertNull(bed.savedExtras())
        model.choose("Hide birthdays", "Birthdays")
        assertEquals(mapOf("filter.birthday" to "off"), bed.savedExtras())
        assertEquals("Sort & filter does not count the hidden kind", 1, model.menu.layout(emptyList()).changedCount)

        // Another farm, the same device: still hidden (Fall 4 is the fixture's other birthday).
        val otherFarm = StoredFarm(99, "Other", FarmContext(day = 2, season = Season.FALL, year = 3))
        val other = bed.model(farm = flowOf(otherFarm))
        other.state.assertEventually("Fall · Year 3" to emptyList<Int>(), "the filter is not device-wide") {
            it.monthTitle to it.days(showing = CalendarEntryKind.BIRTHDAY)
        }
        assertFalse(other.state.value.cells[3].label.contains("Otto"))

        other.choose("Show birthdays", "Birthdays")
        assertEquals("showing a kind leaves a key behind", emptyMap<String, String>(), bed.savedExtras())
        other.assertShowing(CalendarEntryKind.BIRTHDAY, listOf(4))
    }

    /** The saved names are frozen: the list id, the key and the value, as literals. */
    @Test
    fun theSavedNamesArePinned() {
        assertEquals("calendar", CalendarModel.LIST_ID)
        assertEquals("filter.birthday", CalendarFilters.key(CalendarEntryKind.BIRTHDAY))
        assertEquals("off", CalendarFilters.OFF_VALUE)
    }

    @Test
    fun theFilterSheetHasOneSectionPerKindWithNamedShowAndHideChoices() {
        val model = bed().model()
        assertEquals(
            listOf(
                "Birthdays", "Festivals", "Shop closures", "Queen of Sauce", "Bookseller", "Traveling Cart", "Krobus",
                "Night Market", "To-dos",
            ),
            model.menu.sections.map { it.title },
        )
        assertEquals(
            listOf(
                listOf("Show birthdays", "Hide birthdays"), listOf("Show festivals", "Hide festivals"),
                listOf("Show shop closures", "Hide shop closures"), listOf("Show Queen of Sauce", "Hide Queen of Sauce"),
                listOf("Show Bookseller", "Hide Bookseller"), listOf("Show Traveling Cart", "Hide Traveling Cart"),
                listOf("Show Krobus", "Hide Krobus"), listOf("Show Night Market", "Hide Night Market"),
                listOf("Show to-dos", "Hide to-dos"),
            ),
            model.menu.sections.map { section -> section.choices.map { it.title } },
        )
        for (section in model.menu.sections) {
            assertEquals(section.title, true, section.fallback?.title?.startsWith("Show "))
            assertEquals(section.title, true, section.choices.firstOrNull { it.isOn }?.title?.startsWith("Show "))
        }
    }

    // AC4: a cell's label names its entries

    @Test
    fun eachCellsLabelNamesTheDayAndItsEntries() {
        val model = bed().model()
        model.state.assertEventually("Spring 4, Thursday, today: Vera's birthday") { it.cells.getOrNull(3)?.label }
        val cells = model.state.value.cells
        assertEquals("Spring 5, Friday: Traveling Cart; Krobus's special", cells[4].label)
        assertEquals("Spring 7, Sunday: Queen of Sauce: ${CalendarTestBed.RECIPE_NAME}; Traveling Cart", cells[6].label)
        assertEquals("Spring 6, Saturday", cells[5].label)
        model.choose("Hide birthdays", "Birthdays")
        model.state.assertEventually("Spring 4, Thursday, today", "a hidden kind is still read out") {
            it.cells[3].label
        }
    }

    /** On a day with two kinds, hiding one drops only that one from the label (iOS Gate-221 rider). */
    @Test
    fun hidingOneKindOfAMixedDayLeavesTheOtherInItsLabel() {
        val model = bed().model()
        model.assertShowing(CalendarEntryKind.TRAVELING_CART, listOf(5, 7, 12, 14, 19, 21, 26, 28))
        model.choose("Hide Traveling Cart", "Traveling Cart")
        model.state.assertEventually("Spring 5, Friday: Krobus's special" to listOf(CalendarEntryKind.KROBUS_SPECIAL)) {
            it.cells[4].label to it.cells[4].kinds
        }
        assertFalse(model.state.value.cells[4].label.contains("Traveling Cart"))
    }

    /** A festival's cell names the festival by its name, and each closed shop (the implementer's case). */
    @Test
    fun aFestivalCellNamesTheFestivalAndTheClosedShops() {
        val named = FestivalTables.of(CalendarEngineTest.Fixtures.festivals.map { it.copy(name = it.id.uppercase()) })
        val model = bed().model(festivals = named)
        model.state.assertEventually("Spring 13, Saturday: SHUT-FEST; Tuesday Shop closed; Festival Shop closed") {
            it.cells.getOrNull(12)?.label
        }
    }

    // Coming back to the screen

    /**
     * A filter saved by another copy of the list (the same list id) is what the model shows. iOS re-reads on
     * appearance; this model observes the saved entry. The bar and back titles are ASV-506's.
     */
    @Test
    fun appearingAgainRereadsAFilterSavedElsewhere() {
        val bed = bed()
        val model = bed.model()
        model.assertShowing(CalendarEntryKind.FESTIVAL, listOf(13, 24))
        val elsewhere = ListDisplayOptionsMenu.saved(listId = "calendar", store = bed.displayOptions)
        elsewhere.update { it.copy(extras = mapOf("filter.festival" to "off")) }
        model.assertShowing(CalendarEntryKind.FESTIVAL, emptyList(), "the model kept its old filters")
        assertEquals(false, model.menu.sections.single { it.title == "Festivals" }.choices.first().isOn)
    }

    // The Calendar's "Festivals" row (iOS FestivalViewModelTests)

    @Test
    fun theCalendarsFestivalsRowNamesTheNextAndOpensTheList() {
        val bed = bed(Season.SUMMER, 6)
        val model = bed.festivalModel()
        model.state.assertEventually("Next: Luau · in 5 days") { it.festivalsSubtitle }
        model.showFestivals()
        assertEquals(1, bed.festivalListsOpened)
        assertEquals(FestivalsListModel.SCREEN_TITLE, CalendarModel.FESTIVALS_TITLE)
    }

    // The implementer's cases

    /** With no farm the model counts from the new-farm date (Spring 1, year 1) and names no farm. */
    @Test
    fun withNoFarmTheModelCountsFromTheNewFarmDate() {
        val bed = bed()
        val model = bed.model(festivals = FestivalFixtures.tables, farm = flowOf(null))
        model.state.assertEventually(Triple(null, "Spring · Year 1", "Next: Egg Festival · in 12 days")) {
            if (it.isLoaded) Triple(it.farmId, it.monthTitle, it.festivalsSubtitle) else null
        }
        assertEquals(listOf(1), model.state.value.todayDays)
        val onFarm = bed.model()
        onFarm.state.assertEventually(bed.farmBed.farm) { it.farmId }
    }

    @Test
    fun upcomingNamesTheNextSevenDaysThatHaveSomethingOn() {
        val model = bed().model()
        model.state.assertEventually(listOf(5, 7, 9, 10, 11), "days 6 and 8 have nothing on") { s ->
            s.upcoming.map { it.day.day }
        }
        val first = model.state.value.upcoming.first()
        assertEquals("Spring 5 · Friday", first.title)
        assertEquals("Traveling Cart, Krobus's special", first.subtitle)
        assertEquals("spring-5-1", first.id)
        assertEquals("Tuesday Shop closed", model.state.value.upcoming[2].subtitle)
        assertEquals("Queen of Sauce rerun", model.state.value.upcoming[3].subtitle)
    }

    @Test
    fun aPageKeptByTheHolderOpensWhereItWas() {
        val bed = bed()
        val model = CalendarModel(
            CalendarEngineTest.Fixtures.engine(), FestivalFixtures.tables, CalendarTestBed.NOTED_SHOPS,
            CalendarTestBed.NOTED_EVENTS, CalendarTestBed::itemName, bed.farmBed.store, bed.displayOptions,
            room.scope(Dispatchers.Default), pagedTo = CalendarMonth(Season.FALL, 1),
        )
        model.state.assertEventually(Triple("Fall · Year 1", true, emptyList<Int>())) {
            if (it.isLoaded) Triple(it.monthTitle, it.isPagedAway, it.todayDays) else null
        }
        assertFalse(model.followsFarm)
    }
}
