package com.pickledgames.stardewvalleyguide.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.BrokenDatabases
import com.pickledgames.stardewvalleyguide.database.SeedDatabases
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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

    /** 1 when the agent sent the files, 0 when it gave the backup up with an [IOException]. */
    private fun backUp(): Int {
        val agent = StardewBackupAgent()
        // What the framework does before any callback; `attach` itself is hidden.
        ContextWrapper::class.java.getDeclaredMethod("attachBaseContext", Context::class.java)
            .apply { isAccessible = true }
            .invoke(agent, context)
        var sent = 0
        try {
            agent.sendUnlessDamaged { sent++ }
        } catch (e: IOException) {
            assertEquals("given up, so nothing was sent", 0, sent)
        }
        return sent
    }

    @Test
    fun aCorruptDatabaseIsNotSentAndIsKept() {
        val file = BrokenDatabases.garbage(context, StardewDatabase.DATABASE_NAME)
        val bytes = file.readBytes()

        assertEquals(0, backUp())

        assertArrayEquals(bytes, file.readBytes())
    }

    @Test
    fun aHealthyOneANewerOneAndNoneAreSent() {
        assertEquals("no database yet", 1, backUp())
        SeedDatabases.install(context, "seed.db", StardewDatabase.DATABASE_NAME)
        assertEquals("healthy", 1, backUp())
        BrokenDatabases.newer(context, StardewDatabase.DATABASE_NAME)
        assertEquals("newer: whole, only not readable by this version", 1, backUp())
    }
}
