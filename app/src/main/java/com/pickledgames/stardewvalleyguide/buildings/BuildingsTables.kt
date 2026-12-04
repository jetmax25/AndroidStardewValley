package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-469: the Buildings, ToolUpgrades and Renovations tables, typed through `GuideData.typedTable`. The types, the
// drop rules and the order are iOS `GDBuilding`, `GDToolUpgrade` and `GDRenovation`
// (`Packages/GuideData/Sources/GuideData/GDBuildings.swift` at `034ccf35`), their decoders `BuildingRow`,
// `ToolUpgradeRow` and `RenovationRow` (`PipelineRows.swift`), read as `PipelineGuideDataLoader.cachedBuildings`,
// `cachedToolUpgrades` and `cachedRenovations` read them (each by `inGameOrder`). `search/providers/WorldSearchRows.kt`
// keeps its own narrow rows (sprint 6b README decision 10).

/** Who builds it (iOS `GDBuilding.Builder`). */
enum class BuildingBuilder(val raw: String) {
    ROBIN("robin"),
    WIZARD("wizard"),
    ;

    companion object {
        fun fromRaw(raw: String): BuildingBuilder? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDBuilding.Category`: Robin's farm buildings, the three farmhouse upgrades, the Wizard's buildings. */
enum class BuildingCategory(val raw: String) {
    FARM("farm"),
    HOUSE("house"),
    MAGIC("magic"),
    ;

    companion object {
        fun fromRaw(raw: String): BuildingCategory? = entries.firstOrNull { it.raw == raw }
    }
}

/** One building material: an object id (`(O)388`) and how many (iOS `GDBuilding.Material`). */
data class BuildingMaterial(val itemId: String, val quantity: Int)

/** Tiles on the farm, width × height (iOS `GDBuilding.Footprint`). */
data class BuildingFootprint(val width: Int, val height: Int)

/**
 * A farm building, building level or house upgrade (iOS `GDBuilding`). [id] is persisted by the Buildings tracker
 * ([BuildingsDomains.BUILDING]): never change one.
 */
data class BuildingRow(
    val id: String,
    val name: String,
    val builder: BuildingBuilder,
    val category: BuildingCategory,
    /** This building's own price (an upgrade's, not the running total). */
    val goldCost: Int,
    val materials: List<BuildingMaterial>,
    /** 0 when it appears at once (Instant, and every Wizard building). */
    val buildDays: Int,
    /** The building this one upgrades; null for a base building. */
    val upgradesFromId: String?,
    val footprint: BuildingFootprint,
    /** App-written, at most 140 characters. */
    val summary: String,
    /** Robin's table order, then the house upgrades, then the Wizard's; from 1. */
    val inGameOrder: Int,
)

/** Copper → iridium (iOS `GDToolUpgrade.Level`); [tier] is 1…4 in that order. */
enum class ToolLevel(val raw: String) {
    COPPER("copper"),
    STEEL("steel"),
    GOLD("gold"),
    IRIDIUM("iridium"),
    ;

    /** iOS `tier`: the stored tool level this one marks. */
    val tier: Int get() = ordinal + 1

    companion object {
        fun fromRaw(raw: String): ToolLevel? = entries.firstOrNull { it.raw == raw }
    }
}

/** One tool upgrade at Clint's Blacksmith (iOS `GDToolUpgrade`). */
data class ToolUpgradeRow(
    /** `<tool>.<level>`, e.g. `pickaxe.copper`. */
    val id: String,
    /** hoe, pickaxe, axe, wateringCan, pan or trashCan: the [BuildingsDomains.TOOL_UPGRADE] entity id. */
    val tool: String,
    /** e.g. "Copper Pickaxe". */
    val name: String,
    val level: ToolLevel,
    val goldCost: Int,
    val barItemId: String,
    val barQuantity: Int,
    val daysAtBlacksmith: Int,
    /** Tool order, then tier; from 1. */
    val inGameOrder: Int,
)

/** A farmhouse renovation from Robin (iOS `GDRenovation`). [id] is persisted ([BuildingsDomains.RENOVATION]). */
data class RenovationRow(
    val id: String,
    val name: String,
    /** 0 for a free renovation (Remove Crib). */
    val goldCost: Int,
    /** The house upgrade (a [BuildingRow] id) that unlocks it. */
    val requiresId: String?,
    /** App-written, at most 140 characters. */
    val summary: String,
    val inGameOrder: Int,
)

/** The three tables, each in iOS's order. */
data class BuildingsTables(
    val buildings: List<BuildingRow>,
    val toolUpgrades: List<ToolUpgradeRow>,
    val renovations: List<RenovationRow>,
) {
    companion object {
        const val BUILDINGS = "Buildings"
        const val TOOL_UPGRADES = "ToolUpgrades"
        const val RENOVATIONS = "Renovations"

        /**
         * iOS `buildings()`, `toolUpgrades()`, `renovations()`: a building with an unknown builder or category and a
         * tool row with an unknown level are dropped (iOS `dto` nil); no renovation is dropped; each by `inGameOrder`.
         * A file that cannot be read or decoded throws here (the Android [GuideData] convention), where iOS reads no rows.
         */
        suspend fun of(guideData: GuideData): BuildingsTables = BuildingsTables(
            buildings = guideData.typedTable(BUILDINGS, BuildingJson::class.java).rows
                .mapNotNull(BuildingJson::toRow).sortedBy { it.inGameOrder },
            toolUpgrades = guideData.typedTable(TOOL_UPGRADES, ToolUpgradeJson::class.java).rows
                .mapNotNull(ToolUpgradeJson::toRow).sortedBy { it.inGameOrder },
            renovations = guideData.typedTable(RENOVATIONS, RenovationJson::class.java).rows
                .map(RenovationJson::toRow).sortedBy { it.inGameOrder },
        )
    }

    /** `Buildings.json` as parsed: enums stay strings so an unknown one drops the row. */
    internal data class BuildingJson(
        val id: String,
        val name: String,
        val builder: String,
        val category: String,
        val goldCost: Int,
        val materials: List<MaterialJson>,
        val buildDays: Int,
        val upgradesFromId: String?,
        val footprint: FootprintJson,
        val summary: String,
        val inGameOrder: Int,
    ) {
        data class MaterialJson(val itemId: String, val quantity: Int)
        data class FootprintJson(val width: Int, val height: Int)

        fun toRow(): BuildingRow? {
            val builder = BuildingBuilder.fromRaw(builder) ?: return null
            val category = BuildingCategory.fromRaw(category) ?: return null
            return BuildingRow(
                id, name, builder, category, goldCost, materials.map { BuildingMaterial(it.itemId, it.quantity) },
                buildDays, upgradesFromId, BuildingFootprint(footprint.width, footprint.height), summary, inGameOrder,
            )
        }
    }

    /** `ToolUpgrades.json` as parsed. The file's own `tier` is not read: iOS derives it from [ToolLevel]. */
    internal data class ToolUpgradeJson(
        val id: String,
        val tool: String,
        val name: String,
        val level: String,
        val goldCost: Int,
        val barItemId: String,
        val barQuantity: Int,
        val daysAtBlacksmith: Int,
        val inGameOrder: Int,
    ) {
        fun toRow(): ToolUpgradeRow? {
            val level = ToolLevel.fromRaw(level) ?: return null
            return ToolUpgradeRow(id, tool, name, level, goldCost, barItemId, barQuantity, daysAtBlacksmith, inGameOrder)
        }
    }

    /** `Renovations.json` as parsed. */
    internal data class RenovationJson(
        val id: String,
        val name: String,
        val goldCost: Int,
        val requiresId: String?,
        val summary: String,
        val inGameOrder: Int,
    ) {
        fun toRow(): RenovationRow = RenovationRow(id, name, goldCost, requiresId, summary, inGameOrder)
    }
}
