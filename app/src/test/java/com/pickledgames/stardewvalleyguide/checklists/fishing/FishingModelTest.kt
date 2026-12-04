package com.pickledgames.stardewvalleyguide.checklists.fishing

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.QualityStats
import com.pickledgames.stardewvalleyguide.guidedata.StatRow
import com.pickledgames.stardewvalleyguide.guidedata.TimeRange
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [FishingModel] (ASV-206) over a Room in-memory [FarmStore] (real tables) and a real [ListDisplayOptionsStore]: the
 * model cases of iOS `FishingFeatureTests`, `FishingDisplayOptionsTests` and `FishingContentTests` at `034ccf35`
 * (`Packages/FishingFeature/Tests/FishingFeatureTests/`), each named after the iOS case it ports. Fixture rows are
 * iOS's `SortLoader` fish, with their real ids and windows; the real-data cases read the committed `Fish.json`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FishingModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val store = FarmStore(
        farmDao, trackerDao, context.getSharedPreferences("fishing-model-farm", Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )
    private val preferences = context.getSharedPreferences("fishing-model-options", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** A co-op farm's players: writes ask the real [CoopPlayers] at write time (ASV-412). */
    private val coop = CoopTestPlayers(
        store,
        context.getSharedPreferences("fishing-model-coop", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        CoroutineScope(Dispatchers.Unconfined),
    )
    private val displayOptions = ListDisplayOptionsStore(preferences)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))

    private val realRows: List<FishRow> by lazy { runBlocking { GuideDataTestFiles.guideData().fish().rows } }

    @After
    fun close() = db.close()

    // The bed

    private fun fishRow(
        name: String,
        id: String,
        times: List<TimeRange> = listOf(TimeRange(6, 26)),
        locations: List<String> = listOf("Ocean"),
        seasons: List<String> = listOf("spring", "summer", "fall", "winter"),
        weather: String = "any",
    ) = FishRow(
        id = id, itemId = id, name = name, description = "", seasons = seasons, locations = locations,
        times = times, weather = weather, behavior = "dart", difficulty = 30, fishingLevel = 0, xp = 10,
        legendary = false, stats = QualityStats(null, null, null, null),
    )

    /** iOS `SortLoader`: every season; windows and ids are the real ones. */
    private val sortRows = listOf(
        fishRow("Tuna", "(O)130", listOf(TimeRange(6, 19))),
        fishRow("Pufferfish", "(O)128", listOf(TimeRange(12, 16))),
        fishRow("Anchovy", "(O)129"),
        fishRow("Goby", "(UNSOURCED)Goby", locations = listOf("Forest River")),
    )

    private fun model(rows: List<FishRow> = sortRows, season: Season = Season.SPRING, allSeasons: Boolean = true) =
        FishingModel(rows, store, displayOptions, season).also { if (allSeasons) it.chooseSeason(null) }

    private fun real(season: Season = Season.SPRING, allSeasons: Boolean = true) = model(realRows, season, allSeasons)

    private fun caught(model: FishingModel) = runBlocking { model.caught(farm).first() }
    private fun state(model: FishingModel) = runBlocking { model.state(farm).first() }
    private fun shown(model: FishingModel) = state(model).shownNames
    private fun toggle(model: FishingModel, id: String) = runBlocking { model.toggle(farm, id) }

    private fun section(model: FishingModel, key: String) = model.menu.sections.first { it.key == key }
    private fun choose(model: FishingModel, key: String, title: String) =
        section(model, key).choices.first { it.title == title }.select()

    /** The titles of every section's choice that is on, in the menu's order (iOS `marked`). */
    private fun marked(model: FishingModel) = model.menu.sections.mapNotNull { s -> s.choices.firstOrNull { it.isOn }?.title }

    // Frozen ids

    @Test
    fun theListIdExtrasKeysAndPlaceholderArePinned() {
        assertEquals("fishing", FishingModel.LIST_ID)
        assertEquals("timeOfDay", FishingModel.TIME_OF_DAY_EXTRA)
        assertEquals("location", FishingModel.LOCATION_EXTRA)
        assertEquals("weather", FishingModel.WEATHER_EXTRA)
        assertEquals("Search fish", FishingModel.PLACEHOLDER)
        assertEquals(listOf("Season", "Completed"), FishingModel.PILL_SECTIONS)
    }

    // Real data (the ticket's counts)

    /** iOS `testCatfishAndRainOnlyFishVisibleInDefaultFishList`. */
    @Test
    fun allSeasonsListsEvery77Fish() {
        val visible = shown(real())
        assertEquals(77, visible.size)
        assertEquals(realRows.size, visible.size)
        for (name in listOf("Goby", "Sea Jelly", "River Jelly", "Cave Jelly", "Catfish", "Eel", "Shad", "Walleye", "Red Snapper")) {
            assertTrue("$name hidden in the default fish list", name in visible)
        }
    }

    /** The ticket: Spring shows the `Fish.json` rows with `spring`, counted here (51). */
    @Test
    fun springShowsEveryFishWithSpring() {
        val expected = realRows.filter { "spring" in it.seasons }.map { it.name }
        assertEquals(51, expected.size)
        val model = real(Season.SPRING, allSeasons = false)
        assertEquals(Season.SPRING, model.seasonFilter.value)
        assertEquals(expected.toSet(), shown(model).toSet())
        assertEquals(51, shown(model).size)
    }

    /** iOS `testEverySeasonListsEveryFishAvailableInIt` and `testYearRoundFishAppearInEverySeason`. */
    @Test
    fun everySeasonListsEveryFishAvailableInIt() {
        val model = real()
        for (season in Season.entries) {
            model.chooseSeason(season)
            val expected = realRows.filter { season.raw in it.seasons }.map { it.name }.toSet()
            assertEquals("$season", expected, shown(model).toSet())
            for (fish in listOf("Bream", "Chub", "Largemouth Bass", "Woodskip")) assertTrue("$fish in $season", fish in shown(model))
        }
    }

    /** iOS `testSeasonFilterStillHidesOutOfSeasonFish`. */
    @Test
    fun seasonFilterStillHidesOutOfSeasonFish() {
        val model = real(Season.WINTER, allSeasons = false)
        assertFalse("Sunfish is spring/summer only", "Sunfish" in shown(model))
        assertTrue("Lingcod is a winter fish", "Lingcod" in shown(model))
    }

    /** The ticket: Rainy keeps `any` and `rainy` fish, 74 = 68 + 6 over all seasons. iOS `testTheRealListCountsMatchTheData`. */
    @Test
    fun rainyKeepsAnyAndRainyFish() {
        val model = real()
        choose(model, FishingModel.WEATHER_SECTION_KEY, "Rainy")
        val any = realRows.count { it.weather == "any" }
        val rainy = realRows.count { it.weather == "rainy" }
        assertEquals(68, any)
        assertEquals(6, rainy)
        assertEquals(any + rainy, shown(model).size)
        assertEquals(74, shown(model).size)
        choose(model, FishingModel.WEATHER_SECTION_KEY, "Sunny")
        assertEquals(71, shown(model).size)
    }

    // Sort

    /** iOS `testInGameOrderListsPufferfishBeforeAnchovyBeforeTuna`. */
    @Test
    fun inGameOrderListsPufferfishBeforeAnchovyBeforeTuna() {
        assertEquals(listOf("Pufferfish", "Anchovy", "Tuna", "Goby"), shown(model()))
    }

    /** iOS `testAToZListsAnchovyBeforePufferfish`. */
    @Test
    fun aToZListsAnchovyBeforePufferfish() {
        val model = model()
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        assertEquals(listOf("Anchovy", "Goby", "Pufferfish", "Tuna"), shown(model))
    }

    /** iOS `testRealFishRunInGameOrderWithUnnumberedFishLast`. */
    @Test
    fun realFishRunInGameOrderWithUnnumberedFishLast() {
        val names = shown(real())
        assertEquals(listOf("Pufferfish", "Anchovy", "Tuna"), names.take(3))
        assertEquals(listOf("Cave Jelly", "Goby", "River Jelly", "Sea Jelly"), names.takeLast(4))
    }

    // Completed

    /** iOS `testHideCompletedDropsAnchovyAndShowingBringsItBack`. */
    @Test
    fun hideCompletedDropsAnchovyAndShowingBringsItBack() {
        val model = model()
        toggle(model, "(O)129")
        model.menu.update { it.copy(showCompleted = false) }
        assertEquals(listOf("Pufferfish", "Tuna", "Goby"), shown(model))
        model.menu.update { it.copy(showCompleted = true) }
        assertEquals(listOf("Pufferfish", "Anchovy", "Tuna", "Goby"), shown(model))
    }

    /** The ticket: catching Pufferfish writes `fish` / `(O)128` for the host. iOS `testToggleFlipsCompletion`. */
    @Test
    fun catchingPufferfishWritesFishDomainUnderItsFishJsonId() {
        val model = real()
        assertFalse(state(model).fish("(O)128")!!.isCompleted)
        toggle(model, "(O)128")
        val rows = trackerDao.allRows(farm).filter { it.completed }
        assertEquals(listOf("${TrackerDomains.FISH}/(O)128"), rows.map { "${it.domain}/${it.entityId}" })
        assertEquals("", rows.single().playerId)
        assertTrue(state(model).fish("(O)128")!!.isCompleted)
        assertEquals(setOf("(O)128"), caught(model))
        toggle(model, "(O)128")
        assertTrue(caught(model).isEmpty())
    }

    /** Per-player: another player's catch is not the host's. */
    @Test
    fun theFishDomainIsPerPlayer() {
        val host = model()
        val farmhand = FishingModel(sortRows, store, displayOptions, Season.SPRING, coop.farmhandViewed(farm, "farmhand-1"))
        runBlocking { farmhand.toggle(farm, "(O)128") }
        assertTrue(caught(host).isEmpty())
        assertEquals(setOf("(O)128"), caught(farmhand))
    }

    /** iOS `testCurrentReadsTheFullListWhileHideCompletedHasRemovedTheRow` and `testCurrentIgnoresTheOtherFiltersToo`. */
    @Test
    fun aFishIsReadWhateverHidesIt() {
        val model = model()
        model.menu.update { it.copy(showCompleted = false) }
        toggle(model, "(O)129")
        assertFalse("Anchovy" in shown(model))
        assertTrue(state(model).fish("(O)129")!!.isCompleted)

        choose(model, FishingModel.TIME_OF_DAY_SECTION_KEY, "Night (9pm–2am)")
        choose(model, FishingModel.LOCATION_SECTION_KEY, "River")
        model.chooseSeason(Season.WINTER)
        assertTrue(model.detail("(O)129", caught(model))!!.fish.isCompleted)
    }

    // Time of day, through the menu

    /** iOS `testAFishOutsideTheRangeIsAbsent`. */
    @Test
    fun aFishOutsideTheRangeIsAbsent() {
        val model = model()
        choose(model, FishingModel.TIME_OF_DAY_SECTION_KEY, "Night (9pm–2am)")
        assertFalse("12pm-4pm", "Pufferfish" in shown(model))
        assertTrue("6am-2am", "Anchovy" in shown(model))
    }

    // Season

    /** iOS `testFollowFarmSeasonMovesTheFilterWhenTheFarmsSeasonChanged` (Anchovy is spring and fall). */
    @Test
    fun followFarmSeasonMovesTheFilterWhenTheFarmsSeasonChanged() {
        val rows = listOf(fishRow("Anchovy", "(O)129", seasons = listOf("spring", "fall")))
        val model = model(rows, Season.SPRING, allSeasons = false)
        assertEquals(listOf("Anchovy"), shown(model))

        model.followFarmSeason(Season.SUMMER)

        assertEquals(Season.SUMMER, model.seasonFilter.value)
        assertEquals(Season.SUMMER, model.farmSeason.value)
        assertEquals(emptyList<String>(), shown(model))
    }

    /** iOS `testAChoiceSurvivesAReturnWhileTheSeasonStaysPut`: the ticket's "not a return to the list". */
    @Test
    fun aChoiceSurvivesAReturnWhileTheSeasonStaysPut() {
        val model = model(season = Season.SUMMER, allSeasons = false)
        model.chooseSeason(null)
        model.followFarmSeason(Season.SUMMER)
        assertNull(model.seasonFilter.value)
        assertEquals("All seasons", model.seasonTitle)
    }

    /** iOS `testANewSeasonReplacesAChoice`. */
    @Test
    fun aNewSeasonReplacesAChoice() {
        val model = model(season = Season.SUMMER, allSeasons = false)
        model.chooseSeason(null)
        model.followFarmSeason(Season.FALL)
        assertEquals(Season.FALL, model.seasonFilter.value)
        assertEquals("Fall", model.seasonTitle)
    }

    /** iOS `testAFreshViewModelStartsOnTheFarmSeasonAndShowsOnlyThatSeasonsFish`: 61 winter fish. */
    @Test
    fun aFreshModelStartsOnTheFarmSeason() {
        val model = real(Season.WINTER, allSeasons = false)
        assertEquals(Season.WINTER, model.seasonFilter.value)
        assertEquals(realRows.count { "winter" in it.seasons }, shown(model).size)
        assertEquals(61, shown(model).size)
        assertTrue(state(model).fish.all { Season.WINTER in it.seasons })
    }

    // Menu

    /** iOS `testThePillsAreSeasonAndMissingAllAndTheSheetHoldsTheRest` and `testTheButtonCountsLocationAndTimeOfDayChangedInTheSheet`. */
    @Test
    fun thePillsAreSeasonAndMissingAllAndTheSheetHoldsTheRest() {
        val model = model(season = Season.SUMMER, allSeasons = false)
        val layout = model.menu.layout(FishingModel.PILL_SECTIONS)

        assertEquals(listOf("Season", "Completed"), layout.pills.map { it.key })
        assertEquals(
            listOf(listOf("All", "Spring", "Summer", "Fall", "Winter"), listOf("Missing", "All")),
            layout.pills.map { s -> s.choices.map { it.shortTitle } },
        )
        assertEquals(listOf("Sort", "Location", "Weather", "Time of day"), layout.sheet.map { it.title })
        assertEquals(
            listOf(
                listOf("In-game order", "A–Z"),
                listOf("All locations", "Ocean", "River", "Lake", "Other"),
                listOf("Any", "Sunny", "Rainy"),
                listOf("Any time", "Morning (6am–12pm)", "Afternoon (12pm–5pm)", "Evening (5pm–9pm)", "Night (9pm–2am)"),
            ),
            layout.sheet.map { s -> s.choices.map { it.title } },
        )
        assertEquals(
            listOf("Any", "Morning", "Midday", "Evening", "Night"),
            section(model, FishingModel.TIME_OF_DAY_SECTION_KEY).choices.map { it.shortTitle },
        )
        assertEquals(listOf("In-game order", "Show completed", "Summer", "All locations", "Any", "Any time"), marked(model))

        // Each section's default: the farm's season, All locations, Any, Any time.
        val extras = listOf("Season", "Location", "Weather", "Time of day").map { section(model, it).fallback?.title }
        assertEquals(listOf("Summer", "All locations", "Any", "Any time"), extras)
        assertEquals(0, layout.changedCount)

        choose(model, FishingModel.LOCATION_SECTION_KEY, "Lake")
        choose(model, FishingModel.TIME_OF_DAY_SECTION_KEY, "Evening (5pm–9pm)")
        model.chooseSeason(Season.WINTER)
        assertEquals("the season is a pill row and never counts", 2, model.menu.layout(FishingModel.PILL_SECTIONS).changedCount)
    }

    /** iOS `testEachWeatherChoiceCarriesItsIconAndItsWord`. */
    @Test
    fun eachWeatherChoiceCarriesItsIconAndItsWord() {
        val weather = section(model(), FishingModel.WEATHER_SECTION_KEY)
        assertEquals(listOf("Any", "Sunny", "Rainy"), weather.choices.map { it.title })
        assertEquals(listOf(null, "Sunny", "Rainy"), weather.choices.map { it.icon })
        assertEquals(listOf("Any", "Sunny", "Rainy"), weather.choices.map { it.shortTitle })
    }

    /**
     * The ticket: the saved entry is `fishing` with extras `timeOfDay`, `location`, `weather` and no season. iOS
     * `testEveryChoiceSurvivesANewScreenButTheSeason`.
     */
    @Test
    fun everyChoiceIsSavedUnderFishingButTheSeason() {
        val model = model(season = Season.SPRING, allSeasons = false)
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        choose(model, ListDisplayOptionsMenu.COMPLETED_SECTION_KEY, "Hide completed")
        model.chooseSeason(Season.FALL)
        choose(model, FishingModel.TIME_OF_DAY_SECTION_KEY, "Evening (5pm–9pm)")
        choose(model, FishingModel.LOCATION_SECTION_KEY, "River")
        choose(model, FishingModel.WEATHER_SECTION_KEY, "Rainy")

        assertEquals(setOf("fishing"), preferences.all.keys)
        val entry = JSONObject(preferences.getString("fishing", null)!!)
        assertFalse("season" in entry.toString().lowercase())
        assertEquals(
            ListDisplayOptions(
                sort = ListSort.ALPHABETICAL, showCompleted = false,
                extras = mapOf("timeOfDay" to "evening", "location" to "river", "weather" to "rainy"),
            ),
            displayOptions.options("fishing"),
        )

        val second = model(season = Season.SPRING, allSeasons = false)
        assertEquals(listOf("A–Z", "Hide completed", "Spring", "River", "Rainy", "Evening (5pm–9pm)"), marked(second))
    }

    /** iOS `testASavedAfternoonLoadsAsAfternoon`. */
    @Test
    fun aSavedAfternoonLoadsAsAfternoon() {
        displayOptions.save(ListDisplayOptions(extras = mapOf("timeOfDay" to "afternoon")), "fishing")
        val model = model()
        assertTrue("Afternoon (12pm–5pm)" in marked(model))
        assertEquals("afternoon", model.menu.options.value.extras["timeOfDay"])
        assertEquals(1, model.menu.layout(FishingModel.PILL_SECTIONS).changedCount)
    }

    /** iOS `testAnUnknownStoredChoiceFallsBackToItsDefault`. */
    @Test
    fun anUnknownStoredChoiceFallsBackToItsDefault() {
        displayOptions.save(
            ListDisplayOptions(extras = mapOf("timeOfDay" to "dusk", "location" to "pond", "weather" to "snowy")),
            "fishing",
        )
        val model = model()
        assertEquals(listOf("Pufferfish", "Anchovy", "Tuna", "Goby"), shown(model))
        assertEquals(FishFilterChoices(), model.filters)
    }

    /** iOS `testAChoiceRepaintsTheWindowAndMarksItself`, on the model. */
    @Test
    fun choicesNarrowTheListAndAllDoneFollows() {
        val model = model()
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        assertEquals(listOf("Anchovy", "Goby", "Pufferfish", "Tuna"), shown(model))
        toggle(model, "(O)129")
        model.menu.update { it.copy(showCompleted = false) }
        assertEquals(listOf("Goby", "Pufferfish", "Tuna"), shown(model))
        choose(model, FishingModel.TIME_OF_DAY_SECTION_KEY, "Night (9pm–2am)")
        assertEquals("Tuna ends at 7pm, Pufferfish at 4pm", listOf("Goby"), shown(model))
        choose(model, FishingModel.LOCATION_SECTION_KEY, "Ocean")
        assertEquals(emptyList<String>(), shown(model))
        assertEquals(ListEmptyState.AllDone, state(model).emptyState)
    }

    // Empty state

    /** iOS `testAWeatherThatLeavesNothingCountsAsAFilter`. */
    @Test
    fun aWeatherThatLeavesNothingCountsAsAFilter() {
        val model = model(listOf(fishRow("Sunfish", "(O)145", weather = "sunny")))
        choose(model, FishingModel.WEATHER_SECTION_KEY, "Rainy")
        assertEquals(emptyList<String>(), shown(model))
        assertEquals(ListEmptyState.NoMatches, model.emptyState(caught(model)))
        assertEquals(ListEmptyState.NoMatches, state(model).emptyState)
    }

    /** A season alone is a filter: Anchovy is not a summer fish. */
    @Test
    fun aSeasonThatLeavesNothingCountsAsAFilter() {
        val model = model(listOf(fishRow("Anchovy", "(O)129", seasons = listOf("spring", "fall"))), Season.SUMMER, allSeasons = false)
        assertEquals(ListEmptyState.NoMatches, state(model).emptyState)
    }

    /** iOS `testFiltersThatMatchNothingSaySoAndTheTapClearsThem`: to All seasons and every default; Hide completed stays. */
    @Test
    fun clearFiltersGoesToAllSeasonsAndEveryDefault() {
        val model = model(season = Season.SUMMER, allSeasons = false)
        model.menu.update { it.copy(showCompleted = false) }
        choose(model, FishingModel.TIME_OF_DAY_SECTION_KEY, "Morning (6am–12pm)")
        choose(model, FishingModel.LOCATION_SECTION_KEY, "Lake")
        assertEquals(ListEmptyState.NoMatches, state(model).emptyState)

        model.clearFilters()

        assertEquals(listOf("Pufferfish", "Anchovy", "Tuna", "Goby"), shown(model))
        assertEquals(listOf("In-game order", "Hide completed", "All seasons", "All locations", "Any", "Any time"), marked(model))
        assertEquals(emptyMap<String, String>(), displayOptions.options("fishing").extras)
        assertFalse(model.filters.isActive)
    }

    /** iOS `testASearchThatMatchesNothingShowsNoMatches...`: the search alone is NoMatches; the filters stay. */
    @Test
    fun aSearchThatMatchesNothingIsNoMatches() {
        val model = model()
        choose(model, FishingModel.LOCATION_SECTION_KEY, "River")
        assertEquals(listOf("Goby"), shown(model))
        model.search.value = "tuna"
        assertEquals(emptyList<String>(), shown(model))
        assertEquals(ListEmptyState.NoMatches, state(model).emptyState)
        model.search.value = "go"
        assertEquals(listOf("Goby"), shown(model))
        assertEquals(listOf("Goby"), model.fish(caught(model), "GOB").map { it.name })
        assertEquals("river", displayOptions.options("fishing").extras["location"])
    }

    // Detail

    private fun row(name: String) = realRows.first { it.name == name }

    /** iOS `testTheDetailListsBothWindowsOfATwoWindowFish` and `testTheDetailWrapsHoursPastMidnight`, on Albacore. */
    @Test
    fun theDetailListsEveryCatchWindow() {
        val detail = real().detail(row("Albacore").id, emptySet())!!
        assertEquals(listOf("6:00 AM - 11:00 AM", "6:00 PM - 2:00 AM"), detail.timeLines)
        assertEquals("Time: 6:00 AM to 11:00 AM, 6:00 PM to 2:00 AM", detail.timeAccessibilityLabel)
        assertEquals("Fall, Winter", detail.line)
        assertEquals("1:00 PM", FishingModel.hourText(13))
        assertEquals("12:00 AM", FishingModel.hourText(24))
        assertEquals("12:00 PM", FishingModel.hourText(12))
    }

    /** iOS `testTheTopIsTheHeaderThenTheWeatherBesideTheStats` and `testARainFishShowsOnlyRain`. */
    @Test
    fun theDetailSaysItsWeathersStatsLocationsAndFacts() {
        val pufferfish = real().detail("(O)128", emptySet())!!
        assertEquals("Summer", pufferfish.line)
        assertEquals(listOf("Sunny" to "Sunny"), pufferfish.weathers)
        // Fish.json has no iridium energy or health, so that quality is left out.
        assertEquals(
            listOf(
                FishStatRow(FishStatRow.Quality.NORMAL, 200, -100, 0),
                FishStatRow(FishStatRow.Quality.SILVER, 250, -140, 0),
                FishStatRow(FishStatRow.Quality.GOLD, 300, -180, 0),
            ),
            pufferfish.statRows,
        )
        assertEquals(listOf(null, "Silver_Icon", "Gold_Icon"), pufferfish.statRows.map { it.qualityIcon })
        assertEquals(listOf("Ocean", "Ginger Island Ocean"), pufferfish.locations)
        assertEquals(
            listOf("Fishing Level" to "0", "Behavior" to "floater", "Difficulty" to "80", "XP" to "29"),
            pufferfish.facts,
        )
        assertEquals("Inflates when threatened.", pufferfish.description)
        assertTrue(pufferfish.pictures.isEmpty())

        val catfish = real().detail(row("Catfish").id, emptySet())!!
        assertEquals(listOf("Rainy" to "Rainy"), catfish.weathers)
        val bream = real().detail(row("Bream").id, emptySet())!!
        assertEquals(listOf("Sunny" to "Sunny", "Rainy" to "Rainy"), bream.weathers)
    }

    /** iOS `testAFishWithNoDescriptionHasNoDescriptionPlank`, and "—" for no location. */
    @Test
    fun aBlankDescriptionIsNoneAndNoLocationIsADash() {
        val bare = fishRow("Nothing", "(O)1", locations = emptyList()).copy(description = " ")
        val detail = model(listOf(bare)).detail("(O)1", emptySet())!!
        assertNull(detail.description)
        assertEquals(listOf("—"), detail.locations)
        assertTrue(detail.statRows.isEmpty())
    }

    /**
     * The ticket: each of the 5 legendary fish names both pictures (`Map_<Name>`, `<Name>_Location`, spaces → `_`)
     * and each resolves through [SpriteResolver], not the fallback. iOS `testALegendaryFishShowsItsTwoLocationPictures...`.
     */
    @Test
    fun everyLegendaryFishNamesTwoPicturesThatResolve() {
        val model = real()
        val legendary = realRows.filter { it.legendary }
        assertEquals(listOf("Crimsonfish", "Angler", "Legend", "Mutant Carp", "Glacierfish"), legendary.map { it.name })
        for (fish in legendary) {
            val detail = model.detail(fish.id, emptySet())!!
            val asset = fish.name.replace(' ', '_')
            assertEquals(listOf("Map_$asset", "${asset}_Location"), detail.pictures.map { it.asset })
            assertEquals(
                listOf("Map showing where to catch ${fish.name}", "Where to stand to catch ${fish.name}"),
                detail.pictures.map { it.accessibilityLabel },
            )
            for (picture in detail.pictures) {
                val id = SpriteResolver.find(context, picture.asset)
                assertNotNull("${picture.asset} has no sprite", id)
                assertTrue(SpriteResolver.resolve(context, picture.asset) != SpriteResolver.FALLBACK)
            }
        }
    }

    /** iOS `testAMissingPictureIsNoRowAndAnOrdinaryFishAsksForNone`, model half: an ordinary fish names none. */
    @Test
    fun anOrdinaryFishNamesNoPicture() {
        assertTrue(real().detail(row("Bream").id, emptySet())!!.pictures.isEmpty())
        assertNull(real().detail("(O)999999", emptySet()))
    }
}
