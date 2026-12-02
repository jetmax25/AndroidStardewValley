package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventsModel
import kotlinx.coroutines.Dispatchers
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
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-173: the Heart Events list ([HeartEventsScreen]) over the shipped `Villagers.json` and a Room in-memory farm, with
 * the event page ([HeartEventScreen]) pushed in its place when a row opens one, as the shell does. The screen halves of
 * iOS `HeartEventGatingTests` and `EventsDisplayOptionsTests` at `034ccf35`
 * (`Packages/EventsFeature/Tests/EventsFeatureTests/`) that ASV-162's `HeartEventsModelTest` left to this ticket, each
 * test naming its iOS case. iOS `EventsDisplayOptionsTests` reads a stub table (Sam and Abigail); these read the
 * bundled one, so the rows named are Abigail's 133–138 (2…10) and 154 (14, spouse only), Leo's 167–170 (2, 4, 6, 9).
 * The page's own cases (`EventsFeatureTests`' detail halves, the B1 button) are [HeartEventScreenTest].
 *
 * Not ported: `EventsDisplayOptionsTests.testAtTheLargestSizeEveryVillagerNameWrapsWholeInBothFonts` measures UIKit
 * labels at AX5; the row is ASV-166's `StardewRow`, whose title wraps and never truncates (its own tests and goldens).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class HeartEventsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val room = HeartEventsTestRoom("heart-events-screen-test")
    private var farmId = 0L

    /** The list's villager (null: everyone), the open event (null: the list), and a counter that re-creates both. */
    private var villager by mutableStateOf<String?>(null)
    private var openEvent by mutableStateOf<Int?>(null)
    private var generation by mutableStateOf(0)
    private val opened = mutableListOf<Int>()

    @Before
    fun setUp() {
        room.setUp()
        farmId = room.farm()
    }

    @After
    fun tearDown() = room.close(compose)

    // Hosts

    /** The list for [name] (null: every villager); a row's tap shows its page here, whose Back or Mark Seen returns. */
    private fun show(name: String? = null) {
        villager = name
        val deps = room.deps()
        room.setScreen(compose) {
            StardewTheme(darkTheme = false, language = "en") {
                key(generation) {
                    val id = openEvent
                    if (id == null) {
                        HeartEventsScreen(deps, onOpenEvent = { opened += it; openEvent = it }, villagerName = villager)
                    } else {
                        HeartEventScreen("$id", deps, onOpenEvent = {}, onDone = { openEvent = null })
                    }
                }
            }
        }
    }

    /** Leaves the list and opens [name]'s (null: everyone's): a new screen, as Back and a push make one. */
    private fun reopen(name: String? = villager) {
        compose.runOnIdle {
            villager = name
            generation++
        }
    }

    // Reading the screen

    /** Every row as TalkBack reads it ("Abigail, 2 hearts"), top to bottom. */
    private fun spoken(): List<String> = compose.onAllNodesWithTag(HeartEventsMetric.ROW_TAG).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.ContentDescription].single() }

    /** Waits until the rows read [expected], then asserts it (a timeout still reports the rows drawn). */
    private fun assertRows(expected: List<String>, message: String? = null) {
        try {
            compose.waitUntil(TIMEOUT) { spoken() == expected }
        } catch (_: ComposeTimeoutException) {
            // Reported below with what is drawn.
        }
        assertEquals(message, expected, spoken())
    }

    private fun row(index: Int): SemanticsNodeInteraction = compose.onAllNodesWithTag(HeartEventsMetric.ROW_TAG)[index]

    /** A row's state ("Done", "Not done"), or null when it has no box. */
    private fun state(index: Int): String? =
        row(index).fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.StateDescription) { null }

    private fun actions(index: Int): List<String> =
        row(index).fetchSemanticsNode().config.getOrElseNullable(SemanticsActions.CustomActions) { null }.orEmpty().map { it.label }

    /** Taps row [index]'s box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(index: Int) {
        row(index).performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    /** An inline pill of the header (never the sheet's), by its row's words and its own. */
    private fun pill(row: String, words: String) = compose.onNode(
        hasContentDescription(words) and hasClickAction() and
            !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(row)),
    )

    /** The pill that is on in header row [row], by its words. */
    private fun chosenPill(row: String): String? = compose.onAllNodes(
        hasClickAction() and !hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)) and
            hasAnyAncestor(hasContentDescription(row)),
    ).fetchSemanticsNodes().firstOrNull { it.config.getOrElse(SemanticsProperties.Selected) { false } }
        ?.config?.get(SemanticsProperties.ContentDescription)?.single()

    private fun sortButton() = compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER) and hasClickAction())

    /** Opens "Sort & filter" and picks [words] in it (the sort's "A–Z" or "Hearts"); the sheet stays open. */
    private fun sortBy(words: String) {
        sortButton().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(sheetPill(words)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(sheetPill(words)).performClick()
    }

    private fun sheetPill(words: String) =
        hasContentDescription(words) and hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))

    private fun searchField() = compose.onNode(hasSetTextAction())

    private fun saved(): ListDisplayOptions = room.listOptions.options(HeartEventsMetric.LIST_ID, HeartEventsMetric.UNSAVED_OPTIONS)

    private fun seen(): Set<Int> = runBlocking { room.seen(farmId) }

    private fun waitForSeen(expected: Set<Int>) {
        try {
            compose.waitUntil(TIMEOUT) { seen() == expected }
        } catch (_: ComposeTimeoutException) {
            // Reported below.
        }
        assertEquals(expected, seen())
    }

    private fun bar(text: String) = compose.onNode(hasContentDescription(text, substring = true) and isHeading())

    private val abigail = listOf("Abigail, 2 hearts", "Abigail, 4 hearts", "Abigail, 6 hearts", "Abigail, 8 hearts", "Abigail, 10 hearts", "Abigail, 10 hearts")

    // Ticket criteria

    /** iOS `HeartEventGatingTests.testALegacyKeyedEventToggledThroughTheListIsReportedDone`: the box writes event 133 to `villagerEventIds`. */
    @Test
    fun tickingARow_writesVillagerEventIds() {
        show("Abigail")
        assertRows(abigail)
        assertEquals(StardewComponentStrings.NOT_DONE, state(0))
        tapBox(0)
        waitForSeen(setOf(133))
        val stored = room.trackerDao.find(farmId, TrackerDomains.VILLAGER_EVENT_IDS, "133", ProgressScope.HOST)
        assertTrue("event 133 stored as seen", stored?.completed == true)
        compose.waitUntil(TIMEOUT) { state(0) == StardewComponentStrings.DONE }
        assertEquals(emptyList<Int>(), opened)
    }

    /** iOS `EventsDisplayOptionsTests.testMissingDropsASeenEventAndAllBringsItBack`'s screen half: Missing hides a seen row. */
    @Test
    fun missing_hidesASeenRow_andAllBringsItBack() {
        runBlocking { HeartEventProgress(room.store, farmId).setSeen(134, true) }
        show("Abigail")
        assertRows(abigail)
        pill(ListDisplayOptionsSectionTitles.COMPLETED, "Missing").performClick()
        assertRows(abigail - "Abigail, 4 hearts")
        pill(ListDisplayOptionsSectionTitles.COMPLETED, "All").performClick()
        assertRows(abigail)
    }

    /** iOS `HeartEventGatingTests.testAbigailsFourteenHeartEventIsHiddenWithNoSpouseAndShownWhenSheIsSpouse`, on screen. */
    @Test
    fun abigailsFourteenHeartEvent_isAbsentUntilSheIsSpouse() {
        show("Abigail")
        assertRows(abigail)
        runBlocking { FriendshipProgress(room.store, farmId).setSpouse("Abigail") }
        assertRows(abigail + "Abigail, 14 hearts", "the spouse's 14-heart event")
        assertEquals(StardewComponentStrings.NOT_DONE, state(6))
    }

    /**
     * iOS `HeartEventGatingTests.testALockedLeoRowHasNoBoxAndItsDetailSaysWhy` (lines 215-229): with Show all on a
     * locked island, Leo's rows draw no box and his page's button says "Needs Ginger Island", disabled.
     */
    @Test
    fun withRelevantNowOff_leosRowsHaveNoBox_andHisPageSaysWhy() {
        room.listOptions.save(
            ListDisplayOptions(sort = ListSort.ALPHABETICAL, extras = mapOf(TrackerListState.RELEVANT_NOW_EXTRA to TrackerListState.RELEVANT_NOW_OFF)),
            HeartEventsMetric.LIST_ID,
        )
        show("Leo")
        assertRows(listOf("Leo, 2 hearts", "Leo, 4 hearts", "Leo, 6 hearts", "Leo, 9 hearts"))
        for (index in 0..3) {
            assertNull("a locked row drew a box", state(index))
            assertEquals(emptyList<String>(), actions(index))
        }
        row(0).performClick()
        assertEquals(listOf(167), opened)
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(HeartEventMetric.TOGGLE_TAG) and hasText(HeartEventsModel.ISLAND_LOCK))
                .fetchSemanticsNodes().isNotEmpty()
        }
        val button = compose.onNodeWithTag(HeartEventMetric.TOGGLE_TAG).fetchSemanticsNode()
        assertTrue("the locked button is not disabled", button.config.contains(SemanticsProperties.Disabled))
    }

    /** The store's choice for `events` survives the screen being made again (iOS `testAPillChoicePersistsAsTheSameOptions`' second show). */
    @Test
    fun theStoresChoice_survivesRecreatingTheScreen() {
        runBlocking { HeartEventProgress(room.store, farmId).setSeen(133, true) }
        show("Abigail")
        assertRows(abigail)
        pill(ListDisplayOptionsSectionTitles.COMPLETED, "Missing").performClick()
        assertRows(abigail.drop(1))
        reopen()
        assertRows(abigail.drop(1), "the new screen kept Missing")
        assertEquals("Missing", chosenPill(ListDisplayOptionsSectionTitles.COMPLETED))
        assertFalse(saved().showCompleted)
    }

    // iOS HeartEventGatingTests, screen halves

    /** iOS `testRelevantNowIsTheEventsExtraOffWhenOffAbsentWhenOn`: list `events`, extra `relevantNow` "off" or absent. */
    @Test
    fun relevantNow_isTheEventsExtra_offWhenOff_absentWhenOn() {
        show()
        assertEquals("events", HeartEventsMetric.LIST_ID)
        compose.waitUntil(TIMEOUT) { spoken().isNotEmpty() }
        assertNull(saved().extras[TrackerListState.RELEVANT_NOW_EXTRA])
        assertEquals("Relevant now", chosenPill(TrackerListState.RELEVANT_NOW_TITLE))
        pill(TrackerListState.RELEVANT_NOW_TITLE, "Show all").performClick()
        compose.waitUntil(TIMEOUT) { saved().extras[TrackerListState.RELEVANT_NOW_EXTRA] == "off" }
        assertEquals("off", saved().extras[TrackerListState.RELEVANT_NOW_EXTRA])
        pill(TrackerListState.RELEVANT_NOW_TITLE, "Relevant now").performClick()
        compose.waitUntil(TIMEOUT) { saved().extras[TrackerListState.RELEVANT_NOW_EXTRA] == null }
        assertNull(saved().extras[TrackerListState.RELEVANT_NOW_EXTRA])
    }

    /** iOS `testTheOneVillagerListSaysItsHearts`: "Hearts: not set", then "Hearts: 12 of 14" for the spouse; none on the whole list. */
    @Test
    fun theOneVillagerList_saysItsHearts() {
        show("Abigail")
        compose.waitUntil(TIMEOUT) { heartsLine() == "Hearts: not set" }
        assertEquals("Hearts: not set", heartsLine())
        runBlocking {
            FriendshipProgress(room.store, farmId).setSpouse("Abigail")
            FriendshipProgress(room.store, farmId).setHearts(12, "Abigail")
        }
        compose.waitUntil(TIMEOUT) { heartsLine() == "Hearts: 12 of 14" }
        assertEquals("Hearts: 12 of 14", heartsLine())
        reopen(null)
        compose.waitUntil(TIMEOUT) { spoken().firstOrNull() == "Abigail, 2 hearts" }
        assertNull(heartsLine())
    }

    private fun heartsLine(): String? = compose.onAllNodesWithTag(HeartEventsMetric.HEARTS_LINE_TAG, useUnmergedTree = true)
        .fetchSemanticsNodes().firstOrNull()?.config?.getOrElseNullable(SemanticsProperties.Text) { null }?.joinToString()

    // iOS EventsDisplayOptionsTests, screen halves

    /** iOS `testTheInlinePillsAreMissingAllAndTheSortIsInTheSheet`: two pill rows; the sort, A–Z | Hearts, in the sheet. */
    @Test
    fun theInlinePills_areMissingAllAndRelevantNow_andTheSortIsInTheSheet() {
        show()
        compose.waitUntil(TIMEOUT) { spoken().isNotEmpty() }
        assertEquals(listOf(ListDisplayOptionsSectionTitles.COMPLETED, TrackerListState.RELEVANT_NOW_SECTION_KEY), HeartEventsMetric.PILL_SECTIONS)
        for ((rowTitle, words) in listOf(ListDisplayOptionsSectionTitles.COMPLETED to listOf("Missing", "All"), TrackerListState.RELEVANT_NOW_TITLE to listOf("Relevant now", "Show all"))) {
            words.forEach { pill(rowTitle, it).assertExists() }
        }
        assertEquals("the unsaved default: every row", "All", chosenPill(ListDisplayOptionsSectionTitles.COMPLETED))
        assertEquals("on by default", "Relevant now", chosenPill(TrackerListState.RELEVANT_NOW_TITLE))
        sortButton().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(sheetPill("Hearts")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(sheetPill("A–Z")).assertIsSelected()
        compose.onNode(sheetPill("Hearts")).assertExists()
        assertEquals("only the sort is in the sheet", 2, compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))).fetchSemanticsNodes().size)
    }

    /** iOS `testAPillChoicePersistsAsTheSameOptions`: a pill and the sheet save what the menu saves, under the same keys. */
    @Test
    fun aPillChoice_persistsAsTheSameOptions() {
        runBlocking { HeartEventProgress(room.store, farmId).setSeen(133, true) }
        show()
        compose.waitUntil(TIMEOUT) { spoken().take(2) == listOf("Abigail, 2 hearts", "Abigail, 4 hearts") }
        pill(ListDisplayOptionsSectionTitles.COMPLETED, "Missing").performClick()
        compose.waitUntil(TIMEOUT) { spoken().first() == "Abigail, 4 hearts" }
        assertEquals(ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false), saved())
        sortBy("Hearts")
        // Hearts: every 0- and 1-heart event first, across villagers, A–Z within a level.
        compose.waitUntil(TIMEOUT) { spoken().first() == "Pam, 0 hearts" }
        assertEquals(ListDisplayOptions(sort = ListSort.IN_GAME, showCompleted = false), saved())
        reopen()
        compose.waitUntil(TIMEOUT) { spoken().firstOrNull() == "Pam, 0 hearts" }
        assertEquals("Missing", chosenPill(ListDisplayOptionsSectionTitles.COMPLETED))
        assertFalse("Abigail's seen 2-heart row", "Abigail, 2 hearts" in spoken())
    }

    /** iOS `testAnUnsavedListIsAToZAndASavedHeartsChoiceStays`: nothing saved is A–Z and writes nothing; a saved in-game stays. */
    @Test
    fun anUnsavedListIsAToZ_andASavedHeartsChoiceStays() {
        show()
        compose.waitUntil(TIMEOUT) { spoken().firstOrNull() == "Abigail, 2 hearts" }
        assertFalse("opening the list saved a choice", room.preferences.contains(HeartEventsMetric.LIST_ID))
        room.listOptions.save(ListDisplayOptions(sort = ListSort.IN_GAME), HeartEventsMetric.LIST_ID)
        reopen()
        compose.waitUntil(TIMEOUT) { spoken().firstOrNull() == "Pam, 0 hearts" }
        assertEquals("the saved choice was rewritten", ListDisplayOptions(sort = ListSort.IN_GAME), saved())
    }

    /** iOS `testAChoiceSavedBeforeThePillsShowsAsThem`. */
    @Test
    fun aChoiceSavedBeforeThePills_showsAsThem() {
        room.listOptions.save(ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false), HeartEventsMetric.LIST_ID)
        show()
        compose.waitUntil(TIMEOUT) { chosenPill(ListDisplayOptionsSectionTitles.COMPLETED) == "Missing" }
        assertEquals("Missing", chosenPill(ListDisplayOptionsSectionTitles.COMPLETED))
    }

    /** iOS `testTheWholeListAndAVillagersListShareAChoiceWithoutLosingOne`: one list id for both. */
    @Test
    fun theWholeListAndAVillagersList_shareAChoice() {
        runBlocking { HeartEventProgress(room.store, farmId).setSeen(133, true) }
        show("Abigail")
        assertRows(abigail, "View Events keeps to Abigail")
        pill(ListDisplayOptionsSectionTitles.COMPLETED, "Missing").performClick()
        assertRows(abigail.drop(1))
        reopen(null)
        compose.waitUntil(TIMEOUT) { spoken().firstOrNull() == "Abigail, 4 hearts" }
        assertEquals("the whole list took the villager's choice", "Missing", chosenPill(ListDisplayOptionsSectionTitles.COMPLETED))
        sortBy("Hearts")
        assertEquals(ListDisplayOptions(sort = ListSort.IN_GAME, showCompleted = false), saved())
        reopen("Abigail")
        assertRows(abigail.drop(1))
        assertEquals("Missing", chosenPill(ListDisplayOptionsSectionTitles.COMPLETED))
    }

    /** iOS `testNoPlankHeadsTheList`: the bar names the screen; no plank (heading) over the rows. */
    @Test
    fun noPlankHeadsTheList() {
        show()
        compose.waitUntil(TIMEOUT) { spoken().isNotEmpty() }
        val headings = compose.onAllNodes(isHeading()).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ContentDescription].single() }
        assertEquals(listOf("Heart Events, Test Farm"), headings)
    }

    /**
     * iOS `testARowIsTheHeartsRowWithTheVillagersFace`, its TalkBack half: one stop reading name and hearts, its box's
     * state, the box's action. The face and the hearts art are pinned by the goldens (`HeartEventsScreenshotTest`).
     */
    @Test
    fun aRow_readsNameAndHearts_withItsBoxStateAndAction() {
        runBlocking { HeartEventProgress(room.store, farmId).setSeen(133, true) }
        show("Abigail")
        assertRows(abigail)
        compose.waitUntil(TIMEOUT) { state(0) == StardewComponentStrings.DONE }
        assertEquals(StardewComponentStrings.NOT_DONE, state(1))
        assertEquals(listOf(StardewComponentStrings.MARK_NOT_DONE), actions(0))
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actions(1))
    }

    /** iOS `testTheBoxMarksTheEventSeenAndDoesNotOpenIt`. */
    @Test
    fun theBox_marksTheEventSeen_andDoesNotOpenIt() {
        show()
        compose.waitUntil(TIMEOUT) { spoken().firstOrNull() == "Abigail, 2 hearts" }
        tapBox(0)
        waitForSeen(setOf(133))
        assertEquals("the box opened the row", emptyList<Int>(), opened)
        compose.waitUntil(TIMEOUT) { state(0) == StardewComponentStrings.DONE }
    }

    /** iOS `testTheRowOpensTheEvent`: the page's bar is "Abigail — 2♥". */
    @Test
    fun theRow_opensTheEvent() {
        show()
        compose.waitUntil(TIMEOUT) { spoken().firstOrNull() == "Abigail, 2 hearts" }
        row(0).performClick()
        assertEquals(listOf(133), opened)
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription("Abigail — 2♥, Test Farm") and isHeading()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptySet<Int>(), seen())
    }

    /** iOS `testASearchMatchesTheVillagersName`: a search keeps the rows naming the villager; a trigger is not on the row. */
    @Test
    fun aSearch_matchesTheVillagersName() {
        show()
        compose.waitUntil(TIMEOUT) { spoken().isNotEmpty() }
        searchField().performTextInput("abi")
        assertRows(abigail)
        searchField().performTextClearance()
        searchField().performTextInput("Mountain")
        compose.waitUntil(TIMEOUT) { noMatches() }
        assertEquals(emptyList<String>(), spoken())
    }

    private fun noMatches() = compose.onAllNodes(hasClickAction() and hasTextOrDescription(ListEmptyState.NoMatches.message))
        .fetchSemanticsNodes().isNotEmpty()

    private fun allDone() = compose.onAllNodes(hasClickAction() and hasTextOrDescription(ListEmptyState.AllDone.message))
        .fetchSemanticsNodes().isNotEmpty()

    private fun hasTextOrDescription(text: String) =
        hasText(text) or hasContentDescription(text)

    /** iOS `testTheHeaderSaysSearchByVillagerOnBothLists`. */
    @Test
    fun theHeader_saysSearchByVillager_onBothLists() {
        for (name in listOf(null, "Abigail")) {
            if (name == null) show(null) else reopen(name)
            compose.waitUntil(TIMEOUT) { spoken().isNotEmpty() }
            searchField().assert(hasContentDescription("Search by villager"))
        }
    }

    /** iOS `testTheSortMarksAToZAndHeartsCountsOne`: Sort's default is A–Z; Hearts reads "Sort & filter · 1". */
    @Test
    fun theSortMarksAToZ_andHeartsCountsOne() {
        show()
        compose.waitUntil(TIMEOUT) { spoken().isNotEmpty() }
        assertNull(sortButton().fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.StateDescription) { null })
        sortBy("Hearts")
        compose.waitUntil(TIMEOUT) {
            sortButton().fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.StateDescription) { null } == "1"
        }
    }

    /** iOS `testNoMatchesTapClearsTheQuery`: its tap clears the field and the rows come back; nothing is seen or opened. */
    @Test
    fun noMatches_tapClearsTheQuery() {
        show("Abigail")
        assertRows(abigail)
        searchField().performTextInput("zzzz")
        compose.waitUntil(TIMEOUT) { noMatches() }
        compose.onNode(hasClickAction() and hasTextOrDescription(ListEmptyState.NoMatches.message)).performClick()
        assertRows(abigail)
        assertEquals(emptySet<Int>(), seen())
        assertEquals(emptyList<Int>(), opened)
    }

    /** iOS `testATapOnSortAndFilterOpensTheSheet`. */
    @Test
    fun aTapOnSortAndFilter_opensTheSheet() {
        show()
        compose.waitUntil(TIMEOUT) { spoken().isNotEmpty() }
        sortButton().performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(StardewFilterSheetMetric.TEST_TAG).fetchSemanticsNodes().isNotEmpty() }
    }

    /** iOS `testAnEmptiedListSaysAllDoneAndItsRowShowsCompleted`: its tap turns All back on; nothing is unticked. */
    @Test
    fun anEmptiedList_saysAllDone_andItsRowShowsCompleted() {
        val all = setOf(133, 134, 135, 136, 137, 138)
        runBlocking { all.forEach { HeartEventProgress(room.store, farmId).setSeen(it, true) } }
        show("Abigail")
        assertRows(abigail)
        pill(ListDisplayOptionsSectionTitles.COMPLETED, "Missing").performClick()
        compose.waitUntil(TIMEOUT) { allDone() }
        assertEquals(emptyList<String>(), spoken())
        compose.onNode(hasClickAction() and hasTextOrDescription(ListEmptyState.AllDone.message)).performClick()
        assertRows(abigail)
        assertTrue(saved().showCompleted)
        assertEquals("All", chosenPill(ListDisplayOptionsSectionTitles.COMPLETED))
        assertEquals(all, seen())
        assertEquals(emptyList<Int>(), opened)
    }

    /** iOS `testTappingTheFirstRowTwiceActsOnTwoDifferentEvents`: Missing on, the first row's page marks it seen and returns. */
    @Test
    fun tappingTheFirstRowTwice_actsOnTwoDifferentEvents() {
        room.listOptions.save(ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = false), HeartEventsMetric.LIST_ID)
        show("Abigail")
        assertRows(abigail)
        fun tapAndMarkSeen() {
            row(0).performClick()
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasTestTag(HeartEventMetric.TOGGLE_TAG) and hasText(HeartEventStrings.MARK_SEEN))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(HeartEventMetric.TOGGLE_TAG).performClick()
        }
        tapAndMarkSeen()
        assertRows(abigail.drop(1))
        tapAndMarkSeen()
        assertRows(abigail.drop(2))
        assertEquals(setOf(133, 134), seen())
        assertEquals(listOf(133, 134), opened)
    }

    // iOS EventsFeatureTests, list screen halves

    /** iOS `testAVillagerNameKeepsTheListToThatVillager`: "Alex's Events", Alex's rows only. */
    @Test
    fun aVillagerName_keepsTheListToThatVillager() {
        show("Alex")
        assertRows(listOf(2, 4, 5, 6, 8, 10).map { "Alex, $it hearts" })
        bar("Alex's Events, Test Farm").assertExists()
    }

    /** iOS `testAVillagerWithNoEventsGetsAnEmptyListThatSaysSo`: a name the guide lists no events for. */
    @Test
    fun aVillagerWithNoEvents_getsAnEmptyListThatSaysSo() {
        show("Marlon")
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription(HeartEventsStrings.NO_EVENTS)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList<String>(), spoken())
        assertNull("iOS draws no hearts line without a section", heartsLine())
    }

    /** iOS `testListShowsAChangedStoreOnItsNextAppearance`: a tick made elsewhere reaches the rows (here at once, a Flow). */
    @Test
    fun theList_showsAChangedStore() {
        show("Abigail")
        assertRows(abigail)
        runBlocking { HeartEventProgress(room.store, farmId).setSeen(134, true) }
        compose.waitUntil(TIMEOUT) { state(1) == StardewComponentStrings.DONE }
        assertEquals(StardewComponentStrings.NOT_DONE, state(0))
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}

/** The section titles the header's pill rows carry. */
internal object ListDisplayOptionsSectionTitles {
    /** "Missing | All"'s row (iOS `completedSectionTitle`). */
    const val COMPLETED: String = "Completed"
}

/**
 * The Room farm both Heart Events test classes run on: the test owns Room's executor so teardown can drain it
 * ([close]), the store writes on the caller's thread, and the list options are the app's own file, cleared.
 */
internal class HeartEventsTestRoom(preferencesName: String) {
    val context: Context = ApplicationProvider.getApplicationContext()
    val guideData = GuideDataTestFiles.guideData()

    /** Room's queries and writes run here, one at a time, so teardown can wait for the last one (see [close]). */
    private val roomThread = Executors.newSingleThreadExecutor()
    private val roomTasks = AtomicInteger(0)
    private val roomExecutor = Executor { task -> roomTasks.incrementAndGet(); roomThread.execute(task) }
    val db: StardewDatabase = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor(roomExecutor)
        .setTransactionExecutor(roomExecutor)
        .build()
    val trackerDao = db.getTrackerProgressDao()
    val store = FarmStore(
        db.getFarmDao(),
        trackerDao,
        context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE),
        Dispatchers.Unconfined,
    )
    lateinit var listOptions: ListDisplayOptionsStore
    val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Whether [StardewArtCache] was idle as the test began; [close] waits for the art only then. */
    private var artIdleAtStart = true

    /** Whether the screen is composed; [close] takes it away first. */
    private var composed by mutableStateOf(true)

    fun setUp() {
        artIdleAtStart = StardewArtCache.isIdle
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    /** A farm (Summer 5), its Ginger Island as [island]. */
    fun farm(island: Boolean = false): Long = runBlocking {
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
            .also { store.updateContext(it, FarmContext(season = Season.SUMMER, day = 5, gingerIslandUnlocked = island)) }
    }

    fun deps(): VillagersDependencies = VillagersDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = listOptions,
        sprite = { 0 },
        openItem = {},
    )

    /** Every event id seen on [farmId] by the host. */
    suspend fun seen(farmId: Long): Set<Int> = trackerDao.allRows(farmId)
        .filter { it.domain == TrackerDomains.VILLAGER_EVENT_IDS && it.completed }
        .mapNotNull { it.entityId.toIntOrNull() }
        .toSet()

    /** Hosts [content] while composed, so [close] can dispose it (and its store collectors) before the database closes. */
    fun setScreen(compose: ComposeContentTestRule, content: @Composable () -> Unit) =
        compose.setContent { if (composed) content() }

    /**
     * The ASV-172 / ASV-178 teardown: waits for the art (only when it was idle as the test began, and only a
     * [ComposeTimeoutException] is let go: a load that never ends must not fail the class), disposes the screen (its
     * collectors stop), drains Room's thread until the UI hands it nothing more, and closes the database in a
     * `finally`, so a failure on the way still closes it.
     */
    fun close(compose: ComposeContentTestRule) {
        try {
            if (artIdleAtStart) {
                try {
                    compose.waitUntil(ART_WAIT_MS) { StardewArtCache.isIdle }
                } catch (_: ComposeTimeoutException) {
                    // A load that never ends: go on and close the screen.
                }
            }
            compose.runOnIdle { composed = false }
            compose.waitForIdle()
            do {
                val handed = roomTasks.get()
                roomThread.submit {}.get()
                compose.waitForIdle()
            } while (roomTasks.get() != handed)
        } finally {
            db.close()
            roomThread.shutdown()
        }
    }

    private companion object {
        const val ART_WAIT_MS = 10_000L
    }
}
