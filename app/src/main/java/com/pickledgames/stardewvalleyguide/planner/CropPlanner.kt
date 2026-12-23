package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthModifiers
import com.pickledgames.stardewvalleyguide.farmcalc.HarvestPlanner
import com.pickledgames.stardewvalleyguide.farmcalc.Processing
import com.pickledgames.stardewvalleyguide.farmcalc.ProfitCalculator
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-614: a port of iOS `CropPlanner.swift` and `PlantingDraft.swift` at `034ccf35`
// (`Packages/FarmPlannerFeature/Sources/FarmPlannerFeature/`). Dates are FarmCalc's [HarvestPlanner], money its
// [ProfitCalculator]: no second growth or price model.

/** One line of a season plan: [count] of one crop planted outdoors on [plantDay] of the plan's season. */
data class PlantingLine(
    /** The crop row's item id. */
    val cropItemId: String,
    val count: Int,
    /** Day 1…28 of the plan's season. */
    val plantDay: Int,
    /** The `GrowthModifiers.json` fertilizer row id, null for none. */
    val fertilizerId: String? = null,
    /** A one-harvest crop is planted again on each harvest day while the next still comes in. Regrowing crops ignore it. */
    val replant: Boolean = false,
)

/** The plantings planned for one season. */
data class SeasonPlan(val season: Season, val year: Int = 1, val lines: List<PlantingLine> = emptyList())

/** Plan-wide settings: the quality sold at, Agriculturist (faster growth) and Tiller (higher raw prices). */
data class PlanOptions(
    val quality: CropQuality = CropQuality.NORMAL,
    val agriculturist: Boolean = false,
    val tiller: Boolean = false,
)

/** Why a line has no harvest, or no revenue ([NO_PRICE]). */
enum class PlantingLineFlag { AFTER_LAST_SAFE_DAY, OUT_OF_SEASON, INVALID_LINE, UNKNOWN_CROP, NO_PRICE }

/** One line's figures. */
data class PlantingLineResult(
    val line: PlantingLine,
    /** Each day the line is (re-)planted; empty when there is no harvest to plant for. */
    val plantings: List<FarmDate>,
    /** Every harvest day, regrowth harvests included. */
    val harvests: List<FarmDate>,
    val lastSafeDay: Int?,
    val flag: PlantingLineFlag?,
    /** Expected items per plant per harvest. */
    val itemsPerHarvest: Double,
    /** Gold per item at the plan's quality, raw; 0 without a price. */
    val unitValue: Double,
    /** Seed price × count, paid once per planting. */
    val seedCost: Int,
    /** Harvests × count × items per harvest × unit value. */
    val revenue: Double,
) {
    val harvestCount: Int get() = harvests.size
    val profit: Double get() = revenue - seedCost
}

/** A plan's lines and its season totals. */
data class SeasonPlanResult(val plan: SeasonPlan, val lines: List<PlantingLineResult>) {
    val totalSeedCost: Int get() = lines.sumOf { it.seedCost }
    val totalRevenue: Double get() = lines.sumOf { it.revenue }
    val totalProfit: Double get() = lines.sumOf { it.profit }
}

/** One planting a committed plan records ([commitDrafts]). */
data class PlantingDraft(
    val cropItemId: String,
    val plantedOn: FarmDate,
    val fertilizerId: String?,
    val agriculturist: Boolean,
    val quantity: Int,
)

/** The season planner over the crop rows and FarmCalc's tables. */
class CropPlanner(val crops: List<CropRow>, val catalog: FarmCalcCatalog) {

    fun crop(cropItemId: String): CropRow? = crops.firstOrNull { it.itemId == cropItemId }

    /** The crops a season plan offers for [season]: they grow outdoors then, and are a seasonal planting. */
    fun seasonalCrops(season: Season): List<CropRow> = crops.filter {
        it.itemId.isNotEmpty() && it.itemId !in NOT_SEASONAL_OUTDOOR_CROPS &&
            HarvestPlanner.consecutiveSeasons(it, season) > 0
    }

    /** The growth modifiers for a fertilizer row id and Agriculturist, never paddy water. */
    fun modifiers(fertilizerId: String?, agriculturist: Boolean): GrowthModifiers = catalog.growthModifiers(
        fertilizer = catalog.fertilizers.firstOrNull { it.id == fertilizerId },
        agriculturist = agriculturist,
        paddyNearWater = false,
    )

    /** The last day of [season] the crop can be planted and still harvested; null when none, or the crop is unknown. */
    fun lastSafePlantingDay(
        cropItemId: String,
        season: Season,
        fertilizerId: String? = null,
        agriculturist: Boolean = false,
    ): Int? {
        val crop = crop(cropItemId) ?: return null
        return HarvestPlanner.lastSafePlantingDay(crop, season, modifiers(fertilizerId, agriculturist))
    }

    fun evaluate(plan: SeasonPlan, options: PlanOptions = PlanOptions()): SeasonPlanResult =
        SeasonPlanResult(plan, plan.lines.map { evaluate(it, plan.season, plan.year, options) })

    fun evaluate(line: PlantingLine, season: Season, year: Int, options: PlanOptions = PlanOptions()): PlantingLineResult {
        fun empty(flag: PlantingLineFlag, lastSafeDay: Int? = null) =
            PlantingLineResult(line, emptyList(), emptyList(), lastSafeDay, flag, 0.0, 0.0, 0, 0.0)

        val crop = crop(line.cropItemId) ?: return empty(PlantingLineFlag.UNKNOWN_CROP)
        val modifiers = modifiers(line.fertilizerId, options.agriculturist)
        val lastSafeDay = HarvestPlanner.lastSafePlantingDay(crop, season, modifiers)
        if (line.plantDay !in 1..FarmDate.DAYS_PER_SEASON || line.count < 1 || year < 1) {
            return empty(PlantingLineFlag.INVALID_LINE, lastSafeDay)
        }
        if (HarvestPlanner.consecutiveSeasons(crop, season) <= 0 || line.cropItemId in NOT_SEASONAL_OUTDOOR_CROPS) {
            return empty(PlantingLineFlag.OUT_OF_SEASON, lastSafeDay)
        }
        if (lastSafeDay == null || line.plantDay > lastSafeDay) {
            return empty(PlantingLineFlag.AFTER_LAST_SAFE_DAY, lastSafeDay)
        }

        val first = FarmDate(day = line.plantDay, season = season, year = year)
        val plantings: List<FarmDate>
        val harvests: List<FarmDate>
        if (line.replant) {
            val replanted = HarvestPlanner.replantedHarvests(crop, first, modifiers, FarmLocation.OUTDOOR)
            plantings = replanted.plantings
            harvests = replanted.harvests
        } else {
            plantings = listOf(first)
            harvests = HarvestPlanner.harvests(crop, first, modifiers, FarmLocation.OUTDOOR)
        }

        val unitValue = ProfitCalculator.unitValue(
            crop, options.quality, Processing.RAW,
            artisan = false, tiller = options.tiller, catalog = catalog,
        )
        val itemsPerHarvest = ProfitCalculator.expectedItemsPerHarvest(crop.harvestYield)
        val seedCost = (ProfitCalculator.seedCost(crop) ?: 0) * line.count * plantings.size
        val revenue = (harvests.size * line.count).toDouble() * itemsPerHarvest * (unitValue ?: 0.0)
        return PlantingLineResult(
            line, plantings, harvests, lastSafeDay,
            if (unitValue == null) PlantingLineFlag.NO_PRICE else null,
            itemsPerHarvest, unitValue ?: 0.0, seedCost, revenue,
        )
    }

    /** One draft per planting of each line that has harvests, each with the line's count. */
    fun drafts(plan: SeasonPlan, options: PlanOptions = PlanOptions()): List<PlantingDraft> =
        evaluate(plan, options).lines.filter { it.harvests.isNotEmpty() }.flatMap { result ->
            result.plantings.map {
                PlantingDraft(result.line.cropItemId, it, result.line.fertilizerId, options.agriculturist, result.line.count)
            }
        }

    companion object {
        /**
         * Crop rows that are not a seasonal outdoor planting, named by item id as `Crops.json` has no flag (iOS
         * SVG-423): `(O)90` Cactus Fruit grows only indoors; `(O)815` Tea Leaves come from a bush.
         */
        val NOT_SEASONAL_OUTDOOR_CROPS: Set<String> = setOf("(O)90", "(O)815")

        /** The planner over the bundled tables and the active packs' items. */
        suspend fun load(guideData: GuideData): CropPlanner =
            CropPlanner(guideData.crops().rows, FarmCalcCatalog.load(guideData))

        /**
         * "Commit to farm" (iOS `AppShellCoordinator.commitPlan`): one outdoor planting per draft, a new id each,
         * through [PlantingsStore.add]. An edit, never a check-off.
         */
        suspend fun commitDrafts(plantings: PlantingsStore, farmId: Long, drafts: List<PlantingDraft>) {
            drafts.forEach { draft ->
                plantings.add(
                    farmId,
                    Planting(
                        id = Planting.newId(),
                        cropItemId = draft.cropItemId,
                        plantedOn = Planting.PlantedOn(draft.plantedOn),
                        modifiers = Planting.Modifiers(draft.fertilizerId, draft.agriculturist, paddyNearWater = false),
                        location = FarmLocation.OUTDOOR.raw,
                        quantity = draft.quantity,
                    ),
                )
            }
        }
    }
}
