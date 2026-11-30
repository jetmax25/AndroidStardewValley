package com.pickledgames.stardewvalleyguide.search

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Port of the iOS `SearchViewModel` behaviour (`SearchViewModel.swift:1-64` at `034ccf35`). */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    /** Counts its reads, so a test can tell how often the index was built. */
    private class CountingProvider(var entities: List<SearchEntity>) : SearchEntityProvider {
        var reads = 0
        override suspend fun searchEntities(): List<SearchEntity> {
            reads += 1
            return entities
        }
    }

    private fun entity(title: String) =
        SearchEntity("item:$title", SearchKind.ITEM, title, null, emptyList(), null)

    private var version = 0
    private val provider = CountingProvider(listOf(entity("Parsnip"), entity("Pufferfish")))
    private fun viewModel() = SearchViewModel(listOf(provider), { emptyList() }, { version }, dispatcher)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun blankIsThePrompt() = runTest(dispatcher) {
        val model = viewModel()
        assertEquals(SearchState.Prompt, model.state.value)
        model.update("parsnip")
        advanceUntilIdle()
        assertTrue(model.state.value is SearchState.Results)
        model.update("  \n\t ")
        advanceUntilIdle()
        assertEquals(SearchState.Prompt, model.state.value)
    }

    @Test
    fun aMatchIsTheResultsOfTheTrimmedQuery() = runTest(dispatcher) {
        val model = viewModel()
        model.update("  puffer  ")
        advanceUntilIdle()
        val state = model.state.value as SearchState.Results
        assertEquals(listOf("Pufferfish"), state.results.entities.map { it.title })
    }

    @Test
    fun aLongUnmatchedQueryEchoesFortyCharactersAndAnEllipsis() = runTest(dispatcher) {
        val model = viewModel()
        val query = "q".repeat(60)
        model.update(query)
        advanceUntilIdle()
        assertEquals(SearchState.NoMatch("q".repeat(40) + "…"), model.state.value)

        model.update("zzzz")
        advanceUntilIdle()
        assertEquals(SearchState.NoMatch("zzzz"), model.state.value)
    }

    @Test
    fun theEchoCountsCharactersAsSwiftDoes() {
        val family = "👨‍👩‍👧"
        assertEquals(family.repeat(40), SearchViewModel.echo(family.repeat(40)))
        assertEquals(family.repeat(40) + "…", SearchViewModel.echo(family.repeat(41)))
    }

    @Test
    fun prepareTwiceBuildsOnce() = runTest(dispatcher) {
        val model = viewModel()
        model.prepare()
        model.prepare()
        advanceUntilIdle()
        model.update("parsnip")
        advanceUntilIdle()
        assertEquals(1, model.buildCount)
        assertEquals(1, provider.reads)
    }

    @Test
    fun aNewIndexVersionRebuilds() = runTest(dispatcher) {
        val model = viewModel()
        model.prepare()
        advanceUntilIdle()
        provider.entities = listOf(entity("Starfruit"))
        version = 1
        model.prepare()
        advanceUntilIdle()
        assertEquals(2, model.buildCount)
        model.update("starfruit")
        advanceUntilIdle()
        assertEquals(listOf("Starfruit"), (model.state.value as SearchState.Results).results.entities.map { it.title })
        assertEquals(2, model.buildCount)
    }

    /** iOS reads every table `?? []`: a failing provider or synonym table is empty, never a crash. */
    @Test
    fun aFailingProviderOrSynonymTableCountsAsEmpty() = runTest(dispatcher) {
        val failing = SearchEntityProvider { error("table failed") }
        val model = SearchViewModel(listOf(failing, provider), { error("synonyms failed") }, { version }, dispatcher)
        model.prepare()
        advanceUntilIdle()
        model.update("parsnip")
        advanceUntilIdle()
        assertEquals(listOf("Parsnip"), (model.state.value as SearchState.Results).results.entities.map { it.title })
        // A build with a failure is not kept, so the next use reads the tables again.
        assertEquals(2, model.buildCount)
    }

    /** A query cancelled while it builds the index leaves the lock free; the next query builds once and wins. */
    @Test
    fun aQueryCancelledMidBuildGivesWayToTheNext() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        var reads = 0
        val gated = SearchEntityProvider {
            reads += 1
            if (reads == 1) gate.await()
            listOf(entity("Parsnip"))
        }
        val model = SearchViewModel(listOf(gated), { emptyList() }, { version }, dispatcher)
        model.update("parsnip")
        runCurrent()
        model.update("zzzz")
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(SearchState.NoMatch("zzzz"), model.state.value)
        assertEquals(2, reads)
        assertEquals(1, model.buildCount)
    }

    @Test
    fun theLastQueryWins() = runTest(dispatcher) {
        val model = viewModel()
        model.update("parsnip")
        model.update("zzzz")
        advanceUntilIdle()
        assertEquals(SearchState.NoMatch("zzzz"), model.state.value)
    }
}
