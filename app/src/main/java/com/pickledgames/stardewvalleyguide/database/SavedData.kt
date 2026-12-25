package com.pickledgames.stardewvalleyguide.database

import android.database.Cursor
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteFullException

/**
 * The one judgement of a saved database SQLite has had trouble with (ASV-700), asked by the next open and by the backup
 * agent: **can everything the app reads be read?** That is every table and every index. Nothing else counts:
 * `quick_check` and `integrity_check` also fail for an orphaned page, a wrong freelist count or a stale index entry,
 * beside which all the data reads, so their answer would shut the player out of a working file.
 */
internal object SavedData {
    /**
     * Whether [e], thrown by [readEveryRow], says the data cannot be read. Anything else (a statement that cannot be
     * prepared, a lock, a cancellation) is a failed check, not a damaged file. SQLite up to 3.32 (Android 10 to 13)
     * reports a page number far past the end of the file, as a damaged long value holds, as a full disk; a read fills
     * none, so that counts too.
     */
    fun isDamage(e: Throwable): Boolean = e is SQLiteDatabaseCorruptException || e is SQLiteFullException

    /*
     * Every statement here must be one that Android 10's SQLite (3.22) prepares, as the tests run on a newer one only:
     * before 3.33 an `INDEXED BY` that neither a `WHERE` nor an `ORDER BY` can use is "no query solution", on a healthy
     * file too.
     */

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
            walkable(query, table).forEach { (index, firstColumn) ->
                step("SELECT * FROM `$table` INDEXED BY `$index` ORDER BY `$firstColumn`")
            }
        }
    }

    /** The indexes of [table] that can be walked, whole ones over columns, each with its first column. */
    private fun walkable(query: (String) -> Cursor, table: String): List<Pair<String, String>> =
        rows(query, "PRAGMA index_list(`$table`)") {
            it.getString(it.getColumnIndexOrThrow("name")) to (it.getInt(it.getColumnIndexOrThrow("partial")) == 0)
        }.filter { (_, whole) -> whole }.mapNotNull { (index, _) ->
            // In the index's own order; a null name is an expression.
            val columns = rows(query, "PRAGMA index_info(`$index`)") {
                val name = it.getColumnIndexOrThrow("name")
                if (it.isNull(name)) null else it.getString(name)
            }
            if (columns.any { it == null }) null else index to columns.first()!!
        }

    private fun <T> rows(query: (String) -> Cursor, sql: String, row: (Cursor) -> T): List<T> =
        query(sql).use { c -> buildList { while (c.moveToNext()) add(row(c)) } }
}
