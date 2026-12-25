package com.pickledgames.stardewvalleyguide

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The Mobile Ads SDK is never started by [StardewApp] itself (ASV-605, BACKLOG 5.9): the shell starts it behind
 * consent, and a Pro player not at all (`ads/AdHostTest`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = StardewAppAdsInitTest.RecordingStardewApp::class, sdk = [35])
class StardewAppAdsInitTest {

    @Test
    fun onCreateAsksTheAdSdkForNothing() {
        val app = ApplicationProvider.getApplicationContext<RecordingStardewApp>()
        // A start that onCreate posts to the main thread counts too.
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(emptyList<String>(), app.sdk.calls)
    }

    /** A call to the real SDK goes past the fake, so the source is read: only the [AdSdk] seam may make it. */
    @Test
    fun onlyTheAdSdkSeamStartsTheMobileAdsSdk() {
        val starts = listOf("src/main/java", "src/release/java", "src/debug/java").flatMap { root ->
            File(root).walk().filter { it.isFile && "MobileAds.initialize" in it.readText() }
                .map { it.invariantSeparatorsPath }.toList()
        }
        assertEquals(listOf("src/main/java/com/pickledgames/stardewvalleyguide/ads/AdSdk.kt"), starts)
    }

    /** The real app, with the consent and ads SDKs replaced by a recorder. */
    class RecordingStardewApp : StardewApp() {
        override fun reviewRequester(): ReviewRequester = NoReviewRequester

        val sdk = FakeAdSdk()

        override fun adSdk(): AdSdk = sdk
    }
}
