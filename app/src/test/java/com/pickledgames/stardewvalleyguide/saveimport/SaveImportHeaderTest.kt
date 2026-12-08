package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream

/** Reads `app/src/test/resources/saves/<name>.xml` (ASV-474's copy of iOS's fixtures; never the iOS repo). */
internal object SaveFixtures {
    fun text(name: String): String = bytes(name).toString(Charsets.UTF_8)

    fun bytes(name: String): ByteArray =
        checkNotNull(SaveFixtures::class.java.getResourceAsStream("/saves/$name.xml")) { "missing fixture $name.xml" }
            .use { it.readBytes() }

    /** The values written in `pc16.farm.xml`. */
    val pcHeader = SaveHeader(
        gameVersion = "1.6.15", farmerName = "Mira", farmName = "Willow", day = 17, season = SaveSeason.SUMMER,
        year = 3, farmType = SaveFarmType.WILDERNESS, money = 123_456, totalMoneyEarned = 987_654,
        uniqueMultiplayerId = "-5713268417227356204", warnings = emptyList(),
    )
}

/**
 * The header parser against the fixtures: iOS `SaveImportHeaderTests` at `034ccf35`
 * (`StardewValleyGuide/StardewValleyGuideTests/SaveImportHeaderTests.swift`), case by case with the same values. Each
 * test assembles a temporary `<Farmer>_<id>/` save folder from the fixtures and reads it with the folder form, or reads
 * a file with the files form. `testATenMegabyteFarmFileParsesItsHeaderInUnderFiveSeconds` is in
 * [SaveImportHeaderPerformanceTest] (a wall-clock limit; ASV-109's `performanceTest` rule).
 */
class SaveImportHeaderTest {
    @get:Rule
    val directory = TemporaryFolder()

    private val folderName = "Mira_413298771"

    /** A save folder with the farm file named like the folder, plus extra files (name to fixture). */
    private fun saveFolder(farm: String?, saveGameInfo: String? = null, extra: Map<String, String> = emptyMap()): File {
        val folder = File(directory.root, folderName).apply { mkdirs() }
        farm?.let { File(folder, folderName).writeBytes(SaveFixtures.bytes(it)) }
        saveGameInfo?.let { File(folder, "SaveGameInfo").writeBytes(SaveFixtures.bytes(it)) }
        for ((name, fixture) in extra) File(folder, name).writeBytes(SaveFixtures.bytes(fixture))
        return folder
    }

    /** iOS `SaveFolderReader.read(folderURL:)`: the folder form over a real folder's children. */
    private fun readFolder(folder: File): SaveHeader =
        SaveFolderReader.read(
            folderName = folder.name,
            entries = folder.listFiles().orEmpty().map { child ->
                SaveFolderEntry(child.name, child.isDirectory) { FileInputStream(child) }
            },
        )

    /** iOS `SaveFolderReader.read(saveGameInfo:farmFile:)`: the files form. */
    private fun readFiles(farm: File, saveGameInfo: File? = null): SaveHeader =
        SaveFolderReader.read(
            openFarm = { FileInputStream(farm) },
            openSaveGameInfo = saveGameInfo?.let { { FileInputStream(it) } },
        )

    private fun write(text: String, name: String): File =
        File(directory.root, name).apply { writeText(text, Charsets.UTF_8) }

    private fun fixtureFile(name: String): File =
        File(directory.root, "$name.xml").apply { writeBytes(SaveFixtures.bytes(name)) }

    private fun assertThrows(expected: SaveParseError, body: () -> Unit) {
        try {
            body()
            fail("expected $expected")
        } catch (e: SaveParseError) {
            assertEquals(expected, e)
        }
    }

    // AC2, AC3

    @Test
    fun testThePCFixtureParsesToItsWrittenHeader() {
        val header = readFolder(saveFolder(farm = "pc16.farm", saveGameInfo = "pc16.SaveGameInfo"))
        assertEquals("1.6.15", header.gameVersion)
        assertEquals("Mira", header.farmerName)
        assertEquals("Willow", header.farmName)
        assertEquals(17, header.day)
        assertEquals(SaveSeason.SUMMER, header.season)
        assertEquals(3, header.year)
        assertEquals(SaveFarmType.WILDERNESS, header.farmType)
        assertEquals(123_456L, header.money)
        assertEquals(987_654L, header.totalMoneyEarned)
        assertEquals("-5713268417227356204", header.uniqueMultiplayerId)
        assertEquals(emptyList<SaveParseWarning>(), header.warnings)
        assertEquals(SaveFixtures.pcHeader, header)
    }

    @Test
    fun testTheMobileFixtureParsesToTheSameHeaderAsPC() {
        val mobileText = SaveFixtures.text("mobile16.farm")
        assertTrue("the mobile fixture must use the p3: prefix", mobileText.contains("p3:type"))
        assertFalse("the mobile fixture must not use the xsi: prefix", mobileText.contains("xsi:"))
        assertTrue(SaveFixtures.text("pc16.farm").contains("xsi:type"))

        val mobile = readFolder(saveFolder(farm = "mobile16.farm", saveGameInfo = "mobile16.SaveGameInfo"))
        assertEquals(SaveFixtures.pcHeader, mobile)
    }

    // AC4

    @Test
    fun testV14IsRejected() {
        assertThrows(SaveParseError.UnsupportedVersion("1.4.5")) { readFolder(saveFolder(farm = "v14.farm")) }
    }

    @Test
    fun testV15IsAccepted() {
        val header = readFolder(saveFolder(farm = "v15.farm"))
        assertEquals("1.5.6.22018", header.gameVersion)
        assertEquals("Mira", header.farmerName)
        assertEquals(SaveFarmType.WILDERNESS, header.farmType)
    }

    @Test
    fun testAFolderWithoutAFarmFileIsNotASaveFolder() {
        // SaveGameInfo and an `_old` backup are there; the file named like the folder is not.
        val folder = saveFolder(
            farm = null,
            saveGameInfo = "pc16.SaveGameInfo",
            extra = mapOf("${folderName}_old" to "pc16.farm", "SaveGameInfo_old" to "pc16.SaveGameInfo"),
        )
        assertThrows(SaveParseError.NotASaveFolder) { readFolder(folder) }
    }

    @Test
    fun testTruncatedXMLIsMalformed() {
        val text = SaveFixtures.text("pc16.farm")
        val marker = "<GameLocation xsi:type=\"FarmHouse\">"
        val cut = text.indexOf(marker)
        assertTrue("the fixture has no $marker", cut >= 0)
        val truncated = write(text.substring(0, cut + marker.length), "truncated")
        try {
            readFiles(truncated)
            fail("expected MalformedXml")
        } catch (e: SaveParseError) {
            if (e !is SaveParseError.MalformedXml) fail("expected MalformedXml, got $e")
            assertTrue((e as SaveParseError.MalformedXml).line > 0)
        }
    }

    // AC5

    @Test
    fun testWhichFarm0To6MapToTheSevenFarmTypes() {
        val text = SaveFixtures.text("pc16.farm")
        assertTrue(text.contains("<whichFarm>4</whichFarm>"))
        val expected = listOf(
            SaveFarmType.STANDARD, SaveFarmType.RIVERLAND, SaveFarmType.FOREST, SaveFarmType.HILL_TOP,
            SaveFarmType.WILDERNESS, SaveFarmType.FOUR_CORNERS, SaveFarmType.BEACH,
        )
        for ((value, type) in expected.withIndex()) {
            val file = write(text.replace("<whichFarm>4</whichFarm>", "<whichFarm>$value</whichFarm>"), "farm$value")
            val header = readFiles(file)
            assertEquals("whichFarm $value", type, header.farmType)
            assertEquals("whichFarm $value", emptyList<SaveParseWarning>(), header.warnings)
        }
    }

    @Test
    fun testMeadowlandsMapsViaWhichFarm() {
        val header = readFiles(fixtureFile("meadowlands16.farm"))
        assertEquals(SaveFarmType.MEADOWLANDS, header.farmType)
        assertEquals(emptyList<SaveParseWarning>(), header.warnings)
    }

    @Test
    fun testAnUnknownFarmValueIsNilWithAWarning() {
        val text = SaveFixtures.text("pc16.farm")
        val unknown = write(text.replace("<whichFarm>4</whichFarm>", "<whichFarm>9</whichFarm>"), "farm9")
        val header = readFiles(unknown)
        assertNull(header.farmType)
        assertEquals(listOf(SaveParseWarning.UnrecognisedFarmType("9")), header.warnings)

        // 1.6 writes a mod farm's id into whichFarm (gate G4); any id but MeadowlandsFarm is unknown.
        val meadowlands = SaveFixtures.text("meadowlands16.farm")
        val modText = meadowlands.replace(
            "<whichFarm>MeadowlandsFarm</whichFarm>",
            "<whichFarm>Some.ModFarm</whichFarm>",
        )
        assertNotEquals(meadowlands, modText)
        val modded = readFiles(write(modText, "farmMod"))
        assertNull(modded.farmType)
        assertEquals(listOf(SaveParseWarning.UnrecognisedFarmType("Some.ModFarm")), modded.warnings)
    }

    // SaveGameInfo

    @Test
    fun testThePreviewReadsSaveGameInfo() {
        val preview = fixtureFile("pc16.SaveGameInfo").inputStream().use { SaveFolderReader.preview(it) }
        assertEquals("Mira", preview.farmerName)
        assertEquals("Willow", preview.farmName)
        assertEquals(123_456L, preview.money)
        assertEquals(17, preview.day)
        assertEquals(SaveSeason.SUMMER, preview.season)
        assertEquals(3, preview.year)
        val mobile = fixtureFile("mobile16.SaveGameInfo").inputStream().use { SaveFolderReader.preview(it) }
        assertEquals(preview, mobile)
    }

    @Test
    fun testASaveGameInfoForAnotherFarmerWarns() {
        val other = write(
            SaveFixtures.text("pc16.SaveGameInfo").replace("<name>Mira</name>", "<name>Kai</name>"),
            "otherInfo",
        )
        val header = readFiles(fixtureFile("pc16.farm"), saveGameInfo = other)
        assertEquals(
            listOf(SaveParseWarning.SaveGameInfoMismatch(saveGameInfoName = "Kai", farmFileName = "Mira")),
            header.warnings,
        )
    }
}
