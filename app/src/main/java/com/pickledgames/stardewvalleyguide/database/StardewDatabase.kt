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

        fun buildDatabase(stardewApp: StardewApp, health: StoreHealth): StardewDatabase =
                build(stardewApp.applicationContext, health = health)

        /**
         * The app's database. A file that cannot be opened or migrated is kept and reported through [health] (ASV-700,
         * [ProtectedOpenHelper]). [name] and [idMap] are only changed by tests.
         */
        fun build(
                context: Context,
                name: String = DATABASE_NAME,
                health: StoreHealth = StoreHealth(),
                idMap: () -> V4IdMap = { V4IdMap.fromAssets(context.applicationContext) },
        ): StardewDatabase {
            val appContext = context.applicationContext
            return Room.databaseBuilder(appContext, StardewDatabase::class.java, name)
                    .openHelperFactory(ProtectedOpenHelperFactory(appContext, health))
                    .addMigrations(*Migrations.all(idMap))
                    .build()
        }
    }
}
