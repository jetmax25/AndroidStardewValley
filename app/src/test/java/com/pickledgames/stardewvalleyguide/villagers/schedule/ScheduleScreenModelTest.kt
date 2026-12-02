package com.pickledgames.stardewvalleyguide.villagers.schedule

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleRow
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * ASV-163: iOS `ScheduleFiltersTests`, `ScheduleViewModelTests` and `ScheduleMarriedTests` at `034ccf35`
 * (`Packages/ScheduleFeature/Tests/ScheduleFeatureTests/`), case by case, over the bundled tables read through
 * `FileGuideDataSource`: the filters start from the farm, the choices change the cards, "Show all variants" lists every
 * variant with its label, an alternative group reads "or (game picks)", the sheet offers only this villager's world
 * facts, the search narrows to places, and nothing is saved (G4).
 */
class ScheduleScreenModelTest {

    private fun farm(season: Season, day: Int, year: Int = 1) =
        FarmContext.NEW_FARM_DEFAULT.copy(season = season, day = day, year = year)

    private fun model(villager: String, season: Season = Season.SUMMER, day: Int = 3, spouseId: String? = null) =
        ScheduleScreenModel(villager, villager, ScheduleResolver(SCHEDULES), farm(season, day), spouseId)

    private fun choose(title: String, section: String, model: ScheduleScreenModel) {
        val choice = model.menu.sections.firstOrNull { it.title == section }?.choices?.firstOrNull { it.title == title }
            ?: return fail("no $title in $section")
        choice.select()
    }

    // ScheduleFiltersTests

    /** iOS `testTheDefaultFilterIsTheFarmsSeasonAndWeekday`: a farm on Summer 3 (a Wednesday). */
    @Test
    fun theDefaultFilterIsTheFarmsSeasonAndWeekday() {
        val filters = ScheduleFilters.default(farm(Season.SUMMER, 3))
        assertEquals(Season.SUMMER, filters.season)
        assertEquals(FarmWeekday.WEDNESDAY, filters.weekday)
        assertFalse(filters.rain)
        assertEquals(emptySet<ScheduleFlag>(), filters.flags)
        assertFalse(filters.showAll)
        assertEquals(ScheduleContext(Season.SUMMER, 3, FarmWeekday.WEDNESDAY), filters.context)
    }

    /** iOS `testEveryDayOfTheSeasonMapsToItsWeekday`. */
    @Test
    fun everyDayOfTheSeasonMapsToItsWeekday() {
        assertEquals(FarmWeekday.MONDAY, ScheduleFilters.default(farm(Season.SPRING, 1)).weekday)
        assertEquals(FarmWeekday.SUNDAY, ScheduleFilters.default(farm(Season.FALL, 7)).weekday)
        assertEquals(FarmWeekday.SUNDAY, ScheduleFilters.default(farm(Season.WINTER, 28)).weekday)
        assertEquals(3, ScheduleFilters.default(farm(Season.WINTER, 28, year = 3)).context.year)
    }

    /** Android guard: a farm day of 0 is clamped to 1 (a Monday) before the weekday is read, so nothing throws. */
    @Test
    fun anOutOfRangeFarmDayIsClampedNotThrown() {
        val filters = ScheduleFilters.default(farm(Season.SPRING, 0))
        assertEquals(FarmWeekday.MONDAY, filters.weekday)
        assertEquals(1, filters.farmDay)
    }

    /** iOS `testAnotherSeasonOrWeekdayDropsTheFarmsDay` (D5). */
    @Test
    fun anotherSeasonOrWeekdayDropsTheFarmsDay() {
        var filters = ScheduleFilters.default(farm(Season.SPRING, 4))
        assertEquals(4, filters.context.dayOfMonth)
        filters = filters.copy(weekday = FarmWeekday.FRIDAY)
        assertNull(filters.context.dayOfMonth)
        filters = filters.copy(weekday = FarmWeekday.THURSDAY)
        assertEquals(4, filters.context.dayOfMonth)
        filters = filters.copy(season = Season.FALL)
        assertNull(filters.context.dayOfMonth)
    }

    // ScheduleViewModelTests

    /** iOS `testTheFarmsDayShowsTheVariantThatAppliesAsTimedPlaces`. */
    @Test
    fun theFarmsDayShowsTheVariantThatAppliesAsTimedPlaces() {
        val abigail = model("Abigail")
        assertEquals(listOf("Wednesdays in Spring, Summer & Winter"), abigail.cards.map { it.title })
        assertEquals(
            listOf(
                "6:00 AM — Pierre's General Store", "10:00 AM — Museum and library", "6:00 PM — Graveyard",
                "10:00 PM — Pierre's General Store",
            ),
            abigail.cards.first().lines,
        )
    }

    /** iOS `testRainChangesTheCardsToTheRainPair` (gate G3). */
    @Test
    fun rainChangesTheCardsToTheRainPair() {
        val abigail = model("Abigail")
        choose(ScheduleScreenModel.RAIN_TITLE, ScheduleScreenModel.WEATHER_SECTION_KEY, abigail)
        assertTrue(abigail.filters.rain)
        assertEquals(listOf("Rainy days (option 1)", "Rainy days (option 2)"), abigail.cards.map { it.title })
        assertEquals(listOf(false, true), abigail.cards.map { it.isAlternativeOfPrevious })
        choose(ScheduleScreenModel.DRY_TITLE, ScheduleScreenModel.WEATHER_SECTION_KEY, abigail)
        assertEquals(listOf("Wednesdays in Spring, Summer & Winter"), abigail.cards.map { it.title })
    }

    /** iOS `testSeasonAndWeekdayChoicesChangeTheCards`. */
    @Test
    fun seasonAndWeekdayChoicesChangeTheCards() {
        val abigail = model("Abigail")
        choose("Friday", ScheduleScreenModel.WEEKDAY_SECTION_KEY, abigail)
        assertEquals(listOf("Fridays"), abigail.cards.map { it.title })
        choose("Fall", ScheduleScreenModel.SEASON_SECTION_KEY, abigail)
        assertEquals(Season.FALL, abigail.filters.season)
        assertEquals(listOf("Fridays"), abigail.cards.map { it.title })
        choose("Tuesday", ScheduleScreenModel.WEEKDAY_SECTION_KEY, abigail)
        assertEquals(listOf("Fall"), abigail.cards.map { it.title })
    }

    /** iOS `testShowAllListsEveryVariantWithItsLabel`. */
    @Test
    fun showAllListsEveryVariantWithItsLabel() {
        val abigail = model("Abigail")
        choose(ScheduleScreenModel.SHOW_ALL_TITLE, ScheduleScreenModel.VARIANTS_SECTION_KEY, abigail)
        val all = SCHEDULES.first { it.id == "Abigail" }.variants
        assertEquals(all.map { it.label }, abigail.cards.map { it.title })
        assertEquals(listOf("Rainy days (option 2)"), abigail.cards.filter { it.isAlternativeOfPrevious }.map { it.title })
        choose(ScheduleScreenModel.APPLIES_TITLE, ScheduleScreenModel.VARIANTS_SECTION_KEY, abigail)
        assertEquals(1, abigail.cards.size)
    }

    /** iOS `testTheFactTogglesAreThisVillagersOnly`. */
    @Test
    fun theFactTogglesAreThisVillagersOnly() {
        val sandy = model("Sandy")
        val abigail = model("Abigail")
        assertEquals(listOf(ScheduleFlag.BUS_RESTORED), sandy.flagsPresent)
        assertEquals(listOf(ScheduleFlag.BUS_RESTORED, ScheduleFlag.GREEN_RAIN, ScheduleFlag.MARRIED), abigail.flagsPresent)
        assertEquals(
            listOf("Season", "Weekday", "Weather", "Variants", "Bus repaired", "Green Rain", "Married to Abigail"),
            abigail.menu.sections.map { it.title },
        )
        assertEquals(listOf("Season", "Weekday", "Weather", "Variants", "Bus repaired"), sandy.menu.sections.map { it.title })
    }

    /** iOS `testAFactToggleChangesTheVariant`: world facts are "No / Yes" choices. */
    @Test
    fun aFactToggleChangesTheVariant() {
        val sandy = model("Sandy", Season.SPRING, 15)
        assertEquals(listOf("Any other day"), sandy.cards.map { it.title })
        assertEquals(listOf("6:00 AM — Oasis"), sandy.cards.first().lines)
        choose("Yes", "Bus repaired", sandy)
        assertEquals(listOf("6:00 AM — Oasis", "8:30 AM — Calico Desert", "12:00 AM — Oasis"), sandy.cards.first().lines)
        choose("No", "Bus repaired", sandy)
        assertEquals(listOf("Any other day"), sandy.cards.map { it.title })
    }

    /**
     * iOS `testTogglingEveryFilterSavesNothing` (G4): every choice of every section, toggled. The menu is ASV-165's
     * session-only menu (no list id, no store), so there is nowhere to write; its options never move off the fallback.
     */
    @Test
    fun togglingEveryFilterSavesNothing() {
        val abigail = model("Abigail")
        assertTrue(abigail.menu.isSessionOnly)
        val before = abigail.menu.options.value
        for (section in abigail.menu.sections) {
            for (choice in section.choices) choice.select()
            section.choices.first().select()
        }
        abigail.menu.reload()
        abigail.setSearch("Saloon")
        assertEquals("a schedule filter reached the menu's options", before, abigail.menu.options.value)
        assertEquals(abigail.menu.fallback, abigail.menu.options.value)
    }

    /** iOS `testTheSearchNarrowsToPlacesAndItsEmptyStateClearsIt`. */
    @Test
    fun theSearchNarrowsToPlacesAndItsEmptyStateClearsIt() {
        val abigail = model("Abigail")
        abigail.setSearch("museum")
        assertEquals(listOf("10:00 AM — Museum and library"), abigail.cards.first().lines)
        assertNull(abigail.emptyState)
        abigail.setSearch("volcano")
        assertEquals(emptyList<ScheduleCard>(), abigail.cards)
        assertEquals(ListEmptyState.NoMatches, abigail.emptyState)
        abigail.resolve(ListEmptyState.NoMatches)
        assertEquals("", abigail.search)
        assertEquals(1, abigail.cards.size)
        assertNull(abigail.emptyState)
    }

    /** iOS `testEveryLineIsTwelveHourTime` (gate G3): every line is "h:mm AM|PM — place". */
    @Test
    fun everyLineIsTwelveHourTime() {
        val pattern = Regex("^(1[0-2]|[1-9]):[0-5][0-9] (AM|PM) — .+$")
        for (villager in VILLAGER_IDS) {
            val all = model(villager)
            choose(ScheduleScreenModel.SHOW_ALL_TITLE, ScheduleScreenModel.VARIANTS_SECTION_KEY, all)
            for (line in all.cards.flatMap { it.lines }) assertTrue("$villager: $line", pattern.matches(line))
        }
    }

    /** iOS `testNoRawEnumValueReachesTheChoices`. */
    @Test
    fun noRawEnumValueReachesTheChoices() {
        val raw = (Season.entries.map { it.raw } + FarmWeekday.entries.map { it.raw } + ScheduleFlag.entries.map { it.raw }).toSet()
        val abigail = model("Abigail")
        val words = abigail.menu.sections.flatMap { s -> listOf(s.title) + s.choices.flatMap { listOf(it.title, it.shortTitle) } }
        assertEquals(emptyList<String>(), words.filter { it in raw })
    }

    // ScheduleMarriedTests (iOS SVG-319 gate G8)

    /** iOS `testTheSpouseStartsWithMarriedOn`: Spring 1 is a Monday. */
    @Test
    fun theSpouseStartsWithMarriedOn() {
        val married = model("Abigail", Season.SPRING, 1, spouseId = "Abigail")
        assertTrue(ScheduleFlag.MARRIED in married.filters.flags)
        assertEquals("abigail-married-mondays", married.cards.first().id)
        val single = model("Abigail", Season.SPRING, 1, spouseId = null)
        assertFalse(ScheduleFlag.MARRIED in single.filters.flags)
        assertNotEquals("abigail-married-mondays", single.cards.first().id)
        val marriedToSomeoneElse = model("Abigail", Season.SPRING, 1, spouseId = "Sebastian")
        assertFalse(ScheduleFlag.MARRIED in marriedToSomeoneElse.filters.flags)
    }

    /** iOS `testMarriedIsSetOnlyWhereAVariantNamesIt`: no variant of Pierre's names `married`. */
    @Test
    fun marriedIsSetOnlyWhereAVariantNamesIt() {
        assertFalse(ScheduleFlag.MARRIED in model("Pierre", Season.SPRING, 1, spouseId = "Pierre").filters.flags)
    }

    // Android: the state flow carries the same snapshot

    @Test
    fun theStateFlowCarriesEveryChange() {
        val abigail = model("Abigail")
        abigail.setRain(true)
        abigail.setSearch("saloon")
        val state = abigail.state.value
        assertTrue(state.filters.rain)
        assertEquals("saloon", state.search)
        assertEquals(listOf("Rainy days (option 2)"), state.cards.map { it.title })
        assertEquals("Rainy days (option 2), 2:00 PM — Stardrop Saloon", state.cards.first().accessibilityLabel)
    }

    // ASV-344: the sheet's signal and the kept choices

    /** Every filter choice bumps the menu's session-filter signal once, so an open sheet redraws; the search does not. */
    @Test
    fun everyFilterChoiceRefreshesTheMenu() {
        val abigail = model("Abigail")
        val revision = { abigail.menu.revision.value }
        val steps = listOf<Pair<String, () -> Unit>>(
            "season" to { abigail.setSeason(Season.FALL) },
            "weekday" to { abigail.setWeekday(FarmWeekday.TUESDAY) },
            "rain" to { abigail.setRain(true) },
            "show all" to { abigail.setShowAll(true) },
            "fact" to { abigail.setFlag(ScheduleFlag.BUS_RESTORED, true) },
        )
        for ((name, step) in steps) {
            val before = revision()
            step()
            assertEquals("$name did not refresh the menu", before + 1, revision())
        }
        val before = revision()
        abigail.setSearch("saloon")
        assertEquals(before, revision())
    }

    /**
     * [ScheduleScreenModel.restore] puts back the kept filters whole, the farm date taken at the first open included,
     * over a model loaded on a later day: Spring 11 kept, loaded on Spring 12, still shows the day-11 card. One rebuild,
     * one refresh, nothing written.
     */
    @Test
    fun restorePutsBackTheKeptFiltersAndTheirFarmDate() {
        val kept = model("Abigail", season = Season.SPRING, day = 11)
        val dayEleven = kept.cards.map { it.id }
        val abigail = model("Abigail", season = Season.SPRING, day = 12)
        assertNotEquals(dayEleven, abigail.cards.map { it.id })
        val before = abigail.menu.revision.value
        abigail.restore(kept.filters, "")
        assertEquals(before + 1, abigail.menu.revision.value)
        assertEquals(kept.filters, abigail.filters)
        assertEquals(11, abigail.filters.farmDay)
        assertEquals(FarmWeekday.THURSDAY, abigail.filters.weekday)
        assertEquals(dayEleven, abigail.cards.map { it.id })
        abigail.restore(kept.filters.copy(season = Season.FALL, weekday = FarmWeekday.TUESDAY, rain = true), "")
        assertEquals(listOf("Rainy days (option 1)", "Rainy days (option 2)"), abigail.cards.map { it.title })
        assertEquals(abigail.menu.fallback, abigail.menu.options.value)
    }

    companion object {
        private val guideData = GuideDataTestFiles.guideData()
        val SCHEDULES: List<ScheduleRow> by lazy { runBlocking { VillagerTables(guideData).schedules() } }
        val VILLAGER_IDS: List<String> by lazy { runBlocking { guideData.villagers().rows.map { it.id } } }
    }
}
