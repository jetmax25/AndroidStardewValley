package com.pickledgames.stardewvalleyguide.database

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteDatabaseLockedException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.os.OperationCanceledException
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * ASV-700: each way the saved database can fail to open. The file is kept, an empty throwaway database is served and
 * nothing written to it reaches the file, and the next open tries the file again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LoadFailureDatabaseTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** A screen's use: read, write and read back. Returns the farms' names before the write. */
    private fun use(database: StardewDatabase): List<String> = SeedDatabases.offMain {
        val before = names(database)
        runBlocking { database.getFarmDao().insertFirstFarmIfEmpty(Farm("Unnamed", FarmType.Standard)) }
        database.openHelper.writableDatabase.execSQL("UPDATE Farm SET name = 'Typed while broken'")
        assertTrue("the throwaway takes writes", names(database).all { it == "Typed while broken" })
        database.close()
        before
    }

    private fun names(database: StardewDatabase): List<String> =
        database.openHelper.writableDatabase.query("SELECT name FROM Farm ORDER BY id").use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }

    private fun unreadableFileIsKept(name: String, file: File) {
        val bytes = file.readBytes()
        val health = StoreHealth()

        assertEquals("an empty database stands in", emptyList<String>(), use(StardewDatabase.build(context, name, health)))

        assertTrue(health.failed.value)
        assertArrayEquals("the file is byte for byte as it was", bytes, file.readBytes())
    }

    @Test
    fun aCorruptFileIsNeitherDeletedNorReplaced() = unreadableFileIsKept("garbage", BrokenDatabases.garbage(context, "garbage"))

    @Test
    fun aTruncatedFileIsNeitherDeletedNorReplaced() = unreadableFileIsKept("cut", BrokenDatabases.truncated(context, "cut"))

    private fun dataIsKept(name: String, file: File, idMap: (() -> Nothing)? = null) {
        val contents = BrokenDatabases.contents(file)
        val health = StoreHealth()
        val database =
            if (idMap == null) StardewDatabase.build(context, name, health)
            else StardewDatabase.build(context, name, health, idMap)

        assertEquals("an empty database stands in", emptyList<String>(), use(database))

        assertTrue(health.failed.value)
        assertEquals("version, tables and rows are as they were", contents, BrokenDatabases.contents(file))
    }

    @Test
    fun aFailing3To4MigrationIsRolledBack() = dataIsKept("m34", BrokenDatabases.failing3To4(context, "m34"))

    @Test
    fun aFailing4To5MigrationIsRolledBack() = dataIsKept("m45", BrokenDatabases.failing4To5(context, "m45"))

    @Test
    fun aDatabaseFromANewerAppIsLeftAlone() = dataIsKept("newer", BrokenDatabases.newer(context, "newer"))

    /** The id map is read inside 4 -> 5, after its new columns and tables: the throw stands for a full disk there. */
    @Test
    fun aDiskFillingUpMidMigrationIsRolledBack_andTheNextStartMigrates() {
        val file = SeedDatabases.install(context, "seed.db", "full")

        dataIsKept("full", file) { throw SQLiteFullException("database or disk is full") }

        val health = StoreHealth()
        val database = StardewDatabase.build(context, "full", health)
        val names = SeedDatabases.offMain { names(database).also { database.close() } }
        assertEquals(2, names.size)
        assertFalse(health.failed.value)
        assertTrue(BrokenDatabases.contents(file).first() == "version 5")
    }

    @Test
    fun workWithNoScreenDoesNotStartTheThrowaway_andALaterScreenTriesTheFileAgain() {
        val file = BrokenDatabases.newer(context, "later")
        val contents = BrokenDatabases.contents(file)
        val health = StoreHealth()
        val database = StardewDatabase.build(context, "later", health)

        assertFalse(SeedDatabases.offMain { health.canUseSaved() })
        assertFalse("nothing fell back", health.failed.value)
        assertEquals(contents, BrokenDatabases.contents(file))

        // The cause goes, in the same process.
        BrokenDatabases.sql(file, "PRAGMA user_version = 4")
        assertTrue(SeedDatabases.offMain { health.canUseSaved() })
        assertEquals(2, SeedDatabases.offMain { names(database).also { database.close() } }.size)
        assertFalse(health.failed.value)
    }

    /** The open a screen failed on stays failed, so background work must not take a later, working open for it. */
    @Test
    fun onceAScreenHasFallenBack_theFileOpeningAgainDoesNotCountAsSaved() {
        val file = BrokenDatabases.newer(context, "cleared")
        val health = StoreHealth()
        val database = StardewDatabase.build(context, "cleared", health)
        SeedDatabases.offMain { names(database) }
        assertTrue(health.failed.value)

        BrokenDatabases.sql(file, "PRAGMA user_version = 4")

        // As a probe that was already waiting for the open helper's lock when the screen fell back.
        assertFalse(SeedDatabases.offMain { health.probe().also { database.close() } })
    }

    /** The farms' names when the next start opens [name]; null when it gets the throwaway. */
    private fun opened(name: String): List<String>? {
        val health = StoreHealth()
        val database = StardewDatabase.build(context, name, health)
        return SeedDatabases.offMain {
            if (health.canUseSaved()) names(database).also { database.close() } else null
        }
    }

    /** A consistency check's complaint is no reason to shut the player out: what can be read is served. */
    @Test
    fun aFileThatFailsACheckButReadsIsServed() {
        val files = mapOf(
            "freelist" to BrokenDatabases.wrongFreelistCount(context, "freelist"),
            "nulls" to BrokenDatabases.nullWhereNotNull(context, "nulls"),
            "index" to BrokenDatabases.staleIndex(context, "index"),
        )
        files.forEach { (name, file) ->
            assertNotEquals("$name fails the check", "ok", BrokenDatabases.pragma(file, "integrity_check"))
            assertEquals("$name, unmarked", 2, opened(name)?.size)

            val marker = ProtectedOpenHelperFactory.corruptMarker(context, name)
            marker.parentFile?.mkdirs()
            marker.createNewFile()
            assertEquals("$name, after corruption was seen", 2, opened(name)?.size)
            assertFalse("$name: marker cleared", marker.exists())
        }
    }

    /**
     * Whole tables read, but the query every start makes goes through this index: unreported, it would fail at every
     * other start and the file would replace the good backup.
     */
    @Test
    fun aDamagedIndexIsReportedAtEveryMarkedStart() = reportedAndKept("index_tracker_progress_farmId_domain_entityId_playerId")

    @Test
    fun aDamagedRoomTableIsReported() = reportedAndKept("room_master_table")

    /** Read by SQLite only to number a new row, so an unmarked start passes it. */
    @Test
    fun aDamagedSequenceTableIsReported() = reportedAndKept("sqlite_sequence")

    /** An entry naming no row: the app's queries through the index fail, though the indexed columns alone would read. */
    @Test
    fun anIndexEntryForAMissingRowIsReported() {
        val file = BrokenDatabases.danglingIndexEntry(context, "dangling")
        mark("dangling")

        assertEquals(null, opened("dangling"))
        assertTrue(file.exists())
    }

    @Test
    fun aTableAddedLaterIsReadWithoutBeingNamed() {
        val file = BrokenDatabases.current(context, "added")
        BrokenDatabases.sql(
            file,
            "CREATE TABLE added (x TEXT, y INTEGER)",
            "INSERT INTO added VALUES ('a', 1)",
            // Two kinds of index that no query without a WHERE can name: passed over, not failed on.
            "CREATE INDEX added_partial ON added(x) WHERE y > 0",
            "CREATE INDEX added_expression ON added(lower(x))",
        )
        mark("added")
        assertEquals(2, opened("added")?.size)

        BrokenDatabases.damage(file, "added")
        mark("added")
        assertEquals(null, opened("added"))
    }

    @Test
    fun aCheckThatFailsForAnotherReasonServesTheFileAndKeepsTheMark() {
        BrokenDatabases.unpreparableIndex(context, "unpreparable")
        mark("unpreparable")

        assertEquals(2, opened("unpreparable")?.size)

        assertTrue(ProtectedOpenHelperFactory.corruptMarker(context, "unpreparable").exists())
    }

    @Test
    fun corruptionAndAFullDiskFromARead_areDamage_andNothingElseIs() {
        assertTrue(SavedData.isDamage(SQLiteDatabaseCorruptException()))
        // What SQLite up to 3.32 says of a damaged long value; the tests' own SQLite says corrupt.
        assertTrue(SavedData.isDamage(SQLiteFullException()))
        listOf(SQLiteException(), SQLiteDatabaseLockedException(), OperationCanceledException(), IllegalStateException())
            .forEach { assertFalse(it.toString(), SavedData.isDamage(it)) }
    }

    /** Older SQLite than the tests run on refuses a walk that nothing orders (ticket: versions checked). */
    @Test
    fun everyIndexWalkIsOrdered() {
        val file = BrokenDatabases.current(context, "ordered")
        val statements = mutableListOf<String>()

        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            SavedData.readEveryRow { statements += it; db.rawQuery(it, null) }
        }

        val walks = statements.filter { " INDEXED BY " in it }
        assertEquals(2, walks.size)
        walks.forEach { assertTrue(it, " ORDER BY " in it) }
    }

    /** The judgement leaves out partial and expression indexes: the schema has neither. */
    @Test
    fun everyIndexOfTheSchemaIsWalked() {
        val file = BrokenDatabases.current(context, "schema")
        var indexes = 0
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            fun rows(sql: String) = db.rawQuery(sql, null).use { c ->
                buildList {
                    while (c.moveToNext()) add(c.columnNames.indices.associate { c.getColumnName(it) to c.getString(it) })
                }
            }
            rows("SELECT name FROM sqlite_master WHERE type = 'table'").forEach { table ->
                rows("PRAGMA index_list(`${table["name"]}`)").forEach { index ->
                    indexes++
                    assertEquals("whole", "0", index["partial"])
                    rows("PRAGMA index_info(`${index["name"]}`)").forEach { assertTrue("a column", it["name"] != null) }
                }
            }
        }
        assertEquals(2, indexes)
    }

    private fun mark(name: String) {
        val marker = ProtectedOpenHelperFactory.corruptMarker(context, name)
        marker.parentFile?.mkdirs()
        marker.createNewFile()
    }

    /** [table]'s page damaged: two marked starts report it, and the file and its marker stay. */
    private fun reportedAndKept(table: String) {
        val file = BrokenDatabases.current(context, table)
        BrokenDatabases.damage(file, table)
        val bytes = file.readBytes().drop(100).toByteArray()
        mark(table)

        repeat(2) {
            assertEquals("start ${it + 1}", null, opened(table))
            assertTrue(ProtectedOpenHelperFactory.corruptMarker(context, table).exists())
        }
        // Past the 100-byte header, whose journal-mode bytes an open sets.
        assertArrayEquals(bytes, file.readBytes().drop(100).toByteArray())
    }

    /** A healthy table of farms over a damaged table of ticks: the open succeeds and a later query meets it. */
    @Test
    fun corruptionMetByALaterQueryKeepsTheFile_andTheNextStartReportsIt() {
        val file = SeedDatabases.install(context, "seed.db", "late")
        val first = StardewDatabase.build(context, "late")
        SeedDatabases.offMain { names(first).also { first.close() } }
        BrokenDatabases.damage(file, "tracker_progress")
        val bytes = file.length()

        val health = StoreHealth()
        val database = StardewDatabase.build(context, "late", health)
        try {
            SeedDatabases.offMain {
                database.openHelper.writableDatabase.query("SELECT * FROM tracker_progress").use {
                    while (it.moveToNext()) Unit
                }
            }
            fail("the damaged table was read")
        } catch (e: SQLiteException) {
            // Expected.
        }
        SeedDatabases.offMain { database.close() }
        assertTrue("the file is kept", file.length() >= bytes)
        assertTrue(ProtectedOpenHelperFactory.corruptMarker(context, "late").exists())

        // Past the 100-byte header, whose journal-mode bytes any open in WAL mode sets.
        val kept = file.readBytes().drop(100).toByteArray()
        val next = StoreHealth()
        use(StardewDatabase.build(context, "late", next))
        assertTrue("the next start reports it", next.failed.value)
        assertArrayEquals(kept, file.readBytes().drop(100).toByteArray())
        assertTrue("and goes on reporting it", ProtectedOpenHelperFactory.corruptMarker(context, "late").exists())
    }

    @Test
    fun aMarkerLeftOverAHealthyFileIsClearedAndTheFileOpens() {
        SeedDatabases.install(context, "seed.db", "healed")
        val marker = ProtectedOpenHelperFactory.corruptMarker(context, "healed")
        marker.parentFile?.mkdirs()
        marker.createNewFile()
        val health = StoreHealth()
        val database = StardewDatabase.build(context, "healed", health)

        assertEquals(2, SeedDatabases.offMain { names(database).also { database.close() } }.size)

        assertFalse(health.failed.value)
        assertFalse(marker.exists())
    }

    /** A damaged table of farms fails at the open itself, not at the first screen that reads it. */
    @Test
    fun aDamagedFarmTableIsReportedAtTheOpen() {
        val file = SeedDatabases.install(context, "seed.db", "farms")
        val first = StardewDatabase.build(context, "farms")
        SeedDatabases.offMain { names(first).also { first.close() } }
        BrokenDatabases.damage(file, "Farm")
        val bytes = file.readBytes()
        val health = StoreHealth()

        assertFalse(SeedDatabases.offMain {
            StardewDatabase.build(context, "farms", health).let { database ->
                health.canUseSaved().also { database.close() }
            }
        })
        // Past the 100-byte header, whose journal-mode bytes any open in WAL mode sets.
        assertArrayEquals(bytes.drop(100).toByteArray(), file.readBytes().drop(100).toByteArray())
    }

    /** Commits still in the write-ahead log, as a killed process leaves them, are data too. */
    @Test
    fun commitsStillInTheWriteAheadLogSurviveAFailedOpen() {
        val source = SeedDatabases.install(context, "seed.db", "walsource")
        val file = context.getDatabasePath("wal")
        SQLiteDatabase.openDatabase(source.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.enableWriteAheadLogging()
            db.execSQL("UPDATE Farm SET name = 'Only in the log'")
            db.execSQL("PRAGMA user_version = 9")
            // Copied while open: a close would fold the log into the main file.
            source.copyTo(file, overwrite = true)
            File(source.path + "-wal").copyTo(File(file.path + "-wal"), overwrite = true)
        }
        val health = StoreHealth()

        use(StardewDatabase.build(context, "wal", health))

        assertTrue(health.failed.value)
        val after = BrokenDatabases.contents(file)
        assertEquals("version 9", after.first())
        assertEquals(2, after.count { "Only in the log" in it })
    }
}
