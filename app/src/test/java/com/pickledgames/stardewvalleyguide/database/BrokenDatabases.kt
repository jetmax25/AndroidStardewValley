package com.pickledgames.stardewvalleyguide.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

/** Saved databases the app cannot use (ASV-700), made from the committed seeds, and what is in a file. */
object BrokenDatabases {

    /** Bytes that are no SQLite file. */
    fun garbage(context: Context, name: String): File = SeedDatabases.install(context, "seed.db", name).apply {
        writeBytes(ByteArray(8192) { (it * 31 + 7).toByte() })
    }

    /** A real database cut short, as by an interrupted copy. */
    fun truncated(context: Context, name: String): File = SeedDatabases.install(context, "seed.db", name).apply {
        writeBytes(readBytes().copyOf(1024))
    }

    /** 4 -> 5 fails: its first column is there already. */
    fun failing4To5(context: Context, name: String): File = SeedDatabases.install(context, "seed.db", name)
        .also { sql(it, "ALTER TABLE Farm ADD COLUMN day INTEGER NOT NULL DEFAULT 1") }

    /** 3 -> 4 fails: the column it rewrites is missing. */
    fun failing3To4(context: Context, name: String): File = SeedDatabases.install(context, "seed.v3.db", name)
        .also { sql(it, "ALTER TABLE Farm RENAME COLUMN communityCenterItems TO elsewhere") }

    /** Written by a newer version of the app. */
    fun newer(context: Context, name: String): File = SeedDatabases.install(context, "seed.db", name)
        .also { sql(it, "PRAGMA user_version = 9") }

    /** An index that no longer agrees with its table: `quick_check` passes it, `integrity_check` does not. */
    fun mismatchedIndex(context: Context, name: String): File = SeedDatabases.install(context, "seed.db", name)
        .also(::mismatchIndex)

    fun mismatchIndex(file: File) = sql(
        file,
        "CREATE INDEX probe ON Farm(name)",
        "PRAGMA writable_schema = ON",
        "UPDATE sqlite_master SET sql = 'CREATE INDEX probe ON Farm(id)' WHERE name = 'probe'",
    )

    /** A NULL where the column says NOT NULL: nothing throws, `quick_check` answers with a row that is not "ok". */
    fun nullWhereNotNull(context: Context, name: String): File = SeedDatabases.install(context, "seed.db", name)
        .also {
            sql(
                it,
                "CREATE TABLE probe (x INTEGER)",
                "INSERT INTO probe VALUES (NULL)",
                "PRAGMA writable_schema = ON",
                "UPDATE sqlite_master SET sql = 'CREATE TABLE probe (x INTEGER NOT NULL)' WHERE name = 'probe'",
            )
        }

    /** The first row a check such as `quick_check` answers with. */
    fun pragma(file: File, check: String): String =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("PRAGMA $check", null).use { it.moveToFirst(); it.getString(0) }
        }

    fun sql(file: File, vararg statements: String) =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            statements.forEach(db::execSQL)
        }

    /** The version, every table's definition and every row. */
    fun contents(file: File): List<String> =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val tables = db.rawQuery("SELECT name, sql FROM sqlite_master WHERE type = 'table' ORDER BY name", null)
                .use { c -> buildList { while (c.moveToNext()) add(c.getString(0) to c.getString(1)) } }
            listOf("version ${db.version}") + tables.flatMap { (name, sql) ->
                db.rawQuery("SELECT * FROM `$name`", null).use { c ->
                    listOf(sql) + buildList {
                        while (c.moveToNext()) add((0 until c.columnCount).joinToString("|") { c.getString(it).orEmpty() })
                    }
                }
            }
        }
}
