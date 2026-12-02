package com.pickledgames.stardewvalleyguide.farm

import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.database.Converters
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
    private val converters = Converters()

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

    /** Saves [context] (clamped) on farm [farmId]. Name and checklists are untouched. */
    suspend fun updateContext(farmId: Long, context: FarmContext) {
        val c = context.clamped()
        withContext(io) {
            farmDao.updateContext(
                    farmId, c.day, c.season.raw, c.year, c.farmType.type, c.route.raw, c.remixedBundles,
                    c.gingerIslandUnlocked, c.playerCount, converters.stringListToJson(c.enabledPacks)
            )
        }
    }

    /**
     * "Next day" on farm [farmId] (iOS `SDFarmContextService.advanceDay`): first clears every [DailyDomains] domain's
     * completion flags for every player of the farm ([resetDailyDomains]), then stores [FarmContext.advancedOneDay].
     * With nothing registered only the date moves. No-op when the farm does not exist.
     */
    suspend fun advanceDay(farmId: Long) {
        val farm = farmDao.observeFarms().first().firstOrNull { it.id == farmId } ?: return
        withContext(io) { resetDailyDomains(trackerDao, farmId, DailyDomains.all, clock()) }
        updateContext(farmId, FarmContext.of(farm).advancedOneDay())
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
        withContext(io) {
            trackerDao.writeSlots(farmId, domain, entityId, ProgressScope.storedPlayerId(domain, playerId), clock(), change)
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
    }
}
