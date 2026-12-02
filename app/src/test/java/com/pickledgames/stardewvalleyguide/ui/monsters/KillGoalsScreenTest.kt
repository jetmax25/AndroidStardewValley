package com.pickledgames.stardewvalleyguide.ui.monsters

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.monsters.KillGoalsModel
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-303: the Monsters root ([MonstersRootScreen]) and the Kill goals list ([KillGoalsScreen]) in the shell, opened
 * from the Checklists hub, over the real `EradicationGoals.json` and an in-memory Room ([RoomTestDb], A15). Routes are
 * asserted with [ShellNavigator.currentRoute]; a card by what TalkBack reads (its label and value), the store by
 * [EradicationProgress.currentKills]. The drawn chips are tapped by touch (they are hidden from TalkBack, not absent).
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class KillGoalsScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("kill-goals-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController
    private var farmId: Long = 0

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on the Checklists tab, the hub's "Monsters" row tapped, the root's rows drawn. */
    private fun openTheRoot() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides ShellEnvironment(guideData, store, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(MonstersStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(GOALS_ROW)
    }

    /** The root, then its "Kill goals" row tapped and the Slimes card drawn. */
    private fun openTheGoals() {
        openTheRoot()
        compose.onNodeWithTag(GOALS_ROW).performClick()
        waitForRoute("tab/Checklists/monsters/goals")
        waitForTag(KillGoalsTags.goal(SLIMES))
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    /** What TalkBack reads for the card of [goal]: its label, then its value. */
    private fun spoken(goal: String): Pair<String?, String?> {
        val config = compose.onNodeWithTag(KillGoalsTags.goal(goal)).fetchSemanticsNode().config
        return config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() to
            config.getOrNull(SemanticsProperties.StateDescription)
    }

    private fun waitForCard(goal: String, progress: String, state: String) = compose.waitUntil(TIMEOUT) {
        hasTag(KillGoalsTags.goal(goal)) && spoken(goal).let { (label, value) ->
            label.orEmpty().contains(", $progress kills,") && value == state
        }
    }

    private fun storedKills(goal: String): Int = runBlocking { EradicationProgress(store, farmId).currentKills(goal) }

    private fun searchText(): String? =
        compose.onNode(hasSetTextAction()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    /** A pill of the open filter sheet, by the words it shows. */
    private fun sheetPill(words: String) =
        compose.onNode(hasContentDescription(words) and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)))

    // Criteria

    @Test
    fun theRootsRows_pushTheGoalsAndTheMonsterList() {
        openTheRoot()
        assertEquals("tab/Checklists/monsters", route())
        assertTrue(hasTag(LIST_ROW))

        compose.onNodeWithTag(GOALS_ROW).performClick()
        waitForRoute("tab/Checklists/monsters/goals")
        back()
        waitForRoute("tab/Checklists/monsters")
        waitForTag(LIST_ROW)
        compose.onNodeWithTag(LIST_ROW).performClick()
        waitForRoute("tab/Checklists/monsters/list")
    }

    @Test
    fun plusTenTwice_thenSetKills1000_showsTheRewardReady() {
        openTheGoals()
        waitForCard(SLIMES, "0 / 1000", "1000 to go")

        compose.onNodeWithTag(KillGoalsTags.step(SLIMES, 10)).performClick()
        waitForCard(SLIMES, "10 / 1000", "990 to go")
        compose.onNodeWithTag(KillGoalsTags.step(SLIMES, 10)).performClick()
        waitForCard(SLIMES, "20 / 1000", "980 to go")
        assertEquals(20, storedKills(SLIMES))

        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.KILLS_FIELD)
        val prefilled = compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.EditableText)?.text
        assertEquals("the field is prefilled with the kills", "20", prefilled)
        compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).performTextReplacement("1000")
        compose.onNode(hasText(MonstersStrings.SET) and hasClickAction()).performClick()

        waitForCard(SLIMES, "1000 / 1000", KillGoalsModel.READY_TEXT)
        assertFalse("the dialog closed", hasTag(KillGoalsTags.KILLS_FIELD))
        assertEquals(1000, storedKills(SLIMES))
        assertEquals("every action stays on the screen", "tab/Checklists/monsters/goals", route())
    }

    @Test
    fun setKills_cancelWritesNothing_andJunkWritesNothing() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.step(SLIMES, 1)).performClick()
        waitForCard(SLIMES, "1 / 1000", "999 to go")

        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.KILLS_FIELD)
        compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).performTextReplacement("500")
        compose.onNode(hasText(MonstersStrings.CANCEL) and hasClickAction()).performClick()
        compose.waitUntil(TIMEOUT) { !hasTag(KillGoalsTags.KILLS_FIELD) }

        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.KILLS_FIELD)
        compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).performTextReplacement("lots")
        compose.onNode(hasText(MonstersStrings.SET) and hasClickAction()).performClick()
        compose.waitUntil(TIMEOUT) { !hasTag(KillGoalsTags.KILLS_FIELD) }
        compose.waitForIdle()
        assertEquals(1, storedKills(SLIMES))
        assertEquals("1 / 1000 kills", spoken(SLIMES).first.orEmpty().substringAfter("Slimes, ").substringBefore(","))
    }

    @Test
    fun tickingRewardClaimed_thenHideCompleted_hidesTheRow() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.claimed(SLIMES)).performClick()
        waitForCard(SLIMES, "0 / 1000", KillGoalsModel.CLAIMED_TEXT)
        assertEquals("ticked below the target (iOS SVG-217)", 0, storedKills(SLIMES))

        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER)).performClick()
        waitForTag(StardewFilterSheetMetric.TEST_TAG)
        sheetPill(ListDisplayOptionsMenu.HIDE_COMPLETED_TITLE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { !hasTag(KillGoalsTags.goal(SLIMES)) }
        assertTrue("an unclaimed goal stays", hasTag(KillGoalsTags.goal(VOID_SPIRITS)))
    }

    @Test
    fun theCardIsOneStop_whoseActionsTickAndStep() {
        openTheGoals()
        val card = compose.onNodeWithTag(KillGoalsTags.goal(SLIMES))
        card.performCustomAccessibilityActionWithLabel("Add 10")
        waitForCard(SLIMES, "10 / 1000", "990 to go")
        card.performCustomAccessibilityActionWithLabel("Subtract 1")
        waitForCard(SLIMES, "9 / 1000", "991 to go")
        card.performCustomAccessibilityActionWithLabel(StardewComponentStrings.MARK_DONE)
        waitForCard(SLIMES, "9 / 1000", KillGoalsModel.CLAIMED_TEXT)
        card.performCustomAccessibilityActionWithLabel(StardewComponentStrings.MARK_NOT_DONE)
        waitForCard(SLIMES, "9 / 1000", "991 to go")
        card.performCustomAccessibilityActionWithLabel(KillGoalsModel.SET_KILLS_TITLE)
        waitForTag(KillGoalsTags.KILLS_FIELD)
        assertFalse("the list is cleared from TalkBack under the prompt", hasTag(KillGoalsTags.goal(SLIMES)))
        // Back closes the prompt, not the screen.
        back()
        compose.waitUntil(TIMEOUT) { !hasTag(KillGoalsTags.PROMPT) }
        assertEquals("tab/Checklists/monsters/goals", route())
        waitForTag(KillGoalsTags.goal(SLIMES))
        val label = spoken(SLIMES).first.orEmpty()
        assertTrue(label, label.startsWith("Slimes, 9 / 1000 kills, Reward: "))
        assertEquals(9, storedKills(SLIMES))
    }

    /**
     * ASV-304, amendment (c): iOS's swipe up / down on the card (`accessibilityAdjustableAction`) adds or subtracts one
     * kill, through TalkBack's slider gestures (`SetProgress`), as `StardewStepperCard`. At 0 it cannot step down.
     */
    @Test
    fun theCardAdjustsByOneKill_withTalkBacksSliderGestures() {
        openTheGoals()
        fun place(): Float = compose.onNodeWithTag(KillGoalsTags.goal(SLIMES)).fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo].current
        fun slide(to: Float): Boolean = compose.runOnIdle {
            compose.onNodeWithTag(KillGoalsTags.goal(SLIMES)).fetchSemanticsNode()
                .config[SemanticsActions.SetProgress].action?.invoke(to) ?: false
        }
        assertFalse("0 kills cannot step down", slide(place() - 1f))
        assertTrue(slide(place() + 1f))
        waitForCard(SLIMES, "1 / 1000", "999 to go")
        assertTrue(slide(place() + 1f))
        waitForCard(SLIMES, "2 / 1000", "998 to go")
        assertTrue(slide(place() - 1f))
        waitForCard(SLIMES, "1 / 1000", "999 to go")
        compose.waitForIdle()
        assertEquals(1, storedKills(SLIMES))
    }

    /** ASV-304, amendment (c): the Set kills scrim takes a tap but is never a TalkBack stop. */
    @Test
    fun theSetKillsScrim_isNoTalkBackStop() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.goal(SLIMES)).performCustomAccessibilityActionWithLabel(KillGoalsModel.SET_KILLS_TITLE)
        waitForTag(KillGoalsTags.SCRIM)
        val scrim = compose.onNodeWithTag(KillGoalsTags.SCRIM).fetchSemanticsNode().config
        assertFalse("the scrim's tap is in TalkBack's tree", SemanticsActions.OnClick in scrim)
        // A tap on the scrim, away from the prompt's card, still cancels.
        compose.onNodeWithTag(KillGoalsTags.SCRIM).performTouchInput { click(Offset(width / 2f, 8f)) }
        compose.waitUntil(TIMEOUT) { !hasTag(KillGoalsTags.PROMPT) }
    }

    @Test
    fun theRewardChip_opensTheItemOnTheChecklistsTab() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.reward(SLIMES)).performClick()
        waitForRoute("tab/Checklists/item/(O)520")
    }

    @Test
    fun backFromTheMonsterList_keepsTheGoalsSearchText() {
        openTheGoals()
        compose.onNode(hasSetTextAction()).performTextInput("bat")
        compose.waitUntil(TIMEOUT) { hasTag(KillGoalsTags.goal(BATS)) && !hasTag(KillGoalsTags.goal(SLIMES)) }

        compose.runOnUiThread { ShellNavigator(nav).push(MonstersRoutes.list) }
        waitForRoute("tab/Checklists/monsters/list")
        back()
        waitForRoute("tab/Checklists/monsters/goals")
        waitForTag(KillGoalsTags.goal(BATS))
        assertEquals("bat", searchText())
        assertFalse(hasTag(KillGoalsTags.goal(SLIMES)))
    }

    /**
     * Two +1 taps in one frame, while the store is still writing the first: the group's source serializes them through
     * its per-farm lock (A14), so the second reads the first's write and 2 is stored, never 1. Fails without the lock in
     * [EradicationProgress.step].
     */
    @Test
    fun aDoubleTapOnPlusOne_underLoad_storesExactlyTwo() {
        openTheGoals()
        val plusOne = compose.onNodeWithTag(KillGoalsTags.step(SLIMES, 1)).fetchSemanticsNode()
            .config[SemanticsActions.OnClick].action
        compose.runOnUiThread {
            plusOne?.invoke()
            plusOne?.invoke()
        }
        waitForCard(SLIMES, "2 / 1000", "998 to go")
        compose.waitForIdle()
        assertEquals(2, storedKills(SLIMES))
    }

    @Test
    fun aScrolledGoal_isReachable() {
        openTheGoals()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(KillGoalsTags.goal(MAGMA_SPRITES)))
        val label = spoken(MAGMA_SPRITES).first.orEmpty()
        assertTrue(label, label.contains("Reward: Marlon's Phone Number"))
        assertFalse("a text reward has no chip", hasTag(KillGoalsTags.reward(MAGMA_SPRITES)))
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SLIMES = "slimes"
        const val BATS = "bats"
        const val VOID_SPIRITS = "void-spirits"
        const val MAGMA_SPRITES = "magma-sprites"
        const val GOALS_ROW = "monsters.root.goals"
        const val LIST_ROW = "monsters.root.all"
    }
}
