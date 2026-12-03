package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.MachineFixture.crop
import com.pickledgames.stardewvalleyguide.farmcalc.MachineFixture.item
import com.pickledgames.stardewvalleyguide.farmcalc.MachineFixture.profession
import com.pickledgames.stardewvalleyguide.farmcalc.MachineFixture.recipe
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.HarvestYield
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.guidedata.QualityStats
import com.pickledgames.stardewvalleyguide.guidedata.SeedPrice
import com.pickledgames.stardewvalleyguide.guidedata.StatRow
import com.pickledgames.stardewvalleyguide.skills.ModifierGroup
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Profit per day: iOS `ProfitCalculatorTests` at `034ccf35` (`Packages/FarmCalc/Tests/FarmCalcTests/
 * ProfitCalculatorTests.swift`), case by case with the same expected values: fixture tables (values worked by hand in
 * the comments), then the bundled tables.
 */
class ProfitCalculatorTest {

    private companion object {
        const val BERRY_ID = "(O)fixture-berry"
        const val BEAN_ID = "(O)fixture-bean"
        const val BREW_ID = "(O)fixture-brew"
        const val OIL_ID = "(O)fixture-oil"

        /**
         * A fruit: base 100 (silver 125, gold 150, iridium 200); 8 days (1-2-2-2-1), no regrowth; one item per
         * harvest; seeds 40 at one shop, 30 at another.
         */
        val berry: CropRow = crop(
            "Fixture Berry", BERRY_ID, stages = listOf(1, 2, 2, 2, 1), seedPrice = 40,
            harvestYield = HarvestYield(min = 1, max = 1, extraChance = 0.0),
            seedPrices = listOf(SeedPrice(shop = "A", price = 40), SeedPrice(shop = "B", price = 30)),
        )

        /**
         * A vegetable: base 45; also has its own keg recipe (5 in → 1 Brew, fixed 150, not an artisan good) and an
         * oil-maker-like jar recipe whose output Artisan excludes.
         */
        val bean: CropRow = crop("Fixture Bean", BEAN_ID, stages = listOf(2, 2), seedPrice = 10, regrowthDays = 2)

        val catalog = FarmCalcCatalog(
            items = listOf(
                item(BERRY_ID, "Fruit", QualityPrices(base = 100, silver = 125, gold = 150, iridium = 200)),
                item(BEAN_ID, "Vegetable", QualityPrices(base = 45, silver = 56, gold = 67, iridium = 90)),
            ),
            machineRecipes = listOf(
                recipe("keg:wine", machine = "(BC)12", category = "Fruit", output = "(O)348",
                    value = MachineValue.Formula(3.0, 0), time = ProcessingTime.Days(1)),
                recipe("keg:juice", machine = "(BC)12", category = "Vegetable", output = "(O)350",
                    value = MachineValue.Formula(2.25, 0), time = ProcessingTime.Days(1)),
                recipe("keg:brew", machine = "(BC)12", itemId = BEAN_ID, quantity = 5, output = BREW_ID,
                    value = MachineValue.Fixed(150), time = ProcessingTime.Days(1), artisan = false),
                recipe("preserves-jar:jelly", machine = "(BC)15", category = "Fruit", output = "(O)344",
                    value = MachineValue.Formula(2.0, 50), time = ProcessingTime.Days(1)),
                recipe("preserves-jar:oil", machine = "(BC)15", itemId = BEAN_ID, output = OIL_ID,
                    value = MachineValue.Fixed(100), time = ProcessingTime.Days(1)),
            ),
            professionModifiers = listOf(
                profession(ModifierProfession.ARTISAN, 40, ModifierGroup.ARTISAN_GOODS, excluded = listOf(OIL_ID)),
                profession(ModifierProfession.TILLER, 10, ModifierGroup.CROPS),
            ),
            growthModifierRows = emptyList(),
        )
    }

    private fun value(
        crop: CropRow,
        quality: CropQuality = CropQuality.NORMAL,
        processing: Processing,
        artisan: Boolean = false,
        tiller: Boolean = false,
    ): Double? = ProfitCalculator.unitValue(crop, quality, processing, artisan, tiller, catalog)

    private fun perDay(
        crop: CropRow,
        quality: CropQuality = CropQuality.NORMAL,
        processing: Processing = Processing.RAW,
        artisan: Boolean = false,
        tiller: Boolean = false,
    ): ProfitEstimate? = ProfitCalculator.perDay(
        crop = crop, plantedOn = FarmDate(day = 1, season = Season.SPRING), modifiers = GrowthModifiers.NONE,
        quality = quality, processing = processing, artisan = artisan, tiller = tiller, catalog = catalog,
    )

    // Definitions (gate G2)

    @Test
    fun testProfitPerDayIsRevenueLessTheCheapestSeedOverTheWindow() {
        // One harvest on spring 9 (8 days); 1 item × 100; cheapest seed 30 (not seedPrice 40).
        val estimate = unwrap(perDay(berry))
        assertEquals(listOf(FarmDate(day = 9, season = Season.SPRING)), estimate.harvests)
        assertEquals(30, estimate.seedCost)
        assertEquals(8, estimate.daysInWindow)
        assertEquals(100.0, estimate.revenue, 0.0)
        assertEquals(70.0 / 8, estimate.perDay, 1e-9)
    }

    @Test
    fun testARegrowingCropCountsEveryHarvestAndPaysForTheSeedOnce() {
        // Bean: 4 days then every 2: spring 5, 7, …, 27 = 12 harvests at raw 45; window 26 days; seed 10.
        val estimate = unwrap(perDay(bean))
        assertEquals((5..27 step 2).toList(), estimate.harvests.map { it.day })
        assertEquals(26, estimate.daysInWindow)
        assertEquals(10, estimate.seedCost)
        assertEquals((12 * 45 - 10) / 26.0, estimate.perDay, 1e-9)
    }

    @Test
    fun testProfitPerDayRisesWithQuality() {
        // (100 − 30)/8, (125 − 30)/8, (150 − 30)/8, (200 − 30)/8.
        val figures = CropQuality.entries.map { unwrap(perDay(berry, it)).perDay }
        assertEquals(listOf(70, 95, 120, 170).map { it / 8.0 }, figures)
        assertTrue("normal < silver < gold < iridium", figures.zipWithNext().all { (a, b) -> a < b })
    }

    // Keg and jar value rules (SVG-224)

    @Test
    fun testKegAndJarFollowTheRecipeValueRules() {
        assertEquals("wine = 3 × base 100", 300.0, value(berry, processing = Processing.KEG))
        assertEquals("jelly = 2 × base 100 + 50", 250.0, value(berry, processing = Processing.JAR))
        assertEquals("the bean's own jar recipe beats any category one", 100.0, value(bean, processing = Processing.JAR))
        // The bean's own keg recipe (5 in, 1 out, 150) wins over juice (2.25 × 45 = 101.25 → 101): 30 per bean.
        assertEquals(30.0, value(bean, processing = Processing.KEG))
    }

    @Test
    fun testANormalQualityRecipeIgnoresTheInputQuality() {
        assertEquals(300.0, value(berry, CropQuality.IRIDIUM, Processing.KEG))
        assertEquals(200.0, value(berry, CropQuality.IRIDIUM, Processing.RAW))
    }

    @Test
    fun testArtisanChangesKegValueButNotRawValue() {
        assertEquals("300 × 1.4", 420.0, value(berry, processing = Processing.KEG, artisan = true))
        assertEquals("250 × 1.4", 350.0, value(berry, processing = Processing.JAR, artisan = true))
        assertEquals(value(berry, processing = Processing.RAW), value(berry, processing = Processing.RAW, artisan = true))
        assertEquals(150.0, value(berry, CropQuality.GOLD, Processing.RAW, artisan = true))
    }

    @Test
    fun testArtisanSkipsGoodsThatAreNotArtisanGoodsOrAreExcluded() {
        assertEquals("not an artisan good", 30.0, value(bean, processing = Processing.KEG, artisan = true))
        assertEquals("Artisan excludes this output", 100.0, value(bean, processing = Processing.JAR, artisan = true))
    }

    @Test
    fun testTillerRaisesRawCropsOnly() {
        assertEquals("100 × 1.1", 110.0, value(berry, processing = Processing.RAW, tiller = true))
        assertEquals("125 × 1.1 = 137.5, floored", 137.0, value(berry, CropQuality.SILVER, Processing.RAW, tiller = true))
        assertEquals(300.0, value(berry, processing = Processing.KEG, tiller = true))
    }

    @Test
    fun testTheProcessingFlowsIntoProfitPerDay() {
        val raw = unwrap(perDay(berry, CropQuality.NORMAL, Processing.RAW, artisan = true))
        val keg = unwrap(perDay(berry, CropQuality.NORMAL, Processing.KEG))
        val kegArtisan = unwrap(perDay(berry, CropQuality.NORMAL, Processing.KEG, artisan = true))
        assertEquals(70.0 / 8, raw.perDay, 1e-9)
        assertEquals(270.0 / 8, keg.perDay, 1e-9)
        assertEquals(390.0 / 8, kegArtisan.perDay, 1e-9)
    }

    @Test
    fun testNoRecipeOrNoHarvestIsNil() {
        val unpriced = crop("Nothing", "(O)unknown", stages = listOf(3))
        assertNull(value(unpriced, CropQuality.NORMAL, Processing.KEG))
        assertNull(value(unpriced, CropQuality.NORMAL, Processing.RAW))
        assertNull(
            ProfitCalculator.perDay(
                crop = berry, plantedOn = FarmDate(day = 1, season = Season.SUMMER), modifiers = GrowthModifiers.NONE,
                quality = CropQuality.NORMAL, processing = Processing.RAW, artisan = false, tiller = false,
                catalog = catalog,
            ),
        )
    }

    // Yield (gate G2)

    @Test
    fun testExpectedItemsPerHarvestFormula() {
        // (min + max)/2 + p/(1 − p).
        assertEquals(1.0, ProfitCalculator.expectedItemsPerHarvest(null), 0.0)
        assertEquals(5.5, ProfitCalculator.expectedItemsPerHarvest(HarvestYield(min = 4, max = 7, extraChance = 0.0)), 0.0)
        assertEquals(
            3 + 0.02 / 0.98,
            ProfitCalculator.expectedItemsPerHarvest(HarvestYield(min = 3, max = 3, extraChance = 0.02)),
            1e-12,
        )
    }

    @Test
    fun testTheYieldFormulaMatchesTheWikiSentences() {
        // Crops (rev 193979) § Potato: "Yields at least 1 Potato … on average, 0.25 extra" (chance 20%).
        assertEquals(1.25, ProfitCalculator.expectedItemsPerHarvest(FarmCalcBundled.crop("Potato").harvestYield), 1e-12)
        // Crops (rev 193979) § Cranberries: "Yields 2 berries … with a 10% chance for more": 2 + 0.1/0.9.
        assertEquals(
            2 + 0.1 / 0.9,
            ProfitCalculator.expectedItemsPerHarvest(FarmCalcBundled.crop("Cranberries").harvestYield),
            1e-12,
        )
    }

    // ASV-417 (follow-ups of the ASV-416 review): rules every ported case passes either way

    @Test
    fun testAStatPriceCountsOnlyWithEnergyAndHealth() {
        // A crop not in Items falls back to its stat price, which iOS keeps only when price, energy and health all
        // exist (`StatRow.dto`): 44 of 46 bundled crops have an iridium price without energy or health.
        val stats = QualityStats(
            base = StatRow(price = 60, energy = 20, health = 9),
            silver = StatRow(price = 75, energy = null, health = 12),
            gold = StatRow(price = 90, energy = 30, health = null),
            iridium = StatRow(price = 120, energy = null, health = null),
        )
        val unlisted = crop("Unlisted", "(O)fixture-unlisted", stages = listOf(3)).copy(stats = stats)
        assertEquals(60.0, value(unlisted, CropQuality.NORMAL, Processing.RAW))
        assertNull("no energy", value(unlisted, CropQuality.SILVER, Processing.RAW))
        assertNull("no health", value(unlisted, CropQuality.GOLD, Processing.RAW))
        assertNull("price alone", value(unlisted, CropQuality.IRIDIUM, Processing.RAW))
    }

    @Test
    fun testARaiseIsIntegerArithmeticNotAFlooredDouble() {
        // 45 × 140 / 100 = 63 in integers; floor(45 × 1.4) = floor(62.99999999999999) = 62 in double precision.
        assertEquals(63, ProfitCalculator.raised(45, 40))
        val doubleRule = kotlin.math.floor(45 * 1.4).toInt()
        assertEquals("the Double rule differs here", 62, doubleRule)
        // Through Artisan (+40%) on an artisan good worth 45.
        val good = recipe("jar:good", machine = "(BC)15", itemId = BEAN_ID, output = "(O)fixture-good",
            value = MachineValue.Fixed(45), time = ProcessingTime.Days(1))
        assertEquals(63, ProfitCalculator.professionValue(45, good, artisan = true, catalog = catalog))
    }

    /** iOS `XCTUnwrap`: fails the test on null and returns the value. */
    private fun <T : Any> unwrap(value: T?): T {
        org.junit.Assert.assertNotNull(value)
        return value!!
    }
}
