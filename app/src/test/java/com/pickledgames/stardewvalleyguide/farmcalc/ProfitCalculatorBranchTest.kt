package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.HarvestYield
import com.pickledgames.stardewvalleyguide.skills.ModifierGroup
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The branches iOS SVG-227 extracted from `unitValue` (output quality, Tiller) and the zero / infinity guards: iOS
 * `ProfitCalculatorBranchTests` at `034ccf35` (in `ProfitCalculatorTests.swift`), case by case with the same values.
 */
class ProfitCalculatorBranchTest {

    private companion object {
        const val PLUM_ID = "(O)fixture-plum"
        const val SPROUT_ID = "(O)fixture-sprout"

        fun crop(name: String, itemId: String, phases: List<Int> = listOf(2, 2)): CropRow =
            MachineFixture.crop(name, itemId, stages = phases, seedPrice = 10)

        /**
         * Plum (Fruit, base 100): its keg recipe keeps the input's quality (× 2); its jar recipe always makes a gold
         * output (fixed 190). Sprout: a "Seed", which Tiller does not raise.
         */
        val catalog = FarmCalcCatalog(
            items = listOf(
                MachineFixture.item(PLUM_ID, "Fruit", 100),
                MachineFixture.item(SPROUT_ID, "Seed", 30),
            ),
            machineRecipes = listOf(
                MachineRecipeRow(
                    id = "keg:plum", machineItemId = "(BC)12",
                    input = MachineRecipeInput(itemId = PLUM_ID, category = null, quantity = 1),
                    fuel = null,
                    output = MachineRecipeOutput(itemId = "(O)fixture-smoked", isFlavoredByInput = true, quantity = 1),
                    processingTime = ProcessingTime.Minutes(50), value = MachineValue.Formula(2.0, 0),
                    isArtisanGood = true, qualityRule = QualityRule.KEEPS_INPUT, outputQuality = null,
                    qualitySteps = emptyList(),
                ),
                MachineRecipeRow(
                    id = "jar:plum", machineItemId = "(BC)15",
                    input = MachineRecipeInput(itemId = PLUM_ID, category = null, quantity = 1),
                    fuel = null,
                    output = MachineRecipeOutput(itemId = "(O)fixture-gold", isFlavoredByInput = false, quantity = 1),
                    processingTime = ProcessingTime.Minutes(180), value = MachineValue.Fixed(190),
                    isArtisanGood = true, qualityRule = QualityRule.NORMAL, outputQuality = MachineQuality.GOLD,
                    qualitySteps = emptyList(),
                ),
            ),
            professionModifiers = listOf(MachineFixture.profession(ModifierProfession.TILLER, 10, ModifierGroup.CROPS)),
            growthModifierRows = emptyList(),
        )
    }

    private fun value(crop: CropRow, quality: CropQuality, processing: Processing, tiller: Boolean = false): Double? =
        ProfitCalculator.unitValue(crop, quality, processing, artisan = false, tiller = tiller, catalog = catalog)

    @Test
    fun testAKeepsInputOutputTakesTheInputsQualityMultiplier() {
        val plum = crop("Plum", PLUM_ID)
        assertEquals("2 × 100", 200.0, value(plum, CropQuality.NORMAL, Processing.KEG))
        assertEquals("200 × 1.25", 250.0, value(plum, CropQuality.SILVER, Processing.KEG))
        assertEquals("200 × 1.5", 300.0, value(plum, CropQuality.GOLD, Processing.KEG))
        assertEquals("200 × 2", 400.0, value(plum, CropQuality.IRIDIUM, Processing.KEG))
    }

    @Test
    fun testAFixedOutputQualityIgnoresTheInputsQuality() {
        val plum = crop("Plum", PLUM_ID)
        assertEquals("190 × 1.5 (gold)", 285.0, value(plum, CropQuality.NORMAL, Processing.JAR))
        assertEquals(285.0, value(plum, CropQuality.IRIDIUM, Processing.JAR))
    }

    @Test
    fun testTillerLeavesItemsOutsideVegetablesFruitAndFlowersAlone() {
        val sprout = crop("Sprout", SPROUT_ID)
        assertEquals(30.0, value(sprout, CropQuality.NORMAL, Processing.RAW, tiller = true))
        assertEquals(value(sprout, CropQuality.GOLD, Processing.RAW), value(sprout, CropQuality.GOLD, Processing.RAW, tiller = true))
        val item = checkNotNull(catalog.items[SPROUT_ID])
        assertEquals(30, ProfitCalculator.rawValue(item, CropQuality.NORMAL, tiller = true, catalog = catalog))
        // The fruit beside it is raised: 100 × 1.1.
        assertEquals(110.0, value(crop("Plum", PLUM_ID), CropQuality.NORMAL, Processing.RAW, tiller = true))
    }

    @Test
    fun testAHarvestOnThePlantingDayHasNoPerDayFigure() {
        // No growing phases: growthDays 0, so the only harvest is on the planting day (0-day window).
        val instant = crop("Instant", PLUM_ID, phases = listOf(0))
        val spring1 = FarmDate(day = 1, season = Season.SPRING)
        assertEquals(
            spring1,
            HarvestPlanner.harvests(instant, spring1, GrowthModifiers.NONE, FarmLocation.OUTDOOR).firstOrNull(),
        )
        assertNull(
            ProfitCalculator.perDay(
                crop = instant, plantedOn = spring1, modifiers = GrowthModifiers.NONE, quality = CropQuality.NORMAL,
                processing = Processing.RAW, artisan = false, tiller = false, catalog = catalog,
            ),
        )
    }

    @Test
    fun testAnExtraChanceOfOneOrMoreOrNaNStaysFinite() {
        val cap = ProfitCalculator.MAX_EXTRA_CHANCE
        for (chance in listOf(1.0, 1.5, Double.POSITIVE_INFINITY)) {
            val items = ProfitCalculator.expectedItemsPerHarvest(HarvestYield(min = 1, max = 1, extraChance = chance))
            assertTrue("$chance", items.isFinite())
            assertEquals("$chance", 1 + cap / (1 - cap), items, 1e-9)
        }
        assertEquals(3.0, ProfitCalculator.expectedItemsPerHarvest(HarvestYield(min = 2, max = 4, extraChance = Double.NaN)), 0.0)
        assertEquals(3.0, ProfitCalculator.expectedItemsPerHarvest(HarvestYield(min = 2, max = 4, extraChance = -0.5)), 0.0)
    }
}
