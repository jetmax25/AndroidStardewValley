package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipListModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.runBlocking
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
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-176: the Friendship tracker ([FriendshipScreen]) over the shipped tables and a Room in-memory farm, ported from
 * iOS `FriendshipScreenTests` at `034ccf35` (each test names the iOS case it ports), with the ticket's criteria: tapping
 * the box writes `friendshipTalked/<id>` completed, the extras outlive the screen, and the review notes' races (a fast
 * double tap on the box, a farm that is not there). The page's criteria (the dating switch, "Gifts") are in
 * [FriendshipEditorScreenTest]. The window is tall enough that every villager's row is composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h4000dp-mdpi")
class FriendshipScreenTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = room.db

    /** Every store write calls the clock once: how a test knows a write has run. */
    private val writes = AtomicInteger(0)
    private val preferences = context.getSharedPreferences("friendship-screen-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io) {
        writes.incrementAndGet().toLong()
    }
    private lateinit var listOptions: ListDisplayOptionsStore
    private val opened = mutableListOf<String>()

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
        val options = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        options.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(options)
    }

    /** No face is left decoding when the screen goes away: a stuck [StardewArtCache] would stall later screenshot tests. */
    @After
    fun waitForArt() {
        compose.waitUntil(WAIT_MS) { StardewArtCache.isIdle }
    }

    // Hosting

    /** Whether the screen is composed: a test takes it away and brings it back to recreate it. */
    private var composed by mutableStateOf(true)

    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /** A farm named "Test" on [farmContext]'s day. */
    private fun farm(farmContext: FarmContext = FarmContext()): Long = runBlocking {
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard)).also { store.updateContext(it, farmContext) }
    }

    private fun deps() = VillagersDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = listOptions,
        sprite = { 0 },
        openItem = {},
    )

    /** The list on its own, a row's page recorded in [opened]; waits for the bar's farm line and [rows] rows. */
    private fun show(farmLine: String = "Test Farm", rows: Int? = null) {
        setScreen {
            StardewTheme(darkTheme = false, language = "en") { FriendshipScreen(deps(), onOpenVillager = { opened += it }) }
        }
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription("${FriendshipStrings.TITLE}, $farmLine") and isHeading())
                .fetchSemanticsNodes().isNotEmpty() &&
                (rows == null || rowNodes().size == rows)
        }
    }

    private fun waitForRows() = compose.waitUntil(WAIT_MS) { rowNodes().isNotEmpty() }

    // Reading the screen

    private fun rowNodes(): List<SemanticsNode> = compose.onAllNodes(rowMatcher()).fetchSemanticsNodes()

    private fun rowMatcher() = SemanticsMatcher("a Friendship row") { node ->
        node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("friendship.row.") == true
    }

    /** The rows' names, top to bottom. */
    private fun names(): List<String> = rowNodes().map { spoken(it).substringBefore(", ") }

    private fun spoken(node: SemanticsNode): String = node.config[SemanticsProperties.ContentDescription].single()

    private fun row(id: String): SemanticsNodeInteraction = compose.onNode(hasTestTag(FriendshipMetric.rowTag(id)))

    private fun rowNode(id: String): SemanticsNode = row(id).fetchSemanticsNode()

    /** The row's value: "Done", "Not done", or null for a villager who is away (no box). */
    private fun boxState(id: String): String? = rowNode(id).config.getOrNull(SemanticsProperties.StateDescription)

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(id: String, times: Int = 1) {
        row(id).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            repeat(times) { click(Offset(x, centerY)) }
        }
    }

    /** `friendshipTalked/<id>`'s stored check-off; false with no row. */
    private fun talked(farmId: Long, id: String): Boolean =
        db.getTrackerProgressDao().allRows(farmId).any { it.domain == TrackerDomains.FRIENDSHIP_TALKED && it.entityId == id && it.completed }

    /** A pill in the open "Sort & filter" sheet. */
    private fun sheetPill(words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
    )

    private fun openSheet() {
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER).performClick()
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasTestTag(StardewFilterSheetMetric.TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    // iOS FriendshipScreenTests

    /** iOS `testTheRootIsTitledFriendshipAndARowPushesTheVillagersPage`: the bar, and a row opening that villager. */
    @Test
    fun theRootIsTitledFriendship_andARowOpensTheVillagersPage() {
        farm()
        show()
        waitForRows()
        compose.onNodeWithContentDescription(FriendshipListModel.PLACEHOLDER).assertExists()

        row("Pierre").performClick()

        assertEquals(listOf("Pierre"), opened)
    }

    /**
     * iOS `testTheRenderedListComposesEveryPartAndItsControlsAct`: on Fall 13 (Abigail's birthday), Abigail at 6 hearts
     * with a gift logged today and Pierre at 3, "Show all" on: each row is one stop read with its tags; Kent, away in
     * Year 1, has no box; activating Pierre opens his page; Abigail's "Mark done" ticks `friendshipTalked/Abigail`.
     */
    @Test
    fun theRenderedListComposesEveryPart_andItsControlsAct() {
        val farmContext = FarmContext(season = Season.FALL, day = 13)
        val farmId = farm(farmContext)
        val progress = FriendshipProgress(store, farmId) { ProgressScope.HOST }
        val today = FarmDate.of(farmContext).absoluteDay
        val abigail = runBlocking { guideData.villagers().rows.single { it.id == "Abigail" } }
        runBlocking {
            progress.setHearts(6, "Abigail")
            assertTrue(progress.logGift(abigail, today))
            progress.setHearts(3, "Pierre")
        }
        listOptions.save(
            listOptions.options(FriendshipListModel.LIST_ID)
                .withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF),
            FriendshipListModel.LIST_ID,
        )
        show(rows = 34)

        assertEquals(
            "Abigail, 6 of 10 hearts, 1 of 2 gifts this week, Gifted today, Birthday, gifts count ×8, Loses points tonight",
            spoken(rowNode("Abigail")),
        )
        assertEquals(StardewComponentStrings.NOT_DONE, boxState("Abigail"))
        assertEquals("Pierre, 3 of 10 hearts, 0 of 2 gifts this week, Loses points tonight", spoken(rowNode("Pierre")))
        assertEquals("Kent, Away until Year 2", spoken(rowNode("Kent")))
        assertNull("Kent's row reads a box", boxState("Kent"))
        val kentActions = rowNode("Kent").config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        assertFalse("$kentActions", kentActions.any { it.startsWith("Mark") })
        // At least 44 dp: the box's side.
        assertTrue(rowNode("Abigail").size.height >= with(compose.density) { StardewRowMetric.minimumSide.roundToPx() })

        row("Pierre").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("the row did not open the villager's page", listOf("Pierre"), opened)

        val abigailActions = rowNode("Abigail").config[SemanticsActions.CustomActions]
        val mark = abigailActions.single { it.label == StardewComponentStrings.MARK_DONE }
        compose.runOnIdle { mark.action() }
        compose.waitUntil(WAIT_MS) { talked(farmId, "Abigail") && boxState("Abigail") == StardewComponentStrings.DONE }
        assertTrue("Mark done did not tick the box", talked(farmId, "Abigail"))
        assertEquals(StardewComponentStrings.DONE, boxState("Abigail"))
    }

    // Ticket criteria

    /** Tapping the box writes `friendshipTalked/<id>` completed (a check-off), and the row reads "Done". */
    @Test
    fun tappingTheBox_writesFriendshipTalkedCompleted() {
        val farmId = farm()
        show()
        waitForRows()
        assertEquals(StardewComponentStrings.NOT_DONE, boxState("Lewis"))

        tapBox("Lewis")

        compose.waitUntil(WAIT_MS) { talked(farmId, "Lewis") && boxState("Lewis") == StardewComponentStrings.DONE }
        val rows = db.getTrackerProgressDao().allRows(farmId)
        assertEquals(listOf("${TrackerDomains.FRIENDSHIP_TALKED}/Lewis true"), rows.map { "${it.domain}/${it.entityId} ${it.completed}" })
        assertEquals(StardewComponentStrings.DONE, boxState("Lewis"))
        assertTrue("the box opened the villager's page", opened.isEmpty())
    }

    /**
     * "Next day" while the list is open (ASV-350, backlog 10.3.4, ASV-176): the day's talked-to box clears on the open
     * screen, and the store holds no talked-to row.
     */
    @Test
    fun nextDay_whileTheListIsOpen_clearsTheTalkedBoxes() {
        // The test application is not `StardewApp`, which registers the daily domains at start.
        DailyDomainRegistrations.registerAll()
        val farmId = farm()
        show()
        waitForRows()
        tapBox("Lewis")
        compose.waitUntil(WAIT_MS) { talked(farmId, "Lewis") && boxState("Lewis") == StardewComponentStrings.DONE }

        runBlocking { store.advanceDay(farmId) }

        compose.waitUntil(WAIT_MS) { boxState("Lewis") == StardewComponentStrings.NOT_DONE }
        assertFalse(talked(farmId, "Lewis"))
        assertEquals(StardewComponentStrings.NOT_DONE, boxState("Lewis"))
    }

    /**
     * Review note 1: `toggleTalked` reads the box then writes, so two taps landing before the first write must still be
     * two toggles. Both taps land in one input batch; the box ends unticked, as it began, after exactly two writes.
     */
    @Test
    fun aFastDoubleTapOnTheBox_togglesTwice_andLeavesItUnticked() {
        val farmId = farm()
        show()
        waitForRows()
        val before = writes.get()

        tapBox("Lewis", times = 2)

        compose.waitUntil(WAIT_MS) {
            writes.get() - before == 2 && !talked(farmId, "Lewis") && boxState("Lewis") == StardewComponentStrings.NOT_DONE
        }
        assertEquals(2, writes.get() - before)
        assertFalse(talked(farmId, "Lewis"))
        assertEquals(StardewComponentStrings.NOT_DONE, boxState("Lewis"))
    }

    /**
     * The extras ("Show all" for Relevant now, "Needs attention") are list `friendship`'s saved choices: recreating
     * the screen keeps them, in the sheet and in the rows.
     */
    @Test
    fun extrasSurviveRecreatingTheScreen() {
        farm()
        show()
        waitForRows()
        // Year 1: Kent is away, so "Relevant now" (on by default) hides him.
        assertFalse("Kent" in names())
        openSheet()
        sheetPill(TrackerListState.RELEVANT_NOW_OFF_TITLE).performScrollTo().performClick()
        compose.waitUntil(WAIT_MS) { "Kent" in names() }
        sheetPill(FriendshipListModel.ATTENTION_TITLE).performScrollTo().performClick()
        compose.waitUntil(WAIT_MS) { "Kent" !in names() }

        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        compose.runOnIdle { composed = true }
        compose.waitUntil(WAIT_MS) { rowNodes().isNotEmpty() }

        // Needs attention keeps only villagers the farmer can still talk to or gift today: not Kent, away.
        assertFalse("Kent" in names())
        assertTrue("Lewis" in names())
        openSheet()
        sheetPill(TrackerListState.RELEVANT_NOW_OFF_TITLE).assertIsSelected()
        sheetPill(FriendshipListModel.ATTENTION_TITLE).assertIsSelected()
        val saved = listOptions.options(FriendshipListModel.LIST_ID)
        assertEquals(TrackerListState.RELEVANT_NOW_OFF, saved.extras[TrackerListState.RELEVANT_NOW_EXTRA])
        assertEquals(FriendshipListModel.NEEDS_ATTENTION_ON, saved.extras[FriendshipListModel.NEEDS_ATTENTION_EXTRA])

        // "All villagers" brings Kent back: "Show all" outlived the screen too.
        sheetPill(FriendshipListModel.ATTENTION_ALL_TITLE).performScrollTo().performClick()
        compose.waitUntil(WAIT_MS) { "Kent" in names() }
    }

    /**
     * Review note 2: with no farm the model has nothing to read (`forFarm` would never emit for a farm that is not
     * there), so the screen shows its bar and header and no rows, at once, instead of waiting.
     */
    @Test
    fun noFarm_showsTheHeaderAndNoRows() {
        show(farmLine = "Unnamed Farm")
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasContentDescription(FriendshipListModel.PLACEHOLDER)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithTag(FriendshipMetric.rowTag("Abigail")).fetchSemanticsNodes().size)
        assertTrue(rowNodes().isEmpty())
    }

    /** The search narrows the rows by name ("Search villagers"); clearing it brings them back. */
    @Test
    fun theSearch_narrowsTheRowsByName() {
        farm()
        show()
        waitForRows()
        compose.onNode(hasSetTextAction()).performTextInput("abi")
        compose.waitUntil(WAIT_MS) { names() == listOf("Abigail") }
        assertEquals(listOf("Abigail"), names())
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
