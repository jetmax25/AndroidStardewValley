package com.pickledgames.stardewvalleyguide.ads

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.View
import androidx.annotation.VisibleForTesting
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * The seam over UMP and the Mobile Ads SDK (ASV-605): [GmsAdSdk] in the app, a fake in a test. Every call is made on
 * the main thread. An implementation is process-wide and holds no Activity: a call that needs one takes it.
 */
interface AdSdk {
    /** UMP `requestConsentInfoUpdate`; the error, or null. [debugEea] asks as a device in the EEA (debug builds). */
    suspend fun updateConsentInfo(activity: Activity, debugEea: Boolean): Throwable?

    /** UMP `loadAndShowConsentFormIfRequired`, until the form (if any) is gone; the error, or null. */
    suspend fun showConsentFormIfRequired(activity: Activity): Throwable?

    fun canRequestAds(): Boolean

    /** True when UMP says the privacy-options entry point must be shown. */
    val privacyOptionsRequired: Boolean

    fun showPrivacyOptionsForm(activity: Activity, completion: (Throwable?) -> Unit)

    /** `MobileAds.initialize`, until the SDK reports it has started. */
    suspend fun initialize()

    /** An anchored adaptive banner over [activity], [widthDp] wide, not yet loaded. */
    fun banner(activity: Activity, unitId: String, widthDp: Int): AdBanner

    /** Asks for an interstitial; [onResult] gets it, or null when none came. */
    fun loadInterstitial(unitId: String, onResult: (Interstitial?) -> Unit)
}

/** One loaded interstitial, to show once. It holds no Activity. */
interface Interstitial {
    /** Shows it over [activity]. [onShown] once it is on screen; [onClosed] once it is gone, or could not show. */
    fun show(activity: Activity, onShown: () -> Unit, onClosed: () -> Unit)
}

/** One banner. Its [view] belongs to the activity it was built over, and dies with it. */
interface AdBanner {
    val view: View

    /** The height the banner takes once it has an ad. */
    val heightDp: Int

    /** Asks for an ad; [onLoaded] runs each time one arrives. */
    fun load(onLoaded: () -> Unit)

    fun pause()

    fun resume()

    fun destroy()
}

/** What has an [AdSdk]: `StardewApp`. */
interface AdSdkProvider {
    fun adSdk(): AdSdk
}

/**
 * Whether a consent or privacy form is up, so that nothing else is put over it (ASV-607: the review prompt). The ad
 * code says so around each form; process-wide, main thread only.
 */
object ConsentForms {
    private var up = 0

    val isShowing: Boolean get() = up > 0

    fun opened() {
        up++
    }

    fun closed() {
        if (up > 0) up--
    }

    /** For a test: a new process, with no form up (a test may leave one open). */
    @VisibleForTesting
    fun forget() {
        up = 0
    }
}

/** An [AdSdk] that does nothing: no consent form, no ad. */
object NoAdSdk : AdSdk {
    override suspend fun updateConsentInfo(activity: Activity, debugEea: Boolean): Throwable? = null

    override suspend fun showConsentFormIfRequired(activity: Activity): Throwable? = null

    override fun canRequestAds(): Boolean = false

    override val privacyOptionsRequired: Boolean = false

    override fun showPrivacyOptionsForm(activity: Activity, completion: (Throwable?) -> Unit) = completion(null)

    override suspend fun initialize() = Unit

    override fun loadInterstitial(unitId: String, onResult: (Interstitial?) -> Unit) = onResult(null)

    override fun banner(activity: Activity, unitId: String, widthDp: Int): AdBanner = object : AdBanner {
        override val view = View(activity)
        override val heightDp = 0
        override fun load(onLoaded: () -> Unit) = Unit
        override fun pause() = Unit
        override fun resume() = Unit
        override fun destroy() = Unit
    }
}

/**
 * The real SDKs (iOS `AdHostController.umpThenTracking`, `startMobileAds`, `034ccf35`; ATT is iOS only). It cannot be
 * built under Robolectric, so a test application that forgets to override `StardewApp.adSdk` fails instead of asking
 * Google for consent or an ad.
 */
class GmsAdSdk(context: Context) : AdSdk {

    private val application: Context = context.applicationContext

    init {
        check(Build.FINGERPRINT != "robolectric") {
            "A test reached the real consent and ads SDKs: its application must override StardewApp.adSdk()"
        }
    }

    private val consent: ConsentInformation
        get() = UserMessagingPlatform.getConsentInformation(application)

    override suspend fun updateConsentInfo(activity: Activity, debugEea: Boolean): Throwable? =
        suspendCancellableCoroutine { continuation ->
            val parameters = ConsentRequestParameters.Builder().apply {
                if (debugEea) {
                    setConsentDebugSettings(
                        ConsentDebugSettings.Builder(application)
                            .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                            .build(),
                    )
                }
            }.build()
            consent.requestConsentInfoUpdate(
                activity,
                parameters,
                { continuation.resume(null) },
                { error -> continuation.resume(IllegalStateException("UMP ${error.errorCode}: ${error.message}")) },
            )
        }

    override suspend fun showConsentFormIfRequired(activity: Activity): Throwable? =
        suspendCancellableCoroutine { continuation ->
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                continuation.resume(error?.let { IllegalStateException("UMP ${it.errorCode}: ${it.message}") })
            }
        }

    override fun canRequestAds(): Boolean = consent.canRequestAds()

    override val privacyOptionsRequired: Boolean
        get() = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    override fun showPrivacyOptionsForm(activity: Activity, completion: (Throwable?) -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            completion(error?.let { IllegalStateException("UMP ${it.errorCode}: ${it.message}") })
        }
    }

    override suspend fun initialize() = suspendCancellableCoroutine { continuation ->
        MobileAds.initialize(application) { continuation.resume(Unit) }
    }

    override fun banner(activity: Activity, unitId: String, widthDp: Int): AdBanner =
        GmsAdBanner(activity, unitId, widthDp)

    override fun loadInterstitial(unitId: String, onResult: (Interstitial?) -> Unit) {
        InterstitialAd.load(
            application,
            unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) = onResult(GmsInterstitial(ad))

                override fun onAdFailedToLoad(error: LoadAdError) = onResult(null)
            },
        )
    }
}

private class GmsInterstitial(private val ad: InterstitialAd) : Interstitial {
    override fun show(activity: Activity, onShown: () -> Unit, onClosed: () -> Unit) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() = onShown()

            override fun onAdDismissedFullScreenContent() = onClosed()

            override fun onAdFailedToShowFullScreenContent(error: AdError) = onClosed()
        }
        ad.show(activity)
    }
}

private class GmsAdBanner(activity: Activity, unitId: String, widthDp: Int) : AdBanner {

    private val size: AdSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp)

    override val view = AdView(activity).apply {
        setAdSize(size)
        adUnitId = unitId
    }

    override val heightDp: Int = size.height

    override fun load(onLoaded: () -> Unit) {
        view.adListener = object : AdListener() {
            override fun onAdLoaded() = onLoaded()
        }
        view.loadAd(AdRequest.Builder().build())
    }

    override fun pause() = view.pause()

    override fun resume() = view.resume()

    override fun destroy() = view.destroy()
}
