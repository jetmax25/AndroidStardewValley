package com.pickledgames.stardewvalleyguide.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ports iOS `SearchEngineTests.swift` at `034ccf35`: `testEditDistance` directly, and the
 * inputs of `SearchNormalisationTests` / `SearchFuzzyTests` checked at the token and
 * edit-distance level (their engine-level assertions belong to ASV-138).
 */
class SearchTextTest {

    private fun words(text: String): List<String> = SearchText.tokens(text).map { String(it, Charsets.UTF_8) }

    private fun distance(a: String, b: String): Int {
        val term = FuzzyTerm.of(a.toByteArray(Charsets.UTF_8)) ?: error("no term for $a")
        return term.distance(b.toByteArray(Charsets.UTF_8))
    }

    // SearchNormalisationTests

    @Test
    fun caseIsFolded() {
        assertEquals(words("Parsnip"), words("PARSNIP"))
        assertEquals(listOf("parsnip"), words("PARSNIP"))
    }

    @Test
    fun diacriticsAreFoldedBothWays() {
        assertEquals(listOf("creme", "brulee"), words("Crème Brûlée"))
        assertEquals(words("creme brulee"), words("Crème Brûlée"))
        assertEquals(words("Creme"), words("crème"))
    }

    @Test
    fun anApostropheIsDroppedNotABreak() {
        assertEquals(listOf("miners", "treat"), words("Miner's Treat"))
        assertEquals(listOf("miners"), words("miner's"))
        assertEquals(listOf("farmers"), words("Farmer's"))
        assertEquals(listOf("farmers"), words("farmerʼs"))
        assertEquals(listOf("farmers"), words("farmer`s"))
    }

    @Test
    fun aCurlyApostropheIsDroppedToo() {
        assertEquals(listOf("farmers"), words("farmer’s"))
        assertEquals(listOf("farmers"), words("farmer‘s"))
        assertEquals(listOf("farmers", "lunch"), words("Farmer's Lunch"))
    }

    @Test
    fun punctuationBreaksWords() {
        assertEquals(listOf("speed", "gro"), words("Speed-Gro"))
        assertEquals(listOf("10", "000", "bundle"), words("10,000 Bundle"))
    }

    @Test
    fun punctuationAloneIsNoToken() {
        assertTrue(SearchText.tokens("?!.").isEmpty())
    }

    @Test
    fun fullWidthLettersFold() {
        assertEquals(listOf("parsnip"), words("ｐａｒｓｎｉｐ"))
    }

    @Test
    fun lettersOutsideLatinAreKept() {
        val title = words("Привет")
        assertEquals(listOf("привет"), title)
        assertEquals(title, words("пРИВЕТ"))
        assertEquals(listOf("日本語"), words("日本語"))
    }

    @Test
    fun anEmojiIsAWordBreakNotAWord() {
        assertTrue(SearchText.tokens("😀").isEmpty())
        assertEquals(listOf("parsnip"), words("😀parsnip😀"))
        assertEquals(listOf("parsnip"), words("parsnip 👨‍👩‍👧"))
        assertEquals(listOf("par", "snip"), words("par😀snip"))
    }

    @Test
    fun aPasteOfEmojiOrScriptIsNoCrash() {
        assertTrue(SearchText.tokens("😀".repeat(20_000)).isEmpty())
        val script = SearchText.tokens("日本語".repeat(5_000))
        assertEquals(1, script.size)
        assertEquals(45_000, script[0].size)
        assertNull(FuzzyTerm.of(script[0]))
    }

    @Test
    fun spacesAreNotTerms() {
        assertEquals(listOf("parsnip"), words("  parsnip   "))
    }

    /** Outputs of Foundation's fold on macOS, recorded when this port was written. */
    @Test
    fun foldMatchesFoundation() {
        assertEquals(listOf("strasse"), words("Straße"))
        assertEquals(listOf("fish"), words("ﬁsh"))
        assertEquals(listOf("ffi"), words("ﬃ"))
        assertEquals(listOf("øre"), words("Øre"))
        assertEquals(listOf("łodz"), words("Łódź"))
        assertEquals(listOf("οδοσ"), words("ΟΔΟΣ"))
        assertEquals(listOf("istanbul"), words("İstanbul"))
        assertEquals(listOf("j"), words("ǰ"))
        assertEquals(listOf("a1"), words("Ａ１"))
        assertEquals(listOf("ア"), words("ｱ"))
        assertEquals(listOf("がぎ"), words("がぎ"))
        assertEquals(listOf("한국어"), words("한국어"))
        assertEquals(listOf("a"), words("ä⃝"))
        assertEquals(listOf("и"), words("й"))
        assertEquals(listOf("x²"), words("x²"))
        assertEquals(listOf("½"), words("½"))
        assertEquals(listOf("①"), words("①"))
    }

    // Fold edge cases where casing alone differs from Foundation (ASV-340). Expected values
    // are Swift's `folding([.diacriticInsensitive, .caseInsensitive, .widthInsensitive],
    // en_US_POSIX).lowercased()` output, measured on macOS.

    @Test
    fun capitalSharpSFoldsToSs() {
        assertEquals(listOf("ss"), words("ẞ"))
        assertEquals(listOf("strasse"), words("STRAẞE"))
        assertEquals(words("Straße"), words("STRAẞE"))
    }

    @Test
    fun dotlessIStaysDotless() {
        assertEquals(listOf("ı"), words("ı"))
        assertEquals(listOf("iı"), words("Iı"))
        assertEquals(listOf("kırmızı"), words("KIRMIZI".lowercase().replace('i', 'ı')))
    }

    @Test
    fun iotaSubscriptDropsAfterABase() {
        assertEquals(listOf("α"), words("ᾳ"))
        assertEquals(listOf("α"), words("ᾼ"))
        assertEquals(listOf("α"), words("ᾀ"))
        assertEquals(listOf("ωδη"), words("ῳδή"))
        assertEquals(listOf("α"), words("ᾳ"))
        assertEquals(listOf("ι"), words("ͅ"))
    }

    @Test
    fun aSliceScoresAsTheWholeWord() {
        val term = FuzzyTerm.of("sandfish".toByteArray(Charsets.UTF_8)) ?: error("no term")
        val packed = "xxsandfiskyy".toByteArray(Charsets.UTF_8)
        assertEquals(term.distance("sandfisk".toByteArray(Charsets.UTF_8)), term.distance(packed, 2, 8))
        assertEquals(1, term.distance(packed, 2, 8))
    }

    // SearchFuzzyTests

    @Test
    fun threeLettersGetNoEdit() {
        assertEquals(0, FuzzyRule.allowedEdits(3))
        assertEquals(0, FuzzyRule.allowedEdits(1))
        assertEquals(1, distance("pop", "pip"))
    }

    @Test
    fun fourLettersGetOneEdit() {
        assertEquals(1, FuzzyRule.allowedEdits(4))
        assertEquals(1, distance("plam", "plum"))
        assertEquals(2, distance("plax", "plum"))
    }

    @Test
    fun sevenLettersGetOneEditNotTwo() {
        assertEquals(1, FuzzyRule.allowedEdits(7))
        assertEquals(1, distance("fishinq", "fishing"))
        assertEquals(2, distance("fishiqq", "fishing"))
    }

    @Test
    fun eightLettersGetTwoEdits() {
        assertEquals(2, FuzzyRule.allowedEdits(8))
        assertEquals(2, FuzzyRule.allowedEdits(64))
        assertEquals(1, distance("sandfiss", "sandfish"))
        assertEquals(2, distance("sanxfiss", "sandfish"))
        assertEquals(3, distance("sanxfixx", "sandfish"))
    }

    @Test
    fun twoEditsThatChangeFourLettersOfTheSet() {
        assertEquals(2, distance("abcdefgh", "abcdefxy"))
        assertEquals(3, distance("abcdefgh", "abcdexyz"))
    }

    @Test
    fun insertionAndDeletionCount() {
        assertEquals(1, distance("pufferfissh", "pufferfish"))
        assertEquals(2, distance("pufrfish", "pufferfish"))
    }

    @Test
    fun editDistance() {
        assertEquals(0, distance("kitten", "kitten"))
        assertEquals(1, distance("kitten", "sitten"))
        assertEquals(3, distance("kitten", "sitting"))
        assertEquals("symmetric", 3, distance("sitting", "kitten"))
        assertEquals("a swap is two edits", 2, distance("ab", "ba"))
        assertEquals(2, distance("ab", ""))
        assertEquals(4, distance("abcd", "abcdefgh"))
        assertEquals(3, distance("saturday", "sunday"))
        assertEquals(8, distance("rosettacode", "raisethysword"))
        val sixtyFour = "ab".repeat(32)
        assertEquals("the widest term a comparison takes", 0, distance(sixtyFour, sixtyFour))
        assertEquals(1, distance(sixtyFour, "b" + sixtyFour.drop(1)))
        assertNull(FuzzyTerm.of(ByteArray(65) { 0x61 }))
        assertNull(FuzzyTerm.of(ByteArray(0)))
    }
}
