package com.pickledgames.stardewvalleyguide.backup

import android.app.Application
import android.app.backup.FullBackupDataOutput
import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.BrokenDatabases
import com.pickledgames.stardewvalleyguide.database.ProtectedOpenHelperFactory
import com.pickledgames.stardewvalleyguide.database.SeedDatabases
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.StoreHealth
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

/** ASV-700: a damaged database is not sent over the good copy of an earlier backup, and checking it keeps it. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BackupOfADamagedDatabaseTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val marker get() = ProtectedOpenHelperFactory.corruptMarker(context, StardewDatabase.DATABASE_NAME)

    private fun agent() = StardewBackupAgent().also {
        // What the framework does before any callback; `attach` itself is hidden.
        ContextWrapper::class.java.getDeclaredMethod("attachBaseContext", Context::class.java)
            .apply { isAccessible = true }
            .invoke(it, context)
    }

    /** 1 when the agent sent the files, 0 when it gave the backup up with an [IOException]. */
    private fun backUp(): Int {
        var sent = 0
        try {
            agent().sendUnlessDamaged { sent++ }
        } catch (e: IOException) {
            assertEquals("given up, so nothing was sent", 0, sent)
        }
        return sent
    }

    @Test
    fun aCorruptDatabaseIsNotSentAndIsKeptAndMarked() {
        val file = BrokenDatabases.garbage(context, StardewDatabase.DATABASE_NAME)
        val bytes = file.readBytes()

        assertEquals(0, backUp())

        assertArrayEquals(bytes, file.readBytes())
        assertTrue("the next start reports it", marker.exists())
    }

    /** The framework's own callback, which is what Android calls. */
    @Test
    fun theFrameworksCallbackIsGuarded() {
        BrokenDatabases.garbage(context, StardewDatabase.DATABASE_NAME)
        // Hidden, and public: what a size-measuring pass is handed.
        val data = FullBackupDataOutput::class.java.getConstructor(Long::class.javaPrimitiveType).newInstance(0L)

        assertThrows(IOException::class.java) { agent().onFullBackup(data) }
    }

    /** Its rows read, so it is sent, and the next start shows them, whether or not it was marked. */
    @Test
    fun aFileThatFailsACheckButReadsIsSentAndStillOpens() {
        val name = StardewDatabase.DATABASE_NAME
        val fixtures = listOf(
            BrokenDatabases::wrongFreelistCount, BrokenDatabases::nullWhereNotNull, BrokenDatabases::staleIndex,
        )
        fixtures.forEach { fixture ->
            listOf(false, true).forEach { marked ->
                context.deleteDatabase(name)
                marker.delete()
                val file = fixture(context, name)
                assertNotEquals("ok", BrokenDatabases.pragma(file, "integrity_check"))
                if (marked) {
                    marker.parentFile?.mkdirs()
                    marker.createNewFile()
                }

                assertEquals("${fixture.name}, marked $marked: sent", 1, backUp())
                assertEquals("the agent marks nothing and clears nothing", marked, marker.exists())

                val health = StoreHealth()
                val database = StardewDatabase.build(context, name, health)
                val farms = SeedDatabases.offMain {
                    database.openHelper.writableDatabase.query("SELECT * FROM Farm").use { it.count }
                        .also { database.close() }
                }
                assertFalse("${fixture.name}, marked $marked: served", health.failed.value)
                assertEquals(2, farms)
            }
        }
    }

    /** An index that covers its table must not stand in for it. */
    @Test
    fun theTableItselfIsReadWhereTheIndexWouldDo() {
        val file = BrokenDatabases.current(context, StardewDatabase.DATABASE_NAME)
        BrokenDatabases.preferLegacyIndex(file)
        assertTrue("COVERING INDEX" in BrokenDatabases.plan(file, "SELECT * FROM legacy_unmapped"))
        BrokenDatabases.damage(file, "legacy_unmapped")

        assertEquals(0, backUp())
    }

    /** Pages a start need not read: the agent reads every table and index. */
    @Test
    fun anUnreadableTableOrIndexIsHeldBackAndMarked() {
        listOf(
            "tracker_progress",
            "index_tracker_progress_farmId_domain_entityId_playerId",
            "legacy_unmapped",
            "index_legacy_unmapped_farmId_v4Column_v4Id",
            "room_master_table",
            "sqlite_sequence",
        ).forEach { page ->
            marker.delete()
            val file = BrokenDatabases.current(context, StardewDatabase.DATABASE_NAME)
            BrokenDatabases.damage(file, page)

            assertEquals(page, 0, backUp())

            assertTrue(page, marker.exists())
        }
    }

    /** The walk cannot be prepared, which says nothing about the data. */
    @Test
    fun aCheckThatFailsForAnotherReasonSendsTheFile() {
        BrokenDatabases.unpreparableIndex(context, StardewDatabase.DATABASE_NAME)

        assertEquals(1, backUp())

        assertFalse(marker.exists())
    }

    @Test
    fun aHealthyOneANewerOneAndNoneAreSent() {
        assertEquals("no database yet", 1, backUp())
        SeedDatabases.install(context, "seed.db", StardewDatabase.DATABASE_NAME)
        assertEquals("healthy", 1, backUp())
        BrokenDatabases.newer(context, StardewDatabase.DATABASE_NAME)
        assertEquals("newer: whole, only not readable by this version", 1, backUp())
        assertFalse(marker.exists())
    }
}
