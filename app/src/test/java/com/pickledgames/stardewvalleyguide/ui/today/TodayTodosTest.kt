package com.pickledgames.stardewvalleyguide.ui.today

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.notes.TodoToggle
import com.pickledgames.stardewvalleyguide.notes.TrackerDomainIndex
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.TodayDependencies
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.util.Collections

/**
 * ASV-429: Today's to-do rows over the real stores, ports of iOS `TodoLinkWiringTests`
 * `testTodaysTodoBodyOpensTheEditorAndIsNoCheckOff` and `NotesTodosCheckOffTests`
 * `testEveryRealBoxTapOfAReopenedTodoGivesTheSameFeedback` (at `034ccf35`), on farm A at Spring 12, Year 1.
 *
 * iOS counts check-offs at its ad hook; Android has none, so a check-off is the `todo` row's completion flag ([flags]),
 * and the feedback a tap gives is the [TodoToggle] the box reports to [todayDependencies]' `onTodoToggled`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class TodayTodosTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("today-todos-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val guideData = GuideDataTestFiles.guideData()
    private val todos = TodoStore(store, farmA, today = { dayOf() })
    private lateinit var nav: NavHostController

    private suspend fun dayOf() = NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmA })

    @Before
    fun setUp() {
        blocking {
            store.selectFarm(farmA)
            setDay(12)
        }
    }

    /**
     * Ends the test only once every to-do write has let go of the process-wide [TodoStore.lockFor] lock: a write
     * stranded mid-way on the screen's dispatcher would keep it, and the next test writing farm 1's to-dos would hang
     * (PR #227 review). Runs inside the Compose rule, so the dispatcher still runs here.
     */
    @After
    fun clear() {
        compose.waitUntil(TIMEOUT) { !TodoStore.lockFor(farmA, TodoStore.DOMAIN).isLocked }
        preferences.edit().clear().commit()
        todayPreferences(context).edit().clear().commit()
    }

    // region hosts

    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    /** The shell with Today as built by the app ([TodayRoute]), unless [todayRoot] replaces it. */
    private fun showShell(todayRoot: (@Composable (ShellNavigator) -> Unit)? = null) {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides ShellEnvironment(guideData, store, composer)) {
                    if (todayRoot == null) {
                        StardewShell(farmName = null, navController = nav)
                    } else {
                        StardewShell(farmName = null, navController = nav, todayRoot = todayRoot)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** [runBlocking] that fails after [TIMEOUT] instead of hanging the run. */
    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private suspend fun setDay(day: Int) {
        store.updateContext(farmA) { it.copy(day = day, season = Season.SPRING, year = 1) }
    }

    private fun absolute(day: Int) = FarmDate(day, Season.SPRING, 1).absoluteDay

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun waitGone(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { ShellNavigator(nav).currentRoute() == expected }

    /** Waits until [check] holds on the stored state (read off the main thread), so no write is left in flight. */
    private fun waitForStored(check: suspend () -> Boolean) = compose.waitUntil(TIMEOUT) { blocking { check() } }

    /** Every to-do's completion flag on farm A (the domain's index row left out). */
    private fun flags(): Map<String, Boolean> = trackerDao.allRows(farmA)
        .filter { it.domain == TodoStore.DOMAIN && it.entityId != TrackerDomainIndex.INDEX_ID }
        .associate { it.entityId to it.completed }

    /** Taps the box of to-do [id]'s Today row: the row's side padding, then its 44 dp box. */
    private fun tapBox(id: String) {
        val boxCentre = StardewSpace.xs + 22.dp
        compose.onNodeWithTag(TodayTags.todo(id)).performScrollTo()
            .performTouchInput { click(Offset(boxCentre.toPx(), centerY)) }
    }

    // endregion

    @Test
    fun testTodaysTodoBodyOpensTheEditorAndIsNoCheckOff() {
        val todo = blocking { todos.add("Water crops", dueDay = absolute(12)) }!!
        showShell()
        waitFor(hasTestTag(TodayTags.todo(todo.id)))

        compose.onNodeWithTag(TodayTags.todo(todo.id)).performScrollTo().performClick()

        waitForRoute("tab/Today/todo/${todo.id}")
        waitFor(hasContentDescription("Edit to-do", substring = true) or hasText("Edit to-do"))
        assertEquals("the body reached the check-off", mapOf(todo.id to false), flags())
        assertFalse("the body ticked the to-do", blocking { todos.task(todo.id) }!!.isDone)
    }

    @Test
    fun theBoxTickWritesTheCompletionDayAndTheRowLeavesToday() {
        val todo = blocking { todos.add("Water crops", dueDay = absolute(12)) }!!
        showShell()
        waitFor(hasTestTag(TodayTags.todo(todo.id)))

        tapBox(todo.id)

        waitGone(hasTestTag(TodayTags.todo(todo.id)))
        waitForStored { todos.task(todo.id)?.completedOn == absolute(12) }
        assertTrue(blocking { todos.task(todo.id) }!!.isDone)
        assertEquals(mapOf(todo.id to true), flags())
        assertEquals("the box opened something", "tab/Today/root", compose.runOnIdle { ShellNavigator(nav).currentRoute() })
    }

    /**
     * A daily to-do ticked on day 12 reopens on day 13 with its flag still set; every real tap of its Today box still
     * gives the same feedback ([TodoToggle.TICKED]), and the untick [TodoToggle.UNTICKED].
     */
    @Test
    fun testEveryRealBoxTapOfAReopenedTodoGivesTheSameFeedback() {
        val toggles = Collections.synchronizedList(mutableListOf<TodoToggle>())
        val task = blocking { todos.add("Water crops", dueDay = absolute(12), repeat = TodoRepeat.DAILY) }!!
        lateinit var dependencies: TodayDependencies
        showShell { navigator ->
            val viewModel = viewModel(key = "today-todos-test") {
                dependencies = todayDependencies(store, guideData, todayPreferences(context), { toggles += it }) { navigator }
                TodayViewModel(dependencies)
            }
            TodayScreen(viewModel)
        }

        for ((index, day) in listOf(12, 13, 14).withIndex()) {
            if (day != 12) blocking { setDay(day) }
            waitFor(hasTestTag(TodayTags.todo(task.id)))
            if (day == 13) assertTrue("the reopened flag is not still set", flags().getValue(task.id))
            tapBox(task.id)
            waitGone(hasTestTag(TodayTags.todo(task.id)))
            waitForStored { todos.task(task.id)?.completedOn == absolute(day) }
            compose.waitUntil(TIMEOUT) { toggles.size == index + 1 }
        }
        assertEquals("a tick of a reopened to-do gave other feedback", List(3) { TodoToggle.TICKED }, toggles.toList())

        // The untick: the row is off Today, so through the same box's write.
        blocking { dependencies.toggleTodo(task.id) }
        assertEquals(List(3) { TodoToggle.TICKED } + TodoToggle.UNTICKED, toggles.toList())
        assertFalse(flags().getValue(task.id))
        assertNull(blocking { todos.task(task.id) }!!.completedOn)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
