package com.pickledgames.stardewvalleyguide.ui.extras

import androidx.compose.ui.geometry.Offset
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.extras.ExtrasProgress
import com.pickledgames.stardewvalleyguide.extras.RaccoonListModel
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.quests.QuestsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.reflect.KClass

/**
 * ASV-260: the Raccoon Requests list ([RaccoonListScreen]) and a request's page ([RaccoonRequestScreen]) in the shell,
 * opened from the Checklists hub, over the real `RaccoonRequests.json` and an in-memory Room. Routes are asserted with
 * [ShellNavigator.currentRoute]; a box's presence by its row's state description ("Done" / "Not done").
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class RaccoonScreenTest {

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
        context.getSharedPreferences("raccoon-screen-test", Context.MODE_PRIVATE),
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

    /** The shell on the Checklists tab, the hub's "Raccoon Requests" row tapped, the plank drawn. */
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
            hasContentDescription(ExtrasScreenStrings.RACCOON) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitFor(PLANK)
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    private fun rowTag(id: String) = StardewTrackerListMetric.rowTag(RaccoonListModel.LIST_ID, id)

    /** A row's box as TalkBack reads it: "Done" / "Not done", or null for a row with no box. */
    private fun state(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun emptyStateShows(): Boolean =
        compose.onAllNodes(hasText(StardewComponentStrings.NO_MATCHES)).fetchSemanticsNodes().isNotEmpty()

    private fun tickTheStump() = runBlocking { QuestsProgress(store, farmId).toggleQuest(STUMP_QUEST) }

    private fun isDone(id: String): Boolean = runBlocking { id in ExtrasProgress(store, farmId).doneRequestIds().first() }

    // Criteria

    @Test
    fun onAFreshFarm_theStumpNoteShows_andRelevantNowLeavesTheEmptyState() {
        openFromTheHub()
        assertEquals("tab/Checklists/raccoon", route())
        assertTrue(hasTag(RaccoonListTags.STUMP_NOTE))
        assertTrue(hasTag(RaccoonListTags.REPEAT))
        // "Relevant now" (on by default) keeps no request before the stump: the empty state, whose tap turns it off.
        assertTrue(emptyStateShows())
        compose.onNode(hasText(StardewComponentStrings.NO_MATCHES)).performClick()
        compose.waitUntil(TIMEOUT) { hasTag(rowTag("1")) }
        assertFalse(emptyStateShows())
        // Before the stump no request has a box.
        for (id in listOf("1", "2", "3", "4", "5")) assertNull(id, state(rowTag(id)))
    }

    @Test
    fun afterTheGiantStumpIsTicked_theNoteIsGone_andRelevantNowKeepsRequest1Alone() {
        tickTheStump()
        openFromTheHub()
        compose.waitUntil(TIMEOUT) { hasTag(rowTag("1")) }
        assertFalse(hasTag(RaccoonListTags.STUMP_NOTE))
        assertTrue(hasTag(RaccoonListTags.REPEAT))
        assertFalse(emptyStateShows())
        assertEquals(NOT_DONE, state(rowTag("1")))
        // Relevant now (on by default) keeps request 1 alone: the others are not drawn.
        for (id in listOf("2", "3", "4", "5")) assertFalse(id, hasTag(rowTag(id)))
    }

    /** With "Show all" every request is drawn, and only request 1, the next one, has a box (backlog 9.2.4). */
    @Test
    fun afterTheGiantStumpIsTicked_showAll_drawsEveryRequest_andOnlyRequest1HasABox() {
        tickTheStump()
        ListDisplayOptionsStore.create(context).save(
            ListDisplayOptions().withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF),
            RaccoonListModel.LIST_ID,
        )
        openFromTheHub()
        compose.waitUntil(TIMEOUT) { hasTag(rowTag("5")) }
        assertEquals(NOT_DONE, state(rowTag("1")))
        for (id in listOf("2", "3", "4", "5")) {
            assertTrue(id, hasTag(rowTag(id)))
            assertNull(id, state(rowTag(id)))
        }
    }

    @Test
    fun request1sPage_listsItsCrabPotSlot_eachLineOpeningItsItem() {
        tickTheStump()
        openFromTheHub()
        compose.waitUntil(TIMEOUT) { hasTag(rowTag("1")) }
        compose.onNodeWithTag(rowTag("1")).performClick()
        waitForRoute("tab/Checklists/raccoon/1")
        waitForTag(RaccoonRequestTags.DONE)
        assertTrue(shows("Crab pot catch: one of"))
        for (item in CRAB_POT_ITEMS) {
            val tag = "${RaccoonRequestTags.LINE_PREFIX}.0.0.$item"
            compose.onNodeWithTag(tag).performScrollTo().performClick()
            waitForRoute("tab/Checklists/item/$item")
            back()
            waitForRoute("tab/Checklists/raccoon/1")
            waitForTag(RaccoonRequestTags.DONE)
        }
    }

    @Test
    fun done_onThePage_writesInPlace_andTheListShowsItTickedAfterBack() {
        tickTheStump()
        openFromTheHub()
        compose.waitUntil(TIMEOUT) { hasTag(rowTag("1")) }
        compose.onNodeWithTag(rowTag("1")).performClick()
        waitForRoute("tab/Checklists/raccoon/1")
        waitForTag(RaccoonRequestTags.DONE)
        assertEquals(NOT_DONE, state(RaccoonRequestTags.DONE))

        compose.onNodeWithTag(RaccoonRequestTags.DONE).performClick()
        compose.waitUntil(TIMEOUT) { isDone("1") }
        compose.waitUntil(TIMEOUT) { state(RaccoonRequestTags.DONE) == DONE }
        // iOS stays on the page after Done.
        assertEquals("tab/Checklists/raccoon/1", route())

        back()
        waitForRoute("tab/Checklists/raccoon")
        waitFor("Raccoon Requests, 1 of 5")
    }

    @Test
    fun aLaterRequestsPage_showsTheWaitNote_notTheBox() {
        tickTheStump()
        openFromTheHub()
        compose.runOnUiThread { ShellNavigator(nav).push(ExtrasRoutes.raccoonRequest("3")) }
        waitForRoute("tab/Checklists/raccoon/3")
        waitForTag(RaccoonRequestTags.WAIT)
        assertFalse(hasTag(RaccoonRequestTags.DONE))
    }

    @Test
    fun theListAndAPageAboveIt_shareTheGroupsOneHolder() {
        openFromTheHub()
        val group = compose.runOnIdle { nav.getBackStackEntry(ExtrasRoutes.raccoonGroup) }
        val listHolder = compose.runOnIdle { holderIn(group) }
        assertNotNull(listHolder)
        compose.runOnUiThread { ShellNavigator(nav).push(ExtrasRoutes.raccoonRequest("1")) }
        waitForRoute("tab/Checklists/raccoon/1")
        waitForTag(RaccoonRequestTags.WAIT)
        assertSame(listHolder, compose.runOnIdle { holderIn(nav.getBackStackEntry(ExtrasRoutes.raccoonGroup)) })
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
    }

    /**
     * The fix itself, pinned without Navigation's timing (as `BooksScreenTest`): the page reads its group's ViewModel
     * store once, on first composition, and never again however often it redraws, so a group entry destroyed under a
     * fading page (whose store Navigation then refuses with a throw) is never touched.
     */
    @Test
    fun aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain() {
        tickTheStump()
        val group = DestroyableOwner()
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            backStackEntry = { route -> if (route == ExtrasRoutes.raccoonGroup) group else null },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { RaccoonRequestScreen(deps, "1") } }
        }
        waitForTag(RaccoonRequestTags.DONE)
        assertEquals(1, group.reads)
        group.destroyed = true

        compose.onNodeWithTag(RaccoonRequestTags.DONE).performClick()
        compose.waitUntil(TIMEOUT) { state(RaccoonRequestTags.DONE) == DONE }
        compose.onNodeWithTag(RaccoonRequestTags.DONE).performClick()
        compose.waitUntil(TIMEOUT) { state(RaccoonRequestTags.DONE) == NOT_DONE }

        assertEquals(1, group.reads)
    }

    /** A group entry stand-in: counts reads of its store and, once [destroyed], throws as Navigation does. */
    private class DestroyableOwner : ViewModelStoreOwner {
        private val store = ViewModelStore()
        var reads = 0
        var destroyed = false
        override val viewModelStore: ViewModelStore
            get() {
                check(!destroyed) { "You cannot access the NavBackStackEntry's ViewModels after it is destroyed" }
                reads += 1
                return store
            }
    }

    /** The raccoon holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): RaccoonSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[RaccoonSourceHolder.KEY, RaccoonSourceHolder::class]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no raccoon holder in this store")
    }

    /** ASV-702: request 1's box on the list itself, which hands the next request its box. */
    @Test
    fun request1sBox_onTheList_marksItDone_andRequest2GetsTheBox() {
        tickTheStump()
        openFromTheHub()
        waitForTag(rowTag("1"))

        tapRowBox(rowTag("1"))

        compose.waitUntil(TIMEOUT) { isDone("1") }
        compose.waitUntil(TIMEOUT) { hasTag(rowTag("2")) && state(rowTag("2")) == NOT_DONE }
        assertFalse(isDone("2"))
        assertEquals("tab/Checklists/raccoon", route())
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
        const val PLANK = "Raccoon Requests, 0 of 5"
        const val STUMP_QUEST = "the-giant-stump"
        const val DONE = "Done"
        const val NOT_DONE = "Not done"
        val CRAB_POT_ITEMS = listOf("(O)372", "(O)718", "(O)716", "(O)719", "(O)723", "(O)722", "(O)721")
    }
}
