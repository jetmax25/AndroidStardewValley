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

/**
 * Port of iOS `testKeystrokeToRowsOnScreen` (`Packages/SearchFeature/Tests/SearchFeatureTests/SearchPerformanceTests.swift:207-240`
 * at `034ccf35`): keystroke to laid-out rows, through the real field, view model and results list in a 402 by 874
 * window, not the engine alone. The same nine queries, each typed three times (with 0, 1 and 2 trailing spaces), the
 * field emptied between queries.
 *
 * The view model runs on `Dispatchers.Main.immediate`, so a keystroke searches inline on the main thread, as iOS's
 * `updateSearchResults` does; the index is built before the clock starts, as iOS's first `updateSearchResults` builds
 * it. One untimed pass first, as in `SearchPerformanceTest`: the JVM compiles hot code on first use.
 *
 * Not a `*PerformanceTest`: the isolated `performanceTest` task (ASV-109) is not on `master` yet, so this runs with
 * the other unit tests, in parallel with them, under Robolectric's software Compose. It is held to [BUDGET_MS], a
 * generous multiple of iOS's 100 ms, so it catches an algorithmic regression (a whole-index rebuild per key, a
 * non-lazy list) without failing on a busy runner.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w402dp-h874dp")
class SearchKeystrokeTimingTest {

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
        // iOS's first `updateSearchResults`, before the clock: builds the index, inline, on the main thread.
        compose.runOnIdle { viewModel.update("a") }
        assertTrue(viewModel.state.value is SearchState.Results)
        field.performTextReplacement("")
        compose.waitForIdle()

        fun type(text: String): Double {
            val start = System.nanoTime()
            field.performTextReplacement(text)
            compose.waitForIdle()
            return (System.nanoTime() - start) / 1e6
        }

        fun pass(timed: Boolean): Pair<String, Double> {
            var worst = "" to 0.0
            for (query in QUERIES) {
                for (pass in 0 until 3) {
                    val time = type(query + " ".repeat(pass))
                    // Inline, so the search is done when the frame is: the state is already this query's.
                    assertEquals(SearchTestContent.state(query), viewModel.state.value)
                    if (timed) println("PERF keystroke query=$query pass=$pass ms=$time")
                    if (time > worst.second) worst = query to time
                }
                type("")
                assertEquals(SearchState.Prompt, viewModel.state.value)
            }
            return worst
        }

        pass(timed = false)
        val (query, time) = pass(timed = true)
        println("PERF keystroke to rows query=$query ms=$time")
        assertTrue("keystroke to rows for \"$query\" took $time ms", time < BUDGET_MS)
    }

    private companion object {
        /** iOS's queries, in its order. */
        val QUERIES = listOf("a", "s", "pufferfsh", "cc", "zzzzqqqq", "fried egg", "a e i o u s t", "b", "abig")

        /** iOS `SearchPerformanceTests.budget` (100 ms) times 5: see the class comment. */
        const val BUDGET_MS = 500.0
    }
}
