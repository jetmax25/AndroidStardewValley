package com.pickledgames.stardewvalleyguide.saveimport

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pure diff, on hand-built snapshots and a small mapping table: every one of the 29 cases of iOS
 * `FarmImportDiffTests` (`Packages/SaveImport/Tests/SaveImportTests/FarmImportDiffTests.swift` at `034ccf35`), by name
 * and with the same values, over iOS's own fixture mapping: the eight core cases (ASV-476), the fourteen Community
 * Center and friendship cases (ASV-483), and the five tracker cases with the idempotence and selection cases
 * (ASV-484). The Android-only cases follow them.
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

    // Crafting, shipped, secret notes, monsters and mastery (ASV-484), one test each against an empty farm

    /**
     * Crafting: a recipe key in the save's `craftingRecipes` → learned; a crafted count > 0 → crafted too. The save
     * writes "Oil Of Garlic" for the wiki's "Oil of Garlic", so names also match ignoring case. Save is truth: a recipe
     * the farm has that the save lacks is un-learned and un-crafted.
     */
    @Test
    fun testCraftingKeysLearnedAndCraftedAndSaveIsTruth() {
        val mapping =
            SaveImportMapping(craftingRecipes = mapOf("Chest" to "(BC)130", "Oil of Garlic" to "(O)772", "Scarecrow" to "(BC)8"))
        val incoming = snapshot().copy(craftingKnown = mapOf("Chest" to 4, "Oil Of Garlic" to 0, "Mod Lamp" to 1))
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(setOf("learned|(BC)130", "crafted|(BC)130", "learned|(O)772"), diff[ImportCategory.CRAFTING].toComplete)
        assertEquals(listOf("Mod Lamp"), diff[ImportCategory.CRAFTING].unmapped)
        assertTrue(diff[ImportCategory.CRAFTING].toUncomplete.isEmpty())

        val had =
            farm().copy(
                crafting = CategoryState(done = setOf("learned|(BC)8", "crafted|(BC)8", "crafted|(O)772", "learned|(X)9")),
            )
        val again = FarmImportDiff.make(current = had, incoming = incoming, mapping = mapping)
        assertEquals(
            "a key no save name maps to (X)9 is never un-done",
            setOf("learned|(BC)8", "crafted|(BC)8", "crafted|(O)772"),
            again[ImportCategory.CRAFTING].toUncomplete,
        )
        assertEquals("(BC)130", CraftingImportKey.decode("crafted|(BC)130")?.recipeId)
        assertEquals(true, CraftingImportKey.decode("crafted|(BC)130")?.crafted)
        assertEquals(false, CraftingImportKey.decode("learned|(BC)130")?.crafted)
        assertNull(CraftingImportKey.decode("(BC)130"))
    }

    /**
     * Shipped: `basicShipped` ids with a count > 0 → the collection slug. An item that is not a collection row (Wood,
     * (O)388) is skipped, never unmapped: only the Collections tab's items count. Save is truth over the collection.
     */
    @Test
    fun testShippedMapsCollectionItemsOnly() {
        val mapping = SaveImportMapping(shipping = mapOf("(O)24" to "parsnip", "(O)613" to "apple"))
        val incoming =
            snapshot().copy(
                shipped = mapOf("(O)24" to 15, "(O)388" to 200, "(O)613" to 0),
                unmappedKeys = listOf("basicShipped:-5"),
            )
        val diff =
            FarmImportDiff.make(
                current = farm().copy(shipped = CategoryState(done = setOf("apple", "brown-egg"))),
                incoming = incoming,
                mapping = mapping,
            )
        assertEquals(setOf("parsnip"), diff[ImportCategory.SHIPPED].toComplete)
        assertEquals("brown-egg: no save id maps to it", setOf("apple"), diff[ImportCategory.SHIPPED].toUncomplete)
        assertEquals("Wood is skipped, not unmapped", listOf("basicShipped:-5"), diff[ImportCategory.SHIPPED].unmapped)
    }

    /**
     * Secret notes by number → `note-<n>`. Numbers from 1000 are Ginger Island Journal Scraps (decompiled
     * GameLocation.cs:348 `JOURNAL_INDEX = 1000`) and are skipped; a note number the table lacks is unmapped by its
     * title. The cut-off itself (ASV-549, BACKLOG 14.1.9): 999 is a note (unmapped here), 1000 the first scrap (skipped).
     */
    @Test
    fun testSecretNotesByNumberAndJournalScrapsAreSkipped() {
        val mapping = SaveImportMapping(secretNotes = mapOf(1 to "note-1", 7 to "note-7", 9 to "note-9"))
        val incoming = snapshot().copy(secretNotesSeen = setOf(1, 7, 30, 999, 1000, 1004))
        val diff =
            FarmImportDiff.make(
                current = farm().copy(secretNotes = CategoryState(done = setOf("note-9"))),
                incoming = incoming,
                mapping = mapping,
            )
        assertEquals(setOf("note-1", "note-7"), diff[ImportCategory.SECRET_NOTES].toComplete)
        assertEquals(setOf("note-9"), diff[ImportCategory.SECRET_NOTES].toUncomplete)
        assertEquals(listOf("Secret Note #30", "Secret Note #999"), diff[ImportCategory.SECRET_NOTES].unmapped)
    }

    /**
     * Monster goals: a goal's kills = the sum of the save's kills over its member monsters, by the documented name →
     * slug rule. Game names from Data/MonsterSlayerQuests.json (1.6.15); "Shadow Guy" has no app monster → unmapped.
     * Every goal is set, absent = 0 (save is truth); a known monster in no goal (Ghost) is skipped.
     */
    @Test
    fun testMonsterGoalKillsAreSummedByTheNameToSlugRule() {
        val mapping =
            SaveImportMapping(
                monsterGoals =
                    mapOf(
                        "green-slime" to listOf("slimes"),
                        "red-sludge" to listOf("slimes"),
                        "dust-sprite" to listOf("dust-sprites"),
                        "cave-fly" to listOf("cave-insects"),
                        "skeleton-mage" to listOf("skeletons"),
                        "ghost" to emptyList(),
                    ),
            )
        val incoming =
            snapshot().copy(
                monsterKills =
                    mapOf(
                        "Green Slime" to 42,
                        "Sludge" to 8,
                        "Dust Spirit" to 3,
                        "Fly" to 2,
                        "Skeleton Mage" to 1,
                        "Ghost" to 5,
                        "Shadow Guy" to 4,
                        "Bat" to 0,
                    ),
            )
        val current =
            farm().copy(
                monsters =
                    KillsState(
                        known =
                            mapOf(
                                "slimes" to "Slimes",
                                "dust-sprites" to "Dust Sprites",
                                "cave-insects" to "Cave Insects",
                                "skeletons" to "Skeletons",
                                "bats" to "Bats",
                            ),
                        kills = mapOf("bats" to 9, "skeletons" to 1),
                    ),
            )
        val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        assertEquals(
            listOf(
                FarmImportChange.Kills(goalId = "bats", from = 9, to = 0),
                FarmImportChange.Kills(goalId = "cave-insects", from = 0, to = 2),
                FarmImportChange.Kills(goalId = "dust-sprites", from = 0, to = 3),
                FarmImportChange.Kills(goalId = "slimes", from = 0, to = 50),
            ),
            diff[ImportCategory.MONSTERS].changed,
        )
        assertEquals(listOf("Shadow Guy"), diff[ImportCategory.MONSTERS].unmapped)
        assertEquals("skeleton-mage", SaveMonsterName.slug("Skeleton Mage"))
        assertEquals("dust-sprite", SaveMonsterName.slug("Dust Spirit"))
        assertEquals("cave-fly", SaveMonsterName.slug("Fly"))
        assertEquals("iridium-bat", SaveMonsterName.slug("  Iridium   Bat "))
    }

    /**
     * ASV-549 (BACKLOG 14.1.13): every monster name of `Monsters.json` and every goal name of `EradicationGoals.json`
     * slugs to the id the table holds, so the slug rule ([SaveMonsterName.slug], Swift's `isLetter || isNumber` read as
     * Unicode's `Alphabetic` property) changes no stored kill id. A circled letter (U+24B6, `Other_Alphabetic`, not a
     * Java letter) is a letter on iOS and here; Java's `Character.isLetter`, the rule before ASV-549, dropped it.
     */
    @Test
    fun everyMonsterNameSlugsAsOnIos() {
        val tables = MonstersTables(GuideDataTestFiles.guideData())
        val (monsters, goals) = runBlocking { tables.monsters() to tables.eradicationGoals() }
        assertEquals(52, monsters.size)
        assertEquals(12, goals.size)
        for (monster in monsters) assertEquals(monster.name, monster.id, SaveMonsterName.slug(monster.name))
        for (goal in goals) assertEquals(goal.name, goal.id, SaveMonsterName.slug(goal.name))
        assertEquals("ⓐ-bat", SaveMonsterName.slug("Ⓐ Bat"))
    }

    /**
     * Mastery: `mastery_<n>` → the skill by the game's skill index (decompiled Farmer.cs:73-81: farming 0, fishing 1,
     * foraging 2, mining 3, combat 4). A 1.5 save (no `masteryExp`) has no mastery row; `masteryExp` itself is never
     * imported.
     */
    @Test
    fun testMasteryByTheGamesSkillIndexAndNotOnA15Save() {
        val mapping =
            SaveImportMapping(masteries = mapOf(0 to "farming", 1 to "fishing", 2 to "foraging", 3 to "mining", 4 to "combat"))
        val incoming = snapshot().copy(masteryExp = 15000, masteryClaimed = setOf(0, 2))
        val diff =
            FarmImportDiff.make(
                current = farm().copy(mastery = CategoryState(done = setOf("combat"))),
                incoming = incoming,
                mapping = mapping,
            )
        assertEquals(setOf("farming", "foraging"), diff[ImportCategory.MASTERY].toComplete)
        assertEquals(setOf("combat"), diff[ImportCategory.MASTERY].toUncomplete)
        val v15 = snapshot().copy(masteryClaimed = setOf(0))
        assertNull(FarmImportDiff.make(current = farm(), incoming = v15, mapping = mapping).categories[ImportCategory.MASTERY])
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

    // Idempotence and selection (ASV-484)

    /** Apply the diff with the pure helper, diff the same save again → empty; over all twelve categories. */
    @Test
    fun testApplyingTheDiffThenDiffingAgainIsEmpty() {
        val incoming =
            snapshot().copy(
                header = header(day = 17, season = SaveSeason.SUMMER, year = 3, farmType = SaveFarmType.WILDERNESS),
                isJojaMember = true,
                fishCaught = mapOf("(O)2" to 1, "(O)3" to 1, "(O)77" to 1),
                museumDonations = setOf("(O)60"),
                cooked = mapOf("(O)194" to 2),
                bundles =
                    mapOf(
                        14 to bundle("Crafts Room/14", "Construction/BO 114 1/388 99 0 388 99 0 390 99 0 709 10 0/4/3/14"),
                        5 to bundle("Pantry/5", "Rare Crops/O 347 1/417 1 0 433 1 0/0//5"),
                    ),
                bundleProgress = mapOf(14 to listOf(true, true, true, false), 5 to listOf(true, true)),
                friendship =
                    mapOf(
                        "Penny" to SaveFriendship(points = 3600, status = SaveFriendshipStatus.Married),
                        "Haley" to SaveFriendship(points = 250, status = SaveFriendshipStatus.Dating),
                        "Lewis" to SaveFriendship(points = 10, status = SaveFriendshipStatus.Friendly),
                    ),
                // The five tracker categories and both informational rows.
                craftingKnown = mapOf("Chest" to 2, "Scarecrow" to 0),
                shipped = mapOf("(O)24" to 3),
                secretNotesSeen = setOf(1),
                monsterKills = mapOf("Green Slime" to 5, "Shadow Guy" to 1),
                masteryExp = 100,
                masteryClaimed = setOf(1),
                goldenWalnutsFound = 3,
                achievements = setOf(4),
            )
        val mapping =
            mapping.copy(
                craftingRecipes = mapOf("Chest" to "(BC)130", "Scarecrow" to "(BC)8"),
                shipping = mapOf("(O)24" to "parsnip"),
                secretNotes = mapOf(1 to "note-1", 2 to "note-2"),
                monsterGoals = mapOf("green-slime" to listOf("slimes")),
                masteries = mapOf(0 to "farming", 1 to "fishing"),
            )
        val current =
            farm().copy(
                crafting = CategoryState(done = setOf("crafted|(BC)8")),
                secretNotes = CategoryState(done = setOf("note-2")),
                monsters = KillsState(kills = mapOf("bats" to 4)),
                mastery = CategoryState(done = setOf("farming")),
                fish = CategoryState(done = setOf("A")),
                cooking = CategoryState(done = setOf("81")),
                communityCenter = CategoryState(done = setOf("Construction Bundle|Hardwood")),
                friendship = FriendshipState(hearts = mapOf("Kent" to 5, "Penny" to 3), dating = setOf("Abigail")),
            )
        val first = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        assertFalse(first.isEmpty)
        for (category in listOf(
            ImportCategory.CRAFTING,
            ImportCategory.SHIPPED,
            ImportCategory.SECRET_NOTES,
            ImportCategory.MONSTERS,
            ImportCategory.MASTERY,
        )) {
            assertFalse("$category has something to write", first[category].isEmpty)
        }
        val second = FarmImportDiff.make(current = current.applying(first), incoming = incoming, mapping = mapping)
        assertTrue("$second", second.isEmpty)
        assertEquals(
            "shown again, never applied",
            listOf(ImportInformation.Walnuts(found = 3), ImportInformation.Achievements(count = 1)),
            second.information,
        )
        assertEquals("unmapped is reported again, and does not count", listOf("(O)77"), second[ImportCategory.FISH].unmapped)
    }

    /** Only the selected categories are applied. */
    @Test
    fun testApplyingOnlyTheSelectedCategories() {
        val incoming = snapshot().copy(fishCaught = mapOf("(O)3" to 1), museumDonations = setOf("(O)60"))
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        val applied = farm().applying(diff, categories = setOf(ImportCategory.MUSEUM))
        assertEquals(setOf("mineral|Emerald"), applied.museum.done)
        assertEquals(emptySet<String>(), applied.fish.done)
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

    // Android only (ASV-484)

    /**
     * Each tracker category, and the achievements row, needs its own section: without it the category has no entry
     * (the information no row) and the others are as with it, though the snapshot's field holds data that would
     * change the farm.
     */
    @Test
    fun aTrackerCategoryWithoutItsSectionIsNeverTouched() {
        val mapping =
            mapping.copy(
                craftingRecipes = mapOf("Chest" to "(BC)130"),
                shipping = mapOf("(O)24" to "parsnip"),
                secretNotes = mapOf(1 to "note-1"),
                monsterGoals = mapOf("green-slime" to listOf("slimes")),
            )
        val current =
            farm().copy(
                crafting = CategoryState(done = setOf("learned|(BC)130", "crafted|(BC)130")),
                shipped = CategoryState(done = setOf("parsnip")),
                secretNotes = CategoryState(done = setOf("note-1")),
                monsters = KillsState(kills = mapOf("slimes" to 7)),
            )
        val incoming =
            snapshot().copy(
                craftingKnown = mapOf("Mod Lamp" to 1),
                shipped = mapOf("(O)388" to 1),
                secretNotesSeen = setOf(30),
                monsterKills = mapOf("Shadow Guy" to 2),
                achievements = setOf(4, 5),
            )
        val covered = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        val sections =
            listOf(
                "craftingRecipes" to ImportCategory.CRAFTING,
                "basicShipped" to ImportCategory.SHIPPED,
                "secretNotesSeen" to ImportCategory.SECRET_NOTES,
                "specificMonstersKilled" to ImportCategory.MONSTERS,
            )
        for ((_, category) in sections) assertFalse("covered, $category would write", covered[category].isEmpty)
        assertTrue(covered.information.contains(ImportInformation.Achievements(count = 2)))
        for ((section, category) in sections) {
            val missing = incoming.copy(warnings = listOf(SaveParseWarning.MissingSection(section)))
            val diff = FarmImportDiff.make(current = current, incoming = missing, mapping = mapping)
            assertNull("no $section", diff.categories[category])
            assertEquals("no $section: the rest as covered", covered.categories - category, diff.categories)
            assertEquals("no $section", current, current.applying(diff, categories = setOf(category)))
        }
        val noAchievements = incoming.copy(warnings = listOf(SaveParseWarning.MissingSection("achievements")))
        assertEquals(
            "no achievements: no row",
            listOf<ImportInformation>(ImportInformation.Walnuts(found = 0)),
            FarmImportDiff.make(current = current, incoming = noAchievements, mapping = mapping).information,
        )
    }

    /**
     * iOS clamps a goal's sum to `Int.max` on overflow (`addingReportingOverflow`): two members of one goal at
     * [Int.MAX_VALUE] and 5 sum to [Int.MAX_VALUE], never a negative count; a sum below the cap is exact.
     */
    @Test
    fun aMonsterGoalsSumIsCappedAtIntMaxValue() {
        val mapping =
            SaveImportMapping(
                monsterGoals =
                    mapOf(
                        "green-slime" to listOf("slimes"),
                        "red-sludge" to listOf("slimes"),
                        "frost-jelly" to listOf("slimes", "frost"),
                    ),
            )
        val incoming =
            snapshot().copy(monsterKills = mapOf("Green Slime" to Int.MAX_VALUE, "Sludge" to 5, "Frost Jelly" to 7))
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(
            listOf(
                FarmImportChange.Kills(goalId = "frost", from = 0, to = 7),
                FarmImportChange.Kills(goalId = "slimes", from = 0, to = Int.MAX_VALUE),
            ),
            diff[ImportCategory.MONSTERS].changed,
        )
        assertEquals(Int.MAX_VALUE, cappedSum(Int.MAX_VALUE - 1, 2))
        assertEquals(Int.MAX_VALUE, cappedSum(Int.MAX_VALUE, Int.MAX_VALUE))
        assertEquals(Int.MAX_VALUE, cappedSum(Int.MAX_VALUE - 1, 1))
        assertEquals(12, cappedSum(5, 7))
    }

    /** A villager the farm has dated whom no save name maps to (Ghost) is never un-dated: the save cannot speak to it. */
    @Test
    fun aDatedVillagerNoSaveNameMapsToIsNeverUndated() {
        val incoming =
            snapshot().copy(friendship = mapOf("Haley" to SaveFriendship(points = 250, status = SaveFriendshipStatus.Dating)))
        val current = farm().copy(friendship = FriendshipState(dating = setOf("Ghost")))
        val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        assertEquals(setOf("Haley"), diff[ImportCategory.FRIENDSHIP].toComplete)
        assertEquals(emptySet<String>(), diff[ImportCategory.FRIENDSHIP].toUncomplete)
        assertEquals(setOf("Ghost", "Haley"), current.applying(diff).friendship.dating)
    }

    /** Hearts the farm holds for a villager no save name maps to (Ghost) are never cleared. */
    @Test
    fun heartsForAVillagerNoSaveNameMapsToAreNeverCleared() {
        val incoming =
            snapshot().copy(friendship = mapOf("Abigail" to SaveFriendship(points = 1000, status = SaveFriendshipStatus.Friendly)))
        val current = farm().copy(friendship = FriendshipState(hearts = mapOf("Ghost" to 3)))
        val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        assertEquals(
            listOf<FarmImportChange>(FarmImportChange.Hearts(villagerId = "Abigail", from = null, to = 4)),
            diff[ImportCategory.FRIENDSHIP].changed,
        )
        assertEquals(mapOf("Ghost" to 3, "Abigail" to 4), current.applying(diff).friendship.hearts)
    }

    /** A remixed bundle with no name is listed by its raw `bundleData` key. */
    @Test
    fun aNamelessRemixedBundleIsListedByItsRawKey() {
        val incoming = snapshot().copy(bundles = mapOf(6 to bundle("Pantry/6", "/O 347 1/417 1 0/0//6")))
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(listOf("Remixed bundles aren't imported yet: Pantry/6"), diff[ImportCategory.COMMUNITY_CENTER].unmapped)
        assertEquals(
            listOf<FarmImportChange>(FarmImportChange.RemixedBundles(from = false, to = true)),
            diff[ImportCategory.COMMUNITY_CENTER].changed,
        )
    }

    /**
     * Two villagers `Married` (a broken save): the first by save name is the spouse, capped at 14; the other is capped
     * at 10 like anyone who is not the spouse.
     */
    @Test
    fun twoMarriedVillagersMakeTheFirstByNameTheSpouse() {
        val married = SaveFriendship(points = 3600, status = SaveFriendshipStatus.Married)
        val incoming = snapshot().copy(friendship = mapOf("Penny" to married, "Abigail" to married))
        val diff = FarmImportDiff.make(current = farm(), incoming = incoming, mapping = mapping)
        assertEquals(
            listOf(
                FarmImportChange.Spouse(from = null, to = "Abigail"),
                FarmImportChange.Hearts(villagerId = "Abigail", from = null, to = 14),
                FarmImportChange.Hearts(villagerId = "Penny", from = null, to = 10),
            ),
            diff[ImportCategory.FRIENDSHIP].changed,
        )
    }

    /**
     * A bundle's flag list shorter than its slots (one flag, four slots): the flag maps to its slot, the slots with no
     * flag are not done (so a farm's done slot there is un-done), and nothing fails.
     */
    @Test
    fun aShortFlagListMarksOnlyTheFlaggedSlots() {
        val incoming = snapshot().copy(bundles = mapOf(0 to springCrops), bundleProgress = mapOf(0 to listOf(true)))
        val current = farm().copy(communityCenter = CategoryState(done = setOf("Spring Crops Bundle|Potato")))
        val diff = FarmImportDiff.make(current = current, incoming = incoming, mapping = mapping)
        assertEquals(setOf("Spring Crops Bundle|Parsnip"), diff[ImportCategory.COMMUNITY_CENTER].toComplete)
        assertEquals(setOf("Spring Crops Bundle|Potato"), diff[ImportCategory.COMMUNITY_CENTER].toUncomplete)
        assertEquals(emptyList<FarmImportChange>(), diff[ImportCategory.COMMUNITY_CENTER].changed)
    }
}
