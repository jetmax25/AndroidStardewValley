package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The heart events farm [farmId] has seen, as [playerId] sees them: iOS `FarmProgressServiceProtocol`'s
 * `isVillagerEventCompleted(id:)` / `toggleVillagerEvent(id:)` at `034ccf35`, over [FarmStore].
 *
 * Stored as a check-off: domain [TrackerDomains.VILLAGER_EVENT_IDS] (per-player), entity id = the event id as a decimal
 * string (`"133"`), the completion flag. Unseen clears the flag; no other slot is ever written.
 */
class HeartEventProgress(
        private val store: FarmStore,
        private val farmId: Long,
        private val playerId: String = ProgressScope.HOST
) {

    /** Every event id seen. Entity ids that are not a decimal number are ignored. */
    fun seenIds(): Flow<Set<Int>> =
            store.completedIds(farmId, TrackerDomains.VILLAGER_EVENT_IDS, playerId)
                    .map { ids -> ids.mapNotNullTo(HashSet()) { it.toIntOrNull() } }
                    .distinctUntilChanged()

    fun isSeen(eventId: Int): Flow<Boolean> = seenIds().map { eventId in it }.distinctUntilChanged()

    suspend fun setSeen(eventId: Int, seen: Boolean) =
            store.setCompleted(farmId, TrackerDomains.VILLAGER_EVENT_IDS, entityId(eventId), seen, playerId)

    /** Flips [eventId]'s seen flag; returns the new state. */
    suspend fun toggle(eventId: Int): Boolean = toggleLock.withLock {
        val seen = !store.slots(farmId, TrackerDomains.VILLAGER_EVENT_IDS, entityId(eventId), playerId).completed
        setSeen(eventId, seen)
        seen
    }

    companion object {
        /** The entity id an event is stored under. Persisted: never change it. */
        fun entityId(eventId: Int): String = eventId.toString()

        /** iOS toggles on the main actor; this keeps the read-then-write from interleaving. */
        private val toggleLock = Mutex()
    }
}
