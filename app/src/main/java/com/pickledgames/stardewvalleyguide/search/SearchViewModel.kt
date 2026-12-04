package com.pickledgames.stardewvalleyguide.search

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.BreakIterator

/** What the results screen shows for the current text (iOS `SearchState`). */
sealed interface SearchState {
    /** Nothing typed: says what can be searched. */
    data object Prompt : SearchState

    /** [query] is the trimmed query as the message repeats it: see [SearchViewModel.echo]. */
    data class NoMatch(val query: String) : SearchState

    data class Results(val results: SearchResults) : SearchState
}

/**
 * Owns the query and builds the index the first time it is needed. Port of iOS `SearchViewModel`
 * (`Packages/SearchFeature/Sources/SearchFeature/SearchViewModel.swift` at `034ccf35`).
 *
 * The index is built off the main thread, on [dispatcher], once per [indexVersion] (a farm's content packs changed
 * what the providers hold). The field calls [prepare] when it takes focus, so typing never pays for it; [update]
 * prepares too, in case it did not. Each [update] replaces the one before it, so the state is always the last
 * query's.
 */
class SearchViewModel(
    private val providers: List<SearchEntityProvider>,
    private val synonyms: suspend () -> List<Synonym>,
    private val indexVersion: () -> Int = { 0 },
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** Told once per build that had a failing provider or table: how many failed, and the first error. */
    private val logFailures: (count: Int, first: Exception) -> Unit = { count, first ->
        Log.w(TAG, "search index built with $count failed provider(s) or table(s) read as empty", first)
    },
) : ViewModel() {

    /** The app's wiring for the tables' own entities; ASV-140 and ASV-141 add the feature providers. */
    constructor(guideData: GuideData) : this(listOf(CoreSearchEntities(guideData)), guideData)

    /**
     * [providers] over [guideData] and its `Synonyms.json`, rebuilt on every [GuideData.packGeneration] (ASV-409: a
     * farm's content packs change the villagers the providers read; iOS `indexVersion: { content.packGeneration }`,
     * `AppShellCoordinator.swift:2125-2127`).
     */
    constructor(
        providers: List<SearchEntityProvider>,
        guideData: GuideData,
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
    ) : this(providers, CoreSearchEntities(guideData)::synonyms, { guideData.packGeneration.value }, dispatcher)

    private val _state = MutableStateFlow<SearchState>(SearchState.Prompt)
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private val buildLock = Mutex()
    private var engine: SearchEngine? = null

    /** [indexVersion] when [engine] was built. */
    private var engineVersion: Int? = null

    /** How many times the index was built; for tests. */
    internal var buildCount: Int = 0
        private set

    private var queryJob: Job? = null

    /** Reads every provider and builds the index unless it is already built for the current [indexVersion]. */
    fun prepare() {
        viewModelScope.launch { preparedEngine() }
    }

    fun update(query: String) {
        queryJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _state.value = SearchState.Prompt
            return
        }
        queryJob = viewModelScope.launch {
            // Prepared here, on the main thread, so indexVersion is read there; only the build and search run on dispatcher.
            val engine = preparedEngine()
            val results = withContext(dispatcher) { engine.search(trimmed) }
            _state.value = if (results.isEmpty) SearchState.NoMatch(echo(trimmed)) else SearchState.Results(results)
        }
    }

    /**
     * [indexVersion] is read here, on the main thread (callers run on `viewModelScope`), as iOS's `@MainActor` one
     * is; the build runs on [dispatcher].
     */
    private suspend fun preparedEngine(): SearchEngine {
        val version = indexVersion()
        return withContext(dispatcher) {
            buildLock.withLock {
                engine?.takeIf { engineVersion == version }?.let { return@withLock it }
                val failures = mutableListOf<Exception>()
                // A provider or table that fails counts as empty, as iOS's `?? []`: search never crashes the app.
                suspend fun <T> orEmpty(read: suspend () -> List<T>): List<T> = try {
                    read()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    failures += error
                    emptyList()
                }
                val built = SearchEngine(providers.flatMap { orEmpty(it::searchEntities) }, orEmpty(synonyms))
                // Kept for this version even with a failure, as iOS keeps its `?? []` build: a broken table is read
                // again on the next version change, not on every keystroke.
                engine = built
                engineVersion = version
                buildCount += 1
                // Stored first, and the logger may not fail the build: `Log.w` throws "not mocked" on a plain JVM.
                if (failures.isNotEmpty()) runCatching { logFailures(failures.size, failures.first()) }
                built
            }
        }
    }

    companion object {
        private const val TAG = "SearchViewModel"

        /**
         * How much of an unmatched query the screen repeats. A paste of tens of thousands of characters would
         * otherwise be laid out whole (iOS: 20,000 emoji took 28 s).
         */
        const val MAX_ECHOED_CHARACTERS = 40

        /**
         * The query as the no-match message shows it: the first [MAX_ECHOED_CHARACTERS] user-perceived characters
         * (as Swift counts them, so an emoji family is one), then an ellipsis.
         */
        fun echo(query: String): String {
            val boundaries = BreakIterator.getCharacterInstance()
            boundaries.setText(query)
            var end = 0
            repeat(MAX_ECHOED_CHARACTERS) {
                val next = boundaries.next()
                if (next == BreakIterator.DONE) return query
                end = next
            }
            return if (end == query.length) query else query.substring(0, end) + "…"
        }
    }
}
