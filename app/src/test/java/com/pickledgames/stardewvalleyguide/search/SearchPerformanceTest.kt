package com.pickledgames.stardewvalleyguide.search

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A seeded generator, as iOS's: the corpus is the same every run. */
private class Generator(private var state: Long) {
    fun next(below: Int): Int {
        state = state * 6364136223846793005L + 1442695040888963407L
        return ((state ushr 33) % below).toInt()
    }
}

private const val WHOLE_ALPHABET = "abcdefghijklmnopqrstuvwxyz"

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

/**
 * Port of iOS `testFiftyRepresentativeQueriesStayUnderBudget` (`SearchPerformanceTests.swift`
 * at `034ccf35`, lines 100 and 112-138): a corpus padded past 2,500 entities, the same 50
 * queries, each the worst of 3 runs, under 100 ms after one untimed warm-up pass over all 50
 * (the JVM compiles hot code on first use; iOS runs native code from the start).
 *
 * The real providers arrive in ASV-139, so the corpus starts from the committed tables'
 * items, villagers, standard bundles and museum entries, shaped as iOS's pipeline entities,
 * with the committed `Synonyms.json`.
 */
class SearchPerformanceTest {

    private fun content(): Pair<List<SearchEntity>, List<Synonym>> = runBlocking {
        val data: GuideData = GuideDataTestFiles.guideData()
        val entities = data.items().rows.map {
            SearchEntity("item:${it.id}", SearchKind.ITEM, it.name, it.category, it.aliases, it.id)
        } + data.villagers().rows.map {
            SearchEntity("villager:${it.name}", SearchKind.VILLAGER, it.name, null, emptyList(), null)
        } + data.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }.map {
            SearchEntity("bundle:${it.id}", SearchKind.BUNDLE, it.name, it.room, listOf(it.room, "Community Center"), null)
        } + data.museum().rows.map {
            SearchEntity("museum:${it.id}", SearchKind.MUSEUM, it.name, it.kind, listOf(it.kind, "Museum"), it.itemId)
        }
        @Suppress("UNCHECKED_CAST")
        val synonyms = data.untypedTable("Synonyms.json").rows.map {
            Synonym(it["term"] as String, it["expansions"] as List<String>)
        }
        entities to synonyms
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

        for (query in queries) engine.search(query)

        var slowest = "" to 0.0
        for (query in queries) {
            val time = timed(query, engine)
            if (time > slowest.second) slowest = query to time
            assertTrue("$query took $time ms", time < BUDGET_MS)
        }
        println("PERF representative corpus=${engine.entityCount} slowest=${slowest.first} ms=${slowest.second}")
    }

    private companion object {
        const val BUDGET_MS = 100.0
    }
}
