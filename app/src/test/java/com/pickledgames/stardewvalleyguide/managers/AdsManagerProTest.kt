package com.pickledgames.stardewvalleyguide.managers

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.OnPaidEventListener
import com.google.android.gms.ads.ResponseInfo
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.NoAdSdk
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Random

/** Full-screen ads and the saved Pro state, with Google Play never confirming a purchase (there is none here). */
@RunWith(RobolectricTestRunner::class)
@Config(application = AdsManagerProTest.NoAdsSdkApp::class, sdk = [35])
class AdsManagerProTest {

    private val app = ApplicationProvider.getApplicationContext<StardewApp>()
    private val preferences: SharedPreferences = app.getSharedPreferences("ads_manager_pro_test", Context.MODE_PRIVATE)
    private val activity: Activity = Robolectric.buildActivity(Activity::class.java).get()
    private var adsLoaded = 0
    private var loading: InterstitialAdLoadCallback? = null
    private val ad = RecordingAd()

    @Test
    fun aSavedProOwner_getsNoAd_beforeGooglePlayAnswers() {
        val purchases = purchasesManager(savedPro = true)
        assertTrue(purchases.isPro)
        assertFalse("Google Play has not confirmed anything", purchases.isProSubject.hasValue())

        adsManager(purchases).showAdFor(AdsManager.FISH_FRAGMENT, activity)

        assertEquals(0, adsLoaded)
    }

    @Test
    fun aFreePlayer_stillGetsAds() {
        adsManager(purchasesManager(savedPro = false)).showAdFor(AdsManager.FISH_FRAGMENT, activity)

        assertEquals(1, adsLoaded)
    }

    @Test
    fun buyingPro_stopsAdsAtOnce() {
        val purchases = purchasesManager(savedPro = false)
        val ads = adsManager(purchases)
        purchases.toggleProState()

        ads.showAdFor(AdsManager.FISH_FRAGMENT, activity)

        assertEquals(0, adsLoaded)
    }

    @Test
    fun anAdThatLoadsAfterProTurnsOnIsNotShown() {
        val purchases = purchasesManager(savedPro = false)
        adsManager(purchases).showAdFor(AdsManager.FISH_FRAGMENT, activity)
        purchases.toggleProState()

        checkNotNull(loading).onAdLoaded(ad)

        assertEquals(emptyList<Activity>(), ad.shownOver)
    }

    @Test
    fun aFreePlayersAdIsShownWhenItLoads() {
        adsManager(purchasesManager(savedPro = false)).showAdFor(AdsManager.FISH_FRAGMENT, activity)

        checkNotNull(loading).onAdLoaded(ad)

        assertEquals(listOf(activity), ad.shownOver)
    }

    private fun purchasesManager(savedPro: Boolean): PurchasesManager {
        preferences.edit().putBoolean("is_pro", savedPro).commit()
        return PurchasesManager(app, { error("No analytics here") }, preferences)
    }

    /** An [AdsManager] whose dice always pick "show an ad", counting loads in place of the SDK. */
    private fun adsManager(purchases: PurchasesManager) = AdsManager(
        app,
        purchases,
        random = object : Random() {
            override fun nextInt(bound: Int): Int = 0
        },
        loadAd = { _, _, _, callback ->
            adsLoaded++
            loading = callback
        },
    )

    /** A loaded ad that records where it was shown. */
    private class RecordingAd : InterstitialAd() {
        val shownOver = mutableListOf<Activity>()

        override fun show(activity: Activity) {
            shownOver += activity
        }

        override fun getAdUnitId(): String = ""
        override fun setFullScreenContentCallback(callback: FullScreenContentCallback?) = Unit
        override fun getFullScreenContentCallback(): FullScreenContentCallback? = null
        override fun setImmersiveMode(immersive: Boolean) = Unit
        override fun getResponseInfo(): ResponseInfo = error("not used")
        override fun setOnPaidEventListener(listener: OnPaidEventListener?) = Unit
        override fun getOnPaidEventListener(): OnPaidEventListener? = null
        override fun getPlacementId(): Long = 0
        override fun setPlacementId(placementId: Long) = Unit
    }

    /** The real app without starting the Mobile Ads SDK. */
    class NoAdsSdkApp : StardewApp() {
        override fun reviewRequester(): ReviewRequester = NoReviewRequester

        override fun initializeAds() = Unit

        override fun adSdk(): AdSdk = NoAdSdk
    }
}
