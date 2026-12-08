package com.pickledgames.stardewvalleyguide.animals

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
 * The roster of a farm in the tracker store: iOS `AnimalRosterStore` (`AnimalRoster.swift:95-173` at `034ccf35`), in
 * the plantings format.
 *
 * Format (persisted: never change it): domain [AnimalsDomains.ANIMAL_ROSTER] (shared); the text [INDEX_ID] holds a
 * JSON array of the entry ids in the order they were added (none: the text is cleared); each entry is a text under its
 * own id holding [RosterEntry.encode]. Every write is a text, so adding, editing and removing are edits, never a
 * check-off. A listed id with no readable entry is skipped, and left out of the index on the next write.
 *
 * Every write runs under one process-wide lock per farm ([lockFor], LANES rule 2; the domains are shared, so not per
 * player) and decides from the rows read fresh inside it, so two writers on two screens never drop each other's id.
 * [AnimalChoresModel]'s toggles take the same lock.
 */
class AnimalRosterStore(private val store: FarmStore) {

    /** Every readable entry of farm [farmId], oldest first, now and after every change (iOS `all()`). */
    fun entries(farmId: Long): Flow<List<RosterEntry>> =
        store.progress(farmId, AnimalsDomains.ANIMAL_ROSTER).map(::entries).distinctUntilChanged()

    /** Entry [id] of farm [farmId] as stored now; null when it is missing or unreadable (iOS `entry(_:)`). */
    suspend fun entry(farmId: Long, id: String): RosterEntry? = entry(fresh(farmId), id)

    /** An edit (text), not a check-off: the entry's text, then the index with its id last (iOS `add`). */
    suspend fun add(farmId: Long, entry: RosterEntry) = lockFor(farmId).withLock {
        store.setText(farmId, AnimalsDomains.ANIMAL_ROSTER, entry.id, entry.encode())
        writeIndex(farmId, liveIds(fresh(farmId)).filter { it != entry.id } + entry.id)
    }

    /**
     * An edit: rewrites entry [entry]'s text in place (its place in the roster stays), only when an entry with its id
     * is stored now (iOS `update`). Returns whether it wrote.
     */
    suspend fun update(farmId: Long, entry: RosterEntry): Boolean = lockFor(farmId).withLock {
        if (entry(fresh(farmId), entry.id) == null) return@withLock false
        store.setText(farmId, AnimalsDomains.ANIMAL_ROSTER, entry.id, entry.encode())
        true
    }

    /**
     * An edit, not a check-off (iOS `remove`): the index without [id], then the entry's text cleared, then every
     * `lastCollected.<id>.*` text of [AnimalsDomains.ANIMALS] cleared (read fresh, so a product the content no longer
     * lists goes too). Today's chore flags stay under the UUID, which is never reused; Next day clears them.
     */
    suspend fun remove(farmId: Long, id: String) = lockFor(farmId).withLock {
        writeIndex(farmId, liveIds(fresh(farmId)).filter { it != id })
        store.setText(farmId, AnimalsDomains.ANIMAL_ROSTER, id, null)
        val prefix = AnimalsKeys.lastCollected(id, "")
        store.progress(farmId, AnimalsDomains.ANIMALS).first()
            .filter { (key, slots) -> key.startsWith(prefix) && slots.textValue != null }
            .keys.forEach { key -> store.setText(farmId, AnimalsDomains.ANIMALS, key, null) }
    }

    /** The roster rows as stored now: a new query, never a screen's last emission. */
    private suspend fun fresh(farmId: Long): Map<String, TrackerSlots> =
        store.progress(farmId, AnimalsDomains.ANIMAL_ROSTER).first()

    private suspend fun writeIndex(farmId: Long, ids: List<String>) =
        store.setText(farmId, AnimalsDomains.ANIMAL_ROSTER, INDEX_ID, TrackerDomainIndex.encode(ids))

    companion object {
        /** The text id of the index entry. Persisted: never change it. */
        const val INDEX_ID = "index"

        /** One lock per farm for the life of the process: the animals domains are shared, so not per player. */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock every roster write and every chore toggle of farm [farmId] runs under. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /** The ids the index lists, in order; empty when it is missing or not a JSON array of strings (iOS `indexedIDs`). */
        fun indexedIds(rows: Map<String, TrackerSlots>): List<String> =
            TrackerDomainIndex.decode(rows[INDEX_ID]?.textValue).orEmpty()

        /** The listed entries that read, in index order (iOS `all()`). */
        fun entries(rows: Map<String, TrackerSlots>): List<RosterEntry> = indexedIds(rows).mapNotNull { entry(rows, it) }

        /** Entry [id] of [rows]; null for the index, a missing text or one that does not decode. */
        fun entry(rows: Map<String, TrackerSlots>, id: String): RosterEntry? {
            if (id == INDEX_ID) return null
            return rows[id]?.textValue?.let(RosterEntry::decode)
        }

        /** The listed ids that still have a readable entry (iOS `liveIDs`). */
        private fun liveIds(rows: Map<String, TrackerSlots>): List<String> =
            indexedIds(rows).filter { entry(rows, it) != null }
    }
}
