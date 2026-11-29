package com.pickledgames.stardewvalleyguide

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Proves the Mobile Ads SDK is started from [StardewApp.onCreate] (ASV-002).
 * Before, its only call site was the unreachable age-verification screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = StardewAppAdsInitTest.RecordingStardewApp::class, sdk = [35])
class StardewAppAdsInitTest {

    @Test
    fun onCreate_initializesAdsOnce() {
        val app = ApplicationProvider.getApplicationContext<RecordingStardewApp>()
        assertEquals(1, app.adsInitializations)
    }

    /** The real app, with the SDK call replaced by a counter. */
    class RecordingStardewApp : StardewApp() {
        var adsInitializations = 0
            private set

        override fun initializeAds() {
            adsInitializations++
        }
    }
}
