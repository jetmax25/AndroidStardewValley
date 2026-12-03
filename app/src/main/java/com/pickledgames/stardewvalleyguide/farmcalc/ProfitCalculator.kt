package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.HarvestYield
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.guidedata.StatRow
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

// ASV-416: a port of iOS `ProfitCalculator.swift` at `034ccf35` (`Packages/FarmCalc/Sources/FarmCalc/`). The one copy
// of the price rules: Crops (sprint 6a), the machine chains (ASV-417) and Machines / Animals (sprint 6b) call it.
// Every figure is in double precision and every rounding is iOS's: `Int(x.rounded(.down))` is [floorToInt], and the
// profession raise is integer arithmetic ([ProfitCalculator.raised]).

/** What happens to a harvest before it is sold (iOS `Processing`). [raw] is iOS's raw value. */
enum class Processing(val raw: String, val machineItemId: String?) {
    /** Sold as harvested. */
    RAW("raw", null),

    /** Through a Keg (`(BC)12`): wine, juice, beer, pale ale, coffee, … */
    KEG("keg", "(BC)12"),

    /** Through a Preserves Jar (`(BC)15`): jelly, pickles. */
    JAR("jar", "(BC)15");

    companion object {
        fun fromRaw(raw: String): Processing? = entries.firstOrNull { it.raw == raw }
    }
}

/** A harvested item's quality (iOS `CropQuality`); declaration order is the comparison order. */
enum class CropQuality(val priceMultiplier: Double) {
    NORMAL(1.0), SILVER(1.25), GOLD(1.5), IRIDIUM(2.0);

    /** This quality's price in an Items row (null when the row has none). */
    fun price(prices: QualityPrices): Int? = when (this) {
        NORMAL -> prices.base
        SILVER -> prices.silver
        GOLD -> prices.gold
        IRIDIUM -> prices.iridium
    }

    companion object {
        /** The machine tables' quality. */
        fun of(quality: MachineQuality): CropQuality = when (quality) {
            MachineQuality.SILVER -> SILVER
            MachineQuality.GOLD -> GOLD
            MachineQuality.IRIDIUM -> IRIDIUM
        }
    }
}

/** One planting's figures, as [ProfitCalculator.perDay] works them out (iOS `ProfitEstimate`). */
data class ProfitEstimate(
    val harvests: List<FarmDate>,
    /** Expected items per harvest ([ProfitCalculator.expectedItemsPerHarvest]). */
    val itemsPerHarvest: Double,
    /** Gold per harvested item after processing, quality and professions (per input unit for a machine). */
    val unitValue: Double,
    val revenue: Double,
    /** Gold for the seed, paid once per planting. */
    val seedCost: Int,
    /** Days from planting to the last harvest in the window. */
    val daysInWindow: Int,
    /** `(revenue − seedCost) / daysInWindow`. */
    val perDay: Double,
)

/** One output item's sell price and quality before professions; [basePrice] is its normal-quality price. */
data class OutputPrice(val price: Int, val quality: CropQuality, val basePrice: Int)

/** Profit per day of one planting (iOS `ProfitCalculator`). */
object ProfitCalculator {
    /** Raw crops of these Items categories get Tiller (the game raises vegetables, fruit and flowers). */
    val TILLER_CATEGORIES: Set<String> = setOf("Vegetable", "Fruit", "Flower")

    /**
     * The highest extra-harvest chance [expectedItemsPerHarvest] uses (no crop comes near it; the highest in the
     * tables is 20%).
     */
    const val MAX_EXTRA_CHANCE: Double = 0.99

    /**
     * Expected items per harvest: `(min + max) / 2 + extraChance / (1 − extraChance)`. A crop without a yield row
     * gives one item. The chance is clamped to `0…`[MAX_EXTRA_CHANCE] (NaN or a negative one means none), so the
     * result is always finite.
     */
    fun expectedItemsPerHarvest(yield: HarvestYield?): Double {
        if (yield == null) return 1.0
        val p = if (yield.extraChance.isNaN()) 0.0 else min(max(yield.extraChance, 0.0), MAX_EXTRA_CHANCE)
        return (yield.min + yield.max).toDouble() / 2 + p / (1 - p)
    }

    /** The cheapest shop price for the seed, else the row's `seedPrice`; null when neither exists. */
    fun seedCost(crop: CropRow): Int? = crop.seedPrices.minOfOrNull { it.price } ?: crop.seedPrice

    /** The Keg or Preserves Jar recipe that takes [item]; null for [Processing.RAW]. */
    fun recipe(item: ItemRow, processing: Processing, catalog: FarmCalcCatalog): MachineRecipeRow? {
        val machine = processing.machineItemId ?: return null
        return recipe(item.id, item.category, machine, catalog)
    }

    /**
     * The recipe of one machine that takes an item: a recipe naming the item wins over one taking its category
     * ([accepts]); otherwise the first in catalog (id) order.
     */
    fun recipe(itemId: String, category: String?, machine: String, catalog: FarmCalcCatalog): MachineRecipeRow? {
        val recipes = catalog.machineRecipes.filter { it.machineItemId == machine && accepts(it, itemId, category) }
        return recipes.firstOrNull { it.input.itemId == itemId } ?: recipes.firstOrNull()
    }

    /**
     * Whether [recipe] takes the item: by its id, or by its Items category unless the recipe excludes it.
     * Flavour-bound inputs (Caviar: Roe from a Sturgeon) never match, since an item id carries no flavour.
     */
    fun accepts(recipe: MachineRecipeRow, itemId: String, category: String?): Boolean {
        if (recipe.input.flavorItemId != null) return false
        recipe.input.itemId?.let { return it == itemId }
        val wanted = recipe.input.category ?: return false
        if (category == null) return false
        return wanted == category && itemId !in recipe.input.excludeItemIds
    }

    /**
     * Gold per harvested item of [crop] at [quality], after [processing] and the professions; null when the crop has
     * no price or the machine takes no such input. Raw: the Items quality price (else the crop row's), plus Tiller on
     * vegetables, fruit and flowers. Machine: [outputPrice], then Artisan ([professionValue]), then per input unit
     * (`× output quantity ÷ input quantity`).
     */
    fun unitValue(
        crop: CropRow,
        quality: CropQuality,
        processing: Processing,
        artisan: Boolean,
        tiller: Boolean,
        catalog: FarmCalcCatalog,
    ): Double? {
        val item = catalog.items[crop.itemId]
        return when (processing) {
            Processing.RAW -> {
                val price = rawPrice(crop, item, quality) ?: return null
                withTiller(price, item?.category, tiller, catalog).toDouble()
            }
            Processing.KEG, Processing.JAR -> {
                if (item == null) return null
                val recipe = recipe(item, processing, catalog) ?: return null
                val base = item.sellPrices.base ?: statPrice(crop.stats.base) ?: return null
                val output = outputPrice(recipe, base, quality) ?: return null
                val value = professionValue(output.price, recipe, artisan, catalog)
                (value * recipe.output.quantity).toDouble() / recipe.input.quantity.toDouble()
            }
        }
    }

    /**
     * Gold for one [item] sold as it is, at [quality]: its Items quality price, plus Tiller when [tiller] and the item
     * is a vegetable, fruit or flower ([TILLER_CATEGORIES]); null when Items has no price.
     */
    fun rawValue(item: ItemRow, quality: CropQuality, tiller: Boolean, catalog: FarmCalcCatalog): Int? {
        val price = quality.price(item.sellPrices) ?: return null
        return withTiller(price, item.category, tiller, catalog)
    }

    /**
     * One output item's sell price and quality before professions: the recipe's value from the input's base price,
     * floored; × the input's quality multiplier when the output keeps it, or × a fixed output quality's. A Cask
     * ([QualityRule.AGED]) output reaches its last step's quality and multiplier (null when the input is already that
     * good). [inputBasePrice] may be null for a fixed-price recipe.
     */
    fun outputPrice(recipe: MachineRecipeRow, inputBasePrice: Int?, inputQuality: CropQuality): OutputPrice? {
        val base = when (val value = recipe.value) {
            is MachineValue.Fixed -> value.price
            is MachineValue.Formula -> floorToInt(value.price(inputBasePrice ?: return null))
        }
        return when (recipe.qualityRule) {
            QualityRule.KEEPS_INPUT ->
                OutputPrice(floorToInt(base.toDouble() * inputQuality.priceMultiplier), inputQuality, base)
            QualityRule.AGED -> {
                val last = recipe.qualitySteps.lastOrNull() ?: return null
                val quality = CropQuality.of(last.quality)
                if (inputQuality >= quality) return null
                OutputPrice(floorToInt(base.toDouble() * last.priceMultiplier), quality, base)
            }
            QualityRule.NORMAL -> {
                val fixed = recipe.outputQuality ?: return OutputPrice(base, CropQuality.NORMAL, base)
                OutputPrice(floorToInt(base.toDouble() * multiplier(fixed)), CropQuality.of(fixed), base)
            }
        }
    }

    /**
     * [price] raised by Artisan when [artisan], the recipe makes an artisan good and Artisan does not exclude its
     * output (Oil, Coffee); floored, as the game's sell price is.
     */
    fun professionValue(price: Int, recipe: MachineRecipeRow, artisan: Boolean, catalog: FarmCalcCatalog): Int {
        if (!artisan || !recipe.isArtisanGood) return price
        val row = catalog.profession(ModifierProfession.ARTISAN) ?: return price
        if (recipe.output.itemId in row.excludedItemIds) return price
        return raised(price, row.percent)
    }

    /**
     * `(totalRevenue − seedCost) / daysInWindow` for one planting: every harvest in its window
     * ([HarvestPlanner.harvests]) × the expected items per harvest × the unit value, less the cheapest seed price paid
     * once; the window runs from planting to the last harvest. Machine run time is not counted. Null when there is no
     * harvest, no value, or the harvest falls on the planting day (a zero-day window has no per-day figure).
     */
    fun perDay(
        crop: CropRow,
        plantedOn: FarmDate,
        modifiers: GrowthModifiers,
        location: FarmLocation = FarmLocation.OUTDOOR,
        quality: CropQuality,
        processing: Processing,
        artisan: Boolean,
        tiller: Boolean,
        catalog: FarmCalcCatalog,
    ): ProfitEstimate? {
        val harvests = HarvestPlanner.harvests(crop, plantedOn, modifiers, location)
        val last = harvests.lastOrNull() ?: return null
        val unitValue = unitValue(crop, quality, processing, artisan, tiller, catalog) ?: return null
        val itemsPerHarvest = expectedItemsPerHarvest(crop.harvestYield)
        val revenue = harvests.size.toDouble() * itemsPerHarvest * unitValue
        val seedCost = seedCost(crop) ?: 0
        val days = plantedOn.daysUntil(last)
        if (days <= 0) return null
        return ProfitEstimate(
            harvests = harvests,
            itemsPerHarvest = itemsPerHarvest,
            unitValue = unitValue,
            revenue = revenue,
            seedCost = seedCost,
            daysInWindow = days,
            perDay = (revenue - seedCost.toDouble()) / days.toDouble(),
        )
    }

    /** The Items quality price, else the crop row's stat price for that quality. */
    internal fun rawPrice(crop: CropRow, item: ItemRow?, quality: CropQuality): Int? {
        val stat = when (quality) {
            CropQuality.NORMAL -> crop.stats.base
            CropQuality.SILVER -> crop.stats.silver
            CropQuality.GOLD -> crop.stats.gold
            CropQuality.IRIDIUM -> crop.stats.iridium
        }
        return item?.let { quality.price(it.sellPrices) } ?: statPrice(stat)
    }

    internal fun withTiller(price: Int, category: String?, tiller: Boolean, catalog: FarmCalcCatalog): Int {
        if (!tiller) return price
        val row = catalog.profession(ModifierProfession.TILLER) ?: return price
        if (category == null || category !in TILLER_CATEGORIES) return price
        return raised(price, row.percent)
    }

    /** `price × (100 + percent) / 100` in integers, truncated as iOS `Int` division. */
    internal fun raised(price: Int, percent: Int): Int = price * (100 + percent) / 100

    internal fun multiplier(quality: MachineQuality): Double = CropQuality.of(quality).priceMultiplier

    /**
     * A crop stat's price as iOS reads it: iOS keeps a quality's stats only when price, energy and health all exist
     * (`PipelineRows.swift` `StatRow.dto`), so a stat missing either restore value has no price.
     */
    private fun statPrice(stat: StatRow?): Int? {
        if (stat?.energy == null || stat.health == null) return null
        return stat.price
    }

    /** iOS `Int(x.rounded(.down))`. */
    private fun floorToInt(value: Double): Int = floor(value).toInt()
}
