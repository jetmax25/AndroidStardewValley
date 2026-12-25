package com.pickledgames.stardewvalleyguide.review

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.pickledgames.stardewvalleyguide.BuildConfig
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.ConsentForms
import com.pickledgames.stardewvalleyguide.ads.InterstitialAds
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the review prompt asks of the full-screen ads. */
interface FullScreenAds {
    /** A full-screen ad is on screen. */
    val isShowing: Boolean

    /** When one was last shown or dismissed, on the prompt's clock; null when none has been. */
    val lastActivityAt: Long?

    /** Holds full-screen ads back for [millis]. */
    fun suppress(millis: Long)
}

/**
 * The shell's interstitials as the prompt reads them (ASV-606). Their clock is the prompt's, `elapsedRealtime`. The Pro
 * page shown in an ad's place never reads as showing; it only sets [lastActivityAt].
 */
class InterstitialFullScreenAds(val interstitials: InterstitialAds) : FullScreenAds {
    override val isShowing: Boolean get() = interstitials.isShowingFullScreenAd.value

    override val lastActivityAt: Long? get() = interstitials.lastFullScreenAdAt

    /** The interstitials count in seconds. */
    override fun suppress(millis: Long) = interstitials.suppress(millis / 1_000)
}

/**
 * When the prompt must not ask (iOS `ReviewPromptSuppression`, `ShellHostViewController.swift` at `034ccf35`): while the
 * Pro page or a save import is on screen or a purchase or restore is in flight, and for [QUIET_PERIOD_MS] after the last
 * of them ends. A purchase whose result never arrives stops holding after [PURCHASE_CAP_MS]. Main thread only.
 */
class ReviewSuppression(private val now: () -> Long) {
    enum class Reason { SAVE_IMPORT, PAYWALL, PURCHASE }

    private val activeSince = mutableMapOf<Reason, Long>()
    private var lastEndedAt: Long? = null

    /**
     * Setting a reason to what it already is changes nothing, but a purchase's end is a result Play just showed, so it
     * always starts the quiet period, even when that purchase was already past the cap.
     */
    fun set(reason: Reason, active: Boolean) {
        if (active) {
            if (reason !in activeSince) activeSince[reason] = now()
        } else if (activeSince.remove(reason) != null || reason == Reason.PURCHASE) {
            lastEndedAt = now()
        }
    }

    val isSuppressed: Boolean
        get() {
            val now = now()
            val stale = activeSince[Reason.PURCHASE]?.takeIf { now - it >= PURCHASE_CAP_MS }
            if (stale != null) {
                // Treated as ended at the cap.
                activeSince.remove(Reason.PURCHASE)
                lastEndedAt = maxOf(lastEndedAt ?: 0, stale + PURCHASE_CAP_MS)
            }
            if (activeSince.isNotEmpty()) return true
            val ended = lastEndedAt ?: return false
            return now - ended < QUIET_PERIOD_MS
        }

    companion object {
        const val QUIET_PERIOD_MS = 60_000L
        const val PURCHASE_CAP_MS = 600_000L
    }
}

/**
 * Records every check-on and asks for a review at a good moment (iOS `ReviewPromptHook`). One per process: it outlives
 * every activity, so an import finishing in the background is still heard, and it holds no Activity (DECISIONS A22).
 * An activity says it is resumed ([resumed], [paused]) and, while it is, launches what [ready] offers ([launch]).
 * Main thread only, apart from [milestones].
 */
class ReviewPrompter(
    private val policy: ReviewPromptPolicy,
    val milestones: PerfectionMilestones,
    private val requester: () -> ReviewRequester?,
    internal val ads: FullScreenAds,
    /** A consent or privacy form is on screen. */
    private val isFormShowing: () -> Boolean,
    val suppression: ReviewSuppression,
    private val scope: CoroutineScope,
) {
    /** This launch's number (`ShellServices.session`); 0, which holds everything back, until a shell says it. */
    var session = 0

    private val resumedScreens = mutableSetOf<Any>()
    private var requesting = false
    /** Counts the times the player left: a request made before the last one is stale when Play answers it. */
    private var departures = 0
    private var importOnScreen = false
    private val openImports = mutableSetOf<Any>()
    private var followedStore: FarmStore? = null
    private var writes: Job? = null
    private var followedBusy: Flow<Boolean>? = null
    private var purchases: Job? = null

    private val prepared = MutableStateFlow<PreparedReview?>(null)

    /** A review waiting for a resumed activity to [launch] it. */
    val ready: StateFlow<PreparedReview?> = prepared.asStateFlow()

    /** Hears [store]'s writes from now on, whatever activities come and go. */
    fun follow(store: FarmStore) {
        if (followedStore === store) return
        followedStore = store
        writes?.cancel()
        // Undispatched: subscribed when this returns, since the flow keeps nothing for a later collector.
        writes = scope.launch(start = CoroutineStart.UNDISPATCHED) { store.writes.collect { if (!store.loadFailed.value) onWrite(it) } }
    }

    /** Follows a purchase or restore being in flight. */
    fun followPurchases(busy: StateFlow<Boolean>) {
        if (followedBusy === busy) return
        followedBusy = busy
        purchases?.cancel()
        var inFlight = false
        purchases = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            busy.collect {
                // The first "not busy" is no result.
                if (it != inFlight) suppression.set(ReviewSuppression.Reason.PURCHASE, it)
                inFlight = it
            }
        }
    }

    /** Stops following (a replaced instance). */
    fun stop() {
        writes?.cancel()
        purchases?.cancel()
    }

    /** What is on screen. */
    fun screen(isProPage: Boolean, isSaveImport: Boolean) {
        suppression.set(ReviewSuppression.Reason.PAYWALL, isProPage)
        importOnScreen = isSaveImport
        holdForImport()
    }

    /**
     * Import from Save is on some tab's stack, on screen or not, until the returned hold is closed (iOS
     * `isSaveImportInFlight`).
     */
    fun openImport(): AutoCloseable {
        val token = Any()
        openImports += token
        holdForImport()
        return AutoCloseable {
            openImports -= token
            holdForImport()
        }
    }

    private fun holdForImport() =
        suppression.set(ReviewSuppression.Reason.SAVE_IMPORT, importOnScreen || openImports.isNotEmpty())

    fun resumed(screen: Any) {
        resumedScreens += screen
    }

    /**
     * [leaving] is false when the activity is only being re-created; otherwise a waiting review, and one Play is still
     * preparing, is dropped.
     */
    fun paused(screen: Any, leaving: Boolean) {
        resumedScreens -= screen
        if (leaving && resumedScreens.isEmpty()) {
            departures++
            prepared.value = null
            requesting = false
        }
    }

    fun onWrite(write: FarmWrite) {
        when (write) {
            is FarmWrite.Imported -> milestones.rebaseline(write.farmId)
            is FarmWrite.CheckOff -> if (write.checked && write.changed) checkedOn(write)
            FarmWrite.QuietOnly -> Unit
        }
    }

    private fun checkedOn(write: FarmWrite.CheckOff) {
        policy.recordCheckoff(session)
        // The check-on counts; only the ask waits, and a pending crossing stays for a check-on that can ask.
        if (isHeldBack()) return
        val crossed = milestones.consumePending(write.farmId)
        if (!shouldRequest(write.completedMilestone || crossed)) return
        request()
    }

    private fun shouldRequest(milestone: Boolean): Boolean =
        policy.shouldRequestReview(session, milestone, ads.lastActivityAt, ads.isShowing)

    private fun isHeldBack(): Boolean =
        requesting || resumedScreens.isEmpty() || suppression.isSuppressed || isFormShowing() ||
            policy.isHeldBack(session, ads.lastActivityAt, ads.isShowing)

    private fun request() {
        val requester = try {
            requester()
        } catch (error: Exception) {
            Log.w(TAG, "No review requester", error)
            null
        } ?: return
        requesting = true
        ads.suppress(ReviewPromptPolicy.AD_SUPPRESSION_AFTER_REQUEST_MS)
        val asked = departures
        try {
            requester.prepare { review ->
                // A player who has left, even one who is back, is not asked, and this version's ask is not used up. A
                // newer request may be waiting by then, so a stale answer changes nothing.
                if (asked != departures) return@prepare
                if (review == null || resumedScreens.isEmpty()) requesting = false else prepared.value = review
            }
        } catch (error: Exception) {
            requesting = false
            Log.w(TAG, "The review request failed", error)
        }
    }

    /** Launches the waiting review, if any, over the resumed [activity], which is not kept. */
    fun launch(activity: Activity) {
        val review = prepared.value ?: return
        prepared.value = null
        requesting = false
        // What holds a request back holds its launch back: Play may have taken a while.
        if (isHeldBack()) return
        ads.suppress(ReviewPromptPolicy.AD_SUPPRESSION_AFTER_REQUEST_MS)
        try {
            review.launch(activity)
            policy.markRequested()
        } catch (error: Exception) {
            Log.w(TAG, "The review flow failed", error)
        }
    }

    companion object {
        private const val TAG = "ReviewPrompter"

        private var cached: Pair<Context, ReviewPrompter>? = null

        /**
         * The process's prompter. Keyed on the application instance, of which a process has one, so a Robolectric test
         * (a new application each) gets its own.
         */
        @Synchronized
        fun get(context: Context): ReviewPrompter {
            val application = context.applicationContext
            cached?.let { (owner, prompter) ->
                if (owner === application) return prompter
                prompter.stop()
            }
            val preferences = application.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
            val clock = SystemClock::elapsedRealtime
            return ReviewPrompter(
                ReviewPromptPolicy(preferences, BuildConfig.VERSION_NAME, clock),
                PerfectionMilestones(preferences),
                requester = { (application as? StardewApp)?.reviewRequester() },
                ads = InterstitialFullScreenAds(InterstitialAds.process),
                isFormShowing = { ConsentForms.isShowing },
                ReviewSuppression(clock),
                CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            ).also { cached = application to it }
        }
    }
}
