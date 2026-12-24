package com.pickledgames.stardewvalleyguide.review

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * The seam over Play's in-app review (ASV-607): [PlayReviewRequester] in the app, a fake in a test. Play decides
 * whether a dialog appears, and says nothing about it. It is asked in two steps, so that only the second one, made at
 * once, is handed an Activity.
 */
interface ReviewRequester {
    /** Gets the flow ready; [ready] runs on the main thread, with null when Play could not be asked. */
    fun prepare(ready: (PreparedReview?) -> Unit)
}

/** A [ReviewRequester] that never has a review: nothing is asked. */
object NoReviewRequester : ReviewRequester {
    override fun prepare(ready: (PreparedReview?) -> Unit) = ready(null)
}

/** A review flow Play has made ready. */
fun interface PreparedReview {
    /** Launches it over [activity], which is not kept. */
    fun launch(activity: Activity)
}

/**
 * `requestReviewFlow` then `launchReviewFlow`; errors are ignored. Its `init` check refuses to run under Robolectric,
 * so a test application that forgets to override `StardewApp.reviewRequester` fails instead of calling Play.
 */
class PlayReviewRequester(context: Context) : ReviewRequester {

    private val application: Context = context.applicationContext

    init {
        check(Build.FINGERPRINT != "robolectric") {
            "A test reached the real Play review service: its application must override StardewApp.reviewRequester()"
        }
    }

    override fun prepare(ready: (PreparedReview?) -> Unit) {
        val manager = ReviewManagerFactory.create(application)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val info = task.result
                ready(PreparedReview { activity -> manager.launchReviewFlow(activity, info) })
            } else {
                Log.w(TAG, "Play did not prepare a review", task.exception)
                ready(null)
            }
        }
    }

    private companion object {
        const val TAG = "PlayReviewRequester"
    }
}
