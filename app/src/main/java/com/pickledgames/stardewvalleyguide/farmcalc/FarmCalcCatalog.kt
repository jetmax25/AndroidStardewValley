package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierKind
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import com.pickledgames.stardewvalleyguide.skills.ModifierProfession
import com.pickledgames.stardewvalleyguide.skills.ProfessionModifierRow
import com.pickledgames.stardewvalleyguide.skills.SkillsTables

/**
 * The tables FarmCalc's value maths reads: items (sell prices, categories), machine recipes, profession modifiers and
 * growth modifiers. A port of iOS `FarmCalcCatalog` at `034ccf35` (`Packages/FarmCalc/Sources/FarmCalc/FarmCalcCatalog.swift`).
 * Built from the bundled tables with [load], or from fixtures.
 */
class FarmCalcCatalog(
    items: List<ItemRow>,
    /** In table `id` order ([MachineRecipesTable.machineRecipes]); [ProfitCalculator] iterates them in this order. */
    val machineRecipes: List<MachineRecipeRow>,
    val professionModifiers: List<ProfessionModifierRow>,
    val growthModifierRows: List<GrowthModifierRow>,
) {
    /** Items by id; the first row wins on a repeated id, as iOS `uniquingKeysWith: { first, _ in first }`. */
    val items: Map<String, ItemRow> = LinkedHashMap<String, ItemRow>().apply {
        items.forEach { putIfAbsent(it.id, it) }
    }

    /** The Speed-Gro fertilizers, in table order. */
    val fertilizers: List<GrowthModifierRow>
        get() = growthModifierRows.filter { it.kind == GrowthModifierKind.FERTILIZER }

    /** The modifiers for one planting, from this catalog's rows: the first profession row and the first paddy row. */
    fun growthModifiers(fertilizer: GrowthModifierRow?, agriculturist: Boolean, paddyNearWater: Boolean): GrowthModifiers =
        GrowthModifiers(
            fertilizer = fertilizer,
            agriculturist = if (agriculturist) firstOf(GrowthModifierKind.PROFESSION) else null,
            paddyNearWater = if (paddyNearWater) firstOf(GrowthModifierKind.PADDY) else null,
        )

    /** iOS `profession(_:)`: the first modifier row of [kind]; null when there is none. */
    fun profession(kind: ModifierProfession): ProfessionModifierRow? =
        professionModifiers.firstOrNull { it.profession == kind }

    private fun firstOf(kind: GrowthModifierKind): GrowthModifierRow? = growthModifierRows.firstOrNull { it.kind == kind }

    companion object {
        /**
         * The bundled content tables (iOS `init(loader:)`).
         *
         * [items] is the seam for content packs: iOS builds the catalog from `loader.allItems`, which is the
         * pack-merged item list once a farm's content pack is active (`PipelineGuideDataLoader.swift` `allItems`).
         * Until the pack merge (ASV-408 / ASV-409) hands its merged list here, a caller passes nothing and the plain
         * Items table is read, so a pack-only item has no price in FarmCalc.
         */
        suspend fun load(guideData: GuideData, items: List<ItemRow>? = null): FarmCalcCatalog {
            val skills = SkillsTables(guideData)
            return FarmCalcCatalog(
                items = items ?: guideData.items().rows,
                machineRecipes = MachineRecipesTable(guideData).machineRecipes(),
                professionModifiers = skills.professionModifiers(),
                growthModifierRows = skills.growthModifiers(),
            )
        }
    }
}
