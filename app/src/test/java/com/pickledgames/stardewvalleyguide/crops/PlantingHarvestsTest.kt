package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-418: [PlantingHarvests.isReady], the "Crops ready" rule: iOS `PlantingHarvestsTests` at `034ccf35`. iOS's fixture
 * crops are Quickleaf (4 days, one-shot) and Green Bean (10 days, regrows every 3); the bundled Parsnip grows in the
 * same 4 days (1+1+1+1) and the bundled Green Bean is the same crop. No fertilizer, outdoors, so both end with Spring 28.
 */
class PlantingHarvestsTest {

    private fun planting(
            crop: CropRow,
            on: FarmDate,
            season: String = on.season.raw,
            fertilizerId: String? = null,
            location: String = FarmLocation.OUTDOOR.raw,
    ) = Planting(
            id = Planting.newId(),
            cropItemId = crop.itemId,
            plantedOn = Planting.PlantedOn(on.day, season, on.year),
            modifiers = Planting.Modifiers(fertilizerId, agriculturist = false, paddyNearWater = false),
            location = location,
            quantity = null,
    )

    private fun spring(day: Int) = FarmDate(day = day, season = Season.SPRING, year = 1)

    private fun schedule(planting: Planting, crop: CropRow) = PlantingHarvests.of(crop, planting, FarmCalcBundled.catalog)

    @Test
    fun testAOneShotIsReadyFromItsHarvestDayUntilMarkedHarvestedOrItsSeasonEnds() {
        val crop = FarmCalcBundled.crop("Parsnip")
        val schedule = requireNotNull(schedule(planting(crop, spring(1)), crop))
        assertEquals(spring(5), schedule.first)
        assertFalse(schedule.isReady(spring(4), isHarvested = false))
        assertTrue(schedule.isReady(spring(5), isHarvested = false))
        assertTrue("left in the field: still ready", schedule.isReady(spring(6), isHarvested = false))
        assertFalse("marked Harvested: never", schedule.isReady(spring(6), isHarvested = true))
        assertFalse("season over", schedule.isReady(FarmDate(day = 1, season = Season.SUMMER), isHarvested = false))
    }

    @Test
    fun testARegrowingCropIsReadyOnEachHarvestDayOnly() {
        val crop = FarmCalcBundled.crop("Green Bean")
        val schedule = requireNotNull(schedule(planting(crop, spring(1)), crop))
        assertEquals(listOf(spring(11), spring(14), spring(17)), schedule.dates.take(3))
        assertTrue(schedule.isReady(spring(11), isHarvested = false))
        assertFalse("between regrows", schedule.isReady(spring(12), isHarvested = false))
        assertTrue("its next harvest date", schedule.isReady(spring(14), isHarvested = false))
        assertTrue("a regrowing crop has no Harvested box", schedule.isReady(spring(14), isHarvested = true))
    }

    @Test
    fun theStoredFertilizerIdPicksTheCatalogsRow() {
        // Cauliflower, 12 days; Speed-Gro ((O)465, 10%) makes it 10: ready on Spring 11 (iOS `testReadyTodayArrivesWithTheFarmsDate`).
        val crop = FarmCalcBundled.crop("Cauliflower")
        assertEquals(spring(13), schedule(planting(crop, spring(1)), crop)!!.first)
        assertEquals(spring(11), schedule(planting(crop, spring(1), fertilizerId = "(O)465"), crop)!!.first)
        assertEquals("an id with no row is no fertilizer", spring(13),
                schedule(planting(crop, spring(1), fertilizerId = "(O)0"), crop)!!.first)
    }

    @Test
    fun theGreenhouseOutlivesTheSeason() {
        val crop = FarmCalcBundled.crop("Parsnip")
        val greenhouse = schedule(planting(crop, spring(1), location = FarmLocation.GREENHOUSE.raw), crop)!!
        assertTrue(greenhouse.isReady(FarmDate(day = 1, season = Season.SUMMER), isHarvested = false))
        val unknown = schedule(planting(crop, spring(1), location = "moon"), crop)!!
        assertFalse("an unknown place reads as outdoors", unknown.isReady(FarmDate(day = 1, season = Season.SUMMER), false))
    }

    @Test
    fun anUnreadableDateOrNoHarvestGivesNoSchedule() {
        val crop = FarmCalcBundled.crop("Parsnip")
        // An unknown season is no season (never `Season.fromRaw`'s spring fallback).
        assertNull(schedule(planting(crop, spring(1), season = "Spring"), crop))
        assertNull(schedule(planting(crop, spring(1), season = "monsoon"), crop))
        assertNull(Planting.PlantedOn(29, "spring", 1).date)
        assertNull(Planting.PlantedOn(1, "spring", 0).date)
        assertNull("out of season outdoors", schedule(planting(crop, FarmDate(1, Season.SUMMER)), crop))
        assertNull("too late to harvest", schedule(planting(crop, spring(26)), crop))
    }
}
