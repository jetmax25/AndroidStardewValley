package com.pickledgames.stardewvalleyguide.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pickledgames.stardewvalleyguide.migration.V4IdMap

object Migrations {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE Farm ADD COLUMN fishes TEXT NOT NULL DEFAULT ''")
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE Farm ADD COLUMN museumItems TEXT NOT NULL DEFAULT ''")
        }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.query("SELECT id, communityCenterItems, museumItems FROM Farm").use { cursor ->
                val idIndex = cursor.getColumnIndex("id")
                val communityIndex = cursor.getColumnIndex("communityCenterItems")
                val museumIndex = cursor.getColumnIndex("museumItems")
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIndex)
                    val community = cursor.getString(communityIndex) ?: ""
                    val museum = cursor.getString(museumIndex) ?: ""
                    val updatedCommunity = ChecklistIdMigration.migrateSet(community)
                    val updatedMuseum = ChecklistIdMigration.migrateSet(museum)
                    if (updatedCommunity != community || updatedMuseum != museum) {
                        database.execSQL(
                                "UPDATE Farm SET communityCenterItems = ?, museumItems = ? WHERE id = ?",
                                arrayOf<Any>(updatedCommunity, updatedMuseum, id)
                        )
                    }
                }
            }
        }
    }

    /** DB v1 -> v4, the migrations that need nothing from outside the database. */
    val migrations: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

    /** DB v3 -> v4 alone, for the 3 -> 4 -> 5 migration tests. */
    val migration3To4: Migration get() = MIGRATION_3_4

    /** Every migration up to the current version; [idMap] gives the 4 -> 5 migration `v4_id_map.json` (ASV-006). */
    fun all(idMap: () -> V4IdMap): Array<Migration> = migrations + Migration4To5(idMap)
}
