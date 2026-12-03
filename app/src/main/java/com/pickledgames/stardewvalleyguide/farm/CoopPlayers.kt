package com.pickledgames.stardewvalleyguide.farm

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/** A roster write [CoopPlayers] refused, with iOS's reason ([CoopRoster.WriteError]); nothing was written. */
class CoopWriteException(val error: CoopRoster.WriteError) : Exception("Co-op roster write refused: $error")

/**
 * A farm's co-op players, read and written: iOS `CoopPlayerService` and its reference behaviour
 * `InMemoryCoopPlayerService` (`Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift` at `034ccf35`), and the
 * shell's viewed player (`AppShellCoop.swift`, `switchPlayer` / `activePlayerDidChange`). Farm Settings' Co-op section
 * and the player switcher go through this, never the roster rows.
 *
 * The roster is farm [farmId]'s [CoopRoster.DOMAIN] rows in [store] ([CoopRoster.players] reads them); the viewed
 * player is device-local ([preference]). Every roster write is a read-modify-write under the process-wide lock of its
 * farm ([lockFor], LANES rule 2): it decides from a fresh read inside the lock, writes, then stores the farm's
 * `playerCount` through [FarmStore.updateContext] (the one farm-row write path, LANES rule 13), the roster read again
 * and [CoopPlayerCount.playerCount] applied inside that transaction to the `ctx` it hands over.
 *
 * Never a check-off: no write here sets a completion flag on a progress domain (only the roster's tombstone).
 *
 * A co-op writer looks up the viewed player at write time ([viewedPlayerId]); a screen re-keys its source on
 * [viewedPlayer] with `distinctUntilChanged`.
 */
class CoopPlayers(
        private val store: FarmStore,
        private val preference: ActivePlayerPreference,
        /** Where [viewedPlayer] is kept hot (the shell's lifecycle scope). */
        private val scope: CoroutineScope
) {
    /**
     * Farm [farmId]'s players (iOS `players()`, [CoopRoster.players]): host first, then by id. Follows the roster rows,
     * and gets the fresh roster at once after a write made through any [CoopPlayers] of this process.
     */
    fun players(farmId: Long): Flow<List<PlayerRecord>> = rosterUpdates(farmId).distinctUntilChanged()

    /**
     * The `playerId` progress rows of farm [farmId] are read and written under for the viewed player
     * ([PlayerRecord.progressPlayerId]: the host is [ProgressScope.HOST]): the stored preference when it is on the
     * roster, else the host. Distinct; a switch, an add or a remove made through any [CoopPlayers] reads at once.
     */
    fun viewedPlayer(farmId: Long): Flow<String> =
            // Not through players(): a switch publishes an unchanged roster, which must still re-read the preference.
            rosterUpdates(farmId).map { resolve(farmId, it) }.distinctUntilChanged()

    /** Every roster read of farm [farmId]: the rows' own updates and each write's [publish], not de-duplicated. */
    private fun rosterUpdates(farmId: Long): Flow<List<PlayerRecord>> = merge(
            store.progress(farmId, CoopRoster.DOMAIN).map { CoopRoster.players(farmId, it) },
            changes.filter { it.first == farmId }.map { it.second }
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val currentViewed: StateFlow<String> by lazy {
        store.currentFarm().map { it?.id }.distinctUntilChanged()
                .flatMapLatest { id -> if (id == null) flowOf(ProgressScope.HOST) else viewedPlayer(id) }
                .distinctUntilChanged()
                .stateIn(scope, SharingStarted.Eagerly, ProgressScope.HOST)
    }

    /**
     * The viewed player of the current farm, as [viewedPlayer] reads it ([ProgressScope.HOST] until the first read and
     * with no farm), keyed on the current farm's id (`distinctUntilChanged`, LANES rule 3): a day change or a rename
     * never re-emits it.
     */
    fun viewedPlayer(): StateFlow<String> = currentViewed

    /** The viewed player's progress `playerId` on farm [farmId], read fresh now: what a co-op write uses. */
    suspend fun viewedPlayerId(farmId: Long): String = resolve(farmId, roster(farmId))

    /**
     * Adds a farmhand named [name] (trimmed; empty is allowed) under a new id ([PlayerRecord.newFarmhandId]), with no
     * `uniqueMultiplayerID` (iOS `addPlayer(named:)`). Throws [CoopWriteException] when [CoopRoster.checkAdd] refuses.
     */
    suspend fun addPlayer(farmId: Long, name: String): PlayerRecord {
        val record = PlayerRecord(id = PlayerRecord.newFarmhandId(), name = name.trim())
        addPlayer(farmId, record)
        return record
    }

    /**
     * Adds [record] as given (a save import, sprint 6b, names the id and the `uniqueMultiplayerID`), through
     * [CoopRoster.checkAdd] on the rows read inside the lock. Throws [CoopWriteException] when it refuses.
     */
    suspend fun addPlayer(farmId: Long, record: PlayerRecord) {
        rosterWrite(farmId) { rows ->
            CoopRoster.checkAdd(record, farmId, rows)?.let { throw CoopWriteException(it) }
            store.setText(farmId, CoopRoster.DOMAIN, record.id, CoopRoster.encode(record))
        }
    }

    /** Renames live player [id] (the host too) to [name], trimmed; the record keeps its id. [CoopRoster.WriteError.UNKNOWN_ID] otherwise. */
    suspend fun renamePlayer(farmId: Long, id: String, name: String) {
        rosterWrite(farmId) { rows ->
            val record = CoopRoster.players(farmId, rows).firstOrNull { it.id == id }
                    ?: throw CoopWriteException(CoopRoster.WriteError.UNKNOWN_ID)
            store.setText(farmId, CoopRoster.DOMAIN, id, CoopRoster.encode(record.copy(name = name.trim())))
        }
    }

    /**
     * Removes farmhand [id] (iOS `removePlayer`): one transaction tombstones their roster row and deletes their rows of
     * every domain ([FarmStore.deletePlayerRows]); a device viewing them views the host again. Refuses the host
     * ([CoopRoster.WriteError.REMOVING_HOST]) and an id no live player has. Returns the rows deleted.
     */
    suspend fun removePlayer(farmId: Long, id: String): Int = rosterWrite(farmId) { rows ->
        val record = CoopRoster.players(farmId, rows).firstOrNull { it.id == id }
                ?: throw CoopWriteException(CoopRoster.WriteError.UNKNOWN_ID)
        if (record.isHost) throw CoopWriteException(CoopRoster.WriteError.REMOVING_HOST)
        val deleted = store.deletePlayerRows(farmId, id) ?: throw CoopWriteException(CoopRoster.WriteError.REMOVING_HOST)
        if (preference.storedPlayerId(farmId) == id) preference.set(farmId, null)
        deleted
    }

    /**
     * Views player [id] of farm [farmId] on this device (iOS `setActivePlayer`; the host is stored as no preference).
     * An id not on the roster (removed meanwhile) changes nothing and returns false (iOS `switchPlayer`). Never a
     * check-off.
     */
    suspend fun setViewedPlayer(farmId: Long, id: String): Boolean = lockFor(farmId).withLock {
        val record = CoopRoster.players(farmId, store.rows(farmId, CoopRoster.DOMAIN)).firstOrNull { it.id == id }
                ?: return@withLock false
        preference.set(farmId, if (record.isHost) null else id)
        publish(farmId)
        true
    }

    /**
     * Whether any roster player has completed [id] of [domain] (iOS `anyPlayerHasCompleted`: world-state gates such as
     * the Raccoon's Giant Stump). A single-player farm reads the viewed player's row; otherwise any roster player's,
     * at most `CoopRoster.ROW_LIMIT + 1` players.
     */
    suspend fun anyPlayerHasCompleted(farmId: Long, domain: String, id: String): Boolean {
        val roster = roster(farmId).take(CoopRoster.ROW_LIMIT + 1)
        if (roster.size <= 1) return store.slots(farmId, domain, id, resolve(farmId, roster)).completed
        return roster.any { store.slots(farmId, domain, id, PlayerRecord.progressPlayerId(it.id, farmId)).completed }
    }

    /**
     * One roster write: under farm [farmId]'s lock, [write] decides from the roster rows read fresh inside it; then the
     * farm's `playerCount` follows the new roster inside the farm-row transaction, and every [players] reader gets the
     * new roster. A refused write ([write] throws) writes nothing else.
     */
    private suspend fun <T> rosterWrite(farmId: Long, write: suspend (Map<String, TrackerSlots>) -> T): T =
            lockFor(farmId).withLock {
                val rows = store.rows(farmId, CoopRoster.DOMAIN)
                val before = CoopRoster.players(farmId, rows).size
                val result = write(rows)
                store.updateContext(farmId) { ctx ->
                    // Blocking, on the transaction's connection: the roster as committed, the count from this ctx.
                    val players = CoopRoster.players(farmId, store.rowsNow(farmId, CoopRoster.DOMAIN)).size
                    ctx.copy(playerCount = CoopPlayerCount.playerCount(players, before, ctx.playerCount))
                }
                publish(farmId)
                result
            }

    private suspend fun roster(farmId: Long): List<PlayerRecord> =
            CoopRoster.players(farmId, store.rows(farmId, CoopRoster.DOMAIN))

    /** Hands every [players] reader of farm [farmId] the roster as stored now. */
    private suspend fun publish(farmId: Long) {
        changes.tryEmit(farmId to roster(farmId))
    }

    private fun resolve(farmId: Long, roster: List<PlayerRecord>): String =
            PlayerRecord.progressPlayerId(preference.activePlayerId(farmId, roster), farmId)

    companion object {
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** Rosters as written, by farm, from every [CoopPlayers] of the process (two tabs share them). */
        private val changes = MutableSharedFlow<Pair<Long, List<PlayerRecord>>>(extraBufferCapacity = 64)

        /** Farm [farmId]'s roster lock: process-wide, so every instance (two screens on two tabs) shares it. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }
    }
}
