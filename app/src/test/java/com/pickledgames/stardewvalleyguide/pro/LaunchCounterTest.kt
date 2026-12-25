package com.pickledgames.stardewvalleyguide.pro

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-604: the session number; each [LaunchCounter] stands for one process. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LaunchCounterTest {

    private val preferences: SharedPreferences = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("launch-counter-test", Context.MODE_PRIVATE)

    @Before
    fun clear() {
        preferences.edit().clear().commit()
    }

    @Test
    fun aProcessAddsOneHoweverOftenItAsks() {
        val process = LaunchCounter()

        assertEquals(1, process.session(preferences))
        assertEquals(1, process.session(preferences))
        assertEquals(1, preferences.getInt(LaunchCounter.NUMBER_OF_LOGINS, 0))

        assertEquals(2, LaunchCounter().session(preferences))
        assertEquals(2, preferences.getInt(LaunchCounter.NUMBER_OF_LOGINS, 0))
    }

    @Test
    fun theShippedAppsCountIsKept() {
        // The key version 6.1.2 wrote, spelled out: a renamed key would restart the count.
        preferences.edit().putInt("NUMBER_OF_LOGINS", 41).commit()

        assertEquals(42, LaunchCounter().session(preferences))
        assertEquals(42, preferences.getInt("NUMBER_OF_LOGINS", 0))
    }
}
