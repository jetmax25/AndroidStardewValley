package com.pickledgames.stardewvalleyguide.backup

import android.app.Application
import android.app.backup.BackupAgent
import android.content.Context
import android.content.ContextWrapper
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileInputStream

/**
 * Android does not wipe an app with a backup agent before a full restore, so [StardewBackupAgent] removes the live
 * database itself (ASV-620). These drive the agent's file callback the way the framework does.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RestoreDatabaseFilesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val names = listOf("", "-wal", "-shm", "-journal").map { StardewDatabase.DATABASE_NAME + it }

    /** Stands in for the framework's write, which does nothing under Robolectric. */
    private class WritingAgent : StardewBackupAgent() {
        override fun writeRestoredFile(
            data: ParcelFileDescriptor,
            size: Long,
            destination: File,
            type: Int,
            mode: Long,
            mtime: Long,
        ) {
            destination.parentFile!!.mkdirs()
            FileInputStream(data.fileDescriptor).use { input -> destination.outputStream().use { input.copyTo(it) } }
        }
    }

    private val agent = WritingAgent().also {
        // What the framework does before any callback; `attach` itself is hidden.
        ContextWrapper::class.java.getDeclaredMethod("attachBaseContext", Context::class.java)
            .apply { isAccessible = true }
            .invoke(it, context)
    }

    private fun databaseFile(name: String): File = context.getDatabasePath(name)

    private fun seedLiveDatabase() {
        databaseFile(names.first()).parentFile!!.mkdirs()
        names.forEach { databaseFile(it).writeText("live $it") }
    }

    private fun restore(destination: File, contents: String) {
        val source = folder.newFile().apply { writeText(contents) }
        ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use {
            agent.onRestoreFile(it, source.length(), destination, BackupAgent.TYPE_FILE, 384L, 0L)
        }
    }

    /** The database files now on disk, with their contents. */
    private fun databaseFiles(): Map<String, String> =
        names.filter { databaseFile(it).exists() }.associateWith { databaseFile(it).readText() }

    @Test
    fun staleSideFilesAreGoneAfterTheMainFileIsRestored() {
        seedLiveDatabase()

        restore(databaseFile("STARDEW"), "restored main")

        assertEquals(mapOf("STARDEW" to "restored main"), databaseFiles())
    }

    @Test
    fun aWalRestoredBeforeTheMainFileIsKept() {
        seedLiveDatabase()

        restore(databaseFile("STARDEW-wal"), "restored wal")
        restore(databaseFile("STARDEW"), "restored main")

        assertEquals(mapOf("STARDEW" to "restored main", "STARDEW-wal" to "restored wal"), databaseFiles())
    }

    /** A leftover `.bak` would be moved over the restored file on the next load (ASV-622). */
    @Test
    fun aRestoredPreferencesFileLosesItsLeftoverBak() {
        val folder = File(context.dataDir, "shared_prefs").apply { mkdirs() }
        val restored = File(folder, "PREFS.xml.bak").apply { writeText("old") }
        val other = File(folder, "today.xml.bak").apply { writeText("old") }

        restore(File(folder, "PREFS.xml"), "<map />")

        assertEquals(false, restored.exists())
        assertEquals("only the restored file's", true, other.exists())
        assertEquals("<map />", File(folder, "PREFS.xml").readText())
    }

    @Test
    fun aRestoreWithNoDatabaseFileLeavesTheLiveOneAlone() {
        seedLiveDatabase()
        val preferences = File(context.dataDir, "shared_prefs/PREFS.xml").apply { parentFile!!.mkdirs() }
        // The same file name outside the database folder is not the database.
        val namesake = File(context.filesDir, "STARDEW")

        restore(preferences, "<map />")
        restore(namesake, "not a database")

        assertEquals(names.associateWith { "live $it" }, databaseFiles())
        assertEquals("<map />", preferences.readText())
    }
}
