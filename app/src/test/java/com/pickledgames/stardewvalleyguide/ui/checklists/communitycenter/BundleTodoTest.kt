package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcBundle
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.notes.TodoRecord
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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
 * ASV-431: the bundle page's "Add to to-do" ([BundleScreen]), ports of iOS `CommunityCenterTodoTests` and
 * `TodoLinkWiringTests.testABundlesAddToTodoAddsOneTodoTitledWithTheBundleAndReadsAdded` (`034ccf35`) over the real
 * `Bundles.json`, an in-memory Room ([RoomTestDb]) and the farm's real [TodoStore]. iOS's stub bundle is "Spring
 * Crops"; the shipped one, and so the link, is "Spring Crops Bundle" (`bundle:Spring Crops Bundle`, as iOS's wiring
 * test). "No host link" is Android's no farm. Every add is waited on until the to-do lock is free and the to-do is
 * stored, so no add outlives its test holding farm 1's lock.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class BundleTodoTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db

    /**
     * On [Dispatchers.IO] (LANES rule 2): two adds run their reads and writes on two threads, so only the to-do
     * store's lock keeps a quick second tap from adding a second to-do.
     */
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("cc-bundle-todo-test", Context.MODE_PRIVATE),
        Dispatchers.IO,
    )
    private lateinit var listOptions: ListDisplayOptionsStore

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        listOptions = ListDisplayOptionsStore(preferences)
    }

    private fun farm(): Long = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))

    // Hosts

    private fun deps() = ChecklistsDependencies(
        farmStore = farmStore,
        guideData = guideData,
        listDisplayOptions = listOptions,
        sprite = { SpriteResolver.resolve(context, it) },
        openItem = {},
        push = {},
    )

    /** The screen alone for bundle [name]. */
    private fun show(name: String = SPRING_CROPS) {
        val deps = deps()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { BundleScreen(deps, ShellTab.Checklists, name) } }
        }
    }

    private fun waitForRows() =
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(BundleScreenMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty() }

    // Reading the screen

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasText(label) and hasTestTag(BundleScreenMetric.ADD_TO_TODO_TAG))
            .fetchSemanticsNodes().isNotEmpty()

    private fun hasButton(): Boolean =
        compose.onAllNodesWithTag(BundleScreenMetric.ADD_TO_TODO_TAG).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun todoStore(farmId: Long) = TodoStore(farmStore, farmId, today = { 0 })

    private fun storedTodos(farmId: Long): List<TodoRecord> = blocking { todoStore(farmId).all() }

    /** Spring Crops (four items, all needed) on [farmId] as the screen reads it. */
    private fun springCrops(farmId: Long): CcBundle = blocking {
        val farm = farmStore.farms().first().single { it.id == farmId }
        CommunityCenterRooms(farmStore, guideData).rooms(farm).first().flatMap { it.bundles }.single { it.name == SPRING_CROPS }
    }

    /** Ticks the first [count] of Spring Crops' items on [farmId]. */
    private fun tick(farmId: Long, count: Int) = blocking {
        val farm = farmStore.farms().first().single { it.id == farmId }
        val cc = CommunityCenterRooms(farmStore, guideData)
        springCrops(farmId).items.take(count).forEach { cc.toggle(farm, it) }
    }

    /**
     * Two taps on the button in one frame, before either add has read the store; returns once both adds have finished
     * (the lock free and the to-do stored).
     */
    private fun tapTwice(farmId: Long) {
        val tap = compose.onNodeWithTag(BundleScreenMetric.ADD_TO_TODO_TAG).performScrollTo()
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread {
            tap()
            tap()
        }
        // The adds resume on the main thread, so this waits by polling, never by blocking it. The lock hands itself
        // from the first add to the queued second, so it reads free only once both are done.
        val lock = TodoStore.lockFor(farmId, TodoStore.DOMAIN)
        compose.waitUntil(TIMEOUT) { !lock.isLocked && storedTodos(farmId).isNotEmpty() }
        compose.waitForIdle()
        compose.waitUntil(TIMEOUT) { !lock.isLocked }
    }

    // Ports

    @Test
    fun testATapAddsATodoTitledWithTheBundleThenReadsAddedAndAddsNoSecond() {
        val farmId = farm()
        show()
        waitFor(TodoLink.ADD_TITLE)
        compose.onNodeWithTag(BundleScreenMetric.ADD_TO_TODO_TAG)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(hasText(TodoLink.ADD_TITLE))

        tapTwice(farmId)

        waitFor(TodoLink.ADDED_TITLE)
        assertFalse(shows(TodoLink.ADD_TITLE))
        val todos = storedTodos(farmId)
        assertEquals("a duplicate or no to-do", listOf(SPRING_CROPS), todos.map { it.title })
        assertEquals(LINK, todos.single().linkedEntityId)

        // "Added" stays a button: a further tap reaches the store, which returns the open to-do.
        tapTwice(farmId)
        assertEquals("a later tap made a second to-do", 1, storedTodos(farmId).size)
        assertTrue(shows(TodoLink.ADDED_TITLE))
    }

    /** A reopened page reads the link: "Added" while the to-do is open, "Add to to-do" once it is gone. */
    @Test
    fun testAReopenedBundleReadsAdded() {
        val farmId = farm()
        val todo = blocking { todoStore(farmId).add(SPRING_CROPS, LINK) }!!
        show()
        waitFor(TodoLink.ADDED_TITLE)
        blocking { todoStore(farmId).remove(todo.id) }
        waitFor(TodoLink.ADD_TITLE)
    }

    /** No farm (iOS: no host link): nowhere to add, so no button; the header (its search field) still draws. */
    @Test
    fun testNoHostLinkShowsNoButton() {
        show()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        assertFalse(hasButton())
    }

    @Test
    fun testACompleteBundleShowsNoButton() {
        val farmId = farm()
        tick(farmId, 4)
        assertTrue(springCrops(farmId).isCompleted)
        show()
        waitForRows()
        compose.waitForIdle()
        assertFalse(hasButton())
    }

    /** Ticking the last item on the page takes the button away. */
    @Test
    fun testTickingTheBundleCompleteHidesTheButton() {
        val farmId = farm()
        tick(farmId, 3)
        val last = springCrops(farmId).items.last { !it.isCompleted }
        show()
        waitForRows()
        waitFor(TodoLink.ADD_TITLE)
        compose.onNode(hasTestTag(BundleScreenMetric.ROW_TAG) and labelStartsWith(last.displayLabel))
            .performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { !hasButton() }
        assertTrue(springCrops(farmId).isCompleted)
        assertTrue(storedTodos(farmId).isEmpty())
    }

    /** Through the shell's wiring: one to-do titled with the bundle, no due day; the reopened page reads "Added". */
    @Test
    fun testABundlesAddToTodoAddsOneTodoTitledWithTheBundleAndReadsAdded() {
        val farmId = farm()
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(
                    LocalShellEnvironment provides rememberTestShellEnvironment(farmStore, guideData, FeedbackComposer(NoMail)),
                ) {
                    StardewShell(farmName = null, startTab = ShellTab.Checklists, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        val route = CommunityCenterRoutes.bundle(ShellTab.Checklists, SPRING_CROPS)
        compose.runOnUiThread { ShellNavigator(nav).push(route) }
        waitFor(TodoLink.ADD_TITLE)

        tapTwice(farmId)

        waitFor(TodoLink.ADDED_TITLE)
        val todos = storedTodos(farmId)
        assertEquals("a duplicate or no to-do", listOf(SPRING_CROPS), todos.map { it.title })
        assertEquals(LINK, todos.single().linkedEntityId)
        assertNull(todos.single().dueDay)

        compose.runOnUiThread {
            nav.popBackStack()
            ShellNavigator(nav).push(route)
        }
        waitFor(TodoLink.ADDED_TITLE)
    }

    private fun labelStartsWith(label: String) = SemanticsMatcher("label starts with $label") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()?.let {
            it == label || it.startsWith("$label, ")
        } == true
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SPRING_CROPS = "Spring Crops Bundle"
        const val LINK = "bundle:Spring Crops Bundle"
    }
}
