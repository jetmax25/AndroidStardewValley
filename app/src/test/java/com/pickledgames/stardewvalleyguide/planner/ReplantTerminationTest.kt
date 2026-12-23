package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthCalculator
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthModifiers
import com.pickledgames.stardewvalleyguide.farmcalc.HarvestPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-614: iOS `ReplantTerminationTests.swift` at `034ccf35` (SVG-531): re-planting ends. The `timeout` is only the
 * guard against a loop that never ends.
 */
class ReplantTerminationTest {
    private val planner = CropPlanner(FarmCalcBundled.crops, FarmCalcBundled.catalog)

    @Test(timeout = 60_000)
    fun fiberReplantedAfterEachHarvestEndsWithinItsWindow() {
        val fiber = FarmCalcBundled.crop("Fiber")
        assertEquals("(O)771", fiber.itemId)
        assertEquals(0, fiber.regrowthDays ?: 0)
        assertEquals(7, GrowthCalculator.growthDays(fiber, GrowthModifiers.NONE))
        assertEquals(4, HarvestPlanner.consecutiveSeasons(fiber, Season.SPRING))

        val plan = SeasonPlan(Season.SPRING, 1, listOf(PlantingLine(fiber.itemId, 1, 1, replant = true)))
        val line = planner.evaluate(plan).lines.single()

        val expected = listOf(8, 15, 22).map { FarmDate(it, Season.SPRING) } +
            listOf(Season.SUMMER, Season.FALL, Season.WINTER).flatMap { season ->
                listOf(1, 8, 15, 22).map { FarmDate(it, season) }
            }
        assertEquals(15, expected.size)
        assertEquals(expected, line.harvests)
        assertEquals(
            "re-planted on each harvest day but the last",
            listOf(FarmDate(1, Season.SPRING)) + expected.dropLast(1), line.plantings,
        )
        assertTrue(line.harvests.all { it.year == 1 })
    }

    @Test(timeout = 60_000)
    fun everyCropAndReplantOptionEnds() {
        val crops = FarmCalcBundled.crops
        assertEquals(46, crops.size)
        val hyper = FarmCalcBundled.fertilizer("Hyper Speed-Gro")!!.id
        var results = 0
        for (crop in crops) {
            for (season in Season.entries) {
                for (replant in listOf(false, true)) {
                    for (fertilizer in listOf(null, hyper)) {
                        val lines = listOf(1, 15, 28).map { PlantingLine(crop.itemId, 1, it, fertilizer, replant) }
                        val result = planner.evaluate(
                            SeasonPlan(season, 1, lines), PlanOptions(agriculturist = fertilizer != null),
                        )
                        results += 1
                        for (line in result.lines) check(crop.itemId, season, line)
                    }
                }
            }
        }
        assertEquals(crops.size * 4 * 2 * 2, results)
    }

    private fun check(cropId: String, season: Season, line: PlantingLineResult) {
        val name = "$cropId $season day ${line.line.plantDay} replant ${line.line.replant}"
        assertTrue(name, line.plantings.size <= HarvestPlanner.MAX_REPLANTINGS)
        assertEquals(name, line.harvests.sorted(), line.harvests)
        assertEquals(name, line.harvests.size, line.harvests.toSet().size)
        val first = line.plantings.firstOrNull() ?: return
        val crop = planner.crop(line.line.cropItemId) ?: return
        val window = HarvestPlanner.lastGrowingDay(crop, first, FarmLocation.OUTDOOR) ?: return
        assertTrue(name, line.harvests.all { it.absoluteDay <= window })
        if (line.line.replant && (crop.regrowthDays ?: 0) <= 0 && line.harvests.isNotEmpty()) {
            assertEquals(name, line.harvests.size, line.plantings.size)
        }
    }
}
