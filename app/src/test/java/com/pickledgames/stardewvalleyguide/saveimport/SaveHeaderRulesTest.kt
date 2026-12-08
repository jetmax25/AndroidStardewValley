package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream

/**
 * The header rules on inline XML: iOS `SaveHeaderRulesTests` at `034ccf35`
 * (`Packages/SaveImport/Tests/SaveImportTests/SaveHeaderRulesTests.swift`), case by case with the same values. The
 * fixture-driven cases are ASV-490's `SaveImportHeaderTest`. The cases after `testLocalNameDropsThePrefix` are
 * Android only (ASV-474 review of #254).
 */
class SaveHeaderRulesTest {
    @get:Rule
    val directory = TemporaryFolder()

    private fun farmXml(
        version: String? = "1.6.15",
        season: String = "fall",
        day: String = "5",
        whichFarm: String = "0",
        root: String = "SaveGame",
    ): String =
        """
        <?xml version="1.0" encoding="utf-8"?>
        <$root xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
          <player><name>Ann</name><farmName>Elm</farmName><money>5</money>
            <totalMoneyEarned>50</totalMoneyEarned><UniqueMultiplayerID>42</UniqueMultiplayerID></player>
          <currentSeason>$season</currentSeason><dayOfMonth>$day</dayOfMonth><year>1</year>
          <whichFarm>$whichFarm</whichFarm>
          ${version?.let { "<gameVersion>$it</gameVersion>" } ?: ""}
        </$root>
        """.trimIndent()

    private fun write(text: String, name: String = "farm"): File =
        File(directory.root, name).apply {
            parentFile?.mkdirs()
            writeText(text, Charsets.UTF_8)
        }

    /** The files form over [file], as a picked farm file is read. */
    private fun read(file: File): SaveHeader =
        SaveFolderReader.read(openFarm = { FileInputStream(file) }, openSaveGameInfo = null)

    /** The folder form over a real folder's children, as ASV-486 lists a picked tree. */
    private fun readFolder(folder: File): SaveHeader =
        SaveFolderReader.read(
            folderName = folder.name,
            entries = folder.listFiles().orEmpty().map { child ->
                SaveFolderEntry(child.name, child.isDirectory) { FileInputStream(child) }
            },
        )

    private fun parseError(text: String): SaveParseError? =
        try {
            read(write(text))
            null
        } catch (e: SaveParseError) {
            e
        }

    @Test
    fun testOnly15And16VersionsAreAccepted() {
        for (version in listOf("1.5", "1.5.6.22018", "1.6", "1.6.15")) {
            assertEquals(version, read(write(farmXml(version = version))).gameVersion)
        }
        for (version in listOf("1.4.5", "1.7.0", "1.50", "2.0", "")) {
            assertEquals(version, SaveParseError.UnsupportedVersion(version), parseError(farmXml(version = version)))
        }
        assertEquals(SaveParseError.UnsupportedVersion(null), parseError(farmXml(version = null)))
    }

    @Test
    fun testTheFarmTypeTable() {
        assertEquals(
            listOf(
                SaveFarmType.STANDARD, SaveFarmType.RIVERLAND, SaveFarmType.FOREST, SaveFarmType.HILL_TOP,
                SaveFarmType.WILDERNESS, SaveFarmType.FOUR_CORNERS, SaveFarmType.BEACH,
            ),
            (0..6).map { SaveFarmType.fromWhichFarm(it) },
        )
        assertNull(SaveFarmType.fromWhichFarm(7))
        assertNull(SaveFarmType.fromWhichFarm(-1))
        assertEquals(SaveFarmType.MEADOWLANDS, SaveFolderReader.resolveFarmType("MeadowlandsFarm"))
        assertEquals(SaveFarmType.FOREST, SaveFolderReader.resolveFarmType("2"))
        assertNull(SaveFolderReader.resolveFarmType("7"))
        assertNull(SaveFolderReader.resolveFarmType("Some.ModFarm"))
    }

    @Test
    fun testSeasonIndex() {
        assertEquals(
            listOf(SaveSeason.SPRING, SaveSeason.SUMMER, SaveSeason.FALL, SaveSeason.WINTER),
            (0..3).map { SaveSeason.fromIndex(it) },
        )
        assertNull(SaveSeason.fromIndex(4))
        assertNull(SaveSeason.fromIndex(-1))
    }

    @Test
    fun testAMissingOrInvalidRequiredFieldIsNotASaveFolder() {
        assertEquals(SaveParseError.NotASaveFolder, parseError(farmXml(season = "autumn")))
        assertEquals(SaveParseError.NotASaveFolder, parseError(farmXml(day = "29")))
        assertEquals(SaveParseError.NotASaveFolder, parseError(farmXml(day = "x")))
        assertEquals(SaveParseError.NotASaveFolder, parseError(farmXml(root = "Farmer")))
        assertNull(parseError(farmXml()))
    }

    @Test
    fun testAMissingFileIsNotASaveFolder() {
        try {
            read(File(directory.root, "nope"))
            fail("expected NotASaveFolder")
        } catch (e: SaveParseError) {
            assertEquals(SaveParseError.NotASaveFolder, e)
        }
    }

    @Test
    fun testTheFolderReaderPicksOnlyTheFileNamedLikeTheFolder() {
        val folder = directory.newFolder("Ann_42")
        write(farmXml(), "Ann_42/Ann_42_old")
        try {
            readFolder(folder)
            fail("expected NotASaveFolder")
        } catch (e: SaveParseError) {
            assertEquals(SaveParseError.NotASaveFolder, e)
        }
        write(farmXml(), "Ann_42/Ann_42")
        assertEquals("Ann", readFolder(folder).farmerName)
    }

    @Test
    fun testUnbalancedXMLIsMalformed() {
        val error = parseError("<SaveGame>\n<player>\n<name>Ann</player>")
        if (error !is SaveParseError.MalformedXml) return fail("expected MalformedXml, got $error")
        assertTrue(error.line > 0)
    }

    @Test
    fun testLocalNameDropsThePrefix() {
        assertEquals("type", SaveXmlReader.localName("p3:type"))
        assertEquals("type", SaveXmlReader.localName("xsi:type"))
        assertEquals("type", SaveXmlReader.localName("type"))
    }

    // Android only

    private fun bytes(text: String) = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))

    private fun farmWith(prolog: String) = prolog + farmXml().substringAfter("?>")

    @Test
    fun aDocumentTypeDeclarationIsMalformed() {
        val internal = farmWith(
            "<?xml version=\"1.0\"?>\n<!DOCTYPE SaveGame [<!ENTITY v \"1.6\">]>",
        ).replace("<year>1</year>", "<year>1</year><gameVersion>&v;</gameVersion>")
        assertEquals(SaveParseError.MalformedXml(2), parseError(internal))
        val external = farmWith(
            "<!DOCTYPE SaveGame [<!ENTITY x SYSTEM \"file:///etc/hosts\">]>",
        ).replace("<year>1</year>", "<year>1</year><whichFarm>&x;</whichFarm>")
        assertEquals(SaveParseError.MalformedXml(1), parseError(external))
        // BOM-less UTF-16, declared with an encoding the encoding rule accepts, so only the DOCTYPE rule refuses it.
        val utf16 = "<?xml version=\"1.0\" encoding=\"utf-16\"?><!DOCTYPE SaveGame [<!ENTITY v \"1.6\">]><SaveGame/>"
        for (charset in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            assertEquals(charset.name(), SaveParseError.MalformedXml(1), checkError(utf16.toByteArray(charset)))
        }
        // A "<!-->" or "<!--->" is not a whole comment: the parser reads on to the next "-->" (review of #254, round 2).
        for (opener in listOf("<!-->", "<!--->")) {
            val hidden = farmWith(
                "<?xml version=\"1.0\"?>$opener<a --><!DOCTYPE SaveGame [<!ENTITY v \"1.6\">]>",
            ).replace("<year>1</year>", "<year>1</year><gameVersion>&v;</gameVersion>")
            assertEquals(opener, SaveParseError.MalformedXml(1), parseError(hidden))
        }
        // XML forbids "--" inside a comment: the check itself refuses it, not only the parser.
        assertEquals(SaveParseError.MalformedXml(1), checkError(farmWith("<!-- a -- b -->").toByteArray()))
    }

    /** What [SaveXmlReader.checkProlog] alone throws for [bytes], or null when it passes them on. */
    private fun checkError(bytes: ByteArray): SaveParseError? =
        try {
            SaveXmlReader.checkProlog(ByteArrayInputStream(bytes))
            null
        } catch (e: SaveParseError) {
            e
        }

    private fun ascii(text: String) = text.toByteArray(Charsets.ISO_8859_1)

    /**
     * Review of #254, round 3: Android 10-12's Expat (CVE-2022-25235) reads `E4 3F 3E` in a PI target as one name
     * character, so the PI runs on and the DOCTYPE after it is parsed. The JVM refuses that UTF-8 by itself, so these
     * call the check directly.
     */
    @Test
    fun aNonAsciiPrologIsMalformed() {
        val min = ascii("<?a\u00E4?> <S ?><!DOCTYPE a [<!ENTITY v \"EXPANDED\">]><a>&v;</a>")
        assertEquals(SaveParseError.MalformedXml(1), checkError(min))
        val save = ascii(
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<?a\u00E4?> <SaveGame ?>\n" +
                "<!DOCTYPE SaveGame [<!ENTITY v \"1.6.15\">]>\n",
        ) + farmXml().substringAfter("?>").trimStart().toByteArray()
        assertEquals(SaveParseError.MalformedXml(2), checkError(save))
        // Well-formed UTF-8 is refused too: the prolog is ASCII only.
        assertTrue(checkError(farmWith("<!-- caf\u00E9 -->").toByteArray(Charsets.UTF_8)) is SaveParseError.MalformedXml)
        // A control character: the JDK-only ISO-2022-JP case hides "-->" behind an escape.
        val iso2022 = ascii(
            "<?xml version=\"1.0\" encoding=\"ISO-2022-JP\"?><!-- \u001B\$B0--><a\u001B(B -->" +
                "<!DOCTYPE a [<!ENTITY v \"EXPANDED\">]><a>&v;</a>",
        )
        assertTrue(checkError(iso2022) is SaveParseError.MalformedXml)
        assertTrue(checkError(ascii("<!-- \u0001 --><SaveGame/>")) is SaveParseError.MalformedXml)
        // The plain-PI control still passes the prolog check (and the root's DOCTYPE comes after it, in content).
        assertNull(checkError(ascii("<?a b?> <S ?>")))
    }

    @Test
    fun anUnclosedCommentOrProcessingInstructionIsMalformed() {
        assertEquals(SaveParseError.MalformedXml(1), checkError(ascii("<?xml version=\"1.0\"?><!-- never closed <S/>")))
        assertEquals(SaveParseError.MalformedXml(2), checkError(ascii("<?xml version=\"1.0\"?>\n<?pi never closed <S/>")))
    }

    /** Joining every element's path made this quadratic; it reads in well under a second with the depth bound. */
    @Test(timeout = 20_000)
    fun deepNestingReadsInLinearTime() {
        val depth = 200_000
        val text = "<SaveGame><gameVersion>1.6</gameVersion>" + "<a>".repeat(depth) + "</a>".repeat(depth) + "</SaveGame>"
        val result = SaveXmlReader.read(bytes(text), setOf("SaveGame/gameVersion"))
        assertEquals("SaveGame", result.root)
        assertEquals(mapOf("SaveGame/gameVersion" to "1.6"), result.values)
    }

    @Test
    fun anEncodingOtherThanUtf8Or16IsMalformed() {
        for (encoding in listOf("ISO-8859-1", "ISO-2022-JP", "windows-1252", "UTF-7")) {
            val text = farmXml().replace("encoding=\"utf-8\"", "encoding=\"$encoding\"")
            assertEquals(encoding, SaveParseError.MalformedXml(1), checkError(text.toByteArray()))
        }
        for (encoding in listOf("utf-8", "UTF-8", "utf-16", "UTF-16")) {
            val text = farmXml().replace("encoding=\"utf-8\"", "encoding='$encoding'")
            assertNull(encoding, checkError(text.toByteArray()))
        }
    }

    /** A stream that ends once, then (wrongly) has more: the check does not read past its first EOF. */
    private class ReopensAfterEof(private val first: ByteArray, private val after: ByteArray) : java.io.InputStream() {
        private var stage = 0
        private var pos = 0

        override fun read(): Int = throw UnsupportedOperationException()

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val source = if (stage == 0) first else after
            if (pos >= source.size) {
                if (stage == 0) {
                    stage = 1
                    pos = 0
                }
                return -1
            }
            val n = minOf(len, source.size - pos)
            System.arraycopy(source, pos, b, off, n)
            pos += n
            return n
        }
    }

    @Test
    fun aStreamIsNotReadPastItsFirstEof() {
        val input = ReopensAfterEof(
            ascii("<?xml version=\"1.0\"?>\n"),
            ascii("<!DOCTYPE SaveGame [<!ENTITY v \"1.6\">]><SaveGame/>"),
        )
        try {
            SaveFolderReader.read(input, null)
            fail("expected MalformedXml")
        } catch (e: SaveParseError) {
            assertTrue("$e", e is SaveParseError.MalformedXml)
        }
    }

    @Test
    fun aBomLessUtf16SaveReads() {
        val text = farmXml().replace("encoding=\"utf-8\"", "encoding=\"utf-16\"")
        for (charset in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            assertEquals(charset.name(), "Ann", SaveFolderReader.read(ByteArrayInputStream(text.toByteArray(charset)), null).farmerName)
        }
    }

    @Test
    fun aBomCommentsAndDeclarationBeforeTheRootStillRead() {
        val text = "\uFEFF<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<!-- <!DOCTYPE x> -->\n<?pi x?>\n" +
            farmXml().substringAfter("?>").trimStart()
        assertEquals("Ann", read(write(text)).farmerName)
    }

    @Test
    fun aPrologLongerThanTheCheckIsMalformed() {
        val text = "<?xml version=\"1.0\"?>" + " ".repeat(SaveXmlReader.PROLOG_LIMIT) + "<SaveGame/>"
        assertTrue(parseError(text) is SaveParseError.MalformedXml)
    }

    @Test
    fun theStreamFormReadsAndWarnsOnASaveGameInfoMismatch() {
        val info = """
            <?xml version="1.0" encoding="utf-8"?>
            <Farmer><name>Bo</name><farmName>Elm</farmName><money>5</money><dayOfMonthForSaveGame>5</dayOfMonthForSaveGame>
            <seasonForSaveGame>2</seasonForSaveGame><yearForSaveGame>1</yearForSaveGame></Farmer>
        """.trimIndent()
        val header = SaveFolderReader.read(bytes(farmXml()), bytes(info))
        assertEquals("Ann", header.farmerName)
        assertEquals(listOf(SaveParseWarning.SaveGameInfoMismatch("Bo", "Ann")), header.warnings)
        assertEquals(emptyList<SaveParseWarning>(), SaveFolderReader.read(bytes(farmXml()), null).warnings)
    }

    @Test
    fun anOpenerThatReturnsNullIsNotASaveFolder() {
        try {
            SaveFolderReader.read(openFarm = { null }, openSaveGameInfo = null)
            fail("expected NotASaveFolder")
        } catch (e: SaveParseError) {
            assertEquals(SaveParseError.NotASaveFolder, e)
        }
        val farm = write(farmXml())
        try {
            SaveFolderReader.read(openFarm = { FileInputStream(farm) }, openSaveGameInfo = { null })
            fail("expected NotASaveFolder")
        } catch (e: SaveParseError) {
            assertEquals(SaveParseError.NotASaveFolder, e)
        }
    }

    @Test
    fun moneyBeyondIntReadsAsSwiftsSixtyFourBitInt() {
        val text = farmXml()
            .replace("<money>5<", "<money>3000000001<")
            .replace("<totalMoneyEarned>50<", "<totalMoneyEarned>3000000000<")
        val header = read(write(text))
        assertEquals(3_000_000_001L, header.money)
        assertEquals(3_000_000_000L, header.totalMoneyEarned)
    }

    @Test
    fun aUtf16SaveWithABomReads() {
        val text = "\uFEFF" + farmXml().replace("encoding=\"utf-8\"", "encoding=\"utf-16\"")
        for (charset in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            val header = SaveFolderReader.read(ByteArrayInputStream(text.toByteArray(charset)), null)
            assertEquals(charset.name(), "Ann", header.farmerName)
        }
    }

    /** The farm document with its root at byte [rootAt] (ASCII, so bytes are chars). */
    private fun farmWithRootAt(rootAt: Int): String {
        val head = "<?xml version=\"1.0\"?>"
        return head + " ".repeat(rootAt - head.length) + farmXml().substringAfter("?>").trimStart()
    }

    @Test
    fun theRootAtTheEndOfThePrologCheckIsHandled() {
        val limit = SaveXmlReader.PROLOG_LIMIT
        // "<S" both inside the checked bytes: read.
        assertEquals("Ann", read(write(farmWithRootAt(limit - 2))).farmerName)
        // Only "<" inside: its name is unseen, so it fails closed.
        assertTrue(parseError(farmWithRootAt(limit - 1)) is SaveParseError.MalformedXml)
        // Nothing but prolog inside: fails closed (aPrologLongerThanTheCheckIsMalformed).
        assertTrue(parseError(farmWithRootAt(limit)) is SaveParseError.MalformedXml)
    }

    /** Hands out at most [max] bytes per read, as a pipe or a provider may. */
    private class ShortReads(input: java.io.InputStream, private val max: Int) : java.io.FilterInputStream(input) {
        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, minOf(len, max))
    }

    @Test
    fun aValueAcrossTheReplaySeamArrivesWholeOverShortReads() {
        // "€" is three UTF-8 bytes; the seam at byte PROLOG_LIMIT falls inside one of them.
        val name = "\u20AC".repeat(100)
        val template = { pad: Int ->
            farmXml()
                .replace("<player>", "<pad>${"x".repeat(pad)}</pad><player>")
                .replace("<name>Ann</name>", "<name>$name</name>")
        }
        // The pad and everything before the name are ASCII, so chars before it are bytes.
        val pad = SaveXmlReader.PROLOG_LIMIT - 151 - template(0).indexOf("<name>") - "<name>".length
        val text = template(pad)
        val bytes = text.toByteArray(Charsets.UTF_8)
        val start = text.indexOf("<name>") + "<name>".length
        val nameBytes = name.toByteArray(Charsets.UTF_8).size
        assertTrue(start < SaveXmlReader.PROLOG_LIMIT && start + nameBytes > SaveXmlReader.PROLOG_LIMIT)
        assertTrue((SaveXmlReader.PROLOG_LIMIT - start) % 3 != 0) // mid-character
        for (max in listOf(Int.MAX_VALUE, 7, 1)) {
            val header = SaveFolderReader.read(ShortReads(ByteArrayInputStream(bytes), max), null)
            assertEquals("max $max", name, header.farmerName)
            assertEquals("max $max", "1.6.15", header.gameVersion)
        }
    }

    @Test
    fun aSaveParseErrorFromTheSinkIsRethrownAsIs() {
        val sink = object : SaveXmlEventSink {
            override fun didStart(stack: List<String>, attributes: Map<String, String>) {
                if (stack.last() == "player") throw SaveParseError.NotASaveFolder
            }

            override fun characters(text: String) = Unit

            override fun didEnd(stack: List<String>) = Unit
        }
        try {
            SaveXmlReader.read(bytes(farmXml()), emptySet(), sink)
            fail("expected NotASaveFolder")
        } catch (e: SaveParseError) {
            assertEquals(SaveParseError.NotASaveFolder, e)
        }
    }
}
