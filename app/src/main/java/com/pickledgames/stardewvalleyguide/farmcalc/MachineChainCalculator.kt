package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.guidedata.ItemRow

// ASV-417: a port of iOS `MachineChainCalculator.swift` at `034ccf35` (`Packages/FarmCalc/Sources/FarmCalc/`). What the
// machines make from an item: every recipe taking it, and depth-2 chains (Keg → Cask). The prices are
// [ProfitCalculator]'s; the numeric types are iOS's (prices `Int`, values and days `Double`).

/** One machine run inside an option: the recipe, what comes out and how long it takes (iOS `MachineStep`). */
data class MachineStep(
    val recipe: MachineRecipeRow,
    /** One output item's sell price before professions ([ProfitCalculator.outputPrice]). */
    val outputPrice: Int,
    /**
     * The output's normal-quality price: what the next machine takes as its input's base price (the Cask multiplies
     * the base, Cask rev 179542: gold Cheese 345 ages to 230 × 2, not 345 × 2).
     */
    val outputBasePrice: Int,
    val outputQuality: CropQuality,
    /** Run time in days: minutes ÷ 1600; a Cask counts the days from the input's quality to its last step. */
    val days: Double,
) {
    val machineItemId: String get() = recipe.machineItemId
    val outputItemId: String get() = recipe.output.itemId
}

/** One way to process an item: one machine, or two in a row (depth 2, e.g. Keg → Cask) (iOS `MachineOption`). */
data class MachineOption(
    /** One or two steps, in order. */
    val steps: List<MachineStep>,
    /**
     * Gold per **input unit**: the last output's price after Artisan, × each step's `output quantity ÷ input quantity`
     * (Dehydrator: 5 fruit → 1, so ÷ 5).
     */
    val value: Double,
    /** Cumulative run time in days. */
    val days: Double,
    /** The item's raw value this option is compared with (null when Items has no price for it). */
    val rawValue: Double?,
    /** `value − rawValue` (raw counts 0 when it has no price). */
    val gainOverRaw: Double,
    /** `gainOverRaw / days`; null for a zero-day run. */
    val goldPerDay: Double?,
) {
    val firstMachineItemId: String get() = steps[0].machineItemId
    val isChain: Boolean get() = steps.size > 1

    /** The recipe ids joined by " > ", stable across runs. */
    val id: String get() = steps.joinToString(" > ") { it.recipe.id }
}

/** What the machines make from an item (iOS `MachineChainCalculator`, SVG-227). */
object MachineChainCalculator {
    /** Chains stop after this many steps. */
    const val MAX_DEPTH: Int = 2

    /**
     * Every machine's recipe that takes the item (by its id or its Items category, one recipe per machine,
     * [ProfitCalculator.recipe]), in table order, each with its value per input unit, run time, gain over raw and gold
     * per day. [quality] is the input's; [artisan] raises artisan goods, [tiller] the raw baseline. Empty when Items has
     * no such item.
     */
    fun outputs(
        inputItemId: String,
        quality: CropQuality,
        artisan: Boolean,
        tiller: Boolean = false,
        catalog: FarmCalcCatalog,
    ): List<MachineOption> {
        val item = catalog.items[inputItemId] ?: return emptyList()
        val raw = ProfitCalculator.rawValue(item, quality, tiller, catalog)?.toDouble()
        return firstSteps(item, quality, catalog).map { option(listOf(it), artisan, raw, catalog) }
    }

    /**
     * The two-step chains from the item: each first step whose output another machine takes (Wine → Cask), with
     * cumulative time and value. Never deeper than [MAX_DEPTH]; a step never repeats the recipe before it.
     */
    fun chains(
        inputItemId: String,
        quality: CropQuality,
        artisan: Boolean,
        tiller: Boolean = false,
        catalog: FarmCalcCatalog,
    ): List<MachineOption> {
        val item = catalog.items[inputItemId] ?: return emptyList()
        val raw = ProfitCalculator.rawValue(item, quality, tiller, catalog)?.toDouble()
        val result = mutableListOf<MachineOption>()
        for (first in firstSteps(item, quality, catalog)) {
            for (path in extend(listOf(first), catalog)) {
                result.add(option(path, artisan, raw, catalog))
            }
        }
        return result
    }

    // Steps

    internal fun firstSteps(item: ItemRow, quality: CropQuality, catalog: FarmCalcCatalog): List<MachineStep> =
        machines(catalog).mapNotNull { machine ->
            ProfitCalculator.recipe(item.id, item.category, machine, catalog)
                ?.let { step(it, inputBasePrice = item.sellPrices.base, inputQuality = quality) }
        }

    /** Every path that adds one more step to [path], up to [MAX_DEPTH] steps in all. */
    internal fun extend(path: List<MachineStep>, catalog: FarmCalcCatalog): List<List<MachineStep>> {
        val last = path.lastOrNull() ?: return emptyList()
        if (path.size >= MAX_DEPTH) return emptyList()
        val category = catalog.items[last.outputItemId]?.category
        val paths = mutableListOf<List<MachineStep>>()
        for (machine in machines(catalog)) {
            val recipe = ProfitCalculator.recipe(last.outputItemId, category, machine, catalog) ?: continue
            if (recipe.id == last.recipe.id) continue
            // The next machine's input is the last output: its base price before professions, its quality.
            val next = step(recipe, inputBasePrice = last.outputBasePrice, inputQuality = last.outputQuality) ?: continue
            paths.add(path + next)
        }
        return paths
    }

    internal fun step(recipe: MachineRecipeRow, inputBasePrice: Int?, inputQuality: CropQuality): MachineStep? {
        val output = ProfitCalculator.outputPrice(recipe, inputBasePrice, inputQuality) ?: return null
        var days = recipe.processingTime.days
        if (recipe.qualityRule == QualityRule.AGED) {
            // Cask steps count from base quality: an input already at a step needs only the rest.
            val done = recipe.qualitySteps.lastOrNull { CropQuality.of(it.quality) <= inputQuality }?.days ?: 0
            days -= done.toDouble()
        }
        return MachineStep(
            recipe = recipe,
            outputPrice = output.price,
            outputBasePrice = output.basePrice,
            outputQuality = output.quality,
            days = days,
        )
    }

    internal fun option(
        steps: List<MachineStep>,
        artisan: Boolean,
        raw: Double?,
        catalog: FarmCalcCatalog,
    ): MachineOption {
        val last = steps[steps.size - 1]
        val price = ProfitCalculator.professionValue(last.outputPrice, last.recipe, artisan, catalog)
        var value = price.toDouble()
        for (step in steps) {
            value = value * step.recipe.output.quantity.toDouble() / step.recipe.input.quantity.toDouble()
        }
        val days = steps.fold(0.0) { sum, step -> sum + step.days }
        val gain = value - (raw ?: 0.0)
        return MachineOption(
            steps = steps,
            value = value,
            days = days,
            rawValue = raw,
            gainOverRaw = gain,
            goldPerDay = if (days > 0) gain / days else null,
        )
    }

    /** The processing machines, in the order their first recipe appears in the table. */
    internal fun machines(catalog: FarmCalcCatalog): List<String> {
        val seen = HashSet<String>()
        return catalog.machineRecipes.map { it.machineItemId }.filter { seen.add(it) }
    }
}
