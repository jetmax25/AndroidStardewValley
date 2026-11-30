package com.pickledgames.stardewvalleyguide.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun entity(
    title: String,
    kind: SearchKind = SearchKind.ITEM,
    keywords: List<String> = emptyList(),
    item: String? = null,
): SearchEntity = SearchEntity(
    id = "${kind.rawValue}:$title",
    kind = kind,
    title = title,
    subtitle = null,
    keywords = keywords,
    itemId = item,
)

private fun SearchEngine.titles(query: String): List<String> = search(query).entities.map { it.title }

/**
 * Ports iOS `SearchEngineTests.swift` at `034ccf35`, lines 96-371, by name: `SearchRankingTests`,
 * the engine-level `SearchNormalisationTests` and `SearchFuzzyTests`, `SearchSynonymTests` and
 * `SearchLimitTests`. `testEditDistance` is ASV-137's (`SearchTextTest`); `RealContentSearchTests`
 * needs the real providers (ASV-139).
 */
class SearchEngineTest {

    // SearchRankingTests

    @Test
    fun exactThenPrefixThenTokenPrefixThenFuzzy() {
        val engine = SearchEngine(
            listOf(entity("Green Tea Latte"), entity("Tealeaf"), entity("Tea"), entity("Teas"), entity("Team Bean")),
            emptyList(),
        )
        // "Tea" exact; "Team Bean", "Teas", "Tealeaf" prefix, shortest first; "Green Tea Latte" a word.
        assertEquals(listOf("Tea", "Teas", "Tealeaf", "Team Bean", "Green Tea Latte"), engine.titles("tea"))
        // Four letters may carry one edit, so the words "tea" and "teas" follow the prefix.
        assertEquals(listOf("Team Bean", "Tea", "Teas", "Green Tea Latte"), engine.titles("team"))
    }

    @Test
    fun aTitleWordBeatsAKeyword() {
        val engine = SearchEngine(listOf(entity("Alpha", keywords = listOf("Quartz")), entity("Zed Quartz")), emptyList())
        assertEquals(listOf("Zed Quartz", "Alpha"), engine.titles("quartz"))
    }

    /** Equal scores, and the shorter title would win if a keyword were no lower a tier. */
    @Test
    fun anyKeywordTermDropsAResultBelowAllTitleMatches() {
        val engine = SearchEngine(listOf(entity("Bean", keywords = listOf("Red")), entity("Beanstalk Redwood")), emptyList())
        assertEquals(listOf("Beanstalk Redwood", "Bean"), engine.titles("bean red"))
    }

    @Test
    fun everyTermMustMatch() {
        val engine = SearchEngine(listOf(entity("Red Mushroom"), entity("Red Cabbage")), emptyList())
        assertEquals(listOf("Red Cabbage"), engine.titles("red cab"))
    }

    @Test
    fun termsMatchInAnyOrder() {
        val engine = SearchEngine(listOf(entity("Red Cabbage")), emptyList())
        assertEquals(1, engine.search("cabbage red").entities.size)
    }

    @Test
    fun resultsAreGroupedWhereTheirBestRowRanks() {
        val engine = SearchEngine(
            listOf(
                entity("Sam", kind = SearchKind.VILLAGER), entity("Sample", kind = SearchKind.ITEM),
                entity("Samurai", kind = SearchKind.ITEM), entity("Sam Bundle", kind = SearchKind.BUNDLE),
            ),
            emptyList(),
        )
        val results = engine.search("sam")
        // "Sam Bundle" holds the whole word, so it beats the two names that only start with it.
        assertEquals(listOf(SearchKind.VILLAGER, SearchKind.BUNDLE, SearchKind.ITEM), results.groups.map { it.kind })
        assertEquals(listOf("Sample", "Samurai"), results.groups[2].entities.map { it.title })
    }

    @Test
    fun atMostFiftyRows() {
        val entities = (0 until 80).map { entity("Stone $it") }
        assertEquals(50, SearchEngine(entities, emptyList()).search("stone").entities.size)
    }

    @Test
    fun rowsDroppedOneScreenStillFillTheFifty() {
        val shared = (0 until 40).flatMap {
            listOf(
                entity("Stone $it", kind = SearchKind.ITEM, item = "$it"),
                entity("Stone $it", kind = SearchKind.RECIPE, item = "$it"),
            )
        }
        val others = (0 until 20).map { entity("Stone ${it + 100}") }
        assertEquals(50, SearchEngine(shared + others, emptyList()).search("stone").entities.size)
    }

    @Test
    fun sameTitleDifferentItemsAreBothShown() {
        val engine = SearchEngine(
            listOf(entity("Dup", kind = SearchKind.ITEM, item = "1"), entity("Dup", kind = SearchKind.ITEM, item = "2")),
            emptyList(),
        )
        assertEquals(2, engine.search("dup").entities.size)
    }

    // SearchNormalisationTests

    private fun engine(vararg titles: String): SearchEngine = SearchEngine(titles.map { entity(it) }, emptyList())

    @Test
    fun caseIsFolded() {
        assertEquals(1, engine("Parsnip").search("PARSNIP").entities.size)
    }

    @Test
    fun diacriticsAreFoldedBothWays() {
        assertEquals(1, engine("Crème Brûlée").search("creme brulee").entities.size)
        assertEquals(1, engine("Creme").search("crème").entities.size)
    }

    /** Fixture, not content: Farmer's Lunch carries a "Farmers Lunch" alias that would hide this. */
    @Test
    fun anApostropheIsDroppedNotABreak() {
        assertEquals(1, engine("Miner's Treat").search("miners").entities.size)
        assertEquals(1, engine("Miners Treat").search("miner's").entities.size)
    }

    @Test
    fun aCurlyApostropheIsDroppedToo() {
        assertEquals(1, engine("Farmer's Lunch").search("farmer’s").entities.size)
    }

    @Test
    fun punctuationBreaksWords() {
        assertEquals(1, engine("Speed-Gro").search("gro").entities.size)
        assertEquals(1, engine("10,000 Bundle").search("000").entities.size)
    }

    @Test
    fun punctuationAloneMatchesNothing() {
        assertTrue(engine("Parsnip").search("?!.").isEmpty)
    }

    @Test
    fun fullWidthLettersFold() {
        assertEquals(
            1,
            engine("Parsnip").search("ｐａｒｓｎｉｐ").entities.size,
        )
    }

    @Test
    fun lettersOutsideLatinAreSearchable() {
        assertEquals(
            1,
            engine("Привет").search("пРИВЕТ").entities.size,
        )
        assertTrue(engine("Parsnip").search("日本語").isEmpty)
    }

    @Test
    fun anEmojiIsAWordBreakNotAWord() {
        assertTrue(engine("Parsnip").search("😀").isEmpty)
        assertEquals(1, engine("Parsnip").search("😀parsnip😀").entities.size)
        assertEquals(
            1,
            engine("Parsnip").search("parsnip 👨‍👩‍👧").entities.size,
        )
        assertTrue(engine("Parsnip").search("par😀snip").isEmpty)
    }

    @Test
    fun aPasteOfEmojiOrScriptIsNoMatchNotACrash() {
        val engine = engine("Parsnip")
        assertTrue(engine.search("😀".repeat(20_000)).isEmpty)
        assertTrue(engine.search("日本語".repeat(5_000)).isEmpty)
    }

    @Test
    fun spacesAreNotTerms() {
        assertEquals(1, engine("Parsnip").search("  parsnip   ").entities.size)
    }

    // SearchFuzzyTests

    private val fuzzyEngine = SearchEngine(
        listOf(entity("Pip"), entity("Plum"), entity("Fishing"), entity("Pufferfish"), entity("Sandfish")),
        emptyList(),
    )

    private fun titles(query: String): List<String> = fuzzyEngine.titles(query)

    @Test
    fun threeLettersGetNoEdit() {
        assertEquals(emptyList<String>(), titles("pop"))
    }

    @Test
    fun fourLettersGetOneEdit() {
        assertEquals(listOf("Plum"), titles("plam"))
        assertEquals(emptyList<String>(), titles("plax"))
    }

    @Test
    fun sevenLettersGetOneEditNotTwo() {
        assertEquals(listOf("Fishing"), titles("fishinq"))
        assertEquals(emptyList<String>(), titles("fishiqq"))
    }

    @Test
    fun eightLettersGetTwoEdits() {
        assertEquals(listOf("Sandfish"), titles("sandfiss"))
        assertEquals(listOf("Sandfish"), titles("sanxfiss"))
    }

    /**
     * Two substitutions that each swap a letter for one the word lacks differ by four letters
     * of the alphabet, which is the most two edits can change.
     */
    @Test
    fun twoEditsThatChangeFourLettersOfTheSetAreFound() {
        val engine = SearchEngine(listOf(entity("Abcdefxy")), emptyList())
        assertEquals(listOf("Abcdefxy"), engine.titles("abcdefgh"))
        val three = SearchEngine(listOf(entity("Abcdexyz")), emptyList())
        assertTrue("three substitutions are three edits", three.search("abcdefgh").isEmpty)
    }

    @Test
    fun eightLettersDoNotGetThreeEdits() {
        assertEquals(emptyList<String>(), titles("sanxfixx"))
    }

    @Test
    fun insertionAndDeletionCount() {
        assertEquals(listOf("Pufferfish"), titles("pufferfissh"))
        assertEquals(listOf("Pufferfish"), titles("pufrfish"))
    }

    @Test
    fun aOneEditWordBeatsATwoEditWord() {
        // By name alone "Aandfiss" would come first.
        val engine = SearchEngine(listOf(entity("Aandfiss"), entity("Zandfisk")), emptyList())
        assertEquals(listOf("Zandfisk", "Aandfiss"), engine.titles("sandfisk"))
    }

    /** Not an iOS case: the offset overload the engine scans packed words with agrees with the whole-array one. */
    @Test
    fun aSliceOfAPackedListMeasuresAsTheWholeWord() {
        val pairs = listOf(
            "kitten" to "sitting", "sitting" to "kitten", "ab" to "ba", "ab" to "", "abcd" to "abcdefgh",
            "saturday" to "sunday", "rosettacode" to "raisethysword", "sandfisk" to "aandfiss",
        )
        for ((a, b) in pairs) {
            val term = FuzzyTerm.of(a.toByteArray()) ?: error("no term for $a")
            val word = b.toByteArray()
            val packed = "xyz".toByteArray() + word + "qrs".toByteArray()
            assertEquals("$a -> $b", term.distance(word), term.distance(packed, 3, word.size))
        }
    }

    // SearchSynonymTests

    @Test
    fun aWholeTermIsReplaced() {
        val engine = SearchEngine(listOf(entity("Parsnip Soup")), listOf(Synonym("turnip", listOf("parsnip"))))
        assertEquals(1, engine.search("turnip soup").entities.size)
    }

    @Test
    fun aPartTermIsNot() {
        val engine = SearchEngine(listOf(entity("Parsnip")), listOf(Synonym("turnip", listOf("parsnip"))))
        assertTrue(engine.search("turn").isEmpty)
    }

    @Test
    fun aTwoWordTermMatchesTheWholeQuery() {
        val engine = SearchEngine(listOf(entity("Starfruit")), listOf(Synonym("star fruit", listOf("starfruit"))))
        assertEquals(1, engine.search("star fruit").entities.size)
    }

    @Test
    fun theTermIsNormalisedLikeAQuery() {
        val engine = SearchEngine(listOf(entity("Parsnip")), listOf(Synonym("Túrnip's", listOf("PARSNIP"))))
        assertEquals(1, engine.search("turnips").entities.size)
    }

    @Test
    fun anExpansionIsNotFuzzyButTheWordsTypedAroundItAre() {
        val engine = SearchEngine(
            listOf(entity("Parsnip Soup")),
            listOf(Synonym("turnip", listOf("parsnjp")), Synonym("root", listOf("parsnip"))),
        )
        assertTrue("an expansion is the app's spelling: no edits", engine.search("turnip").isEmpty)
        assertEquals("soop is typed: one edit allowed", 1, engine.search("root soop").entities.size)
    }

    @Test
    fun aBlankExpansionIsIgnored() {
        val engine = SearchEngine(listOf(entity("Parsnip")), listOf(Synonym("x", listOf("  ", "!!"))))
        assertTrue(engine.search("x").isEmpty)
    }

    @Test
    fun theLiteralMatchOutranksTheSameTierViaASynonym() {
        val engine = SearchEngine(listOf(entity("Beta"), entity("Zeta")), listOf(Synonym("zeta", listOf("beta"))))
        assertEquals("by name Beta would lead", listOf("Zeta", "Beta"), engine.titles("zeta"))
    }

    // SearchLimitTests: a paste costs what a sentence costs, and nothing typed can crash the index.

    private val limitEngine = SearchEngine(listOf(entity("Parsnip"), entity("Potato")), emptyList())

    @Test
    fun aWordLongerThanEveryIndexedWordIsNoMatch() {
        assertTrue(limitEngine.search("x".repeat(100)).isEmpty)
    }

    @Test
    fun aPasteIsReadUpToTheLimit() {
        val paste = "parsnip " + "x".repeat(100_000)
        assertEquals("the rest of the paste is still a term", emptyList<String>(), limitEngine.titles(paste))
    }

    @Test
    fun onlyTheFirstEightTermsAreSearched() {
        val eight = List(8) { "parsnip" }.joinToString(" ")
        assertEquals(listOf("Parsnip"), limitEngine.titles("$eight zzzzqqqq"))
    }

    @Test
    fun anEmptyIndexAnswersEmpty() {
        assertTrue(SearchEngine(emptyList(), emptyList()).search("anything").isEmpty)
    }

    @Test
    fun anEmptyQueryIsEmpty() {
        assertTrue(limitEngine.search("").isEmpty)
    }
}
