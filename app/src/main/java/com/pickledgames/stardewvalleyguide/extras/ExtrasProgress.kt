package com.pickledgames.stardewvalleyguide.extras

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The extras tracker domains (ASV-256): iOS `TrackerDomain.bookRead`, `.raccoonRequest`, `.fishPond`
 * (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasProgress.swift:5-21` at `034ccf35`). Raw values are persisted in
 * `tracker_progress.domain`: never change one. [ProgressScope] already classifies them (`bookRead` per-player; the
 * other two shared).
 */
object ExtrasDomains {
    /** A completion flag per `Books.json` id (`"price-catalogue"`), never an item id. */
    const val BOOK_READ = "bookRead"

    /** A completion flag per request id `"1"`…`"5"`; the `repeat` row has none. */
    const val RACCOON_REQUEST = "raccoonRequest"

    /**
     * An int per `FishPonds.json` id (`"goby"`): the pond's capacity; no value = no pond. An edit, never a check-off:
     * no completion flag is ever written here.
     */
    const val FISH_POND = "fishPond"
}

/**
 * Books read, raccoon requests done and fish ponds on farm [farmId], as [playerId] sees it (iOS `ExtrasProgress`,
 * `ExtrasProgress.swift:23-55`), over [FarmStore]. The only check-offs are [toggleRead] and [toggleRequest]; a pond's
 * capacity is an edit ([setCapacity] writes the int slot only). Reading never writes.
 *
 * Books are per-player: on the Books screens (ASV-412) [playerId] is the viewed player the reads show, and a write goes
 * through [forWrite], which asks [writer] for the player viewed when the write runs. Raccoon requests and fish ponds
 * are shared ([ProgressScope]): stored under the host whoever is viewed.
 */
class ExtrasProgress(
    private val store: FarmStore,
    /** The farm: `RaccoonSource.lockFor`'s and `FishPondSource.lockFor`'s key. */
    internal val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
    /** Who a write lands on, asked at write time ([forWrite]); null writes as [playerId]. */
    private val writer: ChecklistPlayer? = null,
) {
    /**
     * This farm's flags as the player viewed **now** holds them ([ChecklistPlayer.forWrite], iOS `farmhandID()` at
     * write time): what a write's fresh read and the write itself use. This one with no [writer].
     */
    suspend fun forWrite(): ExtrasProgress = writer?.let { ExtrasProgress(store, farmId, it.forWrite(farmId)) } ?: this

    /** Every book id read. */
    fun readIds(): Flow<Set<String>> =
        store.completedIds(farmId, ExtrasDomains.BOOK_READ, playerId).distinctUntilChanged()

    fun isRead(bookId: String): Flow<Boolean> = readIds().map { bookId in it }.distinctUntilChanged()

    /** A check-off. */
    suspend fun toggleRead(bookId: String) =
        store.toggleCompleted(farmId, ExtrasDomains.BOOK_READ, bookId, playerId)

    /** Every request id done. */
    fun doneRequestIds(): Flow<Set<String>> =
        store.completedIds(farmId, ExtrasDomains.RACCOON_REQUEST, playerId).distinctUntilChanged()

    fun isRequestDone(requestId: String): Flow<Boolean> =
        doneRequestIds().map { requestId in it }.distinctUntilChanged()

    /** A check-off. */
    suspend fun toggleRequest(requestId: String) =
        store.toggleCompleted(farmId, ExtrasDomains.RACCOON_REQUEST, requestId, playerId)

    /** Every pond's capacity, by pond id; a pond with no value is absent. */
    fun capacities(): Flow<Map<String, Int>> =
        store.progress(farmId, ExtrasDomains.FISH_POND, playerId)
            .map { slots -> slots.mapNotNull { (id, slot) -> slot.intValue?.let { id to it } }.toMap() }
            .distinctUntilChanged()

    /** [pondId]'s capacity; null = no pond. */
    fun capacity(pondId: String): Flow<Int?> = capacities().map { it[pondId] }.distinctUntilChanged()

    /** Adds, changes or (null) removes a pond: an edit, never a check-off. */
    suspend fun setCapacity(pondId: String, capacity: Int?) =
        store.setValue(farmId, ExtrasDomains.FISH_POND, pondId, capacity, playerId)

    companion object {
        /**
         * The current farm's flags as [player] views them ([ChecklistPlayer.keys]: re-made on a farm switch or a player
         * switch, never on a day change), writing through [forWrite]; null with no farm.
         */
        fun forCurrentFarm(store: FarmStore, player: ChecklistPlayer): Flow<ExtrasProgress?> =
            player.keys(store).map { key -> key?.let { ExtrasProgress(store, it.farmId, it.playerId, player) } }
    }
}
