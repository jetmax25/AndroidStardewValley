package com.pickledgames.stardewvalleyguide.ui.search

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTextReplacement
import com.pickledgames.stardewvalleyguide.search.CoreSearchEntities
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchState
import com.pickledgames.stardewvalleyguide.search.SearchViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.management.ManagementFactory

/**
 * Port of iOS `testKeystrokeToRowsOnScreen` (`Packages/SearchFeature/Tests/SearchFeatureTests/SearchPerformanceTests.swift:207-240`
 * at `034ccf35`): keystroke to laid-out rows, through the real field, view model and results list in a 402 by 874
 * window, not the engine alone. The same nine queries, each typed three times (with 0, 1 and 2 trailing spaces), the
 * field emptied between queries.
 *
 * The view model runs on `Dispatchers.Main.immediate` over tables read up front, so a keystroke searches inline on
 * the main thread, as iOS's `updateSearchResults` does, and the timed span is text change, search, laid-out frame.
 *
 * Deviation from iOS: on iOS the first timed keystroke ("a", pass 0) also builds the index, because the untimed
 * empty-text update returns the prompt before `prepare()`. Here the index is built before the clock, and one untimed
 * pass over the queries runs first, as in `SearchPerformanceTest`, since the JVM compiles hot code on first use. On
 * Android the host builds the index when the field takes focus (`GlobalSearchField.onFocused` -> `prepare()`), so no
 * keystroke pays for it; the cold build is measured by `SearchPerformanceTest.coldBuild`.
 *
 * A `*PerformanceTest`, so it runs alone in the `performanceTest` task (ASV-109), held to iOS's [BUDGET_MS].
 *
 * Deviation from iOS (ASV-335, backlog 9.2.8): iOS holds the single worst keystroke's wall time to the budget. Here
 * each keystroke is timed over [TIMED_PASSES] passes after the warm-up, and the median of its CPU time on the test
 * thread is held to the budget. Robolectric runs the main looper on the test thread, so the field, the inline search
 * and the layout all run there; CPU time leaves out the time a loaded runner keeps the thread waiting for a core, which
 * a wall clock counts (under a full 10-core load the median wall time reached 195 ms, against about 35 ms unloaded),
 * and the median drops a one-off stall. A keystroke that does more work still fails. Wall times are printed beside it.
 *
 * ASV-450 (backlog 11.9.8): the CPU clock is turned on if the JVM has it off, every keystroke's median CPU time must be
 * above 0 (a clock that measures nothing would pass any budget), and each keystroke's median wall time is held to the
 * generous [WALL_BACKSTOP_MS] backstop.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w402dp-h874dp")
class SearchKeystrokePerformanceTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun keystrokeToRowsOnScreen() {
        // The shipped tables, read up front (iOS's `PipelineGuideDataLoader` reads synchronously).
        val content = CoreSearchEntities(SearchTestContent.guideData)
        val (entities, synonyms) = runBlocking { content.searchEntities() to content.synonyms() }
        val viewModel = SearchViewModel(
            listOf(SearchEntityProvider { entities }),
            { synonyms },
            dispatcher = Dispatchers.Main.immediate,
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                var text by remember { mutableStateOf("") }
                val state by viewModel.state.collectAsState()
                SearchScreenForTest(text, state, onQueryChange = { text = it; viewModel.update(it) })
            }
        }
        val field = compose.onNode(hasSetTextAction())
        // Builds the index before the clock (a deviation: see the class comment), inline, on the main thread.
        compose.runOnIdle { viewModel.update("a") }
        assertTrue(viewModel.state.value is SearchState.Results)
        field.performTextReplacement("")
        compose.waitForIdle()

        val threads = ManagementFactory.getThreadMXBean()
        assertTrue("the JVM measures thread CPU time", threads.isCurrentThreadCpuTimeSupported)
        // A supported but disabled clock reads -1, so every keystroke would measure 0 and pass: turn it on.
        if (!threads.isThreadCpuTimeEnabled) threads.isThreadCpuTimeEnabled = true
        assertTrue("thread CPU time is enabled", threads.isThreadCpuTimeEnabled)

        /** One keystroke's (CPU ms on this thread, wall ms). */
        fun type(text: String): Pair<Double, Double> {
            val cpu = threads.currentThreadCpuTime
            val wall = System.nanoTime()
            field.performTextReplacement(text)
            compose.waitForIdle()
            return (threads.currentThreadCpuTime - cpu) / 1e6 to (System.nanoTime() - wall) / 1e6
        }

        /** One pass over the queries: each keystroke's times, by its text ("a", "a ", "a  ", ...). */
        fun pass(): Map<String, Pair<Double, Double>> {
            val times = LinkedHashMap<String, Pair<Double, Double>>()
            for (query in QUERIES) {
                for (pass in 0 until 3) {
                    val text = query + " ".repeat(pass)
                    times[text] = type(text)
                    // Inline, so the search is done when the frame is: the state is already this query's.
                    assertEquals(SearchTestContent.state(query), viewModel.state.value)
                }
                type("")
                assertEquals(SearchState.Prompt, viewModel.state.value)
            }
            return times
        }

        pass() // Warm-up, untimed.
        val passes = List(TIMED_PASSES) { pass() }
        val cpu = passes.first().keys.associateWith { text -> median(passes.map { it.getValue(text).first }) }
        val wall = passes.first().keys.associateWith { text -> median(passes.map { it.getValue(text).second }) }
        cpu.forEach { (text, ms) -> println("PERF keystroke text=\"$text\" median cpu ms=$ms wall ms=${wall.getValue(text)}") }
        val (text, time) = cpu.maxBy { it.value }.toPair()
        val worstWall = passes.maxOf { pass -> pass.values.maxOf { it.second } }
        println(
            "PERF keystroke to rows text=\"$text\" median cpu ms=$time median wall ms=${wall.values.max()} " +
                "worst single wall ms=$worstWall",
        )
        // A clock that measures nothing reads 0 for every keystroke, and 0 is under any budget.
        val (idle, idleTime) = cpu.minBy { it.value }.toPair()
        assertTrue("keystroke \"$idle\" measured a median $idleTime ms of CPU: the clock measures nothing", idleTime > 0.0)
        assertTrue("keystroke to rows for \"$text\" took a median $time ms of CPU", time < BUDGET_MS)
        // Backstop on the wall clock, so a test thread whose CPU clock misses the work still bounds the keystroke.
        val (slow, slowWall) = wall.maxBy { it.value }.toPair()
        assertTrue("keystroke to rows for \"$slow\" took a median $slowWall ms of wall time", slowWall < WALL_BACKSTOP_MS)
    }

    private fun median(values: List<Double>): Double = values.sorted().let { sorted ->
        val mid = sorted.size / 2
        if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
    }

    private companion object {
        /** iOS's queries, in its order. */
        val QUERIES = listOf("a", "s", "pufferfsh", "cc", "zzzzqqqq", "fried egg", "a e i o u s t", "b", "abig")

        /** iOS `SearchPerformanceTests.budget` (P1-4). */
        const val BUDGET_MS = 100.0

        /**
         * The wall-time backstop on each keystroke's median: generous, since a loaded runner keeps the thread waiting
         * for a core. Unloaded the worst median wall time is about 35 ms; under a full 10-core load it reached 195 ms
         * (ASV-335). 1000 ms is five times that loaded figure and ten times the CPU budget, so it fails only a keystroke
         * that blocks or does an order of magnitude more work, never a busy runner.
         */
        const val WALL_BACKSTOP_MS = 1000.0

        /** Timed passes per keystroke after the warm-up; odd, so the median is one measured time. */
        const val TIMED_PASSES = 5
    }
}
