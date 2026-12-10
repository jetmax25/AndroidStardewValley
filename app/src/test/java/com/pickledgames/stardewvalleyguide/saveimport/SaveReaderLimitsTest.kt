package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.io.InputStream
import java.nio.charset.Charset

/**
 * ASV-548 (BACKLOG 14.1.1, 14.1.2), Android only: iOS has no such bound, so no iOS test is ported. The byte ceiling
 * ([SaveXmlReader.MAX_FARM_BYTES]), the kept-entry ceiling ([SaveProgressCollector.MAX_KEPT_ENTRIES]), an
 * `OutOfMemoryError` shown as "Save too large", and the token bound ([SaveXmlReader.MAX_TOKEN_UNITS], markup and
 * references in text) with its scanner's quotes, comments, CDATA, processing instructions, references and UTF-16
 * code units.
 */
class SaveReaderLimitsTest {
    @get:Rule
    val directory = TemporaryFolder()

    private val bed = SaveImportTestBed()

    @After
    fun close() = bed.close()

    // The byte ceiling

    /**
     * A well-formed save shape of `MAX_FARM_BYTES + 1` bytes, generated as it is read (never held whole), is refused;
     * the 10 MB fixture reads to pc16's own snapshot.
     */
    @Test(timeout = 120_000)
    fun aFarmFilePastTheByteCeiling_isRefusedAsTooLarge() {
        val past = GeneratedSave(
            head = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<SaveGame><locations>",
            unit = "<GameLocation><name>Filler</name><objects><item><key>1</key></item></objects></GameLocation>\n",
            tail = "</locations></SaveGame>",
            total = SaveXmlReader.MAX_FARM_BYTES + 1,
        )
        assertEquals(SaveParseError.TooLarge, parseError { SaveFolderReader.readFarmFile(past, SaveProgressCollector()) })
        assertEquals("the generator wrote past the ceiling", SaveXmlReader.MAX_FARM_BYTES + 1, past.length)

        val tenMegabytes = SaveFixtures.tenMegabyteFarm(directory.root)
        assertEquals(
            SaveFixtures.snapshot("pc16.farm"),
            SaveFolderReader.snapshot(openFarm = { FileInputStream(tenMegabytes) }, openSaveGameInfo = null),
        )
    }

    // The kept-entry ceiling

    /**
     * pc16 with `<string>` entries added to the host's `mailReceived` until the read keeps exactly
     * [SaveProgressCollector.MAX_KEPT_ENTRIES] entries reads; one more is refused. The fixtures keep a tiny fraction.
     */
    @Test
    fun moreKeptEntriesThanTheCeiling_isRefusedAsTooLarge() {
        val pc16 = SaveFixtures.text("pc16.farm")
        val base = kept(pc16)
        val tenMegabytes = kept(SaveFixtures.tenMegabyteFarm(directory.root).readText())
        val coop = kept(SaveFixtures::class.java.getResourceAsStream("/saves/coop16/coop16")!!.use { it.readBytes() }
            .toString(Charsets.UTF_8))
        // Pinned (review of #306): pc16's items, list entries and item leaves all count, so dropping any one kind of
        // count changes this.
        assertEquals("pc16 keeps its items, list entries and item leaves", 96, base)
        assertEquals("the 10 MB fixture keeps pc16's entries", base, tenMegabytes)
        // Review of #306: the ceiling is 10,000 a player for the host and 64 farmhands; coop16's three players keep
        // a tiny fraction of even one player's share.
        assertEquals(650_000, SaveProgressCollector.MAX_KEPT_ENTRIES)
        assertTrue("coop16 keeps $coop, pc16 $base", coop * 10 < SaveProgressCollector.MAX_KEPT_ENTRIES_PER_PLAYER)

        val atCeiling = withMail(pc16, SaveProgressCollector.MAX_KEPT_ENTRIES - base)
        assertEquals(SaveProgressCollector.MAX_KEPT_ENTRIES, kept(atCeiling))
        val past = withMail(pc16, SaveProgressCollector.MAX_KEPT_ENTRIES - base + 1)
        assertEquals(SaveParseError.TooLarge, parseError { kept(past) })
    }

    /** What a read of [text] with the collector keeps. */
    private fun kept(text: String): Int {
        val collector = SaveProgressCollector()
        SaveFolderReader.readFarmFile(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)), collector)
        return collector.keptEntryCount
    }

    /** [text] with [count] more `<string>` entries in the host's `mailReceived` (its first). */
    private fun withMail(text: String, count: Int): String {
        val open = "<mailReceived>"
        val at = text.indexOf(open) + open.length
        assertTrue(at > open.length)
        val mail = buildString { for (index in 0 until count) append("<string>mail$index</string>") }
        return text.substring(0, at) + mail + text.substring(at)
    }

    /**
     * One `fishCaught` item whose `value/ArrayOfInt` leaves fill the ceiling: every leaf a rule reads counts, as well as
     * the item, so one leaf more than the ceiling allows is refused.
     */
    @Test
    fun anItemFullOfKeptLeaves_isRefusedAsTooLarge() {
        val pc16 = SaveFixtures.text("pc16.farm")
        val room = SaveProgressCollector.MAX_KEPT_ENTRIES - kept(pc16) - 1 // the item itself counts one
        assertEquals(SaveProgressCollector.MAX_KEPT_ENTRIES, kept(withFish(pc16, room)))
        assertEquals(SaveParseError.TooLarge, parseError { kept(withFish(pc16, room + 1)) })
    }

    /** [text] with one more host `fishCaught` item holding [count] `int` leaves. */
    private fun withFish(text: String, count: Int): String {
        val open = "<fishCaught>"
        val at = text.indexOf(open) + open.length
        assertTrue(at > open.length)
        val item = buildString {
            append("<item><key><string>(O)999</string></key><value><ArrayOfInt>")
            for (index in 0 until count) append("<int>1</int>")
            append("</ArrayOfInt></value></item>")
        }
        return text.substring(0, at) + item + text.substring(at)
    }

    // Out of memory

    /** A read that throws `OutOfMemoryError` is shown as "Save too large", not a crash. */
    @Test
    fun anOutOfMemoryRead_showsTheTooLargeMessage() =
        bed.onMain {
            val model = bed.model(bed.dependencies().copy(read = { throw OutOfMemoryError("test") }))
            model.handlePicked(Result.success(SaveImportTestBed.folder))?.join()
            assertEquals(
                SaveImportPhase.Failed("Save too large", "This save is too large for the app to read."),
                model.state.value.phase,
            )
            assertEquals(
                "Save too large" to "This save is too large for the app to read.",
                SaveImportModel.message(SaveParseError.TooLarge),
            )
        }

    // The token bound (markup, and references in text)

    /** A 4 MB attribute value, comment, CDATA section and processing instruction: each refused within 2 s. */
    @Test(timeout = 60_000)
    fun aMarkupTokenPastTheCeiling_isRefusedAsMalformed() {
        val big = "x".repeat(FOUR_MEGABYTES)
        for ((case, body) in listOf(
            "attribute" to "<x a=\"$big\"/>",
            "comment" to "<!--$big-->",
            "CDATA" to "<x><![CDATA[$big]]></x>",
            "processing instruction" to "<?pi $big?>",
        )) {
            val start = System.nanoTime()
            val error = parseError { read(document(body)) }
            val elapsed = (System.nanoTime() - start) / 1e9
            assertEquals(case, SaveParseError.MalformedXml(2), error)
            assertTrue("$case refused in $elapsed s", elapsed < 2)
        }
    }

    /** A 4 MB text node outside any path a rule reads is not a token: it reads, in well under 2 s. */
    @Test(timeout = 60_000)
    fun aMultiMegabyteTextNode_readsInLinearTime() {
        val start = System.nanoTime()
        val result = read(document("<junk>${"x".repeat(FOUR_MEGABYTES)}</junk>"))
        val elapsed = (System.nanoTime() - start) / 1e9
        assertEquals("SaveGame", result.root)
        assertTrue("read in $elapsed s", elapsed < 2)
    }

    /** `a>a>…` in a quoted value is one token: past the ceiling refused in either quote, under it read. */
    @Test
    fun aLongAttributeFullOfGreaterThans_isStillOneToken() {
        for (quote in listOf('"', '\'')) {
            val past = "a>".repeat(SaveXmlReader.MAX_TOKEN_UNITS / 2 + 1).take(SaveXmlReader.MAX_TOKEN_UNITS + 1)
            assertEquals("$quote", SaveParseError.MalformedXml(2), parseError { read(document("<x a=$quote$past$quote/>")) })
            val under = "a>".repeat(SaveXmlReader.MAX_TOKEN_UNITS / 2 - 16)
            assertEquals("$quote", "SaveGame", read(document("<x a=$quote$under$quote/>")).root)
        }
    }

    /** `->->…` in a comment and `]>]>…` in CDATA end nothing: past the ceiling refused, under it read. */
    @Test
    fun aLongCommentFullOfGreaterThans_isStillOneToken() {
        // The whole `<!--…-->` is MAX_TOKEN_UNITS + 1 units and well-formed (it ends `>-->`, no `--` inside), so only
        // the bound refuses it.
        val pastComment = "->".repeat((SaveXmlReader.MAX_TOKEN_UNITS + 1 - "<!---->".length) / 2)
        assertEquals(SaveXmlReader.MAX_TOKEN_UNITS + 1, "<!--$pastComment-->".length)
        assertEquals(SaveParseError.MalformedXml(2), parseError { read(document("<!--$pastComment-->")) })
        val underComment = "->".repeat(SaveXmlReader.MAX_TOKEN_UNITS / 2 - 16)
        assertEquals("SaveGame", read(document("<!--$underComment-->")).root)

        val pastData = "]>".repeat(SaveXmlReader.MAX_TOKEN_UNITS / 2 + 1)
        assertEquals(SaveParseError.MalformedXml(2), parseError { read(document("<x><![CDATA[$pastData]]></x>")) })
        val underData = "]>".repeat(SaveXmlReader.MAX_TOKEN_UNITS / 2 - 16)
        assertEquals("SaveGame", read(document("<x><![CDATA[$underData]]></x>")).root)
    }

    /**
     * UTF-16LE and UTF-16BE farms with a double-quoted value of U+3E22 and U+3E3E (whose bytes read as `"` and `>` to
     * a byte scanner in one order or the other): past the ceiling in units refused, under it read.
     */
    @Test
    fun aUtf16AttributeOfLookalikeUnits_isStillOneToken() {
        for (charset in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            val past = "㸢㸾".repeat(SaveXmlReader.MAX_TOKEN_UNITS / 2 + 1).take(SaveXmlReader.MAX_TOKEN_UNITS + 1)
            val pastFile = utf16(document("<x a=\"$past\"/>", "utf-16"), charset)
            assertEquals("$charset", SaveParseError.MalformedXml(2), parseError { read(pastFile) })
            val under = "㸢㸾".repeat(SaveXmlReader.MAX_TOKEN_UNITS / 2 - 16)
            assertEquals("$charset", "SaveGame", read(utf16(document("<x a=\"$under\"/>", "utf-16"), charset)).root)
        }
    }

    /**
     * A character reference in text is one Expat token (review of #306): `&#` and 4 MB of leading zeros, well-formed,
     * is refused within 2 s; a reference of exactly [SaveXmlReader.MAX_TOKEN_UNITS] units reads, one unit more is
     * refused.
     */
    @Test(timeout = 60_000)
    fun aLongReferenceInText_isRefusedAsMalformed() {
        val start = System.nanoTime()
        val error = parseError { read(document("<junk>&#${"0".repeat(FOUR_MEGABYTES)}65;</junk>")) }
        val elapsed = (System.nanoTime() - start) / 1e9
        assertEquals(SaveParseError.MalformedXml(2), error)
        assertTrue("refused in $elapsed s", elapsed < 2)

        val atCeiling = "&#${"0".repeat(SaveXmlReader.MAX_TOKEN_UNITS - "&#65;".length)}65;"
        assertEquals(SaveXmlReader.MAX_TOKEN_UNITS, atCeiling.length)
        assertEquals("SaveGame", read(document("<junk>$atCeiling</junk>")).root)
        val past = "&#0${atCeiling.substring(2)}"
        assertEquals(SaveParseError.MalformedXml(2), parseError { read(document("<junk>$past</junk>")) })

        // The same in UTF-16 (review of #306): the reference is counted in units there too.
        for (charset in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            val at = utf16(document("<junk>$atCeiling</junk>", "utf-16"), charset)
            assertEquals("$charset", "SaveGame", read(at).root)
            val long = utf16(document("<junk>&#${"0".repeat(FOUR_MEGABYTES)}65;</junk>", "utf-16"), charset)
            assertEquals("$charset", SaveParseError.MalformedXml(2), parseError { read(long) })
        }
    }

    /**
     * An entity reference with a 4 MB name is refused once the bound is passed, well before the parser has read the
     * name (review of #306). The JDK parser refuses the undeclared entity anyway, and by default a name past 1,000
     * characters too, so the test lifts its name limit (`jdk.xml.maxXMLNameLimit`; Android's Expat has none) and
     * asserts how much of the file was read.
     */
    @Test(timeout = 60_000)
    fun aLongEntityName_isRefusedBeforeItIsRead() {
        val bytes = document("<junk>&${"a".repeat(FOUR_MEGABYTES)};</junk>").toByteArray(Charsets.UTF_8)
        val counting = Counting(ByteArrayInputStream(bytes))
        val previous = System.getProperty(NAME_LIMIT)
        System.setProperty(NAME_LIMIT, "0")
        try {
            assertEquals(SaveParseError.MalformedXml(2), parseError { read(counting) })
        } finally {
            if (previous == null) System.clearProperty(NAME_LIMIT) else System.setProperty(NAME_LIMIT, previous)
        }
        assertTrue("read ${counting.count} bytes", counting.count < 1024 * 1024)
    }

    /** A tag of exactly [SaveXmlReader.MAX_TOKEN_UNITS] units reads; one unit more is refused. */
    @Test
    fun aTokenOfExactlyTheCeiling_reads() {
        val at = "<x a=\"${"a".repeat(SaveXmlReader.MAX_TOKEN_UNITS - "<x a=\"\"/>".length)}\"/>"
        assertEquals(SaveXmlReader.MAX_TOKEN_UNITS, at.length)
        assertEquals("SaveGame", read(document(at)).root)
        assertEquals(SaveParseError.MalformedXml(2), parseError { read(document(at.replace("<x a=\"", "<x a=\"a"))) })
    }

    /**
     * The scanner keeps its state across reads: one byte per read, past the 64 KB prolog prefix, thousands of short
     * comments, CDATA sections, PIs and quoted `>`s read in UTF-8, UTF-16LE and UTF-16BE (a run of `-` or `]`, or half
     * a UTF-16 unit, dropped between reads would join them into one long token), and a UTF-16 lookalike token past
     * the ceiling is still refused.
     */
    @Test(timeout = 60_000)
    fun oneBytePerRead_scansAsOneStream() {
        val short = buildString {
            append("<junk>${"x".repeat(70_000)}</junk>")
            repeat(3_000) { append("<!--a--><j><![CDATA[b]]></j><?p q?><x a=\"1>2\" b='3>4'/>") }
        }
        assertEquals("SaveGame", read(Trickle(document(short).toByteArray(Charsets.UTF_8))).root)
        val past = "\u3E22\u3E3E".repeat(SaveXmlReader.MAX_TOKEN_UNITS / 2 + 1)
        for (charset in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            assertEquals("$charset", "SaveGame", read(Trickle(utf16(document(short, "utf-16"), charset))).root)
            val long = utf16(document("<junk>${"x".repeat(40_000)}</junk><x a=\"$past\"/>", "utf-16"), charset)
            assertEquals("$charset", SaveParseError.MalformedXml(2), parseError { read(Trickle(long)) })
        }
    }

    /** A refusal names its line whether lines end in LF, CR LF or CR alone (XML 1.0's line ends). */
    @Test
    fun aRefusal_namesItsLineForEveryLineEnd() {
        for (end in listOf("\n", "\r\n", "\r")) {
            val text = "<?xml version=\"1.0\" encoding=\"utf-8\"?>$end<SaveGame>$end$end<x a=\"${"a".repeat(70_000)}\"/></SaveGame>"
            assertEquals(end.replace("\r", "CR").replace("\n", "LF"), SaveParseError.MalformedXml(4), parseError { read(text) })
        }
    }

    /** A save whose markup sits on line 2: `<SaveGame>` + [body] + `</SaveGame>`. */
    private fun document(body: String, encoding: String = "utf-8"): String =
        "<?xml version=\"1.0\" encoding=\"$encoding\"?>\n<SaveGame>$body</SaveGame>"

    /** [text] with its byte-order mark, in [charset]. */
    private fun utf16(text: String, charset: Charset): ByteArray = "﻿$text".toByteArray(charset)

    private fun read(text: String): SaveXmlReader.Result = read(text.toByteArray(Charsets.UTF_8))

    private fun read(bytes: ByteArray): SaveXmlReader.Result = read(ByteArrayInputStream(bytes))

    private fun read(input: InputStream): SaveXmlReader.Result =
        SaveXmlReader.read(input, emptySet(), SaveProgressCollector())

    private fun parseError(body: () -> Unit): SaveParseError {
        try {
            body()
        } catch (e: SaveParseError) {
            return e
        }
        fail("read without an error")
        throw AssertionError()
    }

    /** [head], then [unit] repeated (and spaces to fill), then [tail]: [total] bytes, made as they are read. */
    private class GeneratedSave(head: String, unit: String, tail: String, private val total: Long) : InputStream() {
        private val head = head.toByteArray(Charsets.UTF_8)
        private val unit = unit.toByteArray(Charsets.UTF_8)
        private val tail = tail.toByteArray(Charsets.UTF_8)
        private val units = (total - this.head.size - this.tail.size) / this.unit.size
        private val bodyEnd = this.head.size + units * this.unit.size
        private val tailStart = total - this.tail.size

        /** The bytes handed out so far. */
        var length = 0L
            private set

        override fun read(): Int {
            if (length >= total) return -1
            return byteAt(length++).toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (length >= total) return -1
            val n = minOf(len.toLong(), total - length).toInt()
            for (k in 0 until n) b[off + k] = byteAt(length + k)
            length += n
            return n
        }

        private fun byteAt(position: Long): Byte = when {
            position < head.size -> head[position.toInt()]
            position < bodyEnd -> unit[((position - head.size) % unit.size).toInt()]
            position < tailStart -> ' '.code.toByte()
            else -> tail[(position - tailStart).toInt()]
        }
    }

    /** Counts the bytes read from [inner]. */
    private class Counting(private val inner: InputStream) : InputStream() {
        var count = 0L
            private set

        override fun read(): Int = inner.read().also { if (it >= 0) count++ }

        override fun read(b: ByteArray, off: Int, len: Int): Int = inner.read(b, off, len).also { if (it > 0) count += it }
    }

    /** Hands out one byte per read. */
    private class Trickle(bytes: ByteArray) : InputStream() {
        private val inner = ByteArrayInputStream(bytes)

        override fun read(): Int = inner.read()

        override fun read(b: ByteArray, off: Int, len: Int): Int = if (len == 0) 0 else inner.read(b, off, 1)
    }

    private companion object {
        const val FOUR_MEGABYTES = 4 * 1024 * 1024

        /** The JDK parser's longest-name limit (0: none). */
        const val NAME_LIMIT = "jdk.xml.maxXMLNameLimit"
    }
}
