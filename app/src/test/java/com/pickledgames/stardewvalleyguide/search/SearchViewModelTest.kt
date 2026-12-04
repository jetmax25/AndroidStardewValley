package com.pickledgames.stardewvalleyguide.search

import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.providers.SearchProviders
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors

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
        val logged = mutableListOf<Pair<Int, String?>>()
        val model = SearchViewModel(
            listOf(failing, provider), { error("synonyms failed") }, { version }, dispatcher,
            logFailures = { count, first -> logged += count to first.message },
        )
        model.prepare()
        advanceUntilIdle()
        for (query in listOf("p", "pa", "parsnip")) {
            model.update(query)
            advanceUntilIdle()
        }
        assertEquals(listOf("Parsnip"), (model.state.value as SearchState.Results).results.entities.map { it.title })
        // Kept for its version as iOS keeps its build: one build and one log line, not one per keystroke.
        assertEquals(1, model.buildCount)
        assertEquals(listOf(2 to "table failed"), logged)

        // A new version reads the tables again.
        version = 1
        model.update("parsnip")
        advanceUntilIdle()
        assertEquals(2, model.buildCount)
        assertEquals(2, logged.size)
    }

    /**
     * ASV-142 (PR #67 review): a logger that throws, as the default `Log.w` does on a plain JVM ("not mocked"), neither
     * fails the search nor loses the build: the engine is stored before the logger runs.
     */
    @Test
    fun aThrowingLoggerKeepsTheBuild() = runTest(dispatcher) {
        val failing = SearchEntityProvider { error("table failed") }
        val model = SearchViewModel(
            listOf(failing, provider), { emptyList() }, { version }, dispatcher,
            logFailures = { _, _ -> throw RuntimeException("Method w in android.util.Log not mocked.") },
        )
        for (query in listOf("p", "parsnip")) {
            model.update(query)
            advanceUntilIdle()
        }
        assertEquals(listOf("Parsnip"), (model.state.value as SearchState.Results).results.entities.map { it.title })
        assertEquals(1, model.buildCount)
    }

    /** iOS's `indexVersion` is `@MainActor`: it is read on Main through both entry points, never on the build dispatcher. */
    @Test
    fun indexVersionIsReadOnTheMainThread() {
        val mainExecutor = Executors.newSingleThreadExecutor { Thread(it, "test-main") }
        val buildExecutor = Executors.newSingleThreadExecutor { Thread(it, "test-build") }
        Dispatchers.setMain(mainExecutor.asCoroutineDispatcher())
        val readers = ConcurrentLinkedQueue<String>()
        val model = SearchViewModel(
            listOf(provider), { emptyList() },
            // Coroutine debug mode appends " @coroutine#n" to the thread name.
            { readers += Thread.currentThread().name.substringBefore(" @"); 0 }, buildExecutor.asCoroutineDispatcher(),
        )
        try {
            mainExecutor.submit { model.prepare() }.get()
            runBlocking { withTimeout(5_000) { while (model.buildCount == 0) delay(10) } }
            mainExecutor.submit { model.update("parsnip") }.get()
            runBlocking { withTimeout(5_000) { model.state.first { it is SearchState.Results } } }
            assertEquals(listOf("test-main", "test-main"), readers.toList())
        } finally {
            mainExecutor.shutdownNow()
            buildExecutor.shutdownNow()
        }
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

    // ASV-409: content packs

    /**
     * The app's search ([SearchProviders.viewModel]'s wiring, over every provider) keys its index on
     * [GuideData.packGeneration] (iOS `indexVersion: { content.packGeneration }`): with the `test` fixture pack on,
     * `pack fixture` finds its villager; turned off, it does not, on the same model (no new search screen).
     *
     * Also iOS `ContentPackMergeTests.testWithThePackOnItsVillagerShowsByNameAndItsOverrideApplies`'s search half,
     * moved here by ASV-408: the pack villager is the entity `villager:<name>` titled by its name, never `<pack>:`.
     */
    @Test
    fun thePreparedIndexRebuildsOnAPackGeneration() = runTest(dispatcher) {
        val guideData = GuideData(
            FileGuideDataSource(GuideDataTestFiles.assetsDir), Dispatchers.Unconfined, includeFixturePacks = true,
        )
        val model = SearchViewModel(SearchProviders.all(guideData), guideData, dispatcher)
        fun villagerTitles(): List<String> = (model.state.value as? SearchState.Results)?.results?.entities
            .orEmpty().filter { it.kind == SearchKind.VILLAGER }.map { it.title }

        model.update("pack fixture")
        advanceUntilIdle()
        assertFalse(villagerTitles().contains("Pack Fixture"))
        assertEquals(1, model.buildCount)

        assertTrue(guideData.setActivePacks(listOf("test")))
        model.update("pack fixture")
        advanceUntilIdle()
        assertEquals(listOf("Pack Fixture"), villagerTitles())
        assertEquals(2, model.buildCount)
        val villagers = CoreSearchEntities(guideData).searchEntities().filter { it.kind == SearchKind.VILLAGER }
        assertTrue(villagers.any { it.id == "villager:Pack Fixture" && it.title == "Pack Fixture" })
        assertFalse(villagers.any { it.id.removePrefix("villager:").contains(":") || it.title.contains(":") })

        // The same set again moves no generation: the index is kept.
        assertFalse(guideData.setActivePacks(listOf("test")))
        model.update("pack fixture")
        advanceUntilIdle()
        assertEquals(2, model.buildCount)

        assertTrue(guideData.setActivePacks(emptyList()))
        model.update("pack fixture")
        advanceUntilIdle()
        assertFalse(villagerTitles().contains("Pack Fixture"))
        assertEquals(3, model.buildCount)
    }
}
