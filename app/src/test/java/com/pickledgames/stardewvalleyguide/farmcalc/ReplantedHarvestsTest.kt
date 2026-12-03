package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.crop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * iOS `ReplantedHarvestsTests` at `034ccf35` (SVG-531): [HarvestPlanner.replantedHarvests] bounds every re-planting by
 * one cutoff fixed by the first planting. Each call runs under a time bound, so a regression fails instead of hanging
 * the runner.
 */
class ReplantedHarvestsTest {

    /**
     * Decompiled 1.6 `Data/Crops.json`, seed `885` (Fiber): all four seasons, `DaysInPhase` [1, 2, 2, 2] (7 days),
     * `RegrowDays` -1. Planted Spring 1, the window is the year (absolute days 0…111): harvests on days 7, 14, … 105
     * (15), re-planted on each but the last.
     */
    @Test
    fun testFiberReplantingStopsAtTheEndOfItsOneYearWindow() {
        val fiber = crop("Fiber")
        val start = FarmDate(day = 1, season = Season.SPRING)
        assertEquals(111, HarvestPlanner.lastGrowingDay(fiber, start, FarmLocation.OUTDOOR))
        val result = within(5, "Fiber re-plant") {
            HarvestPlanner.replantedHarvests(fiber, start, GrowthModifiers.NONE, FarmLocation.OUTDOOR)
        }
        assertEquals((7..105 step 7).toList(), result.harvests.map { it.absoluteDay })
        assertEquals(FarmDate(day = 22, season = Season.WINTER), result.harvests.last())
        assertEquals((0..98 step 7).toList(), result.plantings.map { it.absoluteDay })
    }

    /**
     * Wheat (wiki "Wheat"; decompiled 1.6 `Data/Crops.json`, seed `483`): Summer and Fall, 4 days, no regrowth.
     * Planted Summer 1, harvests every 4 days until the last that fits by Fall 28: Summer 5 … Fall 25 (13 harvests).
     */
    @Test
    fun testWheatReplantedFromSummerRunsThroughFall() {
        val wheat = crop("Wheat")
        val start = FarmDate(day = 1, season = Season.SUMMER)
        val result = within(5, "Wheat re-plant") {
            HarvestPlanner.replantedHarvests(wheat, start, GrowthModifiers.NONE, FarmLocation.OUTDOOR)
        }
        assertEquals(13, result.harvests.size)
        assertEquals(FarmDate(day = 5, season = Season.SUMMER), result.harvests.first())
        assertEquals(FarmDate(day = 25, season = Season.FALL), result.harvests.last())
        assertEquals(13, result.plantings.size)
    }

    /** A regrowing crop is planted once: its regrowth harvests, unchanged. § Strawberry, Base: 9, 13, 17, 21, 25. */
    @Test
    fun testARegrowingCropIsPlantedOnce() {
        val start = FarmDate(day = 1, season = Season.SPRING)
        val strawberry = crop("Strawberry")
        val result = within(5, "Strawberry") {
            HarvestPlanner.replantedHarvests(strawberry, start, GrowthModifiers.NONE, FarmLocation.OUTDOOR)
        }
        assertEquals(listOf(start), result.plantings)
        assertEquals(listOf(9, 13, 17, 21, 25), result.harvests.map { it.day })
    }

    /** Every bundled crop, every season, every location: re-planting ends, inside the first planting's window. */
    @Test
    fun testEveryCropEveryLocationEnds() {
        val crops = FarmCalcBundled.crops
        assertFalse(crops.isEmpty())
        val fastest = FarmCalcBundled.hyperAgriculturist
        val results = within(30, "re-plant sweep") {
            crops.flatMap { crop ->
                Season.entries.flatMap { season ->
                    FarmLocation.entries.flatMap { location ->
                        listOf(GrowthModifiers.NONE, fastest).map { modifiers ->
                            val start = FarmDate(day = 1, season = season)
                            Triple(crop, start, location) to
                                HarvestPlanner.replantedHarvests(crop, start, modifiers, location)
                        }
                    }
                }
            }
        }
        for ((key, result) in results) {
            val (crop, start, location) = key
            val name = "${crop.name} $start $location"
            assertTrue(name, result.plantings.size <= HarvestPlanner.MAX_REPLANTINGS)
            HarvestPlanner.lastGrowingDay(crop, start, location)?.let { window ->
                assertTrue(name, result.harvests.all { it.absoluteDay <= window })
            }
        }
    }

    /**
     * Runs [work] on another thread and waits at most [seconds]; fails when it does not finish, so a loop that never
     * ends fails the test rather than hanging the runner (iOS `within`).
     */
    private fun <T> within(seconds: Long, what: String, work: () -> T): T {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val future = executor.submit<T> { work() }
            return try {
                future.get(seconds, TimeUnit.SECONDS)
            } catch (e: TimeoutException) {
                future.cancel(true)
                fail("$what did not finish within $seconds s")
                throw e
            }
        } finally {
            executor.shutdownNow()
        }
    }
}
