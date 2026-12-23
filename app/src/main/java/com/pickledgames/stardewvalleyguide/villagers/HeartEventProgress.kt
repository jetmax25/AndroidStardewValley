package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock

/**
 * The heart events farm [farmId] has seen, as [playerId] sees them: iOS `FarmProgressServiceProtocol`'s
 * `isVillagerEventCompleted(id:)` / `toggleVillagerEvent(id:)` at `034ccf35`, over [FarmStore].
 *
 * Stored as a check-off: domain [TrackerDomains.VILLAGER_EVENT_IDS] (per-player), entity id = the event id as a decimal
 * string (`"133"`), the completion flag. Unseen clears the flag; no other slot is ever written.
 *
 * Co-op (ASV-411): reads are [playerId]'s; a write lands on the player [writePlayer] names when it runs (a co-op screen
 * passes `CoopPlayers.viewedPlayerId(farmId)`), never a player captured when this was built. There is no default write
 * player (ASV-534): a caller that only reads takes [readOnly], whose writes throw.
 */
class HeartEventProgress(
        private val store: FarmStore,
        private val farmId: Long,
        private val playerId: String = ProgressScope.HOST,
        private val writePlayer: suspend () -> String
) {

    /** Every event id seen. Entity ids that are not a decimal number are ignored. */
    fun seenIds(): Flow<Set<Int>> =
            store.completedIds(farmId, TrackerDomains.VILLAGER_EVENT_IDS, playerId)
                    .map { ids -> ids.mapNotNullTo(HashSet()) { it.toIntOrNull() } }
                    .distinctUntilChanged()

    fun isSeen(eventId: Int): Flow<Boolean> = seenIds().map { eventId in it }.distinctUntilChanged()

    /** A check-off, as [toggle] and [toggleIf] are. */
    suspend fun setSeen(eventId: Int, seen: Boolean) =
            store.setCompleted(farmId, TrackerDomains.VILLAGER_EVENT_IDS, entityId(eventId), seen, writePlayer())

    /**
     * Flips [eventId]'s seen flag; returns the new state. Ungated, so it reads no spouse and takes no lock: the read
     * and the write are one transaction ([FarmStore.toggleCompletedIf]).
     */
    suspend fun toggle(eventId: Int): Boolean = checkNotNull(
            store.toggleCompletedIf(farmId, TrackerDomains.VILLAGER_EVENT_IDS, entityId(eventId), writePlayer()) { true }
    )

    /**
     * Flips [eventId]'s seen flag when [allow] passes for the flag as stored now and for the spouse of the player the
     * write lands on; returns the new state, or null when [allow] refused. iOS reads the spouse and toggles for one
     * player in one main-actor turn (`EventsViewModel.swift` `toggle`, `canTick`; `farmhandID()` resolves both). Here
     * the write player is resolved once; its spouse row is read fresh and the flag flipped under
     * [FriendshipProgress.lockFor] (farm, that player), so a partner change cannot land between them; the flag's read,
     * check and write are one transaction ([FarmStore.toggleCompletedIf], ASV-347), so a second tap reads what the
     * first one wrote (ASV-533).
     */
    suspend fun toggleIf(eventId: Int, allow: (seen: Boolean, spouseId: String?) -> Boolean): Boolean? {
        val player = writePlayer()
        return FriendshipProgress.lockFor(farmId, player).withLock {
            val spouse = store.slots(farmId, TrackerDomains.SPOUSE, FriendshipProgress.SPOUSE_ENTRY_ID, player).textValue
            store.toggleCompletedIf(farmId, TrackerDomains.VILLAGER_EVENT_IDS, entityId(eventId), player) { seen ->
                allow(seen, spouse)
            }
        }
    }

    companion object {
        /** The entity id an event is stored under. Persisted: never change it. */
        fun entityId(eventId: Int): String = eventId.toString()

        /**
         * Farm [farmId]'s seen heart events as [playerId] sees them, for a caller that never writes (ASV-534): every
         * write throws [IllegalStateException] before it touches the store.
         */
        fun readOnly(store: FarmStore, farmId: Long, playerId: String = ProgressScope.HOST): HeartEventProgress =
                HeartEventProgress(store, farmId, playerId) { FriendshipProgress.readOnlyWrite("HeartEventProgress", farmId, playerId) }

        /** The seen event ids in one read of the domain's slots (as [seenIds] reads them). */
        fun seenIds(slots: Map<String, TrackerSlots>): Set<Int> =
                slots.mapNotNullTo(HashSet()) { (id, slot) -> if (slot.completed) id.toIntOrNull() else null }
    }
}
