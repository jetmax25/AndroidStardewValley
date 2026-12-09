package com.pickledgames.stardewvalleyguide.ui.buildings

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
import androidx.compose.ui.test.SemanticsNodeInteraction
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
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotSame
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.buildings.BuildingsCatalog
import com.pickledgames.stardewvalleyguide.buildings.BuildingsListModel
import com.pickledgames.stardewvalleyguide.buildings.BuildingsListState
import com.pickledgames.stardewvalleyguide.buildings.BuildingsProgress
import com.pickledgames.stardewvalleyguide.buildings.BuildingsReads
import com.pickledgames.stardewvalleyguide.buildings.UpgradeKind
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.BuildingsSearchProvider
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-471: the Buildings list ([BuildingsListScreen]) and the upgrade page ([UpgradePageScreen]) over the bundled
 * Buildings, ToolUpgrades and Renovations tables, the item graph and an in-memory Room. It ports iOS
 * `BuildingsScreenTests` (`testTheRenderedChecklistComposesItsPartsAndItsRowsAct`, `testAComputedRowOffersNoBox`,
 * `testTheRenderedDetailDrawsItsBoxesFactsAndMaterialsWhichAct`), `BuildingsListViewModelTests
 * .testTheFactoryPushesTheDetailAndThePlanner`, `BuildingsWiringTests` (`testTheBuildingsHubRowOpensTheChecklist`,
 * `testBuildingAndRenovationBoxesAreCheckOffsAndThePlannerAndToolLevelsAreNot`) and `SearchTests`
 * (`testADeluxeBarnSearchOpensTheBuildingsDetail`, `testAnUpgradeNoLongerInTheTablesFallsBackToBuildings`) at `034ccf35`.
 * Routes are asserted with [ShellNavigator.currentRoute]; expected figures are the bundled tables' (read here), never
 * the model's. iOS's ad hook counts check-offs; Android has none, so "a check-off" is asserted as the slot written (a
 * completion flag), as `BuildingsProgressTest` does. Every `runBlocking` is under [withTimeout].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp")
class BuildingsScreenTest {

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
        context.getSharedPreferences("buildings-screen-test", Context.MODE_PRIVATE),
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
    private val catalog: BuildingsCatalog by lazy { timed { BuildingsCatalog.load(guideData) } }

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    /**
     * The boxes take `BuildingsProgress.lockFor` (process-wide, held across Room hops): wait, bounded, before the
     * database closes. Polled on the test thread through [compose]'s clock, never a blocking `withLock` on the main thread.
     */
    @After
    fun waitForTheLocks() {
        compose.waitUntil(TIMEOUT) {
            listOf(ProgressScope.HOST).none { BuildingsProgress.lockFor(farmId, it).isLocked }
        }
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

    /** The shell on the Farm tab with the hub's "Buildings" row tapped: the list, its rows drawn. */
    private fun openTheList() {
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.onNode(
            hasContentDescription(BuildingsListModel.SCREEN_TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        waitFor(row(COOP))
    }

    private fun waitFor(node: SemanticsNodeInteraction) {
        compose.waitUntil(TIMEOUT) { runCatching { node.fetchSemanticsNode() }.isSuccess }
    }

    private fun exists(node: SemanticsNodeInteraction): Boolean = runCatching { node.fetchSemanticsNode() }.isSuccess

    private fun row(ref: UpgradeRef) = compose.onNodeWithTag(StardewTrackerListMetric.rowTag(BuildingsListModel.LIST_ID, ref.rowId))

    /** Scrolls the list until [ref]'s row is composed (it may arrive with the next read). */
    private fun scrollToRow(ref: UpgradeRef) {
        val tag = StardewTrackerListMetric.rowTag(BuildingsListModel.LIST_ID, ref.rowId)
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag)) }.isSuccess
        }
    }

    private fun planner() = compose.onNodeWithTag(BuildingsListMetric.PLANNER_TAG)

    private fun heading(title: String) = compose.onNode(isHeading() and hasText(title))

    private fun actionLabels(node: SemanticsNodeInteraction): List<String> =
        node.fetchSemanticsNode().config.getOrElseNullable(SemanticsActions.CustomActions) { null }.orEmpty().map { it.label }

    private fun label(node: SemanticsNodeInteraction): String =
        node.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    /** Runs the row's "Mark done" / "Mark not done" action: the box's own tap (TalkBack's custom action). */
    private fun tickBox(node: SemanticsNodeInteraction) {
        val actions = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val action = actions.first {
            it.label == StardewComponentStrings.MARK_DONE || it.label == StardewComponentStrings.MARK_NOT_DONE
        }
        compose.runOnUiThread { action.action() }
        compose.waitForIdle()
    }

    private fun isSelected(node: SemanticsNodeInteraction): Boolean =
        node.fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.Selected) { null } == true

    private fun completed(domain: String, id: String): Boolean = timed { farmStore.slots(farmId, domain, id).completed }

    private fun waitCompleted(domain: String, id: String, expected: Boolean) {
        compose.waitUntil(TIMEOUT) { completed(domain, id) == expected }
    }

    /** The farm's progress as the host, for setting up and reading back. */
    private fun progress(): BuildingsProgress = BuildingsReads(catalog, farmStore, ChecklistPlayer.HOST).progress(farmId)

    /** The Buildings group's holder on [tab] (the list put it there). */
    private fun heldInTheGroup(tab: ShellTab = ShellTab.Farm): BuildingsSourceHolder =
        heldIn(compose.runOnIdle { nav.getBackStackEntry(BuildingsRoutes.group(tab)) })

    /** The holder already in [owner]'s store; never creates one (the screens put it there). */
    private fun heldIn(owner: ViewModelStoreOwner): BuildingsSourceHolder = compose.runOnIdle {
        val factory = viewModelFactory { initializer<BuildingsSourceHolder> { error("no shared source") } }
        ViewModelProvider.create(owner, factory)[BuildingsSourceHolder.KEY, BuildingsSourceHolder::class]
    }

    private fun listModel(): BuildingsListModel = checkNotNull(heldInTheGroup().source.value).list

    // iOS BuildingsWiringTests, BuildingsScreenTests, BuildingsListViewModelTests, SearchTests

    /**
     * iOS `testTheBuildingsHubRowOpensTheChecklist`: the Farm hub's "Buildings" row opens the checklist on the Farm tab,
     * its bar "Buildings" with the farm line, no Report button.
     */
    @Test
    fun theBuildingsHubRowOpensTheChecklist() {
        openTheList()
        assertEquals("tab/Farm/buildings", route())
        compose.onNodeWithContentDescription("Buildings, Test Farm").assertExists()
        assertTrue(compose.onAllNodes(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNodes().isEmpty())
        tab(ShellTab.Farm).assertIsSelected()
    }

    /**
     * iOS `testTheRenderedChecklistComposesItsPartsAndItsRowsAct`: the field "Search buildings", the progress plank
     * "Built, 0 of 58" (every row of the three tables), the three section planks, the pinned "Upgrade planner" row
     * ("No targets yet"; it pushes the planner), Coop's row (its cost line, "Mark done"; its tap pushes its page) and,
     * with "Relevant now" on, no Big Coop until Coop's box is ticked.
     */
    @Test
    fun theRenderedChecklistComposesItsPartsAndItsRowsAct() {
        openTheList()
        val count = catalog.tables.buildings.size + catalog.tables.toolUpgrades.size + catalog.tables.renovations.size
        assertEquals(58, count)
        compose.onNode(hasSetTextAction() and hasContentDescription("Search buildings")).assertExists()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).assertExists()
        compose.onNodeWithContentDescription("Built, 0 of $count").assertExists()
        compose.onNodeWithContentDescription("Buildings").assertExists()
        listOf("Tool upgrades", "House & renovations").forEach { section ->
            compose.waitUntil(TIMEOUT) {
                runCatching { compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription(section)) }.isSuccess
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(BuildingsListMetric.PLANNER_TAG))
        assertEquals("Upgrade planner, No targets yet", label(planner()))
        planner().performClick()
        assertEquals("tab/Farm/buildings/planner", route())
        back()
        waitFor(row(COOP))

        assertFalse("Relevant now shows Big Coop", exists(row(BIG_COOP)))
        scrollToRow(COOP)
        assertEquals("Coop, 4,000g · Wood × 300, Stone × 100", label(row(COOP)))
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actionLabels(row(COOP)))
        row(COOP).performClick()
        assertEquals("tab/Farm/upgrade/building:coop", route())
        waitFor(heading("Coop"))
        back()
        waitFor(row(COOP))
        scrollToRow(COOP)
        tickBox(row(COOP))
        waitCompleted(BUILDING, "coop", true)
        scrollToRow(BIG_COOP)
        compose.waitUntil(TIMEOUT) { runCatching { row(COOP).assertIsSelected() }.isSuccess }
    }

    /** iOS `testAComputedRowOffersNoBox`: under a ticked Big Coop, Coop draws no box (no "Mark"), Big Coop "Mark not done". */
    @Test
    fun aComputedRowOffersNoBox() {
        timed { progress().toggleBuilding("bigCoop") }
        openTheList()
        scrollToRow(COOP)
        assertTrue(actionLabels(row(COOP)).none { it.startsWith("Mark") })
        assertEquals("Coop, 4,000g · Wood × 300, Stone × 100 · Upgraded", label(row(COOP)))
        scrollToRow(BIG_COOP)
        assertEquals(listOf(StardewComponentStrings.MARK_NOT_DONE), actionLabels(row(BIG_COOP)))
    }

    /**
     * iOS `testTheRenderedDetailDrawsItsBoxesFactsAndMaterialsWhichAct`: Coop's page draws its title, the facts ("Cost:
     * 4,000g" among them), "Built" and "In upgrade plan"; the plan box writes the target ("on"), Built ticks the
     * Coop, both staying on the page; "Wood × 300" and "Stone × 100" open their items on the same tab.
     */
    @Test
    fun theRenderedPageDrawsItsBoxesFactsAndMaterialsWhichAct() {
        showShell()
        tab(ShellTab.Farm).performClick()
        push(BuildingsRoutes.upgrade(ShellTab.Farm, COOP))
        waitFor(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG))
        heading("Coop").assertExists()
        // The bar is the name alone (no farm line), and no Report button.
        compose.onNodeWithContentDescription("Coop").assertExists()
        assertTrue(compose.onAllNodes(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNodes().isEmpty())
        compose.onNode(hasText("About"), useUnmergedTree = true).assertExists()
        val facts = label(compose.onNodeWithTag(UpgradePageMetric.FACTS_TAG))
        assertTrue(facts, facts.contains("Cost: 4,000g"))
        assertTrue(facts, facts.contains("Footprint: 6 × 3 tiles"))

        val built = compose.onNodeWithTag(UpgradePageMetric.DONE_TAG)
        val plan = compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG)
        assertEquals("Built", label(built).substringBefore(","))
        assertEquals("In upgrade plan", label(plan).substringBefore(","))
        plan.performClick()
        compose.waitUntil(TIMEOUT) { timed { farmStore.slots(farmId, "buildingPlan", "building:coop").textValue } == "on" }
        compose.waitUntil(TIMEOUT) { runCatching { plan.assertIsSelected() }.isSuccess }
        built.performClick()
        waitCompleted(BUILDING, "coop", true)
        compose.waitUntil(TIMEOUT) { runCatching { built.assertIsSelected() }.isSuccess }
        assertEquals("tab/Farm/upgrade/building:coop", route())

        compose.onNode(hasText("Materials"), useUnmergedTree = true).performScrollTo().assertExists()
        val wood = compose.onNodeWithTag("buildings.material.$WOOD").performScrollTo()
        assertEquals("Wood × 300", label(wood))
        wood.performClick()
        assertEquals("tab/Farm/item/$WOOD", route())
        back()
        waitFor(compose.onNodeWithTag("buildings.material.$STONE"))
        val stone = compose.onNodeWithTag("buildings.material.$STONE").performScrollTo()
        assertEquals("Stone × 100", label(stone))
        stone.performClick()
        assertEquals("tab/Farm/item/$STONE", route())
        tab(ShellTab.Farm).assertIsSelected()
    }

    /** iOS `UpgradeDetailContent`: the done row is drawn only while the row toggles (Coop under a ticked Big Coop has none). */
    @Test
    fun aComputedPageDrawsNoDoneRow() {
        timed { progress().toggleBuilding("bigCoop") }
        showShell()
        tab(ShellTab.Farm).performClick()
        push(BuildingsRoutes.upgrade(ShellTab.Farm, COOP))
        waitFor(compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG))
        assertFalse("a computed row has a done box", exists(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG)))
        val facts = label(compose.onNodeWithTag(UpgradePageMetric.FACTS_TAG))
        assertTrue(facts, facts.contains("Built: upgraded to Big Coop"))
        // Big Coop's own page has its box, ticked.
        push(BuildingsRoutes.upgrade(ShellTab.Farm, BIG_COOP))
        waitFor(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG))
        assertTrue(isSelected(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG)))
    }

    /** iOS `UpgradeDetailContent`: "Materials" only when the row has any (a renovation has none); "Done" for a renovation. */
    @Test
    fun aPageWithNoMaterialsDrawsNoMaterialsPlank() {
        showShell()
        tab(ShellTab.Farm).performClick()
        push(BuildingsRoutes.upgrade(ShellTab.Farm, ADD_ATTIC))
        waitFor(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG))
        heading("Add Attic").assertExists()
        assertEquals("Done", label(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG)).substringBefore(","))
        compose.onNode(hasText("About"), useUnmergedTree = true).assertExists()
        assertFalse("a renovation draws Materials", exists(compose.onNode(hasText("Materials"), useUnmergedTree = true)))
        assertTrue(compose.onAllNodes(hasTestTag("buildings.material.$WOOD")).fetchSemanticsNodes().isEmpty())
        // A tool level's page: "Upgraded", its bars.
        push(BuildingsRoutes.upgrade(ShellTab.Farm, GOLD_PICKAXE))
        waitFor(compose.onNodeWithTag("buildings.material.$GOLD_BAR"))
        assertEquals("Upgraded", label(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG)).substringBefore(","))
        assertEquals("Gold Bar × 5", label(compose.onNodeWithTag("buildings.material.$GOLD_BAR")))
    }

    /**
     * iOS `testTheFactoryPushesTheDetailAndThePlanner`: the list is titled "Buildings"; its model pushes a row's page
     * titled with its name, pushes nothing for an id the tables do not hold or one that does not parse, and pushes the
     * planner. Animals' building link (`UpgradeRef(BUILDING, id)`) opens a building's page; an unknown building falls
     * back to the list.
     */
    @Test
    fun theListPushesThePageAndThePlanner() {
        openTheList()
        compose.onNodeWithContentDescription("Buildings, Test Farm").assertExists()
        val model = listModel()
        val depth = compose.runOnIdle { nav.currentBackStack.value.size }
        compose.runOnUiThread { model.open("building:deluxeCoop") }
        assertEquals("tab/Farm/upgrade/building:deluxeCoop", route())
        waitFor(heading("Deluxe Coop"))
        compose.onNodeWithContentDescription("Deluxe Coop").assertExists()
        back()
        waitFor(row(COOP))
        assertEquals("tab/Farm/buildings", route())
        compose.runOnUiThread { model.open("building:nope") }
        compose.runOnUiThread { model.open("garbage") }
        assertEquals("an unknown id pushed something", "tab/Farm/buildings", route())
        assertEquals(depth, compose.runOnIdle { nav.currentBackStack.value.size })
        compose.runOnUiThread { model.openPlannerScreen() }
        assertEquals("tab/Farm/buildings/planner", route())
        back()
        waitFor(row(COOP))

        push(BuildingsRoutes.upgrade(ShellTab.Farm, UpgradeRef(UpgradeKind.BUILDING, "coop")))
        assertEquals("tab/Farm/upgrade/building:coop", route())
        waitFor(heading("Coop"))
        back()
        waitFor(row(COOP))
        push(BuildingsRoutes.upgrade(ShellTab.Farm, UpgradeRef(UpgradeKind.BUILDING, "nope")))
        assertEquals("tab/Farm/upgrade/building:nope", route())
        waitFor(compose.onNodeWithContentDescription("Buildings, Test Farm"))
    }

    /**
     * iOS `testBuildingAndRenovationBoxesAreCheckOffsAndThePlannerAndToolLevelsAreNot`, through the screens' own model
     * and pages: Coop's and a renovation's boxes write completion flags (ticked, then unticked); a tool level (with its
     * cascade) is an int and "In upgrade plan" a text, neither a completion flag.
     */
    @Test
    fun buildingAndRenovationBoxesAreCompletionsAndPlanAndToolLevelsAreNot() {
        openTheList()
        val model = listModel()
        timed { model.toggle("building:coop") }
        assertTrue("the Coop's box is a completion", completed(BUILDING, "coop"))
        timed { model.toggle("building:coop") }
        assertFalse("unticking is a box tap too", completed(BUILDING, "coop"))
        timed { model.toggle("renovation:addAttic") }
        assertTrue("a renovation's box is a completion", completed("renovation", "addAttic"))

        timed { model.toggle("toolUpgrade:pickaxe.gold") }
        timed { model.toggle("toolUpgrade:pickaxe.gold") }
        // Big Coop's plan and the Copper Axe's plan and level, through their pages.
        push(BuildingsRoutes.upgrade(ShellTab.Farm, BIG_COOP))
        waitFor(compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG))
        compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG).performClick()
        compose.waitUntil(TIMEOUT) { timed { farmStore.slots(farmId, "buildingPlan", "building:bigCoop").textValue } == "on" }
        push(BuildingsRoutes.upgrade(ShellTab.Farm, COPPER_AXE))
        waitFor(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG))
        compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG).performClick()
        compose.waitUntil(TIMEOUT) { timed { farmStore.slots(farmId, "buildingPlan", "toolUpgrade:axe.copper").textValue } == "on" }
        compose.onNodeWithTag(UpgradePageMetric.DONE_TAG).performClick()
        compose.waitUntil(TIMEOUT) { timed { farmStore.slots(farmId, "toolUpgrade", "axe").intValue } == 1 }
        compose.waitUntil(TIMEOUT) { !BuildingsProgress.lockFor(farmId, ProgressScope.HOST).isLocked }

        assertEquals("the cascade did not reach the store", 2, timed { farmStore.slots(farmId, "toolUpgrade", "pickaxe").intValue })
        assertEquals(listOf("Big Coop", "Copper Axe"), timed { catalog.targets(progress().snapshot().first()) }.map { it.name })
        val rows = timed { db.getTrackerProgressDao().allRows(farmId) }
        assertEquals(
            "only a box is a completion flag",
            listOf("renovation/addAttic"),
            rows.filter { it.completed }.map { "${it.domain}/${it.entityId}" },
        )
    }

    /**
     * iOS `testADeluxeBarnSearchOpensTheBuildingsDetail`: the result `upgrade:building:deluxeBarn`, searched on Explore,
     * opens "Deluxe Barn"'s page on Explore.
     */
    @Test
    fun aDeluxeBarnSearchOpensItsPageOnTheSearchedTab() {
        val entity = timed { BuildingsSearchProvider(guideData).searchEntities() }.single { it.id == "upgrade:building:deluxeBarn" }
        assertEquals("Deluxe Barn", entity.title)
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, navigator()) }
        assertEquals("tab/Explore/upgrade/building:deluxeBarn", route())
        waitFor(heading("Deluxe Barn"))
        waitFor(compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG))
        compose.onNodeWithContentDescription("Deluxe Barn").assertExists()
        tab(ShellTab.Explore).assertIsSelected()
    }

    /**
     * iOS `testAnUpgradeNoLongerInTheTablesFallsBackToBuildings`: `upgrade:building:nope` draws the Buildings list in
     * place on Explore (bar "Buildings" with the farm line, the planner row, the rows), whose rows push on Explore.
     */
    @Test
    fun anUpgradeNoLongerInTheTablesFallsBackToBuildings() {
        val entity = SearchEntity("upgrade:building:nope", SearchKind.UPGRADE, "Nope", null, emptyList(), null)
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, navigator()) }
        assertEquals("tab/Explore/upgrade/building:nope", route())
        waitFor(row(COOP))
        compose.onNodeWithContentDescription("Buildings, Test Farm").assertExists()
        planner().assertExists()
        scrollToRow(COOP)
        row(COOP).performClick()
        assertEquals("tab/Explore/upgrade/building:coop", route())
        waitFor(heading("Coop"))
        tab(ShellTab.Explore).assertIsSelected()
    }

    /**
     * LANES rule 6: until the farm's progress is read once, the list draws its bar and header alone (the field), never
     * the plank, the planner row or a row; once loaded, all of them.
     */
    @Test
    fun whileItLoadsOnlyTheHeaderDraws() {
        val model = BuildingsListModel(
            BuildingsReads(catalog, farmStore, ChecklistPlayer.HOST),
            listOptions,
            room.scope(Dispatchers.Default),
        )
        var state by mutableStateOf(BuildingsListState())
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                BuildingsList(model = model, state = state, farmName = "Test Farm", onToggle = {})
            }
        }
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasContentDescription("Search buildings")).assertExists()
        compose.onNodeWithContentDescription("Buildings, Test Farm").assertExists()
        assertFalse("the planner row drew while loading", exists(planner()))
        assertFalse("a row drew while loading", exists(row(COOP)))
        assertTrue(compose.onAllNodes(hasContentDescription("Built, ", substring = true)).fetchSemanticsNodes().isEmpty())

        compose.waitUntil(TIMEOUT) { model.state.value.isLoaded && model.state.value.rows.isNotEmpty() }
        state = model.state.value
        waitFor(planner())
        waitFor(row(COOP))
        compose.onNodeWithContentDescription("Built, 0 of 58").assertExists()
    }

    /**
     * A row id that does not parse also draws the list in place, with its own source: no Buildings group is opened, and
     * the route's own entry holds the holder the list reads.
     */
    @Test
    fun aRowIdThatDoesNotParseFallsBackToBuildings() {
        showShell()
        tab(ShellTab.Farm).performClick()
        push(BuildingsRoutes.upgrade(ShellTab.Farm, "garbage"))
        waitFor(row(COOP))
        assertNull(compose.runOnIdle { runCatching { nav.getBackStackEntry(BuildingsRoutes.group(ShellTab.Farm)) }.getOrNull() })
        val own = heldIn(currentEntry())
        compose.waitUntil(TIMEOUT) { ownList(own)?.openRow != null }
    }

    // Holder and openers (A14, A18)

    private fun currentEntry(): ViewModelStoreOwner = compose.runOnIdle { checkNotNull(nav.currentBackStackEntry) }

    /** Whether [owner]'s store holds a Buildings holder; never creates one. */
    private fun holds(owner: ViewModelStoreOwner): Boolean = runCatching { heldIn(owner) }.isSuccess

    /** The list model [holder] built, once its source is loaded. */
    private fun ownList(holder: BuildingsSourceHolder): BuildingsListModel? = compose.runOnIdle { holder.source.value?.list }

    /**
     * The group's model outlives the list: while the list is drawn it carries the list's openers; once a page covers
     * the list, or the list is popped, they are dropped (no navigator of a screen not drawn); Back sets them again.
     */
    @Test
    fun theOpenersAreDroppedOnceTheListLeaves() {
        openTheList()
        val model = listModel()
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { model.openRow != null && model.openPlanner != null } }
        scrollToRow(COOP)
        row(COOP).performClick()
        waitFor(heading("Coop"))
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { model.openRow == null && model.openPlanner == null } }
        back()
        waitFor(row(COOP))
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { model.openRow != null && model.openPlanner != null } }
        back()
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { model.openRow == null && model.openPlanner == null } }
    }

    /**
     * A14: a page pushed over the list on the same tab reads the group's holder (its own entry holds none), and Back
     * finds that same holder in the group's entry.
     */
    @Test
    fun aPageOverTheListSharesTheGroupsSource() {
        openTheList()
        val group = compose.runOnIdle { nav.getBackStackEntry(BuildingsRoutes.group(ShellTab.Farm)) }
        val held = heldIn(group)
        scrollToRow(COOP)
        row(COOP).performClick()
        waitFor(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG))
        assertEquals("tab/Farm/upgrade/building:coop", route())
        assertFalse("the page built its own source over the list", holds(currentEntry()))
        assertSame(held, heldIn(group))
        back()
        waitFor(row(COOP))
        assertSame(held, heldIn(group))
    }

    /**
     * A18: the list drawn in place of an unknown id over an open Buildings group keeps its own holder, in its own entry,
     * never the group's (whose model carries the list beneath's openers and search).
     */
    @Test
    fun theFallbackListOverAGroupKeepsItsOwnSource() {
        openTheList()
        val group = heldIn(compose.runOnIdle { nav.getBackStackEntry(BuildingsRoutes.group(ShellTab.Farm)) })
        push(BuildingsRoutes.upgrade(ShellTab.Farm, "building:nope"))
        assertEquals("tab/Farm/upgrade/building:nope", route())
        waitFor(planner())
        val own = heldIn(currentEntry())
        assertNotSame(group, own)
        compose.waitUntil(TIMEOUT) { ownList(own)?.openRow != null }
    }

    /**
     * A14, LANES rule 3: each screen looks its holder up once and never again on recomposition (the bar's farm line
     * recomposes the list's body); the list and a page hosted after it share the one holder of the group's entry.
     */
    @Test
    fun theEntryIsLookedUpOncePerScreen() {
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
        var showsPage by mutableStateOf(false)
        val farmName = MutableStateFlow<String?>("Test Farm")
        val environment = ShellEnvironment(guideData, farmStore, composer, farmName = farmName)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    if (showsPage) UpgradePageScreen(deps, ShellTab.Farm, COOP.rowId) else BuildingsListScreen(deps, ShellTab.Farm)
                }
            }
        }
        waitFor(row(COOP))
        val held = heldIn(group)
        val one = listOf(BuildingsRoutes.group(ShellTab.Farm))
        assertEquals(one, lookups)
        repeat(3) { index ->
            val name = "Farm $index"
            farmName.value = name
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasContentDescription("Buildings, $name")).fetchSemanticsNodes().isNotEmpty()
            }
        }
        assertEquals(one, lookups)

        showsPage = true
        waitFor(compose.onNodeWithTag(UpgradePageMetric.DONE_TAG))
        assertEquals(List(2) { BuildingsRoutes.group(ShellTab.Farm) }, lookups)
        assertSame(held, heldIn(group))
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val BUILDING = "building"
        const val WOOD = "(O)388"
        const val STONE = "(O)390"
        const val GOLD_BAR = "(O)336"
        val COOP = UpgradeRef(UpgradeKind.BUILDING, "coop")
        val BIG_COOP = UpgradeRef(UpgradeKind.BUILDING, "bigCoop")
        val ADD_ATTIC = UpgradeRef(UpgradeKind.RENOVATION, "addAttic")
        val GOLD_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.gold")
        val COPPER_AXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "axe.copper")
    }
}
