package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.JojaSnapshot
import kotlinx.coroutines.flow.first
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterJoja
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.jojaProjects
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-213: the Community Center screen's Joja state ([JojaChecklist] inside [CommunityCenterScreen]) over the real
 * `JojaProjects.json` and an in-memory Room, opened from the Checklists hub for the ticket's criterion, and on its own
 * for the rest. The route is set through [FarmStore.updateContext], as Farm Settings will (S6).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h40000dp")
class JojaChecklistTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("cc-joja-test", Context.MODE_PRIVATE),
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

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        setRoute(FarmRoute.JOJA)
    }

    // Hosts

    /** The shell, on the Checklists tab, with the hub's "Community Center" row tapped. */
    private fun openFromTheHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(CommunityCenterStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForJojaRows()
    }

    /** The screen alone; with [waitForRows], once its project rows are drawn. */
    private fun show(waitForRows: Boolean = true) {
        val deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = listOptions,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { CommunityCenterScreen(deps, ShellTab.Checklists) }
            }
        }
        if (waitForRows) waitForJojaRows()
    }

    private fun waitForJojaRows() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(JojaChecklistMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun setRoute(route: FarmRoute) = runBlocking { farmStore.updateContext(farmId, FarmContext(route = route)) }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    /** The project rows' names (the first part of their content description), top to bottom. */
    private fun names(): List<String> =
        compose.onAllNodesWithTag(JojaChecklistMetric.ROW_TAG).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.ContentDescription].single().substringBefore(", ")
        }

    private fun projectRow(name: String): SemanticsNodeInteraction = compose.onNode(
        hasTestTag(JojaChecklistMetric.ROW_TAG) and
            SemanticsMatcher("named $name") {
                it.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()?.startsWith("$name, ") == true
            },
    )

    /** The TalkBack custom actions' names on the row of project [name]. */
    private fun actions(name: String): List<String> =
        projectRow(name).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun plank(gold: String): Boolean = compose.onAllNodes(
        hasContentDescription("${CommunityCenterJoja.GOLD_TITLE}, $gold"),
    ).fetchSemanticsNodes().isNotEmpty()

    private fun storedJoja(): List<String> =
        db.getTrackerProgressDao().allRows(farmId).filter { it.domain == TrackerDomains.JOJA && it.completed }.map { it.entityId }

    // Ticket criteria

    /** ASV-693 E2: a restore draws the header alone until the projects are read again; the scroll comes back with them. */
    @Test
    @Config(qualifiers = "w411dp-h320dp")
    fun theScrollSurvivesARestoreWhoseProjectsArriveLate() {
        val snapshot = runBlocking {
            val farm = checkNotNull(farmStore.currentFarm().first())
            CommunityCenterJoja(farmStore, guideData).snapshot(farm).first()
        }
        var gate = CompletableDeferred<Unit>().apply { complete(Unit) }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val loaded by produceState<JojaSnapshot?>(null) {
                gate.await()
                value = snapshot
            }
            StardewTheme(darkTheme = false, language = "en") {
                JojaChecklist(snapshot = loaded, store = listOptions, farmName = null, onToggle = {})
            }
        }
        compose.waitForIdle()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(4)
        compose.waitForIdle()
        fun drawn() = compose.onAllNodesWithTag(JojaChecklistMetric.ROW_TAG).fetchSemanticsNodes().map { it.boundsInRoot.top }
        val before = drawn()
        assertTrue("no rows", before.isNotEmpty())

        gate = CompletableDeferred()
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertTrue("the projects were not held back", drawn().isEmpty())
        compose.runOnIdle { gate.complete(Unit) }
        compose.waitForIdle()

        assertEquals(before, drawn())
    }

    @Test
    fun aJojaFarm_opensTheJojaState_tickingBridgeRepair_andSwitchingBackKeepsTheBundles() {
        // A Community Center check-off made before the farm went Joja.
        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true) }
        openFromTheHub()

        assertEquals("tab/Checklists/communityCenter", route())
        assertEquals(6, names().size)
        assertEquals("JojaMart Membership", names().first())
        assertTrue(plank("140,000g"))
        // No shopping row, no Remixed line, no bundle rows.
        compose.onNodeWithTag(CommunityCenterListMetric.SHOPPING_TAG).assertDoesNotExist()
        compose.onNodeWithTag(CommunityCenterListMetric.REMIXED_TAG).assertDoesNotExist()
        compose.onNodeWithTag(CommunityCenterListMetric.ROW_TAG).assertDoesNotExist()

        projectRow("Bridge Repair").performClick()
        compose.waitUntil(TIMEOUT) { plank("115,000g") }

        val stored = db.getTrackerProgressDao().allRows(farmId).single { it.domain == TrackerDomains.JOJA }
        assertEquals("joja", stored.domain)
        assertEquals("joja-bridge", stored.entityId)
        assertTrue(stored.completed)
        projectRow("Bridge Repair").assertIsSelected()
        assertEquals("tab/Checklists/communityCenter", route())

        setRoute(FarmRoute.COMMUNITY_CENTER)
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CommunityCenterListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithTag(JojaChecklistMetric.ROW_TAG).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        compose.onNode(hasTestTag(CommunityCenterListMetric.ROW_TAG) and hasContentDescription("Parsnip")).assertIsSelected()
        assertTrue(compose.onAllNodes(hasContentDescription("Spring Crops Bundle, 1 of 4")).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag(CommunityCenterListMetric.SHOPPING_TAG).assertExists()
        assertEquals(listOf("joja-bridge"), storedJoja())

        // And back again: the Joja check-off is still there.
        setRoute(FarmRoute.JOJA)
        waitForJojaRows()
        compose.waitUntil(TIMEOUT) { plank("115,000g") }
        projectRow("Bridge Repair").assertIsSelected()
    }

    // The rest of the state

    @Test
    fun theRows_areInGameOrder_withCostAndUnlockUnderTheName() {
        show()

        assertEquals(
            listOf(
                "JojaMart Membership", "Minecart Repair", "Glittering Boulder Removal", "Bridge Repair",
                "Greenhouse", "Bus Repair",
            ),
            names(),
        )
        val membership = runBlocking { guideData.jojaProjects() }.single { it.isMembership }
        projectRow("JojaMart Membership").assert(
            hasContentDescription("JojaMart Membership, ${CommunityCenterJoja.details(membership)}"),
        )
        compose.onNodeWithText("Search projects").assertExists()
    }

    @Test
    fun theBox_togglesTheProject_onAndOff() {
        show()
        // The box is wired: TalkBack offers its toggle as the row's action, named for what it does next.
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actions("Bus Repair"))

        tapBox("Bus Repair")
        compose.waitUntil(TIMEOUT) { plank("100,000g") }
        projectRow("Bus Repair").assertIsSelected()
        assertEquals(listOf("joja-bus"), storedJoja())
        assertEquals(listOf(StardewComponentStrings.MARK_NOT_DONE), actions("Bus Repair"))

        tapBox("Bus Repair")
        compose.waitUntil(TIMEOUT) { plank("140,000g") }
        projectRow("Bus Repair").assert(hasStateDescription(StardewComponentStrings.NOT_DONE))
        assertTrue(storedJoja().isEmpty())
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actions("Bus Repair"))
    }

    @Test
    fun aSearchThatMatchesNothing_showsNoMatches_whichClearsTheSearch() {
        show()

        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        compose.waitUntil(TIMEOUT) { names().isEmpty() }
        compose.onNodeWithText(StardewComponentStrings.NO_MATCHES).assertExists().performClick()

        compose.waitUntil(TIMEOUT) { names().size == 6 }
        // The plank still sums every unchecked project.
        assertTrue(plank("140,000g"))
    }

    @Test
    fun aSearch_narrowsTheRows() {
        show()

        compose.onNode(hasSetTextAction()).performTextInput("repair")
        compose.waitUntil(TIMEOUT) { names().size == 3 }
        assertEquals(listOf("Minecart Repair", "Bridge Repair", "Bus Repair"), names())
    }

    @Test
    fun hidingCompleted_withEverythingDone_showsAllDone_whichShowsThemAgain() {
        runBlocking {
            guideData.jojaProjects().forEach {
                farmStore.setCompleted(farmId, TrackerDomains.JOJA, CommunityCenterJoja.key(it), true)
            }
        }
        listOptions.save(ListDisplayOptions(showCompleted = false), CommunityCenterJoja.LIST_ID)
        show(waitForRows = false)
        // Every row is checked and hidden: one row offers the way out.
        compose.waitUntil(TIMEOUT) { plank("0g") }
        assertTrue(names().isEmpty())
        compose.onNodeWithText(StardewComponentStrings.ALL_DONE).assertExists().performClick()

        compose.waitUntil(TIMEOUT) { names().size == 6 }
        assertTrue(listOptions.options(CommunityCenterJoja.LIST_ID).showCompleted)
    }

    @Test
    fun theFarmLine_isTheFarmsName() {
        show()
        compose.onNodeWithContentDescription("${CommunityCenterStrings.TITLE}, Test Farm").assertExists()
    }

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(name: String) {
        projectRow(name).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
