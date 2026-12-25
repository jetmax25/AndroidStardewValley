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
 * Checklists (DB v5, ASV-006): progress lives in `tracker_progress`. [communityCenterItems], [fishes] and
 * [museumItems] are the DB v4 columns holding comma-joined strings, which the migrations read; nothing writes them any
 * more (`FarmDao` inserts new farms with empty columns and never updates them). They stay: dropping them would change
 * the schema.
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
) : Parcelable
