package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream

/**
 * The header rules on inline XML: iOS `SaveHeaderRulesTests` at `034ccf35`
 * (`Packages/SaveImport/Tests/SaveImportTests/SaveHeaderRulesTests.swift`), case by case with the same values. The
 * fixture-driven cases are ASV-490's `SaveImportHeaderTest`.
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
}
