package com.pickledgames.stardewvalleyguide.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.RandomAccessFile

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

    /** A database already at the app's version, as after any start: its log folded in and closed. */
    fun current(context: Context, name: String): File = SeedDatabases.install(context, "seed.db", name).also {
        val database = StardewDatabase.build(context, name)
        SeedDatabases.offMain {
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c -> c.moveToFirst() }
            database.close()
        }
    }

    /*
     * Three files that fail a consistency check while every row of theirs reads.
     */

    /** The header counts one free page more than there is. */
    fun wrongFreelistCount(context: Context, name: String): File = current(context, name).also { file ->
        RandomAccessFile(file, "rw").use {
            it.seek(36)
            val count = it.readInt()
            it.seek(36)
            it.writeInt(count + 1)
        }
    }

    /** A NULL where the column says NOT NULL. */
    fun nullWhereNotNull(context: Context, name: String): File = current(context, name).also {
        sql(
            it,
            "CREATE TABLE probe (x INTEGER)",
            "INSERT INTO probe VALUES (NULL)",
            "PRAGMA writable_schema = ON",
            "UPDATE sqlite_master SET sql = 'CREATE TABLE probe (x INTEGER NOT NULL)' WHERE name = 'probe'",
        )
    }

    /** An index that disagrees with its table: `quick_check` passes it, `integrity_check` does not. */
    fun staleIndex(context: Context, name: String): File = current(context, name).also {
        sql(
            it,
            "CREATE INDEX probe ON Farm(name)",
            "PRAGMA writable_schema = ON",
            "UPDATE sqlite_master SET sql = 'CREATE INDEX probe ON Farm(id)' WHERE name = 'probe'",
        )
    }

    /**
     * An index in a collation nothing provides: a walk of it cannot be prepared, so the judgement fails for a reason that
     * says nothing about the data.
     */
    fun unpreparableIndex(context: Context, name: String): File = current(context, name).also {
        sql(
            it,
            "CREATE INDEX probe ON Farm(name)",
            "PRAGMA writable_schema = ON",
            "UPDATE sqlite_master SET sql = 'CREATE INDEX probe ON Farm(name COLLATE nosuch)' WHERE name = 'probe'",
        )
    }

    /** The unique index keeps an entry for a row the table no longer has. */
    fun danglingIndexEntry(context: Context, name: String): File = current(context, name).also { file ->
        sql(
            file,
            "INSERT INTO tracker_progress (farmId, domain, entityId, completed, playerId, uuid) " +
                "VALUES (1, 'fish', 'gone', 1, '', 'gone')",
        )
        val index = "index_tracker_progress_farmId_domain_entityId_playerId"
        val (root, definition) = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT rootpage, sql FROM sqlite_master WHERE name = '$index'", null)
                .use { it.moveToFirst(); it.getInt(0) to it.getString(1) }
        }
        sql(file, "PRAGMA writable_schema = ON", "DELETE FROM sqlite_master WHERE name = '$index'")
        sql(file, "DELETE FROM tracker_progress WHERE entityId = 'gone'")
        sql(
            file,
            "PRAGMA writable_schema = ON",
            "INSERT INTO sqlite_master VALUES ('index', '$index', 'tracker_progress', $root, " +
                "'${definition.replace("'", "''")}')",
        )
    }

    /**
     * Statistics that have the planner read all of `legacy_unmapped` from its index, which holds every column, unless a
     * query says `NOT INDEXED`: the table's pages are then never looked at.
     */
    fun preferLegacyIndex(file: File) = sql(
        file,
        "ANALYZE",
        "DELETE FROM sqlite_stat1",
        "INSERT INTO sqlite_stat1 VALUES ('legacy_unmapped', 'index_legacy_unmapped_farmId_v4Column_v4Id', '60 60 1 1 sz=10')",
        "INSERT INTO sqlite_stat1 VALUES ('legacy_unmapped', NULL, '60 sz=200')",
    )

    /** How SQLite would run [query]. */
    fun plan(file: File, query: String): String =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("EXPLAIN QUERY PLAN $query", null).use { it.moveToFirst(); it.getString(3) }
        }

    /** Overwrites the first page of [table], a table or an index: it cannot be read. */
    fun damage(file: File, table: String) {
        val (page, size) = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            val root = db.rawQuery("SELECT rootpage FROM sqlite_master WHERE name = '$table'", null)
                .use { it.moveToFirst(); it.getLong(0) }
            root to db.pageSize
        }
        RandomAccessFile(file, "rw").use {
            it.seek((page - 1) * size)
            it.write(ByteArray(size.toInt()) { 0x5A })
        }
    }

    /** The first row a check such as `integrity_check` answers with. */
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
