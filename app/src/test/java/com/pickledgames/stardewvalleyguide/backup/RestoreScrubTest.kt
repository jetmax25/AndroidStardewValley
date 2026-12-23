package com.pickledgames.stardewvalleyguide.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RestoreScrubTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)

    private fun seed() {
        prefs.edit()
            .putBoolean("is_pro", true)
            .putBoolean("muted", true)
            .putInt("SELECTED_FARM_ID", 3)
            .commit()
    }

    private val kept = mapOf<String, Any>("muted" to true, "SELECTED_FARM_ID" to 3)

    @Test
    fun scrubRemovesOnlyTheProFlag() {
        seed()

        RestoreScrub.scrub(context)

        assertEquals(kept, prefs.all)
    }

    @Test
    fun theBackupAgentScrubsWhenARestoreFinishes() {
        seed()
        val agent = StardewBackupAgent()
        // What the framework does before any callback; `attach` itself is hidden.
        ContextWrapper::class.java.getDeclaredMethod("attachBaseContext", Context::class.java)
            .apply { isAccessible = true }
            .invoke(agent, context)

        agent.onRestoreFinished()

        assertEquals(kept, prefs.all)
    }
}
