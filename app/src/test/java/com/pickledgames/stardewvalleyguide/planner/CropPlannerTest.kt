package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthCalculator
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthModifiers
import com.pickledgames.stardewvalleyguide.farmcalc.Processing
import com.pickledgames.stardewvalleyguide.farmcalc.ProfitCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-614: iOS `CropPlannerTests.swift` at `034ccf35`, the 13 cases with the same numbers, over the bundled tables.
 * The wiki and calendar citations are iOS's.
 */
class CropPlannerTest {
    private val planner = CropPlanner(FarmCalcBundled.crops, FarmCalcBundled.catalog)

    private fun id(name: String): String = FarmCalcBundled.crop(name).itemId

    private fun spring(day: Int) = FarmDate(day, Season.SPRING, 1)

    private fun speedGroId(): String = FarmCalcBundled.fertilizer("Speed-Gro")!!.id

    private fun springPlan(vararg lines: PlantingLine) = SeasonPlan(Season.SPRING, 1, lines.toList())

    @Test
    fun tenParsnipsOnSpring1HarvestOnceAndProfitTenTimesSellMinusSeed() {
        val parsnip = FarmCalcBundled.crop("Parsnip")
        assertEquals(
            35.0,
            ProfitCalculator.unitValue(
                parsnip, CropQuality.NORMAL, Processing.RAW, artisan = false, tiller = false, catalog = planner.catalog,
            )!!,
            0.0,
        )
        assertEquals(20, ProfitCalculator.seedCost(parsnip))
        assertEquals(1.0, ProfitCalculator.expectedItemsPerHarvest(parsnip.harvestYield), 0.0)

        val result = planner.evaluate(springPlan(PlantingLine(id("Parsnip"), 10, 1)))
        val line = result.lines.single()
        assertEquals(listOf(spring(5)), line.harvests)
        assertEquals(listOf(spring(1)), line.plantings)
        assertNull(line.flag)
        assertEquals(200, line.seedCost)
        assertEquals(350.0, line.revenue, 0.0)
        assertEquals(150.0, line.profit, 0.0)
        assertEquals(150.0, result.totalProfit, 0.0)
    }

    @Test
    fun replantedParsnipsHarvestEveryFourDaysUntilTheSeasonEnds() {
        val result = planner.evaluate(springPlan(PlantingLine(id("Parsnip"), 10, 1, replant = true))).lines[0]
        assertEquals(listOf(5, 9, 13, 17, 21, 25).map(::spring), result.harvests)
        assertEquals(listOf(1, 5, 9, 13, 17, 21).map(::spring), result.plantings)
        assertEquals("seeds are bought for every planting", 6 * 10 * 20, result.seedCost)
        assertEquals(6.0 * (10 * (35 - 20)), result.profit, 0.0)
    }

    @Test
    fun strawberryRegrowsIntoMoreHarvestsThanASingleHarvestCropOfTheSameGrowthDays() {
        val strawberry = FarmCalcBundled.crop("Strawberry")
        val rice = FarmCalcBundled.crop("Unmilled Rice")
        assertEquals(
            GrowthCalculator.growthDays(strawberry, GrowthModifiers.NONE),
            GrowthCalculator.growthDays(rice, GrowthModifiers.NONE),
        )
        val result = planner.evaluate(
            springPlan(PlantingLine(strawberry.itemId, 1, 1), PlantingLine(rice.itemId, 1, 1)),
        )
        assertEquals(listOf(9, 13, 17, 21, 25).map(::spring), result.lines[0].harvests)
        assertEquals(listOf(spring(9)), result.lines[1].harvests)
        assertTrue(result.lines[0].harvestCount > result.lines[1].harvestCount)
        assertEquals("a regrowing crop is planted once", 1, result.lines[0].plantings.size)
    }

    @Test
    fun replantIsIgnoredForARegrowingCrop() {
        val result = planner.evaluate(springPlan(PlantingLine(id("Strawberry"), 2, 1, replant = true))).lines[0]
        assertEquals(listOf(spring(1)), result.plantings)
        assertEquals(5, result.harvestCount)
        assertEquals(200, result.seedCost)
    }

    @Test
    fun aParsnipPlantedAfterItsLastSafeDayHasNoHarvestsAndIsFlagged() {
        val parsnip = id("Parsnip")
        assertEquals(24, planner.lastSafePlantingDay(parsnip, Season.SPRING))
        val plan = springPlan(PlantingLine(parsnip, 10, 25), PlantingLine(parsnip, 10, 24))
        val result = planner.evaluate(plan)
        assertEquals(0, result.lines[0].harvestCount)
        assertEquals(PlantingLineFlag.AFTER_LAST_SAFE_DAY, result.lines[0].flag)
        assertEquals(24, result.lines[0].lastSafeDay)
        assertEquals(0, result.lines[0].seedCost)
        assertEquals(0.0, result.lines[0].profit, 0.0)
        assertEquals(listOf(spring(28)), result.lines[1].harvests)
        assertNull(result.lines[1].flag)
        assertEquals("a flagged line commits nothing", listOf(spring(24)), planner.drafts(plan).map { it.plantedOn })
    }

    @Test
    fun aCropOutOfItsSeasonIsFlagged() {
        val line = planner.evaluate(SeasonPlan(Season.SUMMER, lines = listOf(PlantingLine(id("Parsnip"), 1, 1)))).lines[0]
        assertEquals(PlantingLineFlag.OUT_OF_SEASON, line.flag)
        assertEquals(0, line.harvestCount)
    }

    @Test
    fun anUnknownCropAndAnInvalidLineAreFlagged() {
        val parsnip = id("Parsnip")
        val plan = springPlan(PlantingLine("(O)nope", 1, 1), PlantingLine(parsnip, 1, 29), PlantingLine(parsnip, 0, 1))
        assertEquals(
            listOf(PlantingLineFlag.UNKNOWN_CROP, PlantingLineFlag.INVALID_LINE, PlantingLineFlag.INVALID_LINE),
            planner.evaluate(plan).lines.map { it.flag },
        )
    }

    @Test
    fun theQualityToggleSellsAtTheQualityPrice() {
        val plan = springPlan(PlantingLine(id("Parsnip"), 10, 1))
        val revenues = CropQuality.entries.map { planner.evaluate(plan, PlanOptions(quality = it)).totalRevenue }
        assertEquals(listOf(350.0, 430.0, 520.0, 700.0), revenues)
    }

    @Test
    fun tillerRaisesTheRawPrice() {
        val plan = springPlan(PlantingLine(id("Parsnip"), 1, 1))
        assertEquals(38.0, planner.evaluate(plan, PlanOptions(tiller = true)).totalRevenue, 0.0)
    }

    @Test
    fun fertilizerAndAgriculturistUseFarmCalcsGrowthDays() {
        val parsnip = id("Parsnip")
        val plan = springPlan(PlantingLine(parsnip, 1, 1, speedGroId()))
        assertEquals(listOf(spring(4)), planner.evaluate(plan).lines[0].harvests)
        val plain = springPlan(PlantingLine(parsnip, 1, 1))
        assertEquals(listOf(spring(4)), planner.evaluate(plain, PlanOptions(agriculturist = true)).lines[0].harvests)
        assertEquals(25, planner.lastSafePlantingDay(parsnip, Season.SPRING, speedGroId()))
    }

    @Test
    fun aMultiSeasonCropKeepsHarvestingUntilItsLastSeasonEnds() {
        val plan = SeasonPlan(Season.SUMMER, lines = listOf(PlantingLine(id("Corn"), 1, 1)))
        val harvests = planner.evaluate(plan).lines[0].harvests
        assertEquals(FarmDate(15, Season.SUMMER), harvests.first())
        assertEquals(FarmDate(27, Season.FALL), harvests.last())
        assertEquals(11, harvests.size)
    }

    @Test
    fun totalsSumTheLines() {
        val parsnip = id("Parsnip")
        val result = planner.evaluate(springPlan(PlantingLine(parsnip, 10, 1), PlantingLine(parsnip, 5, 3)))
        assertEquals(300, result.totalSeedCost)
        assertEquals(525.0, result.totalRevenue, 0.0)
        assertEquals(225.0, result.totalProfit, 0.0)
    }

    @Test
    fun draftsCarryOnePlantingPerPlantingDayWithTheLinesCount() {
        val plan = SeasonPlan(
            Season.SPRING, 2,
            listOf(
                PlantingLine(id("Parsnip"), 10, 1, replant = true),
                PlantingLine(id("Strawberry"), 3, 2, speedGroId()),
            ),
        )
        val drafts = planner.drafts(plan)
        assertEquals(7, drafts.size)
        assertEquals(listOf(1, 5, 9, 13, 17, 21).map { FarmDate(it, Season.SPRING, 2) }, drafts.take(6).map { it.plantedOn })
        assertTrue(drafts.take(6).all { it.cropItemId == "(O)24" && it.quantity == 10 && it.fertilizerId == null })
        assertEquals(PlantingDraft("(O)400", FarmDate(2, Season.SPRING, 2), speedGroId(), false, 3), drafts.last())
        assertTrue(planner.drafts(plan, PlanOptions(agriculturist = true)).all { it.agriculturist })
    }
}
