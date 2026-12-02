package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CcKey
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-202. Ports of iOS `CommunityCenterDisplayOptionsTests` and the list/bundle-screen cases of
 * `CommunityCenterFeatureTests` (`034ccf35`) name their iOS case. The iOS fixture bundle (Grape, Wood, Parsnip, Melon,
 * Mystery) is rebuilt as [CcBundle]s; the real-table cases read `guidedata/` through [CommunityCenterRooms] over an
 * in-memory Room, with expected counts computed from `Bundles.json`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CommunityCenterListModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmPreferences = context.getSharedPreferences("cc-list-model-farm", Context.MODE_PRIVATE)
    private val farmStore = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), farmPreferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences =
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).also {
            it.edit().clear().commit()
        }
    private val store = ListDisplayOptionsStore(preferences)

    @After
    fun close() = db.close()

    // region iOS fixture

    /** Real ids. In-game order here is neither the stored order nor A–Z. iOS `ids`. */
    private val ids = mapOf(
        "Parsnip" to "(O)24", "Wood" to "(O)388", "Melon" to "(O)254", "Grape" to "(O)398",
        "Wild Horseradish" to "(O)16",
    )

    /** Legacy's fixture, stored out of any order, plus a row with no season. iOS `Rooms.items`. */
    private val fixtureItems: List<Pair<String, List<String>>> = listOf(
        "Grape" to listOf("summer", "fall"),
        "Wood" to listOf("spring", "summer", "fall", "winter"),
        "Parsnip" to listOf("spring"),
        "Melon" to listOf("summer"),
        "Mystery" to emptyList(),
    )

    private fun fixture(
        done: Set<String> = emptySet(),
        needed: Int = 3,
        name: String = "Test Bundle",
        items: List<Pair<String, List<String>>> = fixtureItems,
    ): CcBundle = CcBundle(
        id = name, name = name, bundleId = name, slotId = null, needed = needed, itemPickCount = null,
        items = items.map { (item, seasons) ->
            CcItem(
                name = item, quantity = 1, itemId = ids[item], seasons = seasons, guide = "",
                travelingMerchant = false, alternativeGroup = null, key = CcKey(TrackerDomains.CC_STANDARD, item),
                isCompleted = item in done,
            )
        },
    )

    private fun fixtureRooms(bundle: CcBundle = fixture()): List<CcRoom> =
        listOf(CcRoom("Pantry", "", listOf(bundle, fixture(needed = 1, name = "Second Bundle", items = emptyList()))))

    private fun model(options: ListDisplayOptions = ListDisplayOptions()) =
        CommunityCenterListModel().also { it.apply(options) }

    private fun CommunityCenterListModel.names(bundle: CcBundle = fixture()) = visibleItems(bundle).map { it.name }

    private fun ListDisplayOptionsMenu.choose(title: String) {
        sections.flatMap { it.choices }.first { it.title == title }.select()
    }

    private fun ListDisplayOptionsMenu.chosen(): List<String> =
        sections.map { section -> section.choices.single { it.isOn }.title }

    // endregion

    @Test
    fun inGameOrderWithinABundlePutsAnUnresolvedNameLast() {
        assertEquals(listOf("Parsnip", "Melon", "Wood", "Grape", "Mystery"), model().names())
    }

    @Test
    fun aToZDiffersFromInGameOrder() {
        assertEquals(
            listOf("Grape", "Melon", "Mystery", "Parsnip", "Wood"),
            model(ListDisplayOptions(sort = ListSort.ALPHABETICAL)).names(),
        )
    }

    @Test
    fun roomsAndBundlesKeepTheirOrder() {
        val model = model(ListDisplayOptions(sort = ListSort.ALPHABETICAL))
        val rooms = listOf(CcRoom("Pantry", "", listOf(fixture(), fixture(name = "Second Bundle"))))
        val sections = model.sections(rooms)
        assertEquals(listOf("Test Bundle", "Second Bundle"), sections.map { it.bundle.name })
        assertEquals(listOf("Grape", "Melon", "Mystery", "Parsnip", "Wood"), sections[0].rows.map { it.name })
        assertEquals(listOf("Grape", "Wood", "Parsnip", "Melon", "Mystery"), rooms[0].bundles[0].items.map { it.name })
    }

    @Test
    fun hideCompletedDropsAnItemAndShowingBringsItBack() {
        val bundle = fixture(done = setOf("Melon"))
        assertEquals(
            listOf("Parsnip", "Wood", "Grape", "Mystery"),
            model(ListDisplayOptions(showCompleted = false)).names(bundle),
        )
        assertEquals(5, model().names(bundle).size)
    }

    /** Legacy's rule: a finished bundle's spare rows are nothing left to do. */
    @Test
    fun hideCompletedClearsACompletedBundleWhole() {
        val bundle = fixture(done = setOf("Melon", "Wood"), needed = 2)
        val model = model(ListDisplayOptions(showCompleted = false))

        assertEquals(emptyList<String>(), model.names(bundle))
        assertEquals(ListEmptyState.AllDone, model.bundleEmptyState(bundle))
    }

    // region Season (legacy CommunityCenterSeasonFilterTests)

    private fun names(season: Season?): Set<String> =
        model(ListDisplayOptions().withExtra(CommunityCenterListModel.SEASON_EXTRA, season?.raw)).names().toSet() -
            "Mystery"

    @Test
    fun yearRoundItemsAppearInEverySeason() {
        for (season in Season.entries) assertTrue("$season", "Wood" in names(season))
    }

    @Test
    fun seasonFilterKeepsInSeasonAndHidesOffSeasonItems() {
        assertEquals(setOf("Wood", "Parsnip"), names(Season.SPRING))
        assertEquals(setOf("Wood", "Melon", "Grape"), names(Season.SUMMER))
        assertEquals(setOf("Wood", "Grape"), names(Season.FALL))
        assertEquals(setOf("Wood"), names(Season.WINTER))
    }

    @Test
    fun noSeasonShowsEverything() {
        assertEquals(setOf("Wood", "Parsnip", "Melon", "Grape"), names(null))
    }

    /** The ticket's rule, which changes legacy's: there, a row with no season vanished. */
    @Test
    fun anItemWithNoSeasonStaysVisibleInEverySeason() {
        for (season in Season.entries) {
            val model = model(ListDisplayOptions().withExtra(CommunityCenterListModel.SEASON_EXTRA, season.raw))
            assertTrue("$season", "Mystery" in model.names())
        }
    }

    @Test
    fun aSeasonThisBuildDoesNotKnowReadsAsAllSeasons() {
        val model = model(ListDisplayOptions().withExtra(CommunityCenterListModel.SEASON_EXTRA, "monsoon"))
        assertNull(model.seasonFilter)
        assertEquals(5, model.names().size)
    }

    // endregion

    // region Menu and saved entry

    /** Ruled: All seasons by default, the one named exception to the farm-season default. */
    @Test
    fun theDefaultIsAllSeasonsAndNoRowIsHidden() {
        val model = CommunityCenterListModel()
        val menu = model.menu(store)

        assertEquals(5, model.names().size)
        assertEquals(listOf("In-game order", "Show completed", "All seasons"), menu.chosen())
    }

    @Test
    fun theSeasonSectionNamesEverySeasonAndAChoicePersists() {
        val model = CommunityCenterListModel()
        val menu = model.menu(store)
        val layout = menu.layout(CommunityCenterListModel.PILL_SECTIONS)
        assertEquals(
            listOf(listOf("All", "Spring", "Summer", "Fall", "Winter"), listOf("Missing", "All")),
            layout.pills.map { section -> section.choices.map { it.shortTitle } },
        )
        assertEquals(listOf("In-game order", "A–Z"), layout.sheet.flatMap { it.choices }.map { it.title })

        menu.choose("Winter")
        assertEquals(listOf("Wood", "Mystery"), model.names())

        val next = CommunityCenterListModel().also { it.menu(store) }
        assertEquals(listOf("Wood", "Mystery"), next.names())
    }

    /** iOS `testTheInlinePillsAreSeasonThenMissingAllAndSortIsInTheSheet`. */
    @Test
    fun theInlinePillsAreSeasonThenMissingAllAndSortIsInTheSheet() {
        assertEquals(listOf("Season", ListDisplayOptionsMenu.COMPLETED_SECTION_KEY), CommunityCenterListModel.PILL_SECTIONS)
        val layout = CommunityCenterListModel().menu(store).layout(CommunityCenterListModel.PILL_SECTIONS)
        assertEquals(listOf("Season", "Completed"), layout.pills.map { it.title })
        assertEquals(listOf("Sort"), layout.sheet.map { it.title })
    }

    /** iOS `testTheListsHeaderIsThePatternsAndEachSectionMarksItsFallback` (the model half). */
    @Test
    fun eachSectionMarksItsFallbackAndTheSheetCountsASortChange() {
        assertEquals("Search bundle items", CommunityCenterListModel.SEARCH_PLACEHOLDER)
        val menu = CommunityCenterListModel().menu(store)
        val defaults = menu.sections.associate { section -> section.title to section.choices.filter { it.isDefault }.map { it.title } }
        assertEquals(listOf("In-game order"), defaults["Sort"])
        assertEquals(listOf("All seasons"), defaults["Season"])

        menu.choose("A–Z")
        assertEquals(1, menu.layout(CommunityCenterListModel.PILL_SECTIONS).changedCount)
    }

    /** One id across bundles: a choice holds when the next bundle opens. iOS `testAChoiceCarriesToTheNextBundle`. */
    @Test
    fun aChoiceCarriesToTheNextBundle() {
        CommunityCenterListModel().menu(store).choose("Hide completed")

        val next = CommunityCenterListModel().also { it.menu(store) }
        assertFalse(store.options("communityCenter.items").showCompleted)
        assertTrue(next.hidesCompleted)
    }

    /** iOS `testAStoredSeasonShowsAsItsPillOnTheNextBundleAndClears`. */
    @Test
    fun aStoredSeasonShowsAsItsPillOnTheNextBundleAndClears() {
        CommunityCenterListModel().menu(store).choose("Spring")

        val next = CommunityCenterListModel()
        val menu = next.menu(store)
        assertEquals(listOf("In-game order", "Show completed", "Spring"), menu.chosen())
        assertEquals(StardewPlankForm.Progress("Test Bundle", null, 0, 3), next.plank(fixture()))

        menu.choose("All seasons")
        assertEquals(listOf("In-game order", "Show completed", "All seasons"), menu.chosen())
        assertNull(store.options("communityCenter.items").extras["season"])
    }

    /** One list id, any two screens: the one coming back must not write over the other. */
    @Test
    fun aScreenComingBackKeepsWhatItsTwinSaved() {
        val underneath = CommunityCenterListModel().menu(store)
        CommunityCenterListModel().menu(store).choose("Hide completed")

        underneath.reload()
        underneath.choose("A–Z")

        assertEquals(
            ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false),
            store.options("communityCenter.items"),
        )
    }

    /** The saved entry is `communityCenter.items`, its season in the `season` extra (iOS frozen literals). */
    @Test
    fun theSavedEntryIsCommunityCenterItemsWithTheSeasonExtra() {
        assertEquals("communityCenter.items", CommunityCenterListModel.LIST_ID)
        assertEquals("season", CommunityCenterListModel.SEASON_EXTRA)

        CommunityCenterListModel().menu(store).choose("Spring")

        assertEquals(
            """{"sort":"inGame","showCompleted":true,"extras":{"season":"spring"}}""",
            preferences.getString("communityCenter.items", null),
        )
        assertEquals(setOf("communityCenter.items"), preferences.all.keys)
    }

    // endregion

    // region Plank and empty states

    /** The count reads the bundle, not the rows left on screen. */
    @Test
    fun theCountDoesNotMoveWithHiddenRows() {
        val bundle = fixture(done = setOf("Parsnip"))
        val model = model(
            ListDisplayOptions(showCompleted = false).withExtra(CommunityCenterListModel.SEASON_EXTRA, "winter"),
        )
        assertEquals(StardewPlankForm.Progress("Test Bundle", null, 1, 3), model.plank(bundle))
    }

    @Test
    fun thePlankNamesTheBundleAndItsCount() {
        assertEquals(StardewPlankForm.Progress("Test Bundle", null, 0, 3), model().plank(fixture()))
    }

    @Test
    fun checkingOffTheLastNeededRowLeavesAWayBack() {
        val model = CommunityCenterListModel()
        val menu = model.menu(store)
        menu.choose("Hide completed")
        val bundle = fixture(done = setOf("Parsnip", "Melon"), needed = 2)

        assertEquals(emptyList<String>(), model.names(bundle))
        assertEquals(ListEmptyState.AllDone, model.bundleEmptyState(bundle))
        assertEquals(StardewPlankForm.Progress("Test Bundle", null, 2, 2), model.plank(bundle))

        model.perform(ListEmptyState.AllDone, menu)

        assertEquals(5, model.names(bundle).size)
        assertTrue(store.options("communityCenter.items").showCompleted)
    }

    @Test
    fun aSeasonThatLeavesNothingSaysSoAndTheTapClearsIt() {
        val bundle = fixture(needed = 1, items = listOf("Melon" to listOf("summer")))
        val model = CommunityCenterListModel()
        val menu = model.menu(store)

        menu.choose("Winter")
        assertEquals(ListEmptyState.NoMatches, model.bundleEmptyState(bundle))

        model.perform(ListEmptyState.NoMatches, menu)

        assertEquals(listOf("Melon"), model.names(bundle))
        assertEquals(listOf("In-game order", "Show completed", "All seasons"), menu.chosen())
        assertNull(model.bundleEmptyState(bundle))
    }

    /**
     * iOS `testASearchThatMatchesNothingUnderASeasonShowsNoMatchesWhoseTapClearsTheSearch`: the search alone empties
     * the list, so the state is No matches (the screen's tap clears the search, not the season); when the filters
     * alone leave nothing, their way out shows under the search.
     */
    @Test
    fun aSearchThatMatchesNothingUnderASeasonIsNoMatchesAndTheFiltersWayOutWinsWhenTheyEmptyIt() {
        val spring = ListDisplayOptions().withExtra(CommunityCenterListModel.SEASON_EXTRA, "spring")
        val rooms = fixtureRooms()
        val bundles = rooms.flatMap { it.bundles }
        val model = model(spring)
        assertEquals(1, model.sections(rooms).size)
        assertEquals(emptyList<CcSection>(), model.sections(rooms, "zzz"))
        assertEquals(ListEmptyState.NoMatches, model.emptyState(bundles, "zzz"))
        assertNull(model.emptyState(bundles))

        val done = fixture(done = setOf("Parsnip", "Wood", "Mystery"))
        val hidden = model(spring.copy(showCompleted = false))
        assertEquals(ListEmptyState.AllDone, hidden.emptyState(listOf(done), "zzz"))
    }

    /** iOS `testNoMatchesClearsTheSearchFirstThenTheSeason`: the model's way out clears the season only. */
    @Test
    fun noMatchesClearsTheSearchFirstThenTheSeason() {
        val springOnly = fixture(items = listOf("Parsnip" to listOf("spring")), needed = 1)
        val model = CommunityCenterListModel()
        val menu = model.menu(store)
        menu.choose("Winter")

        assertEquals(ListEmptyState.NoMatches, model.emptyState(listOf(springOnly), "zzz"))
        // The screen clears the search first: the season still empties the list.
        assertEquals(ListEmptyState.NoMatches, model.emptyState(listOf(springOnly), ""))
        assertEquals("winter", store.options("communityCenter.items").extras["season"])

        model.perform(ListEmptyState.NoMatches, menu)

        assertNull(store.options("communityCenter.items").extras["season"])
        assertNull(model.emptyState(listOf(springOnly)))
        assertEquals(listOf("Parsnip"), model.names(springOnly))
    }

    /** iOS `testTheBundleScreensSearchThatMatchesNothingSaysSo`: no way-out state, the screen's "No results" row. */
    @Test
    fun theBundleScreensSearchMatchesItsOwnRowsOnly() {
        val model = model()
        val bundle = fixture()

        assertEquals(emptyList<CcItem>(), model.bundleRows(bundle, "zzz"))
        assertNull(model.bundleEmptyState(bundle))
        assertEquals(listOf("Parsnip"), model.bundleRows(bundle, "parsnip").map { it.name })
        assertEquals("the bundle's name keeps nothing", emptyList<CcItem>(), model.bundleRows(bundle, "test bundle"))
    }

    // endregion

    // region The real tables

    private suspend fun farm(remixed: Boolean = false): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        farmStore.updateContext(id, FarmContext(remixedBundles = remixed))
        return farmStore.farms().first().single { it.id == id }
    }

    private suspend fun rooms(farm: StoredFarm): List<CcRoom> = CommunityCenterRooms(farmStore, guideData).rooms(farm).first()

    @Test
    fun seasonSpringKeepsParsnipAndEveryNoSeasonRowOfTheRealTables() = runBlocking {
        val spring = model(ListDisplayOptions().withExtra(CommunityCenterListModel.SEASON_EXTRA, "spring"))
        for (remixed in listOf(false, true)) {
            val shown = rooms(farm(remixed)).flatMap { it.bundles }
            val rows = shown.flatMap { spring.visibleItems(it) }
            // From `Bundles.json`: every row of the shown bundles available in spring or with no season.
            val table = guideData.bundles().rows.associateBy { it.id }
            val expected = shown.sumOf { bundle ->
                table.getValue(bundle.bundleId).items.count { it.seasons.isEmpty() || "spring" in it.seasons }
            }
            assertEquals("remixed=$remixed", expected, rows.size)
            assertTrue("remixed=$remixed", rows.any { it.name == "Parsnip" })
            val noSeason = shown.flatMap { it.items }.filter { it.seasons.isEmpty() }
            assertTrue("remixed=$remixed", rows.containsAll(noSeason))
            assertTrue("remixed=$remixed", rows.none { it.seasons.isNotEmpty() && "spring" !in it.seasons })
        }
    }

    @Test
    fun hideCompletedWithAFinishedBundleHidesAllItsRows() = runBlocking {
        val farm = farm()
        val crops = rooms(farm).flatMap { it.bundles }.single { it.bundleId == "quality-crops-bundle" }
        val cc = CommunityCenterRooms(farmStore, guideData)
        crops.items.take(crops.needed).forEach { cc.toggle(farm, it) }
        val all = rooms(farm)
        val done = all.flatMap { it.bundles }.single { it.bundleId == "quality-crops-bundle" }
        assertTrue(done.isCompleted)
        assertTrue("a spare row stays unchecked", done.items.any { !it.isCompleted })

        val missing = model(ListDisplayOptions(showCompleted = false))
        assertEquals(emptyList<CcItem>(), missing.visibleItems(done))
        val sections = missing.sections(all)
        assertTrue(sections.none { it.bundle.bundleId == "quality-crops-bundle" })
        assertEquals(all.sumOf { it.bundles.size } - 1, sections.size)
        // The plank keeps the bundle's own count with Missing on.
        assertEquals(StardewPlankForm.Progress(done.name, null, done.needed, done.needed), missing.plank(done))
    }

    /** iOS `testTheListsSearchMatchesABundleOrAnItem` over the real tables. */
    @Test
    fun theListsSearchMatchesABundleWholeOrItsRows() = runBlocking {
        val all = rooms(farm())
        val model = model()
        val crops = all.flatMap { it.bundles }.single { it.bundleId == "spring-crops-bundle" }

        val whole = model.sections(all, "spring crops")
        assertEquals(listOf("Spring Crops Bundle"), whole.map { it.bundle.name })
        assertEquals(model.visibleItems(crops), whole.single().rows)
        assertTrue(whole.single().rows.size > 1)

        val parsnip = model.sections(all, "parsnip")
        assertTrue(parsnip.isNotEmpty())
        assertTrue(parsnip.flatMap { it.rows }.all { it.name.contains("Parsnip") })
        assertEquals(listOf("Parsnip"), parsnip.single { it.bundle.bundleId == "spring-crops-bundle" }.rows.map { it.name })
        assertNull(model.emptyState(all.flatMap { it.bundles }, "parsnip"))
    }

    @Test
    fun thePlankCountStaysTheBundlesOwnWithMissingOn() = runBlocking {
        val farm = farm()
        val crops = rooms(farm).flatMap { it.bundles }.single { it.bundleId == "spring-crops-bundle" }
        CommunityCenterRooms(farmStore, guideData).toggle(farm, crops.items.first())
        val one = rooms(farm).flatMap { it.bundles }.single { it.bundleId == "spring-crops-bundle" }

        val missing = model(ListDisplayOptions(showCompleted = false))
        assertEquals(one.items.size - 1, missing.visibleItems(one).size)
        assertEquals(StardewPlankForm.Progress(one.name, null, 1, one.needed), missing.plank(one))
        assertEquals(model().plank(one), missing.plank(one))
    }

    /**
     * ASV-264: a quality row sorts in game order by its base item, as iOS `visibleItems(in:)` does through
     * `itemID(of:)` and `bundleItemIDForName`, not last A–Z. Its check-off key stays the record's (ASV-008/123).
     */
    @Test
    fun theMissingBundleSortsItsQualityRowsByTheirBaseItem() = runBlocking {
        val missing = rooms(farm()).flatMap { it.bundles }.single { it.bundleId == "the-missing-bundle" }
        assertEquals(
            listOf(
                "Prismatic Shard", "Wine Silver Quality", "Caviar", "Ancient Fruit (Gold Quality)",
                "Void Salmon (Gold or iridium Quality)", "Dinosaur Mayonnaise",
            ),
            model().visibleItems(missing).map { it.name },
        )
        val wine = missing.items.single { it.name == "Wine Silver Quality" }
        assertEquals("(O)348", wine.itemId)
        assertEquals(TrackerDomains.CC_STANDARD, wine.key.domain)
    }

    // endregion
}
