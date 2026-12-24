package com.pickledgames.stardewvalleyguide.ads

import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import com.pickledgames.stardewvalleyguide.BuildConfig
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An interstitial ad unit. A villager's schedule shares the villager's (the app has no unit of its own for it). */
enum class AdPlacement(private val liveId: String) {
    Villager("ca-app-pub-5594325776314197/6267368292"),
    Crop("ca-app-pub-5594325776314197/7443050293");

    /** A debug build asks only for Google's test interstitial. */
    fun unitId(debug: Boolean): String = if (debug) TEST_UNIT_ID else liveId

    companion object {
        /** Google's published test interstitial unit. */
        const val TEST_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

        fun of(kind: DetailKind): AdPlacement = when (kind) {
            DetailKind.VillagerPage, DetailKind.VillagerSchedule -> Villager
            DetailKind.CropPage -> Crop
        }
    }
}

/**
 * The shell's interstitials (iOS `AdManager`, `034ccf35`): loads one ad per [AdPlacement] and, when the player leaves
 * a detail screen, shows it, or the Pro page in its place, as often as [policy] allows. The app uses [process], so the
 * loaded ads and what was shown outlive a rotation; a test makes its own, which stands for one process. It holds no
 * Activity or navigator (DECISIONS A22): [onDetailLeft] takes them for the call. Main thread only.
 */
class InterstitialAds(
    private val policy: AdFrequencyPolicy = AdFrequencyPolicy.process,
    private val random: Random = Random.Default,
    private val debug: Boolean = BuildConfig.DEBUG,
) {
    /** What loads are made with, from the first [preload] until the player has Pro. */
    private class Source(val sdk: AdSdk, val isPro: StateFlow<Boolean>)

    private class Slot {
        var ad: Interstitial? = null
        var loadedAt = 0L
        var loading = false

        /** The last exit that chose this placement found no ad: the next one needs no roll. */
        var deferred = false
    }

    private var source: Source? = null
    private val slots = mutableMapOf<AdPlacement, Slot>()
    private var lastShownAd = false
    private var returnedFromAd = false

    private val showing = MutableStateFlow(false)

    /** True from the call that shows an interstitial until it is gone. Nothing else full-screen may appear with it. */
    val isShowingFullScreenAd: StateFlow<Boolean> = showing.asStateFlow()

    /** When a full-screen ad or upsell was last shown or closed, on [AdFrequencyPolicy.now]'s clock; null if never. */
    var lastFullScreenAdAt: Long? = null
        private set

    /**
     * Loads what is not loaded or loading. Call it only once ads may be requested (`AdHost.mayRequestAds`), as a load
     * starts the SDK; it does nothing for a Pro player.
     */
    fun preload(sdk: AdSdk, isPro: StateFlow<Boolean>) {
        source = Source(sdk, isPro)
        AdPlacement.entries.forEach(::load)
    }

    /** Drops every loaded and loading ad; nothing more is loaded or shown until the next [preload]. */
    fun discard() {
        source = null
        slots.clear()
    }

    /** A check-off, or an action that counts as one, opens the quiet period. */
    fun onWrite(write: FarmWrite) {
        if (write is FarmWrite.CheckOff || write is FarmWrite.QuietOnly) {
            policy.suppress(AdFrequencyPolicy.QUIET_SECONDS_AFTER_CHECK_OFF)
        }
    }

    /** Holds interstitials and upsells back for [seconds] ([AdFrequencyPolicy.suppress]). */
    fun suppress(seconds: Long) = policy.suppress(seconds)

    /**
     * The player left a [kind] screen after [millis] on it, in launch number [launch]: shows an ad over [activity] or
     * calls [openPro], if this exit gets one.
     */
    fun onDetailLeft(kind: DetailKind, millis: Long, launch: Int, activity: ComponentActivity, openPro: () -> Unit) {
        if (millis < AdFrequencyPolicy.MINIMUM_DETAIL_DWELL_SECONDS * 1_000) return
        val from = source ?: return
        if (from.isPro.value) return discard()
        // Nothing shows after the player leaves the app.
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        if (!policy.allows(isPro = false, launch = launch)) return
        // As iOS: the exit after an ad is passed over, and the one after that.
        if (returnedFromAd) {
            returnedFromAd = false
            return
        }
        if (lastShownAd) {
            lastShownAd = false
            return
        }
        if (showing.value) return
        lastShownAd = attempt(AdPlacement.of(kind), activity, openPro)
        returnedFromAd = lastShownAd
    }

    private fun attempt(placement: AdPlacement, activity: ComponentActivity, openPro: () -> Unit): Boolean {
        val slot = slots.getOrPut(placement, ::Slot)
        if (random.nextInt(AdFrequencyPolicy.PLACEMENT_ODDS + 1) != 0 && !slot.deferred) return false
        val stale = slot.ad != null &&
            policy.now() - slot.loadedAt > AdFrequencyPolicy.MAX_LOADED_AD_AGE_SECONDS * 1_000
        if (stale) slot.ad = null
        val ad = slot.ad
        if (ad == null) {
            slot.deferred = true
            load(placement)
            return false
        }
        slot.deferred = false
        if (policy.takeUpsell(random)) {
            policy.recordShown()
            lastFullScreenAdAt = policy.now()
            openPro()
            return true
        }
        slot.ad = null
        showing.value = true
        ad.show(
            activity,
            onShown = {
                policy.recordShown()
                lastFullScreenAdAt = policy.now()
            },
            onClosed = {
                showing.value = false
                lastFullScreenAdAt = policy.now()
                load(placement)
            },
        )
        return true
    }

    private fun load(placement: AdPlacement) {
        val from = source ?: return
        if (from.isPro.value) return discard()
        val slot = slots.getOrPut(placement, ::Slot)
        if (slot.ad != null || slot.loading) return
        slot.loading = true
        from.sdk.loadInterstitial(placement.unitId(debug)) { ad ->
            slot.loading = false
            if (from.isPro.value) return@loadInterstitial discard()
            slot.ad = ad
            slot.loadedAt = policy.now()
        }
    }

    companion object {
        /** The process's one set of ads. */
        val process: InterstitialAds by lazy { InterstitialAds() }
    }
}
