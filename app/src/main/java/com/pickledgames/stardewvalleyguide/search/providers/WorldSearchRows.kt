package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData

/*
 * Minimal rows of the tables the world search providers read (ASV-140), and the lists as iOS's
 * `PipelineGuideDataLoader` hands them to the providers: a row whose enum values iOS does not know is dropped (its
 * `dto` is nil), and the rest are in the loader's order. Each row carries only the fields a provider reads plus the
 * ones the iOS loader drops or orders a row by. Ports of `PipelineRows.swift` and `PipelineGuideDataLoader.swift:
 * 607-689` at `034ccf35`.
 */

/** iOS `GDSeason` raw values, in order. */
internal val SEASONS = listOf("spring", "summer", "fall", "winter")

/** iOS `GDAnimal.Housing` raw values, in order (coop, then barn). */
internal val HOUSINGS = listOf("coop", "barn")

/** A row of `Monsters.json` (iOS `MonsterRow`, `PipelineRows.swift:676-736`). */
internal data class MonsterRow(
    val id: String,
    val name: String,
    val inGameOrder: Int,
    val locations: List<MonsterLocation>,
    val drops: List<MonsterDrop>,
) {
    data class MonsterLocation(val area: String)

    /** The keys are absent on an unconditional drop. */
    data class MonsterDrop(val condition: String?, val season: String?)

    /** iOS `MonsterRow.dto != nil`: every area, drop condition and drop season is one iOS knows. */
    val isKnown: Boolean
        get() = locations.all { MonsterSearchProvider.AREAS.containsKey(it.area) } &&
            drops.all { (it.condition == null || it.condition in DROP_CONDITIONS) && (it.season == null || it.season in SEASONS) }

    private companion object {
        /** iOS `GDMonster.Drop.Condition` raw values. */
        val DROP_CONDITIONS = setOf("quest", "season", "exclusiveGroup", "other")
    }
}

/** A row of `Machines.json` (iOS `MachineRow`, `PipelineRows.swift:260-276`). */
internal data class MachineRow(
    val id: String,
    val name: String,
    val source: Source,
    val inGameOrder: Int,
) {
    data class Source(val kind: String, val text: String)

    /** iOS `MachineRow.dto != nil`: a `GDMachine.Source.Kind` iOS knows. */
    val isKnown: Boolean get() = source.kind in setOf("crafting", "shop", "other")
}

/** A row of `Animals.json` (iOS `AnimalRow`, `PipelineRows.swift:1187-1215`). */
internal data class AnimalRow(
    val id: String,
    val name: String,
    val housing: String,
    val buildingId: String,
    val products: List<Product>,
    val inGameOrder: Int,
) {
    data class Product(val tool: String)

    /** iOS `AnimalRow.dto != nil`: a known housing, and every product's tool a known `GDAnimal.Tool`. */
    val isKnown: Boolean get() = housing in HOUSINGS && products.all { it.tool in setOf("pail", "shears", "none") }
}

/** A row of `AnimalBuildings.json` (iOS `AnimalBuildingRow`, `PipelineRows.swift:1240-1251`). */
internal data class AnimalBuildingRow(
    val id: String,
    val name: String,
    val housing: String,
    val capacity: Int,
)

/** A row of `Buildings.json` (iOS `BuildingRow`, `PipelineRows.swift:1306-1338`). */
internal data class BuildingRow(
    val id: String,
    val name: String,
    val builder: String,
    /** `farm`, `house` or `magic` (iOS `GDBuilding.Category`). */
    val category: String,
    val goldCost: Int,
    val inGameOrder: Int,
) {
    /** iOS `BuildingRow.dto != nil`: a known builder and category. */
    val isKnown: Boolean get() = builder in setOf("robin", "wizard") && category in setOf("farm", "house", "magic")
}

/** A row of `ToolUpgrades.json` (iOS `ToolUpgradeRow`, `PipelineRows.swift:1342-1358`). */
internal data class ToolUpgradeRow(
    val id: String,
    val name: String,
    val level: String,
    val goldCost: Int,
    val inGameOrder: Int,
) {
    /** iOS `ToolUpgradeRow.dto != nil`: a known `GDToolUpgrade.Level`. */
    val isKnown: Boolean get() = level in setOf("copper", "steel", "gold", "iridium")
}

/** A row of `Renovations.json` (iOS `RenovationRow`, `PipelineRows.swift:1362-1375`); iOS drops none. */
internal data class RenovationRow(
    val id: String,
    val name: String,
    val goldCost: Int,
    val inGameOrder: Int,
)

/** iOS `monsters()`: known rows by `inGameOrder`. */
internal suspend fun GuideData.monsterRows(): List<MonsterRow> =
    typedTable("Monsters", MonsterRow::class.java).rows.filter { it.isKnown }.sortedBy { it.inGameOrder }

/** iOS `festivals()`: known rows by `inGameOrder` (`FestivalRow.dto`, `PipelineRows.swift:1039-1057`). */
internal suspend fun GuideData.festivalRows(): List<FestivalRow> =
    festivals().rows.filter { festival ->
        festival.season in SEASONS &&
            festival.shopStock.all { it.kind in setOf("item", "recipe") } &&
            festival.bringList.all { it.purpose in setOf("eggHunt", "luauSoup", "grangeDisplay", "other") }
    }.sortedBy { it.inGameOrder }

/** iOS `machines()`: known rows by `inGameOrder`. */
internal suspend fun GuideData.machineRows(): List<MachineRow> =
    typedTable("Machines", MachineRow::class.java).rows.filter { it.isKnown }.sortedBy { it.inGameOrder }

/** iOS `animals()`: known rows by `inGameOrder`. */
internal suspend fun GuideData.animalRows(): List<AnimalRow> =
    typedTable("Animals", AnimalRow::class.java).rows.filter { it.isKnown }.sortedBy { it.inGameOrder }

/** iOS `animalBuildings()`: known housing, coop family then barn family, each by capacity. */
internal suspend fun GuideData.animalBuildingRows(): List<AnimalBuildingRow> =
    typedTable("AnimalBuildings", AnimalBuildingRow::class.java).rows.filter { it.housing in HOUSINGS }
        .sortedWith(compareBy({ HOUSINGS.indexOf(it.housing) }, { it.capacity }))

/** iOS `craftingRecipes()`: known unlock kind, each ingredient exactly one of item or category, by `inGameOrder`. */
internal suspend fun GuideData.craftingRecipeRows(): List<CraftingRecipeRow> =
    craftingRecipes().rows.filter { recipe ->
        recipe.unlock.kind in CRAFTING_UNLOCK_KINDS && recipe.ingredients.all { (it.itemId == null) != (it.category == null) }
    }.sortedBy { it.inGameOrder }

/** iOS `buildings()`: known rows by `inGameOrder`. */
internal suspend fun GuideData.buildingRows(): List<BuildingRow> =
    typedTable("Buildings", BuildingRow::class.java).rows.filter { it.isKnown }.sortedBy { it.inGameOrder }

/** iOS `toolUpgrades()`: known rows by `inGameOrder`. */
internal suspend fun GuideData.toolUpgradeRows(): List<ToolUpgradeRow> =
    typedTable("ToolUpgrades", ToolUpgradeRow::class.java).rows.filter { it.isKnown }.sortedBy { it.inGameOrder }

/** iOS `renovations()`: every row by `inGameOrder`. */
internal suspend fun GuideData.renovationRows(): List<RenovationRow> =
    typedTable("Renovations", RenovationRow::class.java).rows.sortedBy { it.inGameOrder }

/** iOS `GDCraftingRecipe.Unlock.Kind` raw values. */
private val CRAFTING_UNLOCK_KINDS =
    setOf("default", "skillLevel", "friendship", "purchase", "quest", "specialOrder", "mastery", "other")
