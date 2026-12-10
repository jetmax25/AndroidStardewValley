package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The value rules: the five iOS `SaveProgressRulesTests` cases that call these types directly, by name and with the
 * same values (`Packages/SaveImport/Tests/SaveImportTests/SaveProgressRulesTests.swift` at `034ccf35`). The seven that
 * read a save are ASV-488's. The cases after `testFourSlotsRequiredThreeCompleteWithThreeFlagsNotTwo` are Android only.
 */
class SaveProgressValuesTest {
    private fun bundle(
        key: String,
        value: String,
    ): SaveBundleDefinition {
        val parsed = SaveBundleDefinition.parse(key, value)
        assertNotNull("$key should parse", parsed)
        return parsed!!
    }

    // Item ids

    /** 1.6 writes basicShipped, recipesCooked and museumPieces ids bare, numbers or words (gate G3). */
    @Test
    fun testBareIdsQualifyAndQualifiedIdsAreKept() {
        assertEquals("(O)145", SaveItemId.normalise("145"))
        assertEquals("(O)72", SaveItemId.normalise(" 72 "))
        assertEquals("(O)145", SaveItemId.normalise("(O)145"))
        assertEquals("(BC)12", SaveItemId.normalise("(BC)12"))
        assertEquals("(O)Carrot", SaveItemId.normalise("Carrot"))
        assertEquals("(O)MossSoup", SaveItemId.normalise("MossSoup"))
        assertNull(SaveItemId.normalise("Moss Soup"))
        assertNull(SaveItemId.normalise("-5"))
        assertNull(SaveItemId.normalise(""))
        assertNull(SaveItemId.normalise("()"))
        assertNull(SaveItemId.normalise("-1"))
        // Android only: numbers are read as Swift's 64-bit Int, so past Int a negative is still negative, and past
        // Long it is not a number (iOS `Int(text) ?? 0`) and qualifies.
        assertNull(SaveItemId.normalise("-3000000000"))
        assertEquals("(O)-99999999999999999999", SaveItemId.normalise("-99999999999999999999"))
    }

    // Hearts

    /** 250 friendship points per heart: Stardew Valley Wiki, "Friendship" (confirmed at gate G2). */
    @Test
    fun testHeartsAreQuarterThousandPointsFlooredAndClamped() {
        val table = mapOf(0 to 0, 249 to 0, 250 to 1, 2499 to 9, 3600 to 14, 3749 to 14, 4000 to 14, -50 to 0)
        for ((points, hearts) in table) {
            assertEquals("points $points", hearts, SaveFriendship.hearts(points))
        }
    }

    @Test
    fun testAnUnknownStatusIsKeptAsWritten() {
        assertEquals(SaveFriendshipStatus.Roommate, SaveFriendshipStatus.fromRaw("Roommate"))
        assertEquals(SaveFriendshipStatus.Engaged, SaveFriendshipStatus.fromRaw("Engaged"))
        assertEquals(SaveFriendshipStatus.Divorced, SaveFriendshipStatus.fromRaw("Divorced"))
        assertEquals(SaveFriendshipStatus.Other("Weird"), SaveFriendshipStatus.fromRaw("Weird"))
    }

    // Bundles

    @Test
    fun testABundleDefinitionParsesSlotsAndRequiredCount() {
        val required =
            bundle("Crafts Room/14", "Construction/BO 114 1/388 99 0 390 99 0 709 10 1 24 1 2/4/3/14/Construction")
        assertEquals("Crafts Room", required.room)
        assertEquals(14, required.index)
        assertEquals("Construction", required.name)
        assertEquals(3, required.requiredCount)
        assertEquals(
            listOf(
                SaveBundleSlot(itemId = "(O)388", quantity = 99, quality = 0),
                SaveBundleSlot(itemId = "(O)390", quantity = 99, quality = 0),
                SaveBundleSlot(itemId = "(O)709", quantity = 10, quality = 1),
                SaveBundleSlot(itemId = "(O)24", quantity = 1, quality = 2),
            ),
            required.slots,
        )

        val all = bundle("Pantry/0", "Spring Crops/O 465 20/24 1 0 188 1 0/0//0/Spring Crops")
        assertEquals("an empty count field means every slot", 2, all.requiredCount)
        val short = bundle("Pantry/1", "Old/O 1 1/24 1 0 188 1 0/0")
        assertEquals("no count field means every slot", 2, short.requiredCount)

        val money = bundle("Vault/23", "2,500g/O 220 3/-1 2500 2500/4//23/2,500g")
        assertEquals(listOf(SaveBundleSlot(itemId = null, quantity = 2500, quality = 2500)), money.slots)

        assertNull("key without an index", SaveBundleDefinition.parse("Pantry", "A/B/24 1 0/0"))
        assertNull("not whole triples", SaveBundleDefinition.parse("Pantry/2", "A/B/24 1/0"))
        assertNull("unreadable id", SaveBundleDefinition.parse("Pantry/3", "A/B/-5 1 0/0"))
        assertEquals("(O)Moss", SaveBundleDefinition.parse("Pantry/4", "A/B/Moss 1 0/0")?.slots?.first()?.itemId)
    }

    @Test
    fun testFourSlotsRequiredThreeCompleteWithThreeFlagsNotTwo() {
        val bundle = bundle("Crafts Room/14", "C/R/388 1 0 390 1 0 709 1 0 24 1 0/4/3")
        assertEquals(4, bundle.slots.size)
        assertTrue(bundle.isComplete(listOf(true, true, true, false)))
        assertTrue(bundle.isComplete(listOf(true, false, true, true)))
        assertFalse(bundle.isComplete(listOf(true, true, false, false)))
    }

    // Android only: edges of the same rules that the iOS cases above leave implicit.

    /** Swift's `split(separator:)` drops empty words, so doubled spaces still make whole triples. */
    @Test
    fun doubledSpacesInTheItemListAreIgnored() {
        val bundle = bundle("Pantry/5", "A/B/24  1 0   188 1 0/0")
        assertEquals(listOf("(O)24", "(O)188"), bundle.slots.map { it.itemId })
    }

    @Test
    fun aValueWithFewerThanThreeFieldsOrNoItemsIsNull() {
        assertNull(SaveBundleDefinition.parse("Pantry/6", "A/B"))
        assertNull(SaveBundleDefinition.parse("Pantry/7", "A/B/"))
        assertNull("a quantity that is not a number", SaveBundleDefinition.parse("Pantry/8", "A/B/24 x 0/0"))
        assertNull("a key whose index is empty", SaveBundleDefinition.parse("Pantry/", "A/B/24 1 0/0"))
    }

    @Test
    fun aQualifiedIdNeedsTextInsideAndAfterTheBrackets() {
        assertNull(SaveItemId.normalise("(O)"))
        assertNull(SaveItemId.normalise("(O"))
        assertNull(SaveItemId.normalise("(O) 145"))
        assertEquals("(O)145", SaveItemId.normalise(" (O)145\n"))
    }

    @Test
    fun heartsOnAFriendshipReadItsPoints() {
        assertEquals(8, SaveFriendship(points = 2000, status = SaveFriendshipStatus.Dating).hearts)
    }

    @Test
    fun completedBundlesAreThoseWhoseFlagsReachTheirDefinition() {
        val header =
            SaveHeader(
                gameVersion = "1.6.15",
                farmerName = "Ann",
                farmName = "Elm",
                day = 5,
                season = SaveSeason.FALL,
                year = 1,
                farmType = SaveFarmType.STANDARD,
                money = 5,
                totalMoneyEarned = 50,
                uniqueMultiplayerId = "42",
                warnings = emptyList(),
            )
        val snapshot =
            SaveSnapshot(
                header = header,
                bundleProgress =
                    mapOf(
                        14 to listOf(true, true, true, false),
                        0 to listOf(true, false),
                        99 to listOf(true),
                    ),
                bundles =
                    mapOf(
                        14 to bundle("Crafts Room/14", "C/R/388 1 0 390 1 0 709 1 0 24 1 0/4/3"),
                        0 to bundle("Pantry/0", "Spring Crops/O 465 20/24 1 0 188 1 0/0"),
                    ),
            )
        assertEquals(setOf(14), snapshot.completedBundles)
        assertEquals(SaveSnapshot(header), SaveSnapshot(header))
        assertNull(SaveSnapshot(header).masteryExp)
    }

    // ASV-549 (BACKLOG 14.1.7): numbers and whitespace as Swift reads them

    /**
     * Swift's `Int(_:)` reads ASCII digits only (iOS `SaveProgressValues.swift:102, 109` at `034ccf35`): a stack quantity
     * or a bundle index in Arabic-Indic digits makes the definition unreadable (null), so the collector lists the entry
     * as unmapped, as iOS does. Kotlin's `toIntOrNull`, the code before ASV-549, read `٥` as 5 and `٠` as 0. A required
     * count in those digits is not a number: every slot is required.
     */
    @Test
    fun nonAsciiDigitsAreRefusedAsSwiftDoes() {
        assertNull("a stack quantity", SaveBundleDefinition.parse("Pantry/0", "A/B/24 ٥ 0/0"))
        assertNull("a bundle index", SaveBundleDefinition.parse("Pantry/٠", "A/B/24 1 0/0"))
        assertEquals(2, bundle("Pantry/1", "A/B/24 1 0 188 1 0/0/١").requiredCount)
        assertEquals(1, bundle("Pantry/2", "A/B/24 1 0 188 1 0/0/+1").requiredCount)
    }

    /**
     * Swift trims `.whitespacesAndNewlines`, which holds U+0085 (NEL), and its `isWhitespace` counts NEL too (iOS
     * `SaveProgressValues.swift:14, 20`): an id wrapped in NEL is that id, and a NEL inside an id refuses it. Kotlin's
     * `trim()` left NEL, and trimmed U+001C, which Swift keeps.
     */
    @Test
    fun aNelAroundAnIdIsTrimmedAsSwiftDoes() {
        assertEquals("(O)72", SaveItemId.normalise("\u008572\u0085"))
        assertNull(SaveItemId.normalise("7\u00852"))
        assertEquals("U+001C is no Swift whitespace", "(O)\u001C72", SaveItemId.normalise("\u001C72"))
    }
}
