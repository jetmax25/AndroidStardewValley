package com.pickledgames.stardewvalleyguide.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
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
) : ViewModel() {

    /** The app's wiring for the tables' own entities; ASV-140 and ASV-141 add the feature providers. */
    constructor(guideData: GuideData) : this(CoreSearchEntities(guideData))

    private constructor(core: CoreSearchEntities) : this(listOf(core), core::synonyms)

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
            val results = withContext(dispatcher) { preparedEngine().search(trimmed) }
            _state.value = if (results.isEmpty) SearchState.NoMatch(echo(trimmed)) else SearchState.Results(results)
        }
    }

    private suspend fun preparedEngine(): SearchEngine = withContext(dispatcher) {
        buildLock.withLock {
            val version = indexVersion()
            engine?.takeIf { engineVersion == version }?.let { return@withLock it }
            val built = SearchEngine(providers.flatMap { it.searchEntities() }, synonyms())
            engine = built
            engineVersion = version
            buildCount += 1
            built
        }
    }

    companion object {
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
