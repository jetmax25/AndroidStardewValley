package com.pickledgames.stardewvalleyguide.farm

import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.database.StoreHealth
import com.pickledgames.stardewvalleyguide.database.TrackerProgressDao
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.feedback.FarmDataExport
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** A farm as the new UI sees it. */
data class StoredFarm(val id: Long, val name: String, val context: FarmContext)

/** The three independent slots of one tracker entity (iOS `TrackerProgressServiceProtocol`). */
data class TrackerSlots(val completed: Boolean = false, val intValue: Int? = null, val textValue: String? = null)

/** Test seams of [FarmStore.applyImport] (ASV-495), set through [FarmStore.importHooks]. */
internal interface ImportHooks {
    /** Before the apply's write number [index] (from 0, row writes and the context alike); a throw aborts the apply. */
    fun beforeWrite(index: Int) {}

    /** At [FarmStore.ImportWrites.checkpoint] named [point]; a test may block here, holding the open transaction. */
    fun checkpoint(point: String) {}
}

/**
 * Farms and per-farm tracker progress, as Kotlin Flows (ASV-006). The current farm is the one [SELECTED_FARM_ID]
 * names; the first farm when none is chosen.
 *
 * Progress calls take the viewing [playerId] ([ProgressScope.HOST] by default). A shared domain ([ProgressScope])
 * always reads and writes the host's row, as on iOS. Writes run on [io].
 *
 * [writes] reports check-offs and imports (ASV-603). The completion writers that report ([setCompleted],
 * [toggleCompleted], [toggleCompletedIf]) take `checkOff` (false for an edit, which reports nothing) and
 * `completedMilestone` (the caller's, from [CommunityCenterSlots.completesBundle]; reported only on a check-on that
 * changed the flag). [setCompletedNow], the blocking edit inside [inTransaction], and the import's writers never
 * report a check-off.
 */
class FarmStore(
        private val farmDao: FarmDao,
        private val trackerDao: TrackerProgressDao,
        private val preferences: SharedPreferences,
        private val io: CoroutineDispatcher = Dispatchers.IO,
        private val clock: () -> Long = System::currentTimeMillis
) {
    private var health = StoreHealth()

    /** The app's store: [health] says whether its database is the saved one. */
    constructor(farmDao: FarmDao, trackerDao: TrackerProgressDao, preferences: SharedPreferences, health: StoreHealth) :
            this(farmDao, trackerDao, preferences) {
        this.health = health
    }

    /** True when the saved data could not be opened and this store is a throwaway one (ASV-700). */
    val loadFailed: StateFlow<Boolean> get() = health.failed

    /** True once the player has closed the alert about [loadFailed], in this process. */
    val loadFailureClosed: StateFlow<Boolean> get() = health.reportClosed

    fun closeLoadFailure() = health.closeReport()

    private val unsavedPlayerIds = ConcurrentHashMap<Long, String>()

    /** Where [ActivePlayerPreference] keeps the viewed player while [loadFailed]; null when the data is saved. */
    val unsavedPlayers: MutableMap<Long, String>? get() = unsavedPlayerIds.takeIf { health.failed.value }

    /** The current farm chosen while [loadFailed]: [SELECTED_FARM_ID] keeps naming the player's own. */
    private val unsavedSelection = MutableStateFlow(-1L)

    /**
     * Whether what is read now is the player's saved data ([StoreHealth.canUseSaved]). Work with no screen asks before
     * it writes anything made from this store.
     */
    suspend fun isSaved(): Boolean = withContext(io) { health.canUseSaved() }

    private fun selectedId(): Long =
            if (health.failed.value) unsavedSelection.value else preferences.getLong(SELECTED_FARM_ID, -1)

    private fun select(id: Long) {
        if (health.failed.value) unsavedSelection.value = id
        else preferences.edit().putLong(SELECTED_FARM_ID, id).apply()
    }

    private val reported = MutableSharedFlow<FarmWrite>(
            extraBufferCapacity = REPORT_BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /**
     * Each [FarmWrite], emitted once its transaction has committed. No replay: a write made while nothing collects is
     * not kept. Emitting never suspends or fails the writer; a collector more than [REPORT_BUFFER] behind loses the
     * oldest.
     */
    val writes: SharedFlow<FarmWrite> = reported.asSharedFlow()

    /** An action that counts for the ad quiet period but checks nothing off ([FarmWrite.QuietOnly]). */
    fun noteCheckOff() {
        reported.tryEmit(FarmWrite.QuietOnly)
    }

    /** Every farm, by id. */
    fun farms(): Flow<List<StoredFarm>> = farmDao.observeFarms().map { list ->
        list.map { StoredFarm(it.id, it.name, FarmContext.of(it)) }
    }

    /** The current farm: the one [SELECTED_FARM_ID] names, else the first; null with no farm. */
    fun currentFarm(): Flow<StoredFarm?> = combine(farms(), selectedFarmId(), unsavedSelection) { list, saved, unsaved ->
        // The farms have been read, so the database has opened or failed by now.
        val id = if (health.failed.value) unsaved else saved
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.distinctUntilChanged()

    /**
     * One element after each write to the tracker table, edits and check-offs alike (ASV-671): for a screen that reads
     * once and can stand beside a detail page that writes. Room watches the table, so another farm's write wakes it too;
     * the collector then only reads the current farm again. Nothing for what is stored already.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun currentFarmChanges(): Flow<Unit> = currentFarm().map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) emptyFlow() else trackerDao.observeRowCount(id).drop(1).map { }
    }

    /**
     * Makes the first farm when there is none (ASV-333; iOS `SDFarmService.ensureDefaultFarm`, called at launch): the
     * old app's default, "Unnamed" and [FarmType.Standard], inserted by [FarmDao.insertFirstFarmIfEmpty] (one
     * transaction, so two first-launch callers make one farm), then made the current farm. A database that
     * already holds a farm is left unchanged.
     */
    suspend fun ensureFirstFarm() {
        val id = withContext(io) { farmDao.insertFirstFarmIfEmpty(Farm(FIRST_FARM_NAME, FarmType.Standard)) } ?: return
        select(id)
    }

    /**
     * Adds a farm (iOS `SDFarmService.createFarm`): [FarmContext.NEW_FARM_DEFAULT] with [type], the [name] stored as
     * typed (a blank one shows "Unnamed Farm", `FarmDisplayName.kt`). Not the primary farm, and the current farm does
     * not change. Returns the new id.
     */
    suspend fun createFarm(name: String, type: FarmType): Long {
        val c = FarmContext.NEW_FARM_DEFAULT.copy(farmType = type)
        val farm = Farm(
                name, type, day = c.day, season = c.season.raw, year = c.year, route = c.route.raw,
                remixedBundles = c.remixedBundles, gingerIslandUnlocked = c.gingerIslandUnlocked,
                playerCount = c.playerCount, enabledPacks = c.enabledPacks
        )
        return withContext(io) { farmDao.insertFarmSuspending(farm) }
    }

    /** Saves farm [id]'s name and type only (iOS `updateFarm`); the rest of its context is untouched. */
    suspend fun updateFarm(id: Long, name: String, type: FarmType) {
        withContext(io) { farmDao.updateNameAndType(id, name, type.type) }
    }

    /**
     * Whether farm [id] of [farms] may be deleted (iOS `canDelete`, `!isPrimary`): false for the primary farm, the
     * lowest id (README decision 7), and for an id [farms] does not hold.
     */
    fun canDelete(id: Long, farms: List<StoredFarm>): Boolean =
            farms.any { it.id == id } && id != farms.minOf { it.id }

    /**
     * Deletes farm [id] and its tracker and legacy rows (iOS `deleteFarm`). Refuses the primary farm. The decision and
     * the delete are one transaction from a fresh read ([FarmDao.deleteFarmUnlessPrimary]); then, under the
     * process-wide [selectionLock], a deleted current farm hands the selection to the first remaining farm in iOS's
     * order, by name and then by id (`SDFarmService.deleteFarm`: `allSDFarms.first`, sorted by `(name, key)`; the
     * Farms list's [FarmsListModel.ORDER]), read fresh after the delete. Returns whether a farm was deleted.
     */
    suspend fun deleteFarm(id: Long): Boolean = withContext(io) {
        val primary = farmDao.deleteFarmUnlessPrimary(id) ?: return@withContext false
        selectionLock.withLock {
            if (selectedId() == id) {
                val first = farms().first().minWithOrNull(FarmsListModel.ORDER)?.id ?: primary
                select(first)
            }
        }
        true
    }

    /**
     * Makes farm [id] the current farm (iOS `switchToFarm`): writes [SELECTED_FARM_ID], which
     * [currentFarm] follows. Writes nothing when [id] is already current or names no farm (read fresh under the
     * process-wide [selectionLock], so a farm deleted meanwhile never becomes current).
     */
    suspend fun selectFarm(id: Long) {
        withContext(io) {
            selectionLock.withLock {
                val selected = selectedId()
                if (id == selected || farmDao.farmById(id) == null) return@withLock
                // No choice, or a choice that names no farm: the first farm is current (currentFarm()).
                val current = selected.takeIf { farmDao.farmById(it) != null } ?: farmDao.primaryFarmId()
                if (id == current) return@withLock
                select(id)
            }
        }
    }

    /**
     * The one write path for the farm row's context (README decision 18, LANES rule 13): [change] is applied to the
     * context read fresh inside one Room transaction ([FarmDao.updateContextAtomically]), and the result is stored
     * clamped. Every writer decides from the `ctx` it is handed, never from a context its screen drew. Returns the
     * stored context, or null when the farm is gone. Name and checklists are untouched.
     */
    suspend fun updateContext(farmId: Long, change: (FarmContext) -> FarmContext): FarmContext? =
            withContext(io) { farmDao.updateContextAtomically(farmId, change) }

    /**
     * Replaces farm [farmId]'s whole context with [context] (clamped): last write wins, so a writer that changes one
     * field uses the `updateContext(farmId) { ctx -> … }` form instead. Name and checklists are untouched.
     */
    suspend fun updateContext(farmId: Long, context: FarmContext) {
        updateContext(farmId) { context }
    }

    /**
     * "Next day" on farm [farmId] (iOS `SDFarmContextService.advanceDay`): first clears every [DailyDomains] domain's
     * completion flags for every player of the farm ([resetDailyDomains]), then stores [FarmContext.advancedOneDay]
     * of the context read fresh after the reset ([updateContext]), so a date or co-op edit made meanwhile is kept.
     * With nothing registered only the date moves. Writes nothing when the farm does not exist.
     */
    suspend fun advanceDay(farmId: Long) {
        withContext(io) { resetDailyDomains(trackerDao, farmId, DailyDomains.all, clock()) }
        updateContext(farmId) { it.advancedOneDay() }
    }

    /** Every entity of [domain] on farm [farmId] that holds a slot, by entity id. */
    fun progress(farmId: Long, domain: String, playerId: String = ProgressScope.HOST): Flow<Map<String, TrackerSlots>> =
            trackerDao.observeDomain(farmId, domain, ProgressScope.storedPlayerId(domain, playerId)).map { rows ->
                rows.associate { it.entityId to TrackerSlots(it.completed, it.intValue, it.textValue) }
            }

    /**
     * Several domains of farm [farmId] read by one query, so one Room observer (ASV-347): by domain (every one of
     * [domains], empty when it holds nothing), then by entity id, as [progress] reads each. Each domain keeps its
     * [ProgressScope]: a shared one reads the host's rows.
     */
    fun progressByDomain(
            farmId: Long, domains: Collection<String>, playerId: String = ProgressScope.HOST
    ): Flow<Map<String, Map<String, TrackerSlots>>> {
        val stored = domains.associateWith { ProgressScope.storedPlayerId(it, playerId) }
        return trackerDao.observeDomains(farmId, stored.keys.toList(), stored.values.distinct()).map { rows ->
            val byDomain = stored.keys.associateWith { LinkedHashMap<String, TrackerSlots>() }
            for (row in rows) {
                if (stored[row.domain] != row.playerId) continue
                byDomain.getValue(row.domain)[row.entityId] = TrackerSlots(row.completed, row.intValue, row.textValue)
            }
            byDomain
        }
    }

    /** The completed entity ids of [domain] on farm [farmId]. */
    fun completedIds(farmId: Long, domain: String, playerId: String = ProgressScope.HOST): Flow<Set<String>> =
            progress(farmId, domain, playerId).map { slots -> slots.filterValues { it.completed }.keys }

    suspend fun slots(farmId: Long, domain: String, entityId: String, playerId: String = ProgressScope.HOST): TrackerSlots =
            withContext(io) {
                trackerDao.find(farmId, domain, entityId, ProgressScope.storedPlayerId(domain, playerId))
                        ?.let { TrackerSlots(it.completed, it.intValue, it.textValue) } ?: TrackerSlots()
            }

    suspend fun setCompleted(
            farmId: Long, domain: String, entityId: String, done: Boolean, playerId: String = ProgressScope.HOST,
            checkOff: Boolean = true, completedMilestone: Boolean = false
    ) {
        withContext(io) {
            writeFlag(farmId, domain, entityId, playerId, checkOff, completedMilestone) { done }
        }
    }

    /** Flips the completion flag, the read and the write in one transaction; the other slots stay. */
    suspend fun toggleCompleted(
            farmId: Long, domain: String, entityId: String, playerId: String = ProgressScope.HOST,
            checkOff: Boolean = true, completedMilestone: Boolean = false
    ) {
        withContext(io) {
            writeFlag(farmId, domain, entityId, playerId, checkOff, completedMilestone) { !it }
        }
    }

    /**
     * Flips the completion flag only when [allow] passes for the flag as stored now: the read, the check and the write
     * in one transaction, so two quick taps each act on what the other wrote (ASV-347). Returns the flag as written
     * (after [writeNow]'s tombstone guard: a roster tombstone stays `true`, ASV-532), or null when [allow] refused and
     * nothing was written. The other slots stay.
     */
    suspend fun toggleCompletedIf(
            farmId: Long, domain: String, entityId: String, playerId: String = ProgressScope.HOST,
            checkOff: Boolean = true, completedMilestone: Boolean = false,
            allow: (completed: Boolean) -> Boolean
    ): Boolean? = withContext(io) {
        var allowed = false
        var before = false
        val written = writeNow(farmId, domain, entityId, playerId) { slots ->
            before = slots.completed
            allowed = allow(slots.completed)
            if (allowed) slots.copy(completed = !slots.completed) else slots
        }
        if (!allowed) return@withContext null
        if (checkOff) report(farmId, domain, entityId, playerId, before, written.completed, completedMilestone)
        written.completed
    }

    /** `null` clears the value; the other slots stay. */
    suspend fun setValue(farmId: Long, domain: String, entityId: String, value: Int?, playerId: String = ProgressScope.HOST) =
            write(farmId, domain, entityId, playerId) { it.copy(intValue = value) }

    /**
     * Sets the int slot to [change] of the value stored now (`null`: none; a `null` result clears it), the read and the
     * write in one Room transaction ([TrackerProgressDao.writeSlots]), so an import's transaction lands wholly before
     * the read or wholly after the write, never between them (ASV-549, BACKLOG 14.1.3). Returns the value written. The
     * other slots stay. [change] runs inside the transaction: it must not suspend or touch the database.
     */
    suspend fun updateValue(
            farmId: Long, domain: String, entityId: String, playerId: String = ProgressScope.HOST,
            change: (old: Int?) -> Int?
    ): Int? = withContext(io) {
        writeNow(farmId, domain, entityId, playerId) { it.copy(intValue = change(it.intValue)) }.intValue
    }

    /** `null` clears the text; the other slots stay. */
    suspend fun setText(farmId: Long, domain: String, entityId: String, text: String?, playerId: String = ProgressScope.HOST) =
            write(farmId, domain, entityId, playerId) { it.copy(textValue = text) }

    private suspend fun write(
            farmId: Long, domain: String, entityId: String, playerId: String,
            change: (TrackerProgressDao.Slots) -> TrackerProgressDao.Slots
    ) {
        withContext(io) { writeNow(farmId, domain, entityId, playerId, change) }
    }

    /**
     * A completion flag's write, blocking, outside any open transaction: [writeNow] commits it, then, for a check-off,
     * reports it. [flag] gives the new flag from the one stored.
     */
    private fun writeFlag(
            farmId: Long, domain: String, entityId: String, playerId: String,
            checkOff: Boolean, completedMilestone: Boolean, flag: (before: Boolean) -> Boolean
    ) {
        var before = false
        val written = writeNow(farmId, domain, entityId, playerId) {
            before = it.completed
            it.copy(completed = flag(it.completed))
        }
        if (checkOff) report(farmId, domain, entityId, playerId, before, written.completed, completedMilestone)
    }

    /** Emits the [FarmWrite.CheckOff] of a committed write that found the flag [before] and left it [after]. */
    private fun report(
            farmId: Long, domain: String, entityId: String, playerId: String,
            before: Boolean, after: Boolean, completedMilestone: Boolean
    ) {
        reported.tryEmit(
                FarmWrite.CheckOff(
                        farmId, domain, entityId, ProgressScope.storedPlayerId(domain, playerId),
                        checked = after,
                        changed = before != after || (after && domain == TodoStore.DOMAIN),
                        completedMilestone = completedMilestone && after && !before
                )
        )
    }

    /**
     * The one guarded row write, blocking: [write] runs it on [io], [ImportWrites]' three writers inside the import's
     * transaction. The tombstone is one-way (iOS `TrackerProgress.swift` `update`, gate N3): a removed player's roster
     * row stays completed whatever the change returns. `before` is the row as stored, read in writeSlots' transaction.
     * Returns the slots as written, after that guard (ASV-532: [toggleCompletedIf] returns the flag stored).
     */
    private fun writeNow(
            farmId: Long, domain: String, entityId: String, playerId: String,
            change: (TrackerProgressDao.Slots) -> TrackerProgressDao.Slots
    ): TrackerProgressDao.Slots {
        var written = TrackerProgressDao.Slots()
        val guarded: (TrackerProgressDao.Slots) -> TrackerProgressDao.Slots = { before ->
            val after = change(before)
            (if (CoopRoster.isTombstoneDomain(domain) && before.completed) after.copy(completed = true) else after)
                    .also { written = it }
        }
        trackerDao.writeSlots(farmId, domain, entityId, ProgressScope.storedPlayerId(domain, playerId), clock(), guarded)
        return written
    }

    /**
     * Every row of [domain] on farm [farmId] by entity id, read now and blocking (ASV-405): for a co-op roster read
     * inside a farm-row write ([updateContext]'s lambda runs in a Room transaction, where a Flow or suspend read would
     * wait for that transaction). Only the rows [domain]'s [ProgressScope] stores under [playerId] are kept.
     */
    internal fun rowsNow(farmId: Long, domain: String, playerId: String = ProgressScope.HOST): Map<String, TrackerSlots> {
        val stored = ProgressScope.storedPlayerId(domain, playerId)
        return trackerDao.rowsOfDomainNow(farmId, domain)
                .filter { it.playerId == stored }
                .associate { it.entityId to TrackerSlots(it.completed, it.intValue, it.textValue) }
    }

    /**
     * Runs [block] on [io] inside one [TrackerProgressDao.inTransaction] and returns its result: a throw rolls back
     * every write it made and is rethrown. [block] reads and writes blocking, on the transaction's connection
     * ([rowsNow], [setTextNow], [setCompletedNow], [updateContextNow]); it must not suspend or hand database work to another thread.
     * Room's one writer orders it against every other transaction, a save import's ([applyImport]) included (ASV-549,
     * BACKLOG 14.1.4: [CoopPlayers.addPlayer]).
     */
    internal suspend fun <T> inTransaction(block: () -> T): T = withContext(io) {
        var result: Result<T>? = null
        trackerDao.inTransaction { result = Result.success(block()) }
        result!!.getOrThrow()
    }

    /** Everything saved, for a feedback submission (ASV-711), read in one transaction. Changes nothing. */
    suspend fun exportFarmData(): FarmDataExport = inTransaction {
        val farms = farmDao.allFarms()
        // As [currentFarm]: the chosen one, else the first.
        val current = selectedId().let { chosen -> farms.firstOrNull { it.id == chosen } } ?: farms.firstOrNull()
        FarmDataExport(
                currentFarmId = current?.id,
                farms = farms.map {
                    FarmDataExport.FarmRecord(it, trackerDao.allRows(it.id), trackerDao.legacyRows(it.id))
                },
                isUnsaved = health.failed.value
        )
    }

    /** [setText], blocking, for a write inside [inTransaction]: the same tombstone-guarded row write. */
    internal fun setTextNow(farmId: Long, domain: String, entityId: String, text: String?, playerId: String = ProgressScope.HOST) {
        writeNow(farmId, domain, entityId, playerId) { it.copy(textValue = text) }
    }

    /**
     * [setCompleted] as an edit, blocking, for a write inside [inTransaction]: the same tombstone-guarded row write.
     * Never a check-off: nothing is reported on [writes].
     */
    internal fun setCompletedNow(
            farmId: Long, domain: String, entityId: String, done: Boolean, playerId: String = ProgressScope.HOST
    ) {
        writeNow(farmId, domain, entityId, playerId) { it.copy(completed = done) }
    }

    /**
     * [updateContext], blocking, for a write inside [inTransaction]: it joins the open transaction, so [change]'s `ctx`
     * is read on the transaction's connection. Null when the farm is gone.
     */
    internal fun updateContextNow(farmId: Long, change: (FarmContext) -> FarmContext): FarmContext? =
            farmDao.updateContextAtomically(farmId, change)

    /** [rowsNow] on [io]. */
    internal suspend fun rows(farmId: Long, domain: String, playerId: String = ProgressScope.HOST): Map<String, TrackerSlots> =
            withContext(io) { rowsNow(farmId, domain, playerId) }

    /**
     * Removes farmhand [playerId] from farm [farmId]'s rows (ASV-405; iOS `removePlayer`): in one transaction, tombstones
     * their `coopPlayer` row ([CoopRoster.DOMAIN], completed = removed; its text stays) and deletes every row they own,
     * every domain. Refuses the host ([ProgressScope.HOST] or [PlayerRecord.hostId]): returns null and writes nothing.
     * Otherwise returns the rows deleted (the tombstone not counted). Internal: only [CoopPlayers.removePlayer] calls
     * it, after checking the player is on the roster (it would tombstone any other id too).
     */
    internal suspend fun deletePlayerRows(farmId: Long, playerId: String): Int? {
        if (playerId == ProgressScope.HOST || playerId == PlayerRecord.hostId(farmId)) return null
        return withContext(io) {
            var deleted = 0
            trackerDao.inTransaction {
                trackerDao.writeSlots(farmId, CoopRoster.DOMAIN, playerId, ProgressScope.HOST, clock()) {
                    it.copy(completed = true)
                }
                deleted = trackerDao.deletePlayerRows(farmId, playerId)
            }
            deleted
        }
    }

    /**
     * A save import's writes to farm [farmId], all or nothing (ASV-495; iOS `SaveImportApplier.apply`: one save,
     * `context.rollback()` on a throw). [block] runs on [io] inside **one** [TrackerProgressDao.inTransaction]: every
     * write it makes through [ImportWrites] commits together, and a throw anywhere in it (a write's or the block's own)
     * rolls every one of them back and is rethrown.
     *
     * Room has one writer connection, so while the import's transaction is open every other farm-row write
     * ([updateContext]: Farm Settings, Next day, the co-op player count) and every other tracker write waits for it, and
     * lands wholly before or wholly after the import. There is no separate lock.
     *
     * Writes are sets, never toggles. Each names the player it writes for ([ProgressScope.HOST] by default): the
     * import's own ids, or `CoopPlayers.viewedPlayerId(farmId)` read before the apply, never a screen's drawn state.
     * [block] must not suspend or hand database work to another thread: that work would wait for this transaction.
     */
    suspend fun applyImport(farmId: Long, block: ImportWrites.() -> Unit) {
        withContext(io) {
            val writes = ImportWrites(farmId, importHooks)
            try {
                trackerDao.inTransaction { writes.block() }
            } finally {
                writes.closed = true
            }
            reported.tryEmit(FarmWrite.Imported(farmId))
        }
    }

    /**
     * The writes of one [applyImport], usable only inside its block (a call after the block returns throws). Every
     * call is blocking and runs on the import's transaction's connection, so [rows] sees the block's own earlier
     * writes. The three row writers go through the same tombstone-guarded write as [setCompleted], [setValue] and
     * [setText] (ASV-405): an import never clears a removed player's `coopPlayer` tombstone.
     */
    inner class ImportWrites internal constructor(
            /** The farm every write goes to. */
            val farmId: Long,
            private val hooks: ImportHooks?
    ) {
        internal var closed = false
        private var writes = 0

        /** Sets entity [entityId] of [domain] completed or not; the other slots stay. */
        fun setCompleted(domain: String, entityId: String, done: Boolean, playerId: String = ProgressScope.HOST) =
                rowWrite(domain, entityId, playerId) { it.copy(completed = done) }

        /** Sets the int slot (`null` clears it); the other slots stay. */
        fun setValue(domain: String, entityId: String, value: Int?, playerId: String = ProgressScope.HOST) =
                rowWrite(domain, entityId, playerId) { it.copy(intValue = value) }

        /** Sets the text slot (`null` clears it); the other slots stay. */
        fun setText(domain: String, entityId: String, text: String?, playerId: String = ProgressScope.HOST) =
                rowWrite(domain, entityId, playerId) { it.copy(textValue = text) }

        /**
         * The farm row's context through its one write path ([FarmDao.updateContextAtomically], LANES rule 13): called
         * on the import's thread, it joins the open transaction as a nested one, so [change]'s `ctx` is read fresh on
         * the transaction's connection. Returns the stored context, or null when the farm is gone.
         */
        fun updateContext(change: (FarmContext) -> FarmContext): FarmContext? {
            beforeWrite()
            return farmDao.updateContextAtomically(farmId, change)
        }

        /**
         * Every row of [domain] stored for [playerId] (by its [ProgressScope]), by entity id: read now and blocking, on
         * the transaction's connection ([rowsNow]), so it includes this block's own earlier writes.
         */
        fun rows(domain: String, playerId: String = ProgressScope.HOST): Map<String, TrackerSlots> {
            checkOpen()
            return rowsNow(farmId, domain, playerId)
        }

        /** A named point in the block, where a test's [ImportHooks.checkpoint] may hold it. Does nothing in the app. */
        fun checkpoint(point: String) {
            checkOpen()
            hooks?.checkpoint(point)
        }

        private fun rowWrite(
                domain: String, entityId: String, playerId: String,
                change: (TrackerProgressDao.Slots) -> TrackerProgressDao.Slots
        ) {
            beforeWrite()
            writeNow(farmId, domain, entityId, playerId, change)
        }

        private fun beforeWrite() {
            checkOpen()
            hooks?.beforeWrite(writes++)
        }

        private fun checkOpen() = check(!closed) { "ImportWrites is used only inside its applyImport block" }
    }

    /** Test seams of [applyImport] (ASV-495); null in the app. */
    @VisibleForTesting
    internal var importHooks: ImportHooks? = null

    private fun selectedFarmId(): Flow<Long> = callbackFlow {
        val key = SELECTED_FARM_ID
        trySend(preferences.getLong(key, -1))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, changed ->
            if (changed == key) trySend(prefs.getLong(key, -1))
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    companion object {
        /**
         * The preference key of the current farm's id, in `StardewApp.PREFS`. The shipped app wrote it under this name
         * (it was built from the old `FarmRepository` class name). Persisted: never change it.
         */
        const val SELECTED_FARM_ID = "FarmRepository_SELECTED_FARM_ID"

        /** The stored name of the first farm, as the old screens' first load names it ("Unnamed Farm" on screen). */
        const val FIRST_FARM_NAME = "Unnamed"

        /** How far behind a [writes] collector may fall before the oldest report is dropped. */
        private const val REPORT_BUFFER = 256

        /**
         * Guards the read-modify-write of [SELECTED_FARM_ID] ([selectFarm], [deleteFarm]'s hand-over):
         * process-wide, so every `FarmStore` instance shares it (LANES rule 2).
         */
        private val selectionLock = Mutex()
    }
}
