package com.pickledgames.stardewvalleyguide.database

import androidx.room.*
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
