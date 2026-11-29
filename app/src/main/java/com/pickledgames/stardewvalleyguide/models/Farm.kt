package com.pickledgames.stardewvalleyguide.models

import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pickledgames.stardewvalleyguide.enums.FarmType
import kotlinx.parcelize.Parcelize

/**
 * A saved farm (Room table `Farm`).
 *
 * Checklists (DB v5, ASV-006): [communityCenterItems], [fishes] and [museumItems] are the old screens' in-memory view
 * of the farm's progress, filled from `tracker_progress` by `FarmRepository` (through `LegacyChecklistAdapter`) and
 * written back there. Their columns hold the DB v4 comma-joined strings, kept readable until the cut-over (sprint 9)
 * and no longer written: `FarmDao` inserts new farms with empty columns and never updates them.
 *
 * The farm context (day … [enabledPacks]) mirrors iOS `FarmContext` / `SDFarm` at `034ccf35`. Every column has a
 * default equal to iOS `FarmContext.newFarmDefault`, which also fills existing rows in the 4 -> 5 migration.
 * [season] and [route] hold the iOS raw values (`farm.Season.raw`, `farm.FarmRoute.raw`); [enabledPacks] is a JSON
 * array of content-pack ids (`Converters`).
 */
@Entity
@Parcelize
data class Farm(
        val name: String,
        val farmType: FarmType,
        val communityCenterItems: MutableSet<String> = mutableSetOf(),
        val fishes: MutableSet<String> = mutableSetOf(),
        val museumItems: MutableSet<String> = mutableSetOf(),
        @PrimaryKey(autoGenerate = true) val id: Long = 0,
        @ColumnInfo(defaultValue = "1") val day: Int = 1,
        @ColumnInfo(defaultValue = "spring") val season: String = "spring",
        @ColumnInfo(defaultValue = "1") val year: Int = 1,
        @ColumnInfo(defaultValue = "communityCenter") val route: String = "communityCenter",
        @ColumnInfo(defaultValue = "0") val remixedBundles: Boolean = false,
        @ColumnInfo(defaultValue = "0") val gingerIslandUnlocked: Boolean = false,
        @ColumnInfo(defaultValue = "1") val playerCount: Int = 1,
        @ColumnInfo(defaultValue = "[]") val enabledPacks: List<String> = emptyList()
) : Parcelable {

    fun getCompletedItemsCount(communityCenterBundle: CommunityCenterBundle): Int {
        var completed = 0
        for (item: CommunityCenterItem in communityCenterBundle.items) {
            if (communityCenterItems.contains(item.uniqueId)) completed++
        }
        return completed
    }

    fun getCompletedItemsCount(museumItemCollection: MuseumItemCollection): Int {
        var completed = 0
        for (item: String in museumItems) {
            if (item.contains(museumItemCollection.name, true)) completed++
        }
        return completed
    }
}
