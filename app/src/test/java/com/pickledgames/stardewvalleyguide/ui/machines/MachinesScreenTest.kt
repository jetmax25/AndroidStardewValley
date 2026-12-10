package com.pickledgames.stardewvalleyguide.ui.machines

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.machines.ArtisanTables
import com.pickledgames.stardewvalleyguide.machines.ArtisanText
import com.pickledgames.stardewvalleyguide.machines.MachineListModel
import com.pickledgames.stardewvalleyguide.machines.MachinesProgress
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.search.providers.MachineSearchProvider
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-463: the Machines root ([MachinesRootScreen]), the Machine list ([MachineListScreen]) and the machine page
 * ([MachinePageScreen]) over the real `Machines.json`, `MachineRecipes.json`, the item graph and an in-memory Room. It
 * ports iOS `ArtisanScreenTests` (`testActivatingEachRootRowPushesItsOwnScreen`, the detail half of
 * `testAMachineRowPushesItsDetailAndTheCalculatorOpensPreset`, `testTheRenderedMachineListComposesItsPartsAndItsRowsAct`,
 * `testTheRenderedDetailShowsOwnedAndTheRecipes`) and `MachinesWiringTests.testTheMachinesHubRowOpensTheMachinesRoot`
 * (`Packages/ArtisanFeature/Tests/`, `Packages/AppShell/Tests/` at `034ccf35`). Routes are asserted with
 * [ShellNavigator.currentRoute]; expected rows are read from the tables in the test or from what the screen drew, never
 * from the model under test. Every `runBlocking` is under [withTimeout].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp")
class MachinesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("machines-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var listOptions: ListDisplayOptionsStore
    private lateinit var nav: NavHostController
    private var farmId: Long = 0
    private val tables: ArtisanTables by lazy { timed { ArtisanTables.load(guideData) } }

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun environment() = ShellEnvironment(guideData, farmStore, composer, farmName = MutableStateFlow("Test Farm"))

    private fun showShell() {
        val environment = environment()
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    /** The shell on the Farm tab with the hub's "Machines" row tapped: the Machines root. */
    private fun openTheRoot() {
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.onNode(
            hasContentDescription(MachinesRootMetric.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        waitFor(rootRow(ArtisanText.LIST_SCREEN_NAME))
    }

    /** The root, then its "Machine list" row, the rows drawn. */
    private fun openTheList() {
        openTheRoot()
        rootRow(ArtisanText.LIST_SCREEN_NAME).performClick()
        waitForRows()
    }

    private fun rootRow(title: String) = compose.onNode(
        hasContentDescription(title) and hasClickAction() and hasAnyAncestor(hasTestTag(MachinesRootMetric.SCREEN_TAG)),
    )

    private fun waitFor(node: SemanticsNodeInteraction) {
        compose.waitUntil(TIMEOUT) { runCatching { node.fetchSemanticsNode() }.isSuccess }
    }

    private fun waitForRows() {
        compose.waitUntil(TIMEOUT) { drawnIds().isNotEmpty() }
    }

    private val isMachineRow = SemanticsMatcher("is a machine row") { node ->
        node.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(MachineListMetric.ROW_PREFIX) == true
    }

    /** The machine rows drawn, top to bottom, by id. */
    private fun drawnIds(): List<String> = compose.onAllNodes(isMachineRow).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.TestTag].removePrefix(MachineListMetric.ROW_PREFIX) }

    /** The machine rows drawn, top to bottom, by name. */
    private fun drawnNames(): List<String> = drawnIds().map { id -> checkNotNull(tables.machine(id)).name }

    private fun machineRow(id: String) = compose.onNodeWithTag(MachineListMetric.rowTag(id))

    private fun search() = compose.onNode(hasSetTextAction())

    private fun list() = compose.onNode(hasScrollToIndexAction())

    /** Runs the row's "Mark done" / "Mark not done" action: the box's own tap (TalkBack's custom action). */
    private fun tickBox(node: SemanticsNodeInteraction) {
        val actions = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val action = actions.first {
            it.label == StardewComponentStrings.MARK_DONE || it.label == StardewComponentStrings.MARK_NOT_DONE
        }
        compose.runOnUiThread { action.action() }
        compose.waitForIdle()
    }

    private fun owned(): Set<String> = timed { MachinesProgress(farmStore).ownedIds(farmId).first() }

    private fun waitOwned(expected: Set<String>) {
        compose.waitUntil(TIMEOUT) { owned() == expected }
    }

    /** Whether the row is checked: a checked row is `selected`, an unchecked one carries no selection at all. */
    private fun isSelected(node: SemanticsNodeInteraction): Boolean =
        node.fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.Selected) { null } == true

    private fun heading(title: String) = compose.onNode(isHeading() and hasText(title))

    // iOS ArtisanScreenTests, MachinesWiringTests

    /**
     * iOS `testActivatingEachRootRowPushesItsOwnScreen` and `testTheMachinesHubRowOpensTheMachinesRoot`: the hub row
     * opens the root (bar "Machines" with the farm line); "Machine list" and "Chain calculator" push their own screens on
     * the Farm tab.
     */
    @Test
    fun activatingEachRootRowPushesItsOwnScreen() {
        openTheRoot()
        assertEquals("tab/Farm/machines", route())
        assertEquals("Machines", MachinesRootMetric.TITLE)
        compose.onNodeWithContentDescription("${MachinesRootMetric.TITLE}, Test Farm").assertExists()
        assertTrue(compose.onAllNodes(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNodes().isEmpty())

        rootRow(ArtisanText.LIST_SCREEN_NAME).performClick()
        assertEquals("tab/Farm/machines/list", route())
        back()
        waitFor(rootRow(MachinesRootMetric.CALCULATOR_TITLE))
        assertEquals("tab/Farm/machines", route())

        rootRow(MachinesRootMetric.CALCULATOR_TITLE).performClick()
        assertEquals("tab/Farm/machines/calculator", route())
        tab(ShellTab.Farm).assertIsSelected()
    }

    /** iOS `testAMachineRowPushesItsDetailAndTheCalculatorOpensPreset` (the detail half): Keg's row pushes its page. */
    @Test
    fun aMachineRowPushesItsPage() {
        openTheList()
        machineRow(KEG).performScrollTo().performClick()
        assertEquals("tab/Farm/machine/$KEG", route())
        waitFor(heading("Keg"))
        tab(ShellTab.Farm).assertIsSelected()
    }

    /**
     * iOS `testTheRenderedMachineListComposesItsPartsAndItsRowsAct`: the bar "Machine list" with the farm line, the field
     * "Search machines", "Sort & filter", every machine in the table's in-game order with its sprite, "<source> · N
     * recipes" and its box. Ticking Keg's box stores `machines/(BC)12` completed and checks the row; the search matches
     * what a machine makes ("wine": Keg and Cask). Back from a page keeps the search and the scroll.
     */
    @Test
    fun theRenderedMachineListComposesItsPartsAndItsRowsAct() {
        openTheList()
        compose.onNodeWithContentDescription("${ArtisanText.LIST_SCREEN_NAME}, Test Farm").assertExists()
        compose.onNode(hasSetTextAction() and hasContentDescription(ArtisanText.PLACEHOLDER)).assertExists()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).assertExists()
        assertTrue(compose.onAllNodes(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNodes().isEmpty())

        // In the table's in-game order, from the top (the rows below the fold are not composed).
        val drawn = drawnNames()
        assertTrue("several rows drawn: $drawn", drawn.size >= 5)
        assertEquals(tables.machines.map { it.name }.take(drawn.size), drawn)
        // Keg's words: its source, then its recipe count from the recipes table.
        val keg = checkNotNull(tables.machine(KEG))
        val kegLabel = "Keg, ${keg.source.text} · ${tables.recipes(KEG).size} recipes"
        assertFalse(isSelected(machineRow(KEG).performScrollTo()))
        assertEquals(kegLabel, machineRow(KEG).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single())

        // The box is a check-off on the current farm.
        tickBox(machineRow(KEG))
        waitOwned(setOf(KEG))
        compose.waitUntil(TIMEOUT) { runCatching { machineRow(KEG).assertIsSelected() }.isSuccess }
        tickBox(machineRow(KEG))
        waitOwned(emptySet())

        // The search reads what a machine makes: "wine" keeps Keg (Wine) and Cask (it ages Wine).
        search().performTextInput("wine")
        compose.waitUntil(TIMEOUT) { drawnNames() == listOf("Keg", "Cask") }
        machineRow(KEG).performClick()
        waitFor(heading("Keg"))
        back()
        waitForRows()
        assertEquals(listOf("Keg", "Cask"), drawnNames())
        compose.onNode(hasSetTextAction() and hasText("wine")).assertExists()

        // Back keeps the scroll: the last machine, opened and closed, is still in view and the first is not.
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.waitUntil(TIMEOUT) { drawnIds().firstOrNull() == tables.machines.first().id }
        val last = tables.machines.last().id
        list().performScrollToNode(hasTestTag(MachineListMetric.rowTag(last)))
        compose.waitForIdle()
        machineRow(last).assertIsDisplayed()
        assertFalse(tables.machines.first().id in drawnIds())
        machineRow(last).performClick()
        assertEquals("tab/Farm/machine/$last", route())
        back()
        waitFor(machineRow(last))
        machineRow(last).assertIsDisplayed()
        assertFalse(tables.machines.first().id in drawnIds())
    }

    /**
     * iOS `testTheRenderedDetailShowsOwnedAndTheRecipes`: the page shows its title, its source, "Owned" (the Machine
     * list's flag), "Open Keg" and the "Recipes" plank over a row per recipe; a recipe row opens its output's item page
     * on the same tab, and "Open Keg" the machine's own.
     */
    @Test
    fun theRenderedPageShowsOwnedAndTheRecipes() {
        openTheList()
        machineRow(KEG).performScrollTo().performClick()
        waitFor(compose.onNodeWithTag(MachinePageMetric.OWNED_TAG))
        heading("Keg").assertExists()
        // The bar is the name alone (no farm line), and no Report button.
        compose.onNodeWithContentDescription("Keg").assertExists()
        assertTrue(compose.onAllNodes(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNodes().isEmpty())
        val keg = checkNotNull(tables.machine(KEG))
        compose.onNode(hasText(keg.source.text)).assertExists()
        compose.onNodeWithTag(MachinePageMetric.OPEN_TAG).assertExists()
        compose.onNode(hasContentDescription(ArtisanText.open("Keg"))).assertExists()
        compose.onNode(hasText(ArtisanText.RECIPES_TITLE), useUnmergedTree = true).performScrollTo().assertExists()
        val recipes = tables.recipes(KEG)
        assertTrue(recipes.isNotEmpty())
        recipes.forEach { recipe ->
            compose.onNodeWithTag("artisan.machine.recipe.${recipe.id}").performScrollTo().assertExists()
        }

        // Owned ticks the list's flag and stays on the page.
        val ownedRow = compose.onNodeWithTag(MachinePageMetric.OWNED_TAG).performScrollTo()
        assertFalse(isSelected(ownedRow))
        ownedRow.performClick()
        waitOwned(setOf(KEG))
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNodeWithTag(MachinePageMetric.OWNED_TAG).assertIsSelected() }.isSuccess
        }
        assertEquals("tab/Farm/machine/$KEG", route())
        back()
        waitFor(machineRow(KEG))
        machineRow(KEG).performScrollTo()
        compose.waitUntil(TIMEOUT) { runCatching { machineRow(KEG).assertIsSelected() }.isSuccess }

        // A recipe row opens its output's item page on the Farm tab.
        machineRow(KEG).performClick()
        val wine = recipes.single { it.id == "keg:wine" }
        waitFor(compose.onNodeWithTag("artisan.machine.recipe.${wine.id}"))
        compose.onNodeWithTag("artisan.machine.recipe.${wine.id}").performScrollTo().performClick()
        assertEquals("tab/Farm/item/${wine.output.itemId}", route())
        back()
        // ASV-530: the page draws again after Back; wait for "Open Keg" before scrolling to it.
        waitFor(compose.onNodeWithTag(MachinePageMetric.OPEN_TAG))
        compose.onNodeWithTag(MachinePageMetric.OPEN_TAG).performScrollTo().performClick()
        assertEquals("tab/Farm/item/$KEG", route())
        tab(ShellTab.Farm).assertIsSelected()
    }

    /**
     * The empty-state row (iOS `resolve`): a search that matches nothing draws "Nothing matches…", whose tap clears the
     * field and brings every machine back; with Completed hidden and every machine owned it draws "All done…", whose tap
     * shows the completed machines again (and saves that choice).
     */
    @Test
    fun theEmptyRowClearsTheSearchOrShowsTheCompleted() {
        openTheList()
        val all = drawnIds()
        search().performTextInput("zzz")
        val noMatches = emptyRow(StardewComponentStrings.NO_MATCHES)
        waitFor(noMatches)
        assertTrue(drawnIds().isEmpty())
        noMatches.performClick()
        compose.waitUntil(TIMEOUT) { drawnIds() == all }
        compose.onNode(hasSetTextAction() and hasText("zzz")).assertDoesNotExist()
        assertEquals("", timed { checkNotNull(heldInTheGroup().source.value).list.search.first() })

        // Every machine owned, Completed hidden: "All done".
        timed { tables.machines.forEach { MachinesProgress(farmStore).setOwned(farmId, it.id, true) } }
        listOptions.save(ListDisplayOptions(showCompleted = false), MachineListModel.LIST_ID)
        back()
        waitFor(rootRow(ArtisanText.LIST_SCREEN_NAME))
        rootRow(ArtisanText.LIST_SCREEN_NAME).performClick()
        val allDone = emptyRow(StardewComponentStrings.ALL_DONE)
        waitFor(allDone)
        assertTrue(drawnIds().isEmpty())
        allDone.performClick()
        compose.waitUntil(TIMEOUT) { drawnIds() == all }
        assertEquals(true, listOptions.options(MachineListModel.LIST_ID).showCompleted)
    }

    /**
     * The group's model outlives a list entry, so a list opened again can find it still holding an earlier visit's
     * search. Drawn with such a stale state ("wine": Keg and Cask) and a field that is empty, the list draws its header
     * alone, never those rows; once the state carries the field's search, the rows draw. In the shell, the list opened
     * again after "wine" shows every machine and an empty field.
     */
    @Test
    fun aListOpenedAgainNeverShowsTheLastSearch() {
        val stale = MachineListModel.state(tables, farmId, emptySet(), ListDisplayOptions(), "wine")
        assertEquals(listOf("Keg", "Cask"), stale.names)
        val fresh = MachineListModel.state(tables, farmId, emptySet(), ListDisplayOptions(), "")
        var state by mutableStateOf(stale)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                MachineList(
                    state = state,
                    menu = null,
                    farmName = "Test Farm",
                    graph = null,
                    onSearch = {},
                    onResolve = {},
                    onToggle = {},
                    onOpen = {},
                )
            }
        }
        compose.waitForIdle()
        search().assertExists()
        assertTrue("the stale search's rows never draw", drawnIds().isEmpty())
        state = fresh
        compose.waitForIdle()
        assertEquals(tables.machines.map { it.id }.take(drawnIds().size), drawnIds())
        assertTrue(drawnIds().isNotEmpty())
    }

    /**
     * The header-only gate latches: once the state has carried the field's search, a keystroke the model has not yet
     * answered (here never, `onSearch = {}`) keeps the rows drawn, so typing never blanks the list between keystrokes.
     */
    @Test
    fun onceCaughtUpTheRowsStayWhileTheModelCatchesUpWithAKeystroke() {
        val fresh = MachineListModel.state(tables, farmId, emptySet(), ListDisplayOptions(), "")
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                MachineList(
                    state = fresh,
                    menu = null,
                    farmName = "Test Farm",
                    graph = null,
                    onSearch = {},
                    onResolve = {},
                    onToggle = {},
                    onOpen = {},
                )
            }
        }
        compose.waitForIdle()
        val drawn = drawnIds()
        assertTrue(drawn.isNotEmpty())
        search().performTextInput("w")
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText("w")).assertExists()
        assertEquals(drawn, drawnIds())
    }

    /** In the shell: after "wine", Back and the list again shows every machine and an empty field. */
    @Test
    fun aListOpenedAgainStartsWithAnEmptySearch() {
        openTheList()
        val all = drawnIds()
        search().performTextInput("wine")
        compose.waitUntil(TIMEOUT) { drawnNames() == listOf("Keg", "Cask") }
        back()
        waitFor(rootRow(ArtisanText.LIST_SCREEN_NAME))
        rootRow(ArtisanText.LIST_SCREEN_NAME).performClick()
        compose.waitUntil(TIMEOUT) { drawnIds() == all }
        compose.onNode(hasSetTextAction() and hasText("wine")).assertDoesNotExist()
        assertEquals("", checkNotNull(heldInTheGroup().source.value).list.search.value)
    }

    private fun emptyRow(message: String) = compose.onNode(hasText(message) and hasClickAction())

    /** The Machines group's holder on the Farm tab (the screens put it there). */
    private fun heldInTheGroup(): MachinesSourceHolder =
        heldIn(compose.runOnIdle { nav.getBackStackEntry(MachinesRoutes.group(ShellTab.Farm)) })

    /** iOS `openSearchResult`'s `.machine`: a result searched on Explore opens the page on Explore. */
    @Test
    fun aMachineSearchResultOpensItsPageOnTheSearchedTab() {
        val entity = timed { MachineSearchProvider(guideData).searchEntities() }.single { it.id == "machine:$KEG" }
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, navigator()) }
        assertEquals("tab/Explore/machine/$KEG", route())
        waitFor(heading("Keg"))
        waitFor(compose.onNodeWithTag(MachinePageMetric.OWNED_TAG))
        tab(ShellTab.Explore).assertIsSelected()
    }

    /**
     * iOS `openSearchResult`: "an id the table no longer holds falls back to Machines". The root draws in place on
     * `machine/(BC)999999` on Explore, and its rows push on Explore.
     */
    @Test
    fun anUnknownMachineIdShowsTheMachinesRoot() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(MachinesRoutes.machine(ShellTab.Explore, UNKNOWN))
        waitFor(rootRow(ArtisanText.LIST_SCREEN_NAME))
        rootRow(MachinesRootMetric.CALCULATOR_TITLE).assertExists()
        compose.onNodeWithContentDescription("${MachinesRootMetric.TITLE}, Test Farm").assertExists()
        assertEquals("tab/Explore/machine/$UNKNOWN", route())

        rootRow(ArtisanText.LIST_SCREEN_NAME).performClick()
        assertEquals("tab/Explore/machines/list", route())
        waitForRows()
        tab(ShellTab.Explore).assertIsSelected()
    }

    /**
     * A14, LANES rule 3: the root and the list read through one holder in the group's entry, looked up once per screen
     * and never again on recomposition; the list's model is that holder's (its search lands there).
     */
    @Test
    fun theGroupSharesOneSource() {
        // Hosted alone, with the group's entry a store of the test's: count every lookup.
        val group = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
        val lookups = mutableListOf<String>()
        val deps = FarmDependencies(
            guideData = guideData,
            farmStore = farmStore,
            push = {},
            openItem = {},
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            backStackEntry = { route -> lookups += route; group },
        )
        var showsList by mutableStateOf(false)
        // The bar's farm line: both screens' bodies read it (rememberShellFarmName), so each change recomposes the
        // screen itself, the call to rememberMachinesSource included (not only this host lambda, which strong skipping
        // would let the screens skip).
        val farmName = MutableStateFlow<String?>("Test Farm")
        val environment = ShellEnvironment(guideData, farmStore, composer, farmName = farmName)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    if (showsList) MachineListScreen(deps, ShellTab.Farm) else MachinesRootScreen(deps, ShellTab.Farm)
                }
            }
        }
        compose.waitForIdle()
        val held = heldIn(group)
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { held.source.value } != null }
        val one = listOf(MachinesRoutes.group(ShellTab.Farm))
        recomposeThroughTheFarmLine(farmName, MachinesRootMetric.TITLE, "root")
        assertEquals(one, lookups)

        showsList = true
        waitForRows()
        val two = List(2) { MachinesRoutes.group(ShellTab.Farm) }
        assertEquals(two, lookups)
        recomposeThroughTheFarmLine(farmName, ArtisanText.LIST_SCREEN_NAME, "list")
        assertEquals(two, lookups)
        assertSame(held, heldIn(group))
        search().performTextInput("wine")
        compose.waitUntil(TIMEOUT) { drawnNames() == listOf("Keg", "Cask") }
        assertEquals("wine", checkNotNull(held.source.value).list.search.value)
        assertEquals(two, lookups)
        recomposeThroughTheFarmLine(farmName, ArtisanText.LIST_SCREEN_NAME, "searched")
        assertEquals(two, lookups)
        assertSame(held, heldIn(group))
    }

    /** Renames the bar's farm line three times, each time waiting for [title]'s bar to draw the new name. */
    private fun recomposeThroughTheFarmLine(farmName: MutableStateFlow<String?>, title: String, tag: String) {
        repeat(3) { index ->
            val name = "Farm $tag $index"
            farmName.value = name
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasContentDescription("$title, $name")).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    /** In the shell, the Machines group's entry holds the one source for the root and the list, and Back keeps it. */
    @Test
    fun theGroupsSourceLivesInTheGroupsEntry() {
        openTheRoot()
        val entry = compose.runOnIdle { nav.getBackStackEntry(MachinesRoutes.group(ShellTab.Farm)) }
        val rootHeld = heldIn(entry)
        rootRow(ArtisanText.LIST_SCREEN_NAME).performClick()
        waitForRows()
        assertSame(entry, compose.runOnIdle { nav.getBackStackEntry(MachinesRoutes.group(ShellTab.Farm)) })
        assertSame(rootHeld, heldIn(entry))
        search().performTextInput("wine")
        compose.waitUntil(TIMEOUT) { checkNotNull(rootHeld.source.value).list.search.value == "wine" }
        back()
        waitFor(rootRow(ArtisanText.LIST_SCREEN_NAME))
        assertSame(rootHeld, heldIn(entry))
        assertNotNull(rootHeld.source.value)
    }

    /** The holder already in [owner]'s store; never creates one (the screens put it there). */
    private fun heldIn(owner: ViewModelStoreOwner): MachinesSourceHolder = compose.runOnIdle {
        val factory = viewModelFactory { initializer<MachinesSourceHolder> { error("no shared source") } }
        ViewModelProvider.create(owner, factory)[MachinesSourceHolder.KEY, MachinesSourceHolder::class]
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val KEG = "(BC)12"
        const val UNKNOWN = "(BC)999999"
    }
}
