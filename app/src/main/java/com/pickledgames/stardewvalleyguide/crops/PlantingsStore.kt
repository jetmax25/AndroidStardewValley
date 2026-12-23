package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.notes.TrackerDomainIndex
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * The plantings of a farm in the tracker store: iOS `PlantingsStore` at `034ccf35`
 * (`Packages/CropsFeature/Sources/CropsFeature/Planting.swift`).
 *
 * Format (persisted: never change it): domain [CropsDomains.PLANTINGS] (shared); the text [INDEX_ID] holds a JSON array
 * of the planting ids, oldest first; each planting is a text under its own id holding [Planting.encode]. [add] writes
 * the planting, then the index; [remove] writes the index, then clears the text, leaving the "Harvested" flag (the
 * completed slot) under the UUID, which is never reused nor read again. A listed id with no readable planting is
 * skipped, and left out of the index on the next write.
 *
 * Unlike `TrackerDomainIndex`'s union read, the index is read alone, as iOS's `indexedIDs`.
 *
 * [add] and [remove] read the index and rewrite it, and [toggleHarvested] reads the flag and flips it: all three run
 * under one process-wide lock per farm ([lockFor], LANES rule 2) and read the rows fresh inside it, so two writers on
 * two screens never drop each other's id or undo each other's tick.
 */
class PlantingsStore(private val store: FarmStore) {

    /** Every readable planting of farm [farmId] in index order, now and after every change. */
    fun plantings(farmId: Long): Flow<List<Planting>> =
            store.progress(farmId, CropsDomains.PLANTINGS).map(::plantings).distinctUntilChanged()

    /** The ids marked Harvested on farm [farmId] (indexed or not). */
    fun harvestedIds(farmId: Long): Flow<Set<String>> =
            store.completedIds(farmId, CropsDomains.PLANTINGS).distinctUntilChanged()

    fun isHarvested(farmId: Long, id: String): Flow<Boolean> =
            harvestedIds(farmId).map { id in it }.distinctUntilChanged()

    /** A check-off: the completed slot of the planting's id. */
    suspend fun setHarvested(farmId: Long, id: String, harvested: Boolean) =
            store.setCompleted(farmId, CropsDomains.PLANTINGS, id, harvested)

    /**
     * The "Harvested" box (ASV-424, iOS `PlantingsViewModel.toggleHarvested`): flips planting [id]'s completed slot,
     * deciding from the rows read **fresh under [lockFor]**, never from a row a screen drew, so two quick taps (or two
     * screens) each act on what the other wrote. Nothing is written when [id] is no longer a listed, readable planting
     * or [allow] refuses it (a regrowing crop has no box). Returns the new flag, or null when nothing was written.
     */
    suspend fun toggleHarvested(farmId: Long, id: String, allow: (Planting) -> Boolean = { true }): Boolean? =
            lockFor(farmId).withLock {
                val rows = fresh(farmId)
                val planting = plantings(rows).firstOrNull { it.id == id }
                if (planting == null || !allow(planting)) return@withLock null
                val harvested = rows[id]?.completed != true
                // A check-off.
                store.setCompleted(farmId, CropsDomains.PLANTINGS, id, harvested)
                harvested
            }

    /** An edit (text), not a check-off: the planting's text, then the index with its id last. */
    suspend fun add(farmId: Long, planting: Planting) = lockFor(farmId).withLock {
        store.setText(farmId, CropsDomains.PLANTINGS, planting.id, planting.encode())
        writeIndex(farmId, liveIds(fresh(farmId)) + planting.id)
    }

    /** An edit, not a check-off: the index without [id], then the text cleared. The Harvested flag stays. */
    suspend fun remove(farmId: Long, id: String) = lockFor(farmId).withLock {
        writeIndex(farmId, liveIds(fresh(farmId)).filter { it != id })
        store.setText(farmId, CropsDomains.PLANTINGS, id, null)
    }

    /** The domain's rows as stored now: a new query, never a screen's last emission. */
    private suspend fun fresh(farmId: Long): Map<String, TrackerSlots> =
            store.progress(farmId, CropsDomains.PLANTINGS).first()

    private suspend fun writeIndex(farmId: Long, ids: List<String>) =
            store.setText(farmId, CropsDomains.PLANTINGS, INDEX_ID, TrackerDomainIndex.encode(ids))

    companion object {
        /** The text id of the index entry. Persisted: never change it. */
        const val INDEX_ID = "index"

        /** One lock per farm for the life of the process: `plantings` is shared, so not per player. */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock every [PlantingsStore] writes farm [farmId]'s index under. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /** The ids the index lists, in order; empty when it is missing or not a JSON array of strings. */
        fun indexedIds(rows: Map<String, TrackerSlots>): List<String> =
                TrackerDomainIndex.decode(rows[INDEX_ID]?.textValue).orEmpty()

        /** The listed plantings that read, in index order (iOS `all()`). */
        fun plantings(rows: Map<String, TrackerSlots>): List<Planting> = indexedIds(rows).mapNotNull { planting(rows, it) }

        private fun planting(rows: Map<String, TrackerSlots>, id: String): Planting? {
            if (id == INDEX_ID) return null
            return rows[id]?.textValue?.let(Planting::decode)
        }

        /** The listed ids that still have a readable planting (iOS `liveIDs`). */
        private fun liveIds(rows: Map<String, TrackerSlots>): List<String> =
                indexedIds(rows).filter { planting(rows, it) != null }
    }
}
