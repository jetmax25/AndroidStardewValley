package com.pickledgames.stardewvalleyguide.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** `tracker_progress` and `legacy_unmapped` (ASV-006). Blocking calls: callers run them off the main thread. */
@Dao
abstract class TrackerProgressDao {

    /** The three slots of one row. */
    data class Slots(val completed: Boolean = false, val intValue: Int? = null, val textValue: String? = null) {
        val isEmpty: Boolean get() = !completed && intValue == null && textValue == null
    }

    @Query("SELECT * FROM tracker_progress WHERE farmId = :farmId AND domain = :domain AND entityId = :entityId AND playerId = :playerId")
    abstract fun find(farmId: Long, domain: String, entityId: String, playerId: String): TrackerProgressEntry?

    @Query("SELECT * FROM tracker_progress WHERE farmId = :farmId AND playerId = :playerId AND completed = 1")
    abstract fun completedRows(farmId: Long, playerId: String): List<TrackerProgressEntry>

    @Query("SELECT * FROM tracker_progress WHERE farmId = :farmId AND domain = :domain AND playerId = :playerId ORDER BY entityId")
    abstract fun observeDomain(farmId: Long, domain: String, playerId: String): Flow<List<TrackerProgressEntry>>

    /**
     * Every row of [domains] on farm [farmId] whose player is one of [playerIds], in one query: one Room observer for
     * several domains (ASV-347). The caller keeps each domain's own stored player.
     */
    @Query("SELECT * FROM tracker_progress WHERE farmId = :farmId AND domain IN (:domains) AND playerId IN (:playerIds) ORDER BY domain, entityId")
    abstract fun observeDomains(farmId: Long, domains: List<String>, playerIds: List<String>): Flow<List<TrackerProgressEntry>>

    /** Farm [farmId]'s row count, again after every write to the table (`FarmStore.currentFarmChanges`). */
    @Query("SELECT COUNT(*) FROM tracker_progress WHERE farmId = :farmId")
    abstract fun observeRowCount(farmId: Long): Flow<Int>

    @Query("SELECT * FROM tracker_progress WHERE farmId = :farmId ORDER BY domain, entityId, playerId")
    abstract fun allRows(farmId: Long): List<TrackerProgressEntry>

    /**
     * Every row of [domain] on farm [farmId], every player's (ASV-405). Blocking, never a Flow or suspend: inside a
     * transaction (the co-op player count in `FarmDao.updateContextAtomically`'s lambda) it runs on the transaction's
     * own connection. The caller filters by player.
     */
    @Query("SELECT * FROM tracker_progress WHERE farmId = :farmId AND domain = :domain ORDER BY entityId, playerId")
    abstract fun rowsOfDomainNow(farmId: Long, domain: String): List<TrackerProgressEntry>

    @Query("DELETE FROM tracker_progress WHERE farmId = :farmId AND playerId = :playerId")
    protected abstract fun deleteRowsOfPlayer(farmId: Long, playerId: String): Int

    /**
     * Deletes every row of player [playerId] on farm [farmId], every domain (ASV-405; iOS `removePlayer`'s row delete).
     * Never the host's: `""` ([com.pickledgames.stardewvalleyguide.farm.ProgressScope.HOST]) is the host's and every
     * shared row's player, so it is refused. Returns the rows deleted.
     */
    open fun deletePlayerRows(farmId: Long, playerId: String): Int {
        require(playerId.isNotEmpty()) { "deletePlayerRows never deletes the host's or the shared rows" }
        return deleteRowsOfPlayer(farmId, playerId)
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract fun insert(entry: TrackerProgressEntry): Long

    @Update
    protected abstract fun update(entry: TrackerProgressEntry): Int

    @Query("DELETE FROM tracker_progress WHERE id = :id")
    protected abstract fun deleteById(id: Long)

    /**
     * Applies [change] to the slots of one row in one transaction: inserts the row (new [TrackerProgressEntry.uuid])
     * when it is missing, updates it (same uuid) when it exists, deletes it when every slot ends empty. Never leaves
     * two rows for one `(farmId, domain, entityId, playerId)`.
     */
    @Transaction
    open fun writeSlots(
            farmId: Long, domain: String, entityId: String, playerId: String, now: Long?,
            change: (Slots) -> Slots
    ) {
        val existing = find(farmId, domain, entityId, playerId)
        val before = existing?.let { Slots(it.completed, it.intValue, it.textValue) } ?: Slots()
        val after = change(before)
        when {
            after == before && existing != null -> Unit
            after.isEmpty -> existing?.let { deleteById(it.id) }
            existing == null -> insert(
                    TrackerProgressEntry(
                            farmId = farmId, domain = domain, entityId = entityId, playerId = playerId,
                            completed = after.completed, intValue = after.intValue, textValue = after.textValue,
                            updatedAt = now, uuid = UUID.randomUUID().toString()
                    )
            )
            else -> update(
                    existing.copy(
                            completed = after.completed, intValue = after.intValue, textValue = after.textValue,
                            updatedAt = now
                    )
            )
        }
    }

    @Query("DELETE FROM tracker_progress WHERE farmId = :farmId AND domain = :domain AND completed = 1 AND intValue IS NULL AND textValue IS NULL")
    protected abstract fun deleteCompletedOnly(farmId: Long, domain: String)

    @Query("UPDATE tracker_progress SET completed = 0, updatedAt = :now WHERE farmId = :farmId AND domain = :domain AND completed = 1")
    protected abstract fun clearCompleted(farmId: Long, domain: String, now: Long)

    /**
     * "Next day" for one [domain] of farm [farmId] (iOS `SDTrackerProgressService.resetDaily`): every player's
     * completed row loses its flag and gets `updatedAt = now`; a row whose only slot was the flag is deleted.
     */
    @Transaction
    open fun resetDaily(farmId: Long, domain: String, now: Long) {
        deleteCompletedOnly(farmId, domain)
        clearCompleted(farmId, domain, now)
    }

    /** Runs [block] in one transaction. */
    @Transaction
    open fun inTransaction(block: () -> Unit) = block()

    // legacy_unmapped

    @Query("SELECT * FROM legacy_unmapped WHERE farmId = :farmId ORDER BY v4Column, v4Id")
    abstract fun legacyRows(farmId: Long): List<LegacyUnmappedEntry>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract fun insertLegacy(entry: LegacyUnmappedEntry): Long

    @Query("DELETE FROM legacy_unmapped WHERE farmId = :farmId AND v4Column = :v4Column AND v4Id = :v4Id")
    abstract fun deleteLegacy(farmId: Long, v4Column: String, v4Id: String)
}
