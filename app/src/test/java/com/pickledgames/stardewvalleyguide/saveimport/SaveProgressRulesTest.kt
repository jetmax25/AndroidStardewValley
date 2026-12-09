package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * The progress rules on inline XML: the seven cases of iOS `SaveProgressRulesTests` at `034ccf35`
 * (`Packages/SaveImport/Tests/SaveImportTests/SaveProgressRulesTests.swift`) that read a save, by name, through
 * iOS's `snapshot(player:root:version:)` helper (21-34). The pure value cases are ASV-475's `SaveProgressValuesTest`;
 * the fixture cases are ASV-489's.
 */
class SaveProgressRulesTest {
    private fun farmXml(player: String, root: String, version: String): String =
        """
        <?xml version="1.0" encoding="utf-8"?>
        <SaveGame xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
          <player><name>Ann</name><farmName>Elm</farmName><money>5</money>
            <totalMoneyEarned>50</totalMoneyEarned><UniqueMultiplayerID>42</UniqueMultiplayerID>$player</player>
          $root
          <currentSeason>fall</currentSeason><dayOfMonth>5</dayOfMonth><year>1</year>
          <whichFarm>0</whichFarm><gameVersion>$version</gameVersion>
        </SaveGame>
        """.trimIndent()

    private fun bytes(text: String) = text.toByteArray(Charsets.UTF_8)

    /** iOS's helper: the farm file picked on its own, no `SaveGameInfo`. */
    private fun snapshot(player: String = "", root: String = "", version: String = "1.6.15"): SaveSnapshot {
        val farm = bytes(farmXml(player, root, version))
        return SaveFolderReader.snapshot(openFarm = { ByteArrayInputStream(farm) }, openSaveGameInfo = null)
    }

    // Item ids

    @Test
    fun testAWordIdQualifiesAndAnUnusableKeyGoesToUnmappedKeysWithItsField() {
        val result = snapshot(
            player = """
                <basicShipped>
                  <item><key><string>-5</string></key><value><int>3</int></value></item>
                  <item><key><string>Carrot</string></key><value><int>4</int></value></item>
                  <item><key><int>24</int></key><value><int>2</int></value></item>
                  <item><key><int>30</int></key><value><int>lots</int></value></item>
                </basicShipped>
            """,
        )
        assertEquals(mapOf("(O)24" to 2, "(O)Carrot" to 4), result.shipped)
        assertEquals(listOf("basicShipped:-5", "basicShipped:30"), result.unmappedKeys)
    }

    // Bundles

    @Test
    fun testAnUnparsableBundleDefinitionIsKeptRawAndListedUnmapped() {
        val result = snapshot(
            root = """
                <bundleData>
                  <item><key><string>Pantry/0</string></key><value><string>Spring Crops/O 465 20/24 1 0/0</string></value></item>
                  <item><key><string>Pantry/9</string></key><value><string>Broken</string></value></item>
                </bundleData>
            """,
        )
        assertEquals(2, result.bundleDefinitions.size)
        assertEquals(setOf(0), result.bundles.keys)
        assertEquals(listOf("bundleData:Pantry/9"), result.unmappedKeys)
    }

    // Sections

    @Test
    fun testAnEmptySectionIsNoWarningAndAnAbsentOneIs() {
        val empty = snapshot(player = "<achievements />")
        assertFalse(empty.warnings.contains(SaveParseWarning.MissingSection("achievements")))
        assertEquals(emptySet<Int>(), empty.achievements)
        assertTrue(empty.warnings.contains(SaveParseWarning.MissingSection("fishCaught")))
        assertTrue(empty.warnings.contains(SaveParseWarning.MissingSection("CommunityCenter")))
    }

    @Test
    fun testMasteryIsNilOn15AndZeroOn16WithoutTheStat() {
        assertNull(snapshot(version = "1.5.6.22018").masteryExp)
        assertEquals(0, snapshot().masteryExp)
    }

    @Test
    fun testTheHeaderReadIsTheSameWithAndWithoutTheProgressPass() {
        val farm = bytes(farmXml(player = "", root = "", version = "1.6.15"))
        assertEquals(
            SaveFolderReader.read(openFarm = { ByteArrayInputStream(farm) }, openSaveGameInfo = null),
            SaveFolderReader.snapshot(openFarm = { ByteArrayInputStream(farm) }, openSaveGameInfo = null).header,
        )
    }

    /**
     * Android only (ticket Decisions, review of #267): a crafted staircase of 30 000 nested elements inside an item's
     * key is read in linear time and memory ([SaveProgressCollector.MAX_ITEM_LEAF_DEPTH]); without the cap its leaf
     * paths cost the square of its size (an `OutOfMemoryError` on a 512 MB heap). The items around it read as before,
     * and a key nested past the cap is not read, whatever the heap.
     */
    @Test(timeout = 20_000)
    fun aDeepStaircaseInsideAnItemSnapshotsAndLeavesTheOtherItemsAlone() {
        val depth = 30_000
        val staircase = StringBuilder(depth * 11)
        repeat(depth) { staircase.append("<a><b/>") }
        repeat(depth) { staircase.append("</a>") }
        val result = snapshot(
            player = """
                <fishCaught>
                  <item><key>$staircase</key><value><ArrayOfInt><int>9</int></ArrayOfInt></value></item>
                  <item><key><string>(O)145</string></key><value><ArrayOfInt><int>3</int><int>20</int></ArrayOfInt></value></item>
                  <item><key><a><b><string>(O)128</string></b></a></key><value><ArrayOfInt><int>1</int></ArrayOfInt></value></item>
                </fishCaught>
                <friendshipData>
                  <item><key><string>Krobus</string></key><value><Friendship><Points>2500</Points><Status>Married</Status><RoommateMarriage>true</RoommateMarriage></Friendship></value></item>
                </friendshipData>
            """,
        )
        assertEquals("a key past the depth cap is not read", mapOf("(O)145" to 3), result.fishCaught)
        assertEquals("the staircase's first leaf (key/a/b) is an empty key", listOf("fishCaught:"), result.unmappedKeys)
        assertEquals(SaveFriendship(2500, SaveFriendshipStatus.Roommate), result.friendship["Krobus"])
        assertFalse(result.warnings.contains(SaveParseWarning.MissingSection("fishCaught")))
    }

    private fun name(length: Int) = "N" + "x".repeat(length - 1)

    private fun <T> parseError(body: () -> T): SaveParseError? =
        try {
            body()
            null
        } catch (e: SaveParseError) {
            e
        }

    /**
     * Android only (review of #267): an element or attribute name longer than [SaveXmlReader.MAX_NAME_LENGTH] is
     * malformed, through the header read and through the snapshot. The names here are under the JDK parser's own limit
     * (1000), so the refusal is the reader's.
     */
    @Test
    fun aNameOverTheCeilingIsMalformedThroughTheHeaderReadAndTheSnapshot() {
        val over = name(SaveXmlReader.MAX_NAME_LENGTH + 1)
        val at = name(SaveXmlReader.MAX_NAME_LENGTH)
        for (player in listOf("<$over/>", "<a $over=\"1\"/>")) {
            val farm = bytes(farmXml(player = player, root = "", version = "1.6.15"))
            val header = parseError { SaveFolderReader.read(openFarm = { ByteArrayInputStream(farm) }, openSaveGameInfo = null) }
            val snapshot = parseError { SaveFolderReader.snapshot(openFarm = { ByteArrayInputStream(farm) }, openSaveGameInfo = null) }
            assertTrue("$player: $header", header is SaveParseError.MalformedXml)
            assertEquals(player, header, snapshot)
        }
        assertEquals("Ann", snapshot(player = "<$at $at=\"1\"/>", root = "<$at/>").header.farmerName)
    }

    /**
     * Android only (review of #267): names at the ceiling with many children read in linear time: under the player
     * root, at the root's depth 3 and 4, and as item leaves with distinct names (kept only when a rule reads them).
     */
    @Test(timeout = 20_000)
    fun longNamesWithManyChildrenReadInLinearTime() {
        val long = name(SaveXmlReader.MAX_NAME_LENGTH)
        val children = 60_000
        val same = "<a/>".repeat(children)
        val distinct = StringBuilder()
        repeat(children) { distinct.append("<a").append(it).append("/>") }
        val result = snapshot(
            player = "<$long>$same</$long><stats><$long>$same</$long></stats>" +
                "<fishCaught><item><key><$long>$distinct</$long></key><value><$long>$distinct</$long>" +
                "<ArrayOfInt><int>2</int></ArrayOfInt></value></item></fishCaught>",
            root = "<$long><$long>$same</$long></$long><locations><$long><$long>$same</$long></$long></locations>",
        )
        assertEquals("Ann", result.header.farmerName)
        assertEquals("the first leaf under key is the key", listOf("fishCaught:"), result.unmappedKeys)
    }

    /**
     * Android only (review of #267): an item's text is read only at a leaf. Whitespace between closing tags builds up
     * in the text buffer; reading it at every element end cost the square of its size (5.7 s at 5 MB).
     */
    @Test(timeout = 5_000)
    fun whitespaceBetweenClosingTagsInsideAnItemReadsInLinearTime() {
        val k = 8_000
        val spaces = " ".repeat(1_000)
        val text = StringBuilder(k * 1_010)
        repeat(k) { text.append("<a>") }
        repeat(k) { text.append("</a>").append(spaces) }
        val result = snapshot(
            player = "<fishCaught><item><key>$text<string>(O)145</string></key>" +
                "<value><ArrayOfInt><int>3</int></ArrayOfInt></value></item></fishCaught>",
        )
        assertEquals(mapOf("(O)145" to 3), result.fishCaught)
    }

    // iOS gates G4, G5

    /**
     * Real saves keep 3 flags per slot (NetWorldState.SetBundleData); flag i = slot i, so the snapshot keeps the first
     * `slots.size` flags. True flags past the slots never count. `bundleData` comes after the `CommunityCenter` here, so
     * the trim also proves the definitions are parsed before the flags are trimmed.
     */
    @Test
    fun testBundleFlagsAreTrimmedToTheSlotCount() {
        val t = "<boolean>true</boolean>"
        val f = "<boolean>false</boolean>"
        val result = snapshot(
            root = """
                <locations><GameLocation xsi:type="CommunityCenter"><bundles>
                  <item><key><int>0</int></key><value><ArrayOfBoolean>$t$t$f$f$t$t$f$f$f$f$f$f</ArrayOfBoolean></value></item>
                  <item><key><int>7</int></key><value><ArrayOfBoolean>$t$f$t</ArrayOfBoolean></value></item>
                </bundles></GameLocation></locations>
                <bundleData>
                  <item><key><string>Pantry/0</string></key><value><string>Spring Crops/O 465 20/24 1 0 188 1 0 190 1 0 192 1 0/0</string></value></item>
                </bundleData>
            """,
        )
        assertEquals(listOf(true, true, false, false), result.bundleProgress[0])
        assertEquals("2 of 4 slots; the stray flags past slot 4 do not count", emptySet<Int>(), result.completedBundles)
        assertEquals("no definition: kept as written", listOf(true, false, true), result.bundleProgress[7])
    }

    /** Krobus is saved as Married plus RoommateMarriage true (Friendship.cs:155). */
    @Test
    fun testRoommateMarriageReadsAsRoommate() {
        fun friend(name: String, status: String, roommate: String?): String =
            "<item><key><string>$name</string></key><value><Friendship><Points>2500</Points><Status>$status</Status>" +
                (roommate?.let { "<RoommateMarriage>$it</RoommateMarriage>" } ?: "") + "</Friendship></value></item>"
        val result = snapshot(
            player = "<friendshipData>" + friend("Krobus", "Married", "true") + friend("Penny", "Married", "false") +
                friend("Sam", "Married", null) + friend("Leah", "Dating", "true") + "</friendshipData>",
        )
        assertEquals(SaveFriendshipStatus.Roommate, result.friendship["Krobus"]?.status)
        assertEquals(SaveFriendshipStatus.Married, result.friendship["Penny"]?.status)
        assertEquals(SaveFriendshipStatus.Married, result.friendship["Sam"]?.status)
        assertEquals("only Married becomes roommate", SaveFriendshipStatus.Dating, result.friendship["Leah"]?.status)
    }
}
