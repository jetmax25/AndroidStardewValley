package com.pickledgames.stardewvalleyguide.ads

import android.os.Build
import android.util.Log
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import com.pickledgames.stardewvalleyguide.ui.shell.shellSidebarWidthDp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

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
     * a screen does not cancel it. A check Play did not answer (`refresh` false, or a throw) is forgotten, so the next
     * activity asks again.
     */
    fun checkPurchases(purchases: ProPurchases): Deferred<Unit> {
        purchaseCheck?.let { return it }
        // Lazy, so it is remembered before it can finish and forget itself.
        val check = scope.async(start = CoroutineStart.LAZY) {
            val answered = try {
                purchases.refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Could not ask Play", error)
                false
            }
            if (!answered) purchaseCheck = null
        }
        purchaseCheck = check
        check.start()
        return check
    }

    /**
     * UMP: update the consent information, then show the form if one is required, once per process. An error is
     * logged and the pass goes on: [AdSdk.canRequestAds] still decides (iOS `umpThenTracking`). The form waits for the
     * activity to be resumed, and [isPro] stops the pass before it.
     */
    suspend fun consent(activity: ComponentActivity, sdk: AdSdk, debugEea: Boolean, isPro: () -> Boolean) {
        consentLock.withLock {
            if (consentDone || isPro()) return
            sdk.updateConsentInfo(activity, debugEea)?.let { Log.w(TAG, "Consent info update failed", it) }
            activity.withResumed {}
            if (isPro()) return
            ConsentForms.opened()
            try {
                sdk.showConsentFormIfRequired(activity)?.let { Log.w(TAG, "Consent form failed", it) }
            } finally {
                ConsentForms.closed()
            }
            consentDone = true
        }
    }

    companion object {
        /** The process's one memory. */
        val process: AdStartup get() = remembered ?: AdStartup().also { remembered = it }
        private var remembered: AdStartup? = null

        /** For a test: a new process, one that has done nothing yet. */
        @VisibleForTesting
        fun forgetProcess() {
            remembered = null
        }
    }
}

/**
 * The ads of one shell activity (iOS `AdHostController`, `034ccf35`), owned by `ShellServices`: the entitlement
 * check, then consent, then the SDK, then the banner [Banner] draws. A Pro player gets none of it, and Pro is
 * checked again after every wait. Built in `onCreate`; the work starts once the activity is resumed.
 */
class AdHost(
    private val activity: ComponentActivity,
    val sdk: AdSdk,
    private val purchases: ProPurchases,
    val isPro: StateFlow<Boolean>,
    private val startup: AdStartup = AdStartup.process,
    private val debug: Boolean = BuildConfig.DEBUG,
    private val sideInsetsPx: (ComponentActivity) -> Int = ::sideInsets,
) {
    private var banner by mutableStateOf<AdBanner?>(null)
    private var loaded by mutableStateOf(false)
    private val adsAllowed = MutableStateFlow(false)

    /** True once this activity may request ads: the SDK has started for a free player. False again once Pro. */
    val mayRequestAds: StateFlow<Boolean> = adsAllowed.asStateFlow()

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
            adsAllowed.value = false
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

        val debugEea = debug && activity.intent.getBooleanExtra(EXTRA_UMP_EEA, false)
        startup.consent(activity, sdk, debugEea) { isPro.value }
        if (isPro.value || !sdk.canRequestAds()) return

        // Nothing starts behind a player who has left: each step waits for the activity to be resumed again.
        activity.withResumed {}
        if (isPro.value) return
        sdk.initialize()
        activity.withResumed {}
        if (isPro.value) return
        adsAllowed.value = true

        val unitId = if (debug) DEBUG_BANNER_UNIT_ID else activity.getString(R.string.banner_ad_id)
        val new = sdk.banner(activity, unitId, bannerWidthDp())
        banner = new
        new.load {
            if (isPro.value) removeBanner() else if (banner === new) loaded = true
        }
    }

    /**
     * The width of the shell's content area: clear of the side insets (a landscape navigation bar, a cutout), as iOS
     * sizes to its safe width, and of the split shell's sidebar (ASV-670), under which the banner never goes.
     */
    private fun bannerWidthDp(): Int {
        val metrics = activity.resources.displayMetrics
        return activity.resources.configuration.screenWidthDp - (sideInsetsPx(activity) / metrics.density).roundToInt() -
            activity.shellSidebarWidthDp()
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
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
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

/**
 * What the left and right insets still take of `screenWidthDp`, in px. Android 15 draws an app of this target edge to
 * edge and counts the insets in `screenWidthDp`; earlier versions already leave them out, so subtracting there would
 * take them twice. [windowInsets] is for tests; null reads [activity]'s window.
 */
internal fun sideInsets(activity: ComponentActivity, windowInsets: android.view.WindowInsets? = null): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return 0
    val insets = (windowInsets ?: activity.windowManager.currentWindowMetrics.windowInsets).getInsetsIgnoringVisibility(
        android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout(),
    )
    return insets.left + insets.right
}

private const val TAG = "AdHost"
