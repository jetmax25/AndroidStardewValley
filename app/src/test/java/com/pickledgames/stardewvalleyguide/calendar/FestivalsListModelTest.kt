package com.pickledgames.stardewvalleyguide.calendar

import android.app.Application
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-502: [FestivalsListModel] over a Room `FarmStore` and [FestivalFixtures]. Ports iOS `FestivalViewModelTests`
 * (`CalendarFeatureTests/FestivalViewModelTests.swift:14-99` at `034ccf35`) by name; the detail, prize shop and
 * Calendar-row cases are ASV-503's and ASV-504's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FestivalsListModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private fun bed(season: Season = Season.SPRING, day: Int = 4, year: Int = 1) =
        FestivalTestBed(room, "festivals-list-test", season to day, year)

    private fun FestivalsListModel.assertNames(expected: List<String>, message: String = "") =
        state.assertEventually(expected, message) { s -> if (s.isLoaded) s.rows.map { it.name } else null }

    private fun FestivalsListModel.assertFirst(name: String, subtitle: String) =
        state.assertEventually(name to subtitle) { s -> s.rows.firstOrNull()?.let { it.name to it.subtitle } }

    @Test
    fun theNextFestivalComesFirstWithItsCountdown() {
        val bed = bed(Season.SPRING, 1)
        val model = bed.festivalList()
        model.assertNames(listOf("Egg Festival", "Desert Festival", "Luau", "Trout Derby", "Feast of the Winter Star"))
        assertEquals(
            listOf(
                "Spring 13 · in 12 days", "Spring 15–17 · in 14 days", "Summer 11 · in 38 days",
                "Summer 20–21 · in 47 days", "Winter 25 · in 108 days",
            ),
            model.state.value.rows.map { it.subtitle },
        )
        // From summer 12: the Luau has passed, so the Trout Derby is next and the spring ones are next year's.
        bed.setDate(Season.SUMMER, 12)
        model.assertNames(listOf("Trout Derby", "Feast of the Winter Star", "Egg Festival", "Desert Festival", "Luau"))
        assertEquals("Summer 20–21 · in 8 days", model.state.value.rows.first().subtitle)
        assertEquals("Summer 11 · Next year, in 111 days", model.state.value.rows.last().subtitle)
    }

    @Test
    fun theCountdownCrossesASeasonAndTheYear() {
        // Fall 20 → Winter 25: 8 days left of fall, then 25.
        val bed = bed(Season.FALL, 20)
        val model = bed.festivalList()
        model.assertFirst("Feast of the Winter Star", "Winter 25 · in 33 days")
        // Winter 27 → next year's Spring 13: 1 day of winter, then 13.
        bed.setDate(Season.WINTER, 27)
        model.assertFirst("Egg Festival", "Spring 13 · Next year, in 14 days")
        // The day before and the day itself.
        bed.setDate(Season.SPRING, 12, year = 2)
        model.assertFirst("Egg Festival", "Spring 13 · Tomorrow")
        bed.setDate(Season.SPRING, 13, year = 2)
        model.assertFirst("Egg Festival", "Spring 13 · Today")
    }

    @Test
    fun aFestivalOfSeveralDaysIsTodayOnEachOfThem() {
        val bed = bed(Season.SPRING, 16)
        val model = bed.festivalList()
        model.assertFirst("Desert Festival", "Spring 15–17 · Today")
        bed.setDate(Season.SPRING, 18)
        model.state.assertEventually("Desert Festival", "a festival over is next year's") { it.rows.lastOrNull()?.name }
    }

    @Test
    fun hidePastDropsThisYearsEndedFestivalsAndIsSavedDeviceWide() {
        val bed = bed(Season.SPRING, 14)
        val model = bed.festivalList()
        model.state.assertEventually(true) { s -> s.rows.any { it.name == "Egg Festival" } }
        val section = model.menu.sections.single { it.key == FestivalsListModel.PAST_SECTION_KEY }
        section.choices.single { it.title == FestivalsListModel.HIDE_PAST_TITLE }.select()
        model.assertNames(listOf("Desert Festival", "Luau", "Trout Derby", "Feast of the Winter Star"))
        assertEquals(mapOf("hidePast" to "on"), bed.savedExtras("calendar.festivals"))
        // Device-wide: another farm's date, the same store, still hidden (Egg Festival past for it too).
        val other = StoredFarm(99, "Other", FarmContext(day = 12, season = Season.SUMMER, year = 3))
        val elsewhere = FestivalsListModel(
            FestivalFixtures.tables, flowOf(other), bed.displayOptions, room.scope(Dispatchers.Default),
        )
        assertTrue(elsewhere.hidesPast)
        elsewhere.assertNames(listOf("Trout Derby", "Feast of the Winter Star"))
        // Shown again: the key goes.
        model.setHidesPast(false)
        assertEquals(emptyMap<String, String>(), bed.savedExtras("calendar.festivals"))
        model.state.assertEventually(5) { it.rows.size }
        assertFalse(model.hidesPast)
    }

    @Test
    fun aToZAndSearchAndTheNoMatchesWayOut() {
        val bed = bed(Season.SPRING, 1)
        val model = bed.festivalList()
        model.assertNames(listOf("Egg Festival", "Desert Festival", "Luau", "Trout Derby", "Feast of the Winter Star"))
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        model.assertNames(listOf("Desert Festival", "Egg Festival", "Feast of the Winter Star", "Luau", "Trout Derby"))
        model.search.value = "lu"
        model.assertNames(listOf("Luau"))
        model.search.value = "zzz"
        model.state.assertEventually(emptyList<FestivalListRow>() to ListEmptyState.NoMatches) { it.rows to it.emptyState }
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        model.state.assertEventually(5 to null) { it.rows.size to it.emptyState }
    }

    @Test
    fun aRowOpensItsFestival() {
        val bed = bed()
        val model = bed.festivalList()
        model.open("luau")
        assertEquals(listOf("luau"), bed.festivalsShown)
    }

    @Test
    fun withNoFarmTheCountdownsCountFromTheNewFarmDefault() {
        // No current farm: the countdowns count from the new-farm default date (Spring 1, Year 1).
        val model = FestivalsListModel(
            FestivalFixtures.tables, flowOf(null), bed().displayOptions, room.scope(Dispatchers.Default),
        )
        model.assertFirst("Egg Festival", "Spring 13 · in 12 days")
        assertEquals(null, model.state.value.farmId)
    }

    @Test
    fun theStateCarriesTheCurrentFarmsId() {
        val bed = bed()
        val model = bed.festivalList()
        model.state.assertEventually(bed.farm) { s -> if (s.isLoaded) s.farmId else null }
    }

    // Beyond iOS's cases: the menu's shape and the no-matches way out while hiding past festivals.

    @Test
    fun theMenuHasNextFirstAndAZAndThePastSectionButNoCompleted() {
        val model = bed().festivalList()
        val sections = model.menu.sections
        assertEquals(
            listOf(ListDisplayOptionsMenu.SORT_SECTION_KEY, FestivalsListModel.PAST_SECTION_KEY),
            sections.map { it.key },
        )
        assertEquals(listOf("Next first", "A–Z"), sections[0].choices.map { it.title })
        assertEquals("Next", sections[0].choices[0].shortTitle)
        val past = sections[1]
        assertEquals("Past festivals", past.title)
        assertEquals(listOf("Show past festivals", "Hide past festivals"), past.choices.map { it.title })
        assertEquals(listOf("Show", "Hide"), past.choices.map { it.shortTitle })
        assertEquals(listOf(true, false), past.choices.map { it.isOn })
        assertEquals(listOf(true, false), past.choices.map { it.isDefault })
        model.setHidesPast(true)
        assertEquals(
            listOf(false, true),
            model.menu.sections.single { it.key == FestivalsListModel.PAST_SECTION_KEY }.choices.map { it.isOn },
        )
    }

    @Test
    fun hidingEveryFestivalIsNoMatchesAndTheWayOutShowsThemAgain() {
        // Winter 26: every fixture festival has passed this year.
        val bed = bed(Season.WINTER, 26)
        val model = bed.festivalList()
        model.assertNames(listOf("Egg Festival", "Desert Festival", "Luau", "Trout Derby", "Feast of the Winter Star"))
        model.setHidesPast(true)
        model.state.assertEventually(0 to ListEmptyState.NoMatches) { it.rows.size to it.emptyState }
        model.resolve(ListEmptyState.NoMatches)
        model.state.assertEventually(5 to false) { it.rows.size to it.hidesPast }
        assertEquals(emptyMap<String, String>(), bed.savedExtras("calendar.festivals"))
    }
}
