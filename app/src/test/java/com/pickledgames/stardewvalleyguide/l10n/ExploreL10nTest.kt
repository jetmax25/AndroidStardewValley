package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.FloorBrowserModel
import com.pickledgames.stardewvalleyguide.caveguide.LuckTier
import com.pickledgames.stardewvalleyguide.caveguide.MinesPrepChecklist
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.caveguide.MinesText
import com.pickledgames.stardewvalleyguide.caveguide.RunKit
import com.pickledgames.stardewvalleyguide.caveguide.SecretAreasModel
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernModel
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernProgress
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoModel
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.FieldOfficeModel
import com.pickledgames.stardewvalleyguide.island.IslandCounter
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.island.IslandText
import com.pickledgames.stardewvalleyguide.island.JournalScrapsModel
import com.pickledgames.stardewvalleyguide.island.ParrotUnlocksModel
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.caveguide.CaveGuideRootScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.FloorBrowserScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.FloorBrowserTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.ForgeScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.ForgeTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.MinesHomeScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.MinesHomeStrings
import com.pickledgames.stardewvalleyguide.ui.caveguide.MinesHomeTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.PrepChecklistScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.PrepChecklistTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.ResourceFinderScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.ResourceFinderTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.SecretAreasScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.SecretAreasTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.SkullCavernScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.SkullCavernTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.TreasureScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.TreasureTags
import com.pickledgames.stardewvalleyguide.ui.caveguide.VolcanoScreen
import com.pickledgames.stardewvalleyguide.ui.caveguide.VolcanoTags
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.island.FieldOfficeScreen
import com.pickledgames.stardewvalleyguide.ui.island.IslandRootScreen
import com.pickledgames.stardewvalleyguide.ui.island.IslandTraderScreen
import com.pickledgames.stardewvalleyguide.ui.island.IslandTraderTags
import com.pickledgames.stardewvalleyguide.ui.island.JournalScrapsScreen
import com.pickledgames.stardewvalleyguide.ui.island.ParrotUnlocksScreen
import com.pickledgames.stardewvalleyguide.ui.island.fieldOfficeSlotTag
import com.pickledgames.stardewvalleyguide.ui.island.journalScrapTag
import com.pickledgames.stardewvalleyguide.ui.island.parrotUnlockTag
import com.pickledgames.stardewvalleyguide.ui.island.walnutRowTag
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The cave guide and Ginger Island, in pseudo and German (ASV-666; group `explore`). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h20000dp")
class ExploreL10nTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guide = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("explore-l10n-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private var farm = 0L

    @Before
    fun setUp() {
        farm = room.db.getFarmDao().insertFarm(Farm("Pelican", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
    }

    /** "Pelican Farm" is the farm's drawn name and "Torch" the custom prep line. */
    private fun sweep(vararg seeded: String, english: Boolean = false) = L10nSweep(
        compose,
        *(if (english) arrayOf("explore", "explore-english", "component") else arrayOf("explore", "component")),
        seeded = listOf("Pelican Farm", "Torch") + seeded,
    )

    private val deps by lazy {
        ExploreDependencies(
            guideData = guide,
            farmStore = store,
            push = {},
            openItem = {},
            openVillager = {},
            listDisplayOptions = ListDisplayOptionsStore(listPreferences),
            sprite = { 0 },
        )
    }

    private val environment by lazy { shellTestEnvironment(guide, store) }

    @Composable
    private fun Themed(content: @Composable () -> Unit) {
        StardewTheme(darkTheme = false) { WithShellEnvironment(environment) { content() } }
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitFor(tag: String) = waitFor(hasTestTag(tag))

    private fun click(tag: String) {
        compose.onNodeWithTag(tag, useUnmergedTree = true).performClick()
        compose.waitForIdle()
    }

    /** Draws [content], waits for [ready], then opens the "Sort & filter" sheet. */
    private fun L10nSweep.sheet(ready: String, content: @Composable () -> Unit) = screen(
        open = {
            waitFor(ready)
            openSheet()
        },
    ) { Themed(content) }

    /** As [sheet], but opens the menu button named [title]. */
    private fun L10nSweep.menu(ready: String, title: () -> String, content: @Composable () -> Unit) = screen(
        open = {
            waitFor(ready)
            compose.onNode(hasContentDescription(title()) and hasClickAction()).performClick()
            waitForSheet()
        },
    ) { Themed(content) }

    private fun openSheet() {
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true)).performClick()
        waitForSheet()
    }

    /** A sheet, a menu or a picker is a root of its own: without it the sweep would read the screen alone. */
    private fun waitForSheet() = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(isRoot()).fetchSemanticsNodes().size > 1
    }

    private fun L10nSweep.ready(ready: String, content: @Composable () -> Unit) =
        screen(open = { waitFor(ready) }) { Themed(content) }

    // The cave guide. One sweep per test: a second one would set the rule's content again.

    @Test
    fun caveGuideRoot() {
        sweep().screen { Themed { CaveGuideRootScreen(deps, ShellTab.Explore) } }
    }

    @Test
    fun minesHome() {
        // "Spring" stays English in the date as on iOS (`MinesViewModel.swift:133`); the others are items' names.
        val sweep = sweep("Spring", "Geode", "Slingshot")
        val prep = MinesHomeTags.NEXT_ELEVATOR
        sweep.ready(prep) { MinesHomeScreen(deps, ShellTab.Explore) }
        sweep.menu(prep, { MinesHomeStrings.JUMP_TO_ELEVATOR }) { MinesHomeScreen(deps, ShellTab.Explore) }
        // Past a new area, then at the bottom with nothing left to unlock.
        runBlocking { MinesProgress(store, farm).setDeepestFloor(37) }
        sweep.ready(prep) { MinesHomeScreen(deps, ShellTab.Explore) }
        runBlocking { MinesProgress(store, farm).setDeepestFloor(120) }
        sweep.ready(prep) { MinesHomeScreen(deps, ShellTab.Explore) }
    }

    @Test
    fun floorBrowserAndTreasure() {
        val sweep = sweep("Geode", "Slingshot")
        sweep.ready(FloorBrowserTags.row(1)) { FloorBrowserScreen(deps, ShellTab.Explore) }
        sweep.sheet(FloorBrowserTags.row(1)) { FloorBrowserScreen(deps, ShellTab.Explore) }
        sweep.ready(FloorBrowserTags.row(5)) { FloorBrowserScreen(deps, ShellTab.Explore, focusFloor = 5) }
        sweep.ready(TreasureTags.row(10)) { TreasureScreen(deps, ShellTab.Explore) }
        sweep.sheet(TreasureTags.row(10)) { TreasureScreen(deps, ShellTab.Explore) }
    }

    @Test
    fun resourceFinder() {
        runBlocking { MinesProgress(store, farm).setDeepestFloor(37) }
        val sweep = sweep()
        sweep.ready(ResourceFinderTags.chip("(O)384")) { ResourceFinderScreen(deps, ShellTab.Explore) }
        // Gold is still to be reached from floor 37, Copper is reachable: between them every status line is drawn.
        for (item in listOf("(O)384", "(O)378")) {
            sweep.screen(
                open = {
                    waitFor(ResourceFinderTags.chip(item))
                    click(ResourceFinderTags.chip(item))
                    waitFor(ResourceFinderTags.HEADER)
                },
            ) { Themed { ResourceFinderScreen(deps, ShellTab.Explore) } }
        }
    }

    @Test
    fun prepChecklist() {
        runBlocking { MinesPrepChecklist(store, farm, emptyList()).addCustomItem("Torch") }
        // "Weapons" (a prep category) and "Slingshot" are guide names that are also catalog keys.
        val sweep = sweep("Weapons", "Slingshot")
        // The custom line is the last thing drawn: the title and the search field are up before it.
        val torch = hasContentDescription("Torch", substring = true) or hasText("Torch", substring = true)
        sweep.screen(open = { waitFor(torch) }) { Themed { PrepChecklistScreen(deps) } }
        sweep.screen(
            open = {
                waitFor(torch)
                click(PrepChecklistTags.ADD)
                waitFor(PrepChecklistTags.PROMPT)
            },
        ) { Themed { PrepChecklistScreen(deps) } }
        sweep.screen(
            open = {
                waitFor(torch)
                openSheet()
            },
        ) { Themed { PrepChecklistScreen(deps) } }
    }

    @Test
    fun skullCavern() {
        runBlocking {
            MinesProgress(store, farm).setDeepestFloor(119)
            SkullCavernProgress(store, farm).setLastKit(KIT)
        }
        val sweep = sweep(*breakdownLines())
        sweep.ready(SkullCavernTags.ESTIMATE) { SkullCavernScreen(deps) }
        sweep.screen(
            open = {
                waitFor(SkullCavernTags.DISCLOSURE)
                click(SkullCavernTags.DISCLOSURE)
                waitFor(SkullCavernTags.DISCLOSURE_TEXT)
            },
        ) { Themed { SkullCavernScreen(deps) } }
        sweep.sheet(SkullCavernTags.ESTIMATE) { SkullCavernScreen(deps) }
        sweep.menu(SkullCavernTags.ESTIMATE, { SkullCavernModel.LUCK_TITLE }) { SkullCavernScreen(deps) }
    }

    /**
     * The breakdown's lines are the planner's, English as on iOS (`SkullCavernRunPlanner.swift:113-117`);
     * "Ordinary luck" is the luck table's own label.
     */
    private fun breakdownLines(): Array<String> = arrayOf(
        "Staircases: 10 → 10 floors",
        "Explosives: 0 cherry bombs × 1 + 6 bombs × 2 + 0 mega bombs × 4 = 12 cherry-bomb equivalents",
        "12 ÷ 3 per floor (Ordinary luck) → 4 floors (rounded down)",
        "Estimate: 10 + 4 = floor 14",
        "Food (app heuristic, 1 serving per 10 floors): 2 recommended, 0 packed",
    )

    @Test
    fun volcanoAndForge() {
        // The dwarf shop's prices: iOS leaves the "g" as it is.
        val sweep = sweep("450g", "1,000g", "1,200g", "1,600g", "10,000g")
        sweep.ready(VolcanoTags.floor(3)) { VolcanoScreen(deps, ShellTab.Explore) }
        sweep.sheet(VolcanoTags.floor(3)) { VolcanoScreen(deps, ShellTab.Explore) }
        sweep.ready(ForgeTags.row("artful")) { ForgeScreen(deps) }
        sweep.screen(
            open = {
                waitFor(ForgeTags.row("artful"))
                openSheet()
            },
        ) { Themed { ForgeScreen(deps) } }
    }

    @Test
    fun secretAreas() {
        // Two areas' names, guide data that is also catalog keys. Seeded only here: both are screen titles elsewhere.
        val sweep = sweep("Skull Cavern", "Volcano Dungeon")
        runBlocking { store.setCompleted(farm, CaveGuideDomains.CAVE_AREAS, "quarry-mine", true) }
        sweep.ready(SecretAreasTags.row("quarry-mine")) { SecretAreasScreen(deps) }
        sweep.sheet(SecretAreasTags.row("quarry-mine")) { SecretAreasScreen(deps) }
    }

    // Ginger Island

    @Test
    fun islandRoot() {
        // "Slingshot" is an item's name.
        val sweep = sweep("Slingshot", english = true)
        sweep.ready(walnutRowTag(FIRST_WALNUT)) { IslandRootScreen(deps, ShellTab.Explore) }
        sweep.screen(
            open = {
                waitFor(walnutRowTag(FIRST_WALNUT))
                openSheet()
            },
        ) { Themed { IslandRootScreen(deps, ShellTab.Explore) } }
    }

    /** Grouped by method with every solution shown. */
    @Test
    fun islandRootByMethodWithSolutions() {
        ListDisplayOptionsStore(listPreferences).save(
            ListDisplayOptions(extras = mapOf(GROUP_METHOD_EXTRA, SHOW_ALL_EXTRA)),
            WalnutTrackerModel.LIST_ID,
        )
        sweep("Slingshot", english = true).ready(walnutRowTag(FIRST_WALNUT)) { IslandRootScreen(deps, ShellTab.Explore) }
    }

    @Test
    fun islandChecklists() {
        // "Island Trader" is a parrot unlock's name and also a catalog key.
        val sweep = sweep("Island Trader", english = true)
        // A row each: the bar title and the list are up before the farm's rows are read.
        sweep.ready(parrotUnlockTag("islandNorth")) { ParrotUnlocksScreen(deps, ShellTab.Explore) }
        sweep.sheet(parrotUnlockTag("islandNorth")) { ParrotUnlocksScreen(deps, ShellTab.Explore) }
        sweep.ready(fieldOfficeSlotTag("large-animal.(O)823")) { FieldOfficeScreen(deps, ShellTab.Explore) }
        sweep.sheet(fieldOfficeSlotTag("large-animal.(O)823")) { FieldOfficeScreen(deps, ShellTab.Explore) }
        sweep.ready(journalScrapTag("scrap-1")) { JournalScrapsScreen(deps, ShellTab.Explore) }
        sweep.sheet(journalScrapTag("scrap-1")) { JournalScrapsScreen(deps, ShellTab.Explore) }
    }

    @Test
    fun islandTrader() {
        val sweep = sweep()
        sweep.ready(IslandTraderTags.TRADE) { IslandTraderScreen(deps, ShellTab.Explore) }
        for (picker in listOf(IslandTraderTags.TRADE, IslandTraderTags.ITEM)) {
            sweep.screen(
                open = {
                    waitFor(picker)
                    click(picker)
                    waitForSheet()
                },
            ) { Themed { IslandTraderScreen(deps, ShellTab.Explore) } }
        }
    }

    // German

    private fun install(language: String) {
        if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language)
    }

    @Test
    fun germanPluralsAndPositions() {
        L10nTestAssets.use("de")
        // Positional: German puts the floor first and counts the floors to go with its own form.
        assertEquals("Nächster Aufzug: Ebene 40 – noch 1 Ebene", MinesText.nextElevator(40, 1))
        assertEquals("Nächster Aufzug: Ebene 45 – noch 3 Ebenen", MinesText.nextElevator(45, 3))
        // The season stays English, as on iOS (`MinesViewModel.swift:133`).
        assertEquals("Spring 5, Jahr 2", MinesText.date(Season.SPRING, 5, 2))
        assertEquals("1 Walnuss", IslandText.walnuts(1))
        assertEquals("3 Walnüsse", IslandText.walnuts(3))
        assertEquals("1 Tausch", IslandText.trades(1))
        assertEquals("2 Tausche", IslandText.trades(2))
        assertEquals("Ausgegeben 2 · Verfügbar 1", IslandCounter(found = 3, spent = 2, total = 130).balanceText)
        assertEquals("3 von 130 Walnüssen gefunden", IslandCounter(found = 3, spent = 2, total = 130).foundText)
        assertTrue(L10n.misses.isEmpty())
    }

    // Ids and writes

    private fun scope() = room.scope(Dispatchers.Default)

    private fun <T> loaded(state: StateFlow<T>, isLoaded: (T) -> Boolean): T =
        runBlocking { withTimeout(TIMEOUT) { state.first { isLoaded(it) } } }

    private fun islandSource(): IslandSource {
        val names = runBlocking { guide.itemGraph().allItems.associate { it.id to it.name } }
        val tables = runBlocking { IslandTables.of(guide) }
        return IslandSource(tables, store, ChecklistPlayer.HOST, scope(), names::get)
    }

    private fun walnutSections(language: String, grouping: WalnutTrackerModel.Grouping): List<Pair<String, List<String>>> {
        install(language)
        val model = WalnutTrackerModel(islandSource(), ListDisplayOptionsStore(listPreferences), scope())
        model.setGrouping(grouping)
        val state = loaded(model.state) { it.isLoaded && it.grouping == grouping }
        return state.sections.map { section -> section.id to section.rows.map { it.id } }
    }

    @Test
    fun walnutGroupIdsAreTheSameInGerman() {
        for (grouping in WalnutTrackerModel.Grouping.entries) {
            val english = walnutSections("en", grouping)
            assertTrue(english.size > 3)
            assertEquals(english, walnutSections("de", grouping))
        }
    }

    private fun estimateIn(language: String, kit: RunKit): SkullCavernModel.EstimateCard {
        runBlocking { SkullCavernProgress(store, farm).setLastKit(kit) }
        install(language)
        val model = SkullCavernModel(
            tables = runBlocking { CaveGuideTables.of(guide) },
            store = store,
            farmId = farm,
            displayOptions = ListDisplayOptionsStore(listPreferences),
            scope = scope(),
            openItem = {},
        )
        return loaded(model.state) { it.isLoaded && it.kit == kit }.estimate!!
    }

    /** The lines are the planner's, English as on iOS; the luck label inside one is guide data, so it is too. */
    @Test
    fun theSkullCavernBreakdownHasTheSameLinesInGerman() {
        val english = estimateIn("en", KIT).breakdown
        assertEquals(5, english.size)
        assertEquals(english, estimateIn("de", KIT).breakdown)
    }

    /** What the card draws under the estimate, counted in German; [KIT] reaches floor 14, the other floor 5. */
    @Test
    fun theFoodWarningIsCountedInGerman() {
        assertEquals("Pack mindestens 2 Portionen Essen für diese Tiefe ein", estimateIn("de", KIT).foodWarning)
        assertEquals(
            "Pack mindestens 1 Portion Essen für diese Tiefe ein",
            estimateIn("de", RunKit(luck = LuckTier.NEUTRAL, staircases = 5)).foodWarning,
        )
    }

    /** One check-off of every tracker on both features, by the ids its screen shows in [language]. */
    private fun rowsAfterCheckOffs(language: String): List<String> = runBlocking {
        install(language)
        val id = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
        val options = ListDisplayOptionsStore(listPreferences)
        val source = islandSource()
        val walnuts = WalnutTrackerModel(source, options, scope())
        walnuts.toggle(loaded(walnuts.state) { it.isLoaded }.rows.first().id)
        val unlocks = ParrotUnlocksModel(source, options, scope())
        unlocks.toggle(loaded(unlocks.state) { it.isLoaded }.shownRows.first().id)
        val office = FieldOfficeModel(source, options, scope())
        office.toggle(loaded(office.state) { it.isLoaded }.rows.first().id)
        val scraps = JournalScrapsModel(source, options, scope())
        scraps.toggle(loaded(scraps.state) { it.isLoaded }.rows.first().id)
        val tables = CaveGuideTables.of(guide)
        val areas = SecretAreasModel(tables, store, id, options, scope(), openItem = {})
        areas.toggle(loaded(areas.state) { it.isLoaded }.rows.first().id)
        val volcano = VolcanoModel(tables, store, id, options, scope(), openItem = {})
        volcano.toggle(loaded(volcano.state) { it.isLoaded }.rows.first().floor)
        room.db.getTrackerProgressDao().allRows(id).map { row ->
            listOf(row.domain, row.entityId, row.playerId, row.completed, row.intValue, row.textValue).joinToString("|")
        }.sorted()
    }

    @Test
    fun checkOffsMadeInGermanWriteTheSameRowsAsInEnglish() {
        val english = rowsAfterCheckOffs("en")
        val german = rowsAfterCheckOffs("de")
        assertTrue(english.toString(), english.count { "true" in it } >= 6)
        assertEquals(english, german)
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val FIRST_WALNUT = "golden-coconut"
        val KIT = RunKit(luck = LuckTier.NEUTRAL, staircases = 10, bombs = 6)
        val GROUP_METHOD_EXTRA = WalnutTrackerModel.GROUP_KEY to WalnutTrackerModel.GROUP_METHOD
        val SHOW_ALL_EXTRA = WalnutTrackerModel.SHOW_ALL_EXTRA to WalnutTrackerModel.SHOW_ALL_ON
    }
}
