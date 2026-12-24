package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.LuckTier
import com.pickledgames.stardewvalleyguide.caveguide.MinesFixtures
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.caveguide.RunKit
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernModel
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernModel.Count
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-574: the Skull Cavern planner screen over the shipped tables and a Room [FarmStore]. Ports by name iOS
 * `SkullCavernScreenTests.swift` (at `034ccf35`) `:221` `testTheRenderedCardLabelsTheFigure`, `:414`
 * `testACountRowIsOneAdjustableElementWithItsOpenAction`, `:448` `testTheBannerIsOneElementWithOpenSkullKey`, `:468`
 * `testTheControlsAre44PointTargets` and `:485` `testTheRenderedScreenComposesEveryPartAndItsControlsAct`, and the write
 * half of `CaveGuideWiringTests.swift:136` `testTheSkullCavernKitAndLuckAreEditsNotCheckOffs` as
 * [theKitAndLuckReachTheStore] (its ad-hook counts are `SkullCavernProgressTest.noKitOrLuckWriteReportsACheckOff`'s). The route half of `:156`
 * `testABombLabelOpensTheSharedItemDetail` is `CaveGuideRoutesTest`'s. iOS has no `ReportableScreen` for the screen
 * ([theScreenHasNoReportButton]). The loading state (LANES rule 6), the saved search, disclosure, luck picker, sheet and
 * scroll, whitespace-only searches, the farm switch, the openers cleared when the screen leaves (A22), the saved choices
 * taken on resume and the picker staying in the window are Android's.
 *
 * A write lands through the store's flow, so each case waits for the end state (the stored luck, then what the screen
 * draws) before it asserts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class SkullCavernScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("skull-cavern-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private var farm = 0L

    /** What the hosted screen asked to open, and the models it built. */
    private val opened = mutableListOf<String>()
    private val models = mutableListOf<SkullCavernModel>()

    /** Runs as each model is built: see [holdRoomOnceBuilt]. */
    private var onBuilt: () -> Unit = {}

    @Before
    fun setUp() {
        farm = room.db.getFarmDao().insertFarm(Farm("Pelican", FarmType.Standard))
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

    private fun exists(matcher: SemanticsMatcher, unmerged: Boolean = false): Boolean =
        compose.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()

    private fun exists(tag: String): Boolean = exists(hasTestTag(tag))

    /** Whether some node's content description is [label]. */
    private fun described(label: String): Boolean = exists(hasContentDescription(label))

    /** Whether [text] is drawn anywhere, also inside a row that clears its children from the merged tree. */
    private fun drawn(text: String): Boolean = exists(hasText(text), unmerged = true)

    private fun deps() = ExploreDependencies(
        guideData = guideData,
        farmStore = store,
        push = {},
        openItem = { opened += it },
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { 0 },
    )

    private fun content(tables: CaveGuideTables?, deps: ExploreDependencies, modifier: Modifier = Modifier): @Composable () -> Unit {
        val environment = shellTestEnvironment(guideData, store)
        return {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    SkullCavernScreen(tables, deps, modifier, onModelBuilt = { models += it; onBuilt() })
                }
            }
        }
    }

    private fun host(tables: CaveGuideTables? = REAL, tester: StateRestorationTester? = null, modifier: Modifier = Modifier) {
        val body = content(tables, deps(), modifier)
        if (tester != null) tester.setContent(body) else compose.setContent(body)
    }

    private fun seed(kit: RunKit = DEMO, deepest: Int? = null) = runBlocking {
        withTimeout(TIMEOUT) {
            SkullCavernProgress(store, farm).setLastKit(kit)
            if (deepest != null) MinesProgress(store, farm).setDeepestFloor(deepest)
        }
    }

    private fun storedKit(): RunKit = runBlocking { withTimeout(TIMEOUT) { SkullCavernProgress(store, farm).observe().first() } }

    private fun storedKitText(): String? =
        runBlocking { withTimeout(TIMEOUT) { store.slots(farm, CaveGuideDomains.SKULL_CAVERN, SkullCavernProgress.LAST_KIT_ID).textValue } }

    private fun luckRows(): Map<String, Boolean> = runBlocking {
        withTimeout(TIMEOUT) { store.rows(farm, CaveGuideDomains.SKULL_LUCK, ProgressScope.HOST).mapValues { it.value.completed } }
    }

    private fun field() = compose.onNode(hasSetTextAction() and hasContentDescription(SkullCavernModel.PLACEHOLDER))

    private fun fieldText(): String =
        field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun stateOf(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun descriptionOf(tag: String): String = compose.onNodeWithTag(tag).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()

    private fun actionNames(tag: String): List<String> = compose.onNodeWithTag(tag).fetchSemanticsNode()
        .config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun runAction(tag: String, name: String) {
        val action = compose.onNodeWithTag(tag).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.CustomActions).orEmpty().first { it.label == name }
        compose.runOnIdle { action.action() }
        compose.waitForIdle()
    }

    /** A button of a row that clears its children from the merged tree: found in the unmerged one. */
    private fun child(tag: String): SemanticsNodeInteraction = compose.onNodeWithTag(tag, useUnmergedTree = true)

    private fun waitForRows() = waitFor("the screen's rows are not drawn") { exists(SkullCavernTags.ESTIMATE) }

    /** For a short window, where the card is below the fold: the model has read the farm and the kit row is drawn. */
    private fun waitForLoaded() = waitFor("the model never loaded") {
        models.isNotEmpty() && models.last().state.value.isLoaded && exists(hasContentDescription(SkullCavernStrings.YOUR_KIT))
    }

    /** The luck picker's button: the one clickable named "Luck today". */
    private fun luckButton() = compose.onNode(hasContentDescription(SkullCavernModel.LUCK_TITLE) and hasClickAction())

    private fun pickLuck(label: String) {
        luckButton().performClick()
        waitFor("the luck picker did not open") { exists(hasText(label) and hasClickAction()) }
        compose.onNode(hasText(label) and hasClickAction()).performClick()
    }

    private fun count(count: Count): String = stateOf(SkullCavernTags.count(count)).orEmpty()

    // The card

    /**
     * iOS `testTheRenderedCardLabelsTheFigure`: with the demo kit (ordinary luck, 10 staircases, 6 bombs) a node named
     * "Estimate: Floor 14" shows, its state the caption, with the breakdown line and the "How this is estimated" row.
     */
    /** ASV-672: on a wide window the count rows, and the Qi rows, stand two to a line. */
    @Test
    @Config(qualifiers = "w874dp-h2400dp-xhdpi")
    fun onAWideWindowTheCountAndQiRowsStandInColumns() {
        seed()
        host()
        waitForRows()
        val qi = models.single().state.value.qiRows
        for (tags in listOf(
            models.single().state.value.countRows.map { SkullCavernTags.count(it.count) },
            qi.map { SkullCavernTags.qi(it.id) },
        )) {
            val first = compose.onNodeWithTag(tags[0]).getUnclippedBoundsInRoot()
            val second = compose.onNodeWithTag(tags[1]).getUnclippedBoundsInRoot()
            assertEquals("${tags[0]} and ${tags[1]} share a line", first.top, second.top)
            assertTrue(second.left >= first.right)
        }
    }

    @Test
    fun theRenderedCardLabelsTheFigure() {
        seed()
        host()
        waitFor("no estimate card") { described("Estimate: Floor 14") }
        assertEquals("An app heuristic, not game data", stateOf(SkullCavernTags.ESTIMATE))
        assertEquals("Estimate: Floor 14", descriptionOf(SkullCavernTags.ESTIMATE))
        assertTrue("the caption is not drawn", drawn(SkullCavernModel.EstimateCard.CAPTION))
        assertTrue("the floor is not drawn", drawn("Floor 14"))
        assertTrue("no breakdown line", exists(hasText("Estimate: 10 + 4 = floor 14")))
        assertTrue("no disclosure row", described(SkullCavernModel.EstimateCard.DISCLOSURE_TITLE))
        assertEquals("a lone figure node", 1, compose.onAllNodes(hasContentDescription("Estimate: Floor 14")).fetchSemanticsNodes().size)
    }

    /**
     * "How this is estimated" is a row that opens the text under itself: its arrow points down while open and iOS's
     * `value:` ("Expanded" / "Collapsed") is spoken only, never drawn.
     */
    @Test
    fun theDisclosureOpensUnderItselfAndItsStateIsSpokenNotDrawn() {
        seed()
        host()
        waitForRows()
        assertEquals("Collapsed", stateOf(SkullCavernTags.DISCLOSURE))
        assertFalse("the collapsed state is drawn", drawn("Collapsed"))
        assertFalse("the text is open already", exists(SkullCavernTags.DISCLOSURE_TEXT))
        compose.onNodeWithTag(SkullCavernTags.DISCLOSURE).performClick()
        waitFor("the disclosure did not open") { exists(SkullCavernTags.DISCLOSURE_TEXT) }
        assertEquals("Expanded", stateOf(SkullCavernTags.DISCLOSURE))
        assertFalse("the expanded state is drawn", drawn("Expanded"))
        assertTrue(drawn(SkullCavernModel.EstimateCard.DISCLOSURE_TEXT))
        compose.onNodeWithTag(SkullCavernTags.DISCLOSURE).performClick()
        waitFor("the disclosure did not close") { !exists(SkullCavernTags.DISCLOSURE_TEXT) }
        assertEquals("Collapsed", stateOf(SkullCavernTags.DISCLOSURE))
    }

    // The rows

    /**
     * iOS `testACountRowIsOneAdjustableElementWithItsOpenAction`: "Staircase" is one node with state "10", a range for
     * the adjust gestures (its slider step raises the count) and the custom action "Open Staircase" (running it opens
     * `(BC)71`); "Food servings" has no custom action.
     */
    @Test
    fun aCountRowIsOneAdjustableElementWithItsOpenAction() {
        seed()
        host()
        waitForRows()
        val staircase = SkullCavernTags.count(Count.STAIRCASES)
        assertEquals(1, compose.onAllNodes(hasContentDescription("Staircase")).fetchSemanticsNodes().size)
        assertFalse("the chip is a node of its own", exists(hasText("Staircase")))
        assertEquals("Staircase", descriptionOf(staircase))
        assertEquals("10", stateOf(staircase))
        assertNotNull("no range for the adjust gestures", compose.onNodeWithTag(staircase).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ProgressBarRangeInfo))
        assertEquals(listOf("Open Staircase"), actionNames(staircase))

        runAction(staircase, "Open Staircase")
        assertEquals(listOf("(BC)71"), opened)

        compose.onNodeWithTag(staircase).performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        waitFor("the adjust gesture did not raise the count") { storedKit().staircases == 11L && count(Count.STAIRCASES) == "11" }
        compose.onNodeWithTag(staircase).performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        waitFor("the adjust gesture did not lower the count") { storedKit().staircases == 10L && count(Count.STAIRCASES) == "10" }

        val food = SkullCavernTags.count(Count.FOOD_SERVINGS)
        assertEquals("Food servings", descriptionOf(food))
        assertEquals("0", stateOf(food))
        assertEquals(emptyList<String>(), actionNames(food))
    }

    /**
     * A count stays inside 0…999, and as iOS's `Stepper` (no range) neither end disables a button (D1): "−" at 0 and "+"
     * at 999 are enabled, a tap or a slider step past the bound changes nothing (the model clamps) and the slider step
     * still reports it was handled; the buttons keep working from the bound back.
     */
    @Test
    fun aCountStaysWithinItsRangeAndNoButtonIsDisabled() {
        seed(RunKit(luck = LuckTier.NEUTRAL, staircases = 0, bombs = 999))
        host()
        waitForRows()
        for (count in Count.entries) {
            child(SkullCavernTags.minus(count)).assertIsEnabled()
            child(SkullCavernTags.plus(count)).assertIsEnabled()
        }
        child(SkullCavernTags.minus(Count.STAIRCASES)).performClick()
        child(SkullCavernTags.plus(Count.BOMBS)).performClick()
        var handled = emptyList<Boolean>()
        compose.onNodeWithTag(SkullCavernTags.count(Count.STAIRCASES)).performSemanticsAction(SemanticsActions.SetProgress) { handled = handled + it(0f) }
        compose.onNodeWithTag(SkullCavernTags.count(Count.BOMBS)).performSemanticsAction(SemanticsActions.SetProgress) { handled = handled + it(2f) }
        assertEquals("a slider step past a bound was not handled", listOf(true, true), handled)
        compose.waitForIdle()
        assertEquals(RunKit(luck = LuckTier.NEUTRAL, staircases = 0, bombs = 999), storedKit())
        assertEquals("0", count(Count.STAIRCASES))
        assertEquals("999", count(Count.BOMBS))
        child(SkullCavernTags.minus(Count.STAIRCASES)).assertIsEnabled()
        child(SkullCavernTags.plus(Count.BOMBS)).assertIsEnabled()
        child(SkullCavernTags.minus(Count.BOMBS)).performClick()
        waitFor("the − did not lower 999") { storedKit().bombs == 998L && count(Count.BOMBS) == "998" }
        child(SkullCavernTags.plus(Count.STAIRCASES)).performClick()
        waitFor("the + did not raise 0") { storedKit().staircases == 1L && count(Count.STAIRCASES) == "1" }
    }

    /**
     * iOS `testTheBannerIsOneElementWithOpenSkullKey`: at deepest 119 the banner node "Reach the bottom of the Mines for
     * the Skull Key" has the action "Open Skull Key", which opens `(UNSOURCED)SkullKey` (so does its visible "Skull Key"
     * chip); at 120 the banner is gone.
     */
    @Test
    fun theBannerIsOneElementWithOpenSkullKey() {
        seed(deepest = 119)
        host()
        waitFor("no banner") { exists(SkullCavernTags.BANNER) }
        val text = "Reach the bottom of the Mines for the Skull Key"
        assertEquals(SkullCavernModel.LOCKED_BANNER_TEXT, text)
        assertEquals(text, descriptionOf(SkullCavernTags.BANNER))
        assertEquals(1, compose.onAllNodes(hasContentDescription(text)).fetchSemanticsNodes().size)
        assertFalse("the chip is a node of its own", exists(hasText("Skull Key")))
        assertTrue("the chip is not drawn", drawn("Skull Key"))
        assertEquals(listOf("Open Skull Key"), actionNames(SkullCavernTags.BANNER))
        runAction(SkullCavernTags.BANNER, "Open Skull Key")
        assertEquals(listOf("(UNSOURCED)SkullKey"), opened)
        child(SkullCavernTags.BANNER_CHIP).performClick()
        assertEquals(listOf("(UNSOURCED)SkullKey", "(UNSOURCED)SkullKey"), opened)

        runBlocking { withTimeout(TIMEOUT) { MinesProgress(store, farm).setDeepestFloor(120) } }
        waitFor("the banner stayed at 120") { !exists(SkullCavernTags.BANNER) }
        assertFalse(drawn(text))
    }

    /** A count's chip opens its item, and "Food servings" is plain text with no chip. */
    @Test
    fun aCountChipOpensItsItem() {
        seed()
        host()
        waitForRows()
        for ((count, id) in SkullCavernModel.ITEM_IDS) {
            child(SkullCavernTags.chip(count)).performClick()
            assertEquals(id, opened.last())
        }
        assertEquals(4, opened.size)
        assertFalse(exists(hasTestTag(SkullCavernTags.chip(Count.FOOD_SERVINGS))))
        assertTrue(drawn("Food servings"))
    }

    /**
     * iOS `testTheControlsAre44PointTargets`: every "+" and "−", the count chips, the banner's chip, the luck picker and a
     * count row are at least 44 × 44 dp, measured on the clickable's own node.
     */
    @Test
    fun theControlsAre44dpTargets() {
        seed(deepest = 119)
        host()
        waitFor("no banner") { exists(SkullCavernTags.BANNER) && exists(SkullCavernTags.ESTIMATE) }
        val targets = buildList {
            Count.entries.forEach { add(SkullCavernTags.plus(it)); add(SkullCavernTags.minus(it)) }
            SkullCavernModel.ITEM_IDS.keys.forEach { add(SkullCavernTags.chip(it)) }
            add(SkullCavernTags.BANNER_CHIP)
        }
        for (tag in targets) {
            child(tag).assertWidthIsAtLeast(44.dp)
            child(tag).assertHeightIsAtLeast(44.dp)
        }
        luckButton().assertWidthIsAtLeast(44.dp)
        luckButton().assertHeightIsAtLeast(44.dp)
        for (count in Count.entries) {
            // The row's node includes its 2 dp gap (1 dp above and below the glass), so its glass is at least 44 dp.
            compose.onNodeWithTag(SkullCavernTags.count(count)).assertHeightIsAtLeast(46.dp)
        }
    }

    // The whole screen

    /**
     * iOS `testTheRenderedScreenComposesEveryPartAndItsControlsAct`: at deepest 119 with the demo kit the search
     * placeholder "Search targets", the banner, "Luck today" with "Ordinary luck", the five count rows 10, 0, 6, 0, 0, the
     * "Estimate: Floor 14" card with every breakdown line and the food warning, the three Qi rows each with "Short" drawn,
     * and the facts are on screen. "+" on Staircase makes 11 and "Estimate: Floor 15", "−" on Bomb makes 5; choosing
     * "Very lucky day" stores `luck.veryGood`.
     */
    @Test
    fun theRenderedScreenComposesEveryPartAndItsControlsAct() {
        seed(deepest = 119)
        host()
        waitForRows()
        field().assertExists()
        assertEquals("Search targets", SkullCavernModel.PLACEHOLDER)
        assertTrue("no locked banner", exists(SkullCavernTags.BANNER))
        assertTrue("no Your kit plank", described(SkullCavernStrings.YOUR_KIT))
        assertTrue("no Qi targets plank", described(SkullCavernModel.QI_TARGETS_TITLE))
        assertTrue("no Facts plank", described(SkullCavernModel.FACTS_TITLE))
        assertEquals("Ordinary luck", luckButton().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        assertTrue("the luck is not drawn beside its button", drawn("Ordinary luck"))
        val expected = listOf(Count.STAIRCASES to "10", Count.CHERRY_BOMBS to "0", Count.BOMBS to "6", Count.MEGA_BOMBS to "0", Count.FOOD_SERVINGS to "0")
        for ((count, value) in expected) assertEquals("${count.name} row", value, this.count(count))
        assertEquals(listOf("Staircase", "Cherry Bomb", "Bomb", "Mega Bomb", "Food servings"), expected.map { descriptionOf(SkullCavernTags.count(it.first)) })

        val state = models.single().state.value
        assertTrue(state.estimate.breakdown.isNotEmpty())
        for (line in state.estimate.breakdown) assertTrue("no breakdown line $line", exists(hasText(line)))
        assertTrue("no food warning", exists(hasText("Pack at least 2 servings of food for this depth")))
        assertTrue(exists(SkullCavernTags.FOOD_WARNING))
        assertEquals(3, state.qiRows.size)
        for (row in state.qiRows) {
            val tag = SkullCavernTags.qi(row.id)
            assertTrue("no Qi row ${row.title}", exists(tag))
            assertTrue("no badge on ${row.title}: ${descriptionOf(tag)}", descriptionOf(tag).startsWith(row.title) && descriptionOf(tag).endsWith("Short"))
        }
        assertEquals("every Qi row draws its badge", 3, compose.onAllNodes(hasText("Short"), useUnmergedTree = true).fetchSemanticsNodes().size)
        for (fact in models.single().facts) assertTrue("no fact $fact", exists(hasText(fact)))
        assertTrue(models.single().facts.isNotEmpty())

        child(SkullCavernTags.plus(Count.STAIRCASES)).performClick()
        waitFor("the + did not raise the count and the estimate") { count(Count.STAIRCASES) == "11" && described("Estimate: Floor 15") }
        assertEquals(11L, storedKit().staircases)
        child(SkullCavernTags.minus(Count.BOMBS)).performClick()
        waitFor("the − did not lower the count") { count(Count.BOMBS) == "5" && storedKit().bombs == 5L }

        pickLuck("Very lucky day")
        waitFor("the luck was not stored") { luckRows()["luck.veryGood"] == true }
        waitFor("the screen did not follow the luck") { drawn("Very lucky day") && storedKit().luck == LuckTier.VERY_GOOD }
        assertEquals(LuckTier.VERY_GOOD, storedKit().luck)
        assertEquals("Very lucky day", luckButton().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    /**
     * The write half of iOS `testTheSkullCavernKitAndLuckAreEditsNotCheckOffs` (that no edit reports a check-off is
     * `SkullCavernProgressTest.noKitOrLuckWriteReportsACheckOff`): a stepper writes the kit's text and leaves today's luck; the picker writes the luck's flag and leaves the kit; back to
     * ordinary luck the card reads "Floor 14" again. The luck's write is several rows, so each step waits for its end
     * state, never a frame between.
     */
    @Test
    fun theKitAndLuckReachTheStore() {
        seed()
        host()
        waitFor("no card") { described("Estimate: Floor 14") }
        pickLuck("Lucky day")
        waitFor("the luck did not reach the store") { luckRows()["luck.good"] == true && storedKit().luck == LuckTier.GOOD }
        assertEquals(SkullCavernProgress.encode(RunKit(staircases = 10, bombs = 6)), storedKitText())
        waitFor("the screen did not follow the luck") { drawn("Lucky day") }

        child(SkullCavernTags.plus(Count.FOOD_SERVINGS)).performClick()
        waitFor("the stepper did not reach the store") { storedKitText() == SkullCavernProgress.encode(RunKit(staircases = 10, bombs = 6, foodServings = 1)) }
        assertEquals("a stepper changed today's luck", LuckTier.GOOD, storedKit().luck)
        assertEquals(true, luckRows()["luck.good"])
        child(SkullCavernTags.minus(Count.FOOD_SERVINGS)).performClick()
        waitFor("the stepper did not step back") { storedKitText() == SkullCavernProgress.encode(RunKit(staircases = 10, bombs = 6)) }

        pickLuck("Ordinary luck")
        waitFor("the luck did not go back to ordinary") { luckRows().none { it.value } && storedKit().luck == LuckTier.NEUTRAL }
        waitFor("the card did not read Floor 14") { described("Estimate: Floor 14") && drawn("Ordinary luck") }
        assertEquals(SkullCavernProgress.encode(RunKit(staircases = 10, bombs = 6)), storedKitText())
    }

    // Search

    /** The search narrows Qi's targets by title; a no-match search shows the shared row, whose tap clears the field. */
    @Test
    fun theSearchNarrowsTheQiTargetsAndTheNoMatchesRowClearsIt() {
        seed()
        host()
        waitForRows()
        val all = models.single().state.value.qiRows
        assertEquals(3, all.size)
        val first = all.first()
        field().performTextReplacement(first.title)
        waitFor("the search did not narrow the list") { models.single().state.value.qiRows.map { it.id } == listOf(first.id) }
        waitFor("the other rows stayed") { !exists(SkullCavernTags.qi(all.last().id)) }
        assertTrue(exists(SkullCavernTags.qi(first.id)))

        field().performTextReplacement("zzz")
        waitFor("no no-matches row") { exists(hasText(ListEmptyState.NoMatches.message)) }
        assertTrue("the planner rows went with the search", exists(SkullCavernTags.ESTIMATE))
        compose.onNode(hasText(ListEmptyState.NoMatches.message)).performClick()
        waitFor("the no-matches row stayed") { !exists(hasText(ListEmptyState.NoMatches.message)) }
        assertEquals("", fieldText())
        waitFor("the targets did not come back") { models.single().state.value.qiRows.size == 3 && exists(SkullCavernTags.qi(all.last().id)) }
    }

    /** A whitespace-only search is trimmed (ASV-241): every target stays and no no-matches row shows. */
    @Test
    fun aWhitespaceOnlySearchFiltersNothing() {
        seed()
        host()
        waitForRows()
        field().performTextInput("  ")
        compose.waitForIdle()
        assertEquals("  ", fieldText())
        waitFor("the model did not take the search") { models.single().state.value.search == "  " }
        assertEquals(3, models.single().state.value.qiRows.size)
        assertEquals(null, models.single().state.value.qiEmptyState)
        assertFalse(exists(hasText(ListEmptyState.NoMatches.message)))
        for (row in models.single().state.value.qiRows) assertTrue(exists(SkullCavernTags.qi(row.id)))
    }

    // Loading

    /**
     * LANES rule 6: with the tables read but the farm's rows not yet (the model built, not loaded), only the list's
     * header draws: no banner, no "Your kit", no card, no count row, no Qi row, no Facts.
     */
    @Test
    fun theListDrawsOnlyItsHeaderUntilTheFarmsRowsAreRead() {
        compose.mainClock.autoAdvance = false
        val release = holdRoomOnceBuilt()
        try {
            host()
            // The farm's id arrives off the main thread: frames pass until the model is built, and no further.
            val end = System.currentTimeMillis() + TIMEOUT
            while (models.isEmpty() && System.currentTimeMillis() < end) {
                compose.mainClock.advanceTimeByFrame()
                Thread.sleep(10)
            }
            assertTrue("the model was not built", models.isNotEmpty())
            assertFalse("the model was already loaded", models.single().state.value.isLoaded)
            assertFalse("the card drew before the rows were read", exists(SkullCavernTags.ESTIMATE))
            assertFalse(described(SkullCavernStrings.YOUR_KIT))
            assertFalse(described(SkullCavernModel.QI_TARGETS_TITLE))
            assertFalse(exists(SkullCavernTags.count(Count.STAIRCASES)))
            assertFalse(exists(SkullCavernTags.BANNER))
            assertFalse(exists(hasContentDescription(SkullCavernModel.LUCK_TITLE)))
            field().assertExists()
        } finally {
            release.countDown()
        }
        compose.mainClock.autoAdvance = true
        waitForRows()
    }

    /** Holds Room's thread from the moment a model is built until the latch is counted down: its rows stay unread. */
    private fun holdRoomOnceBuilt(): CountDownLatch {
        val release = CountDownLatch(1)
        onBuilt = { room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) } }
        return release
    }

    /** While the tables load only the list's header draws and no model is built. */
    @Test
    fun whileTheTablesLoadOnlyTheHeaderDraws() {
        host(tables = null)
        waitFor("no search field") { exists(hasSetTextAction() and hasContentDescription(SkullCavernModel.PLACEHOLDER)) }
        assertFalse(exists(SkullCavernTags.ESTIMATE))
        assertFalse(described(SkullCavernStrings.YOUR_KIT))
        assertFalse(exists(SkullCavernTags.count(Count.STAIRCASES)))
        assertTrue(models.isEmpty())
    }

    // The bar

    /** The bar reads "Skull Cavern" and the farm's name, and the new name once the farm is renamed. */
    @Test
    fun theBarCarriesTheFarmLine() {
        val farmName = MutableStateFlow<String?>("Pelican Farm")
        val environment = buildTestShellEnvironment(
            guideData, store, FeedbackComposer(NoMail), farmName, null, MutableStateFlow(ProgressScope.HOST),
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { SkullCavernScreen(REAL, deps()) }
            }
        }
        fun bar(farm: String) = hasContentDescription("Skull Cavern, $farm") and isHeading()
        waitFor("no farm line") { exists(bar("Pelican Farm")) }
        compose.runOnIdle { farmName.value = "Second Farm" }
        waitFor("the bar did not read the renamed farm") { exists(bar("Second Farm")) }
    }

    /** iOS has no `ReportableScreen` for the Cave Guide (`AppShellCoordinator.swift:2823`): no Report button. */
    @Test
    fun theScreenHasNoReportButton() {
        seed(deepest = 119)
        host()
        waitForRows()
        assertFalse(exists(hasContentDescription(ItemDetailStrings.REPORT_INCORRECT_INFO, substring = true)))
    }

    // The luck picker

    /** ASV-630 (BACKLOG 16.3.7): the luck drawn beside the button is not read twice: the button speaks it. */
    @Test
    fun theDrawnLuckLabelIsHiddenFromAccessibility() {
        seed()
        host()
        waitFor("the luck is not drawn") { drawn("Ordinary luck") }
        val label = compose.onNode(hasText("Ordinary luck"), useUnmergedTree = true).fetchSemanticsNode()
        assertTrue(
            "a screen reader reads the drawn luck as well as the button's value",
            SemanticsProperties.HideFromAccessibility in label.config,
        )
    }

    /**
     * The luck picker lists the five tiers in the rules table's words, the picked one ticked (iOS `Picker` in a `Menu`),
     * and the drop-down stays inside the window even when the picker sits at its bottom edge.
     */
    @Test
    fun theLuckPickerListsTheFiveLabelsAndStaysInTheWindow() {
        seed()
        // The screen sits at the bottom of the window with room for little under the picker.
        val body = content(REAL, deps(), Modifier.height(420.dp))
        compose.setContent {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f))
                body()
            }
        }
        waitFor("the model never loaded") { models.isNotEmpty() && models.last().state.value.isLoaded }
        compose.onNodeWithTag(SkullCavernTags.LIST).performScrollToNode(hasTestTag(SkullCavernTags.count(Count.STAIRCASES)))
        compose.waitForIdle()
        luckButton().performClick()
        val labels = models.single().luckChoices.map { it.label }
        assertEquals(5, labels.size)
        for (label in labels) waitFor("no option $label") { exists(hasText(label) and hasClickAction()) }
        // The options live in the popup's own window, so their bounds in the window are popup-local: measure on the screen.
        val list = compose.onNodeWithTag(SkullCavernTags.LIST).fetchSemanticsNode()
        val screenHeight = compose.activity.resources.displayMetrics.heightPixels.toFloat()
        assertTrue(
            "the list is not at the screen's bottom: ${list.positionOnScreen.y + list.size.height} vs $screenHeight",
            list.positionOnScreen.y + list.size.height >= screenHeight - 2f,
        )
        for (label in labels) {
            val node = compose.onNode(hasText(label) and hasClickAction()).fetchSemanticsNode()
            val top = node.positionOnScreen.y
            val bottom = top + node.size.height
            assertTrue("$label starts above the screen: $top", top >= 0f)
            assertTrue("$label ends below the screen: $bottom vs $screenHeight", bottom <= screenHeight)
        }
    }

    // Restore

    /** Back keeps the page: after a restore the search text and the model's search are as left. */
    @Test
    fun aRestoredScreenKeepsItsSearch() {
        val restoration = StateRestorationTester(compose)
        seed()
        host(tester = restoration)
        waitForRows()
        field().performTextInput("hungry")
        waitFor("the search did not narrow") { models.single().state.value.search == "hungry" }
        compose.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { models.size == 2 }
        waitForRows()
        assertEquals("hungry", fieldText())
        assertEquals("hungry", models.last().search.value)
        waitFor("the restored list lost its filter") { models.last().state.value.search == "hungry" }
    }

    /** A restore keeps "How this is estimated" open. */
    @Test
    fun aRestoredScreenKeepsItsOpenDisclosure() {
        val restoration = StateRestorationTester(compose)
        seed()
        host(tester = restoration)
        waitForRows()
        compose.onNodeWithTag(SkullCavernTags.DISCLOSURE).performClick()
        waitFor("the disclosure did not open") { exists(SkullCavernTags.DISCLOSURE_TEXT) }
        compose.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        waitFor("the disclosure was lost") { exists(SkullCavernTags.DISCLOSURE_TEXT) }
        assertEquals("Expanded", stateOf(SkullCavernTags.DISCLOSURE))
    }

    /** A restore keeps the luck picker's drop-down open. */
    @Test
    fun aRestoredScreenKeepsItsOpenLuckPicker() {
        val restoration = StateRestorationTester(compose)
        seed()
        host(tester = restoration)
        waitForRows()
        luckButton().performClick()
        waitFor("the picker did not open") { exists(hasText("Very lucky day") and hasClickAction()) }
        compose.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        waitFor("the picker was lost") { exists(hasText("Very lucky day") and hasClickAction()) }
    }

    /** The open "Sort & filter" sheet is saved too. */
    @Test
    fun aRestoredScreenKeepsItsOpenSheet() {
        val restoration = StateRestorationTester(compose)
        seed()
        host(tester = restoration)
        waitForRows()
        compose.onNode(hasContentDescription("Sort & filter", substring = true)).performClick()
        val sort = hasText("A–Z")
        waitFor("the sheet did not open") { exists(sort, unmerged = true) }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("the sheet was lost") { exists(sort, unmerged = true) }
    }

    /**
     * Back keeps the page's scroll (iOS keeps the controller): in a short window scrolled to the last fact, a restore
     * puts the list back there although the rows arrive after the first measure (header only).
     */
    @Test
    fun aRestoredScreenKeepsItsScroll() {
        val restoration = StateRestorationTester(compose)
        seed()
        host(tester = restoration, modifier = Modifier.height(500.dp))
        waitForLoaded()
        val last = models.single().facts.last()
        compose.onNodeWithTag(SkullCavernTags.LIST).performScrollToNode(hasText(last))
        compose.waitForIdle()
        assertFalse("the list did not scroll", exists(hasContentDescription(SkullCavernModel.LUCK_TITLE)))

        restoration.emulateSavedInstanceStateRestore()
        waitFor("no second model") { models.size == 2 }
        waitFor("the restored list lost its scroll") { exists(hasText(last)) }
        assertFalse("the restored list went back to the top", exists(hasContentDescription(SkullCavernModel.LUCK_TITLE)))
    }

    // Model lifetime

    /** iOS `viewWillAppear`: a choice saved while the list is covered shows when it resumes (`menu.reload()`). */
    @Test
    fun aListTakesTheSavedChoicesWhenItResumes() {
        seed()
        host()
        waitForRows()
        val model = models.single()
        assertEquals(ListSort.IN_GAME, model.menu.options.value.sort)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ListDisplayOptionsStore(listPreferences).save(model.menu.options.value.copy(sort = ListSort.ALPHABETICAL), SkullCavernModel.LIST_ID)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("the list did not take the saved choice") { model.menu.options.value.sort == ListSort.ALPHABETICAL }
    }

    /** A screen that leaves clears its opener by identity (A22): once off the screen, the model opens nothing. */
    @Test
    fun aScreenThatLeavesOpensNothing() {
        seed()
        val visible = mutableStateOf(true)
        val body = content(REAL, deps())
        compose.setContent { if (visible.value) body() }
        waitForRows()
        compose.runOnIdle { models.single().openItem("a") }
        assertEquals("the screen did not open while shown", listOf("a"), opened.toList())
        compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        compose.runOnIdle { models.single().openItem("b") }
        assertEquals("a screen that left still opened", listOf("a"), opened.toList())
    }

    /** A farm switch builds a new model on a new scope (A13, A14): the other farm's kit is shown, not the first farm's. */
    @Test
    fun aFarmSwitchShowsTheOtherFarmsKit() {
        seed()
        val other = runBlocking { withTimeout(TIMEOUT) { store.createFarm("Second", FarmType.Standard) } }
        runBlocking { withTimeout(TIMEOUT) { SkullCavernProgress(store, other).setLastKit(RunKit(staircases = 3)) } }
        runBlocking { withTimeout(TIMEOUT) { store.selectFarm(farm) } }
        host()
        waitFor("the first farm's kit is not drawn") { exists(SkullCavernTags.count(Count.STAIRCASES)) && count(Count.STAIRCASES) == "10" }
        runBlocking { withTimeout(TIMEOUT) { store.selectFarm(other) } }
        // The selection reaches the store's listener through the main looper, so the looper is pumped while waiting.
        waitFor("no second model for the other farm") {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            models.last().farmId == other
        }
        waitFor("the other farm's kit is not drawn") { exists(SkullCavernTags.count(Count.STAIRCASES)) && count(Count.STAIRCASES) == "3" }
        assertEquals(other, models.last().farmId)
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** The demo kit: ordinary luck, 10 staircases, 6 bombs. */
        val DEMO = RunKit(luck = LuckTier.NEUTRAL, staircases = 10, bombs = 6)

        val REAL: CaveGuideTables get() = MinesFixtures.REAL
    }
}
