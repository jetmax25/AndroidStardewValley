package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Farm [farmId]'s Volcano Dungeon progress, domain [CaveGuideDomains.VOLCANO] (iOS `VolcanoProgress`,
 * `Packages/CaveGuideFeature/Sources/CaveGuideFeature/VolcanoProgress.swift:6-64` at `034ccf35`).
 *
 * Floors and the dwarf's stock come from ASV-561's `VolcanoFloors` and `VolcanoDwarfShop`; "Forge reached" is the flag
 * of the floor whose features include [VolcanoFeature.FORGE], never a hard-coded floor number.
 *
 * Storage shape (persisted; never change it): a reached floor is the completion flag whose id is the floor row's id
 * (`volcano-<n>`). Flags are independent: reaching floor 7 does not mark 1–6. `volcano` is not daily.
 *
 * `volcano` is shared ([ProgressScope]), so every row is the host's whoever is viewed. Writes still ask [player] at
 * write time ([ChecklistPlayer.forWrite], DECISIONS A20). iOS counts a floor's box as a check-off through its wrapper;
 * Android has no check-off hook until S8 (BACKLOG 8.3.6, 10.5.1).
 */
class VolcanoProgress(
    floors: List<VolcanoFloor>,
    /** The dwarf's stock, as the table gives it. */
    val dwarfShop: List<VolcanoShopItem>,
    private val store: FarmStore,
    private val farmId: Long,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
) {
    /** Floors in floor order. */
    val floors: List<VolcanoFloor> = floors.sortedBy { it.floor }

    /** The floor carrying the Forge; null if the table has none. */
    val forgeFloor: VolcanoFloor? = this.floors.firstOrNull { VolcanoFeature.FORGE in it.features }

    /** The floor carrying the dwarf's shop; null if the table has none. */
    val dwarfShopFloor: VolcanoFloor? = this.floors.firstOrNull { VolcanoFeature.DWARF_SHOP in it.features }

    /** The ids of the reached floors (`volcano-<n>`), now and after every change. Reading never writes. */
    fun reachedIds(): Flow<Set<String>> =
        store.completedIds(farmId, CaveGuideDomains.VOLCANO, ProgressScope.HOST).distinctUntilChanged()

    fun isReached(floor: VolcanoFloor, reachedIds: Set<String>): Boolean = floor.id in reachedIds

    /** Floor numbers whose flag is set in [reachedIds], ascending. */
    fun reachedFloors(reachedIds: Set<String>): List<Int> =
        floors.filter { isReached(it, reachedIds) }.map { it.floor }

    /** Follows the forge floor's flag; false when the table has no forge floor. */
    fun forgeReached(reachedIds: Set<String>): Boolean = forgeFloor?.let { isReached(it, reachedIds) } ?: false

    /** A check-off (iOS counts the floor box through its wrapper): floor [floor]'s flag. */
    suspend fun setReached(floor: VolcanoFloor, reached: Boolean) {
        store.setCompleted(farmId, CaveGuideDomains.VOLCANO, floor.id, reached, player.forWrite(farmId))
    }

    /**
     * A check-off (iOS counts the floor box through its wrapper): flips floor [floor]'s flag, the read and the write in
     * one transaction ([FarmStore.toggleCompleted]), never from a flag a screen drew.
     */
    suspend fun toggle(floor: VolcanoFloor) {
        store.toggleCompleted(farmId, CaveGuideDomains.VOLCANO, floor.id, player.forWrite(farmId))
    }
}
