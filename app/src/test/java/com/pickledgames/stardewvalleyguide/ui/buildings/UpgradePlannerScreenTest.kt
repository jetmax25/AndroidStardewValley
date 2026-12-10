package com.pickledgames.stardewvalleyguide.ui.buildings

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.buildings.BuildingsCatalog
import com.pickledgames.stardewvalleyguide.buildings.BuildingsListModel
import com.pickledgames.stardewvalleyguide.buildings.BuildingsProgress
import com.pickledgames.stardewvalleyguide.buildings.BuildingsReads
import com.pickledgames.stardewvalleyguide.buildings.UpgradeKind
import com.pickledgames.stardewvalleyguide.buildings.UpgradePlannerModel
import com.pickledgames.stardewvalleyguide.buildings.UpgradePlannerState
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-472: the upgrade planner ([UpgradePlannerScreen]) over the bundled Buildings, ToolUpgrades and Renovations tables,
 * the item graph and an in-memory Room, in the real shell. It ports iOS `BuildingsScreenTests`
 * (`testTheRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems`, `testAnEmptyPlannerSaysHowToAddATarget`)
 * at `034ccf35` by name, and adds the ticket's `planningOnThePageShowsHereAfterBack`, the holder tests (A14, A18) and
 * the loading rule (LANES rule 6). ASV-545 adds the planner model kept off the holder's scope, the real screen's loading
 * rule while Room's thread is held, and a material opened off the Farm tab (BACKLOG 14.3.6). Routes are asserted with
 * [ShellNavigator.currentRoute]; expected texts are iOS's, written out here, never read from the model. Every
 * `runBlocking` is under [withTimeout]; every wait holds the condition the next line asserts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp")
class UpgradePlannerScreenTest {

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
        context.getSharedPreferences("upgrade-planner-screen-test", Context.MODE_PRIVATE),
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
     * The page's boxes take `BuildingsProgress.lockFor` (process-wide, held across Room hops): wait, bounded, before the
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

    private fun showShell() {
        val environment = ShellEnvironment(guideData, farmStore, composer, farmName = MutableStateFlow("Test Farm"))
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

    /** The shell on [tab] with the planner pushed on it: the planner is its Buildings group's only screen. */
    private fun openThePlanner(tab: ShellTab = ShellTab.Farm) {
        showShell()
        tab(tab).performClick()
        push(BuildingsRoutes.planner(tab))
        waitFor(content())
    }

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
        compose.waitUntil(TIMEOUT) { exists(node) }
    }

    private fun exists(node: SemanticsNodeInteraction): Boolean = runCatching { node.fetchSemanticsNode() }.isSuccess

    private fun waitForLabel(node: SemanticsNodeInteraction, expected: String) {
        compose.waitUntil(TIMEOUT) { runCatching { label(node) }.getOrNull() == expected }
    }

    private fun label(node: SemanticsNodeInteraction): String =
        node.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    private fun row(ref: UpgradeRef) = compose.onNodeWithTag(StardewTrackerListMetric.rowTag(BuildingsListModel.LIST_ID, ref.rowId))

    private fun scrollToRow(ref: UpgradeRef) {
        val tag = StardewTrackerListMetric.rowTag(BuildingsListModel.LIST_ID, ref.rowId)
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag)) }.isSuccess
        }
    }

    private fun plannerRow() = compose.onNodeWithTag(BuildingsListMetric.PLANNER_TAG)

    /** The planner's scrolling column: drawn only once the farm's progress is read. */
    private fun content() = compose.onNodeWithTag(UpgradePlannerMetric.SCREEN_TAG)

    private fun empty() = compose.onNodeWithTag(UpgradePlannerMetric.EMPTY_TAG)

    private fun clint() = compose.onNodeWithTag(UpgradePlannerMetric.CLINT_TAG)

    private fun gold() = compose.onNodeWithTag(UpgradePlannerMetric.GOLD_TAG)

    private fun target(ref: UpgradeRef) = compose.onNodeWithTag(UpgradePlannerMetric.targetTag(ref.rowId))

    private fun material(itemId: String) = compose.onNodeWithTag("buildings.material.$itemId")

    /** A plank: a heading whose label is its title. */
    private fun plank(title: String) = compose.onNode(hasContentDescription(title) and isHeading())

    private fun bar(title: String) = compose.onNodeWithContentDescription(title)

    /** The farm's progress as the host, for setting up. */
    private fun progress(): BuildingsProgress = BuildingsReads(catalog, farmStore, ChecklistPlayer.HOST).progress(farmId)

    private fun plan(vararg refs: UpgradeRef) = timed { refs.forEach { progress().setPlanned(it, true) } }

    /** The holder already in [owner]'s store; never creates one (the screens put it there). */
    private fun heldIn(owner: ViewModelStoreOwner): BuildingsSourceHolder = compose.runOnIdle {
        val factory = viewModelFactory { initializer<BuildingsSourceHolder> { error("no shared source") } }
        ViewModelProvider.create(owner, factory)[BuildingsSourceHolder.KEY, BuildingsSourceHolder::class]
    }

    private fun holds(owner: ViewModelStoreOwner): Boolean = runCatching { heldIn(owner) }.isSuccess

    private fun currentEntry(): ViewModelStoreOwner = compose.runOnIdle { checkNotNull(nav.currentBackStackEntry) }

    private fun groupEntry(tab: ShellTab) =
        compose.runOnIdle { runCatching { nav.getBackStackEntry(BuildingsRoutes.group(tab)) }.getOrNull() }

    // iOS BuildingsScreenTests

    /**
     * iOS `testTheRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems`: on Spring 27 with Coop, Big Coop
     * and the Copper Pickaxe planned, the planner draws the "Targets", "Clint's Blacksmith" and "Shopping list" planks,
     * Clint's line ("ready on Summer 1"), "Gold: 16,000g", Big Coop's row (it pushes Big Coop's page) and the materials
     * "Wood × 700" (at least 44 dp tall) and "Copper Bar × 5", which open their items; all on the Farm tab. The bar is
     * "Upgrade planner" with the farm line, and no Report button.
     */
    @Test
    fun theRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems() {
        timed { farmStore.updateContext(farmId) { it.copy(day = 27, season = Season.SPRING) } }
        plan(COOP, BIG_COOP, COPPER_PICKAXE)
        openThePlanner()
        waitFor(target(COPPER_PICKAXE))
        assertEquals("tab/Farm/buildings/planner", route())
        bar("Upgrade planner, Test Farm").assertExists()
        assertTrue(compose.onAllNodes(hasContentDescription(StardewReportButtonMetric.LABEL)).fetchSemanticsNodes().isEmpty())
        for (title in listOf("Targets", "Clint's Blacksmith", "Shopping list")) {
            assertTrue("no $title", exists(plank(title)))
        }
        assertEquals("Copper Pickaxe: Clint keeps the tool for 2 days — ready on Summer 1", label(clint()))
        assertEquals("Gold: 16,000g", label(gold()))
        assertFalse("the empty text drew beside targets", exists(empty()))
        assertEquals("Coop, 4,000g · Wood × 300, Stone × 100", label(target(COOP)))
        assertEquals("Copper Pickaxe, 2,000g · Copper Bar × 5", label(target(COPPER_PICKAXE)))

        assertEquals("Big Coop, 10,000g · Wood × 400, Stone × 150", label(target(BIG_COOP)))
        target(BIG_COOP).performScrollTo().performClick()
        assertEquals("tab/Farm/upgrade/building:bigCoop", route())
        waitFor(compose.onNode(isHeading() and hasText("Big Coop")))
        back()
        waitFor(material(WOOD))

        val wood = material(WOOD).performScrollTo()
        assertEquals("Wood × 700", label(wood))
        wood.assertHeightIsAtLeast(44.dp)
        wood.performClick()
        assertEquals("tab/Farm/item/$WOOD", route())
        back()
        waitFor(material(COPPER_BAR))
        val bars = material(COPPER_BAR).performScrollTo()
        assertEquals("Copper Bar × 5", label(bars))
        bars.performClick()
        assertEquals("tab/Farm/item/$COPPER_BAR", route())
        tab(ShellTab.Farm).assertIsSelected()
    }

    /**
     * The ticket's own figures for the test above: Big Coop and the Gold Pickaxe planned on Spring 27 draw Clint's line
     * for the Gold Pickaxe, "Gold: 20,000g", and "Wood × 400", which opens Wood's item route.
     */
    @Test
    fun bigCoopAndTheGoldPickaxeOnSpring27DrawClintTheGoldAndWood() {
        timed { farmStore.updateContext(farmId) { it.copy(day = 27, season = Season.SPRING) } }
        plan(BIG_COOP, GOLD_PICKAXE)
        openThePlanner()
        waitFor(target(GOLD_PICKAXE))
        assertEquals("Gold Pickaxe: Clint keeps the tool for 2 days — ready on Summer 1", label(clint()))
        assertEquals("Gold: 20,000g", label(gold()))
        val wood = material(WOOD).performScrollTo()
        assertEquals("Wood × 400", label(wood))
        wood.performClick()
        assertEquals("tab/Farm/item/$WOOD", route())
    }

    /**
     * iOS `testAnEmptyPlannerSaysHowToAddATarget`: with no target the planner draws the empty text and no "Shopping
     * list" (nor "Targets", Clint's plank or the gold).
     */
    @Test
    fun anEmptyPlannerSaysHowToAddATarget() {
        openThePlanner()
        waitFor(empty())
        assertEquals(
            "No targets yet. Open a building, tool upgrade or renovation and tick \"In upgrade plan\".",
            label(empty()),
        )
        bar("Upgrade planner, Test Farm").assertExists()
        for (title in listOf("Shopping list", "Targets", "Clint's Blacksmith")) {
            assertFalse("an empty planner draws $title", exists(plank(title)))
        }
        assertFalse(exists(gold()))
        assertFalse(exists(clint()))
    }

    /**
     * Ticket: "In upgrade plan" ticked on Coop's page shows after Back: the list's row reads "Planned" and its planner
     * row "1 target · 4,000g"; the planner, opened from that row, lists Coop, whose row pushes Coop's page again.
     */
    @Test
    fun planningOnThePageShowsHereAfterBack() {
        openTheList()
        assertEquals("Upgrade planner, No targets yet", label(plannerRow()))
        scrollToRow(COOP)
        row(COOP).performClick()
        waitFor(compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG))
        compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG).performClick()
        compose.waitUntil(TIMEOUT) { timed { farmStore.slots(farmId, "buildingPlan", "building:coop").textValue } == "on" }
        assertEquals("on", timed { farmStore.slots(farmId, "buildingPlan", "building:coop").textValue })
        back()
        waitFor(row(COOP))
        assertEquals("tab/Farm/buildings", route())
        scrollToRow(COOP)
        waitForLabel(row(COOP), "Coop, 4,000g · Wood × 300, Stone × 100 · Planned")
        assertEquals("Coop, 4,000g · Wood × 300, Stone × 100 · Planned", label(row(COOP)))
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(BuildingsListMetric.PLANNER_TAG))
        waitForLabel(plannerRow(), "Upgrade planner, 1 target · 4,000g")
        assertEquals("Upgrade planner, 1 target · 4,000g", label(plannerRow()))

        plannerRow().performClick()
        assertEquals("tab/Farm/buildings/planner", route())
        waitFor(target(COOP))
        assertEquals("Coop, 4,000g · Wood × 300, Stone × 100", label(target(COOP)))
        assertEquals("Gold: 4,000g", label(gold()))
        target(COOP).performClick()
        assertEquals("tab/Farm/upgrade/building:coop", route())
        waitFor(compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG))
        compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG).assertIsSelected()
    }

    // iOS UpgradePlannerContent, as drawn

    /**
     * iOS `UpgradePlannerContent`: "Clint's Blacksmith" only when a target is a tool upgrade (Coop alone has none); a
     * target the farm already has still counts and reads " · Done".
     */
    @Test
    fun noToolTargetDrawsNoClintPlankAndABuiltTargetSaysDone() {
        timed { progress().toggleBuilding("coop") }
        plan(COOP)
        openThePlanner()
        waitFor(target(COOP))
        assertEquals("Coop, 4,000g · Wood × 300, Stone × 100 · Done", label(target(COOP)))
        assertTrue(exists(plank("Targets")))
        assertTrue(exists(plank("Shopping list")))
        assertFalse("Clint's plank drew with no tool target", exists(plank("Clint's Blacksmith")))
        assertFalse(exists(clint()))
        assertEquals("Gold: 4,000g", label(gold()))
        assertEquals("Stone × 100", label(material(STONE).performScrollTo()))
    }

    /** Clint's lines count from the farm's date and follow it: one line per tool target, in the checklist's order. */
    @Test
    fun clintsLinesFollowTheFarmsDate() {
        plan(GOLD_PICKAXE, COPPER_PICKAXE)
        openThePlanner()
        val spring = "Copper Pickaxe: Clint keeps the tool for 2 days — ready on Spring 3\n" +
            "Gold Pickaxe: Clint keeps the tool for 2 days — ready on Spring 3"
        waitForLabel(clint(), spring)
        assertEquals(spring, label(clint()))
        timed { farmStore.updateContext(farmId) { it.copy(day = 27, season = Season.WINTER, year = 2) } }
        val winter = "Copper Pickaxe: Clint keeps the tool for 2 days — ready on Spring 1, year 3\n" +
            "Gold Pickaxe: Clint keeps the tool for 2 days — ready on Spring 1, year 3"
        waitForLabel(clint(), winter)
        assertEquals(winter, label(clint()))
        assertEquals("tab/Farm/buildings/planner", route())
    }

    /**
     * LANES rule 6: until the farm's progress is read once (and while the catalog loads), the planner draws its bar
     * alone, never the empty text; once loaded with no target, the empty text.
     */
    @Test
    fun whileItLoadsOnlyTheBarDraws() {
        val model = UpgradePlannerModel(BuildingsReads(catalog, farmStore, ChecklistPlayer.HOST), room.scope(Dispatchers.Default))
        var state by mutableStateOf<UpgradePlannerState?>(null)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                UpgradePlanner(state = state, graph = null, farmName = "Test Farm", onOpenTarget = {}, onOpenMaterial = {})
            }
        }
        for (loading in listOf(null, UpgradePlannerState())) {
            state = loading
            compose.waitForIdle()
            bar("Upgrade planner, Test Farm").assertExists()
            assertFalse("the content drew while loading", exists(content()))
            assertFalse("the empty text drew while loading", exists(empty()))
        }

        compose.waitUntil(TIMEOUT) { model.state.value.isLoaded && model.state.value.farmId == farmId }
        assertTrue(model.state.value.isLoaded)
        state = model.state.value
        waitFor(empty())
        assertTrue(exists(empty()))
        assertTrue(exists(content()))
    }

    // Holder (A14, A18)

    /**
     * A14: the planner pushed over the list reads the group's holder (its own entry holds none), and Back finds that
     * same holder in the group's entry.
     */
    @Test
    fun thePlannerOverTheListSharesTheGroupsSource() {
        openTheList()
        val group = checkNotNull(groupEntry(ShellTab.Farm))
        val held = heldIn(group)
        plannerRow().performClick()
        waitFor(empty())
        assertEquals("tab/Farm/buildings/planner", route())
        assertFalse("the planner built its own source over the list", holds(currentEntry()))
        assertSame(held, heldIn(group))
        back()
        waitFor(row(COOP))
        assertEquals("tab/Farm/buildings", route())
        assertSame(held, heldIn(group))
    }

    /**
     * The planner as its group's only screen: pushed from the list drawn in place of an unknown upgrade on Explore, it
     * opens a Buildings group with no list in it, holds the group's source there (not in its own entry, nor the
     * fallback list's), draws its targets and pushes a target's page on Explore; Back to the fallback list pops the
     * group.
     */
    @Test
    fun thePlannerAloneInItsGroupHoldsTheGroupsSource() {
        plan(COOP)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(BuildingsRoutes.upgrade(ShellTab.Explore, "building:nope"))
        waitFor(plannerRow())
        assertNull(groupEntry(ShellTab.Explore))
        val fallback = heldIn(currentEntry())
        waitForLabel(plannerRow(), "Upgrade planner, 1 target · 4,000g")
        plannerRow().performClick()
        assertEquals("tab/Explore/buildings/planner", route())
        waitFor(target(COOP))
        val group = checkNotNull(groupEntry(ShellTab.Explore)) { "the planner opened no Buildings group" }
        assertTrue("the group's entry holds no source", holds(group))
        assertFalse("the planner built a source in its own entry", holds(currentEntry()))
        assertTrue(heldIn(group) !== fallback)
        target(COOP).performClick()
        assertEquals("tab/Explore/upgrade/building:coop", route())
        waitFor(compose.onNodeWithTag(UpgradePageMetric.PLAN_TAG))
        tab(ShellTab.Explore).assertIsSelected()
        back()
        waitFor(target(COOP))
        back()
        waitFor(plannerRow())
        assertEquals("tab/Explore/upgrade/building:nope", route())
        assertNull(groupEntry(ShellTab.Explore))
    }

    /**
     * A14, LANES rule 3: the planner looks its holder up once and never again on recomposition (the bar's farm line
     * recomposes it); the list and the planner hosted after it share the one holder of the group's entry.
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
        var showsPlanner by mutableStateOf(false)
        val farmName = MutableStateFlow<String?>("Test Farm")
        val environment = ShellEnvironment(guideData, farmStore, composer, farmName = farmName)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    if (showsPlanner) UpgradePlannerScreen(deps, ShellTab.Farm) else BuildingsListScreen(deps, ShellTab.Farm)
                }
            }
        }
        waitFor(row(COOP))
        val held = heldIn(group)
        assertEquals(listOf(BuildingsRoutes.group(ShellTab.Farm)), lookups)

        showsPlanner = true
        waitFor(empty())
        val two = List(2) { BuildingsRoutes.group(ShellTab.Farm) }
        assertEquals(two, lookups)
        repeat(3) { index ->
            val name = "Farm $index"
            farmName.value = name
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasContentDescription("Upgrade planner, $name")).fetchSemanticsNodes().isNotEmpty()
            }
        }
        assertEquals(two, lookups)
        assertSame(held, heldIn(group))
    }

    // ASV-545 (BACKLOG 14.3.6)

    /**
     * The top-level coroutines of [holder]'s `viewModelScope`: the list model's collector (the source's load has
     * finished).
     */
    private fun children(holder: BuildingsSourceHolder): Int =
        compose.runOnIdle { checkNotNull(holder.viewModelScope.coroutineContext[Job]).children.count() }

    /**
     * A14, `UpgradePlannerScreen`'s KDoc ("The planner model is this visit's, on the screen's scope"): the planner pushed
     * over the list builds its model on the screen's `rememberCoroutineScope()`, never on the group holder's
     * `viewModelScope`, so the holder's scope gains no coroutine while the planner is open and keeps none once it is
     * popped (the model's `stateIn` would stay there, collecting, for as long as the group lives). It proves only that the
     * model never runs on the holder's scope; it does not prove the visit's scope is cancelled when the planner is popped.
     */
    @Test
    fun thePlannersModelNeverRunsOnTheHoldersScope() {
        openTheList()
        val holder = heldIn(checkNotNull(groupEntry(ShellTab.Farm)))
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { holder.source.value } != null }
        val before = children(holder)
        plannerRow().performClick()
        waitFor(empty())
        assertEquals("tab/Farm/buildings/planner", route())
        assertSame(holder, heldIn(checkNotNull(groupEntry(ShellTab.Farm))))
        assertEquals("the planner put a coroutine on the holder's scope", before, children(holder))
        back()
        compose.waitUntil(TIMEOUT) { route() == "tab/Farm/buildings" && exists(row(COOP)) }
        assertEquals("tab/Farm/buildings", route())
        assertEquals("the popped planner left a coroutine on the holder's scope", before, children(holder))
    }

    /**
     * LANES rule 6 on the real screen (not [UpgradePlanner] with a hand-set state, as [whileItLoadsOnlyTheBarDraws]): with
     * Coop planned and Room's thread held by a gate, the planner pushed on the Farm tab loads its catalog (no Room read)
     * but cannot read the farm's progress, so it draws its bar alone, neither the content nor the empty text; once the
     * gate opens, Coop's target row.
     */
    @Test
    fun theRealScreenWhileRoomIsBlocked_drawsOnlyTheBar() {
        plan(COOP)
        val gate = CountDownLatch(1)
        room.db.queryExecutor.execute { gate.await(3 * TIMEOUT, TimeUnit.MILLISECONDS) }
        try {
            showShell()
            tab(ShellTab.Farm).performClick()
            push(BuildingsRoutes.planner(ShellTab.Farm))
            // The group's source (the catalog, read from the bundled tables, not Room) resumes on the main thread.
            compose.waitUntil(TIMEOUT) {
                shadowOf(Looper.getMainLooper()).idle()
                val group = groupEntry(ShellTab.Farm)
                group != null && holds(group) && compose.runOnIdle { heldIn(group).source.value } != null
            }
            compose.waitForIdle()
            assertEquals("tab/Farm/buildings/planner", route())
            bar("Upgrade planner, Test Farm").assertExists()
            assertFalse("the content drew before the farm was read", exists(content()))
            assertFalse("the empty text drew before the farm was read", exists(empty()))
            assertFalse(exists(target(COOP)))
        } finally {
            gate.countDown()
        }
        waitForLabel(target(COOP), "Coop, 4,000g · Wood × 300, Stone × 100")
        assertTrue(exists(content()))
        assertEquals("Coop, 4,000g · Wood × 300, Stone × 100", label(target(COOP)))
        assertFalse(exists(empty()))
    }

    /**
     * LANES rule 5: the planner opened on the Checklists tab opens a material's item page on that tab
     * (`tab/Checklists/item/<id>`), as [theRenderedPlannerDrawsTargetsClintGoldAndMaterialsWhichOpenTheirItems] does on
     * the Farm tab.
     */
    @Test
    fun aMaterialOnTheChecklistsTab_opensItsItemOnThatTab() {
        plan(COOP)
        openThePlanner(ShellTab.Checklists)
        assertEquals("tab/Checklists/buildings/planner", route())
        waitForLabel(material(WOOD), "Wood × 300")
        val wood = material(WOOD).performScrollTo()
        assertEquals("Wood × 300", label(wood))
        wood.performClick()
        assertEquals("tab/Checklists/item/$WOOD", route())
        tab(ShellTab.Checklists).assertIsSelected()
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val WOOD = "(O)388"
        const val STONE = "(O)390"
        const val COPPER_BAR = "(O)334"
        val COOP = UpgradeRef(UpgradeKind.BUILDING, "coop")
        val BIG_COOP = UpgradeRef(UpgradeKind.BUILDING, "bigCoop")
        val COPPER_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.copper")
        val GOLD_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.gold")
    }
}
