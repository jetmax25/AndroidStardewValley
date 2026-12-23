package com.pickledgames.stardewvalleyguide.machines

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow

/**
 * "Owned" per machine on a farm: iOS `MachinesProgress` and `TrackerDomain.machines`
 * (`Packages/ArtisanFeature/Sources/ArtisanFeature/MachinesProgress.swift` at `034ccf35`).
 *
 * - Domain [MACHINES], entity id = the machine's qualified item id (`(BC)12`), the completion slot = owned. Persisted:
 *   never change either.
 * - [MACHINES] is a shared domain ([ProgressScope] table): every player of a co-op farm sees and writes the host's rows,
 *   so nothing here takes a player.
 * - Ticking or unticking the box is a check-off (iOS writes it through the host's check-off wrapper, SVG-228 D1); on
 *   Android a check-off is the completion slot (ASV-305), which [FarmStore.writes] reports.
 * - An id holding `UNSOURCED` is designed to change, so it is never written ([isPersistable], iOS R12).
 *
 * [toggleOwned] is one [FarmStore.toggleCompleted]: the read and the write in one Room transaction, so it needs no lock
 * (LANES rule 2 binds multi-row writes).
 */
class MachinesProgress(private val store: FarmStore) {

    /** The owned machine ids of farm [farmId]. */
    fun ownedIds(farmId: Long): Flow<Set<String>> = store.completedIds(farmId, MACHINES, ProgressScope.HOST)

    /** Whether farm [farmId] owns machine [id], read now. */
    suspend fun isOwned(farmId: Long, id: String): Boolean =
        store.slots(farmId, MACHINES, id, ProgressScope.HOST).completed

    /** Flips "Owned" on farm [farmId] from the row as stored; writes nothing for an id that is not [isPersistable]. */
    suspend fun toggleOwned(farmId: Long, id: String) {
        if (!isPersistable(id)) return
        // A check-off.
        store.toggleCompleted(farmId, MACHINES, id, ProgressScope.HOST)
    }

    /** Sets "Owned" on farm [farmId]; writes nothing for an id that is not [isPersistable] (iOS `setOwned`). */
    suspend fun setOwned(farmId: Long, id: String, owned: Boolean) {
        if (!isPersistable(id)) return
        // A check-off.
        store.setCompleted(farmId, MACHINES, id, owned, ProgressScope.HOST)
    }

    companion object {
        /** iOS `TrackerDomain.machines`. Persisted in `tracker_progress.domain`: never change it. */
        const val MACHINES = "machines"

        /** The pipeline's mark on an id it could not source (iOS R12). */
        const val UNSOURCED_MARK = "UNSOURCED"

        /** iOS `isPersistable`: an id the content pipeline marks `(UNSOURCED)` is never stored. */
        fun isPersistable(id: String): Boolean = !id.contains(UNSOURCED_MARK)
    }
}
