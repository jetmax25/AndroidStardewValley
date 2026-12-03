package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.crop
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.hyperAgriculturist
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.none
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled.speedGro
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierKind
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Harvest dates and the last safe planting day: iOS `HarvestPlannerTests` at `034ccf35`, case by case, plus
 * [aZeroRegrowthIsOneShot].
 *
 * Harvest-day goldens: stardewvalleywiki.com **Crop Growth Calendars**, revision **189875**, the crop's "Base" table
 * (planting on day 1; every harvest sprite's day), and for Corn and Coffee Bean the "Season 2 Base" table that
 * continues it.
 */
class HarvestPlannerTest {

    private fun days(dates: List<FarmDate>, season: Season): List<Int> = dates.filter { it.season == season }.map { it.day }

    private fun date(day: Int, season: Season, year: Int = 1) = FarmDate(day = day, season = season, year = year)

    @Test
    fun testARegrowingSingleSeasonCropStopsAtTheEndOfItsSeason() {
        // § Strawberry, Base: harvests on 9, 13, 17, 21, 25.
        val harvests = HarvestPlanner.harvests(crop("Strawberry"), date(1, Season.SPRING), none, FarmLocation.OUTDOOR)
        assertEquals(listOf(9, 13, 17, 21, 25), harvests.map { it.day })
        assertTrue("none after spring 28", harvests.all { it.season == Season.SPRING && it.year == 1 })
    }

    @Test
    fun testAHarvestOnDay28IsKept() {
        // § Strawberry, 10%*: 8, 12, 16, 20, 24, 28.
        val harvests = HarvestPlanner.harvests(crop("Strawberry"), date(1, Season.SPRING), speedGro, FarmLocation.OUTDOOR)
        assertEquals(listOf(8, 12, 16, 20, 24, 28), harvests.map { it.day })
    }

    @Test
    fun testBlueberryInSummer() {
        // § Blueberry, Base: 14, 18, 22, 26.
        val harvests = HarvestPlanner.harvests(crop("Blueberry"), date(1, Season.SUMMER), none, FarmLocation.OUTDOOR)
        assertEquals(listOf(14, 18, 22, 26).map { date(it, Season.SUMMER) }, harvests)
    }

    @Test
    fun testATwoSeasonCropContinuesIntoItsSecondSeason() {
        // § Corn: Base 15, 19, 23, 27; Season 2 Base (if planted on Summer 1) 3, 7, 11, 15, 19, 23, 27.
        val harvests = HarvestPlanner.harvests(crop("Corn"), date(1, Season.SUMMER), none, FarmLocation.OUTDOOR)
        assertEquals(listOf(15, 19, 23, 27), days(harvests, Season.SUMMER))
        assertEquals(listOf(3, 7, 11, 15, 19, 23, 27), days(harvests, Season.FALL))
        assertEquals("nothing in winter", 11, harvests.size)
    }

    @Test
    fun testCoffeeBeanCarriesFromSpringIntoSummer() {
        // § Coffee Bean: Base 11, 13, …, 27; Season 2 Base (if planted on Spring 1) 1, 3, …, 27.
        val harvests = HarvestPlanner.harvests(crop("Coffee Bean"), date(1, Season.SPRING), none, FarmLocation.OUTDOOR)
        assertEquals((11..27 step 2).toList(), days(harvests, Season.SPRING))
        assertEquals((1..27 step 2).toList(), days(harvests, Season.SUMMER))
    }

    @Test
    fun testAGreenhouseCropContinuesPastTheSeasonEndForOneYear() {
        val plantedOn = date(1, Season.SPRING)
        val harvests = HarvestPlanner.harvests(crop("Strawberry"), plantedOn, none, FarmLocation.GREENHOUSE)
        assertEquals(listOf(9, 13, 17, 21, 25, 1), harvests.take(6).map { it.day })
        assertEquals(date(1, Season.SUMMER), harvests[5])
        // Every 4 days from spring 9 (day 8 of the year) while before spring 1 of year 2 (day 112).
        assertEquals(26, harvests.size)
        assertEquals(date(25, Season.WINTER), harvests.last())
        assertTrue(harvests.all { plantedOn.daysUntil(it) < FarmDate.DAYS_PER_YEAR })
        assertEquals(harvests, HarvestPlanner.harvests(crop("Strawberry"), plantedOn, none, FarmLocation.ISLAND))
    }

    @Test
    fun testAGreenhouseCropGrowsOutOfSeason() {
        val harvests = HarvestPlanner.harvests(crop("Parsnip"), date(10, Season.WINTER), none, FarmLocation.GREENHOUSE)
        assertEquals(listOf(date(14, Season.WINTER)), harvests)
    }

    @Test
    fun testOutdoorsOutOfSeasonOrTooLateGivesNoHarvest() {
        assertEquals(
            emptyList<FarmDate>(),
            HarvestPlanner.harvests(crop("Strawberry"), date(1, Season.SUMMER), none, FarmLocation.OUTDOOR),
        )
        // Parsnip takes 4 days: planted spring 25 it is ready spring 29, which does not exist.
        assertEquals(
            emptyList<FarmDate>(),
            HarvestPlanner.harvests(crop("Parsnip"), date(25, Season.SPRING), none, FarmLocation.OUTDOOR),
        )
        assertEquals(
            listOf(date(28, Season.SPRING)),
            HarvestPlanner.harvests(crop("Parsnip"), date(24, Season.SPRING), none, FarmLocation.OUTDOOR),
        )
    }

    @Test
    fun testAnAllSeasonCropOutdoorsIsCappedAtAYear() {
        val fiber = crop("Fiber")
        assertEquals(4, HarvestPlanner.consecutiveSeasons(fiber, Season.WINTER))
        val harvests = HarvestPlanner.harvests(fiber, date(26, Season.WINTER), none, FarmLocation.OUTDOOR)
        assertEquals(listOf(date(5, Season.SPRING, year = 2)), harvests)
    }

    /** ASV-415: `regrowthDays = 0` in the table means a one-shot crop (iOS maps 0 to nil), not "regrow every 0 days". */
    @Test
    fun aZeroRegrowthIsOneShot() {
        val zero = FarmCalcBundled.fixtureCrop(seasons = listOf("spring"), stages = listOf(1, 1, 1, 1), regrowthDays = 0)
        val harvests = HarvestPlanner.harvests(zero, date(1, Season.SPRING), none, FarmLocation.OUTDOOR)
        assertEquals(listOf(date(5, Season.SPRING)), harvests)
        // The bundled table carries 0 for one-shot crops (Parsnip), and those harvest once too.
        assertEquals(0, crop("Parsnip").regrowthDays)
        assertEquals(1, HarvestPlanner.harvests(crop("Parsnip"), date(1, Season.SPRING), none, FarmLocation.GREENHOUSE).size)
    }

    // lastSafePlantingDay

    @Test
    fun testAThirteenDaySingleSeasonCropIsSafeUntilDay15() {
        // Pumpkin: fall only, 13 days (§ Pumpkin, Base 13); 15 + 13 = 28.
        val pumpkin = crop("Pumpkin")
        assertEquals(13, GrowthCalculator.growthDays(pumpkin, none))
        assertEquals(15, HarvestPlanner.lastSafePlantingDay(pumpkin, Season.FALL, none))
    }

    @Test
    fun testAModifierThatSavesDaysMakesTheLastSafeDayLater() {
        // § Pumpkin: 10%* 11 → 17; 43% 7 → 21.
        val pumpkin = crop("Pumpkin")
        assertEquals(17, HarvestPlanner.lastSafePlantingDay(pumpkin, Season.FALL, speedGro))
        assertEquals(21, HarvestPlanner.lastSafePlantingDay(pumpkin, Season.FALL, hyperAgriculturist))
    }

    @Test
    fun testAFixtureThirteenDayCrop() {
        val crop = FarmCalcBundled.fixtureCrop(seasons = listOf("spring"), stages = listOf(1, 2, 3, 4, 3))
        assertEquals(15, HarvestPlanner.lastSafePlantingDay(crop, Season.SPRING, GrowthModifiers.NONE))
        val speedGro = GrowthModifiers(
            fertilizer = GrowthModifierRow(id = "f", kind = GrowthModifierKind.FERTILIZER, name = "F", itemId = null, speedPercent = 10),
        )
        assertTrue(HarvestPlanner.lastSafePlantingDay(crop, Season.SPRING, speedGro)!! > 15)
        assertNull(HarvestPlanner.lastSafePlantingDay(crop, Season.SUMMER, GrowthModifiers.NONE))
    }

    @Test
    fun testOutOfSeasonIsNil() {
        assertNull(HarvestPlanner.lastSafePlantingDay(crop("Pumpkin"), Season.SPRING, none))
        assertNull(HarvestPlanner.lastSafePlantingDay(crop("Strawberry"), Season.WINTER, none))
    }

    @Test
    fun testMultiSeasonCropsCountTheFollowingSeasons() {
        // Corn (summer, fall; 14 days): any summer day is safe; in fall the last is 28 − 14 = 14.
        val corn = crop("Corn")
        assertEquals(28, HarvestPlanner.lastSafePlantingDay(corn, Season.SUMMER, none))
        assertEquals(14, HarvestPlanner.lastSafePlantingDay(corn, Season.FALL, none))
        // Ancient Fruit (spring–fall, 28 days): no fall day is early enough.
        assertNull(HarvestPlanner.lastSafePlantingDay(crop("Ancient Fruit"), Season.FALL, none))
        assertEquals(28, HarvestPlanner.lastSafePlantingDay(crop("Fiber"), Season.WINTER, none))
    }
}
