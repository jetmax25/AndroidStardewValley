package com.pickledgames.stardewvalleyguide.database

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.backup.StardewBackupAgent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/**
 * ASV-700, by enumeration: every page of a small database damaged in turn, and what the first start, the second start
 * and a backup then do. The reads and writes are the app's own (its DAOs). The table is printed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PageDamageTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = StardewDatabase.DATABASE_NAME
    private val file get() = context.getDatabasePath(name)
    private val marker get() = ProtectedOpenHelperFactory.corruptMarker(context, name)

    /** Page 1 is damaged twice: its 100-byte header, and the schema after it. */
    private data class Damage(val kind: String, val page: Int, val from: Int, val to: Int)

    private enum class Start { ALERT, WORKS, A_WRITE_FAILS, A_READ_FAILS }

    /** As Android makes it on a device: full auto-vacuum, so pointer-map pages and no free pages. */
    @Test
    fun everyPageOfADatabaseAsAndroidMakesIt() = enumerate(autoVacuum = true)

    /** Without auto-vacuum, so that there are free pages to damage. */
    @Test
    fun everyPageOfADatabaseWithFreePages() = enumerate(autoVacuum = false)

    private fun enumerate(autoVacuum: Boolean) {
        val pristine = build(autoVacuum)
        val pageSize = 4096
        val damages = classify(pristine, autoVacuum).flatMap { (page, kind) ->
            val start = (page - 1) * pageSize
            if (page == 1) {
                listOf(Damage("header", 1, 0, 100), Damage("schema", 1, 100, pageSize))
            } else {
                listOf(Damage(kind, page, start, start + pageSize))
            }
        }
        val lines = damages.map { damage ->
            val bytes = pristine.clone().also { it.fill(0x5A, damage.from, damage.to) }

            install(bytes)
            val held = !sent()

            install(bytes)
            val first = start()
            val afterFirst = file.readBytes()
            val second = start()

            val where = "${damage.kind}, page ${damage.page}"
            // A file behind the alert is not written; past the header, whose journal-mode bytes an open sets.
            if (second == Start.ALERT) {
                assertArrayEquals(where, afterFirst.drop(100).toByteArray(), file.readBytes().drop(100).toByteArray())
            }
            // What fails to read at the first start is reported at the second: no start after that reads into it.
            assertEquals("$where: no read fails at the second start", false, second == Start.A_READ_FAILS)
            // The next start and the backup agent judge alike.
            install(bytes)
            mark()
            assertEquals("$where: held back if and only if a marked start reports it", held, start() == Start.ALERT)

            "| ${damage.kind} (page ${damage.page}) | $first | $second | ${if (held) "held back" else "sent"} |"
        }
        println("auto_vacuum=$autoVacuum\n| Damaged | Start 1 | Start 2 | Backup |\n|---|---|---|---|")
        lines.forEach(::println)
    }

    private fun install(bytes: ByteArray) {
        for (suffix in listOf("", "-wal", "-shm", "-journal")) File(file.path + suffix).delete()
        marker.delete()
        file.writeBytes(bytes)
    }

    private fun mark() {
        marker.parentFile?.mkdirs()
        marker.createNewFile()
    }

    private fun sent(): Boolean {
        val agent = StardewBackupAgent()
        ContextWrapper::class.java.getDeclaredMethod("attachBaseContext", Context::class.java)
            .apply { isAccessible = true }
            .invoke(agent, context)
        var sent = false
        try {
            agent.sendUnlessDamaged { sent = true }
        } catch (e: IOException) {
            // Held back.
        }
        return sent
    }

    /** One start of the app over the file: what it reads, then what a player's taps write. */
    private fun start(): Start {
        val health = StoreHealth()
        val database = StardewDatabase.build(context, name, health)
        return SeedDatabases.offMain {
            try {
                val farms = database.getFarmDao()
                val tracker = database.getTrackerProgressDao()
                try {
                    runBlocking {
                        val all = farms.observeFarms().first()
                        if (health.failed.value) return@runBlocking
                        all.forEach { farm ->
                            tracker.observeRowCount(farm.id).first()
                            listOf("coopPlayers", "fish", "museum", "bundle").forEach { domain ->
                                tracker.observeDomain(farm.id, domain, "").first()
                                tracker.rowsOfDomainNow(farm.id, domain)
                            }
                            tracker.observeDomains(farm.id, listOf("fish", "museum"), listOf("")).first()
                            tracker.allRows(farm.id).forEach { tracker.find(farm.id, it.domain, it.entityId, it.playerId) }
                            tracker.legacyRows(farm.id)
                        }
                    }
                } catch (e: Exception) {
                    return@offMain Start.A_READ_FAILS
                }
                if (health.failed.value) return@offMain Start.ALERT
                try {
                    val farm = farms.primaryFarmId()!!
                    repeat(40) { i ->
                        tracker.writeSlots(farm, "new", "n$i", "", 1L) { it.copy(textValue = "x".repeat(300)) }
                    }
                    tracker.writeSlots(farm, "fish", "entity-0001", "", 2L) { it.copy(intValue = 3) }
                    tracker.resetDaily(farm, "fish", 3L)
                    tracker.insertLegacy(LegacyUnmappedEntry(farmId = farm, v4Column = "fishes", v4Id = "new"))
                    Start.WORKS
                } catch (e: Exception) {
                    Start.A_WRITE_FAILS
                }
            } finally {
                runCatching { database.close() }
            }
        }
    }

    /** Two farms, ticks enough for interior pages in the table and its index, one value on overflow pages. */
    private fun build(autoVacuum: Boolean): ByteArray {
        BrokenDatabases.current(context, name)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            fun tick(i: Int, text: String?) = db.execSQL(
                "INSERT OR REPLACE INTO tracker_progress (farmId, domain, entityId, completed, textValue, playerId, uuid) " +
                    "VALUES (1, 'fish', ?, 1, ?, '', ?)",
                arrayOf("entity-%04d".format(i), text, "uuid-%032d".format(i)),
            )
            db.beginTransaction()
            repeat(250) { tick(it, null) }
            tick(9999, "y".repeat(9000))
            repeat(60) {
                db.execSQL(
                    "INSERT INTO legacy_unmapped (farmId, v4Column, v4Id) VALUES (2, 'fishes', ?)",
                    arrayOf("gone-$it-" + "z".repeat(300)),
                )
            }
            db.setTransactionSuccessful()
            db.endTransaction()
            db.rawQuery("PRAGMA journal_mode = DELETE", null).use { it.moveToFirst() }
            db.execSQL("PRAGMA auto_vacuum = ${if (autoVacuum) 1 else 0}")
            db.execSQL("VACUUM")
            db.execSQL("DELETE FROM legacy_unmapped WHERE v4Id LIKE 'gone-%'")
        }
        return file.readBytes()
    }

    /** What each page is, by walking the file (SQLite's file format). */
    private fun classify(bytes: ByteArray, autoVacuum: Boolean): List<Pair<Int, String>> {
        val size = 4096
        val buffer = ByteBuffer.wrap(bytes)
        val kinds = mutableMapOf<Int, String>()
        fun walk(page: Int, owner: String) {
            val start = (page - 1) * size
            val header = start + if (page == 1) 100 else 0
            val type = buffer.get(header).toInt()
            val interior = type == 2 || type == 5
            kinds[page] = "$owner ${if (type == 2 || type == 10) "index" else "table"} ${if (interior) "interior" else "leaf"}"
            if (!interior) return
            repeat(buffer.getShort(header + 3).toInt()) { cell ->
                val offset = buffer.getShort(header + 12 + cell * 2).toInt()
                walk(buffer.getInt(start + offset), owner)
            }
            walk(buffer.getInt(header + 8), owner)
        }
        val roots = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT tbl_name, type, rootpage FROM sqlite_master", null).use { c ->
                buildList { while (c.moveToNext()) add(Triple(c.getString(0), c.getString(1), c.getInt(2))) }
            }
        }
        walk(1, "schema")
        roots.forEach { (table, _, root) -> walk(root, table) }
        var trunk = buffer.getInt(32)
        while (trunk != 0) {
            val start = (trunk - 1) * size
            kinds[trunk] = "freelist trunk"
            repeat(buffer.getInt(start + 4)) { kinds[buffer.getInt(start + 8 + it * 4)] = "freelist leaf" }
            trunk = buffer.getInt(start)
        }
        if (autoVacuum) kinds[2] = "pointer map"
        // What is left holds the rest of a long value; the last page of such a chain names no next one.
        return (1..bytes.size / size).map {
            it to (kinds[it] ?: if (buffer.getInt((it - 1) * size) == 0) "overflow, last of its chain" else "overflow")
        }
    }
}
