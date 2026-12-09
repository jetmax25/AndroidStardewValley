package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * Android only (ASV-498): one read may hold at most [SaveXmlReader.MAX_ELEMENT_NAMES] distinct element names and
 * processing-instruction targets together, through the header read, the snapshot and the `SaveGameInfo` preview. The JVM cannot see what the bound guards (Android's
 * JNI global-reference table, which each distinct element name fills by one, and its 128-bucket intern table); the
 * emulator run in the ticket does. These tests pin the bound itself: where it falls, what counts, and that it is per
 * read.
 */
class SaveElementNamesRulesTest {
    private val max = SaveXmlReader.MAX_ELEMENT_NAMES

    /**
     * A farm file whose required fields come after [filler] (line 4, the fields on line 5), so a read that returns them
     * has read it all; [last], when given, is a line of its own after the fields (line 6).
     */
    private fun farm(filler: String, last: String? = null): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<SaveGame xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">\n" +
            "<player><name>Ann</name><farmName>Elm</farmName><money>5</money>" +
            "<totalMoneyEarned>50</totalMoneyEarned><UniqueMultiplayerID>42</UniqueMultiplayerID></player>\n" +
            filler +
            "\n<currentSeason>fall</currentSeason><dayOfMonth>5</dayOfMonth><year>1</year>" +
            "<whichFarm>0</whichFarm><gameVersion>1.6.15</gameVersion>\n" + (last?.let { "$it\n" } ?: "") + "</SaveGame>"

    /** A `SaveGameInfo` file, the same way: [filler] on line 3, the fields on line 4, [last] on line 5. */
    private fun info(filler: String, last: String? = null): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<Farmer>\n" +
            filler +
            "\n<name>Ann</name><farmName>Elm</farmName><money>5</money><dayOfMonthForSaveGame>5</dayOfMonthForSaveGame>" +
            "<seasonForSaveGame>2</seasonForSaveGame><yearForSaveGame>1</yearForSaveGame>\n" + (last?.let { "$it\n" } ?: "") +
            "</Farmer>"

    /** The distinct element names a document holds, as written. */
    private fun distinctNames(text: String): Int =
        Regex("<([A-Za-z_][^\\s/>]*)").findAll(text).map { it.groupValues[1] }.toSet().size

    /** [count] distinct leaf names on one line, each written [times] times. */
    private fun leaves(count: Int, times: Int = 1, name: (Int) -> String = { "e$it" }): String {
        val text = StringBuilder()
        repeat(times) { for (i in 0 until count) text.append('<').append(name(i)).append("/>") }
        return text.toString()
    }

    /** [count] distinct processing instructions on one line, targets `p0`, `p1`, … (or [name]). */
    private fun pis(count: Int, name: (Int) -> String = { "p$it" }): String {
        val text = StringBuilder()
        for (i in 0 until count) text.append("<?").append(name(i)).append(" ?>")
        return text.toString()
    }

    private fun stream(text: String) = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))

    private fun header(text: String): SaveHeader = SaveFolderReader.read(stream(text), null)

    private fun snapshot(text: String): SaveSnapshot = SaveFolderReader.snapshot(stream(text), null)

    private fun preview(text: String): SavePreview = SaveFolderReader.preview(stream(text))

    private fun <T> parseError(body: () -> T): SaveParseError? =
        try {
            body()
            null
        } catch (e: SaveParseError) {
            e
        }

    private val expectedPreview = SavePreview("Ann", "Elm", 5, 5, SaveSeason.FALL, 1)

    /** How many filler names bring [document] (called with no filler) to exactly the bound. */
    private fun fillerToTheBound(document: (String) -> String): Int = max - distinctNames(document(""))

    @Test
    fun aFileAtTheBoundReadsThroughEveryRead() {
        val farm = farm(leaves(fillerToTheBound(::farm)))
        assertEquals(max, distinctNames(farm))
        assertEquals("Ann", header(farm).farmerName)
        assertEquals("1.6.15", header(farm).gameVersion)
        assertEquals(header(farm), snapshot(farm).header)
        val info = info(leaves(fillerToTheBound(::info)))
        assertEquals(max, distinctNames(info))
        assertEquals(expectedPreview, preview(info))
    }

    /**
     * The one name over the bound is the document's last new name and sits alone on its line (6 in the farm file, 5 in
     * the info), where the refusal is reported.
     */
    @Test
    fun oneNameOverTheBoundIsMalformedThroughEveryRead() {
        val farm = farm(leaves(fillerToTheBound(::farm)), last = "<over/>")
        assertEquals(max + 1, distinctNames(farm))
        assertEquals(SaveParseError.MalformedXml(6), parseError { header(farm) })
        assertEquals(SaveParseError.MalformedXml(6), parseError { snapshot(farm) })
        val info = info(leaves(fillerToTheBound(::info)), last = "<over/>")
        assertEquals(max + 1, distinctNames(info))
        assertEquals(SaveParseError.MalformedXml(5), parseError { preview(info) })
    }

    /** Row a of the ticket (52,000 and 60,000 distinct names): refused on the JVM too, long before Android's table fills. */
    @Test
    fun aFloodOfDistinctNamesIsMalformed() {
        for (count in listOf(52_000, 60_000)) {
            val error = parseError { header(farm(leaves(count))) }
            assertTrue("$count: $error", error is SaveParseError.MalformedXml)
            assertTrue("$count: $error", parseError { preview(info(leaves(count))) } is SaveParseError.MalformedXml)
        }
    }

    /** Only distinct names count: 60 elements per name still read at the bound. */
    @Test
    fun aRepeatedNameCountsOnce() {
        val farm = farm(leaves(fillerToTheBound(::farm), times = 60))
        assertEquals(max, distinctNames(farm))
        assertEquals("Ann", snapshot(farm).header.farmerName)
    }

    /**
     * A name counts as written, prefix included, because that is what Android interns: `p:e1` and `e1` are two names
     * though their local names are one.
     */
    @Test
    fun aPrefixedNameCountsAsItIsWritten() {
        val half = fillerToTheBound(::farm) / 2
        val both = leaves(half) + leaves(half) { "p:e$it" }
        val atBound = farm(both + leaves(fillerToTheBound(::farm) - 2 * half) { "q$it" })
        assertEquals(max, distinctNames(atBound))
        assertEquals("Ann", header(atBound).farmerName)
        val error = parseError { header(farm(both + leaves(fillerToTheBound(::farm) - 2 * half + 1) { "q$it" })) }
        assertTrue("$error", error is SaveParseError.MalformedXml)
    }

    /** The bound is per read: reads at the bound, one after another and with different names, all read. */
    @Test
    fun theBoundIsPerRead() {
        val count = fillerToTheBound(::farm)
        for (round in 0 until 3) {
            val farm = farm(leaves(count) { "r${round}_$it" })
            assertEquals("round $round", "Ann", header(farm).farmerName)
            assertEquals("round $round", "Ann", snapshot(farm).header.farmerName)
        }
    }

    /**
     * Row a's shape with processing instructions (review of #278): Android interns every PI target in the same table
     * as element names, so 52,000 distinct targets are refused through every read, as on the emulator.
     */
    @Test
    fun aFloodOfProcessingInstructionTargetsIsMalformedThroughEveryRead() {
        val farm = farm(pis(52_000))
        assertTrue("${parseError { header(farm) }}", parseError { header(farm) } is SaveParseError.MalformedXml)
        assertTrue("${parseError { snapshot(farm) }}", parseError { snapshot(farm) } is SaveParseError.MalformedXml)
        val info = info(pis(52_000))
        assertTrue("${parseError { preview(info) }}", parseError { preview(info) } is SaveParseError.MalformedXml)
    }

    /** A processing instruction is counted, not refused: one in the prolog and a few in the body still read. */
    @Test
    fun aFewProcessingInstructionsStillRead() {
        val farm = farm(pis(3)).replaceFirst("?>\n", "?>\n<?pi x?>\n")
        assertTrue(farm.contains("<?pi x?>"))
        assertEquals("Ann", header(farm).farmerName)
        assertEquals("Ann", snapshot(farm).header.farmerName)
        assertEquals(expectedPreview, preview(info(pis(3))))
    }

    /**
     * Element names and PI targets share one budget, because they share Android's one table: half of each reads at
     * the bound, and one more target, last on its line, is refused there (line 6 in the farm file, 5 in the info).
     */
    @Test
    fun elementNamesAndProcessingInstructionTargetsShareOneBound() {
        val farmRoom = fillerToTheBound(::farm)
        val farmMixed = leaves(farmRoom / 2) + pis(farmRoom - farmRoom / 2)
        assertEquals("Ann", header(farm(farmMixed)).farmerName)
        assertEquals("Ann", snapshot(farm(farmMixed)).header.farmerName)
        assertEquals(SaveParseError.MalformedXml(6), parseError { header(farm(farmMixed, last = "<?over ?>")) })
        assertEquals(SaveParseError.MalformedXml(6), parseError { snapshot(farm(farmMixed, last = "<?over ?>")) })
        val infoRoom = fillerToTheBound(::info)
        val infoMixed = leaves(infoRoom / 2) + pis(infoRoom - infoRoom / 2)
        assertEquals(expectedPreview, preview(info(infoMixed)))
        assertEquals(SaveParseError.MalformedXml(5), parseError { preview(info(infoMixed, last = "<?over ?>")) })
    }

    /** Counts [SaveXmlReader.releaseParsers] calls while [body] runs, then puts the real one back. */
    private fun releases(body: () -> Unit): Int {
        val real = SaveXmlReader.releaseParsers
        var calls = 0
        SaveXmlReader.releaseParsers = { calls++ }
        try {
            body()
        } finally {
            SaveXmlReader.releaseParsers = real
        }
        return calls
    }

    /**
     * Review of #278: a read past [SaveXmlReader.RELEASE_AFTER_NAMES] interned names asks for its parser to be
     * finalized once it ends, whether it read or was refused; a read at that count or under it does not (Android
     * releases interned names only when the parser is finalized; the emulator run shows the abort without it).
     */
    @Test
    fun aReadPastTheReleaseCountReleasesItsParser() {
        val release = SaveXmlReader.RELEASE_AFTER_NAMES
        val atRelease = farm(leaves(release - distinctNames(farm(""))))
        assertEquals(release, distinctNames(atRelease))
        assertEquals(0, releases { header(atRelease) })
        val pastRelease = farm(leaves(release - distinctNames(farm("")) + 1))
        assertEquals(1, releases { header(pastRelease) })
        assertEquals(1, releases { snapshot(pastRelease) })
        assertEquals(1, releases { assertEquals(expectedPreview, preview(info(pis(release)))) })
        assertEquals(1, releases { assertTrue(parseError { header(farm(pis(52_000))) } is SaveParseError.MalformedXml) })
        assertEquals(0, releases { SaveFolderReader.read(stream(farm("")), null) })
    }

    /**
     * The floor and the ceiling the ticket asks for. Floor: 8 to 10 times the distinct element names counted in two
     * real saves (808 and 981; review of #278). Ceiling: a read holds at most one name over the element and PI bound,
     * one attribute name over its bound and one text-buffer reference; three unfinalized parsers fit ART's
     * 51,200-entry table with about 26,000 to spare, and six only if the app holds under about 1,600 of its own.
     */
    @Test
    fun theBoundHasItsFloorAndItsCeiling() {
        assertTrue(max >= 8 * 981)
        val perRead = (max + 1) + (SaveXmlReader.MAX_ATTRIBUTES + 1) + 1
        assertTrue(3 * perRead + 26_000 <= 51_200)
        assertTrue(6 * perRead + 1_600 <= 51_200)
    }

    /** The i-th of the names that share one `String.hashCode`: each pair is `Aa` or `BB`. */
    private fun colliding(i: Int): String {
        val name = StringBuilder("N")
        for (bit in 12 downTo 0) name.append(if ((i shr bit) and 1 == 1) "BB" else "Aa")
        return name.toString()
    }

    /**
     * Row b of the ticket, as far as the JVM can show it: the reader's own set of names stays linear when every name
     * at the bound has the same hash (about 300,000 elements here). The cost on Android's intern table is measured on
     * the emulator.
     */
    @Test(timeout = 20_000)
    fun collidingNamesAtTheBoundReadInLinearTime() {
        val count = fillerToTheBound(::farm)
        assertEquals(1, (0 until count).map { colliding(it).hashCode() }.toSet().size)
        val farm = farm(leaves(count, times = 36, name = ::colliding))
        assertEquals(max, distinctNames(farm))
        assertTrue(farm.length > 8_000_000)
        val read = snapshot(farm)
        assertEquals("Ann", read.header.farmerName)
        assertEquals(1, read.header.year)
    }
}
