package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pure diff, on hand-built snapshots and a small mapping table: the eight core cases of iOS `FarmImportDiffTests`
 * (`Packages/SaveImport/Tests/SaveImportTests/FarmImportDiffTests.swift` at `034ccf35`), by name and with the same
 * values, over iOS's own fixture mapping. The Community Center and friendship cases are ASV-483's; the tracker,
 * idempotence and selection cases are ASV-484's.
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
}
