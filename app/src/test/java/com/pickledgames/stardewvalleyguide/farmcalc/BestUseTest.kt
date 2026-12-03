package com.pickledgames.stardewvalleyguide.farmcalc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Best use of this item" (SVG-227, gate G2), grouped [BestUse.rank] and flat [BestUse.allOptions]: iOS
 * `BestUseTests` at `034ccf35` (`Packages/FarmCalc/Tests/FarmCalcTests/BestUseTests.swift`), case by case with the
 * same values.
 */
class BestUseTest {
    private val f = MachineFixture

    private fun all(
        id: String,
        quality: CropQuality = CropQuality.NORMAL,
        artisan: Boolean = false,
        tiller: Boolean = false,
    ): List<BestUse.Option> = BestUse.allOptions(id, quality, artisan, tiller, f.catalog)

    private fun rank(id: String, tiller: Boolean = false): List<BestUse.Entry> =
        BestUse.rank(id, CropQuality.NORMAL, artisan = false, tiller = tiller, catalog = f.catalog)

    /** iOS `XCTAssertEqual` on two `Double?`: exact. */
    private fun eq(expected: Double?, actual: Double?, message: String? = null) =
        assertEquals(message, expected, actual)

    // Criterion 3: order by value per unit, ties by shorter time, raw included

    @Test
    fun testAllOptionsSortsEveryOptionByValuePerUnitAndIncludesRaw() {
        // Keg → Cask 600, Keg 300, Jar 250, Dehydrator 155, raw 100.
        val options = all(f.BERRY)
        assertEquals(
            listOf("keg:wine > cask:wine", "keg:wine", "jar:jelly", "dehydrator:dried", "raw"),
            options.map { it.id },
        )
        assertEquals(listOf(600.0, 300.0, 250.0, 155.0, 100.0), options.map { it.value })
        val raw = options.lastOrNull()
        assertEquals(true, raw?.isRaw)
        eq(0.0, raw?.days)
        assertNull(raw?.goldPerDay)
    }

    @Test
    fun testATieGoesToTheShorterTime() {
        // X and Y both pay 100; Y takes 1 day, X 2.
        assertEquals(listOf("y:tie", "x:tie", "raw"), all(f.TIE).map { it.id })
        assertEquals(listOf("(BC)Y", "(BC)X", null), rank(f.TIE).map { it.machineItemId })
    }

    @Test
    fun testRankGroupsByFirstMachineWithKegFirstAndTheCaskChainShown() {
        val entries = rank(f.BERRY)
        assertEquals(listOf(f.KEG, f.JAR, f.DEHYDRATOR, null), entries.map { it.machineItemId })
        val keg = entries.firstOrNull()
        assertNotNull(keg)
        keg!!
        assertEquals("keg:wine > cask:wine", keg.chain?.id)
        assertEquals("keg:wine", keg.single?.id)
        eq(600.0, keg.best.value, "the entry ranks by its best: the chain")
        assertEquals(listOf("keg:wine > cask:wine", "keg:wine"), keg.options.map { it.id })
        assertNull("jelly has no next machine", entries[1].chain)
        assertEquals(true, entries.lastOrNull()?.isRaw)
        eq(100.0, entries.lastOrNull()?.best?.value)
        // One entry per first machine: four entries for five options.
        assertEquals(4, entries.size)
    }

    @Test
    fun testTillerRaisesOnlyTheRawOptionOfAFruit() {
        val options = all(f.BERRY, tiller = true)
        eq(110.0, options.firstOrNull { it.isRaw }?.value, "100 × 1.1")
        eq(300.0, options.firstOrNull { it.id == "keg:wine" }?.value)
    }

    @Test
    fun testTillerLeavesAnAnimalProductAlone() {
        // An Animal Product is not a vegetable, fruit or flower.
        assertEquals(all(f.EGG).map { it.value }, all(f.EGG, tiller = true).map { it.value })
        assertEquals(listOf(50.0), all(f.EGG, tiller = true).map { it.value })
    }

    // Criterion 4: no recipes → only raw

    @Test
    fun testAnItemNoMachineTakesGivesOnlyTheRawOption() {
        assertEquals(listOf("raw"), all(f.STONE).map { it.id })
        eq(20.0, all(f.STONE).firstOrNull()?.value)
        val entries = rank(f.STONE)
        assertEquals(1, entries.size)
        assertEquals(true, entries.firstOrNull()?.isRaw)
        assertTrue(all("(O)not-in-items").isEmpty())
    }

    // Bundled

    @Test
    fun testAncientFruitPutsKegFirstWithTheCaskChain() {
        // Ancient Fruit (rev 192083) 550; Keg (195253) 3×; Cask (179542) ×2; Preserves Jar (195389) 2× + 50;
        // Dehydrator (193436) 1.5× + 5 per fruit.
        val id = "(O)454"
        val options = BestUse.allOptions(id, CropQuality.NORMAL, artisan = false, tiller = false,
            catalog = FarmCalcBundled.catalog)
        assertEquals(listOf(3300.0, 1650.0, 1150.0, 830.0, 550.0), options.map { it.value })
        val entries = BestUse.rank(id, CropQuality.NORMAL, artisan = false, tiller = false,
            catalog = FarmCalcBundled.catalog)
        assertEquals(listOf("(BC)12", "(BC)15", "(BC)Dehydrator", null), entries.map { it.machineItemId })
        assertEquals(listOf("(BC)12", "(BC)163"), entries.firstOrNull()?.chain?.steps?.map { it.machineItemId })
    }

    @Test
    fun testBundledEggIsUnchangedByTiller() {
        // Egg (Animal Product) sells for 50 either way; its best use is the Mayonnaise Machine (190).
        val egg = "(O)176"
        fun raw(tiller: Boolean): Double? =
            BestUse.allOptions(egg, CropQuality.NORMAL, artisan = false, tiller = tiller,
                catalog = FarmCalcBundled.catalog).firstOrNull { it.isRaw }?.value
        eq(50.0, raw(true))
        eq(50.0, raw(false))
        assertEquals(
            "(BC)24",
            BestUse.rank(egg, CropQuality.NORMAL, artisan = false, tiller = true, catalog = FarmCalcBundled.catalog)
                .firstOrNull()?.machineItemId,
        )
    }
}
