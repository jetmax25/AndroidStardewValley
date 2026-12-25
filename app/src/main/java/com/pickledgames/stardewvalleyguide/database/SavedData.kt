package com.pickledgames.stardewvalleyguide.database

import android.database.Cursor

/**
 * The one judgement of a saved database SQLite has had trouble with (ASV-700), asked by the next open and by the backup
 * agent: **can every row be read?** Nothing else counts. `quick_check` and `integrity_check` also fail for an orphaned
 * page, a wrong freelist count or a stale index entry, beside which all the data reads, so their answer would shut the
 * player out of a working file.
 */
internal object SavedData {
    private val TABLES = listOf("Farm", "tracker_progress", "legacy_unmapped")

    /**
     * Reads every row of every app table the file has, through the table itself and not an index. Throws what SQLite
     * throws for a row it cannot read.
     */
    fun readEveryRow(query: (String) -> Cursor) {
        val present = query("SELECT name FROM sqlite_master WHERE type = 'table'").use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }
        TABLES.filter { it in present }.forEach { table ->
            query("SELECT * FROM $table NOT INDEXED").use { while (it.moveToNext()) Unit }
        }
    }
}
