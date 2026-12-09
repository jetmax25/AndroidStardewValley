package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * A co-op save's farmhands, read by the host's own readers from a parameterized player root: the read half of iOS
 * `CoopSaveRulesTests` (`Packages/SaveImport/Tests/SaveImportTests/CoopSaveRulesTests.swift` at `034ccf35`; SVG-466,
 * gates G0 and G1), by name, on iOS's inline XML, and its farmhand-diff half (ASV-484), at the end.
 *
 * Game facts (iOS's file header):
 * - 1.6 keeps farmhands in `SaveGame/farmhands/Farmer`; before 1.6 each sits in its cabin as
 *   `…/indoors[Cabin]/farmhand`. Both are a serialized `Farmer`, the same children as `<player>` (MouseyPounds
 *   stardew-checkup.js: `farmhandSelector = 'farmhand'`, `"farmhands > Farmer"` from 1.6).
 * - An unjoined cabin's farmhand has no name (stardew-checkup.js `isValidFarmhand`).
 * - The player limit is 8 by default and raisable on PC (wiki "Multiplayer", Player Limit), hence the 64 cap.
 *
 * The XML here is synthetic, shaped like the pc16 fixture. The Android-only cases (after the six ports and the
 * committed-save case) run under **both** farmhand roots; they use few distinct element names (Android's Expat interns
 * each distinct name; ASV-498) and no generated attribute names.
 */
class CoopSaveRulesTest {
    // Helpers (iOS 39-78)

    private fun fish(id: String, count: Int): String =
        "<item><key><string>$id</string></key><value><ArrayOfInt><int>$count</int><int>9</int></ArrayOfInt></value></item>"

    private fun friend(name: String, points: Int): String =
        "<item><key><string>$name</string></key><value><Friendship><Points>$points</Points>" +
            "<Status>Friendly</Status></Friendship></value></item>"

    /** A `Farmer`'s children: name, id, fish and friendship. */
    private fun farmer(name: String, id: String?, fish: String = "", friends: String = "", extra: String = ""): String =
        "<name>$name</name>" + (id?.let { "<UniqueMultiplayerID>$it</UniqueMultiplayerID>" } ?: "") +
            "<fishCaught>$fish</fishCaught><friendshipData>$friends</friendshipData>$extra"

    /** iOS's document; [hostExtra] (Android only) adds children to the host's `<player>`. */
    private fun farmXml(farmhands: String, locations: String = "", version: String = "1.6.15", hostExtra: String = ""): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<SaveGame xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">\n" +
            "  <player>" + farmer("Mira", "-571", fish("(O)145", 3), friend("Sam", 2499)) + hostExtra + "\n" +
            "    <farmName>Willow</farmName><money>5</money><totalMoneyEarned>50</totalMoneyEarned></player>\n" +
            "  <farmhands>$farmhands</farmhands>\n" +
            "  <locations>$locations\n" +
            "    <GameLocation xsi:type=\"CommunityCenter\"><name>CommunityCenter</name>\n" +
            "      <bundles><item><key><int>23</int></key><value><ArrayOfBoolean><boolean>true</boolean></ArrayOfBoolean></value></item></bundles>\n" +
            "    </GameLocation>\n" +
            "  </locations>\n" +
            "  <currentSeason>fall</currentSeason><dayOfMonth>5</dayOfMonth><year>1</year>\n" +
            "  <whichFarm>0</whichFarm>\n" +
            "  <bundleData><item><key><string>Vault/23</string></key><value><string>2,500g/O 220 3/-1 2500 2500/4//23/2,500g</string></value></item></bundleData>\n" +
            "  <collectedNutTracker><string>Bush_IslandEast_17_37</string></collectedNutTracker>\n" +
            "  <goldenWalnutsFound>12</goldenWalnutsFound>\n" +
            "  <gameVersion>$version</gameVersion>\n" +
            "</SaveGame>\n"

    /** iOS's helper: the farm file picked on its own, no `SaveGameInfo`. */
    private fun snapshot(
        farmhands: String,
        locations: String = "",
        version: String = "1.6.15",
        hostExtra: String = "",
    ): SaveSnapshot {
        val farm = farmXml(farmhands, locations, version, hostExtra).toByteArray(Charsets.UTF_8)
        return SaveFolderReader.snapshot(openFarm = { ByteArrayInputStream(farm) }, openSaveGameInfo = null)
    }

    /** Host Mira, farmhands Ben and Ana, and one blank cabin (no name, an id). */
    private val coopFarmhands =
        "<Farmer>" + farmer("Ben", "111", fish("(O)132", 2), friend("Abigail", 1000)) + "</Farmer>" +
            "<Farmer>" + farmer("Ana", "222", fish("(O)136", 1), friend("Sam", 500)) + "</Farmer>" +
            "<Farmer>" + farmer("", "333") + "</Farmer>"

    private fun friendly(points: Int) = SaveFriendship(points = points, status = SaveFriendshipStatus.Friendly)

    private fun skipped(name: String, reason: SaveSkippedFarmhand.Reason) = SaveSkippedFarmhand(name, reason)

    // G1: three players, their own data

    @Test
    fun testTheCoopSaveYieldsThreePlayersWithTheirOwnFriendshipAndFish() {
        val save = snapshot(farmhands = coopFarmhands)
        assertEquals("Mira", save.header.farmerName)
        assertEquals("the host's own fish only", mapOf("(O)145" to 3), save.fishCaught)
        assertEquals(mapOf("Sam" to friendly(2499)), save.friendship)
        assertEquals("host + 2 farmhands = 3 players", listOf("Ben", "Ana"), save.farmhands.map { it.name })
        assertEquals(listOf("111", "222"), save.farmhands.map { it.uniqueMultiplayerId })
        assertEquals(mapOf("(O)132" to 2), save.farmhands[0].snapshot.fishCaught)
        assertEquals(mapOf("Abigail" to friendly(1000)), save.farmhands[0].snapshot.friendship)
        assertEquals(mapOf("(O)136" to 1), save.farmhands[1].snapshot.fishCaught)
        assertEquals(mapOf("Sam" to friendly(500)), save.farmhands[1].snapshot.friendship)
        assertEquals("Ben", save.farmhands[0].snapshot.header.farmerName)
        assertEquals("111", save.farmhands[0].snapshot.header.uniqueMultiplayerId)
        assertEquals("the empty cabin", listOf(skipped("", SaveSkippedFarmhand.Reason.BLANK_CABIN)), save.skippedFarmhands)
        assertEquals("the host's warnings are unchanged by farmhands", snapshot(farmhands = "").warnings, save.warnings)
    }

    @Test
    fun testWalnutsAndBundlesAreReadOnceAsShared() {
        // A farmhand carrying its own goldenWalnutsFound must not replace the world's (read once, outside farmhands).
        val decoy = "<Farmer>" + farmer("Ben", "111", extra = "<goldenWalnutsFound>99</goldenWalnutsFound>") + "</Farmer>"
        val save = snapshot(farmhands = decoy)
        assertEquals(12, save.goldenWalnutsFound)
        assertEquals(setOf("Bush_IslandEast_17_37"), save.walnutsCollected)
        assertEquals(mapOf(23 to listOf(true)), save.bundleProgress)
        assertEquals(setOf(23), save.completedBundles)
        val ben = save.farmhands.first().snapshot
        assertEquals(0, ben.goldenWalnutsFound)
        assertEquals(emptySet<String>(), ben.walnutsCollected)
        assertEquals(emptyMap<Int, List<Boolean>>(), ben.bundleProgress)
        assertEquals(emptyMap<String, String>(), ben.bundleDefinitions)
        assertEquals(emptySet<String>(), ben.museumDonations)
        assertFalse(
            "world sections are never a farmhand's",
            ben.warnings.contains(SaveParseWarning.MissingSection("CommunityCenter")),
        )
        assertTrue(
            "a farmhand's own missing section is",
            ben.warnings.contains(SaveParseWarning.MissingSection("basicShipped")),
        )
    }

    /** G0: the host's snapshot is the same with or without farmhands in the file. */
    @Test
    fun testTheHostSnapshotIgnoresFarmhands() {
        val with = snapshot(farmhands = coopFarmhands)
        val without = snapshot(farmhands = "")
        assertEquals(2, with.farmhands.size)
        assertEquals(without, with.copy(farmhands = emptyList(), skippedFarmhands = emptyList()))
    }

    @Test
    fun testAFarmhandWithoutAnIdOrWithARepeatedIdIsSkipped() {
        val farmhands = "<Farmer>" + farmer("Decoy", null) + "</Farmer>" +
            "<Farmer>" + farmer("Ben", "111") + "</Farmer>" +
            "<Farmer>" + farmer("Ben again", "111") + "</Farmer>" +
            "<Farmer>" + farmer("Host twin", "-571") + "</Farmer>"
        val save = snapshot(farmhands = farmhands)
        assertEquals(listOf("Ben"), save.farmhands.map { it.name })
        assertEquals(
            listOf(
                skipped("Decoy", SaveSkippedFarmhand.Reason.NO_UNIQUE_MULTIPLAYER_ID),
                skipped("Ben again", SaveSkippedFarmhand.Reason.DUPLICATE_ID),
                skipped("Host twin", SaveSkippedFarmhand.Reason.DUPLICATE_ID),
            ),
            save.skippedFarmhands,
        )
    }

    /**
     * R52: the farmhand loop has a fixed cap and guard, and a large save still reads quickly. The 2 s limit is iOS's;
     * the document is about 1 MB.
     */
    @Test(timeout = 20_000)
    fun testTheFarmhandCapHoldsAndParsingStaysQuick() {
        val fishes = (0 until 50).joinToString("") { fish("(O)${100 + it}", 1) }
        val farmhands = (0 until 200).joinToString("") { "<Farmer>" + farmer("P$it", "${1000 + it}", fishes) + "</Farmer>" }
        val start = System.nanoTime()
        val save = snapshot(farmhands = farmhands)
        val elapsed = (System.nanoTime() - start) / 1e9
        assertEquals(64, SaveSnapshot.FARMHAND_LIMIT)
        assertEquals(64, save.farmhands.size)
        assertEquals("P63", save.farmhands.last().name)
        assertEquals(50, save.farmhands.last().snapshot.fishCaught.size)
        assertEquals(136, save.skippedFarmhands.size)
        assertTrue(save.skippedFarmhands.all { it.reason == SaveSkippedFarmhand.Reason.OVER_LIMIT })
        assertEquals("the first one past the cap", "P64", save.skippedFarmhands.first().name)
        assertTrue("200 farmhands × 50 fish read in $elapsed s", elapsed < 2)
    }

    /**
     * G0: before 1.6 a farmhand is its cabin's `farmhand` (stardew-checkup.js `farmhandSelector = 'farmhand'`); the
     * unchanged reader reads it, so it imports (not a warning).
     */
    @Test
    fun testAPre16CabinFarmhandImportsThroughTheUnchangedReader() {
        val cabin = "<GameLocation xsi:type=\"Farm\"><name>Farm</name><buildings><Building><indoors xsi:type=\"Cabin\">\n" +
            "  <farmhand>" + farmer("Ben", "111", fish("132", 2), friend("Abigail", 1000)) + "</farmhand>\n" +
            "</indoors></Building><Building><indoors xsi:type=\"Cabin\"><farmhand>" + farmer("", "333") + "</farmhand>\n" +
            "</indoors></Building></buildings></GameLocation>"
        val save = snapshot(farmhands = "", locations = cabin, version = "1.5.6.22018")
        assertEquals(listOf("Ben"), save.farmhands.map { it.name })
        assertEquals(
            "1.5 bare id, qualified as for the host",
            mapOf("(O)132" to 2),
            save.farmhands.first().snapshot.fishCaught,
        )
        assertEquals(1000, save.farmhands.first().snapshot.friendship["Abigail"]?.points)
        assertNull("1.5: no mastery", save.farmhands.first().snapshot.masteryExp)
        assertEquals(listOf(SaveSkippedFarmhand.Reason.BLANK_CABIN), save.skippedFarmhands.map { it.reason })
        assertEquals("the host unchanged", mapOf("(O)145" to 3), save.fishCaught)
        assertEquals("the Community Center still reads", mapOf(23 to listOf(true)), save.bundleProgress)
    }

    // The committed co-op save (Android only: the sprint-6b exit demo picks it)

    /**
     * `saves/coop16/coop16` is [CoopSaveFixture.farmXml] byte for byte and `saves/coop16/SaveGameInfo` is pc16's, so the
     * files cannot drift; the folder reader reads the folder as a save with two farmhands and the blank cabin skipped.
     */
    @Test
    fun theCommittedCoopSaveIsTheFixture() {
        val farm = CoopSaveFixture.committed(CoopSaveFixture.FOLDER)
        val info = CoopSaveFixture.committed("SaveGameInfo")
        assertArrayEquals(CoopSaveFixture.farmXml().toByteArray(Charsets.UTF_8), farm)
        assertArrayEquals(SaveFixtures.bytes("pc16.SaveGameInfo"), info)

        val entries = listOf(
            SaveFolderEntry(CoopSaveFixture.FOLDER) { ByteArrayInputStream(farm) },
            SaveFolderEntry("SaveGameInfo") { ByteArrayInputStream(info) },
        )
        val save = SaveFolderReader.snapshot(CoopSaveFixture.FOLDER, entries)
        assertEquals(SaveFixtures.pcHeader, save.header)
        assertEquals(SaveFixtures.pcHeader, SaveFolderReader.read(CoopSaveFixture.FOLDER, entries))
        assertEquals(listOf("Ben", "Ana"), save.farmhands.map { it.name })
        assertEquals(listOf(CoopSaveFixture.BEN_ID, CoopSaveFixture.ANA_ID), save.farmhands.map { it.uniqueMultiplayerId })
        assertEquals(listOf(skipped("", SaveSkippedFarmhand.Reason.BLANK_CABIN)), save.skippedFarmhands)
        val (ben, ana) = save.farmhands.map { it.snapshot }
        assertEquals(mapOf("(O)132" to 2), ben.fishCaught)
        assertEquals(mapOf("Abigail" to friendly(1000)), ben.friendship)
        assertEquals(mapOf("(O)136" to 2), ana.fishCaught)
        assertEquals(mapOf("Sam" to friendly(500)), ana.friendship)
        assertEquals(
            SaveFixtures.pcHeader.copy(farmerName = "Ben", uniqueMultiplayerId = CoopSaveFixture.BEN_ID),
            ben.header,
        )

        // Everything but the farmhands is pc16 as written: pc16's own farmhand (Decoy, no id) is skipped there.
        val pc16 = SaveFolderReader.snapshot(
            ByteArrayInputStream(SaveFixtures.bytes("pc16.farm")),
            ByteArrayInputStream(SaveFixtures.bytes("pc16.SaveGameInfo")),
        )
        assertEquals(emptyList<SaveFarmhand>(), pc16.farmhands)
        assertEquals(listOf(skipped("Decoy", SaveSkippedFarmhand.Reason.NO_UNIQUE_MULTIPLAYER_ID)), pc16.skippedFarmhands)
        assertEquals(
            pc16.copy(skippedFarmhands = emptyList()),
            save.copy(farmhands = emptyList(), skippedFarmhands = emptyList()),
        )
    }

    // Android only: the roots

    /** The two farmhand roots, and where a farmhand's children go for each. */
    private enum class Root {
        /** 1.6: `SaveGame/farmhands/Farmer`. */
        FARMHANDS_16 {
            override fun farmhands(children: List<String>) = children.joinToString("") { "<Farmer>$it</Farmer>" }

            override fun locations(children: List<String>) = ""
        },

        /** Before 1.6: `SaveGame/locations/GameLocation/buildings/Building/indoors/farmhand`. */
        CABIN_PRE_16 {
            override fun farmhands(children: List<String>) = ""

            override fun locations(children: List<String>) =
                "<GameLocation xsi:type=\"Farm\"><name>Farm</name><buildings>" +
                    children.joinToString("") { "<Building><indoors xsi:type=\"Cabin\"><farmhand>$it</farmhand></indoors></Building>" } +
                    "</buildings></GameLocation>"
        },
        ;

        abstract fun farmhands(children: List<String>): String

        abstract fun locations(children: List<String>): String
    }

    /** A save whose farmhands (each given as its children) sit under [root]. */
    private fun snapshotUnder(root: Root, vararg children: String, moreLocations: String = "", hostExtra: String = ""): SaveSnapshot =
        snapshot(
            farmhands = root.farmhands(children.asList()),
            locations = root.locations(children.asList()) + moreLocations,
            hostExtra = hostExtra,
        )

    /** The host and the world of [farmXml], which no farmhand may change. */
    private fun assertHostAndWorldUnchanged(root: Root, save: SaveSnapshot) {
        assertEquals("$root", "Mira", save.header.farmerName)
        assertEquals("$root", "-571", save.header.uniqueMultiplayerId)
        assertEquals("$root", mapOf("(O)145" to 3), save.fishCaught)
        assertEquals("$root", mapOf("Sam" to friendly(2499)), save.friendship)
        assertEquals("$root", 12, save.goldenWalnutsFound)
        assertEquals("$root", setOf("Bush_IslandEast_17_37"), save.walnutsCollected)
        assertEquals("$root", mapOf(23 to listOf(true)), save.bundleProgress)
        assertEquals("$root", setOf("Vault/23"), save.bundleDefinitions.keys)
        assertEquals("$root", emptyList<String>(), save.unmappedKeys)
    }

    /** iOS `playerRoot` (148-157), stack by stack: element names at fixed places only. */
    @Test
    fun thePlayerRootsAreTheHostsAndTheTwoFarmhandForms() {
        fun root(path: String) = SaveProgressCollector.playerRoot(path.split('/'))
        assertEquals(true, root("SaveGame/player"))
        assertEquals(false, root("SaveGame/farmhands/Farmer"))
        assertEquals(false, root("SaveGame/locations/GameLocation/buildings/Building/indoors/farmhand"))
        assertEquals("iOS asks for four names or more", false, root("SaveGame/locations/indoors/farmhand"))
        val others = listOf(
            "SaveGame", "player", "Farmer", "SaveGame/Farmer", "SaveGame/farmhands", "SaveGame/player/player",
            "Other/player", "Other/farmhands/Farmer", "Other/locations/GameLocation/indoors/farmhand",
            "SaveGame/farmhands/farmhand", "SaveGame/farmhands/Farmer/Farmer", "SaveGame/farmhands/x/Farmer",
            "SaveGame/x/farmhands/Farmer", "SaveGame/player/farmhands/Farmer", "SaveGame/locations/Farmer",
            "SaveGame/farmhands/indoors/farmhand", "SaveGame/player/x/indoors/farmhand",
            "SaveGame/x/locations/indoors/farmhand", "SaveGame/locations/farmhand", "SaveGame/indoors/farmhand",
            "SaveGame/locations/GameLocation/farmhand", "SaveGame/locations/GameLocation/indoors/Farmer",
            "SaveGame/locations/GameLocation/indoors/x/farmhand", "SaveGame/locations/GameLocation/indoors/farmhand/x",
            "SaveGame/locations/GameLocation/Indoors/farmhand", "SaveGame/locations/GameLocation/indoors/Farmhand",
        )
        for (path in others) assertNull(path, root(path))
    }

    /**
     * A player root is matched only outside a player: nothing named like a root inside a farmhand or inside the host
     * starts another player, and nothing in it is read as anyone's. The world sections a farmhand carries (walnuts,
     * `bundleData`, `collectedNutTracker`) are not the world's, although they come first in the document.
     */
    @Test
    fun rootsInsideAPlayerAndWorldSectionsInsideAFarmhandAreNotRead() {
        val inner = farmer("Inner", "999", fish("(O)999", 9), friend("Kent", 9))
        val nested = "<player>$inner</player><Farmer>$inner</Farmer><farmhands><Farmer>$inner</Farmer></farmhands>" +
            "<indoors><farmhand>$inner</farmhand></indoors>"
        val world = "<goldenWalnutsFound>99</goldenWalnutsFound>" +
            "<bundleData><item><key><string>Pantry/9</string></key><value><string>Broken</string></value></item></bundleData>" +
            "<collectedNutTracker><string>Decoy</string></collectedNutTracker>"
        for (root in Root.entries) {
            val save = snapshotUnder(
                root,
                farmer("Ben", "111", fish("(O)132", 2), friend("Abigail", 1000), extra = nested + world),
                hostExtra = nested,
            )
            assertHostAndWorldUnchanged(root, save)
            assertEquals("$root", listOf("Ben"), save.farmhands.map { it.name })
            assertEquals("$root", emptyList<SaveSkippedFarmhand>(), save.skippedFarmhands)
            val ben = save.farmhands.single().snapshot
            assertEquals("$root", mapOf("(O)132" to 2), ben.fishCaught)
            assertEquals("$root", mapOf("Abigail" to friendly(1000)), ben.friendship)
            assertEquals("$root", 0, ben.goldenWalnutsFound)
            assertEquals("$root", emptyMap<String, String>(), ben.bundleDefinitions)
            assertEquals("$root", emptySet<String>(), ben.walnutsCollected)
            assertEquals("$root", emptyList<String>(), ben.unmappedKeys)
        }
    }

    /**
     * A pre-1.6 cabin's `indoors/farmhand` inside a world section (the Community Center's `bundles`) is no farmhand:
     * roots are looked for only outside a section, as iOS (`didStart` 111-130), and the bundles read as before.
     */
    @Test
    fun aCabinFarmhandInsideTheCommunityCenterBundlesIsNotAFarmhand() {
        val inner = "<indoors><farmhand>" + farmer("Inner", "999", fish("(O)999", 9)) + "</farmhand></indoors>"
        val farm = farmXml(farmhands = "").replace("<bundles><item>", "<bundles>$inner<item>")
        assertTrue(farm.contains("<bundles>$inner<item>"))
        val save = SaveFolderReader.snapshot(openFarm = { ByteArrayInputStream(farm.toByteArray(Charsets.UTF_8)) }, openSaveGameInfo = null)
        assertEquals(emptyList<SaveFarmhand>(), save.farmhands)
        assertEquals(emptyList<SaveSkippedFarmhand>(), save.skippedFarmhands)
        assertEquals(mapOf(23 to listOf(true)), save.bundleProgress)
        assertEquals(snapshot(farmhands = ""), save)
    }

    /**
     * A farmhand's snapshot: its header is the save's with its own name and id and no warnings (iOS 233-236), its
     * `stats` sections read as the host's do, its warnings name the player sections only, and the first `name` and
     * `UniqueMultiplayerID` win (iOS 180).
     */
    @Test
    fun aFarmhandsSnapshotHasItsOwnHeaderStatsAndPlayerWarnings() {
        val stats = "<stats><specificMonstersKilled><item><key><string>Bat</string></key><value><int>7</int></value></item>" +
            "</specificMonstersKilled><Values><item><key><string>MasteryExp</string></key><value><unsignedInt>15</unsignedInt>" +
            "</value></item><item><key><string>mastery_2</string></key><value><unsignedInt>1</unsignedInt></value></item>" +
            "</Values></stats><name>Second</name><UniqueMultiplayerID>222</UniqueMultiplayerID>"
        for (root in Root.entries) {
            val farm = farmXml(
                farmhands = root.farmhands(listOf(farmer(" Ben ", "111", fish("(O)132", 2), extra = stats))),
                locations = root.locations(listOf(farmer(" Ben ", "111", fish("(O)132", 2), extra = stats))),
            ).toByteArray(Charsets.UTF_8)
            // A SaveGameInfo for another farmer: the host's header carries the mismatch warning, a farmhand's none.
            val info = SaveFixtures.text("pc16.SaveGameInfo").replace("Mira", "Other").toByteArray(Charsets.UTF_8)
            val save = SaveFolderReader.snapshot(ByteArrayInputStream(farm), ByteArrayInputStream(info))
            assertTrue("$root: the host's header has no warning to drop", save.header.warnings.isNotEmpty())
            val ben = save.farmhands.single()
            assertEquals("$root", "Ben", ben.name)
            assertEquals("$root", "111", ben.uniqueMultiplayerId)
            assertEquals(
                "$root",
                save.header.copy(farmerName = "Ben", uniqueMultiplayerId = "111", warnings = emptyList()),
                ben.snapshot.header,
            )
            assertEquals("$root", mapOf("Bat" to 7), ben.snapshot.monsterKills)
            assertEquals("$root", 15, ben.snapshot.masteryExp)
            assertEquals("$root", setOf(2), ben.snapshot.masteryClaimed)
            assertEquals(
                "$root",
                listOf("mailReceived", "cookingRecipes", "recipesCooked", "craftingRecipes", "basicShipped", "secretNotesSeen", "achievements")
                    .map { SaveParseWarning.MissingSection(it) },
                ben.snapshot.warnings,
            )
            assertEquals("$root", emptyList<SaveFarmhand>(), ben.snapshot.farmhands)
            assertEquals("$root", emptyList<SaveSkippedFarmhand>(), ben.snapshot.skippedFarmhands)
        }
    }

    // Android only: the cap

    /** The cap counts farmhand roots, blank cabins included (iOS 125-126): the 65th root is over the limit. */
    @Test
    fun theSixtyFifthFarmhandRootIsOverTheLimitUnderBothRoots() {
        fun named(range: IntRange) = range.map { farmer("P$it", "${1000 + it}", fish("(O)132", 2)) }
        for (root in Root.entries) {
            val atLimit = snapshotUnder(root, *named(0 until 64).toTypedArray())
            assertEquals("$root", 64, atLimit.farmhands.size)
            assertEquals("$root", emptyList<SaveSkippedFarmhand>(), atLimit.skippedFarmhands)

            val over = snapshotUnder(root, *named(0 until 65).toTypedArray())
            assertEquals("$root", (0 until 64).map { "P$it" }, over.farmhands.map { it.name })
            assertEquals("$root", listOf(skipped("P64", SaveSkippedFarmhand.Reason.OVER_LIMIT)), over.skippedFarmhands)
            assertHostAndWorldUnchanged(root, over)

            val blanks = (0 until 64).map { farmer("", "${2000 + it}") }
            val afterBlanks = snapshotUnder(root, *(blanks + named(0 until 1)).toTypedArray())
            assertEquals("$root", emptyList<SaveFarmhand>(), afterBlanks.farmhands)
            assertEquals(
                "$root",
                List(64) { skipped("", SaveSkippedFarmhand.Reason.BLANK_CABIN) } + skipped("P0", SaveSkippedFarmhand.Reason.OVER_LIMIT),
                afterBlanks.skippedFarmhands,
            )
        }
    }

    /** Reads [farm] with a collector the test keeps, so it can count what the collector holds. */
    private fun collect(farm: String): Pair<SaveProgressCollector, SaveSnapshot> {
        val collector = SaveProgressCollector()
        val header = SaveFolderReader.readFarmFile(ByteArrayInputStream(farm.toByteArray(Charsets.UTF_8)), collector)
        return collector to collector.snapshot(header)
    }

    /**
     * Android only (ticket Decisions): a flood of empty farmhand roots allocates a bounded amount. The collector keeps
     * [SaveSnapshot.FARMHAND_LIMIT] farmhands with section storage and [SaveProgressCollector.MAX_OVER_LIMIT_LISTED]
     * more without; the rest are read over. Asserted by count, not by time; iOS keeps every root (126).
     */
    @Test(timeout = 10_000)
    fun aFloodOfEmptyFarmhandRootsKeepsABoundedNumberUnderBothRoots() {
        val flood = 200_000
        val listed = SaveProgressCollector.MAX_OVER_LIMIT_LISTED
        val forms = mapOf(
            Root.FARMHANDS_16 to farmXml(farmhands = "<Farmer/>".repeat(flood)),
            Root.CABIN_PRE_16 to farmXml(
                farmhands = "",
                locations = "<GameLocation xsi:type=\"Farm\"><buildings><Building>" +
                    "<indoors><farmhand/></indoors>".repeat(flood) + "</Building></buildings></GameLocation>",
            ),
        )
        for ((root, farm) in forms) {
            val (collector, save) = collect(farm)
            assertEquals("$root", 64 + listed, collector.keptFarmhandCount)
            assertEquals("$root", 64, collector.farmhandSectionsCount)
            assertEquals("$root", emptyList<SaveFarmhand>(), save.farmhands)
            assertEquals(
                "$root",
                List(64) { skipped("", SaveSkippedFarmhand.Reason.BLANK_CABIN) } +
                    List(listed) { skipped("", SaveSkippedFarmhand.Reason.OVER_LIMIT) },
                save.skippedFarmhands,
            )
            assertHostAndWorldUnchanged(root, save)
        }
    }

    /**
     * A farmhand past the cap gets no section storage, whatever it holds: only its name is kept, for the first
     * [SaveProgressCollector.MAX_OVER_LIMIT_LISTED] of them.
     */
    @Test(timeout = 10_000)
    fun farmhandsPastTheCapHoldNoSectionsUnderBothRoots() {
        val total = 20_000
        val listed = SaveProgressCollector.MAX_OVER_LIMIT_LISTED
        val children = (0 until total).map {
            farmer("P$it", "${1000 + it}", fish("(O)132", 2), friend("Abigail", 1000), extra = "<goldenWalnutsFound>99</goldenWalnutsFound>")
        }
        for (root in Root.entries) {
            val (collector, save) = collect(farmXml(farmhands = root.farmhands(children), locations = root.locations(children)))
            assertEquals("$root", 64 + listed, collector.keptFarmhandCount)
            assertEquals("$root", 64, collector.farmhandSectionsCount)
            assertEquals("$root", (0 until 64).map { "P$it" }, save.farmhands.map { it.name })
            assertTrue("$root", save.farmhands.all { it.snapshot.fishCaught == mapOf("(O)132" to 2) })
            assertEquals(
                "$root",
                (64 until 64 + listed).map { skipped("P$it", SaveSkippedFarmhand.Reason.OVER_LIMIT) },
                save.skippedFarmhands,
            )
            assertHostAndWorldUnchanged(root, save)
        }
    }

    // Android only: a crafted file under a farmhand root (the host's cases are SaveProgressRulesTest's)

    private fun name(length: Int) = "N" + "x".repeat(length - 1)

    /**
     * Names at [SaveXmlReader.MAX_NAME_LENGTH] with many children read in linear time under a farmhand root, under
     * its `stats` and inside an item's key and value, and the sections beside them still read. A cabin's farmhand also
     * reads below long-named ancestors (its root is matched by the last two names, at fixed places). The children reuse
     * 100 names.
     */
    @Test(timeout = 5_000)
    fun longNamesWithManyChildrenReadInLinearTimeUnderBothFarmhandRoots() {
        val long = name(SaveXmlReader.MAX_NAME_LENGTH)
        val many = StringBuilder()
        repeat(60_000) { many.append("<a").append(it % 100).append("/>") }
        val ben = "<name>Ben</name><UniqueMultiplayerID>111</UniqueMultiplayerID><$long>$many</$long><stats><$long>$many</$long>" +
            "<Values><item><key><string>MasteryExp</string></key><value><unsignedInt>15</unsignedInt></value></item></Values></stats>" +
            "<fishCaught><item><key><string>(O)132</string><$long>$many</$long></key>" +
            "<value><ArrayOfInt><int>2</int></ArrayOfInt><$long>$many</$long></value></item>" +
            "<item><key><string>(O)128</string></key><value><ArrayOfInt><int>1</int></ArrayOfInt></value></item></fishCaught>"
        val deepCabin = "<GameLocation xsi:type=\"Farm\"><$long><$long><indoors><farmhand>" +
            farmer("Ana", "222", fish("(O)136", 1)) + "</farmhand></indoors>$many</$long></$long></GameLocation>"
        for (root in Root.entries) {
            val save = snapshotUnder(root, ben, moreLocations = deepCabin)
            assertHostAndWorldUnchanged(root, save)
            assertEquals("$root", listOf("Ben", "Ana"), save.farmhands.map { it.name })
            val read = save.farmhands[0].snapshot
            assertEquals("$root", mapOf("(O)132" to 2, "(O)128" to 1), read.fishCaught)
            assertEquals("$root", 15, read.masteryExp)
            assertEquals("$root", emptyList<String>(), read.unmappedKeys)
            assertEquals("$root", mapOf("(O)136" to 1), save.farmhands[1].snapshot.fishCaught)
        }
    }

    /**
     * A 60 000-deep staircase reads in linear time and memory inside a farmhand's item (the item-leaf depth cap holds
     * there: a key nested past it is not read), directly under a farmhand root (a section named at its bottom is too
     * deep to be one), and above a cabin's farmhand (found 60 000 elements down by its last two names). The 5 s budget is
     * ASV-488's: a path joined per element (the square of the depth) takes far longer.
     */
    @Test(timeout = 5_000)
    fun aDeepStaircaseReadsUnderBothFarmhandRoots() {
        val depth = 60_000
        val up = StringBuilder(depth * 7)
        repeat(depth) { up.append("<a><b/>") }
        val down = "</a>".repeat(depth)
        val ben = "<name>Ben</name><UniqueMultiplayerID>111</UniqueMultiplayerID><fishCaught>" +
            "<item><key>$up$down</key><value><ArrayOfInt><int>9</int></ArrayOfInt></value></item>" +
            fish("(O)132", 2) +
            "<item><key><a><b><string>(O)128</string></b></a></key><value><ArrayOfInt><int>1</int></ArrayOfInt></value></item>" +
            "</fishCaught><friendshipData>" +
            "<item><key><string>Krobus</string></key><value><Friendship><Points>2500</Points><Status>Married</Status>" +
            "<RoommateMarriage>true</RoommateMarriage></Friendship></value></item></friendshipData>" +
            "$up<basicShipped><item><key><int>24</int></key><value><int>2</int></value></item></basicShipped>$down"
        val deepCabin = "<GameLocation xsi:type=\"Farm\">$up<indoors><farmhand>" +
            farmer("Cleo", "444", fish("(O)136", 1)) + "</farmhand></indoors>$down</GameLocation>"
        for (root in Root.entries) {
            val save = snapshotUnder(root, ben, moreLocations = deepCabin)
            assertHostAndWorldUnchanged(root, save)
            assertEquals("$root", listOf("Ben", "Cleo"), save.farmhands.map { it.name })
            val read = save.farmhands[0].snapshot
            assertEquals("$root: a key past the depth cap is not read", mapOf("(O)132" to 2), read.fishCaught)
            assertEquals("$root: the staircase's first leaf is an empty key", listOf("fishCaught:"), read.unmappedKeys)
            assertEquals("$root", SaveFriendship(2500, SaveFriendshipStatus.Roommate), read.friendship["Krobus"])
            assertEquals("$root: basicShipped at the staircase's bottom is no section", emptyMap<String, Int>(), read.shipped)
            assertTrue("$root", read.warnings.contains(SaveParseWarning.MissingSection("basicShipped")))
            assertEquals("$root", mapOf("(O)136" to 1), save.farmhands[1].snapshot.fishCaught)
        }
    }

    /**
     * Whitespace between closing tags builds up in the text buffer; it is read once, at a leaf or at the end of a
     * farmhand's `name`, never at every element end (the square of its size). Inside an item's key and inside `name`.
     * The 5 s budget is ASV-488's: the text read at every element end takes far longer.
     */
    @Test(timeout = 5_000)
    fun whitespaceBetweenClosingTagsReadsInLinearTimeUnderBothFarmhandRoots() {
        val k = 12_000
        val spaces = " ".repeat(1_000)
        val text = StringBuilder(k * 1_010)
        repeat(k) { text.append("<a>") }
        repeat(k) { text.append("</a>").append(spaces) }
        val ben = "<name>${text}Ben</name><UniqueMultiplayerID>111</UniqueMultiplayerID>" +
            "<fishCaught><item><key>$text<string>(O)132</string></key>" +
            "<value><ArrayOfInt><int>2</int></ArrayOfInt></value></item></fishCaught>"
        for (root in Root.entries) {
            val save = snapshotUnder(root, ben)
            assertHostAndWorldUnchanged(root, save)
            assertEquals("$root", listOf("Ben"), save.farmhands.map { it.name })
            assertEquals("$root", mapOf("(O)132" to 2), save.farmhands.single().snapshot.fishCaught)
        }
    }

    /** Many children under a farmhand root (ten names) and many items in one of its sections read, each once. */
    @Test(timeout = 5_000)
    fun manyChildrenUnderAFarmhandRootReadUnderBothRoots() {
        val many = StringBuilder()
        repeat(300_000) { many.append("<a").append(it % 10).append("/>") }
        val items = 20_000
        val fishes = StringBuilder()
        repeat(items) { fishes.append(fish("(O)$it", it % 7 + 1)) }
        val ben = "$many<name>Ben</name>$many<UniqueMultiplayerID>111</UniqueMultiplayerID>" +
            "<fishCaught>$fishes</fishCaught>$many"
        for (root in Root.entries) {
            val save = snapshotUnder(root, ben)
            assertHostAndWorldUnchanged(root, save)
            assertEquals("$root", listOf("Ben"), save.farmhands.map { it.name })
            assertEquals("$root", "111", save.farmhands.single().uniqueMultiplayerId)
            val caught = save.farmhands.single().snapshot.fishCaught
            assertEquals("$root", items, caught.size)
            assertEquals("$root", 1, caught["(O)0"])
            assertEquals("$root", (items - 1) % 7 + 1, caught["(O)${items - 1}"])
            assertEquals("$root", emptyList<String>(), save.farmhands.single().snapshot.unmappedKeys)
        }
    }

    // Farmhand diffs (ASV-484; iOS 166-212)

    private fun emptyFarm(): CurrentFarmState =
        CurrentFarmState(
            date = SaveFarmDate(day = 1, season = SaveSeason.SPRING, year = 1),
            farmType = SaveFarmType.STANDARD,
            fish = CategoryState(known = mapOf("Sunfish" to "Sunfish", "Catfish" to "Catfish", "Tuna" to "Tuna")),
            friendship = FriendshipState(known = mapOf("abigail" to "Abigail", "sam" to "Sam")),
        )

    private val diffMapping =
        SaveImportMapping(
            fish =
                mapOf(
                    "(O)145" to "Sunfish",
                    "(O)143" to "Catfish",
                    "(O)130" to "Tuna",
                    "(O)132" to "Bream",
                    "(O)136" to "Largemouth Bass",
                ),
            villagers = mapOf("Abigail" to "abigail", "Sam" to "sam"),
        )

    private fun CurrentFarmState.withFish(vararg known: String, done: Set<String> = fish.done): CurrentFarmState =
        copy(fish = fish.copy(known = fish.known + known.associateWith { it }, done = done))

    @Test
    fun testFarmhandDiffsCarryOnlyPerPlayerCategories() {
        val known = emptyFarm().withFish("Bream", done = setOf("Bream"))
        val save = snapshot(farmhands = coopFarmhands)
        val empty = emptyFarm().withFish("Bream", "Largemouth Bass")
        val imports =
            FarmhandImport.make(
                farmhands = save.farmhands,
                known = KnownCoopPlayers(players = mapOf("111" to KnownCoopPlayers.Player(name = "Benny", state = known))),
                empty = empty,
                mapping = diffMapping,
            )
        assertEquals(listOf(FarmhandImport.Status.Existing(name = "Benny"), FarmhandImport.Status.New), imports.map { it.status })
        for (farmhand in imports) {
            assertTrue(farmhand.name, ImportCategory.perPlayer.containsAll(farmhand.diff.categories.keys))
            assertEquals(emptyList<ImportInformation>(), farmhand.diff.information)
        }
        assertEquals("Ben's bream is already done on his player", emptySet<String>(), imports[0].diff[ImportCategory.FISH].toComplete)
        assertEquals(
            listOf<FarmImportChange>(FarmImportChange.Hearts(villagerId = "abigail", from = null, to = 4)),
            imports[0].diff[ImportCategory.FRIENDSHIP].changed,
        )
        assertEquals("Ana diffs against an empty farm", setOf("Largemouth Bass"), imports[1].diff[ImportCategory.FISH].toComplete)
        assertTrue(imports[1].writes)
        assertEquals(
            setOf(
                ImportCategory.FISH,
                ImportCategory.COOKING,
                ImportCategory.FRIENDSHIP,
                ImportCategory.CRAFTING,
                ImportCategory.SHIPPED,
                ImportCategory.SECRET_NOTES,
                ImportCategory.MONSTERS,
                ImportCategory.MASTERY,
            ),
            ImportCategory.perPlayer,
        )
    }

    @Test
    fun testARemovedPlayerIsNeverReimported() {
        val save = snapshot(farmhands = coopFarmhands)
        val imports =
            FarmhandImport.make(
                farmhands = save.farmhands,
                known = KnownCoopPlayers(removed = setOf("111")),
                empty = emptyFarm(),
                mapping = diffMapping,
            )
        assertEquals(FarmhandImport.Status.Removed, imports[0].status)
        assertTrue(imports[0].diff.isEmpty)
        assertFalse(imports[0].writes)
        assertEquals(FarmhandImport.Status.New, imports[1].status)
    }

    /**
     * Android only. A farmhand's snapshot covers the world's sections too (its warnings never name them), so its full
     * diff would hold date, farm type, the Community Center (the farm's remixed flag cleared) and the museum (the
     * farm's donations un-done); the farmhand diff drops them all and never writes them. A removed player is checked
     * before a live one with the same id, and an existing player with nothing to change writes nothing.
     */
    @Test
    fun aFarmhandDiffNeverCarriesTheWorldsCategories() {
        val save = snapshot(farmhands = coopFarmhands)
        val ben = save.farmhands.first { it.uniqueMultiplayerId == "111" }
        val world =
            emptyFarm().copy(
                date = SaveFarmDate(day = 9, season = SaveSeason.WINTER, year = 4),
                farmType = SaveFarmType.BEACH,
                remixedBundles = true,
                museum = CategoryState(done = setOf("mineral|Emerald")),
            )
        val worldMapping = diffMapping.copy(museum = mapOf("(O)60" to "mineral|Emerald"))
        val full = FarmImportDiff.make(current = world, incoming = ben.snapshot, mapping = worldMapping)
        for (category in listOf(ImportCategory.DATE, ImportCategory.FARM_TYPE, ImportCategory.COMMUNITY_CENTER, ImportCategory.MUSEUM)) {
            assertFalse("the full diff would write $category", full[category].isEmpty)
        }
        val upToDate = world.applying(full, ImportCategory.perPlayer)
        val imports =
            FarmhandImport.make(
                farmhands = listOf(ben),
                known =
                    KnownCoopPlayers(
                        players = mapOf("111" to KnownCoopPlayers.Player(name = "Ben", state = upToDate)),
                    ),
                empty = world,
                mapping = worldMapping,
            )
        assertEquals(listOf(FarmhandImport.Status.Existing(name = "Ben")), imports.map { it.status })
        assertEquals(full.categories.filterKeys { it in ImportCategory.perPlayer }.keys, imports.single().diff.categories.keys)
        assertTrue("${imports.single().diff}", imports.single().diff.isEmpty)
        assertFalse(imports.single().writes)

        val removedAndLive =
            KnownCoopPlayers(
                players = mapOf("111" to KnownCoopPlayers.Player(name = "Ben", state = world)),
                removed = setOf("111"),
            )
        val removed = FarmhandImport.make(listOf(ben), removedAndLive, world, worldMapping).single()
        assertEquals(FarmImportDiff(), removed.diff)
        assertEquals(FarmhandImport.Status.Removed, removed.status)
        assertEquals("111", removed.id)
    }

    /** Android only. `make` takes at most [SaveSnapshot.FARMHAND_LIMIT] farmhands, in order, as iOS `prefix`. */
    @Test
    fun makeTakesAtMostTheFarmhandLimit() {
        val ben = snapshot(farmhands = coopFarmhands).farmhands.first()
        val many = (0 until SaveSnapshot.FARMHAND_LIMIT + 3).map { ben.copy(name = "P$it", uniqueMultiplayerId = "${1000 + it}") }
        val imports = FarmhandImport.make(many, KnownCoopPlayers(), emptyFarm(), diffMapping)
        assertEquals(64, imports.size)
        assertEquals((0 until 64).map { "${1000 + it}" }, imports.map { it.uniqueMultiplayerId })
        assertTrue(imports.all { it.status == FarmhandImport.Status.New && it.writes })
    }
}
