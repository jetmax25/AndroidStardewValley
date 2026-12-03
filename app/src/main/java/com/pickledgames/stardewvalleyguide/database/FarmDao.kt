package com.pickledgames.stardewvalleyguide.database

import androidx.room.*
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.models.Farm
import io.reactivex.Single
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FarmDao {

    @Query("SELECT * FROM Farm")
    abstract fun getAllFarms(): Single<List<Farm>>

    @Query("SELECT * FROM Farm ORDER BY id")
    abstract fun observeFarms(): Flow<List<Farm>>

    @Insert
    protected abstract fun insertRow(farm: Farm): Long

    /**
     * Inserts [farm] with empty checklist columns (DB v5: the old comma-joined columns are no longer written; the
     * checklists live in `tracker_progress`).
     */
    open fun insertFarm(farm: Farm): Long = insertRow(
            farm.copy(communityCenterItems = mutableSetOf(), fishes = mutableSetOf(), museumItems = mutableSetOf())
    )

    @Insert
    protected abstract suspend fun insertRowSuspending(farm: Farm): Long

    /**
     * [insertFarm] as a suspend call (ASV-401, BACKLOG 11.1.6): inside a suspend `@Transaction`
     * ([insertFirstFarmIfEmpty]) it runs on that transaction's connection through Room's coroutine path, not through
     * the blocking insert's compatibility path.
     */
    open suspend fun insertFarmSuspending(farm: Farm): Long = insertRowSuspending(
            farm.copy(communityCenterItems = mutableSetOf(), fishes = mutableSetOf(), museumItems = mutableSetOf())
    )

    /**
     * The first farm (ASV-333, iOS `SDFarmService.ensureDefaultFarm`): inserts [farm] (as [insertFarm]) only when the
     * table holds no farm, the read and the insert in one transaction, so two first-launch callers (the old screens'
     * first load and the new shell) make one farm. Returns the new id, or null when a farm already exists.
     *
     * The count and the insert are both suspend calls (11.1.6), so both run on the transaction's connection. The
     * caveat: Room holds its one writer connection for the whole transaction, so a blocking or Rx read started on
     * another thread meanwhile ([getAllFarms]) waits for the commit, and one awaited from inside the transaction would
     * wait forever; in WAL mode other readers see the table as it was until the commit.
     */
    @Transaction
    open suspend fun insertFirstFarmIfEmpty(farm: Farm): Long? =
            if (countFarms() == 0) insertFarmSuspending(farm) else null

    /**
     * The number of farms. Suspending, so it runs on the transaction's connection inside [insertFirstFarmIfEmpty]
     * (Room 2.8 runs an Rx `Single` read on another thread, which would wait for that transaction forever).
     */
    @Query("SELECT COUNT(*) FROM Farm")
    protected abstract suspend fun countFarms(): Int

    /** Deletes the farm and every progress row it owns (`tracker_progress`, `legacy_unmapped`). */
    @Transaction
    open fun deleteFarm(farm: Farm) {
        deleteTrackerRows(farm.id)
        deleteLegacyRows(farm.id)
        deleteRow(farm)
    }

    @Delete
    protected abstract fun deleteRow(farm: Farm)

    @Query("DELETE FROM tracker_progress WHERE farmId = :farmId")
    protected abstract fun deleteTrackerRows(farmId: Long)

    @Query("DELETE FROM legacy_unmapped WHERE farmId = :farmId")
    protected abstract fun deleteLegacyRows(farmId: Long)

    /**
     * The old screens' edit (name and farm type). It writes neither the old checklist columns nor the farm context, so
     * an old screen's `Farm` copy, which carries default context values, never resets the context.
     */
    @Query("UPDATE Farm SET name = :name, farmType = :farmType WHERE id = :id")
    abstract fun updateNameAndType(id: Long, name: String, farmType: String): Int

    open fun updateFarm(farm: Farm): Int = updateNameAndType(farm.id, farm.name, farm.farmType.type)

    /**
     * One farm row (ASV-401). Blocking, not suspend or Rx, so inside [updateContextAtomically] and
     * [deleteFarmUnlessPrimary] it runs on the transaction's own connection ([getAllFarms] is Rx and would wait for
     * the transaction forever; [observeFarms] is a Flow).
     */
    @Query("SELECT * FROM Farm WHERE id = :id")
    abstract fun farmById(id: Long): Farm?

    /** The primary farm's id, the lowest (README decision 7; iOS `isPrimary`); null with no farm. Blocking. */
    @Query("SELECT MIN(id) FROM Farm")
    abstract fun primaryFarmId(): Long?

    /**
     * The one write path for the farm context (ASV-401, README decision 18): reads farm [farmId] fresh inside one
     * transaction, applies [change] to its context, stores the result clamped and returns it; null (nothing written)
     * when the farm is gone. Room runs every transaction on its single writer connection, so two writers (any thread,
     * any `FarmStore`) each decide from the row the other wrote. Name and checklists are untouched.
     */
    @Transaction
    open fun updateContextAtomically(farmId: Long, change: (FarmContext) -> FarmContext): FarmContext? {
        val farm = farmById(farmId) ?: return null
        val c = change(FarmContext.of(farm)).clamped()
        updateContext(
                farmId, c.day, c.season.raw, c.year, c.farmType.type, c.route.raw, c.remixedBundles,
                c.gingerIslandUnlocked, c.playerCount, converters.stringListToJson(c.enabledPacks)
        )
        return c
    }

    /**
     * Deletes farm [id] and its progress rows ([deleteFarm]) unless it is the primary farm, deciding from a fresh read
     * in one transaction. Returns the primary farm's id (the first remaining farm) when it deleted; null, with nothing
     * written, when [id] is the primary farm or no farm.
     */
    @Transaction
    open fun deleteFarmUnlessPrimary(id: Long): Long? {
        val farm = farmById(id) ?: return null
        val primary = primaryFarmId()
        if (primary == null || primary == id) return null
        deleteFarm(farm)
        return primary
    }

    private val converters = Converters()

    @Query(
            "UPDATE Farm SET day = :day, season = :season, year = :year, farmType = :farmType, route = :route, " +
                    "remixedBundles = :remixedBundles, gingerIslandUnlocked = :gingerIslandUnlocked, " +
                    "playerCount = :playerCount, enabledPacks = :enabledPacks WHERE id = :id"
    )
    abstract fun updateContext(
            id: Long, day: Int, season: String, year: Int, farmType: String, route: String,
            remixedBundles: Boolean, gingerIslandUnlocked: Boolean, playerCount: Int, enabledPacks: String
    ): Int
}
