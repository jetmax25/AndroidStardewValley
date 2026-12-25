package com.pickledgames.stardewvalleyguide.database

import android.database.Cursor

/**
 * The one judgement of a saved database SQLite has had trouble with (ASV-700), asked by the next open and by the backup
 * agent: **can everything the app reads be read?** That is every table and every index. Nothing else counts:
 * `quick_check` and `integrity_check` also fail for an orphaned page, a wrong freelist count or a stale index entry,
 * beside which all the data reads, so their answer would shut the player out of a working file.
 */
internal object SavedData {
    /**
     * Reads every row of every table the file lists (Room's and Android's own too), through the table and then through
     * each of its indexes, to the row an entry names, as the app's queries do. Throws what SQLite throws for what it
     * cannot read.
     *
     * A partial index or one over an expression cannot be walked this way and is left out; the schema has neither
     * (`LoadFailureDatabaseTest.everyIndexOfTheSchemaIsWalked`).
     */
    fun readEveryRow(query: (String) -> Cursor) {
        fun step(sql: String) = query(sql).use { while (it.moveToNext()) Unit }

        rows(query, "SELECT name FROM sqlite_master WHERE type = 'table'") { it.getString(0) }.forEach { table ->
            step("SELECT * FROM `$table` NOT INDEXED")
            walkable(query, table).forEach { step("SELECT * FROM `$table` INDEXED BY `$it`") }
        }
    }

    /** The indexes of [table] that a query with no `WHERE` can name: whole ones, over columns. */
    private fun walkable(query: (String) -> Cursor, table: String): List<String> =
        rows(query, "PRAGMA index_list(`$table`)") {
            it.getString(it.getColumnIndexOrThrow("name")) to (it.getInt(it.getColumnIndexOrThrow("partial")) == 0)
        }.filter { (name, whole) ->
            whole && rows(query, "PRAGMA index_info(`$name`)") { !it.isNull(it.getColumnIndexOrThrow("name")) }.all { it }
        }.map { it.first }

    private fun <T> rows(query: (String) -> Cursor, sql: String, row: (Cursor) -> T): List<T> =
        query(sql).use { c -> buildList { while (c.moveToNext()) add(row(c)) } }
}
