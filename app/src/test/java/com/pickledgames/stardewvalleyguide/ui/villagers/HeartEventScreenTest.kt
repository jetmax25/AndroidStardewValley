package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventsModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-173: one heart event's page ([HeartEventScreen], route `event/{id}`) over the shipped `Villagers.json` and a Room
 * in-memory farm: the page halves of iOS `EventsFeatureTests` and `HeartEventGatingTests` at `034ccf35`
 * (`Packages/EventsFeature/Tests/EventsFeatureTests/`) that ASV-162's `HeartEventsModelTest` left to this ticket, each
 * test naming its iOS case, and the search route's fallback for an id no villager lists. The list's cases are
 * [HeartEventsScreenTest]. Tall enough that the whole page is composed.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h3000dp")
class HeartEventScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val roomDb = RoomTestDb()
    private val room = HeartEventsTestRoom(roomDb, "heart-event-screen-test")
    private var done = 0

    @Before
    fun setUp() = room.setUp()

    @After
    fun tearDown() = room.close(compose)

    /** The page for route id [id]; Mark Seen's "go back" is counted. */
    private fun show(id: String) {
        val deps = room.deps()
        room.setScreen(compose) {
            StardewTheme(darkTheme = false, language = "en") {
                HeartEventScreen(id, deps, onOpenEvent = {}, onDone = { done++ })
            }
        }
    }

    private fun toggleText(): String? = compose.onAllNodesWithTag(HeartEventMetric.TOGGLE_TAG).fetchSemanticsNodes().firstOrNull()
        ?.config?.getOrElseNullable(SemanticsProperties.Text) { null }?.joinToString()

    private fun toggleEnabled(): Boolean =
        !compose.onNodeWithTag(HeartEventMetric.TOGGLE_TAG).fetchSemanticsNode().config.contains(SemanticsProperties.Disabled)

    /** Waits until the button reads [title], then asserts it (a timeout still reports what it reads). */
    private fun assertToggle(title: String) {
        try {
            compose.waitUntil(TIMEOUT) { toggleText() == title }
        } catch (_: ComposeTimeoutException) {
            // Reported below.
        }
        assertEquals(title, toggleText())
    }

    private fun waitForBar(text: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasContentDescription(text) and isHeading()).fetchSemanticsNodes().isNotEmpty()
    }

    /** Every heading on the page but the bar's, top to bottom: the header's name and the planks. */
    private fun headings(): List<String> = compose.onAllNodes(isHeading(), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
        node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.single()
            ?: node.config.getOrElseNullable(SemanticsProperties.Text) { null }?.joinToString()
    }.drop(1)

    /** Each choice row as (option, effect): its description and its state. */
    private fun choices(): List<Pair<String, String?>> = compose.onAllNodesWithTag(HeartEventMetric.CHOICE_TAG).fetchSemanticsNodes().map {
        it.config[SemanticsProperties.ContentDescription].single() to
            it.config.getOrElseNullable(SemanticsProperties.StateDescription) { null }
    }

    // Ticket criterion

    /** An event with choices lists each option and its friendship effect as `Villagers.json` gives them: Abigail's 135. */
    @Test
    fun anEventWithChoices_listsEachOptionAndItsEffect_asVillagersJson() {
        room.farm()
        show("135")
        waitForBar("Abigail — 6♥, Test Farm")
        val expected = listOf(
            "Yes, and it's exciting!" to "10",
            "Yes, but only in self-defense." to "10",
            "Yes, but it's dangerous. You should stay safe." to "-100",
            "No." to "0",
        )
        compose.waitUntil(TIMEOUT) { choices().size == expected.size }
        assertEquals(expected, choices())
        val table = runBlocking { room.guideData.villagers().rows }.flatMap { it.events }.single { it.id == 135 }.choices
        assertEquals("as the table says", table.map { it.option to "${it.reaction}" }, choices())
    }

    // iOS HeartEventGatingTests, page halves

    /** iOS `testTheDetailForAFourteenHeartEventSaysItNeedsTheSpouse` (B1): off with the reason, on once she is the spouse. */
    @Test
    fun theDetailForAFourteenHeartEvent_saysItNeedsTheSpouse() {
        val farmId = room.farm()
        show("154")
        assertToggle(HeartEventsModel.PARTNER_LOCK)
        assertFalse(toggleEnabled())
        runBlocking { FriendshipProgress(room.store, farmId) { ProgressScope.HOST }.setSpouse("Abigail") }
        assertToggle(HeartEventStrings.MARK_SEEN)
        assertTrue(toggleEnabled())
    }

    /** iOS `testALockedLeoRowHasNoBoxAndItsDetailSaysWhy`'s page, and `testLeoIsTickableOnlyWithTheIslandUnlessTicked`'s. */
    @Test
    fun leosPage_needsGingerIsland_untilTheIslandIsOpen() {
        room.farm(island = false)
        show("167")
        assertToggle(HeartEventsModel.ISLAND_LOCK)
        assertFalse(toggleEnabled())
        compose.onNodeWithTag(HeartEventMetric.TOGGLE_TAG).performClick()
        assertEquals("a disabled button acted", 0, done)
    }

    // iOS EventsFeatureTests, page halves

    /** iOS `testTheDetailToggleReadsTheStoreEachTimeTheScreenAppears`: the title follows the store. */
    @Test
    fun theToggle_readsTheStore() {
        val farmId = room.farm()
        show("133")
        assertToggle(HeartEventStrings.MARK_SEEN)
        runBlocking { HeartEventProgress(room.store, farmId, ProgressScope.HOST) { ProgressScope.HOST }.setSeen(133, true) }
        assertToggle(HeartEventStrings.MARK_NOT_SEEN)
    }

    /** iOS `EventDetailViewController`'s toggle: Mark Seen writes the event and goes back. */
    @Test
    fun markSeen_writesTheEvent_andGoesBack() {
        val farmId = room.farm()
        show("134")
        assertToggle(HeartEventStrings.MARK_SEEN)
        compose.onNodeWithTag(HeartEventMetric.TOGGLE_TAG).performClick()
        compose.waitUntil(TIMEOUT) { runBlocking { room.seen(farmId) } == setOf(134) }
        assertEquals(1, done)
    }

    /** A seen event's page says Mark Not Seen; its tap unticks the event and goes back. */
    @Test
    fun markNotSeen_onASeenEvent_unticksIt_andGoesBack() {
        val farmId = room.farm()
        runBlocking { HeartEventProgress(room.store, farmId, ProgressScope.HOST) { ProgressScope.HOST }.setSeen(134, true) }
        show("134")
        assertToggle(HeartEventStrings.MARK_NOT_SEEN)
        compose.onNodeWithTag(HeartEventMetric.TOGGLE_TAG).performClick()
        compose.waitUntil(TIMEOUT) { runBlocking { room.seen(farmId) }.isEmpty() }
        assertEquals(1, done)
    }

    /**
     * PR #134 review (ASV-218's rule), through `rememberToggleThenGoBack` since ASV-336 (A12): the toggle acts once
     * per visit. In a nav host with the clock paused, a second tap 200 ms into the exit fade (the popped page still
     * takes taps) neither undoes the write nor pops past the opener. A root screen sits under the opener, so a second
     * go-back would land there and the check can fail. Model:
     * `FishDetailScreenTest.twoQuickTaps_storeOneRow_andLandOnTheOpener`.
     */
    @Test
    fun twoQuickTaps_storeOneRow_andLandOnTheOpener() {
        val farmId = room.farm()
        val deps = room.deps()
        lateinit var nav: NavHostController
        room.setScreen(compose) {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                NavHost(nav, startDestination = ROOT) {
                    composable(ROOT) { Text(ROOT) }
                    composable(OPENER) { Text(OPENER) }
                    composable(EVENT_ROUTE) { HeartEventScreen("134", deps, onOpenEvent = {}) }
                }
            }
        }
        compose.runOnIdle { nav.navigate(OPENER) }
        compose.runOnIdle { nav.navigate(EVENT_ROUTE) }
        assertToggle(HeartEventStrings.MARK_SEEN)

        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(HeartEventMetric.TOGGLE_TAG).performClick()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithTag(HeartEventMetric.TOGGLE_TAG).performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.mainClock.autoAdvance = true
        compose.waitUntil(TIMEOUT) { runBlocking { room.seen(farmId) }.isNotEmpty() }
        compose.waitForIdle()

        val stored = room.trackerDao.allRows(farmId).single()
        assertEquals(TrackerDomains.VILLAGER_EVENT_IDS, stored.domain)
        assertEquals("134", stored.entityId)
        assertTrue(stored.completed)
        assertEquals(OPENER, compose.runOnIdle { nav.currentBackStackEntry?.destination?.route })
    }

    /** iOS `testTheDetailOpensOnThePortraitAndTheBirthday`: the header names Abigail over "Fall 13". */
    @Test
    fun theDetail_opensOnThePortraitAndTheBirthday() {
        room.farm()
        show("134")
        waitForBar("Abigail — 4♥, Test Farm")
        compose.onNode(hasText("Abigail") and isHeading(), useUnmergedTree = true).assertExists()
        compose.onNode(hasText("Fall 13"), useUnmergedTree = true).assertExists()
    }

    /** iOS `testTheDetailIsTriggerDescriptionAndTheChoicesTable`: three planks, the texts centred on glass, a row per choice. */
    @Test
    fun theDetail_isTriggerDescriptionAndTheChoicesTable() {
        room.farm()
        show("134")
        waitForBar("Abigail — 4♥, Test Farm")
        compose.waitUntil(TIMEOUT) { choices().size == 3 }
        assertEquals(listOf("Abigail", "Trigger", "Description", "Option, Friendship"), headings())
        val event = runBlocking { room.guideData.villagers().rows }.flatMap { it.events }.single { it.id == 134 }
        compose.onNode(hasContentDescription(event.trigger)).assertExists()
        compose.onNode(hasContentDescription(event.details)).assertExists()
        assertEquals(listOf("Just doing some work." to "0", "Enjoying the weather." to "50", "I could ask you the same question." to "10"), choices())
    }

    /** iOS `testAnEventWithNoChoicesHasNoChoicesTable`. */
    @Test
    fun anEventWithNoChoices_hasNoChoicesTable() {
        room.farm()
        show("133")
        assertToggle(HeartEventStrings.MARK_SEEN)
        assertEquals(listOf("Abigail", "Trigger", "Description"), headings())
        assertEquals(emptyList<Pair<String, String?>>(), choices())
    }

    // The search route's fallback (iOS `openSearchResult` `.heartEvent`)

    /** An id no villager lists, or one that is not a number, shows the whole Heart Events list (iOS `makeEventsScreen`). */
    @Test
    fun anIdNoVillagerLists_showsTheWholeHeartEventsList() {
        room.farm()
        for (id in listOf("9999", "heartEvent:abc")) {
            assertEquals(id, null, HeartEventScreenLookup.find(runBlocking { room.guideData.villagers().rows }, id))
        }
        show("9999")
        waitForBar("Heart Events, Test Farm")
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(HeartEventsMetric.ROW_TAG) and hasContentDescription("Abigail, 2 hearts")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** With no farm the page shows the event but no button: there is nowhere to store it. */
    @Test
    fun withNoFarm_thePageHasNoButton() {
        show("134")
        waitForBar("Abigail — 4♥, Unnamed Farm")
        compose.waitUntil(TIMEOUT) { choices().size == 3 }
        assertEquals(0, compose.onAllNodesWithTag(HeartEventMetric.TOGGLE_TAG).fetchSemanticsNodes().size)
    }

    private companion object {
        const val TIMEOUT = 5_000L
        const val ROOT = "root"
        const val OPENER = "opener"
        const val EVENT_ROUTE = "event"
    }
}
