package com.pickledgames.stardewvalleyguide.review

import android.content.SharedPreferences

/**
 * When to ask for a Play review (ASV-607; iOS `ReviewPromptPolicy.swift` at `034ccf35`): only after a positive moment,
 * never in the first session, never around a full-screen ad, at most once per app version. It keeps its counts in
 * [preferences] (the app's `StardewApp.PREFS`); [now] is the clock full-screen ad times are read on, in milliseconds.
 * [versionName] empty never asks.
 */
class ReviewPromptPolicy(
    private val preferences: SharedPreferences,
    private val versionName: String,
    private val now: () -> Long,
) {
    val checkoffCount: Int get() = preferences.getInt(CHECKOFF_COUNT, 0)

    val distinctCheckoffSessions: Int get() = checkoffSessions().size

    val lastAskedVersion: String? get() = preferences.getString(LAST_ASKED_VERSION, null)

    private fun checkoffSessions(): List<Int> =
        preferences.getString(CHECKOFF_SESSIONS, null).orEmpty().split(',').mapNotNull(String::toIntOrNull)

    /** Records a check-on made during [session] (the launch number). */
    fun recordCheckoff(session: Int) {
        val edit = preferences.edit().putInt(CHECKOFF_COUNT, checkoffCount + 1)
        val sessions = checkoffSessions()
        if (session !in sessions) {
            // Only "at least N distinct" matters, so the list stays short.
            edit.putString(CHECKOFF_SESSIONS, (sessions + session).takeLast(MINIMUM_SESSIONS).joinToString(","))
        }
        edit.apply()
    }

    /**
     * Whether to ask now. [session] 1 is the first launch; [completedMilestone]: this check-on completed a bundle or
     * room, or carries a Perfection crossing; [lastFullScreenAdAt]: when a full-screen ad was last shown or dismissed.
     */
    fun shouldRequestReview(
        session: Int,
        completedMilestone: Boolean,
        lastFullScreenAdAt: Long?,
        isFullScreenAdVisible: Boolean,
    ): Boolean {
        if (isHeldBack(session, lastFullScreenAdAt, isFullScreenAdVisible)) return false
        if (versionName.isEmpty() || lastAskedVersion == versionName) return false
        if (completedMilestone) return true
        return checkoffCount >= MINIMUM_CHECKOFFS && distinctCheckoffSessions >= MINIMUM_SESSIONS
    }

    /**
     * The player answered the old app's own review dialog (ASV-683): "No thanks" or "Absolutely". Version 6.1.2 never
     * asked again after either, so neither does this.
     */
    private val answeredOldDialog: Boolean
        get() = preferences.getBoolean(OLD_DECLINED_REVIEW, false) || preferences.getBoolean(OLD_REVIEWED, false)

    /** The moment's hold-backs alone, whatever the check-on was. The once-per-version cap is not one: it is spent. */
    fun isHeldBack(session: Int, lastFullScreenAdAt: Long?, isFullScreenAdVisible: Boolean): Boolean =
        answeredOldDialog || session <= 1 || isFullScreenAdVisible ||
            (lastFullScreenAdAt != null && now() - lastFullScreenAdAt < AD_COOLDOWN_MS)

    /** Call once the review flow has actually been launched. */
    fun markRequested() {
        preferences.edit().putString(LAST_ASKED_VERSION, versionName).apply()
    }

    companion object {
        /** Check-ons needed, across [MINIMUM_SESSIONS], when no milestone was reached. */
        const val MINIMUM_CHECKOFFS = 10

        /** Distinct launches that must include a check-on before the count path can ask. */
        const val MINIMUM_SESSIONS = 3

        const val AD_COOLDOWN_MS = 60_000L

        /** How long full-screen ads are held back after a request. */
        const val AD_SUPPRESSION_AFTER_REQUEST_MS = 60_000L

        // Persisted keys: never change them.
        /** `LoginManager`'s keys, written by version 6.1.2's dialog; only read here. */
        const val OLD_DECLINED_REVIEW = "DECLINED_REVIEW"
        const val OLD_REVIEWED = "REVIEWED"
        const val LAST_ASKED_VERSION = "reviewPrompt.lastAskedVersion"
        const val CHECKOFF_COUNT = "reviewPrompt.checkoffCount"
        const val CHECKOFF_SESSIONS = "reviewPrompt.checkoffSessions"
    }
}
