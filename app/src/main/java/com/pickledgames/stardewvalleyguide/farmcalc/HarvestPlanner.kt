package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CropRow

/**
 * Where a crop is planted (iOS `FarmLocation`). Outdoors a crop dies when its seasons end; the greenhouse and Ginger
 * Island farm grow every crop all year. [raw] is persisted (ASV-418): never change it.
 */
enum class FarmLocation(val raw: String) {
    OUTDOOR("outdoor"), GREENHOUSE("greenhouse"), ISLAND("island");

    companion object {
        fun fromRaw(raw: String): FarmLocation? = entries.firstOrNull { it.raw == raw }
    }
}

/** One planting re-planted on each harvest day: iOS `replantedHarvests`' `(plantings, harvests)` tuple. */
data class ReplantedHarvests(val plantings: List<FarmDate>, val harvests: List<FarmDate>)

/**
 * Harvest dates and the last safe planting day for crops: a port of iOS `HarvestPlanner` at `034ccf35`
 * (`Packages/FarmCalc/Sources/FarmCalc/HarvestPlanner.swift`).
 *
 * A crop regrows only when [CropRow.regrowthDays] is above 0: the table may hold 0 or null for a one-shot crop (iOS
 * maps 0 to nil in `GuideData/PipelineRows.swift` `CropRow.dto`).
 */
object HarvestPlanner {
    /** The greenhouse and island never end a crop; their harvest lists stop one year after planting. */
    val YEAR_CAP_DAYS: Int = FarmDate.DAYS_PER_YEAR

    /**
     * The most plantings [replantedHarvests] makes: every planting takes at least a day and its window is at most a
     * year, so a correct window never reaches it. A guard only (iOS SVG-531).
     */
    val MAX_REPLANTINGS: Int = FarmDate.DAYS_PER_YEAR

    /**
     * Every harvest of one planting, in order: the first `growthDays` after planting, then every `regrowthDays` for a
     * regrowing crop. Outdoors the crop lives through the run of consecutive valid seasons starting with the planting
     * season and dies after its last day (empty when planted out of season); in the greenhouse or on the island it
     * never dies, and the list is capped at one year (harvests before the same date next year).
     */
    fun harvests(crop: CropRow, plantedOn: FarmDate, modifiers: GrowthModifiers, location: FarmLocation): List<FarmDate> {
        val lastDay = lastGrowingDay(crop, plantedOn, location) ?: return emptyList()
        val regrowth = regrowthDays(crop)
        var harvest = plantedOn.absoluteDay + GrowthCalculator.growthDays(crop, modifiers)
        val dates = mutableListOf<FarmDate>()
        while (harvest <= lastDay) {
            dates += FarmDate(absoluteDay = harvest)
            if (regrowth == null) break
            harvest += regrowth
        }
        return dates
    }

    /**
     * A non-regrowing crop re-planted on each harvest day, from one planting (iOS SVG-531). Every planting is bounded by
     * one fixed cutoff, computed once: the first planting's [lastGrowingDay]. A planting whose harvest would land after
     * the cutoff is not made. A regrowing crop is planted once (its [harvests]). `plantings` holds [plantedOn] even when
     * nothing is harvested.
     */
    fun replantedHarvests(
        crop: CropRow,
        plantedOn: FarmDate,
        modifiers: GrowthModifiers,
        location: FarmLocation,
    ): ReplantedHarvests {
        val plantings = mutableListOf(plantedOn)
        val harvests = harvests(crop, plantedOn, modifiers, location).toMutableList()
        val cutoff = lastGrowingDay(crop, plantedOn, location)
        if (regrowthDays(crop) != null || cutoff == null) return ReplantedHarvests(plantings, harvests)
        val growthDays = GrowthCalculator.growthDays(crop, modifiers)
        while (plantings.size < MAX_REPLANTINGS) {
            val last = harvests.lastOrNull() ?: break
            val next = last.absoluteDay + growthDays
            if (next <= last.absoluteDay || next > cutoff) break
            plantings += last
            harvests += FarmDate(absoluteDay = next)
        }
        return ReplantedHarvests(plantings, harvests)
    }

    /** The absolute day after which a planting can no longer be harvested; null when planted outdoors out of season. */
    fun lastGrowingDay(crop: CropRow, plantedOn: FarmDate, location: FarmLocation): Int? {
        val yearCap = plantedOn.absoluteDay + YEAR_CAP_DAYS - 1
        return when (location) {
            FarmLocation.GREENHOUSE, FarmLocation.ISLAND -> yearCap
            FarmLocation.OUTDOOR -> {
                val seasons = consecutiveSeasons(crop, plantedOn.season)
                when {
                    seasons <= 0 -> null
                    seasons >= Season.entries.size -> yearCap
                    else -> plantedOn.startOfSeason.absoluteDay + seasons * FarmDate.DAYS_PER_SEASON - 1
                }
            }
        }
    }

    /**
     * The latest day of [season] whose first harvest still lands within the crop's consecutive valid seasons from
     * [season] (outdoors); null when [season] is not one of the crop's seasons or no day is early enough. A crop
     * growing in every season can be planted any day (28).
     */
    fun lastSafePlantingDay(crop: CropRow, season: Season, modifiers: GrowthModifiers): Int? {
        val seasons = consecutiveSeasons(crop, season)
        if (seasons <= 0) return null
        if (seasons >= Season.entries.size) return FarmDate.DAYS_PER_SEASON
        val latest = seasons * FarmDate.DAYS_PER_SEASON - GrowthCalculator.growthDays(crop, modifiers)
        if (latest < 1) return null
        return minOf(latest, FarmDate.DAYS_PER_SEASON)
    }

    /** How many valid seasons in a row, starting with [season] (0 when [season] is not one; 4 for all). */
    fun consecutiveSeasons(crop: CropRow, season: Season): Int {
        val all = Season.entries
        // iOS `GDSeason(rawValue:)`: an unknown season string is no season (not `Season.fromRaw`'s spring fallback).
        val valid = crop.seasons.mapNotNull { raw -> all.firstOrNull { it.raw == raw } }.toSet()
        var count = 0
        while (count < all.size && all[(season.ordinal + count) % all.size] in valid) count += 1
        return count
    }

    /** Days between harvests, or null for a crop that does not regrow (`regrowthDays` 0 or null). */
    private fun regrowthDays(crop: CropRow): Int? = crop.regrowthDays?.takeIf { it > 0 }
}
