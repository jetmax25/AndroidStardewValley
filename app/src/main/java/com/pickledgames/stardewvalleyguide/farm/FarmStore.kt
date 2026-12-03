package com.pickledgames.stardewvalleyguide.farm

import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.database.TrackerProgressDao
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A farm as the new UI sees it. */
data class StoredFarm(val id: Long, val name: String, val context: FarmContext)

/** The three independent slots of one tracker entity (iOS `TrackerProgressServiceProtocol`). */
data class TrackerSlots(val completed: Boolean = false, val intValue: Int? = null, val textValue: String? = null)

/**
 * Farms and per-farm tracker progress for the new (Compose) UI, as Kotlin Flows (ASV-006). Named to avoid the old
 * screens' `FarmRepository`; both read and write the same tables, and the current farm is the old screens' choice
 * ([FarmRepository.SELECTED_FARM_ID]; the first farm when none is chosen).
 *
 * Progress calls take the viewing [playerId] ([ProgressScope.HOST] by default). A shared domain ([ProgressScope])
 * always reads and writes the host's row, as on iOS. Writes run on [io].
 */
class FarmStore(
        private val farmDao: FarmDao,
        private val trackerDao: TrackerProgressDao,
        private val preferences: SharedPreferences,
        private val io: CoroutineDispatcher = Dispatchers.IO,
        private val clock: () -> Long = System::currentTimeMillis
) {
    /** Every farm, by id. */
    fun farms(): Flow<List<StoredFarm>> = farmDao.observeFarms().map { list ->
        list.map { StoredFarm(it.id, it.name, FarmContext.of(it)) }
    }

    /** The current farm: the one [FarmRepository.SELECTED_FARM_ID] names, else the first; null with no farm. */
    fun currentFarm(): Flow<StoredFarm?> = combine(farms(), selectedFarmId()) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.distinctUntilChanged()

    /**
     * Makes the first farm when there is none (ASV-333; iOS `SDFarmService.ensureDefaultFarm`, called at launch): the
     * old app's default, "Unnamed" and [FarmType.Standard], inserted by [FarmDao.insertFirstFarmIfEmpty] (one
     * transaction, so the old screens' first load cannot make a second), then made the current farm. A database that
     * already holds a farm is left unchanged.
     */
    suspend fun ensureFirstFarm() {
        val id = withContext(io) { farmDao.insertFirstFarmIfEmpty(Farm(FIRST_FARM_NAME, FarmType.Standard)) } ?: return
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).apply()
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
     * process-wide [selectionLock], a deleted current farm hands the selection to the first remaining farm (the
     * primary). Returns whether a farm was deleted.
     */
    suspend fun deleteFarm(id: Long): Boolean = withContext(io) {
        val primary = farmDao.deleteFarmUnlessPrimary(id) ?: return@withContext false
        selectionLock.withLock {
            if (preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1) == id) {
                preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, primary).apply()
            }
        }
        true
    }

    /**
     * Makes farm [id] the current farm (iOS `switchToFarm`): writes [FarmRepository.SELECTED_FARM_ID], which
     * [currentFarm] follows. Writes nothing when [id] is already current or names no farm (read fresh under the
     * process-wide [selectionLock], so a farm deleted meanwhile never becomes current).
     */
    suspend fun selectFarm(id: Long) {
        withContext(io) {
            selectionLock.withLock {
                val selected = preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1)
                if (id == selected || farmDao.farmById(id) == null) return@withLock
                // No choice, or a choice that names no farm: the first farm is current (currentFarm()).
                val current = selected.takeIf { farmDao.farmById(it) != null } ?: farmDao.primaryFarmId()
                if (id == current) return@withLock
                preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).apply()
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

    suspend fun setCompleted(farmId: Long, domain: String, entityId: String, done: Boolean, playerId: String = ProgressScope.HOST) =
            write(farmId, domain, entityId, playerId) { it.copy(completed = done) }

    /** Flips the completion flag, the read and the write in one transaction; the other slots stay. */
    suspend fun toggleCompleted(farmId: Long, domain: String, entityId: String, playerId: String = ProgressScope.HOST) =
            write(farmId, domain, entityId, playerId) { it.copy(completed = !it.completed) }

    /**
     * Flips the completion flag only when [allow] passes for the flag as stored now: the read, the check and the write
     * in one transaction, so two quick taps each act on what the other wrote (ASV-347). Returns the new flag, or null
     * when [allow] refused and nothing was written. The other slots stay.
     */
    suspend fun toggleCompletedIf(
            farmId: Long, domain: String, entityId: String, playerId: String = ProgressScope.HOST,
            allow: (completed: Boolean) -> Boolean
    ): Boolean? {
        var result: Boolean? = null
        write(farmId, domain, entityId, playerId) { slots ->
            if (allow(slots.completed)) {
                result = !slots.completed
                slots.copy(completed = !slots.completed)
            } else {
                result = null
                slots
            }
        }
        return result
    }

    /** `null` clears the value; the other slots stay. */
    suspend fun setValue(farmId: Long, domain: String, entityId: String, value: Int?, playerId: String = ProgressScope.HOST) =
            write(farmId, domain, entityId, playerId) { it.copy(intValue = value) }

    /** `null` clears the text; the other slots stay. */
    suspend fun setText(farmId: Long, domain: String, entityId: String, text: String?, playerId: String = ProgressScope.HOST) =
            write(farmId, domain, entityId, playerId) { it.copy(textValue = text) }

    private suspend fun write(
            farmId: Long, domain: String, entityId: String, playerId: String,
            change: (TrackerProgressDao.Slots) -> TrackerProgressDao.Slots
    ) {
        // The tombstone is one-way (iOS `TrackerProgress.swift` `update`, gate N3): a removed player's roster row stays
        // completed whatever the change returns. `before` is the row as stored, read in writeSlots' transaction.
        val guarded: (TrackerProgressDao.Slots) -> TrackerProgressDao.Slots =
                if (!CoopRoster.isTombstoneDomain(domain)) change
                else { before -> change(before).let { if (before.completed) it.copy(completed = true) else it } }
        withContext(io) {
            trackerDao.writeSlots(farmId, domain, entityId, ProgressScope.storedPlayerId(domain, playerId), clock(), guarded)
        }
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

    private fun selectedFarmId(): Flow<Long> = callbackFlow {
        val key = FarmRepository.SELECTED_FARM_ID
        trySend(preferences.getLong(key, -1))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, changed ->
            if (changed == key) trySend(prefs.getLong(key, -1))
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    companion object {
        /** The stored name of the first farm, as the old screens' first load names it ("Unnamed Farm" on screen). */
        const val FIRST_FARM_NAME = "Unnamed"

        /**
         * Guards the read-modify-write of [FarmRepository.SELECTED_FARM_ID] ([selectFarm], [deleteFarm]'s hand-over):
         * process-wide, so every `FarmStore` instance shares it (LANES rule 2).
         */
        private val selectionLock = Mutex()
    }
}
