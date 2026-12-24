package com.pickledgames.stardewvalleyguide.ads

import android.os.SystemClock
import kotlin.random.Random

/**
 * How often a player sees a full-screen ad (iOS `AdFrequencyPolicy` and `AdManager`, `034ccf35`), with what this
 * process has shown so far. The app uses [process], so a rotation resets nothing; a test makes its own, which stands
 * for one process. It holds no Activity (DECISIONS A22). Main thread only. Times are [now]'s, in milliseconds.
 *
 * Changing a value here changes the ad load of every player: it needs the owner's approval.
 */
class AdFrequencyPolicy(val now: () -> Long = SystemClock::elapsedRealtime) {

    private var shown = 0
    private var upsells = 0
    private var lastShownAt: Long? = null
    private var suppressedUntil: Long? = null

    /** Whether an interstitial or an upsell may show now. [launch] is this launch's number, from 1. */
    fun allows(isPro: Boolean, launch: Int): Boolean =
        allowsFullScreenAd(isPro, launch, shown, lastShownAt, now(), suppressedUntil)

    /** Holds full-screen ads back for [seconds]. Only ever extends: a shorter request cuts no longer one short. */
    fun suppress(seconds: Long) {
        val until = now() + seconds * 1_000
        suppressedUntil = maxOf(until, suppressedUntil ?: until)
    }

    /** Counts one full-screen showing against the session cap and starts the gap before the next. */
    fun recordShown() {
        shown++
        lastShownAt = now()
    }

    /** True when the upsell is to show instead of the ad (1 in [UPSELL_ODDS]), counting it against its own cap. */
    fun takeUpsell(random: Random): Boolean {
        if (upsells >= MAX_UPGRADE_PROMPTS_PER_SESSION || random.nextInt(UPSELL_ODDS) != 0) return false
        upsells++
        return true
    }

    companion object {
        const val INTERSTITIAL_FREE_SESSIONS = 3
        const val MAX_INTERSTITIALS_PER_SESSION = 3
        const val MIN_SECONDS_BETWEEN_INTERSTITIALS = 180L
        const val QUIET_SECONDS_AFTER_CHECK_OFF = 120L
        const val MINIMUM_DETAIL_DWELL_SECONDS = 7L

        /** Each eligible exit shows with chance 1 in (this + 1). */
        const val PLACEMENT_ODDS = 3
        const val UPSELL_ODDS = 4
        const val MAX_UPGRADE_PROMPTS_PER_SESSION = 2

        /** Google expires a loaded interstitial after an hour; ours is dropped a little before. */
        const val MAX_LOADED_AD_AGE_SECONDS = 55L * 60

        /** The process's one memory. */
        val process: AdFrequencyPolicy by lazy { AdFrequencyPolicy() }

        /** The pure gate (iOS `allowsFullScreenAd`). */
        fun allowsFullScreenAd(
            isAdFree: Boolean,
            launchCount: Int,
            shownThisSession: Int,
            lastShownAt: Long?,
            now: Long,
            suppressedUntil: Long? = null,
        ): Boolean = !isAdFree &&
            (suppressedUntil == null || now >= suppressedUntil) &&
            launchCount > INTERSTITIAL_FREE_SESSIONS &&
            shownThisSession < MAX_INTERSTITIALS_PER_SESSION &&
            (lastShownAt == null || now - lastShownAt >= MIN_SECONDS_BETWEEN_INTERSTITIALS * 1_000)
    }
}
