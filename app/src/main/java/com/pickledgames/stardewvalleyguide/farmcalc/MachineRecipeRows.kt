package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-416: the MachineRecipes table, typed through `GuideData.typedTable`. The types are iOS `GDMachineRecipe`
// (`Packages/GuideData/Sources/GuideData/GDMachines.swift` at `034ccf35`), the drop rules its `MachineRecipeRow.dto`
// (`PipelineRows.swift`) and the order `PipelineGuideDataLoader.cachedMachineRecipes` (sorted by `id`).

/** An item quality above normal, as the machine tables name it (iOS `GDMachineQuality`). */
enum class MachineQuality(val raw: String) {
    SILVER("silver"), GOLD("gold"), IRIDIUM("iridium");

    companion object {
        fun fromRaw(raw: String): MachineQuality? = entries.firstOrNull { it.raw == raw }
    }
}

/** What goes in: one item ([itemId]) or any item of an Items [category], never both (iOS `GDMachineRecipe.Input`). */
data class MachineRecipeInput(
    /** The input item; null when the recipe takes a category. */
    val itemId: String?,
    /** An Items `category` ("Fruit", "Vegetable", "Fish"); null when the recipe takes one item. */
    val category: String?,
    /** How many go in for one run. */
    val quantity: Int,
    /** Items of the category the machine refuses (Dried Fruit: Grape). */
    val excludeItemIds: List<String> = emptyList(),
    /** The item the input must be made from (Caviar: Roe made from a Sturgeon). */
    val flavorItemId: String? = null,
)

/** Something the machine uses up besides the input (Fish Smoker: 1 Coal). */
data class MachineRecipeFuel(val itemId: String, val quantity: Int)

data class MachineRecipeOutput(
    val itemId: String,
    /** True when the output is named after its input ("Apple Wine"); [itemId] is then the base item. */
    val isFlavoredByInput: Boolean,
    /** How many come out of one run. */
    val quantity: Int,
)

/** How long one run takes, as the wiki prints it (iOS `GDMachineRecipe.ProcessingTime`). */
sealed interface ProcessingTime {
    /** The time in days (minutes ÷ [MINUTES_PER_DAY]). */
    val days: Double

    data class Minutes(val minutes: Int) : ProcessingTime {
        override val days: Double get() = minutes.toDouble() / MINUTES_PER_DAY.toDouble()
    }

    data class Days(val count: Int) : ProcessingTime {
        override val days: Double get() = count.toDouble()
    }

    companion object {
        /** One game day is 1600 minutes: 60 per hour from 6am to 2am, 100 per hour from 2am to 6am (Keg page). */
        const val MINUTES_PER_DAY = 1600
    }
}

/** The sell value of one output item, before quality and professions (iOS `GDMachineRecipe.Value`). */
sealed interface MachineValue {
    /** The value for an input whose base price is [inputBasePrice], in double precision as iOS. */
    fun price(inputBasePrice: Int): Double

    data class Fixed(val price: Int) : MachineValue {
        override fun price(inputBasePrice: Int): Double = price.toDouble()
    }

    /** `multiplier × the input's base price + addend`. */
    data class Formula(val multiplier: Double, val addend: Int) : MachineValue {
        override fun price(inputBasePrice: Int): Double = multiplier * inputBasePrice.toDouble() + addend.toDouble()
    }
}

/** iOS `GDMachineRecipe.QualityRule`; [raw] is the JSON's. */
enum class QualityRule(val raw: String) {
    /** The output has normal quality (unless [MachineRecipeRow.outputQuality] says otherwise). */
    NORMAL("none"),

    /** The output keeps the input's quality (Smoked Fish, Ostrich Egg Mayonnaise). */
    KEEPS_INPUT("keepsInput"),

    /** The Cask: quality rises with time, per [MachineRecipeRow.qualitySteps]. */
    AGED("aged");

    companion object {
        fun fromRaw(raw: String): QualityRule? = entries.firstOrNull { it.raw == raw }
    }
}

/** A Cask quality step: [days] from base quality to reach [quality], worth [priceMultiplier] × the base. */
data class QualityStep(val quality: MachineQuality, val days: Int, val priceMultiplier: Double)

/** One way a processing machine turns an input into an output (iOS `GDMachineRecipe`). */
data class MachineRecipeRow(
    /** `<machine>:<output>`, plus `:<input>` when the machine makes the output from several inputs. */
    val id: String,
    val machineItemId: String,
    val input: MachineRecipeInput,
    val fuel: MachineRecipeFuel?,
    val output: MachineRecipeOutput,
    /** For the Cask, the days to iridium. */
    val processingTime: ProcessingTime,
    /** Per output item; divide by `input.quantity` for the value per input unit. */
    val value: MachineValue,
    /** The Artisan profession raises it. */
    val isArtisanGood: Boolean,
    val qualityRule: QualityRule,
    /** The quality the output always has (Large Milk → gold Cheese); null otherwise. */
    val outputQuality: MachineQuality?,
    /** Cask only, in rising order; empty otherwise. */
    val qualitySteps: List<QualityStep>,
)

/** The MachineRecipes table in iOS `PipelineGuideDataLoader` order. */
class MachineRecipesTable(private val guideData: GuideData) {

    /**
     * iOS `machineRecipes()`: a row whose input, time, value or enums do not decode to exactly one case is dropped;
     * the rest sorted by `id` (not file order), the order every calculator iterates. A file that cannot be read or
     * decoded throws here (the Android [GuideData] convention), where iOS reads no rows.
     */
    suspend fun machineRecipes(): List<MachineRecipeRow> =
        guideData.typedTable(MACHINE_RECIPES, MachineRecipeJson::class.java).rows
            .mapNotNull(MachineRecipeJson::toRow)
            .sortedBy { it.id }

    /** `MachineRecipes.json` as parsed (iOS `MachineRecipeRow`): every either-or stays nullable so a bad row drops. */
    internal data class MachineRecipeJson(
        val id: String,
        val machineItemId: String,
        val input: InputJson,
        val fuel: FuelJson?,
        val output: OutputJson,
        val processingTime: TimeJson,
        val value: ValueJson,
        val isArtisanGood: Boolean,
        val qualityRule: String,
        val outputQuality: String?,
        val qualitySteps: List<StepJson>,
    ) {
        data class InputJson(
            val itemId: String?,
            val category: String?,
            val quantity: Int,
            val excludeItemIds: List<String>?,
            val flavorItemId: String?,
        )

        data class FuelJson(val itemId: String, val quantity: Int)
        data class OutputJson(val itemId: String, val flavoredFrom: String?, val quantity: Int)
        data class TimeJson(val minutes: Int?, val days: Int?)
        data class ValueJson(val fixed: Int?, val multiplier: Double?, val addend: Int?)
        data class StepJson(val quality: String, val days: Int, val priceMultiplier: Double)

        /** iOS `MachineRecipeRow.dto`; null drops the row. */
        fun toRow(): MachineRecipeRow? {
            if ((input.itemId == null) == (input.category == null)) return null
            val rule = QualityRule.fromRaw(qualityRule) ?: return null
            val time = when {
                processingTime.minutes != null && processingTime.days == null -> ProcessingTime.Minutes(processingTime.minutes)
                processingTime.minutes == null && processingTime.days != null -> ProcessingTime.Days(processingTime.days)
                else -> return null
            }
            val rowValue = when {
                value.fixed != null && value.multiplier == null -> MachineValue.Fixed(value.fixed)
                value.fixed == null && value.multiplier != null -> MachineValue.Formula(value.multiplier, value.addend ?: 0)
                else -> return null
            }
            val quality = outputQuality?.let { MachineQuality.fromRaw(it) ?: return null }
            val steps = qualitySteps.mapNotNull { step ->
                MachineQuality.fromRaw(step.quality)?.let { QualityStep(it, step.days, step.priceMultiplier) }
            }
            if (steps.size != qualitySteps.size) return null
            return MachineRecipeRow(
                id = id,
                machineItemId = machineItemId,
                input = MachineRecipeInput(
                    itemId = input.itemId,
                    category = input.category,
                    quantity = input.quantity,
                    excludeItemIds = input.excludeItemIds ?: emptyList(),
                    flavorItemId = input.flavorItemId,
                ),
                fuel = fuel?.let { MachineRecipeFuel(it.itemId, it.quantity) },
                output = MachineRecipeOutput(output.itemId, output.flavoredFrom == "input", output.quantity),
                processingTime = time,
                value = rowValue,
                isArtisanGood = isArtisanGood,
                qualityRule = rule,
                outputQuality = quality,
                qualitySteps = steps,
            )
        }
    }

    companion object {
        const val MACHINE_RECIPES = "MachineRecipes"
    }
}
