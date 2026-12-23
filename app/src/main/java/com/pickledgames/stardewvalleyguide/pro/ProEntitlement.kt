package com.pickledgames.stardewvalleyguide.pro

import android.content.Context
import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.StardewApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one place every Pro feature reads (iOS `ProEntitlement.swift`, `034ccf35`): Pro is the stored purchase flag,
 * and nothing else. This class only reads; the billing code is the only writer.
 */
class ProEntitlement(private val preferences: SharedPreferences) {

    private val state = MutableStateFlow(false)

    /** A field, because SharedPreferences holds its listeners weakly. A null key is a cleared file. */
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == KEY) read()
    }

    /** True when the saved Pro flag is true; follows later writes. */
    val isPro: StateFlow<Boolean> = state.asStateFlow()

    init {
        // Listen before the first read, so a write between the two is not lost.
        preferences.registerOnSharedPreferenceChangeListener(listener)
        read()
    }

    /** Synchronized, so a grant on another thread cannot be overwritten by an earlier, staler read. */
    @Synchronized
    private fun read() {
        state.value = preferences.getBoolean(KEY, false)
    }

    companion object {
        /** The shipped app's key (`managers/PurchasesManager.kt`). Persisted: never change it. */
        const val KEY = "is_pro"

        private var cached: Pair<Context, ProEntitlement>? = null

        /**
         * The process-wide instance over `StardewApp.PREFS`. Keyed on the application instance, of which a process
         * has one, so a Robolectric test (a new application each) never reads an earlier test's preferences.
         */
        @Synchronized
        fun get(context: Context): ProEntitlement {
            val application = context.applicationContext
            cached?.let { (owner, entitlement) -> if (owner === application) return entitlement }
            val preferences = application.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
            return ProEntitlement(preferences).also { cached = application to it }
        }
    }
}
