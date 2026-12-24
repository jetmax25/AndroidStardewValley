package com.pickledgames.stardewvalleyguide.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.pickledgames.stardewvalleyguide.more.PrivacyOptionsPresenting

/**
 * UMP's privacy options for More's Privacy row (iOS `UMPPrivacyOptions`, `Ads/PrivacyOptions.swift`, `034ccf35`).
 * One is made per visit to the screen: while its form is up, another [present] does nothing, so a double tap shows
 * one form (BACKLOG 15.17). UMP 4.0.0 keeps the form over a rotation itself, so nothing here presents it again.
 */
class UmpPrivacyOptions(private val sdk: AdSdk) : PrivacyOptionsPresenting {

    private var presenting = false

    override val isRequired: Boolean
        get() = try {
            sdk.privacyOptionsRequired
        } catch (error: Exception) {
            Log.w(TAG, "Could not read the consent status", error)
            false
        }

    override fun present(activity: Activity, completion: (Throwable?) -> Unit) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post { present(activity, completion) }
            return
        }
        if (presenting) return
        presenting = true
        ConsentForms.opened()
        try {
            sdk.showPrivacyOptionsForm(activity) { error ->
                closed()
                completion(error)
            }
        } catch (error: Exception) {
            closed()
            completion(error)
        }
    }

    private fun closed() {
        if (!presenting) return
        presenting = false
        ConsentForms.closed()
    }

    companion object {
        private const val TAG = "UmpPrivacyOptions"

        /** The presenter over the application's [AdSdk]; null where it has none (a test's). */
        fun create(context: Context): PrivacyOptionsPresenting? =
            (context.applicationContext as? AdSdkProvider)?.let { UmpPrivacyOptions(it.adSdk()) }
    }
}
