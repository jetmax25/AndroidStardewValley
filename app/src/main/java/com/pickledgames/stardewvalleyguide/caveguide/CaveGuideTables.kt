package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.monsters.MonsterRow
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables

// ASV-561: every table the Cave Guide reads, from one loader. iOS builds one `CaveGuideFeatureDependencies` from one
// `PipelineGuideDataLoader` (`AppShellCoordinator.caveGuideDeps`, `Packages/AppShell/Sources/AppShell/
// AppShellCoordinator.swift:479-511` at `034ccf35`); Android has no coordinator, so every Cave Guide model takes this.

/** The Cave Guide's tables: the Mines (ASV-560), the seven cave areas, the monsters and the item graph for names. */
data class CaveGuideTables(
    /** iOS `floors`, `guildShop`, `minesRules`, `minePrep`. */
    val mines: MinesTables,
    /** iOS `skullCavernRules`, `qiFloorTargets`, `skullCavernPlannerConstants`, `volcanoFloors`, … */
    val caveAreas: CaveAreaTables,
    /** iOS `monsters`: `MonstersTables.monsters()`, by `inGameOrder`. */
    val monsters: List<MonsterRow>,
    /** iOS `items` (`content.allItems`) and `itemName` (`guideData.item($0)?.name`). */
    val items: ItemGraph,
) {
    companion object {
        /** The one loader every Cave Guide model takes: each table from [guideData], none from a second loader. */
        suspend fun of(guideData: GuideData): CaveGuideTables = CaveGuideTables(
            mines = MinesTables.of(guideData),
            caveAreas = CaveAreaTables.of(guideData),
            monsters = MonstersTables(guideData).monsters(),
            items = guideData.itemGraph(),
        )
    }
}
