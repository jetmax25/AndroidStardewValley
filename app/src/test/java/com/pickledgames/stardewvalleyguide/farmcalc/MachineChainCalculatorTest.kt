package com.pickledgames.stardewvalleyguide.farmcalc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor

/**
 * Machine outputs and depth-2 chains (SVG-227): iOS `MachineChainCalculatorTests` at `034ccf35`
 * (`Packages/FarmCalc/Tests/FarmCalcTests/MachineChainCalculatorTests.swift`), case by case with the same values:
 * fixture tables ([MachineFixture]), then bundled goldens ([FarmCalcBundled]).
 */
class MachineChainCalculatorTest {
    private val f = MachineFixture

    private fun outputs(
        id: String,
        quality: CropQuality = CropQuality.NORMAL,
        artisan: Boolean = false,
        tiller: Boolean = false,
    ): Map<String, MachineOption> =
        firstById(MachineChainCalculator.outputs(id, quality, artisan, tiller, f.catalog))

    private fun chains(id: String, artisan: Boolean = false): List<MachineOption> =
        MachineChainCalculator.chains(id, CropQuality.NORMAL, artisan, catalog = f.catalog)

    /** iOS `Dictionary(uniquingKeysWith: { first, _ in first })`. */
    private fun firstById(list: List<MachineOption>): Map<String, MachineOption> {
        val map = LinkedHashMap<String, MachineOption>()
        list.forEach { map.putIfAbsent(it.id, it) }
        return map
    }

    /** iOS `XCTAssertEqual` on two `Double?`: exact. */
    private fun eq(expected: Double?, actual: Double?, message: String? = null) =
        assertEquals(message, expected, actual)

    /** iOS `XCTUnwrap`. */
    private fun <T : Any> unwrap(value: T?, message: String? = null): T {
        assertNotNull(message, value)
        return value!!
    }

    // Criterion 1: a fruit's Keg and Jar outputs; Artisan raises both

    @Test
    fun testAFruitsOutputsIncludeKegWineAndJarJellyWithTheirValuesAndTimes() {
        val found = outputs(f.BERRY)
        val wine = unwrap(found["keg:wine"])
        val jelly = unwrap(found["jar:jelly"])
        eq(300.0, wine.value, "3 × base 100")
        eq(250.0, jelly.value, "2 × 100 + 50")
        eq(6.25, wine.days, "10000 min ÷ 1600")
        eq(2.5, jelly.days, "4000 min ÷ 1600")
        assertEquals(listOf(f.WINE), wine.steps.map { it.outputItemId })
        assertEquals(CropQuality.NORMAL, wine.steps[0].outputQuality)
        // Gain over raw and gold per processing day: (300 − 100) / 6.25 = 32; (250 − 100) / 2.5 = 60.
        eq(200.0, wine.gainOverRaw)
        eq(32.0, wine.goldPerDay)
        eq(60.0, jelly.goldPerDay)
    }

    @Test
    fun testArtisanRaisesWineAndJellyByTheArtisanPercent() {
        val plain = outputs(f.BERRY)
        val raised = outputs(f.BERRY, artisan = true)
        val factor = 1 + f.artisanPercent.toDouble() / 100
        for (id in listOf("keg:wine", "jar:jelly")) {
            val before = unwrap(plain[id]?.value, id)
            eq(floor(before * factor), raised[id]?.value, id)
        }
        eq(420.0, raised["keg:wine"]?.value)
        eq(350.0, raised["jar:jelly"]?.value)
    }

    @Test
    fun testValueIsPerInputUnit() {
        // Dehydrator: (7.5 × 100 + 25) / 5 fruit = 155 per berry; Raisins 600 / 5 = 120 per grape.
        eq(155.0, outputs(f.BERRY)["dehydrator:dried"]?.value)
        eq(120.0, outputs(f.GRAPE)["dehydrator:raisins"]?.value)
        // With Artisan: 775 × 1.4 = 1085, / 5 = 217.
        eq(217.0, outputs(f.BERRY, artisan = true)["dehydrator:dried"]?.value)
    }

    @Test
    fun testTheRawBaselineFollowsQualityAndTiller() {
        // Iridium berry: raw 200 (wine ignores quality: 300); Tiller raises the fruit's raw 100 to 110.
        eq(100.0, outputs(f.BERRY, CropQuality.IRIDIUM)["keg:wine"]?.gainOverRaw)
        eq(190.0, outputs(f.BERRY, tiller = true)["keg:wine"]?.gainOverRaw)
    }

    // Criterion 2: wine chains into the Cask; depth ≤ 2

    @Test
    fun testWineChainsIntoTheCaskWithCumulativeTimeAndValue() {
        val chain = unwrap(chains(f.BERRY).firstOrNull { it.id == "keg:wine > cask:wine" })
        assertEquals(listOf(f.KEG, f.CASK), chain.steps.map { it.machineItemId })
        eq(600.0, chain.value, "wine 300 × 2 at iridium")
        assertEquals(CropQuality.IRIDIUM, chain.steps[1].outputQuality)
        eq(6.25 + 56, chain.days, "keg + cask")
        eq((600 - 100) / 62.25, chain.goldPerDay)
        assertEquals(f.KEG, chain.firstMachineItemId)
        assertTrue(chain.isChain)
    }

    @Test
    fun testArtisanRaisesAChainOnceOnTheSoldGood() {
        // 600 × 1.4 = 840; Artisan on the wine first would give 420 × 2 × 1.4 = 1176.
        eq(840.0, chains(f.BERRY, artisan = true).firstOrNull { it.id == "keg:wine > cask:wine" }?.value)
    }

    @Test
    fun testChainsNeverExceedDepthTwo() {
        // A → B (M1) → C (M2) → D (M3): only A → B → C; nothing reaches D.
        val all = MachineChainCalculator.outputs(f.CHAIN_A, CropQuality.NORMAL, artisan = false, catalog = f.catalog) +
            chains(f.CHAIN_A)
        assertEquals(listOf("m1:b", "m1:b > m2:c"), all.map { it.id })
        assertTrue(all.all { it.steps.size <= MachineChainCalculator.MAX_DEPTH })
        assertFalse(all.any { it.steps.lastOrNull()?.outputItemId == f.CHAIN_D })
        // The chain's value is the last step's (fixed 200).
        eq(200.0, chains(f.CHAIN_A).firstOrNull()?.value)
    }

    @Test
    fun testAnItemWithoutChainsHasNone() {
        assertTrue(chains(f.GRAPE).all { it.id == "keg:wine > cask:wine" })
        assertTrue(chains(f.STONE).isEmpty())
    }

    // Criterion 4: category inputs; no recipes

    @Test
    fun testACategoryRecipeMatchesThroughTheItemsCategory() {
        // Keg wine takes "Fruit", not an item id: the berry matches through its Items category.
        val wine = outputs(f.BERRY)["keg:wine"]
        assertNull(wine?.steps?.get(0)?.recipe?.input?.itemId)
        assertEquals("Fruit", wine?.steps?.get(0)?.recipe?.input?.category)
        // A grape is a fruit, but the dried-fruit recipe excludes it; its own raisins recipe is used.
        assertEquals(setOf("keg:wine", "jar:jelly", "dehydrator:raisins"), outputs(f.GRAPE).keys)
        assertTrue(outputs(f.STONE).isEmpty())
        assertTrue(outputs("(O)not-in-items").isEmpty())
    }

    // Bundled goldens

    @Test
    fun testAncientFruitOutputsAndChainMatchTheWiki() {
        val id = "(O)454"
        fun found(artisan: Boolean): Map<String, MachineOption> = firstById(
            MachineChainCalculator.outputs(id, CropQuality.NORMAL, artisan, catalog = FarmCalcBundled.catalog) +
                MachineChainCalculator.chains(id, CropQuality.NORMAL, artisan, catalog = FarmCalcBundled.catalog),
        )
        val plain = found(false)
        // Ancient Fruit (rev 192083): sell price 550. Keg (rev 195253): wine 3 × base = 1650, 10000 min.
        eq(1650.0, plain["keg:wine"]?.value)
        eq(6.25, plain["keg:wine"]?.days)
        // Preserves Jar (rev 195389): jelly 2 × base + 50 = 1150.
        eq(1150.0, plain["preserves-jar:jelly"]?.value)
        // Dehydrator (rev 193436): "1.5 × Base + 5g per Fruit" = 830 per fruit, one day.
        eq(830.0, plain["dehydrator:dried-fruit"]?.value)
        eq(1.0, plain["dehydrator:dried-fruit"]?.days)
        // Cask (rev 179542): iridium wine "(3 x Base) x 2" = 3300, 56 days after the keg's 6.25.
        eq(3300.0, plain["keg:wine > cask:wine"]?.value)
        eq(62.25, plain["keg:wine > cask:wine"]?.days)
        // Artisan (+40%, Farming/Skill rev 190383): 2310, 1610, 5810 / 5 = 1162, 4620.
        val artisan = found(true)
        eq(2310.0, artisan["keg:wine"]?.value)
        eq(1610.0, artisan["preserves-jar:jelly"]?.value)
        eq(1162.0, artisan["dehydrator:dried-fruit"]?.value)
        eq(4620.0, artisan["keg:wine > cask:wine"]?.value)
    }

    @Test
    fun testGoldCheeseNeedsOnlyTheCasksLastStep() {
        // Cheese Press (rev 183811): Large Milk makes gold Cheese, 230 × 1.5 = 345, 200 min.
        // Cask (rev 179542): Cheese silver 3, gold 7, iridium 14 days; iridium 230 × 2 = 460, so a gold
        // Cheese needs 14 − 7 = 7 more days.
        val largeMilk = "(O)186"
        val single = unwrap(
            MachineChainCalculator.outputs(largeMilk, CropQuality.NORMAL, artisan = false,
                catalog = FarmCalcBundled.catalog).firstOrNull(),
        )
        eq(345.0, single.value)
        assertEquals(CropQuality.GOLD, single.steps[0].outputQuality)
        val chain = unwrap(
            MachineChainCalculator.chains(largeMilk, CropQuality.NORMAL, artisan = false,
                catalog = FarmCalcBundled.catalog).firstOrNull(),
        )
        assertEquals("cheese-press:cheese:large-milk > cask:cheese", chain.id)
        eq(460.0, chain.value)
        eq(7.0, chain.steps[1].days)
        eq(200.0 / 1600 + 7, chain.days)
    }

    @Test
    fun testBundledGrapeTakesRaisinsNotDriedFruit() {
        // Dehydrator (rev 193436): "5 of Any Fruit (except Grapes)"; 5 Grapes → Raisins 600.
        val list = MachineChainCalculator.outputs("(O)398", CropQuality.NORMAL, artisan = false,
            catalog = FarmCalcBundled.catalog)
        val ids = list.map { it.id }
        assertTrue(ids.contains("dehydrator:raisins"))
        assertFalse(ids.contains("dehydrator:dried-fruit"))
        eq(120.0, list.firstOrNull { it.id == "dehydrator:raisins" }?.value)
    }

    @Test
    fun testBundledBrownEggsMakeMayonnaiseLikeWhiteEggs() {
        // SVG-233. Mayonnaise Machine (rev 190554): "Regular white or brown chicken eggs produce normal
        // quality Mayonnaise, and Large white or brown chicken eggs produce gold-quality mayonnaise";
        // Mayonnaise 190g, 180 min; gold 190 × 1.5 = 285.
        fun only(id: String): MachineOption {
            val list = MachineChainCalculator.outputs(id, CropQuality.NORMAL, artisan = false,
                catalog = FarmCalcBundled.catalog)
            assertEquals(id, 1, list.size)
            return unwrap(list.firstOrNull(), id)
        }
        val brown = only("(O)180")
        assertEquals("mayonnaise-machine:mayonnaise:brown-egg", brown.id)
        eq(190.0, brown.value)
        assertEquals(CropQuality.NORMAL, brown.steps[0].outputQuality)
        eq(180.0 / 1600, brown.days)
        val largeBrown = only("(O)182")
        assertEquals("mayonnaise-machine:mayonnaise:large-brown-egg", largeBrown.id)
        eq(285.0, largeBrown.value)
        assertEquals(CropQuality.GOLD, largeBrown.steps[0].outputQuality)
        for ((brownId, whiteId) in listOf("(O)180" to "(O)176", "(O)182" to "(O)174")) {
            val white = only(whiteId)
            val twin = only(brownId)
            eq(white.value, twin.value, brownId)
            eq(white.days, twin.days, brownId)
            assertEquals(brownId, white.steps.map { it.outputQuality }, twin.steps.map { it.outputQuality })
        }
    }
}
