package com.pickledgames.stardewvalleyguide.farm

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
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
 * and [CoopPlayerCount.playerCount] applied inside that transaction to the `ctx` it hands over. [addPlayer] also makes
 * its read, check and writes one Room transaction, which orders it against a save import's (ASV-549).
 *
 * Never a check-off: no write here sets a completion flag on a progress domain (only the roster's tombstone).
 *
 * A co-op writer looks up the viewed player at write time ([viewedPlayerId]`(farmId)`), never from a read's value; a
 * screen re-keys its source on the farm's own `viewedPlayer(farmId)` with `distinctUntilChanged`. Screens go through
 * the one helper `ChecklistPlayer` (ASV-496).
 */
class CoopPlayers(
        private val store: FarmStore,
        private val preference: ActivePlayerPreference,
        /** Where [viewedPlayer] is kept hot (the shell's lifecycle scope). */
        private val scope: CoroutineScope
) {
    /**
     * Farm [farmId]'s players (iOS `players()`, [CoopRoster.players]): host first, then by id. Follows the roster rows,
     * and gets the fresh roster at once after a write made through any [CoopPlayers] of this process. Cold; never uses
     * [scope], so it keeps working after that scope's activity is gone (a holder keeps the first instance, ASV-496).
     */
    fun players(farmId: Long): Flow<List<PlayerRecord>> = rosterUpdates(farmId).distinctUntilChanged()

    /**
     * The `playerId` progress rows of farm [farmId] are read and written under for the viewed player
     * ([PlayerRecord.progressPlayerId]: the host is [ProgressScope.HOST]): the stored preference when it is on the
     * roster, else the host. Distinct; a switch, an add or a remove made through any [CoopPlayers] reads at once.
     * Cold; never uses [scope], so it keeps working after that scope's activity is gone (a holder keeps the first
     * instance across a recreation, ASV-496): keep it so.
     */
    fun viewedPlayer(farmId: Long): Flow<String> =
            // Not through players(): a switch publishes an unchanged roster, which must still re-read the preference.
            rosterUpdates(farmId).map { resolve(farmId, it) }.distinctUntilChanged()

    /** Every roster read of farm [farmId]: the rows' own updates and each write's [publish], not de-duplicated. */
    private fun rosterUpdates(farmId: Long): Flow<List<PlayerRecord>> = merge(
            store.progress(farmId, CoopRoster.DOMAIN).map { CoopRoster.players(farmId, it) },
            changes.filter { it.first == farmId }.map { it.second }
    )

    /** The viewed player of one farm, as read at one moment: what seeds [viewedPlayer] before the shell's first frame. */
    data class Viewed(val farmId: Long?, val playerId: String)

    private var currentViewed: StateFlow<String>? = null

    /**
     * The viewed player of the current farm as a progress `playerId` (as [viewedPlayer] of that farm reads it), keyed
     * on the current farm's id (`distinctUntilChanged`, LANES rule 3): a day change or a rename never re-emits it. For
     * the shell's bar switcher only (the tab-pop watch reads [viewedPlayer]`(farmId)`, ASV-547): it is kept hot in
     * [scope] and freezes when that activity is recreated. A screen reads the farm's own `viewedPlayer(farmId)` and a
     * write calls [viewedPlayerId]`(farmId)` at write time, both through `ChecklistPlayer` (ASV-496); never this
     * flow's value.
     *
     * One flow per instance, made by the first call; that call's [seed] ([currentViewed], read before the first frame)
     * is its first value, so a re-created shell views the farmhand from its first frame. Without a seed it starts as
     * [ProgressScope.HOST] until the first read. After a farm switch it reads [ProgressScope.HOST] until the new farm's
     * read lands, never the previous farm's player. With no farm, [ProgressScope.HOST].
     */
    @Synchronized
    fun viewedPlayer(seed: Viewed? = null): StateFlow<String> =
            currentViewed ?: buildViewed(seed).also { currentViewed = it }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun buildViewed(seed: Viewed?): StateFlow<String> {
        val initial = seed?.playerId ?: ProgressScope.HOST
        var firstFarm = true
        return store.currentFarm().map { it?.id }.distinctUntilChanged()
                .flatMapLatest { id ->
                    // The seed belongs to its own farm, and only until the first read of it; another farm starts as
                    // the host, never with the previous farm's player.
                    val start = if (firstFarm && seed != null && seed.farmId == id) seed.playerId else ProgressScope.HOST
                    firstFarm = false
                    if (id == null) flowOf(ProgressScope.HOST) else viewedPlayer(id).onStart { emit(start) }
                }
                .distinctUntilChanged()
                .stateIn(scope, SharingStarted.Eagerly, initial)
    }

    /** The current farm and its viewed player, read fresh now (the seed for [viewedPlayer]). */
    suspend fun currentViewed(): Viewed {
        val farmId = store.currentFarm().first()?.id
        return Viewed(farmId, farmId?.let { viewedPlayerId(it) } ?: ProgressScope.HOST)
    }

    /**
     * The viewed player's progress `playerId` on farm [farmId], read fresh now: [ProgressScope.HOST] (`""`) for the
     * host, else the farmhand's record id. A co-op write passes it as the store's `playerId` at write time (a shared
     * domain still stores under the host, [ProgressScope.storedPlayerId]). Never uses [scope], so it works after that
     * scope's activity is gone (a holder keeps the first instance across a recreation, ASV-496): keep it so.
     */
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
     * [CoopRoster.checkAdd]. Throws [CoopWriteException] when it refuses, having written nothing.
     *
     * Under the lock, and the roster read, [CoopRoster.checkAdd], the row write and the `playerCount` write are one
     * Room transaction ([FarmStore.inTransaction]; ASV-549, BACKLOG 14.1.4): a save import adds farmhands inside its own
     * transaction without the lock (its block cannot suspend), so only the transaction orders the two. The import
     * commits wholly before the read (the add then sees its farmhands and refuses past [CoopRoster.ROW_LIMIT]) or waits
     * until the add has committed (the import's own `checkAdd` then refuses), so the live farmhands never pass the limit.
     */
    suspend fun addPlayer(farmId: Long, record: PlayerRecord) {
        lockFor(farmId).withLock {
            store.inTransaction {
                val rows = store.rowsNow(farmId, CoopRoster.DOMAIN)
                val before = CoopRoster.players(farmId, rows).size
                CoopRoster.checkAdd(record, farmId, rows)?.let { throw CoopWriteException(it) }
                store.setTextNow(farmId, CoopRoster.DOMAIN, record.id, CoopRoster.encode(record))
                store.updateContextNow(farmId) { ctx ->
                    val players = CoopRoster.players(farmId, store.rowsNow(farmId, CoopRoster.DOMAIN)).size
                    ctx.copy(playerCount = CoopPlayerCount.playerCount(players, before, ctx.playerCount))
                }
            }
            publish(farmId)
        }
    }

    /**
     * Renames live player [id] (the host too) to [name], trimmed; the record keeps its id.
     * [CoopRoster.WriteError.UNKNOWN_ID] for an id no live player has; [CoopRoster.WriteError.SECOND_HOST] for an
     * `isHost` record off the derived host id ([PlayerRecord.hostId]), as iOS's app service refuses it
     * (`SDCoopPlayerService.renamePlayer` at `034ccf35`; ASV-532). Decided from the rows read inside the lock; a refused
     * rename writes nothing.
     */
    suspend fun renamePlayer(farmId: Long, id: String, name: String) {
        rosterWrite(farmId) { rows ->
            val record = CoopRoster.players(farmId, rows).firstOrNull { it.id == id }
                    ?: throw CoopWriteException(CoopRoster.WriteError.UNKNOWN_ID)
            if (record.isHost && id != PlayerRecord.hostId(farmId)) {
                throw CoopWriteException(CoopRoster.WriteError.SECOND_HOST)
            }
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

    /**
     * The viewed player's progress `playerId`: the preference resolved against [roster], then looked up in it, so any
     * `isHost` record reads the host's rows (the record form of [PlayerRecord.progressPlayerId]; iOS
     * `SDTrackerProgressService.farmhandID()` `.active` at `034ccf35`, ASV-532). An id the roster lacks (only the
     * derived host, when no host row is listed) takes the id form.
     */
    private fun resolve(farmId: Long, roster: List<PlayerRecord>): String {
        val id = preference.activePlayerId(farmId, roster)
        val record = roster.firstOrNull { it.id == id } ?: return PlayerRecord.progressPlayerId(id, farmId)
        return PlayerRecord.progressPlayerId(record, farmId)
    }

    companion object {
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /**
         * Rosters as written, by farm, from every [CoopPlayers] of the process (two tabs share them). Each element is a
         * whole snapshot, so a reader more than 64 behind loses only older snapshots: [publish]'s `tryEmit` never fails
         * and never drops the newest.
         */
        private val changes = MutableSharedFlow<Pair<Long, List<PlayerRecord>>>(
                extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST
        )

        /** Farm [farmId]'s roster lock: process-wide, so every instance (two screens on two tabs) shares it. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }
    }
}
