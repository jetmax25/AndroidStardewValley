package com.pickledgames.stardewvalleyguide.ui.quests

import androidx.compose.ui.geometry.Offset
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.pickledgames.stardewvalleyguide.quests.QuestItemRow
import com.pickledgames.stardewvalleyguide.quests.QuestsDomains
import com.pickledgames.stardewvalleyguide.quests.QuestsProgress
import com.pickledgames.stardewvalleyguide.quests.QuestsSource
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-252: the Quests list ([QuestsListScreen]) and a board's list ([SpecialOrdersListScreen]) in the shell, opened
 * from the Checklists hub, over the real `Quests.json` / `SpecialOrders.json` and an in-memory Room. Routes are
 * asserted with [ShellNavigator.currentRoute]; planks and rows by what TalkBack reads; the active card's fact card by
 * its content description (it clears its children's semantics).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class QuestsListScreenTest {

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
        context.getSharedPreferences("quests-list-screen-test", Context.MODE_PRIVATE),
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

    /** The shell on the Checklists tab, the hub's "Quests" row tapped, the story plank drawn. */
    private fun openFromTheHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(store, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(QuestsScreenStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitFor(STORY_PLANK)
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun waitGone(tag: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty()
    }

    private fun hasCard(): Boolean =
        compose.onAllNodes(hasTestTag(ActiveOrdersMetric.cardTag(CURIOUS))).fetchSemanticsNodes().isNotEmpty()

    private fun startCurious() = runBlocking {
        // Due on Spring 8, year 1 (absolute day 7): "7 days left" on a new farm's Spring 1.
        store.setValue(farmId, QuestsDomains.ACTIVE_SPECIAL_ORDER, CURIOUS, 7)
    }

    private fun progress() = QuestsProgress(store, farmId)

    // Criteria

    @Test
    fun theStoryPlank_andTheTownBoardRow_openTheTownBoardsList() {
        openFromTheHub()
        assertEquals("tab/Checklists/quests", route())
        assertTrue(shows(STORY_PLANK))
        assertTrue(shows("Qi special orders, 0 of 10 done"))
        assertFalse(shows(QUESTS_ACTIVE_PLANK))

        compose.onNode(hasContentDescription(TOWN_ROW) and hasClickAction()).performScrollTo().performClick()
        assertEquals("tab/Checklists/quests/orders/town", route())
        waitFor(TOWN_PLANK)
        assertFalse(shows(QUESTS_ACTIVE_PLANK))
    }

    @Test
    fun complete_ticksTheOrder_andTheCardLeavesBothLists() {
        startCurious()
        openFromTheHub()
        waitFor(CARD_LABEL)
        assertTrue(shows(QUESTS_ACTIVE_PLANK))

        compose.onNode(hasContentDescription(TOWN_ROW) and hasClickAction()).performScrollTo().performClick()
        waitFor(TOWN_PLANK)
        waitFor(CARD_LABEL)
        compose.onNodeWithTag(ActiveOrdersMetric.completeTag(CURIOUS)).performScrollTo().performClick()
        waitGone(ActiveOrdersMetric.cardTag(CURIOUS))
        waitFor("Town special orders, 1 of 18")
        assertTrue(runBlocking { progress().isOrderDone(CURIOUS) })
        assertNull(runBlocking { progress().dueDay(CURIOUS) })

        back()
        assertEquals("tab/Checklists/quests", route())
        waitFor(STORY_PLANK)
        waitFor("Town special orders, 1 of 18 done")
        assertFalse(hasCard())
        assertFalse(shows(QUESTS_ACTIVE_PLANK))
    }

    @Test
    fun remove_clearsTheOrder_withoutTickingIt() {
        startCurious()
        openFromTheHub()
        waitFor(CARD_LABEL)
        compose.onNodeWithTag(ActiveOrdersMetric.removeTag(CURIOUS)).performScrollTo().performClick()
        waitGone(ActiveOrdersMetric.cardTag(CURIOUS))
        assertFalse(runBlocking { progress().isOrderDone(CURIOUS) })
        assertNull(runBlocking { progress().dueDay(CURIOUS) })
        assertTrue(shows(TOWN_ROW))

        compose.onNode(hasContentDescription(TOWN_ROW) and hasClickAction()).performScrollTo().performClick()
        waitFor(TOWN_PLANK)
        assertFalse(hasCard())
    }

    @Test
    fun theGroupShares_oneSource_betweenTheStoryListAndABoard() {
        openFromTheHub()
        val story = compose.runOnIdle { nav.getBackStackEntry(QuestsRoutes.group) }
        compose.onNode(hasContentDescription(TOWN_ROW) and hasClickAction()).performScrollTo().performClick()
        waitFor(TOWN_PLANK)
        assertEquals(story, compose.runOnIdle { nav.getBackStackEntry(QuestsRoutes.group) })
        back()
        back()
        assertEquals(ShellTab.Checklists.rootRoute, route())
        assertNull(compose.runOnIdle { ShellNavigator(nav).backStackEntry(QuestsRoutes.group) })
    }

    @Test
    fun aRow_opensItsQuestPage_onTheChecklistsTab() {
        openFromTheHub()
        compose.onNode(hasTestTag("tracker.quests.introductions")).performScrollTo().performClick()
        assertEquals("tab/Checklists/quest/introductions", route())
    }

    /**
     * ASV-442 (BACKLOG 11.8.1): a requirement row whose item is in the graph with no `spriteKey` draws the blank frame
     * (iOS `ItemSpriteLookup.sprite(id:name:)`, `QuestsFeature.swift:28-29`), never its name, even when the name is an
     * exported sprite; a row with no item id keeps its name.
     */
    @Test
    fun anItemWithNoSpriteKey_drawsTheBlankFrame_notItsName() {
        val graph = runBlocking { guideData.itemGraph() }
        val lostBook = checkNotNull(graph.item(LOST_BOOK))
        assertNull(lostBook.spriteKey)
        assertNotNull("the manifest resolves ${lostBook.name}", SpriteResolver.find(context, lostBook.name))
        val source = QuestsSource(emptyList(), emptyList(), flowOf(null), emptyFlow(), CoroutineScope(Dispatchers.Unconfined), graph)
        lateinit var sprite: (QuestItemRow) -> String?
        compose.setContent { sprite = rememberQuestItemSprite(source) }
        compose.waitForIdle()

        assertNull(sprite(QuestItemRow("requirement.0", LOST_BOOK, lostBook.name, lostBook.name)))
        assertEquals("Fish", sprite(QuestItemRow("requirement.0", null, "Fish", "Fish")))
        assertEquals(graph.item(PARSNIP)!!.spriteKey, sprite(QuestItemRow("requirement.0", PARSNIP, "Parsnip", "Parsnip")))
    }

    /** ASV-702: a story quest's box on the list ticks that quest, in place. */
    @Test
    fun aStoryQuestsBox_onTheList_ticksIt() {
        openFromTheHub()

        tapRowBox("tracker.quests.introductions")

        compose.waitUntil(TIMEOUT) { runBlocking { progress().isQuestDone("introductions") } }
        waitFor("Story quests, 1 of 54")
        assertEquals("tab/Checklists/quests", route())
    }

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapRowBox(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val LOST_BOOK = "(O)102"
        const val PARSNIP = "(O)24"
        const val CURIOUS = "a-curious-substance"
        const val STORY_PLANK = "Story quests, 0 of 54"
        const val TOWN_ROW = "Town special orders, 0 of 18 done"
        const val TOWN_PLANK = "Town special orders, 0 of 18"
        const val QUESTS_ACTIVE_PLANK = "Active special orders"
        const val CARD_LABEL = "A Curious Substance, Town board · 7 days left, Due Spring 8, year 1"
    }
}
