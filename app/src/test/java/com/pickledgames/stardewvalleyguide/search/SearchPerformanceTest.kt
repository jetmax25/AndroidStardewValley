package com.pickledgames.stardewvalleyguide.search

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** A seeded generator, as iOS's: the corpus is the same every run. */
private class Generator(private var state: Long) {
    fun next(below: Int): Int {
        state = state * 6364136223846793005L + 1442695040888963407L
        return ((state ushr 33) % below).toInt()
    }
}

private const val WHOLE_ALPHABET = "abcdefghijklmnopqrstuvwxyz"

/**
 * A small alphabet is the worst one: every word shares letters with every query, so nothing short of the edit
 * distance rules a word out.
 */
private const val WORST_ALPHABET = "aeinrst"

/** Words are 8 to 10 bytes, so a 9-byte term reaches every one of them at 2 edits. */
private val paddedWordLengths = 8..10

private fun word(length: Int, generator: Generator, alphabet: String): String =
    String(CharArray(length) { alphabet[generator.next(alphabet.length)] })

private fun padded(real: List<SearchEntity>, total: Int, alphabet: String): List<SearchEntity> {
    val generator = Generator(125)
    val padding = (real.size until maxOf(real.size, total)).map { index ->
        val words = List(6) {
            val count = paddedWordLengths.last - paddedWordLengths.first + 1
            word(paddedWordLengths.first + generator.next(count), generator, alphabet)
        }
        SearchEntity(
            id = "synthetic:$index",
            kind = SearchKind.ITEM,
            title = words.subList(0, 4).joinToString(" "),
            subtitle = null,
            keywords = words.subList(4, 6),
            itemId = null,
        )
    }
    return real + padding
}

private class Shape(val name: String, val queries: List<String>)

/** A query of every shape, built against a corpus's own alphabet. */
private fun shapes(alphabet: String): List<Shape> {
    val generator = Generator(7)
    fun miss(length: Int) = word(length, generator, alphabet)
    val nine = List(8) { miss(9) }
    return listOf(
        Shape("one letter", WHOLE_ALPHABET.map { it.toString() }),
        Shape("two letters", listOf("ca", "st", "pa", "re", "ma", "se", "an", "er")),
        Shape("prefix", listOf("pars", "stard", "cauli", "ancie", "aban")),
        Shape("exact", listOf("catfish", "abigail", "parsnip", "pufferfish", "vault")),
        Shape("typo 4-7", listOf("catfsh", "abigal", "parsip", "pumkin", "melom")),
        Shape("typo 8+", listOf("pufferfsh", "cauliflowr", "sandfissh", "stardrp tea", "amaranthh")),
        Shape("two words", listOf("farmers lunch", "red cabbage", "rain totem", "ancient fruit", "warp totem")),
        Shape("synonym", listOf("cc", "totem", "puffer", "mayo", "jojamart")),
        Shape("no match, short", listOf("qz", "zx", "qqq", "zzz")),
        Shape("no match, long", listOf(miss(9), miss(12), miss(20), miss(40), miss(128))),
        Shape("one 9-byte term", listOf(nine[0], nine[1], nine[2])),
        Shape("eight 9-byte terms", listOf(nine.joinToString(" "))),
        Shape("broad then miss", listOf("a e i o u s t " + nine[0])),
        Shape("paste", listOf((nine.joinToString(" ") + " ").repeat(2_000))),
    )
}

/**
 * The query the engine's limits make worst, and a table that makes it so: 8 distinct terms of 9 bytes, the most fuzzy
 * scans a query can start, each at the widest edit limit over a word length every padded word is in reach of, then a
 * synonym for every term, up to the variant limit, so the intersection runs for every rewrite too.
 */
private fun worstQuery(alphabet: String): Pair<String, List<Synonym>> {
    val generator = Generator(99)
    val terms = List(SearchEngine.MAX_QUERY_TERMS) { word(9, generator, alphabet) }
    val synonyms = terms.map { term ->
        Synonym(term, List(3) { List(4) { word(9, generator, alphabet) }.joinToString(" ") })
    }
    return terms.joinToString(" ") to synonyms
}

private fun timed(query: String, engine: SearchEngine, repeats: Int = 3): Double {
    var worst = 0.0
    repeat(repeats) {
        val start = System.nanoTime()
        val results = engine.search(query)
        val elapsed = (System.nanoTime() - start) / 1e6
        assertNotNull(results)
        worst = maxOf(worst, elapsed)
    }
    return worst
}

/**
 * The median of 3 runs: the every-shape test holds this to the limit, where iOS takes the worst, so one GC pause or
 * a CPU-steal spike on a shared CI runner does not fail the build while a slower algorithm still does.
 */
private fun timedMedian(query: String, engine: SearchEngine): Double {
    val runs = List(3) {
        val start = System.nanoTime()
        assertNotNull(engine.search(query))
        (System.nanoTime() - start) / 1e6
    }
    return runs.sorted()[1]
}

/** One untimed pass first: the JVM compiles hot code on first use, where iOS runs native code from the start. */
private fun warmUp(engine: SearchEngine, queries: List<String>) {
    for (query in queries) engine.search(query)
}

/**
 * Port of iOS `SearchPerformanceTests` (`Packages/SearchFeature/Tests/SearchFeatureTests/SearchPerformanceTests.swift`
 * at `034ccf35`) over the real providers ([CoreSearchEntities]), with the iOS limits. Each timed engine first gets
 * one untimed warm-up pass over the queries it is timed on. The keystroke-to-rows test belongs with the search
 * screen, not here.
 */
class SearchPerformanceTest {

    private fun content(): Pair<List<SearchEntity>, List<Synonym>> = runBlocking {
        val content = CoreSearchEntities(GuideDataTestFiles.guideData())
        content.searchEntities() to content.synonyms()
    }

    /**
     * iOS `testFiftyRepresentativeQueriesStayUnderBudget`: real providers padded past 2,500, 50 representative
     * queries, each the worst of 3 runs.
     */
    @Test
    fun fiftyRepresentativeQueriesStayUnderBudget() {
        val (real, synonyms) = content()
        val corpus = padded(real, 2_500, WHOLE_ALPHABET)
        assertTrue(corpus.size >= 2_500)
        val engine = SearchEngine(corpus, synonyms)
        assertTrue(engine.entityCount >= 2_000)

        val queries = listOf(
            "a", "b", "c", "m", "p", "s", "t", "w", "z", "e",
            "ca", "pa", "st", "ab", "red", "cat", "abi", "pars", "stard", "cauli",
            "pufferfsh", "catfsh", "abigal", "cauliflowr", "parsip", "pumkin", "strawbery", "blackbery",
            "sandfissh", "stardrp", "farmers lunch", "red cabbage", "rain totem", "ancient fruit", "joja cola",
            "wild horseradish", "fried egg", "pale ale", "goat cheese", "maple syrup",
            "cc", "puffer", "mayo", "jojamart", "totem", "zzzzqqqq", "qqqqqqqqqqqq", "abcdefghijkl",
            "community center", "a b c d e f g h",
        )
        assertEquals(50, queries.size)
        warmUp(engine, queries)

        var slowest = "" to 0.0
        for (query in queries) {
            val time = timed(query, engine)
            if (time > slowest.second) slowest = query to time
            assertTrue("$query took $time ms", time < BUDGET_MS)
        }
        println("PERF representative corpus=${engine.entityCount} slowest=${slowest.first} ms=${slowest.second}")
    }

    /**
     * iOS `testEveryShapeOfQueryAtEveryCorpus`: every shape of query, at each corpus size, on the favourable corpus
     * and the adversarial one, plus the query the limits make worst. Sizes up to 2,500 are held to the budget; 5,000
     * is measured only. Each query is held by its median of 3 runs ([timedMedian]), not iOS's worst.
     */
    @Test
    fun everyShapeOfQueryAtEveryCorpus() {
        val (real, synonyms) = content()
        var worst = "" to 0.0
        for ((name, alphabet) in listOf("letters" to WHOLE_ALPHABET, "adversarial" to WORST_ALPHABET)) {
            for (size in listOf(real.size, 2_500, 5_000)) {
                val corpus = padded(real, size, alphabet)
                val engine = SearchEngine(corpus, synonyms)
                val shapes = shapes(alphabet)
                warmUp(engine, shapes.flatMap { it.queries })
                for (shape in shapes) {
                    val time = shape.queries.maxOf { timedMedian(it, engine) }
                    println("PERF corpus=$name/$size shape=${shape.name} ms=$time")
                    if (size <= 2_500) assertTrue("$name/$size ${shape.name} took $time ms", time < BUDGET_MS)
                    if (time > worst.second) worst = "$name/$size ${shape.name}" to time
                }

                val (query, derivedSynonyms) = worstQuery(alphabet)
                val synonymous = SearchEngine(corpus, derivedSynonyms)
                warmUp(synonymous, listOf(query))
                val time = timedMedian(query, synonymous)
                println("PERF corpus=$name/$size shape=derived worst ms=$time")
                if (size <= 2_500) assertTrue("$name/$size derived worst took $time ms", time < DERIVED_BUDGET_MS)
                if (time > worst.second) worst = "$name/$size derived worst" to time
            }
        }
        println("PERF worst ${worst.first} ms=${worst.second}")
    }

    /**
     * iOS `testDerivedWorstOnEfficiencyCores`: the derived worst query on a background-priority thread, the closest a
     * JVM gets to iOS's background QoS (efficiency cores). Measured, not asserted, as on iOS.
     */
    @Test
    fun derivedWorstOnEfficiencyCores() {
        val (real, _) = content()
        val corpus = padded(real, 2_500, WORST_ALPHABET)
        val (query, synonyms) = worstQuery(WORST_ALPHABET)
        val engine = SearchEngine(corpus, synonyms)
        val failure = AtomicReference<Throwable?>()
        val thread = Thread {
            try {
                warmUp(engine, listOf(query))
                val time = timed(query, engine, repeats = 10)
                println("PERF background-priority derived worst corpus=${engine.entityCount} ms=$time")
            } catch (error: Throwable) {
                failure.set(error)
            }
        }
        thread.priority = Thread.MIN_PRIORITY
        thread.start()
        thread.join(TimeUnit.SECONDS.toMillis(120))
        assertTrue("measurement did not finish in 120 s", !thread.isAlive)
        failure.get()?.let { throw it }
    }

    /**
     * iOS `testColdBuild`: what the first use pays, reading the tables and building the index, which a warm figure
     * hides. It runs when the field takes focus, not on a key. Measured, not asserted, as on iOS.
     */
    @Test
    fun coldBuild() {
        var start = System.nanoTime()
        val (entities, synonyms) = content()
        println("PERF cold read tables entities=${entities.size} ms=${(System.nanoTime() - start) / 1e6}")
        for (size in listOf(entities.size, 2_500, 5_000)) {
            val corpus = padded(entities, size, WHOLE_ALPHABET)
            start = System.nanoTime()
            val engine = SearchEngine(corpus, synonyms)
            val build = (System.nanoTime() - start) / 1e6
            assertEquals(corpus.size, engine.entityCount)
            println("PERF cold build index corpus=${corpus.size} ms=$build")
        }
    }

    private companion object {
        /** iOS `SearchPerformanceTests.budget` (P1-4). */
        const val BUDGET_MS = 100.0

        /**
         * iOS's Release `derivedBudget` (= [BUDGET_MS]), not its 250 ms Debug one: after the warm-up pass the JVM runs
         * JIT-compiled code, nearer an optimised build than iOS's unoptimised Debug.
         */
        const val DERIVED_BUDGET_MS = 100.0
    }
}
