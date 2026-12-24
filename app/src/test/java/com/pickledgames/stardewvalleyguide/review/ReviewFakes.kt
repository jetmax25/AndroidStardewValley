package com.pickledgames.stardewvalleyguide.review

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** A clock a test moves by hand, in milliseconds. */
class FakeClock {
    var now = 800_000_000L

    fun advance(seconds: Long) {
        now += seconds * 1_000
    }
}

/** Full-screen ads with nothing shown until a test says so. */
class FakeAds : FullScreenAds {
    override var isShowing = false
    override var lastActivityAt: Long? = null
    val suppressions = mutableListOf<Long>()

    override fun suppress(millis: Long) {
        suppressions += millis
    }
}

/** Play, answering at once unless [held]; counts what was asked and what was launched. */
class FakeReviewRequester : ReviewRequester {
    var prepared = 0
    val launches = mutableListOf<Activity>()

    /** Keep the answer back, for a test to give with [answer]. */
    var held = false
    var fails = false
    private var waiting: ((PreparedReview?) -> Unit)? = null

    override fun prepare(ready: (PreparedReview?) -> Unit) {
        prepared++
        waiting = ready
        if (!held) answer()
    }

    fun answer() {
        val ready = checkNotNull(waiting)
        waiting = null
        ready(if (fails) null else PreparedReview { launches += it })
    }
}

/**
 * A prompter over a test's own preferences, clock, ads and Play. It is in session 2 with one resumed screen, and
 * [launch] stands for that screen collecting [ReviewPrompter.ready].
 */
class ReviewHarness(name: String = "review-test", version: String = "8.7.2") {
    val preferences: SharedPreferences = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(name, Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    val clock = FakeClock()
    val ads = FakeAds()
    val play = FakeReviewRequester()
    var formShowing = false
    val suppression = ReviewSuppression { clock.now }
    val policy = ReviewPromptPolicy(preferences, version) { clock.now }
    val milestones = PerfectionMilestones(preferences)
    val screen = Any()

    val prompter = ReviewPrompter(
        policy, milestones, { play }, ads, { formShowing }, suppression, CoroutineScope(Dispatchers.Unconfined),
    ).also {
        it.session = 2
        it.resumed(screen)
    }

    /** How many reviews were launched so far. */
    val requests: Int get() = play.launches.size

    fun checkOn(milestone: Boolean = false, farmId: Long = 1, activity: Activity = Activity()) {
        prompter.onWrite(checkOff(farmId, milestone = milestone))
        prompter.launch(activity)
    }
}

fun checkOff(farmId: Long = 1, checked: Boolean = true, changed: Boolean = true, milestone: Boolean = false) =
    FarmWrite.CheckOff(farmId, "test.review", "one", "host", checked, changed, milestone)
