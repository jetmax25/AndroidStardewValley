package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * The progress pass ([SaveSnapshot]) on the committed fixtures (`app/src/test/resources/saves/`, ASV-474's copies):
 * iOS `SaveImportProgressTests` at `034ccf35` (`StardewValleyGuide/StardewValleyGuideTests/SaveImportProgressTests.swift`),
 * by name, with iOS's assertions. The values are the ones written in `pc16.farm.xml` (its second comment lists them),
 * so a collector change that moves a value fails here. The ten-megabyte timing case is
 * [SaveSnapshotPerformanceTest] (ASV-109: wall-clock checks run only in `./gradlew performanceTest`).
 *
 * Fixtures are read as production reads them: a fixture through the folder form of [SaveFolderReader.snapshot]
 * ([SaveFixtures.snapshot]; iOS `snapshot(ofFixture:)`), an edited text through [SaveImportReader.read] with the farm
 * file picked on its own (iOS `snapshot(ofText:named:)`). The co-op save `coop16` is pinned by
 * `CoopSaveRulesTest.theCommittedCoopSaveIsTheFixture` (ASV-482) and not again here.
 */
class SaveImportProgressTest {
    // Helpers

    private fun snapshot(ofFixture: String): SaveSnapshot = SaveFixtures.snapshot(ofFixture)

    /** [text] as a farm file picked on its own, no `SaveGameInfo` (iOS `snapshot(ofText:named:)`). */
    private fun snapshot(ofText: String, named: String): SaveSnapshot {
        val farm = ofText.toByteArray(Charsets.UTF_8)
        return SaveImportReader.read(listOf(SaveImportItem.File(named) { ByteArrayInputStream(farm) }))
    }

    /** [text] with [old] replaced; fails unless [old] occurs exactly once (no vacuous edits). */
    private fun replacing(old: String, new: String, text: String): String {
        assertEquals("expected one $old", 2, text.split(old).size)
        return text.replace(old, new)
    }

    // AC1: every row of the field-path table

    /**
     * One assertion per table row (18). The fixture also carries decoys that must not count: a farmhand's fishCaught
     * (O)999, mail and Kent friendship; bundles 98 under the Farm location and 99 in a CommunityCenter interior nested
     * under a building.
     */
    @Test
    fun testThePCFixtureSnapshotEqualsItsWrittenValues() {
        val snapshot = snapshot(ofFixture = "pc16.farm")

        assertEquals(
            mapOf(0 to listOf(true, true, false, false), 14 to listOf(true, true, true, false), 23 to listOf(true)),
            snapshot.bundleProgress,
        )
        assertEquals(
            mapOf(
                "Pantry/0" to "Spring Crops/O 465 20/24 1 0 188 1 0 190 1 0 192 1 0/0//0/Spring Crops",
                "Crafts Room/14" to "Construction/BO 114 1/388 99 0 388 99 0 390 99 0 709 10 0/4/3/14/Construction",
                "Vault/23" to "2,500g/O 220 3/-1 2500 2500/4//23/2,500g",
            ),
            snapshot.bundleDefinitions,
        )
        assertEquals(listOf(true, false, false, false, false, false), snapshot.completedRooms)
        assertTrue(snapshot.isJojaMember)
        assertEquals(setOf("(O)100", "(O)60"), snapshot.museumDonations)
        assertEquals(mapOf("(O)145" to 3, "(O)128" to 1), snapshot.fishCaught)
        assertEquals(setOf("Fried Egg", "Salad"), snapshot.cookingKnown)
        assertEquals(mapOf("(O)194" to 2), snapshot.cooked)
        assertEquals(mapOf("Chest" to 4, "Scarecrow" to 0), snapshot.craftingKnown)
        assertEquals(mapOf("(O)24" to 15, "(O)388" to 200), snapshot.shipped)
        assertEquals(12, snapshot.goldenWalnutsFound)
        assertEquals(setOf("Bush_IslandEast_17_37", "Buried_IslandNorth_19_39"), snapshot.walnutsCollected)
        assertEquals(setOf(1, 7), snapshot.secretNotesSeen)
        assertEquals(
            mapOf(
                "Abigail" to SaveFriendship(points = 0, status = SaveFriendshipStatus.Friendly),
                "Alex" to SaveFriendship(points = 249, status = SaveFriendshipStatus.Friendly),
                "Haley" to SaveFriendship(points = 250, status = SaveFriendshipStatus.Dating),
                "Sam" to SaveFriendship(points = 2499, status = SaveFriendshipStatus.Friendly),
                "Penny" to SaveFriendship(points = 3600, status = SaveFriendshipStatus.Married),
            ),
            snapshot.friendship,
        )
        assertEquals(mapOf("Green Slime" to 42, "Bat" to 7), snapshot.monsterKills)
        assertEquals(setOf(0, 5), snapshot.achievements)
        assertEquals(15_000, snapshot.masteryExp)
        assertEquals(setOf(0, 2), snapshot.masteryClaimed)

        // The parsed definitions behind the raw row, and the save's header on the snapshot.
        assertEquals(3, snapshot.bundles[14]?.requiredCount)
        assertEquals(listOf(SaveBundleSlot(itemId = null, quantity = 2500, quality = 2500)), snapshot.bundles[23]?.slots)
        assertEquals(setOf(14, 23), snapshot.completedBundles)
        assertEquals("Mira", snapshot.header.farmerName)
        assertEquals(SaveFarmType.WILDERNESS, snapshot.header.farmType)
        assertEquals(emptyList<SaveParseWarning>(), snapshot.warnings)
        assertEquals(emptyList<String>(), snapshot.unmappedKeys)

        // Android: the whole header, and each decoy named on its own so a leak names itself (the whole-map checks
        // above hold them too).
        assertEquals(SaveFixtures.pcHeader, snapshot.header)
        assertFalse("bundle 98 under the Farm location", 98 in snapshot.bundleProgress)
        assertFalse("bundle 99 in a CommunityCenter nested under a building", 99 in snapshot.bundleProgress)
        assertFalse("the farmhand's fish", "(O)999" in snapshot.fishCaught)
        assertFalse("the farmhand's friend", "Kent" in snapshot.friendship)
        assertEquals(emptyList<SaveFarmhand>(), snapshot.farmhands)
        assertEquals(listOf(decoySkipped), snapshot.skippedFarmhands)
    }

    /**
     * SVG-466 (gate G0): with the player root parameterized so farmhands are read too, the host's snapshot on every
     * fixture is what it was: the same as reading the file with its `<farmhands>` block taken out. pc16, mobile16
     * and v15 carry a decoy farmhand with no `UniqueMultiplayerID`: it is skipped, never imported, and adds no warning
     * to the host's.
     */
    @Test
    fun testTheHostSnapshotIsUnchangedOnEveryFixture() {
        val withFarmhands = mutableListOf<String>()
        for (name in listOf("pc16.farm", "mobile16.farm", "meadowlands16.farm", "v15.farm")) {
            val text = SaveFixtures.text(name)
            val start = text.indexOf("<farmhands>")
            val end = text.indexOf("</farmhands>")
            val withoutFarmhands =
                if (start >= 0 && end >= 0) text.removeRange(start, end + "</farmhands>".length) else text
            val host = snapshot(ofFixture = name)
            assertEquals(name, emptyList<SaveFarmhand>(), host.farmhands)
            assertEquals(
                name,
                snapshot(ofText = withoutFarmhands, named = "$name-solo"),
                host.copy(skippedFarmhands = emptyList()),
            )
            if (text.contains("<farmhands>")) {
                withFarmhands += name
                assertEquals(name, listOf(decoySkipped), host.skippedFarmhands)
            } else {
                assertEquals(name, emptyList<SaveSkippedFarmhand>(), host.skippedFarmhands)
            }
        }
        // Android: which fixtures carry the decoy, so neither branch above is vacuous.
        assertEquals(listOf("pc16.farm", "mobile16.farm", "v15.farm"), withFarmhands)
        val refused = assertThrows("1.4 is still refused", SaveParseError.UnsupportedVersion::class.java) {
            snapshot(ofFixture = "v14.farm")
        }
        assertEquals("1.4.5", refused.found)
    }

    /** Mobile writes `p3:type`, declaring `xmlns:p3` on each element rather than the root. */
    @Test
    fun testTheMobileFixtureSnapshotEqualsPC() {
        val mobileText = SaveFixtures.text("mobile16.farm")
        assertTrue(
            mobileText.contains(
                "<GameLocation xmlns:p3=\"http://www.w3.org/2001/XMLSchema-instance\" p3:type=\"CommunityCenter\">",
            ),
        )
        assertFalse(mobileText.contains("xsi:"))
        // The whole snapshots: both skip their Decoy farmhand.
        assertEquals(snapshot(ofFixture = "pc16.farm"), snapshot(ofFixture = "mobile16.farm"))
    }

    // AC2: 1.5 bare ids

    @Test
    fun testV15BareIdsQualifyToTheSameKeysAsV16() {
        val v15Text = SaveFixtures.text("v15.farm")
        assertTrue(v15Text.contains("<key><int>145</int></key>"))
        assertTrue(v15Text.contains("<value><int>100</int></value>"))
        assertFalse("the 1.5 fixture writes bare ids only", v15Text.contains("(O)"))

        val v15 = snapshot(ofFixture = "v15.farm")
        val v16 = snapshot(ofFixture = "pc16.farm")
        assertFalse(v16.fishCaught.isEmpty())
        assertEquals(v16.fishCaught, v15.fishCaught)
        assertEquals(v16.shipped, v15.shipped)
        assertEquals(v16.cooked, v15.cooked)
        assertEquals(v16.museumDonations, v15.museumDonations)
        assertNull("1.5 has no mastery", v15.masteryExp)
        assertEquals(emptyList<SaveParseWarning>(), v15.warnings)
        assertEquals(emptyList<String>(), v15.unmappedKeys)
    }

    // AC3: hearts

    /**
     * 250 friendship points per heart (Stardew Valley Wiki, "Friendship"; confirmed at iOS gate G2); 14 hearts is the
     * maximum (spouse).
     */
    @Test
    fun testFriendshipPointsToHearts() {
        val friendship = snapshot(ofFixture = "pc16.farm").friendship
        val expected = mapOf(
            "Abigail" to (0 to 0),
            "Alex" to (249 to 0),
            "Haley" to (250 to 1),
            "Sam" to (2499 to 9),
            "Penny" to (3600 to 14),
        )
        for ((villager, pointsAndHearts) in expected) {
            val (points, hearts) = pointsAndHearts
            assertEquals(villager, points, friendship[villager]?.points)
            assertEquals(villager, hearts, friendship[villager]?.hearts)
        }
        assertEquals("clamped at 14", 14, SaveFriendship(points = 4000, status = SaveFriendshipStatus.Married).hearts)
    }

    // AC4: bundle completion

    /** Crafts Room/14 has 4 slots and required count 3; the save has 3 `true` flags. */
    @Test
    fun testABundleWithFourSlotsRequiredThreeIsCompleteWithThreeFlags() {
        val text = SaveFixtures.text("pc16.farm")
        val complete = snapshot(ofFixture = "pc16.farm")
        assertEquals(4, complete.bundles[14]?.slots?.size)
        assertEquals(3, complete.bundles[14]?.requiredCount)
        val key14 = "<key><int>14</int></key>"
        val raw14 = text.indexOf(key14).also { assertTrue(it >= 0) } + key14.length
        val rawEnd = text.indexOf("</ArrayOfBoolean>", raw14).also { assertTrue(it >= 0) }
        assertEquals("the save writes 3 flags per slot", 12, text.substring(raw14, rawEnd).split("<boolean>").size - 1)
        assertEquals("trimmed to the slot count (gate G4)", 4, complete.bundleProgress[14]?.size)
        assertEquals(3, complete.bundleProgress[14]?.count { it })
        assertTrue(14 in complete.completedBundles)
        assertFalse("Pantry/0: 2 of 4, all required", 0 in complete.completedBundles)

        val threeFlags = "<item><key><int>14</int></key><value><ArrayOfBoolean><boolean>true</boolean>" +
            "<boolean>true</boolean><boolean>true</boolean>"
        val twoFlags = "<item><key><int>14</int></key><value><ArrayOfBoolean><boolean>true</boolean>" +
            "<boolean>true</boolean><boolean>false</boolean>"
        val partial = snapshot(ofText = replacing(threeFlags, twoFlags, text), named = "twoFlags")
        assertEquals(2, partial.bundleProgress[14]?.count { it })
        assertFalse(14 in partial.completedBundles)
    }

    // AC5: missing Community Center

    @Test
    fun testAMissingCommunityCenterYieldsEmptyBundlesAndAWarning() {
        val text = SaveFixtures.text("pc16.farm")
        val open = "<GameLocation xsi:type=\"CommunityCenter\">"
        val close = "</GameLocation>"
        val start = text.indexOf(open).also { assertTrue(it >= 0) }
        val end = text.indexOf(close, start + open.length).also { assertTrue(it >= 0) } + close.length
        assertTrue(text.substring(start, end).contains("<areasComplete>"))
        val without = text.removeRange(start, end)
        assertFalse(without.contains(open))

        val snapshot = snapshot(ofText = without, named = "noCommunityCenter")
        assertEquals(emptyMap<Int, List<Boolean>>(), snapshot.bundleProgress)
        assertEquals(emptyList<Boolean>(), snapshot.completedRooms)
        assertEquals(emptySet<Int>(), snapshot.completedBundles)
        assertEquals(listOf(SaveParseWarning.MissingSection("CommunityCenter")), snapshot.warnings)
        assertEquals("the rest of the save still reads", 2, snapshot.fishCaught.size)
    }

    // AC6: Joja

    @Test
    fun testIsJojaMemberOnlyWhenTheHostHasTheMailFlag() {
        assertTrue(snapshot(ofFixture = "pc16.farm").isJojaMember)
        val text = SaveFixtures.text("pc16.farm")
        val hostless = replacing(
            "<string>ccDoorUnlock</string><string>JojaMember</string>",
            "<string>ccDoorUnlock</string>",
            text,
        )
        assertTrue("the farmhand decoy still has the flag", hostless.contains("JojaMember"))
        assertFalse(snapshot(ofText = hostless, named = "noJoja").isJojaMember)
    }

    // Doc-comment promises

    /** The first `goldenWalnutsFound` at any depth counts (its parent changed across versions). */
    @Test
    fun testGoldenWalnutsFoundIsReadUnderAnyParent() {
        val text = SaveFixtures.text("pc16.farm")
        val moved = replacing("  <goldenWalnutsFound>12</goldenWalnutsFound>\n", "", text)
            .replace("<achievements>", "<goldenWalnutsFound>31</goldenWalnutsFound><achievements>")
        val snapshot = snapshot(ofText = moved, named = "walnutsUnderPlayer")
        assertEquals(31, snapshot.goldenWalnutsFound)
        assertEquals(emptyList<SaveParseWarning>(), snapshot.warnings)
    }

    @Test
    fun testAnAbsentSectionWarnsAndAnEmptyOneDoesNot() {
        val text = SaveFixtures.text("pc16.farm")
        val achievements = "<achievements><int>0</int><int>5</int></achievements>"
        val emptied = replacing(achievements, "<achievements />", text)
        assertEquals(emptyList<SaveParseWarning>(), snapshot(ofText = emptied, named = "emptyAchievements").warnings)
        val removed = replacing(achievements, "", text)
        val snapshot = snapshot(ofText = removed, named = "noAchievements")
        assertEquals(emptySet<Int>(), snapshot.achievements)
        assertEquals(listOf(SaveParseWarning.MissingSection("achievements")), snapshot.warnings)
    }

    // Android only: a farmhand's walnuts (ASV-482 closed ASV-488's open note)

    /**
     * `goldenWalnutsFound` is the first at any depth, but never one inside a farmhand: the count is the world's. The
     * decoy farmhand comes before the save's own count in document order, so a read that looked inside it would take
     * its 77. Holds whether the farmhand is skipped (no id, as in the fixture) or imported (an id added); a
     * farmhand's own snapshot leaves walnuts out.
     */
    @Test
    fun aFarmhandsGoldenWalnutsFoundIsLeftOut() {
        val text = SaveFixtures.text("pc16.farm")
        val decoyName = "<name>Decoy</name>"
        val withDecoyWalnuts = replacing(decoyName, "$decoyName<goldenWalnutsFound>77</goldenWalnutsFound>", text)

        val skipped = snapshot(ofText = withDecoyWalnuts, named = "decoyWalnuts")
        assertEquals(12, skipped.goldenWalnutsFound)
        assertEquals(listOf(decoySkipped), skipped.skippedFarmhands)
        assertEquals(emptyList<SaveParseWarning>(), skipped.warnings)

        val withId = replacing(decoyName, "$decoyName<UniqueMultiplayerID>4242</UniqueMultiplayerID>", withDecoyWalnuts)
        val imported = snapshot(ofText = withId, named = "farmhandWalnuts")
        assertEquals(12, imported.goldenWalnutsFound)
        assertEquals(emptyList<SaveSkippedFarmhand>(), imported.skippedFarmhands)
        val farmhand = imported.farmhands.single()
        assertEquals("Decoy", farmhand.name)
        assertEquals("4242", farmhand.uniqueMultiplayerId)
        assertEquals(0, farmhand.snapshot.goldenWalnutsFound)
        assertEquals(mapOf("(O)999" to 9), farmhand.snapshot.fishCaught)
        assertEquals(mapOf("(O)145" to 3, "(O)128" to 1), imported.fishCaught)

        // With the save's own count gone, the farmhand's is still not taken: no count, and the section is missing.
        val onlyDecoyWalnuts = replacing("  <goldenWalnutsFound>12</goldenWalnutsFound>\n", "", withDecoyWalnuts)
        val none = snapshot(ofText = onlyDecoyWalnuts, named = "onlyDecoyWalnuts")
        assertEquals(0, none.goldenWalnutsFound)
        assertEquals(listOf(SaveParseWarning.MissingSection("goldenWalnutsFound")), none.warnings)
    }

    // ASV-549 (BACKLOG 14.1.9): a rule iOS leaves unpinned too

    /**
     * The first `goldenWalnutsFound` outside a farmhand wins (iOS `SaveProgressCollector.swift:111` at `034ccf35`:
     * `if walnuts == nil, …`): a host save with a second element after the first reads the first, 12, and warns of
     * nothing. A later-wins collector (ASV-489's mutation M12, which survived before this case) reads 31.
     */
    @Test
    fun theFirstGoldenWalnutsFoundWins() {
        val text = SaveFixtures.text("pc16.farm")
        val walnuts = "  <goldenWalnutsFound>12</goldenWalnutsFound>\n"
        val twice = replacing(walnuts, "$walnuts  <goldenWalnutsFound>31</goldenWalnutsFound>\n", text)
        val snapshot = snapshot(ofText = twice, named = "twoWalnutCounts")
        assertEquals(12, snapshot.goldenWalnutsFound)
        assertEquals(emptyList<SaveParseWarning>(), snapshot.warnings)
    }

    private companion object {
        val decoySkipped = SaveSkippedFarmhand("Decoy", SaveSkippedFarmhand.Reason.NO_UNIQUE_MULTIPLAYER_ID)
    }
}
