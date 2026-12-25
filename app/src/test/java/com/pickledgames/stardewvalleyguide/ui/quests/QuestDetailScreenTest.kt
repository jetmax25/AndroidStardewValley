package com.pickledgames.stardewvalleyguide.ui.quests

import androidx.compose.ui.test.junit4.StateRestorationTester
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.notes.TodoRecord
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.quests.QuestDetailModel
import com.pickledgames.stardewvalleyguide.quests.QuestsProgress
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

/**
 * ASV-253: the quest page ([QuestDetailScreen]) in the shell, over the real `Quests.json` / `SpecialOrders.json`, the
 * item graph and an in-memory Room ([RoomTestDb]). Routes are asserted with [ShellNavigator.currentRoute]; planks,
 * rows and fact cards by what TalkBack reads (a fact card clears its children's semantics into one label).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class QuestDetailScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    // ASV-263: closed only after the screen and every reader stopped; the store's writes run on its thread.
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("quest-detail-screen-test", Context.MODE_PRIVATE),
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

    private fun showShell(farmStore: FarmStore = store) {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun selectTab(tab: ShellTab) =
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()

    /** The page of [id] pushed on [tab], its About card drawn. */
    private fun openQuest(id: String, tab: ShellTab = ShellTab.Checklists, farmStore: FarmStore = store) {
        showShell(farmStore)
        selectTab(tab)
        compose.runOnUiThread { navigator().push(QuestsRoutes.quest(tab, id)) }
        compose.waitUntil(TIMEOUT) { hasTag(QuestDetailMetric.ABOUT) }
    }

    private fun setDate(day: Int, season: Season) = runBlocking {
        store.updateContext(farmId, FarmContext.NEW_FARM_DEFAULT.copy(day = day, season = season))
    }

    // Reading the screen

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun showsText(text: String): Boolean =
        compose.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun onPage(label: String) =
        hasContentDescription(label) and hasAnyAncestor(hasTestTag(QuestDetailMetric.SCREEN))

    private fun progress() = QuestsProgress(store, farmId)

    // Criteria

    /** ASV-693 E2: a restore draws the page empty until it is read again; the scroll comes back with the page. */
    @Test
    @Config(qualifiers = "w411dp-h240dp")
    fun theScrollSurvivesARestoreWhoseContentArrivesLate() {
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(
                context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
            ),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { QuestDetailScreen(deps, ShellTab.Checklists, DARK_REAGENT) }
            }
        }
        fun scrollers() = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes()
        fun offset() = scrollers().firstOrNull()?.config?.get(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke() ?: 0f
        fun range() = scrollers().firstOrNull()?.config?.get(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() ?: 0f
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(QuestDetailMetric.ABOUT)).fetchSemanticsNodes().size > 0 && range() > 0f }
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        compose.waitForIdle()
        val before = offset()
        assertTrue("the page did not scroll", before > 0f)

        val release = CountDownLatch(1)
        try {
            room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
            restoration.emulateSavedInstanceStateRestore()
            compose.waitForIdle()
            assertTrue("the page was not held back", !(compose.onAllNodes(hasTestTag(QuestDetailMetric.ABOUT)).fetchSemanticsNodes().size > 0))
        } finally {
            release.countDown()
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(QuestDetailMetric.ABOUT)).fetchSemanticsNodes().size > 0 }
        compose.waitForIdle()

        assertEquals(before, offset())
    }

    @Test
    fun aDarkReagent_showsItsVoidEssenceRequirement_openingTheItemOnTheSameTab() {
        openQuest(DARK_REAGENT)
        assertTrue(showsText("A Dark Reagent"))
        assertTrue(shows(QuestDetailModel.REQUIREMENTS_TITLE))
        val row = compose.onNode(onPage(VOID_ESSENCE_ROW) and hasClickAction())
        row.performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { navigator().currentRoute() == "tab/Checklists/item/(O)769" }
        assertEquals("tab/Checklists/item/(O)769", route())
    }

    @Test
    fun aCuriousSubstance_onFall2_start_showsTheCard_andHidesRequirements() {
        setDate(2, Season.FALL)
        openQuest(CURIOUS)
        compose.waitUntil(TIMEOUT) { hasTag(QuestDetailMetric.START) }
        assertTrue(shows(QuestDetailModel.REQUIREMENTS_TITLE))
        assertFalse(shows(CARD_LABEL))

        compose.onNodeWithTag(QuestDetailMetric.START).performScrollTo().performClick()
        waitFor(CARD_LABEL)
        assertFalse(shows(QuestDetailModel.REQUIREMENTS_TITLE))
        assertFalse(hasTag(QuestDetailMetric.START))
        assertEquals(63, runBlocking { progress().dueDay(CURIOUS) })
    }

    @Test
    fun aSearchResult_fromExplore_landsOnThePage_onTheExploreTab() {
        showShell()
        selectTab(ShellTab.Explore)
        compose.runOnUiThread { SearchRouting.open(CURIOUS_RESULT, ShellTab.Explore, navigator()) }
        compose.waitUntil(TIMEOUT) { hasTag(QuestDetailMetric.ABOUT) }
        assertEquals("tab/Explore/quest/$CURIOUS", route())
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).assertIsSelected()
        assertTrue(showsText("A Curious Substance"))
    }

    // Beyond the criteria

    @Test
    fun anUnknownId_showsTheQuestsList_onItsTab() {
        openUnknown()
        assertEquals("tab/Explore/quest/no-such-quest", route())
        assertFalse(hasTag(QuestDetailMetric.ABOUT))
    }

    private fun openUnknown() {
        showShell()
        selectTab(ShellTab.Explore)
        compose.runOnUiThread { navigator().push(QuestsRoutes.quest(ShellTab.Explore, "no-such-quest")) }
        waitFor(STORY_PLANK)
    }

    @Test
    fun theCompletedBox_ticksTheQuest() {
        setDate(12, Season.WINTER)
        openQuest(DARK_REAGENT)
        compose.waitUntil(TIMEOUT) { hasTag(QuestDetailMetric.DONE) }
        compose.onNodeWithTag(QuestDetailMetric.DONE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { runBlocking { progress().isQuestDone(DARK_REAGENT) } }
        assertEquals("tab/Checklists/quest/$DARK_REAGENT", route())
    }

    @Test
    fun aDarkReagent_showsItsRewardLines() {
        openQuest(DARK_REAGENT)
        assertTrue(shows("1,000g, +250 friendship with Wizard"))
    }

    /**
     * Opened from the story list, the page reads the group's source; popping the whole group while the page is on top
     * (the tab's root) leaves the tab on its root with no quests group. A smoke test of the pop in the real shell: it
     * does not force the fading page to redraw, so it does not tell the #135 fix from the code before it, and it does
     * not count the page's reads of the group's entry (the shell builds its own
     * [ChecklistsDependencies.backStackEntry], so a test has no seam to count through; ASV-444). The fix itself is
     * pinned by [aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain].
     */
    @Test
    fun openedFromTheList_thenTheGroupPopped_endsOnTheRootWithTheGroupGone() {
        showShell()
        selectTab(ShellTab.Checklists)
        compose.onNode(
            hasContentDescription(QuestsScreenStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitFor(STORY_PLANK)
        compose.onNode(hasTestTag("tracker.quests.$INTRODUCTIONS")).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { hasTag(QuestDetailMetric.ABOUT) }
        assertEquals("tab/Checklists/quest/$INTRODUCTIONS", route())

        compose.runOnUiThread { nav.popBackStack(ShellTab.Checklists.rootRoute, inclusive = false) }
        compose.waitForIdle()
        assertEquals(ShellTab.Checklists.rootRoute, route())
        assertNull(compose.runOnIdle { navigator().backStackEntry(QuestsRoutes.group) })
    }

    /**
     * The #135 fix itself, pinned without Navigation's timing (as `BooksScreenTest`, `RaccoonScreenTest`,
     * `FishPondsScreenTest`): the page reads its group's ViewModel store once, on first composition, and never again
     * however often it redraws, so a group entry destroyed under a fading page (whose store Navigation then refuses
     * with a throw) is never touched. Each tick of the Completed box redraws the page.
     */
    @Test
    fun aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain() {
        setDate(12, Season.WINTER)
        val group = DestroyableOwner()
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            backStackEntry = { route -> if (route == QuestsRoutes.group) group else null },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { QuestDetailScreen(deps, ShellTab.Checklists, DARK_REAGENT) } }
        }
        compose.waitUntil(TIMEOUT) { hasTag(QuestDetailMetric.DONE) }
        assertEquals(1, group.reads)
        group.destroyed = true

        compose.onNodeWithTag(QuestDetailMetric.DONE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { doneState() == StardewComponentStrings.DONE }
        compose.onNodeWithTag(QuestDetailMetric.DONE).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { doneState() == StardewComponentStrings.NOT_DONE }

        assertEquals(1, group.reads)
    }

    // ASV-431: "Add to to-do" (iOS `QuestsScreenTests` and `TodoLinkWiringTests` at `034ccf35`), through the shell's
    // wiring on the current farm's to-dos.

    /**
     * A store on [Dispatchers.IO] (LANES rule 2): two adds run their reads and writes on two threads, so only the
     * to-do store's lock keeps a quick second tap from adding a second to-do.
     */
    private fun ioStore(name: String) = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(), context.getSharedPreferences(name, Context.MODE_PRIVATE), Dispatchers.IO,
    )

    /** Whether the "Add to to-do" button is drawn reading [title] (a button's text merges into its one node). */
    private fun button(title: String): Boolean =
        compose.onAllNodes(hasText(title) and hasTestTag(QuestDetailMetric.ADD_TO_TODO)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForButton(title: String) = compose.waitUntil(TIMEOUT) { button(title) }

    /** The farm's to-dos as stored. */
    private fun storedTodos(farmStore: FarmStore): List<TodoRecord> =
        runBlocking { withTimeout(TIMEOUT) { TodoStore(farmStore, farmId, today = { 0 }).all() } }

    /**
     * Two taps on "Add to to-do" in one frame, before either add has read the store; returns once both adds have
     * finished (the to-do lock free and a to-do stored), so no add outlives the test holding farm 1's lock.
     */
    private fun tapAddTwice(farmStore: FarmStore) {
        val tap = compose.onNodeWithTag(QuestDetailMetric.ADD_TO_TODO).performScrollTo()
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread {
            tap()
            tap()
        }
        // The adds resume on the main thread, so this waits by polling, never by blocking it.
        val lock = TodoStore.lockFor(farmId, TodoStore.DOMAIN)
        compose.waitUntil(TIMEOUT) { !lock.isLocked && storedTodos(farmStore).isNotEmpty() }
        compose.waitForIdle()
        compose.waitUntil(TIMEOUT) { !lock.isLocked }
    }

    @Test
    fun testTheRenderedPageDrawsAddToTodoWhichActs() {
        setDate(2, Season.FALL)
        val farmStore = ioStore("quest-add-to-todo-test")
        openQuest(CURIOUS, farmStore = farmStore)
        waitForButton(TodoLink.ADD_TITLE)
        val button = compose.onNodeWithTag(QuestDetailMetric.ADD_TO_TODO).fetchSemanticsNode()
        assertTrue("under 44 dp tall", button.size.height >= with(compose.density) { 44.dp.roundToPx() })
        assertTrue(button.config.contains(SemanticsActions.OnClick))

        tapAddTwice(farmStore)

        waitForButton(TodoLink.ADDED_TITLE)
        assertFalse(button(TodoLink.ADD_TITLE))
        val todos = storedTodos(farmStore)
        assertEquals("a duplicate or no to-do", listOf("A Curious Substance"), todos.map { it.title })
        assertEquals("quest:$CURIOUS", todos.single().linkedEntityId)
        assertFalse(
            "adding a to-do ticked the order",
            runBlocking { withTimeout(TIMEOUT) { QuestsProgress(farmStore, farmId).isOrderDone(CURIOUS) } },
        )
        assertEquals("tab/Checklists/quest/$CURIOUS", route())
    }

    /** Started on Monday Fall 8, year 1, the 7-day order is due Fall 15 (day 70): its to-do is due Fall 14 (69). */
    @Test
    fun testAnActiveSpecialOrdersTodoIsDueOnItsLastDay() {
        setDate(8, Season.FALL)
        val farmStore = ioStore("quest-add-to-todo-due-test")
        openQuest(CURIOUS, farmStore = farmStore)
        compose.waitUntil(TIMEOUT) { hasTag(QuestDetailMetric.START) }
        compose.onNodeWithTag(QuestDetailMetric.START).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { shows(CURIOUS_FALL8_CARD) && button(TodoLink.ADD_TITLE) }

        tapAddTwice(farmStore)

        waitForButton(TodoLink.ADDED_TITLE)
        val todo = storedTodos(farmStore).single()
        assertEquals("A Curious Substance", todo.title)
        assertEquals("quest:$CURIOUS", todo.linkedEntityId)
        assertEquals("not the order's last day", 69, todo.dueDay)
    }

    /** A story quest's to-do has no due day. */
    @Test
    fun testAStoryQuestsTodoHasNoDueDay() {
        setDate(8, Season.FALL)
        val farmStore = ioStore("quest-add-to-todo-story-test")
        openQuest(GETTING_STARTED, farmStore = farmStore)
        waitForButton(TodoLink.ADD_TITLE)

        tapAddTwice(farmStore)

        waitForButton(TodoLink.ADDED_TITLE)
        val todo = storedTodos(farmStore).single()
        assertEquals("Getting Started", todo.title)
        assertEquals("quest:$GETTING_STARTED", todo.linkedEntityId)
        assertNull(todo.dueDay)
    }

    /** The Completed box as TalkBack reads it: "Done" or "Not done"; null while it is not drawn, so a wait can poll it. */
    private fun doneState(): String? = compose.onAllNodes(hasTestTag(QuestDetailMetric.DONE)).fetchSemanticsNodes()
        .firstOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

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

    /** ASV-702: the page draws the "About" facts card: who it is from, its board, its days and when it is offered. */
    @Test
    fun anOrdersPage_drawsItsFacts() {
        setDate(2, Season.FALL)
        openQuest("a-curious-substance")

        val facts = compose.onNodeWithTag(QuestDetailMetric.ABOUT).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
        for (fact in listOf("From: Wizard", "Town board", "Time: 7 days", "Offered: ")) {
            assertTrue("$fact in $facts", facts.contains(fact))
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val DARK_REAGENT = "a-dark-reagent"
        const val CURIOUS = "a-curious-substance"
        const val INTRODUCTIONS = "introductions"
        const val GETTING_STARTED = "getting-started"
        const val CURIOUS_FALL8_CARD = "A Curious Substance, Town board · 7 days left, Due Fall 15, year 1"
        const val VOID_ESSENCE_ROW = "Bring the Wizard a void essence"
        const val STORY_PLANK = "Story quests, 0 of 54"
        const val CARD_LABEL = "A Curious Substance, Town board · 6 days left, Due Fall 8, year 1"
        val CURIOUS_RESULT = SearchEntity("quest:$CURIOUS", SearchKind.QUEST, "A Curious Substance", null, emptyList(), null)
    }
}
