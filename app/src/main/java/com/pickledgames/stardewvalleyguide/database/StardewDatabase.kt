package com.pickledgames.stardewvalleyguide.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.models.Farm

/**
 * DB v5 (ASV-006): `Farm` with the iOS farm context, `tracker_progress` (per-farm progress, iOS `SDTrackerEntry`) and
 * `legacy_unmapped`. Each version's schema is exported to `app/schemas/` and committed.
 */
@Database(
        entities = [Farm::class, TrackerProgressEntry::class, LegacyUnmappedEntry::class],
        version = 5,
        exportSchema = true
)
@TypeConverters(Converters::class)
abstract class StardewDatabase : RoomDatabase() {

    abstract fun getFarmDao(): FarmDao

    abstract fun getTrackerProgressDao(): TrackerProgressDao

    companion object {
        const val DATABASE_NAME = "STARDEW"

        fun buildDatabase(stardewApp: StardewApp): StardewDatabase = build(stardewApp.applicationContext)

        /** The app's database: [name] is only changed by tests. */
        fun build(context: Context, name: String = DATABASE_NAME): StardewDatabase {
            val appContext = context.applicationContext
            return Room.databaseBuilder(appContext, StardewDatabase::class.java, name)
                    .addMigrations(*Migrations.all { V4IdMap.fromAssets(appContext) })
                    .build()
        }
    }
}
