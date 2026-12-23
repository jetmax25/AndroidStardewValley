package com.pickledgames.stardewvalleyguide.pro

import android.content.SharedPreferences

/**
 * The session number (iOS `AppDelegate.updateLogins`): how many processes have opened the app. It is the count the
 * shipped app already keeps under [NUMBER_OF_LOGINS] (`managers/LoginManager.kt`), so an upgrading user keeps theirs.
 * One instance adds one, on its first [session]; the app uses [process].
 */
class LaunchCounter {
    private var session: Int? = null

    /** This session's number in [preferences] (the app's `StardewApp.PREFS` file), counted on the first call. */
    @Synchronized
    fun session(preferences: SharedPreferences): Int = session ?: run {
        val next = preferences.getInt(NUMBER_OF_LOGINS, 0) + 1
        preferences.edit().putInt(NUMBER_OF_LOGINS, next).apply()
        session = next
        next
    }

    companion object {
        /** `LoginManager`'s key. Persisted: never change it. */
        const val NUMBER_OF_LOGINS = "NUMBER_OF_LOGINS"

        /** The process's one counter. */
        val process = LaunchCounter()
    }
}
