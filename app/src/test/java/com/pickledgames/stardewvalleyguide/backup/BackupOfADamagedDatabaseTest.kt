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

    /** Damage SQLite reports in its answer, without throwing. */
    @Test
    fun aCheckThatAnswersWithAProblemHoldsTheBackup() {
        val file = BrokenDatabases.nullWhereNotNull(context, StardewDatabase.DATABASE_NAME)
        assertNotEquals("ok", BrokenDatabases.pragma(file, "quick_check"))

        assertEquals(0, backUp())
    }

    @Test
    fun aMarkedDatabaseGetsTheWholeCheck() {
        BrokenDatabases.mismatchedIndex(context, StardewDatabase.DATABASE_NAME)
        assertEquals("an unmarked one gets the quick check", 1, backUp())
        marker.parentFile?.mkdirs()
        marker.createNewFile()

        assertEquals(0, backUp())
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
