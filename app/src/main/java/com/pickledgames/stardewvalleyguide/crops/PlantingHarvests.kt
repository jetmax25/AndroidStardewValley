package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.HarvestPlanner
import com.pickledgames.stardewvalleyguide.guidedata.CropRow

/**
 * A planting's harvest days, from [HarvestPlanner] for the planting's own modifiers and place: iOS `PlantingHarvests`
 * at `034ccf35` (`Packages/CropsFeature/Sources/CropsFeature/PlantingHarvests.swift`). What My plantings and Today's
 * "Crops ready" read.
 *
 * @property dates every harvest day, first one first: one that counts for a one-shot crop, several for a regrowing one.
 * @property lastDay the last day the crop is alive ([HarvestPlanner.lastGrowingDay], an absolute day).
 * @property canRegrow whether the crop regrows ([CropRow.regrowthDays] above 0).
 */
data class PlantingHarvests(val dates: List<FarmDate>, val lastDay: Int, val canRegrow: Boolean) {

    /** The first harvest day. */
    val first: FarmDate
        get() = dates[0]

    /**
     * Whether there is something to pick on [today]. A one-shot crop: from its harvest day until its season ends,
     * unless marked Harvested. A regrowing crop has no Harvested box: only on a harvest day.
     */
    fun isReady(today: FarmDate, isHarvested: Boolean): Boolean {
        if (today.absoluteDay > lastDay) return false
        if (!canRegrow) return !isHarvested && first <= today
        return today in dates
    }

    companion object {
        /**
         * [planting]'s harvests of [crop]; null when the stored date is unreadable or the crop gives no harvest before
         * it dies. The fertilizer is the [catalog]'s fertilizer row with the stored id (none when there is no such row).
         */
        fun of(crop: CropRow, planting: Planting, catalog: FarmCalcCatalog): PlantingHarvests? {
            val plantedOn = planting.plantedOn.date ?: return null
            val modifiers = catalog.growthModifiers(
                    fertilizer = catalog.fertilizers.firstOrNull { it.id == planting.modifiers.fertilizerId },
                    agriculturist = planting.modifiers.agriculturist,
                    paddyNearWater = planting.modifiers.paddyNearWater,
            )
            val location = planting.farmLocation
            val dates = HarvestPlanner.harvests(crop, plantedOn, modifiers, location)
            if (dates.isEmpty()) return null
            val lastDay = HarvestPlanner.lastGrowingDay(crop, plantedOn, location) ?: return null
            return PlantingHarvests(dates, lastDay, canRegrow = (crop.regrowthDays ?: 0) > 0)
        }
    }
}
