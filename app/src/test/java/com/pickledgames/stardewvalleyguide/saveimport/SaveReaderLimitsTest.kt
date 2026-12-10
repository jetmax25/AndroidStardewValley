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
 * `OutOfMemoryError` shown as "Save too large", and the markup-token bound ([SaveXmlReader.MAX_TOKEN_UNITS]) with its
 * scanner's quotes, comments, CDATA, processing instructions and UTF-16 code units.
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
        assertEquals("the 10 MB fixture keeps pc16's entries", base, tenMegabytes)
        assertTrue("coop16 keeps $coop, pc16 $base", coop * 100 < SaveProgressCollector.MAX_KEPT_ENTRIES)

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

    // The markup-token bound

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

    /** A save whose markup sits on line 2: `<SaveGame>` + [body] + `</SaveGame>`. */
    private fun document(body: String, encoding: String = "utf-8"): String =
        "<?xml version=\"1.0\" encoding=\"$encoding\"?>\n<SaveGame>$body</SaveGame>"

    /** [text] with its byte-order mark, in [charset]. */
    private fun utf16(text: String, charset: Charset): ByteArray = "﻿$text".toByteArray(charset)

    private fun read(text: String): SaveXmlReader.Result = read(text.toByteArray(Charsets.UTF_8))

    private fun read(bytes: ByteArray): SaveXmlReader.Result =
        SaveXmlReader.read(ByteArrayInputStream(bytes), emptySet(), SaveProgressCollector())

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

    private companion object {
        const val FOUR_MEGABYTES = 4 * 1024 * 1024
    }
}
