package com.pickledgames.stardewvalleyguide.ui.farm

import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-402: the Farms list and the editor in the shell, on the Farm tab, ported by name from iOS
 * `FarmCreationFeatureTests` (`034ccf35`). Farm "Home" (the primary, current) and "Beach". Routes are asserted with
 * [ShellNavigator.currentRoute]; the store is read for what was saved.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1400dp")
class FarmsScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("farms-screen-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = buildTestShellEnvironment(
        GuideDataTestFiles.guideData(), store, composer, MutableStateFlow(null), null, MutableStateFlow(ProgressScope.HOST),
    )
    private lateinit var nav: NavHostController

    private val home = db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
    private val beach = db.getFarmDao().insertFarm(Farm("Beach", FarmType.Beach))

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    /** The shell on the Farm tab, its hub's farm line following the current farm, as `ShellActivity` feeds it. */
    private fun showFarms() {
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, home).commit()
        compose.setContent {
            nav = rememberNavController()
            val farmNames = remember { store.currentFarm().map { it?.displayName } }
            val farmName by farmNames.collectAsState(null)
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = farmName, startTab = ShellTab.Farm, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.runOnUiThread { ShellNavigator(nav).push(FarmRoutes.farms(ShellTab.Farm)) }
        waitFor(row(beach))
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun row(id: Long) = FarmsMetric.rowTag(id)

    private fun waitFor(tag: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** [text] drawn, or read by TalkBack (the bar title is one heading node, read by its words). */
    private fun waitForText(text: String) {
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasText(text) or hasContentDescription(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun rowNode(id: Long) = compose.onNode(
        hasAnyAncestor(hasTestTag(row(id))) and hasContentDescription(", ", substring = true),
    )

    @Test
    fun testTheAddNewFarmButtonIsUnderTheListAndOpensTheCreator() {
        showFarms()
        val lastRow = compose.onNodeWithTag(row(home)).fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithTag(FarmsMetric.ADD_TAG)
        assertTrue("under the rows", button.fetchSemanticsNode().boundsInRoot.top >= lastRow.bottom)
        // iOS order, by name: Beach, then Home.
        assertTrue(compose.onNodeWithTag(row(beach)).fetchSemanticsNode().boundsInRoot.bottom <= lastRow.top)
        compose.onNodeWithText(FarmsStrings.ADD_NEW_FARM).assertExists()

        button.performClick()

        assertEquals("tab/Farm/farms/edit/-1", route())
        waitForText(FarmsStrings.NEW_FARM)
    }

    @Test
    fun testTappingTheCurrentFarmOpensItsEditor() {
        showFarms()
        rowNode(home).assertIsSelected()
        compose.onNodeWithContentDescription("Home Farm, Standard Farm · Current").performClick()

        assertEquals("tab/Farm/farms/edit/$home", route())
        compose.onNodeWithTag(FarmsMetric.SHEET_TAG).assertDoesNotExist()
        waitForText(FarmsStrings.EDIT_FARM)
        waitForText("Home")
    }

    /** The only way to switch farms: the other farm's sheet, whose Switch the hub's Farm Settings line follows. */
    @Test
    fun testTappingAnotherFarmOffersTheSwitch() {
        showFarms()
        rowNode(beach).assertIsNotSelected()
        compose.onNodeWithContentDescription("Beach Farm, Beach Farm").performClick()

        assertEquals("tab/Farm/farms", route())
        val sheet = compose.onNodeWithTag(FarmsMetric.SHEET_TAG)
        sheet.assertExists()
        for (text in listOf("Beach Farm", FarmsStrings.SWITCH_TO_THIS_FARM, FarmsStrings.EDIT_FARM, FarmsStrings.CANCEL)) {
            compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(FarmsMetric.SHEET_TAG))).assertExists()
        }

        compose.onNodeWithText(FarmsStrings.SWITCH_TO_THIS_FARM).performClick()

        compose.waitUntil(TIMEOUT) { runBlocking { store.currentFarm().first()?.id } == beach }
        compose.onNodeWithTag(FarmsMetric.SHEET_TAG).assertDoesNotExist()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription("Beach Farm, Beach Farm · Current")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("the switch stays on the list", "tab/Farm/farms", route())
        compose.runOnUiThread { nav.popBackStack() }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(
                hasContentDescription("Farm Settings, Beach Farm") and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
            ).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun testChoosingAFarmTypeRelabelsTheButtonAndIsWhatSaves() {
        showFarms()
        compose.onNodeWithTag(FarmsMetric.ADD_TAG).performClick()
        waitFor(FarmEditorMetric.TYPE_TAG)
        compose.onNodeWithContentDescription("Farm type: Standard").assertExists()
        // ASV-693 18.1.5: the name says the type; no state says it again.
        compose.onNode(hasParent(hasTestTag(FarmEditorMetric.TYPE_TAG)) and hasClickAction()).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))

        compose.onNodeWithContentDescription("Farm type: Standard").performClick()
        compose.onNodeWithText("Beach").performClick()

        compose.onNodeWithContentDescription("Farm type: Beach").performClick()
        compose.onNodeWithText("Beach").assertIsSelected()
        compose.onNodeWithText("Standard").assertIsNotSelected()
        compose.onNodeWithText("Beach").performClick()
        compose.onNodeWithTag(FarmEditorMetric.NAME_TAG).performTextInput("Shore")
        compose.onNodeWithTag(FarmEditorMetric.SUBMIT_TAG).performClick()

        compose.waitUntil(TIMEOUT) { runBlocking { store.farms().first() }.size == 3 }
        val created = runBlocking { store.farms().first() }.single { it.name == "Shore" }
        assertEquals(FarmType.Beach, created.context.farmType)
        assertEquals("Submit goes back to the list", "tab/Farm/farms", route())
        assertEquals("saving is never a switch", home, runBlocking { store.currentFarm().first()?.id })
    }

    /** Delete only where `canDelete`: the primary farm offers none; another farm deletes at once, unconfirmed. */
    @Test
    fun thePrimaryFarmOffersNoDelete_andAnotherDeletesAtOnce() {
        showFarms()
        val primary = rowNode(home).fetchSemanticsNode()
        assertNull(primary.config.getOrNull(SemanticsActions.CustomActions))
        rowNode(home).performTouchInput { longClick() }
        compose.onNodeWithTag(FarmsMetric.deleteTag(home)).assertDoesNotExist()
        assertEquals("a long press is not a tap", "tab/Farm/farms", route())

        val other = rowNode(beach).fetchSemanticsNode()
        assertEquals(
            listOf(FarmsStrings.DELETE),
            other.config.getOrNull(SemanticsActions.CustomActions)?.map { it.label },
        )
        assertEquals(false, other.config.getOrNull(SemanticsProperties.Selected))
        rowNode(beach).performTouchInput { longClick() }
        compose.onNodeWithTag(FarmsMetric.deleteTag(beach)).performClick()

        compose.waitUntil(TIMEOUT) { runBlocking { store.farms().first() }.map { it.id } == listOf(home) }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(row(beach))).fetchSemanticsNodes().isEmpty() }
        assertNotNull(compose.onNodeWithTag(row(home)).fetchSemanticsNode())
    }

    /**
     * ASV-543 (BACKLOG 13.1.3): the editor stays composed and tappable through its exit fade; a second tap on Cancel
     * about 200 ms after the first does not go back a second time, past the Farms list to the Farm hub.
     */
    @Test
    fun aDoubleTapOnCancel_popsOnce() {
        showFarms()
        compose.onNodeWithTag(FarmsMetric.ADD_TAG).performClick()
        assertEquals("tab/Farm/farms/edit/-1", route())
        waitFor(FarmEditorMetric.CANCEL_TAG)
        compose.waitForIdle()

        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(FarmEditorMetric.CANCEL_TAG).performClick()
        compose.mainClock.advanceTimeBy(200)
        // Still composed while it fades out: the same button takes the second tap.
        compose.onNodeWithTag(FarmEditorMetric.CANCEL_TAG).performClick()
        compose.mainClock.autoAdvance = true
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(FarmEditorMetric.CANCEL_TAG)).fetchSemanticsNodes().isEmpty() &&
                route() == FarmRoutes.farms(ShellTab.Farm)
        }
        compose.waitForIdle()

        assertEquals("one pop, back on the Farms list", FarmRoutes.farms(ShellTab.Farm), route())
        assertNotNull(compose.onNodeWithTag(row(beach)).fetchSemanticsNode())
        assertEquals("Cancel saves nothing", 2, runBlocking { store.farms().first() }.size)
    }

    /**
     * ASV-543 (BACKLOG 13.1.3): the primary farm's row takes no long press, so TalkBack is offered no long-click action
     * on it; a deletable row keeps its long press and its "Delete" custom action.
     */
    @Test
    fun thePrimaryFarmRow_offersNoLongClickAction() {
        showFarms()
        val primary = rowNode(home).fetchSemanticsNode()
        assertNull("the primary row offers a long click", primary.config.getOrNull(SemanticsActions.OnLongClick))

        val other = rowNode(beach).fetchSemanticsNode()
        assertNotNull("a deletable row lost its long click", other.config.getOrNull(SemanticsActions.OnLongClick))
        assertEquals(
            listOf(FarmsStrings.DELETE),
            other.config.getOrNull(SemanticsActions.CustomActions)?.map { it.label },
        )
        // Moving the clearing semantics outside the clickable keeps each row a TalkBack button that opens (PR #312).
        for ((name, node) in listOf("primary" to primary, "deletable" to other)) {
            assertEquals("$name row's role", Role.Button, node.config.getOrNull(SemanticsProperties.Role))
            assertNotNull("$name row's click", node.config.getOrNull(SemanticsActions.OnClick))
        }
        rowNode(beach).performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithTag(FarmsMetric.deleteTag(beach)).assertExists()
        assertEquals("tab/Farm/farms", route())
    }

    /**
     * ASV-702: another farm's sheet. Cancel closes it and switches nothing; Edit Farm opens that farm's editor, whose
     * Submit saves the new name and type on it, leaving its date and the current farm alone.
     */
    @Test
    fun theSheetsCancelAndEditFarm_andSubmitInTheEditor() {
        runBlocking { store.updateContext(beach) { it.copy(day = 5) } }
        showFarms()
        rowNode(beach).performClick()
        compose.onNodeWithText(FarmsStrings.CANCEL).performClick()
        compose.onNodeWithTag(FarmsMetric.SHEET_TAG).assertDoesNotExist()
        assertEquals("tab/Farm/farms", route())
        assertEquals(home, runBlocking { store.currentFarm().first()?.id })

        rowNode(beach).performClick()
        compose.onNodeWithText(FarmsStrings.EDIT_FARM).performClick()
        assertEquals("tab/Farm/farms/edit/$beach", route())
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription("Farm type: Beach")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(FarmEditorMetric.NAME_TAG).performTextReplacement("Shore")
        compose.onNodeWithContentDescription("Farm type: Beach").performClick()
        compose.onNodeWithText("Forest").performClick()
        compose.onNodeWithTag(FarmEditorMetric.SUBMIT_TAG).performClick()

        compose.waitUntil(TIMEOUT) { runBlocking { store.farms().first() }.single { it.id == beach }.name == "Shore" }
        val farms = runBlocking { store.farms().first() }
        assertEquals("Submit edits, it adds nothing", 2, farms.size)
        val edited = farms.single { it.id == beach }
        assertEquals(FarmType.Forest, edited.context.farmType)
        assertEquals(5, edited.context.day)
        assertEquals("Home", farms.single { it.id == home }.name)
        assertEquals("tab/Farm/farms", route())
        assertEquals(home, runBlocking { store.currentFarm().first()?.id })
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
