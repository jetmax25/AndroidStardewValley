package com.pickledgames.stardewvalleyguide.equipment

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * A farm's owned equipment as [playerId] sees it (iOS `EquipmentProgress`,
 * `Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentProgress.swift:5-34` at `034ccf35`), over [FarmStore].
 *
 * The only writer is [toggle], a row's or a page's box (a check-off). Reading, searching and the comparison's picks
 * never write. Both domains are per-player ([ProgressScope], iOS `ProgressScope.swift:48, 55`).
 */
class EquipmentProgress(
    private val store: FarmStore,
    private val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
) {

    /** Every owned row slug. */
    fun ownedIds(): Flow<Set<String>> = store.completedIds(farmId, DOMAIN, playerId).distinctUntilChanged()

    fun isOwned(rowId: String): Flow<Boolean> = ownedIds().map { rowId in it }.distinctUntilChanged()

    /** Flips [rowId]'s owned flag: a check-off. */
    suspend fun toggle(rowId: String) = store.toggleCompleted(farmId, DOMAIN, rowId, playerId)

    /** The farm claimed the Combat Mastery perk (the Skills screen's box; a read only). */
    fun hasCombatMastery(): Flow<Boolean> =
        store.completedIds(farmId, MASTERY_DOMAIN, playerId).map { COMBAT_MASTERY_ID in it }.distinctUntilChanged()

    companion object {
        /**
         * iOS `TrackerDomain.equipmentOwned`: a completion flag per row slug (`GDEquipmentRow.id`, e.g.
         * `"galaxy-sword"`, `"party-hat-red"`), never an item id. Persisted: never change it.
         */
        const val DOMAIN = "equipmentOwned"

        /**
         * iOS `TrackerDomain.mastery` (FarmStorage), id = skill id. ASV-305 owns the Skills side of this domain; this
         * file reads the raw name so the equipment package does not import `skills/`.
         */
        const val MASTERY_DOMAIN = "mastery"

        /** The Mastery Cave perk that lets trinkets drop (iOS `combatMasteryID`). */
        const val COMBAT_MASTERY_ID = "combat"
    }
}
