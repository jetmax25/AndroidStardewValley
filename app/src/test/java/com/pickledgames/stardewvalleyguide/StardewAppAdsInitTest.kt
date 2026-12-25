package com.pickledgames.stardewvalleyguide

import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.NoAdSdk
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Mobile Ads SDK is started only when asked (ASV-605, BACKLOG 5.9): not from [StardewApp.onCreate], so the new
 * shell starts it behind consent and a Pro player not at all.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = StardewAppAdsInitTest.RecordingStardewApp::class, sdk = [35])
class StardewAppAdsInitTest {

    @Test
    fun onCreate_startsNoAdsSdk_andStartAdsSdkDoes() {
        val app = ApplicationProvider.getApplicationContext<RecordingStardewApp>()
        assertEquals(0, app.adsInitializations)

        app.startAdsSdk()

        assertEquals(1, app.adsInitializations)
    }

    /** The real app, with the SDK call replaced by a counter. */
    class RecordingStardewApp : StardewApp() {
        override fun reviewRequester(): ReviewRequester = NoReviewRequester

        var adsInitializations = 0
            private set

        override fun initializeAds() {
            adsInitializations++
        }

        override fun adSdk(): AdSdk = NoAdSdk
    }
}
