package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.FloorBrowserModel
import com.pickledgames.stardewvalleyguide.caveguide.MinesFixtures
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.caveguide.TreasureListModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-570: the floor browser and the treasure list as drawn, hosted alone over [MinesFixtures] as iOS hosts
 * `FloorBrowserList` and `TreasureList` over its `MinesScreenTests` test bed (`Packages/CaveGuideFeature/Tests/
 * CaveGuideFeatureTests/MinesScreenTests.swift` at `034ccf35`). Ports by name `:377`
 * `testTheFloorBrowserViewsListIsItsPlaceholderMenuAndRows`, `:396` `testTheTreasureViewsListIsItsPlaceholderMenuAndRows`,
 * the rendered halves of `:418` `testTheFloorBrowserShowsTheSharedEmptyStateAndItsTapActs` and `:457`
 * `testTreasureShowsTheSharedEmptyStateAndItsTapActs`, and the write half of `CaveGuideWiringTests.swift:199`
 * `testTheTreasureBoxIsACheckOffAndTheFloorControlsAreNot` (the ad-hook counts are S8's: no check-off hook yet). The loading
 * state (LANES rule 6), the monster and item taps through the host's `push` and `openItem`, and a floor browser that Back
 * brings back as it was are Android's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class FloorBrowserAndTreasureScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("floor-browser-treasure-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private var farm = 0L

    /** What the hosted screens asked to push and to open. */
    private val pushed = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    /** Every model the floor browser built, in order. */
    private val floorModels = mutableListOf<FloorBrowserModel>()

    @Before
    fun setUp() {
        farm = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    // Helpers

    private fun waitFor(message: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition() }
        } catch (e: Throwable) {
            fail("$message (${e::class.simpleName}: ${e.message?.take(300)})")
        }
    }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun exists(tag: String): Boolean = exists(hasTestTag(tag))

    private fun shows(label: String): Boolean = exists(hasContentDescription(label)) || exists(hasText(label))

    private fun deps() = ExploreDependencies(
        guideData = guideData,
        farmStore = store,
        push = { pushed += it },
        openItem = { opened += it },
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { 0 },
    )

    private fun hostFloors(
        tables: CaveGuideTables? = MinesFixtures.tables(),
        focus: Int? = null,
        tester: StateRestorationTester? = null,
    ) {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    FloorBrowserScreen(tables, deps, ShellTab.Explore, focus, onModelBuilt = { floorModels += it })
                }
            }
        }
        if (tester != null) tester.setContent(content) else compose.setContent(content)
    }

    private val treasureModels = mutableListOf<TreasureListModel>()

    /** The floor browser above the treasure list, shown while [visible] holds. */
    private fun hostBoth(visible: androidx.compose.runtime.MutableState<Boolean>) {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        val tables = MinesFixtures.tables()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    if (visible.value) {
                        androidx.compose.foundation.layout.Column {
                            FloorBrowserScreen(tables, deps, ShellTab.Explore, onModelBuilt = { floorModels += it })
                            TreasureScreen(tables, deps, ShellTab.Explore, onModelBuilt = { treasureModels += it })
                        }
                    }
                }
            }
        }
    }

    private fun hostTreasure(tables: CaveGuideTables? = MinesFixtures.tables(emptyList())) {
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { TreasureScreen(tables, deps, ShellTab.Explore, onModelBuilt = { treasureModels += it }) }
            }
        }
    }

    private fun field(placeholder: String) = compose.onNode(hasSetTextAction() and hasContentDescription(placeholder))

    private fun fieldText(placeholder: String): String =
        field(placeholder).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun saved(listId: String) = ListDisplayOptionsStore(listPreferences).options(listId)

    private fun collected(): Set<String> =
        runBlocking { withTimeout(TIMEOUT) { store.completedIds(farm, CaveGuideDomains.MINES).first() } }

    private fun mines() = MinesProgress(store, farm)

    private fun actionNames(tag: String): List<String> = compose.onNodeWithTag(tag).fetchSemanticsNode()
        .config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun runAction(tag: String, name: String) {
        val action = compose.onNodeWithTag(tag).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.CustomActions).orEmpty().first { it.label == name }
        compose.runOnIdle { action.action() }
        compose.waitForIdle()
    }

    // The floor browser

    /**
     * iOS `testTheFloorBrowserViewsListIsItsPlaceholderMenuAndRows`: the search field "Search floors", the model's menu
     * (Completed only: no sort section), the "Earth" plank and the first floor's row; no floor is open yet.
     */
    @Test
    fun theFloorBrowsersListIsItsPlaceholderMenuAndRows() {
        hostFloors()
        waitFor("no Earth plank") { shows("Earth") }
        field(FloorBrowserModel.PLACEHOLDER).assertExists()
        assertEquals("Search floors", FloorBrowserModel.PLACEHOLDER)
        val first = floorModels.single().state.value.sections.first().rows.first()
        assertEquals("Floor 1", first.title)
        assertTrue("no ${first.title} row", exists(FloorBrowserTags.row(first.floor)))
        assertTrue(
            "the row does not say its floor: ${compose.onNodeWithTag(FloorBrowserTags.row(1)).fetchSemanticsNode().config}",
            compose.onNodeWithTag(FloorBrowserTags.row(1)).fetchSemanticsNode().config
                .getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty().startsWith("Floor 1"),
        )
        assertFalse("a floor is open", exists(MinesFloorRowTags.floor(1)))
        assertEquals("the floor browser has a sort section", listOf("Completed"), floorModels.single().menu.sections.map { it.title })
    }

    /**
     * iOS `testTheFloorBrowserShowsTheSharedEmptyStateAndItsTapActs`: a search matching no floor draws the shared
     * no-matches row and no plank, and its tap clears the search; with every floor reached and hide completed on, the
     * all-done row, whose tap shows the reached floors again and saves it under `caveGuide.floors`.
     */
    @Test
    fun theFloorBrowserShowsTheSharedEmptyStateAndItsTapActs() {
        hostFloors()
        waitFor("no Earth plank") { shows("Earth") }
        val model = floorModels.single()
        assertNull(model.state.value.emptyState)
        assertFalse(shows(ListEmptyState.NoMatches.message))

        field(FloorBrowserModel.PLACEHOLDER).performTextInput("zzz")
        waitFor("the no-matches row did not show") { shows(ListEmptyState.NoMatches.message) }
        assertEquals(ListEmptyState.NoMatches, model.state.value.emptyState)
        assertFalse("a band plank is still drawn", shows("Earth"))
        compose.onNode(hasText(ListEmptyState.NoMatches.message)).performClick()
        waitFor("the no-matches row did not go") { !shows(ListEmptyState.NoMatches.message) }
        assertEquals("the no-matches row did not clear the search", "", model.search.value)
        assertEquals("the field did not follow", "", fieldText(FloorBrowserModel.PLACEHOLDER))
        assertEquals((1..120).toList(), model.state.value.shownFloors)
        waitFor("the Earth plank did not come back") { shows("Earth") }

        runBlocking { withTimeout(TIMEOUT) { mines().setDeepestFloor(120) } }
        compose.runOnIdle { model.menu.update { it.copy(showCompleted = false) } }
        waitFor("the all-done row did not show") { shows(ListEmptyState.AllDone.message) }
        assertEquals(emptyList<Int>(), model.state.value.shownFloors)
        assertEquals(ListEmptyState.AllDone, model.state.value.emptyState)
        compose.onNode(hasText(ListEmptyState.AllDone.message)).performClick()
        waitFor("the all-done row did not go") { !shows(ListEmptyState.AllDone.message) }
        assertTrue("the all-done row did not show completed", saved(FloorBrowserModel.LIST_ID).showCompleted)
        assertEquals((1..120).toList(), model.state.value.shownFloors)
        waitFor("the Earth plank did not come back") { shows("Earth") }
    }

    /**
     * While the tables or the farm's Mines load, only the list's header draws: the field, no plank, no row (LANES rule 6).
     */
    @Test
    fun whileTheTablesLoadOnlyTheHeaderDraws() {
        hostFloors(tables = null)
        waitFor("no search field") { exists(hasSetTextAction() and hasContentDescription(FloorBrowserModel.PLACEHOLDER)) }
        assertFalse(shows("Earth"))
        assertFalse(exists(FloorBrowserTags.row(1)))
        assertTrue(floorModels.isEmpty())
    }

    /**
     * iOS `makeFloor`'s focus (`testMakeFloorOpensTheFloorBrowserOnTheMinesFloorOnly`, the screen's half): the model is
     * built on floor 81 (open, `scrollTarget` 81), the screen scrolls to its row (a 120-floor list cannot show it
     * otherwise) and clears the target; floors 1 and 2 are not open.
     */
    @Test
    fun aFocusedFloorIsOpenAndScrolledTo() {
        hostFloors(focus = 81)
        waitFor("the focused floor is not drawn") { exists(MinesFloorRowTags.floor(81)) }
        val model = floorModels.single()
        assertEquals(81, model.state.value.focusFloor)
        assertEquals(setOf(81), model.expanded.value)
        waitFor("the target was not cleared") { model.scrollTarget.value == null }
        assertTrue("floor 81's own row is not drawn", exists(FloorBrowserTags.row(81)))
        assertFalse("floor 1 is drawn: the list did not scroll", exists(FloorBrowserTags.row(1)))
        assertEquals("Expanded", valueOf(81))
        for (value in listOf("Expanded", "Collapsed")) {
            val drawn = compose.onAllNodes(hasText(value), useUnmergedTree = true).fetchSemanticsNodes()
            assertTrue("\"$value\" is drawn as text", drawn.isEmpty())
        }
    }

    /** The row's spoken value: "Expanded" or "Collapsed" is its state description, and no text is drawn (iOS `value:`). */
    private fun valueOf(floor: Int): String? = compose.onNodeWithTag(FloorBrowserTags.row(floor)).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.StateDescription)

    /** A floor row opens under itself on a tap and closes on a second; nothing is written. */
    @Test
    fun aFloorRowOpensAndClosesAndWritesNothing() {
        hostFloors()
        waitFor("no floor 1 row") { exists(FloorBrowserTags.row(1)) }
        assertEquals("Collapsed", valueOf(1))
        compose.onNodeWithTag(FloorBrowserTags.row(1)).performClick()
        waitFor("the floor did not open") { exists(MinesFloorRowTags.floor(1)) }
        assertEquals("Expanded", valueOf(1))
        assertEquals(setOf(1), floorModels.single().expanded.value)
        compose.onNodeWithTag(FloorBrowserTags.row(1)).performClick()
        waitFor("the floor did not close") { !exists(MinesFloorRowTags.floor(1)) }
        assertEquals("Collapsed", valueOf(1))
        assertEquals("a tap on a floor wrote something", emptySet<String>(), collected())
        assertEquals(0, runBlocking { withTimeout(TIMEOUT) { mines().observe().first() } }.deepestFloor)
    }

    /**
     * An open floor's item and monster names go through the host: "Open Copper Ore" calls `openItem`, and "Show Normal
     * Earth" pushes the monster's page on the same tab through `push` (iOS `pushMonsterDetail`), only for an id the
     * monster table holds.
     */
    @Test
    fun anOpenFloorsItemAndMonsterActionsGoThroughTheHost() {
        hostFloors()
        waitFor("no floor 1 row") { exists(FloorBrowserTags.row(1)) }
        compose.onNodeWithTag(FloorBrowserTags.row(1)).performClick()
        waitFor("the floor did not open") { exists(MinesFloorRowTags.floor(1)) }
        assertEquals(listOf("Open Copper Ore", "Show Normal Earth"), actionNames(MinesFloorRowTags.floor(1)).sorted())
        runAction(MinesFloorRowTags.floor(1), "Open Copper Ore")
        assertEquals(listOf(MinesFixtures.COPPER), opened.toList())
        assertEquals(emptyList<String>(), pushed.toList())
        runAction(MinesFloorRowTags.floor(1), "Show Normal Earth")
        assertEquals(listOf(MonstersRoutes.monster(ShellTab.Explore, "normal-earth")), pushed.toList())
    }

    /**
     * Back keeps the page (iOS keeps the controller): after a restore, the floor left open is still open, the scroll
     * position is where it was, and the focused floor is not scrolled to a second time.
     */
    @Test
    fun aRestoredFloorBrowserKeepsItsOpenFloorsAndScrollAndDoesNotScrollToTheFocusAgain() {
        val restoration = StateRestorationTester(compose)
        hostFloors(focus = 81, tester = restoration)
        waitFor("the focused floor is not drawn") { exists(MinesFloorRowTags.floor(81)) }
        waitFor("the target was not cleared") { floorModels.single().scrollTarget.value == null }
        // The player opens a floor further down than the focus and scrolls on past both.
        compose.onNodeWithTag(FloorBrowserTags.LIST).performScrollToNode(hasTestTag(FloorBrowserTags.row(100)))
        compose.onNodeWithTag(FloorBrowserTags.row(100)).performClick()
        waitFor("floor 100 did not open") { exists(MinesFloorRowTags.floor(100)) }
        compose.onNodeWithTag(FloorBrowserTags.LIST).performScrollToNode(hasTestTag(FloorBrowserTags.row(110)))
        compose.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { floorModels.size == 2 }
        val second = floorModels.last()
        waitFor("the restored page lost its open floors") { second.expanded.value == setOf(81, 100) }
        assertNull("the restored page scrolls to the focus again", second.scrollTarget.value)
        // The rows arrive after the restored page's first frame, and the scroll settles then: wait for it.
        waitFor("the scroll position was lost") { exists(FloorBrowserTags.row(110)) }
        assertFalse("the page went back to the focused floor", exists(FloorBrowserTags.row(81)))
    }

    /**
     * iOS `viewWillAppear` takes another copy's saved choices (`menu.reload()`): a choice saved while the list is covered
     * shows when it resumes. Pins `LifecycleResumeEffect { menu.reload() }` on the floor browser and the treasure list.
     */
    @Test
    fun aListTakesTheSavedChoicesWhenItResumes() {
        hostBoth(androidx.compose.runtime.mutableStateOf(true))
        waitFor("the models are not built") { floorModels.isNotEmpty() && treasureModels.isNotEmpty() }
        val floors = floorModels.single()
        val chests = treasureModels.single()
        assertTrue(floors.menu.options.value.showCompleted)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        val saveStore = ListDisplayOptionsStore(listPreferences)
        saveStore.save(saved(FloorBrowserModel.LIST_ID).copy(showCompleted = false), FloorBrowserModel.LIST_ID)
        saveStore.save(saved(TreasureListModel.LIST_ID).copy(showCompleted = false), TreasureListModel.LIST_ID)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        waitFor("the floor browser did not take the saved choice") { !floors.menu.options.value.showCompleted }
        waitFor("the treasure list did not take the saved choice") { !chests.menu.options.value.showCompleted }
    }

    /**
     * A screen that leaves clears its openers by identity (A22): once off the screen, a model's `openItem` opens nothing.
     * Pins the `onDispose` of the floor browser's and the treasure list's `DisposableEffect`.
     */
    @Test
    fun aScreenThatLeavesOpensNothing() {
        val visible = androidx.compose.runtime.mutableStateOf(true)
        hostBoth(visible)
        waitFor("the models are not built") { floorModels.isNotEmpty() && treasureModels.isNotEmpty() }
        val floors = floorModels.single()
        val chests = treasureModels.single()
        compose.runOnIdle { floors.openItem("a"); chests.openItem("b") }
        assertEquals("the screens did not open while shown", listOf("a", "b"), opened.toList())
        compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        compose.runOnIdle { floors.openItem("c"); chests.openItem("d") }
        assertEquals("a screen that left still opened", listOf("a", "b"), opened.toList())
    }

    // The treasure list

    /**
     * iOS `testTheTreasureViewsListIsItsPlaceholderMenuAndRows`: the search field "Search treasure", the model's menu (the
     * sort section and Completed), and a row for every chest, each named by its item.
     */
    @Test
    fun theTreasuresListIsItsPlaceholderMenuAndRows() {
        hostTreasure()
        waitFor("the chests did not draw") { exists(TreasureTags.row(10)) }
        field(TreasureListModel.PLACEHOLDER).assertExists()
        assertEquals("Search treasure", TreasureListModel.PLACEHOLDER)
        for (floor in (1..12).map { it * 10 }) {
            waitFor("no chest row for floor $floor") { exists(TreasureTags.row(floor)) || scrollTo(floor) }
            val description = compose.onNodeWithTag(TreasureTags.row(floor)).fetchSemanticsNode().config
                .getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
            assertTrue("floor $floor's row reads: $description", description.startsWith("(T)$floor, Floor $floor"))
        }
    }

    private fun scrollTo(floor: Int): Boolean {
        compose.onNodeWithTag(TreasureTags.LIST).performScrollToNode(hasTestTag(TreasureTags.row(floor)))
        return exists(TreasureTags.row(floor))
    }

    /**
     * iOS `testTreasureShowsTheSharedEmptyStateAndItsTapActs`: a search matching no chest draws the no-matches row, whose
     * tap clears the search (twelve chests again); with every chest collected and hide completed on, the all-done row,
     * whose tap shows them again and saves it under `caveGuide.treasure`.
     */
    @Test
    fun treasureShowsTheSharedEmptyStateAndItsTapActs() {
        hostTreasure()
        waitFor("the chests did not draw") { exists(TreasureTags.row(10)) }
        field(TreasureListModel.PLACEHOLDER).performTextInput("zzz")
        waitFor("the no-matches row did not show") { shows(ListEmptyState.NoMatches.message) }
        assertFalse(exists(TreasureTags.row(10)))
        compose.onNode(hasText(ListEmptyState.NoMatches.message)).performClick()
        waitFor("the chests did not come back") { exists(TreasureTags.row(10)) }
        assertEquals("the field did not clear", "", fieldText(TreasureListModel.PLACEHOLDER))
        assertFalse(shows(ListEmptyState.NoMatches.message))

        runBlocking { withTimeout(TIMEOUT) { (1..12).forEach { mines().toggleTreasure(it * 10) } } }
        compose.runOnIdle { treasureModels.single().menu.update { it.copy(showCompleted = false) } }
        waitFor("the all-done row did not show") { shows(ListEmptyState.AllDone.message) }
        assertEquals(ListEmptyState.AllDone, treasureModels.single().state.value.emptyState)
        compose.onNode(hasText(ListEmptyState.AllDone.message)).performClick()
        waitFor("the chests did not come back") { exists(TreasureTags.row(10)) }
        assertTrue("the all-done row did not show completed", saved(TreasureListModel.LIST_ID).showCompleted)
        assertFalse(shows(ListEmptyState.AllDone.message))
    }

    /**
     * The part of iOS `testTheTreasureBoxIsACheckOffAndTheFloorControlsAreNot` (`CaveGuideWiringTests.swift:199`) Android
     * can check: clicking floor 10's box stores `treasure.10` in `mines` and the row stays on the page; a second click
     * clears it; the floor browser's own rows write nothing (their test above). The box is the row's custom action too.
     */
    @Test
    fun theTreasureBoxAndTheFloorControlsWriteTheStore() {
        hostTreasure()
        waitFor("the chests did not draw") { exists(TreasureTags.row(10)) }
        assertEquals(emptySet<String>(), collected())
        assertTrue("no Mark done action", "Mark done" in actionNames(TreasureTags.row(10)))
        val box = compose.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState) and hasAnyAncestor(hasTestTag(TreasureTags.row(10))),
            useUnmergedTree = true,
        )
        box.performClick()
        waitFor("the box did not store treasure.10") { collected() == setOf("treasure.10") }
        waitFor("the row did not follow") { "Mark not done" in actionNames(TreasureTags.row(10)) }
        assertTrue("the page was left", exists(TreasureTags.row(10)))
        assertEquals(emptyList<String>(), opened.toList())
        box.performClick()
        waitFor("the second click did not clear it") { collected().isEmpty() }
    }

    /** A chest row's tap opens its item through the host; the loading state draws the header alone. */
    @Test
    fun aChestOpensItsItemAndTheLoadingStateDrawsOnlyTheHeader() {
        hostTreasure()
        waitFor("the chests did not draw") { exists(TreasureTags.row(10)) }
        compose.onNodeWithTag(TreasureTags.row(10)).performClick()
        assertEquals(listOf("(T)10"), opened.toList())
        assertEquals("a tap opened a check-off", emptySet<String>(), collected())
    }

    @Test
    fun whileTheTablesLoadTheTreasureDrawsOnlyItsHeader() {
        hostTreasure(tables = null)
        waitFor("no search field") { exists(hasSetTextAction() and hasContentDescription(TreasureListModel.PLACEHOLDER)) }
        assertFalse(exists(TreasureTags.row(10)))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
