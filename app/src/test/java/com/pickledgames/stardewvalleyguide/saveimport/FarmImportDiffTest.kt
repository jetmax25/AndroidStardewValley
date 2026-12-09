package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pure diff, on hand-built snapshots and a small mapping table: the eight core cases of iOS `FarmImportDiffTests`
 * (`Packages/SaveImport/Tests/SaveImportTests/FarmImportDiffTests.swift` at `034ccf35`) and its fourteen Community
 * Center and friendship cases (ASV-483), by name and with the same values, over iOS's own fixture mapping. The
 * tracker, idempotence and selection cases are ASV-484's.
 */
class FarmImportDiffTest {
    // Helpers

    private val springOne = SaveFarmDate(day = 1, season = SaveSeason.SPRING, year = 1)

    private fun header(
        day: Int = 1,
        season: SaveSeason = SaveSeason.SPRING,
        year: Int = 1,
        farmType: SaveFarmType? = SaveFarmType.STANDARD,
    ): SaveHeader =
        SaveHeader(
            gameVersion = "1.6.15",
            farmerName = "Ann",
            farmName = "Elm",
            day = day,
            season = season,
            year = year,
            farmType = farmType,
            money = 0,
            totalMoneyEarned = 0,
            uniqueMultiplayerId = "42",
            warnings = emptyList(),
        )

    /** A snapshot that covers every section and says nothing is done (same date and type as [farm]). */
    private fun snapshot(): SaveSnapshot = SaveSnapshot(header())

    private fun farm(): CurrentFarmState = CurrentFarmState(date = springOne, farmType = SaveFarmType.STANDARD)

    /**
     * Spring Crops (4 slots), Construction (two identical Wood slots), Quality Crops (gold), and the 2,500 Vault
     * bundle, as the app's table has them; plus three fish, two dishes, two museum pieces and the villagers.
     */
    private val mapping =
        SaveImportMapping(
            fish = mapOf("(O)1" to "A", "(O)2" to "B", "(O)3" to "C"),
            dishes = mapOf("(O)194" to "28", "(O)MossSoup" to "81"),
            museum = mapOf("(O)100" to "artifact|Chipped Amphora", "(O)60" to "mineral|Emerald"),
            villagers =
                mapOf(
                    "Abigail" to "Abigail",
                    "Penny" to "Penny",
                    "Haley" to "Haley",
                    "Krobus" to "Krobus",
                    "Kent" to "Kent",
                ),
            bundles =
                listOf(
                    MappedBundle(
                        "Spring Crops Bundle",
                        listOf(
                            MappedSlot("(O)24", 0, null, "Spring Crops Bundle|Parsnip"),
                            MappedSlot("(O)188", 0, null, "Spring Crops Bundle|Green Bean"),
                            MappedSlot("(O)190", 0, null, "Spring Crops Bundle|Cauliflower"),
                            MappedSlot("(O)192", 0, null, "Spring Crops Bundle|Potato"),
                        ),
                    ),
                    MappedBundle(
                        "Construction Bundle",
                        listOf(
                            MappedSlot("(O)388", 0, null, "Construction Bundle|Wood"),
                            MappedSlot("(O)388", 0, null, "Construction Bundle|More Wood"),
                            MappedSlot("(O)390", 0, null, "Construction Bundle|Stone"),
                            MappedSlot("(O)709", 0, null, "Construction Bundle|Hardwood"),
                        ),
                    ),
                    MappedBundle(
                        "Quality Crops Bundle",
                        listOf(
                            MappedSlot("(O)24", 2, null, "Quality Crops Bundle|Parsnip High Quality"),
                            MappedSlot("(O)254", 2, null, "Quality Crops Bundle|Melon High Quality"),
                        ),
                    ),
                    MappedBundle("2,500 Bundle", listOf(MappedSlot(null, 0, 2500, "2,500 Bundle|2,500g"))),
                    MappedBundle("5,000 Bundle", listOf(MappedSlot(null, 0, 5000, "5,000 Bundle|5,000g"))),
                ),
        )

    // Save is truth

    /** The app has fish A and B caught, the save has B and C → complete C, un-complete A. */
    @Test
    fun testFishSaveIsTruth() {
        val diff =
            FarmImportDiff.make(
                current = farm().copy(fish = CategoryState(done = setOf("A", "B"))),
                incoming = snapshot().copy(fishCaught = mapOf("(O)2" to 1, "(O)3" to 4)),
                mapping = mapping,
            )
        assertEquals(setOf("C"), diff[ImportCategory.FISH].toComplete)
        assertEquals(setOf("A"), diff[ImportCategory.FISH].toUncomplete)
    }

    /** Museum and cooking follow the same rule; a save id with no mapping is listed, never guessed. */
    @Test
    fun testMuseumAndCookingSaveIsTruthAndUnknownIdsAreUnmapped() {
        val diff =
            FarmImportDiff.make(
                current =
                    farm().copy(
                        museum = CategoryState(done = setOf("mineral|Emerald")),
                        cooking = CategoryState(done = setOf("81")),
                    ),
                incoming =
                    snapshot().copy(
                        museumDonations = setOf("(O)100", "(O)999"),
                        cooked = mapOf("(O)194" to 1, "(O)MossSoup" to 0),
                        unmappedKeys = listOf("museumPieces:bad id", "recipesCooked:x y"),
                    ),
                mapping = mapping,
            )
        assertEquals(setOf("artifact|Chipped Amphora"), diff[ImportCategory.MUSEUM].toComplete)
        assertEquals(setOf("mineral|Emerald"), diff[ImportCategory.MUSEUM].toUncomplete)
        assertEquals(listOf("(O)999", "museumPieces:bad id"), diff[ImportCategory.MUSEUM].unmapped)
        assertEquals("a dish cooked 0 times is not cooked", setOf("28"), diff[ImportCategory.COOKING].toComplete)
        assertEquals(setOf("81"), diff[ImportCategory.COOKING].toUncomplete)
        assertEquals(listOf("recipesCooked:x y"), diff[ImportCategory.COOKING].unmapped)
    }

    /** A key no save id maps to (a name the pipeline does not know) is never un-done: the save cannot speak to it. */
    @Test
    fun testAKeyNoSaveIdMapsToIsNeverUncompleted() {
        val diff =
            FarmImportDiff.make(
                current = farm().copy(fish = CategoryState(done = setOf("A", "Legacy Fish"))),
                incoming = snapshot(),
                mapping = mapping,
            )
        assertEquals(setOf("A"), diff[ImportCategory.FISH].toUncomplete)
    }

    /** A section the file lacks means the save does not cover the category: no entry, nothing touched. */
    @Test
    fun testAMissingSectionLeavesItsCategoryUntouched() {
        val incoming =
            snapshot().copy(
                warnings =
                    listOf(
                        "fishCaught",
                        "LibraryMuseum",
                        "recipesCooked",
                        "friendshipData",
                        "CommunityCenter",
                        "mailReceived",
                    ).map { SaveParseWarning.MissingSection(it) },
            )
        val current =
            farm().copy(
                fish = CategoryState(done = setOf("A")),
                museum = CategoryState(done = setOf("mineral|Emerald")),
                cooking = CategoryState(done = setOf("28")),
                friendship = FriendshipState(hearts = mapOf("Abigail" to 3)),
                communityCenter = CategoryState(done = setOf("Construction Bundle|Wood")),
                isJojaMember = true,
            )
        val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        for (category in listOf(
            ImportCategory.FISH,
            ImportCategory.MUSEUM,
            ImportCategory.COOKING,
            ImportCategory.FRIENDSHIP,
            ImportCategory.COMMUNITY_CENTER,
        )) {
            assertNull("$category", diff.categories[category])
        }
        assertEquals(current, current.applying(diff))
    }

    // Date and farm type

    @Test
    fun testDateAndFarmTypeChange() {
        val diff =
            FarmImportDiff.make(
                current = farm(),
                incoming = SaveSnapshot(header(day = 12, season = SaveSeason.FALL, year = 2, farmType = SaveFarmType.BEACH)),
                mapping = mapping,
            )
        assertEquals(
            listOf(FarmImportChange.Date(from = springOne, to = SaveFarmDate(day = 12, season = SaveSeason.FALL, year = 2))),
            diff[ImportCategory.DATE].changed,
        )
        assertEquals(
            listOf(FarmImportChange.FarmType(from = SaveFarmType.STANDARD, to = SaveFarmType.BEACH)),
            diff[ImportCategory.FARM_TYPE].changed,
        )
    }

    /** An unrecognised farm type leaves the farm's type unchanged. */
    @Test
    fun testAnUnrecognisedFarmTypeIsNoChange() {
        val diff =
            FarmImportDiff.make(current = farm(), incoming = SaveSnapshot(header(farmType = null)), mapping = mapping)
        assertNull(diff.categories[ImportCategory.FARM_TYPE])
        assertTrue(diff.isEmpty)
    }

    // Community Center

    private fun bundle(
        key: String,
        value: String,
    ): SaveBundleDefinition = checkNotNull(SaveBundleDefinition.parse(key, value)) { "$key does not parse" }

    private val springCrops = bundle("Pantry/0", "Spring Crops/O 465 20/24 1 0 188 1 0 190 1 0 192 1 0/0//0")

    /**
     * Flags map to slots by (itemId, quality), equal slots in order; a complete Vault money slot (`-1`) maps to the
     * app's money slot by its gold.
     */
    @Test
    fun testStandardBundlesMapFlagsToSlotKeys() {
        val incoming =
            snapshot().copy(
                bundles =
                    mapOf(
                        0 to springCrops,
                        14 to bundle("Crafts Room/14", "Construction/BO 114 1/388 99 0 388 99 0 390 99 0 709 10 0/4/3/14"),
                        23 to bundle("Vault/23", "2,500g/O 220 3/-1 2500 2500/4//23"),
                    ),
                bundleProgress =
                    mapOf(
                        0 to listOf(true, false, false, true),
                        14 to listOf(false, true, true, false),
                        23 to listOf(true),
                    ),
            )
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(
            setOf(
                "Spring Crops Bundle|Parsnip",
                "Spring Crops Bundle|Potato",
                "Construction Bundle|More Wood",
                "Construction Bundle|Stone",
                "2,500 Bundle|2,500g",
            ),
            diff[ImportCategory.COMMUNITY_CENTER].toComplete,
        )
        assertEquals(emptyList<String>(), diff[ImportCategory.COMMUNITY_CENTER].unmapped)
        assertEquals(
            "a standard save is not remixed",
            emptyList<FarmImportChange>(),
            diff[ImportCategory.COMMUNITY_CENTER].changed,
        )
    }

    /** The save's slots in another order than the app's still match, pairing by item (wiki order ≠ game order). */
    @Test
    fun testSlotsArePairedByItemNotPosition() {
        val incoming =
            snapshot().copy(
                bundles = mapOf(0 to bundle("Pantry/0", "Spring Crops/O 465 20/192 1 0 190 1 0 188 1 0 24 1 0/0//0")),
                bundleProgress = mapOf(0 to listOf(true, false, false, false)),
            )
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(setOf("Spring Crops Bundle|Potato"), diff[ImportCategory.COMMUNITY_CENTER].toComplete)
    }

    /**
     * A bundle no standard bundle matches sets `remixedBundles` and is listed in `unmapped`, in iOS's words
     * ("Remixed bundles aren't imported yet").
     */
    @Test
    fun testANonStandardBundleSetsRemixedAndIsUnmapped() {
        val incoming =
            snapshot().copy(
                bundles = mapOf(0 to springCrops, 5 to bundle("Pantry/5", "Rare Crops/O 347 1/417 1 0 433 1 0/0//5")),
                bundleProgress = mapOf(0 to listOf(true, false, false, false), 5 to listOf(true, true)),
            )
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(
            listOf<FarmImportChange>(FarmImportChange.RemixedBundles(from = false, to = true)),
            diff[ImportCategory.COMMUNITY_CENTER].changed,
        )
        assertEquals(
            listOf("Remixed bundles aren't imported yet: Rare Crops"),
            diff[ImportCategory.COMMUNITY_CENTER].unmapped,
        )
        assertEquals(
            "the matched standard bundle still maps; the remixed one writes nothing",
            setOf("Spring Crops Bundle|Parsnip"),
            diff[ImportCategory.COMMUNITY_CENTER].toComplete,
        )
    }

    /** The same items at a lower quality are another bundle, not the standard gold one. */
    @Test
    fun testQualityIsPartOfTheMatch() {
        val incoming =
            snapshot().copy(
                bundles = mapOf(3 to bundle("Pantry/3", "Quality Crops/BO 15 1/24 5 0 254 5 0/0//3")),
                bundleProgress = mapOf(3 to listOf(true, true)),
            )
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(
            listOf("Remixed bundles aren't imported yet: Quality Crops"),
            diff[ImportCategory.COMMUNITY_CENTER].unmapped,
        )
        assertEquals(emptySet<String>(), diff[ImportCategory.COMMUNITY_CENTER].toComplete)
    }

    /** A Vault slot of another amount does not match the 2,500 bundle. */
    @Test
    fun testMoneySlotsMatchByGold() {
        val incoming =
            snapshot().copy(
                bundles = mapOf(24 to bundle("Vault/24", "5,000g/O 369 30/-1 5000 5000/4//24")),
                bundleProgress = mapOf(24 to listOf(true)),
            )
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(setOf("5,000 Bundle|5,000g"), diff[ImportCategory.COMMUNITY_CENTER].toComplete)
    }

    /** A remixed farm whose save is all standard goes back to standard; only matched bundles' slots un-complete. */
    @Test
    fun testAStandardSaveClearsRemixedAndOnlyMatchedSlotsUncomplete() {
        val incoming =
            snapshot().copy(
                bundles = mapOf(0 to springCrops),
                bundleProgress = mapOf(0 to listOf(false, false, false, false)),
            )
        val current =
            farm().copy(
                remixedBundles = true,
                communityCenter = CategoryState(done = setOf("Spring Crops Bundle|Parsnip", "Construction Bundle|Wood")),
            )
        val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        assertEquals(
            listOf<FarmImportChange>(FarmImportChange.RemixedBundles(from = true, to = false)),
            diff[ImportCategory.COMMUNITY_CENTER].changed,
        )
        assertEquals(
            "Construction is not in this save, so the save does not speak to it",
            setOf("Spring Crops Bundle|Parsnip"),
            diff[ImportCategory.COMMUNITY_CENTER].toUncomplete,
        )
    }

    /**
     * The route follows the host's `JojaMember` mail; unparsed bundle data is listed (and makes the save remixed).
     * The route change comes first.
     */
    @Test
    fun testRouteFollowsJojaMembershipAndUnparsedBundleDataIsListed() {
        val diff =
            FarmImportDiff.make(
                current = farm(),
                incoming = snapshot().copy(isJojaMember = true, unmappedKeys = listOf("bundleData:Pantry/9")),
                mapping = mapping,
            )
        assertEquals(
            listOf(
                FarmImportChange.Route(fromJoja = false, toJoja = true),
                FarmImportChange.RemixedBundles(from = false, to = true),
            ),
            diff[ImportCategory.COMMUNITY_CENTER].changed,
        )
        assertEquals(
            listOf("Remixed bundles aren't imported yet: Pantry/9"),
            diff[ImportCategory.COMMUNITY_CENTER].unmapped,
        )
    }

    /**
     * A bundle whose definition fails to parse sets `remixedBundles` even when every parsed bundle is standard, and
     * is listed in the remix words.
     */
    @Test
    fun testABundleThatFailsToParseSetsRemixedBundles() {
        val incoming =
            snapshot().copy(
                bundles = mapOf(0 to springCrops),
                bundleProgress = mapOf(0 to listOf(true, false, false, false)),
                unmappedKeys = listOf("bundleData:Pantry/7"),
            )
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(
            listOf<FarmImportChange>(FarmImportChange.RemixedBundles(from = false, to = true)),
            diff[ImportCategory.COMMUNITY_CENTER].changed,
        )
        assertEquals(
            listOf("Remixed bundles aren't imported yet: Pantry/7"),
            diff[ImportCategory.COMMUNITY_CENTER].unmapped,
        )
        assertTrue(diff[ImportCategory.COMMUNITY_CENTER].unmapped.all { it.startsWith(REMIXED_BUNDLES_NOTE) })
        val standard =
            FarmImportDiff.make(
                current = farm().copy(remixedBundles = true),
                incoming = snapshot().copy(bundles = incoming.bundles, bundleProgress = incoming.bundleProgress),
                mapping = mapping,
            )
        assertEquals(
            "without the unparsed bundle the same save is standard: the flag follows the parse failure",
            listOf<FarmImportChange>(FarmImportChange.RemixedBundles(from = true, to = false)),
            standard[ImportCategory.COMMUNITY_CENTER].changed,
        )
    }

    // Friendship

    @Test
    fun testFriendshipHeartsSpouseAndDating() {
        val incoming =
            snapshot().copy(
                friendship =
                    mapOf(
                        "Abigail" to SaveFriendship(points = 1500, status = SaveFriendshipStatus.Friendly),
                        "Penny" to SaveFriendship(points = 3600, status = SaveFriendshipStatus.Married),
                        "Haley" to SaveFriendship(points = 2999, status = SaveFriendshipStatus.Dating),
                        "Lewis" to SaveFriendship(points = 3000, status = SaveFriendshipStatus.Friendly),
                    ),
            )
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(
            "spouse first; 1500 pts = 6 hearts; non-spouse capped at 10; the spouse keeps 14",
            listOf(
                FarmImportChange.Spouse(from = null, to = "Penny"),
                FarmImportChange.Hearts(villagerId = "Abigail", from = null, to = 6),
                FarmImportChange.Hearts(villagerId = "Haley", from = null, to = 10),
                FarmImportChange.Hearts(villagerId = "Penny", from = null, to = 14),
            ),
            diff[ImportCategory.FRIENDSHIP].changed,
        )
        assertEquals(setOf("Haley"), diff[ImportCategory.FRIENDSHIP].toComplete)
        assertEquals(listOf("Lewis"), diff[ImportCategory.FRIENDSHIP].unmapped)
    }

    /** Roommate → spouse (cap 14); Engaged → dating; Divorced → neither. */
    @Test
    fun testRoommateIsSpouseEngagedIsDatingDivorcedIsNeither() {
        val incoming =
            snapshot().copy(
                friendship =
                    mapOf(
                        "Krobus" to SaveFriendship(points = 3500, status = SaveFriendshipStatus.Roommate),
                        "Haley" to SaveFriendship(points = 2500, status = SaveFriendshipStatus.Engaged),
                        "Penny" to SaveFriendship(points = 0, status = SaveFriendshipStatus.Divorced),
                    ),
            )
        val current = farm().copy(friendship = FriendshipState(dating = setOf("Penny")))
        val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        assertTrue(diff[ImportCategory.FRIENDSHIP].changed.contains(FarmImportChange.Spouse(from = null, to = "Krobus")))
        assertTrue(
            diff[ImportCategory.FRIENDSHIP].changed
                .contains(FarmImportChange.Hearts(villagerId = "Krobus", from = null, to = 14)),
        )
        assertEquals(setOf("Haley"), diff[ImportCategory.FRIENDSHIP].toComplete)
        assertEquals(setOf("Penny"), diff[ImportCategory.FRIENDSHIP].toUncomplete)
    }

    /**
     * A villager the app has hearts for who is absent from the save is cleared, and the clear is a visible change in
     * the diff (the preview shows it); a spouse absent from the save is cleared too.
     */
    @Test
    fun testAVillagerAbsentFromTheSaveIsClearedVisiblyInTheDiff() {
        val current =
            farm().copy(friendship = FriendshipState(hearts = mapOf("Kent" to 4, "Abigail" to 2), spouse = "Penny"))
        val incoming =
            snapshot().copy(
                friendship = mapOf("Abigail" to SaveFriendship(points = 500, status = SaveFriendshipStatus.Friendly)),
            )
        val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        assertEquals(
            listOf(
                FarmImportChange.Spouse(from = "Penny", to = null),
                FarmImportChange.Hearts(villagerId = "Kent", from = 4, to = null),
            ),
            diff[ImportCategory.FRIENDSHIP].changed,
        )
        assertFalse(diff.isEmpty)
        assertNull(current.applying(diff).friendship.hearts["Kent"])
    }

    /**
     * The save reads Krobus as Engaged during the move-in days; a roommate is never dated, so the diff never asks to
     * date one and a re-import of that save is empty. Haley (not a roommate) engaged is still dating.
     */
    @Test
    fun testAnEngagedRoommateIsNeverToCompleteSoAReimportIsEmpty() {
        val roommateMapping = mapping.copy(roommates = setOf("Krobus"))
        val incoming =
            snapshot().copy(
                friendship =
                    mapOf(
                        "Krobus" to SaveFriendship(points = 2500, status = SaveFriendshipStatus.Engaged),
                        "Haley" to SaveFriendship(points = 2500, status = SaveFriendshipStatus.Engaged),
                    ),
            )
        val first = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = roommateMapping)
        assertEquals(setOf("Haley"), first[ImportCategory.FRIENDSHIP].toComplete)
        // The store never dates a roommate: model that by applying, then dropping any Krobus dating entry.
        val applied = farm().applying(first)
        val after = applied.copy(friendship = applied.friendship.copy(dating = applied.friendship.dating - "Krobus"))
        val again = FarmImportDiff.make(current = after, incoming = incoming, mapping = roommateMapping)
        assertTrue("$again", again.isEmpty)
    }

    /** Unreadable `friendshipData:` entries are listed in friendship's `unmapped`, beside the names the mapping lacks. */
    @Test
    fun testUnparsedFriendshipEntriesAreUnmapped() {
        val diff =
            FarmImportDiff.make(
                current = farm(),
                incoming =
                    snapshot().copy(
                        friendship = mapOf("Lewis" to SaveFriendship(points = 0, status = SaveFriendshipStatus.Friendly)),
                        unmappedKeys = listOf("bundleData:Pantry/9", "friendshipData:Haley"),
                    ),
                mapping = mapping,
            )
        assertEquals(listOf("Lewis", "friendshipData:Haley"), diff[ImportCategory.FRIENDSHIP].unmapped)
    }

    /** Unreadable `bundles:` progress entries are listed in the Community Center's `unmapped`. */
    @Test
    fun testUnparsedBundleProgressEntriesAreUnmapped() {
        val diff =
            FarmImportDiff.make(
                current = farm(),
                incoming = snapshot().copy(unmappedKeys = listOf("bundles:x", "fishCaught:-5")),
                mapping = mapping,
            )
        assertEquals(listOf("bundles:x"), diff[ImportCategory.COMMUNITY_CENTER].unmapped)
    }

    // Informational rows

    /** Golden walnuts: one informational count, never a category, never applied, not counted by `isEmpty`. */
    @Test
    fun testWalnutsAreInformationalOnly() {
        val incoming = snapshot().copy(goldenWalnutsFound = 12, walnutsCollected = setOf("Bush_IslandEast_17_37"))
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertTrue(diff.information.contains(ImportInformation.Walnuts(found = 12)))
        assertFalse(ImportCategory.entries.map { it.raw }.any { it.lowercase().contains("walnut") })
        assertTrue("an informational row writes nothing", diff.isEmpty)
        val missing = snapshot().copy(warnings = listOf(SaveParseWarning.MissingSection("goldenWalnutsFound")))
        assertFalse(
            "no section, no row",
            FarmImportDiff.make(current = farm(), incoming = missing, mapping = mapping).information
                .contains(ImportInformation.Walnuts(found = 0)),
        )
    }

    /** Achievements: one informational count of the save's achievement ids, never a category or applied. */
    @Test
    fun testAchievementsAreInformationalOnly() {
        val incoming = snapshot().copy(achievements = setOf(0, 5))
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertTrue(diff.information.contains(ImportInformation.Achievements(count = 2)))
        assertFalse(ImportCategory.entries.map { it.raw }.any { it.lowercase().contains("achievement") })
        assertTrue(diff.isEmpty)
        assertEquals("applying information changes nothing", farm(), farm().applying(diff))
    }

    // Android only

    /** `applying` writes only the selected categories: museum applied, fish (also in the diff) untouched. */
    @Test
    fun applyingOnlyTheSelectedCategoryLeavesTheOthersUntouched() {
        val current = farm().copy(fish = CategoryState(done = setOf("A")), museum = CategoryState(done = setOf("mineral|Emerald")))
        val diff =
            FarmImportDiff.make(
                current = current,
                incoming = snapshot().copy(fishCaught = mapOf("(O)3" to 1), museumDonations = setOf("(O)100")),
                mapping = mapping,
            )
        assertEquals(setOf("C"), diff[ImportCategory.FISH].toComplete)
        val applied = current.applying(diff, categories = setOf(ImportCategory.MUSEUM))
        assertEquals(setOf("artifact|Chipped Amphora"), applied.museum.done)
        assertEquals("fish is not selected", setOf("A"), applied.fish.done)
        assertEquals(setOf("C"), current.applying(diff).fish.done)
    }

    /**
     * iOS `make` 359-363, which iOS does not test: with `mailReceived` but no Community Center section (here, no
     * `bundleData`), the diff carries the route change only. The bundles, their flags and the unparsed definition
     * are not read: nothing completes or un-completes, `remixedBundles` stays, and nothing is listed.
     */
    @Test
    fun aSaveWithTheMailButNoCommunityCenterSectionCarriesTheRouteChangeOnly() {
        val current =
            farm().copy(
                remixedBundles = true,
                communityCenter = CategoryState(done = setOf("Spring Crops Bundle|Potato")),
            )
        for (section in listOf("CommunityCenter", "bundleData")) {
            val incoming =
                snapshot().copy(
                    isJojaMember = true,
                    bundles = mapOf(0 to springCrops, 5 to bundle("Pantry/5", "Rare Crops/O 347 1/417 1 0 433 1 0/0//5")),
                    bundleProgress = mapOf(0 to listOf(true, false, false, false), 5 to listOf(true, true)),
                    unmappedKeys = listOf("bundleData:Pantry/9", "bundles:x"),
                    warnings = listOf(SaveParseWarning.MissingSection(section)),
                )
            val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
            assertEquals(
                "no $section",
                CategoryDiff(changed = listOf(FarmImportChange.Route(fromJoja = false, toJoja = true))),
                diff.categories[ImportCategory.COMMUNITY_CENTER],
            )
            val applied = current.applying(diff)
            assertEquals(current.copy(isJojaMember = true), applied)
            assertEquals(
                "the same route: covered, nothing to write",
                CategoryDiff(),
                FarmImportDiff.make(current = applied, incoming = incoming, mapping = mapping)
                    .categories[ImportCategory.COMMUNITY_CENTER],
            )
        }
    }

    /**
     * iOS `make` 361: without `mailReceived` the save does not say which route the farm is on, so the bundle work
     * stands alone and the farm's route is kept.
     */
    @Test
    fun aSaveWithoutTheMailKeepsTheFarmsRouteAndStillDoesTheBundleWork() {
        val incoming =
            snapshot().copy(
                bundles = mapOf(0 to springCrops),
                bundleProgress = mapOf(0 to listOf(true, false, false, false)),
                warnings = listOf(SaveParseWarning.MissingSection("mailReceived")),
            )
        val diff =
            FarmImportDiff.make(current = farm().copy(isJojaMember = true), incoming = incoming, mapping = mapping)
        assertEquals(
            CategoryDiff(toComplete = setOf("Spring Crops Bundle|Parsnip")),
            diff.categories[ImportCategory.COMMUNITY_CENTER],
        )
    }

    /**
     * iOS `friendshipDiff` 586-587: the cap is 10 for anyone but the spouse, whatever the status, and a save that
     * agrees with the farm's capped hearts changes nothing.
     */
    @Test
    fun heartsAboveTenAreCappedForAnyoneButTheSpouseAndACappedFarmIsUpToDate() {
        val incoming =
            snapshot().copy(
                friendship =
                    mapOf(
                        "Abigail" to SaveFriendship(points = 3749, status = SaveFriendshipStatus.Divorced),
                        "Haley" to SaveFriendship(points = 3500, status = SaveFriendshipStatus.Engaged),
                        "Penny" to SaveFriendship(points = 3250, status = SaveFriendshipStatus.Married),
                    ),
            )
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(
            listOf(
                FarmImportChange.Spouse(from = null, to = "Penny"),
                FarmImportChange.Hearts(villagerId = "Abigail", from = null, to = 10),
                FarmImportChange.Hearts(villagerId = "Haley", from = null, to = 10),
                FarmImportChange.Hearts(villagerId = "Penny", from = null, to = 13),
            ),
            diff[ImportCategory.FRIENDSHIP].changed,
        )
        val again = FarmImportDiff.make(current = farm().applying(diff), incoming = incoming, mapping = mapping)
        assertTrue("$again", again.isEmpty)
    }
}
