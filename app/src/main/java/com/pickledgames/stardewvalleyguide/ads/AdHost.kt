package com.pickledgames.stardewvalleyguide.ads

import android.util.Log
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.pickledgames.stardewvalleyguide.BuildConfig
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.pro.ProPurchases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * What an app process does once before its ads, kept outside the activity so a rotation does not repeat it
 * (ASV-605). Each step counts as done when it completes, not when it starts: a consent pass cut short with its
 * activity runs again in the next one. It holds no Activity (DECISIONS A22); [consent] takes one for the call.
 * Main thread only. The app uses [process]; a test makes its own, which stands for one process.
 */
class AdStartup(private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)) {

    private var purchaseCheck: Deferred<Unit>? = null
    private val consentLock = Mutex()
    private var consentDone = false

    /**
     * Play, asked for owned purchases once (iOS `AppDelegate.swift:35-36`): it finds a purchase made elsewhere and
     * retries a failed acknowledgement, which Play would otherwise refund. It runs in this object's scope, so leaving
     * a screen does not cancel it.
     */
    fun checkPurchases(purchases: ProPurchases): Deferred<Unit> = purchaseCheck ?: scope.async {
        try {
            purchases.refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Could not ask Play", error)
        }
        Unit
    }.also { purchaseCheck = it }

    /**
     * UMP: update the consent information, then show the form if one is required, once per process. An error is
     * logged and the pass goes on: [AdSdk.canRequestAds] still decides (iOS `umpThenTracking`). [isPro] stops it
     * before the form.
     */
    suspend fun consent(activity: ComponentActivity, sdk: AdSdk, debugEea: Boolean, isPro: () -> Boolean) {
        consentLock.withLock {
            if (consentDone || isPro()) return
            sdk.updateConsentInfo(activity, debugEea)?.let { Log.w(TAG, "Consent info update failed", it) }
            if (isPro()) return
            sdk.showConsentFormIfRequired(activity)?.let { Log.w(TAG, "Consent form failed", it) }
            consentDone = true
        }
    }

    companion object {
        /** The process's one memory. */
        val process: AdStartup by lazy { AdStartup() }
    }
}

/**
 * The ads of one shell activity (iOS `AdHostController`, `034ccf35`), owned by `ShellServices`: the entitlement
 * check, then consent, then the SDK, then the banner [Banner] draws. A Pro player gets none of it, and Pro is
 * checked again after every wait. Built in `onCreate`; the work starts once the activity is resumed.
 */
class AdHost(
    private val activity: ComponentActivity,
    private val sdk: AdSdk,
    private val purchases: ProPurchases,
    private val isPro: StateFlow<Boolean>,
    private val startup: AdStartup = AdStartup.process,
) {
    private var banner by mutableStateOf<AdBanner?>(null)
    private var loaded by mutableStateOf(false)

    init {
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                banner?.resume()
            }

            override fun onPause(owner: LifecycleOwner) {
                banner?.pause()
            }

            override fun onDestroy(owner: LifecycleOwner) = removeBanner()
        })
        activity.lifecycleScope.launch {
            isPro.first { it }
            removeBanner()
        }
        activity.lifecycleScope.launch {
            activity.withResumed {}
            try {
                run()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // A missing or broken SDK shows the player nothing.
                Log.w(TAG, "Ads did not start", error)
                removeBanner()
            }
        }
    }

    private suspend fun run() {
        val check = startup.checkPurchases(purchases)
        if (isPro.value) return
        withTimeoutOrNull(PURCHASE_CHECK_TIMEOUT_MS) { check.await() }
        if (isPro.value) return

        val debugEea = BuildConfig.DEBUG && activity.intent.getBooleanExtra(EXTRA_UMP_EEA, false)
        startup.consent(activity, sdk, debugEea) { isPro.value }
        if (isPro.value || !sdk.canRequestAds()) return

        sdk.initialize()
        if (isPro.value) return

        val unitId = if (BuildConfig.DEBUG) DEBUG_BANNER_UNIT_ID else activity.getString(R.string.banner_ad_id)
        val new = sdk.banner(activity, unitId)
        banner = new
        new.load {
            if (isPro.value) removeBanner() else if (banner === new) loaded = true
        }
    }

    /** Collapses and destroys the banner; safe with none, and safe twice. */
    fun removeBanner() {
        val old = banner ?: return
        banner = null
        loaded = false
        (old.view.parent as? ViewGroup)?.removeView(old.view)
        old.destroy()
    }

    /** The banner above the tab strip: nothing, not even a gap, until an ad arrives; then it fades in over a second. */
    @Composable
    fun Banner() {
        val current = banner ?: return
        if (!loaded) return
        key(current) {
            val alpha = remember { Animatable(0f) }
            LaunchedEffect(Unit) { alpha.animateTo(1f, tween(FADE_MS)) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(current.heightDp.dp)
                    .alpha(alpha.value)
                    .testTag(BANNER_TAG),
            ) {
                AndroidView(factory = {
                    (current.view.parent as? ViewGroup)?.removeView(current.view)
                    current.view
                })
            }
        }
    }

    companion object {
        /** The launch intent's boolean extra that asks UMP, on a debug build, as a device in the EEA. */
        const val EXTRA_UMP_EEA = "ump_eea"

        /** Google's published test unit for an anchored adaptive banner; release builds use `banner_ad_id`. */
        const val DEBUG_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"

        const val BANNER_TAG = "shell_banner"

        internal const val PURCHASE_CHECK_TIMEOUT_MS = 5_000L
        private const val FADE_MS = 1_000

        /** The app's ads over [activity]; null where the application is not [StardewApp] (a test's). */
        fun create(activity: ComponentActivity): AdHost? {
            val app = activity.application as? StardewApp ?: return null
            return AdHost(activity, app.adSdk(), app.component.purchasesManager(), ProEntitlement.get(app).isPro)
        }
    }
}

private const val TAG = "AdHost"
