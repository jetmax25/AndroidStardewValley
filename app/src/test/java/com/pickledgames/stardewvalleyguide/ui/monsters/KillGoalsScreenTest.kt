package com.pickledgames.stardewvalleyguide.ui.monsters

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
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
import com.pickledgames.stardewvalleyguide.ui.design.useTouchMode
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import kotlinx.coroutines.flow.first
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
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.text.TextRange
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.StateRestorationTester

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
    private fun openTheRoot(tester: StateRestorationTester? = null) {
        val content: @Composable () -> Unit = {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides remember { liveShellEnvironment(guideData, store, composer, room.scope()) }) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        if (tester != null) tester.setContent(content) else compose.setContent { content() }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(MonstersStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(GOALS_ROW)
    }

    /** The root, then its "Kill goals" row tapped and the Slimes card drawn. */
    private fun openTheGoals(tester: StateRestorationTester? = null) {
        openTheRoot(tester)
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

    /** What TalkBack reads for the card of [goal]: its label, then its value (nulls while the card is not drawn). */
    private fun spoken(goal: String): Pair<String?, String?> {
        val config = compose.onAllNodes(hasTestTag(KillGoalsTags.goal(goal))).fetchSemanticsNodes().firstOrNull()?.config
        return config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() to
            config?.getOrNull(SemanticsProperties.StateDescription)
    }

    /** A bar title (a heading) whose words are exactly [words]. */
    private fun barReadsExactly(words: String): Boolean = compose.onAllNodes(
        isHeading() and SemanticsMatcher("reads exactly $words") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() == words
        },
    ).fetchSemanticsNodes().isNotEmpty()

    /** Where [tag]'s node sits on the screen: its centre, or its top-left corner. */
    private fun onScreen(tag: String, centre: Boolean): Offset {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        val half = if (centre) Offset(node.size.width / 2f, node.size.height / 2f) else Offset.Zero
        return node.positionOnScreen + half
    }

    private fun waitForCard(goal: String, progress: String, state: String) = compose.waitUntil(TIMEOUT) {
        hasTag(KillGoalsTags.goal(goal)) && spoken(goal).let { (label, value) ->
            label.orEmpty().contains(", $progress kills,") && value == state
        }
    }

    private fun storedKills(goal: String): Int = runBlocking { EradicationProgress(store, farmId).currentKills(goal) }

    private fun claimed(goal: String): Boolean = runBlocking { EradicationProgress(store, farmId).isClaimed(goal).first() }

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

    /** ASV-687 (BACKLOG 11.2.1): the field has the focus on open, the cursor after the prefilled kills. */
    @Test
    fun setKills_focusesItsFieldOnOpen() {
        useTouchMode()
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.step(SLIMES, 10)).performClick()
        waitForCard(SLIMES, "10 / 1000", "990 to go")

        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.KILLS_FIELD)
        compose.waitForIdle()

        compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).assertIsFocused()
        assertEquals(
            TextRange(2),
            compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange],
        )
    }

    /** ASV-687: a restore keeps the prompt and does not take the focus, and so the keyboard, again. */
    @Test
    fun aRestoredSetKillsPromptDoesNotFocusItsFieldAgain() {
        useTouchMode()
        val restoration = StateRestorationTester(compose)
        openTheGoals(restoration)
        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.KILLS_FIELD)
        compose.waitForIdle()
        compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).assertIsFocused()

        restoration.emulateSavedInstanceStateRestore()
        waitForTag(KillGoalsTags.KILLS_FIELD)
        compose.waitForIdle()

        compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).assertIsNotFocused()
    }

    @Test
    fun setKills_typingAfterThePrefill_appendsAsOnIos() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.KILLS_FIELD)
        compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).performTextInput("250")
        compose.waitForIdle()

        // iOS's alert field holds `String(row.kills)` with the cursor at its end, nothing selected (ASV-705).
        assertEquals(
            "0250",
            compose.onNodeWithTag(KillGoalsTags.KILLS_FIELD).fetchSemanticsNode().config[SemanticsProperties.EditableText].text,
        )
        compose.onNode(hasText(MonstersStrings.SET) and hasClickAction()).performClick()
        waitForCard(SLIMES, "250 / 1000", "750 to go")
        assertEquals(250, storedKills(SLIMES))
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

    /** ASV-304, amendment (c): the Set kills scrim takes a tap but is never a TalkBack stop; ASV-687: the tap keeps it. */
    @Test
    fun theSetKillsScrim_isNoTalkBackStop() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.goal(SLIMES)).performCustomAccessibilityActionWithLabel(KillGoalsModel.SET_KILLS_TITLE)
        waitForTag(KillGoalsTags.SCRIM)
        val scrim = compose.onNodeWithTag(KillGoalsTags.SCRIM).fetchSemanticsNode().config
        assertFalse("the scrim's tap is in TalkBack's tree", SemanticsActions.OnClick in scrim)
        // A tap on the scrim, away from the prompt's card, does nothing, as iOS's alert.
        compose.onNodeWithTag(KillGoalsTags.SCRIM).performTouchInput { click(Offset(width / 2f, 8f)) }
        compose.waitForIdle()
        assertEquals("the scrim did not take the tap", 1, scrimTaps())
        assertTrue("a tap outside closed the prompt", hasTag(KillGoalsTags.PROMPT))
    }

    @Test
    fun theRewardChip_opensTheItemOnTheChecklistsTab() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.reward(SLIMES)).performClick()
        waitForRoute("tab/Checklists/item/(O)520")
    }

    /**
     * ASV-445 (11.9.1): Back from the reward chip's item page returns to Kill goals with the list as it was left: the
     * search text, and the rows it leaves. Fails when the search is held in `remember` instead of `rememberSaveable`
     * (the list comes back unfiltered).
     */
    @Test
    fun backFromTheRewardItem_returnsToKillGoalsWithTheListIntact() {
        openTheGoals()
        compose.onNode(hasSetTextAction()).performTextInput("slime")
        compose.waitUntil(TIMEOUT) { hasTag(KillGoalsTags.goal(SLIMES)) && !hasTag(KillGoalsTags.goal(BATS)) }

        compose.onNodeWithTag(KillGoalsTags.reward(SLIMES)).performClick()
        waitForRoute("tab/Checklists/item/(O)520")
        back()
        waitForRoute("tab/Checklists/monsters/goals")
        waitForTag(KillGoalsTags.goal(SLIMES))
        assertEquals("slime", searchText())
        assertFalse("the list came back unfiltered", hasTag(KillGoalsTags.goal(BATS)))
        assertFalse("the list came back unfiltered", hasTag(KillGoalsTags.goal(VOID_SPIRITS)))
    }

    /**
     * ASV-445 (11.2.2): iOS's root is titled "Monsters" alone (`MonstersFeature.swift:78-81`); only the lists carry the
     * farm line. The root's bar is checked after the store has its farm, and for two seconds more: the old root's
     * "Monsters, Test Farm" arrived within a frame of the store's first emission: on it this failed (the bar never read
     * "Monsters" alone).
     */
    @Test
    fun theMonstersRoot_drawsNoFarmLine() {
        openTheRoot()
        runBlocking { store.currentFarm().first { it != null } }
        compose.waitUntil(TIMEOUT) { barReadsExactly(MonstersStrings.TITLE) }
        val farmLine = runCatching { compose.waitUntil(FARM_LINE_WAIT) { barReadsExactly("${MonstersStrings.TITLE}, $FARM_LINE") } }
        assertTrue("the root's bar drew the farm line", farmLine.isFailure)
        assertTrue(barReadsExactly(MonstersStrings.TITLE))
        // The lists keep theirs.
        compose.onNodeWithTag(GOALS_ROW).performClick()
        compose.waitUntil(TIMEOUT) { barReadsExactly("${KillGoalsModel.SCREEN_NAME}, $FARM_LINE") }
    }

    /**
     * ASV-445 (11.2.1, first half): the Set kills prompt is modal over the whole window, tab strip included, as iOS's
     * `.alert`. A tap lands on the topmost window at the Explore tab's label: with the prompt in its own full-window
     * dialog that is the prompt's scrim, which takes it (ASV-687: counted, and the prompt stays), and the route stays. With the old in-screen scrim, which stopped
     * above the tab strip, the same tap reached the tab and switched to Explore: this failed with
     * "expected:<tab/Checklists/monsters/goals> but was:<tab/Explore/root>".
     */
    @Test
    fun theSetKillsPrompt_coversTheTabStrip() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.setKills(SLIMES)).performClick()
        waitForTag(KillGoalsTags.PROMPT)
        val label = onScreen(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key), centre = true)
        val scrim = onScreen(KillGoalsTags.SCRIM, centre = false)
        val scrimSize = compose.onNodeWithTag(KillGoalsTags.SCRIM).fetchSemanticsNode().size
        val covered = (label - scrim).let { it.x >= 0f && it.y >= 0f && it.x < scrimSize.width && it.y < scrimSize.height }
        compose.onNodeWithTag(KillGoalsTags.SCRIM).performTouchInput { click(label - scrim) }
        compose.waitForIdle()
        assertEquals("tab/Checklists/monsters/goals", route())
        // The tap landed on the scrim, not past its window's edge: the scrim covered the tab's label.
        assertTrue("the scrim stops at $scrimSize, the tab's label is at ${label - scrim}", covered)
        assertEquals("the scrim did not take the tap", 1, scrimTaps())
        assertTrue("a tap outside closed the prompt", hasTag(KillGoalsTags.PROMPT))
        assertEquals(0, storedKills(SLIMES))
    }

    private fun scrimTaps(): Int =
        compose.onNodeWithTag(KillGoalsTags.SCRIM).fetchSemanticsNode().config[KillGoalsTags.SCRIM_TAPS]

    /**
     * ASV-445 (11.9.1): the card's TalkBack actions in iOS's order (`MonstersViews.swift:146-155`: "Mark done", then
     * `EradicationRowModel.actions`, `MonstersViewModels.swift:82-90`, in drawn order). Fails when the mark action is
     * appended after the row's actions.
     */
    @Test
    fun theCardsCustomActions_areInIosOrder() {
        openTheGoals()
        fun actions(goal: String): List<String> = compose.onNodeWithTag(KillGoalsTags.goal(goal)).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions].map { it.label }
        val steps = listOf("Subtract 10", "Subtract 1", "Add 1", "Add 10", KillGoalsModel.SET_KILLS_TITLE)
        assertEquals(listOf(StardewComponentStrings.MARK_DONE) + steps + "Open Slime Charmer Ring", actions(SLIMES))

        compose.onNodeWithTag(KillGoalsTags.claimed(SLIMES)).performClick()
        waitForCard(SLIMES, "0 / 1000", KillGoalsModel.CLAIMED_TEXT)
        assertEquals(listOf(StardewComponentStrings.MARK_NOT_DONE) + steps + "Open Slime Charmer Ring", actions(SLIMES))

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(KillGoalsTags.goal(MAGMA_SPRITES)))
        assertEquals("a text reward has no open action", listOf(StardewComponentStrings.MARK_DONE) + steps, actions(MAGMA_SPRITES))
    }

    /**
     * ASV-445 (11.9.1): TalkBack's double-tap on the card (its click action, iOS `.accessibilityAction { toggle() }`)
     * ticks "Reward claimed", and again unticks it. Fails when the card's click action does nothing.
     */
    @Test
    fun aTalkBackDoubleTap_ticksTheBox() {
        openTheGoals()
        compose.onNodeWithTag(KillGoalsTags.goal(SLIMES)).performSemanticsAction(SemanticsActions.OnClick)
        waitForCard(SLIMES, "0 / 1000", KillGoalsModel.CLAIMED_TEXT)
        compose.waitUntil(TIMEOUT) { claimed(SLIMES) }
        assertTrue(
            "the card reads selected",
            compose.onNodeWithTag(KillGoalsTags.goal(SLIMES)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true,
        )
        compose.onNodeWithTag(KillGoalsTags.goal(SLIMES)).performSemanticsAction(SemanticsActions.OnClick)
        waitForCard(SLIMES, "0 / 1000", "1000 to go")
        compose.waitUntil(TIMEOUT) { !claimed(SLIMES) }
        assertEquals("a tick is no kill", 0, storedKills(SLIMES))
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

        /** How long the root's bar is watched for a farm line that must never come. */
        const val FARM_LINE_WAIT = 2_000L

        /** Farm "Test"'s bar line. */
        const val FARM_LINE = "Test Farm"
        const val SLIMES = "slimes"
        const val BATS = "bats"
        const val VOID_SPIRITS = "void-spirits"
        const val MAGMA_SPRITES = "magma-sprites"
        const val GOALS_ROW = "monsters.root.goals"
        const val LIST_ROW = "monsters.root.all"
    }
}
