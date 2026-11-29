package com.pickledgames.stardewvalleyguide.database

import android.util.Log
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import java.util.UUID

/**
 * DB v4 -> v5 (ASV-006, decision D10): adds the iOS farm context to `Farm` and moves the three comma-joined checklist
 * columns into `tracker_progress`.
 *
 * - Every farm keeps its id and name. The context columns get iOS `FarmContext.newFarmDefault` (spring 1, year 1,
 *   Community Center route, not remixed, Ginger Island locked, 1 player, no packs). Remixed mode and the Joja route
 *   are not inferred from the checklists (a later sprint's farm settings decide how they are shown).
 * - Each column is split with `V4IdParser` and each id mapped with `v4_id_map.json` ([idMap]) to a host row
 *   (`playerId = ""`, `completed = 1`, new uuid, `updatedAt` null). Several ids may share a key (merged `Remix:`
 *   bundles, pre-3->4 spellings), so rows are inserted with `OR IGNORE` on the unique index.
 * - An id with no key, and any piece the parser cannot explain, goes to `legacy_unmapped` with its farm and column,
 *   and is logged. Nothing is dropped. An empty or blank column writes nothing.
 * - The old columns are left as they are (readable until the cut-over).
 *
 * [idMap] is called once, inside [migrate]: the app passes `V4IdMap.fromAssets(context)`, so the asset is read only
 * when an upgrade actually runs.
 */
class Migration4To5(private val idMap: () -> V4IdMap) : Migration(4, 5) {

    override fun migrate(db: SupportSQLiteDatabase) {
        for (sql in FARM_CONTEXT_COLUMNS) db.execSQL(sql)
        for (sql in CREATE_TABLES) db.execSQL(sql)

        val map = idMap()
        var rows = 0
        var unmapped = 0
        db.query("SELECT id, communityCenterItems, museumItems, fishes FROM Farm ORDER BY id").use { cursor ->
            while (cursor.moveToNext()) {
                val farmId = cursor.getLong(0)
                V4IdMap.COLUMNS.forEachIndexed { index, column ->
                    val stored = if (cursor.isNull(index + 1)) "" else cursor.getString(index + 1)
                    if (stored.isBlank()) return@forEachIndexed
                    val parsed = map.parser(column).parse(stored)
                    val leftovers = parsed.unmapped.toMutableList()
                    for (v4Id in parsed.ids) {
                        val key = map.key(column, v4Id)
                        if (key == null) {
                            leftovers += v4Id
                            continue
                        }
                        db.execSQL(
                                "INSERT OR IGNORE INTO tracker_progress " +
                                        "(farmId, domain, entityId, completed, intValue, textValue, updatedAt, playerId, uuid) " +
                                        "VALUES (?, ?, ?, 1, NULL, NULL, NULL, '', ?)",
                                arrayOf<Any>(farmId, key.domain, key.entityId, UUID.randomUUID().toString())
                        )
                        rows++
                    }
                    for (v4Id in leftovers) {
                        db.execSQL(
                                "INSERT OR IGNORE INTO legacy_unmapped (farmId, v4Column, v4Id) VALUES (?, ?, ?)",
                                arrayOf<Any>(farmId, column, v4Id)
                        )
                        unmapped++
                        Log.w(TAG, "farm $farmId $column: no tracker key for saved id \"$v4Id\"; kept in legacy_unmapped")
                    }
                }
            }
        }
        Log.i(TAG, "migrated $rows checklist ids to tracker_progress; $unmapped kept in legacy_unmapped")
    }

    companion object {
        private const val TAG = "Migration4To5"

        /** Same columns and defaults as the `Farm` entity (`schemas/.../5.json`). */
        val FARM_CONTEXT_COLUMNS = listOf(
                "ALTER TABLE `Farm` ADD COLUMN `day` INTEGER NOT NULL DEFAULT 1",
                "ALTER TABLE `Farm` ADD COLUMN `season` TEXT NOT NULL DEFAULT 'spring'",
                "ALTER TABLE `Farm` ADD COLUMN `year` INTEGER NOT NULL DEFAULT 1",
                "ALTER TABLE `Farm` ADD COLUMN `route` TEXT NOT NULL DEFAULT 'communityCenter'",
                "ALTER TABLE `Farm` ADD COLUMN `remixedBundles` INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE `Farm` ADD COLUMN `gingerIslandUnlocked` INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE `Farm` ADD COLUMN `playerCount` INTEGER NOT NULL DEFAULT 1",
                "ALTER TABLE `Farm` ADD COLUMN `enabledPacks` TEXT NOT NULL DEFAULT '[]'"
        )

        /** Copied from `schemas/.../5.json` (Room's own `CREATE` text for these entities). */
        val CREATE_TABLES = listOf(
                "CREATE TABLE IF NOT EXISTS `tracker_progress` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`farmId` INTEGER NOT NULL, `domain` TEXT NOT NULL, `entityId` TEXT NOT NULL, " +
                        "`completed` INTEGER NOT NULL, `intValue` INTEGER, `textValue` TEXT, `updatedAt` INTEGER, " +
                        "`playerId` TEXT NOT NULL, `uuid` TEXT NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_tracker_progress_farmId_domain_entityId_playerId` " +
                        "ON `tracker_progress` (`farmId`, `domain`, `entityId`, `playerId`)",
                "CREATE TABLE IF NOT EXISTS `legacy_unmapped` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`farmId` INTEGER NOT NULL, `v4Column` TEXT NOT NULL, `v4Id` TEXT NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_legacy_unmapped_farmId_v4Column_v4Id` " +
                        "ON `legacy_unmapped` (`farmId`, `v4Column`, `v4Id`)"
        )
    }
}
