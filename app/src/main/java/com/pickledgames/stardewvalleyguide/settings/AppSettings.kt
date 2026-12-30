package com.pickledgames.stardewvalleyguide.settings

import android.content.Context
import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The device settings the More screen shows (ASV-515): the sound choice and the font choice, in the app's
 * [StardewApp.PREFS] file under iOS's keys [MUTED] and [FONT_STYLE] (LANES "Persisted names").
 *
 * iOS source (`034ccf35`): `StardewValleyGuide/StardewValleyGuide/PropertyManager.swift` (`isMuted`, `fontStyle`, both in
 * `UserDefaults.standard`) and `AppLaunchCoordinator.swift` (the host's `SoundEffectsSetting` and `FontStyleSetting`).
 * ASV-516's `SoundEffectsSetting(settings.isMuted, settings::setMuted)` and
 * `FontStyleSetting(settings.fontStyle, settings::setFontStyle)` take these as they are. Both writes are blind sets of
 * the chosen value, never a read-modify-write, so no lock is held.
 */
class AppSettings(private val preferences: SharedPreferences) {

    /**
     * The saved sound choice now and after every write to [MUTED] (by any `AppSettings` or other writer on the same
     * file). The Boolean under [MUTED]; absent or of another type reads false (iOS `getValue(for: .muted) as? Bool ?? false`).
     * S8's check-off sound reads it before it plays (iOS `CheckSoundHook.isMuted`).
     */
    val isMuted: Flow<Boolean> = follow(MUTED, ::readMuted)

    /** Saves the sound choice under [MUTED] as a Boolean. */
    fun setMuted(muted: Boolean) {
        preferences.edit().putBoolean(MUTED, muted).apply()
    }

    /** The saved "Feature tracking" choice (ASV-712), now and after every write. */
    val isTrackingUsage: Flow<Boolean> = follow(USAGE_TRACKING, ::currentUsageTracking)

    /** Saves the "Feature tracking" choice. */
    fun setTrackingUsage(on: Boolean) {
        preferences.edit().putBoolean(USAGE_TRACKING, on).apply()
    }

    /** The saved "Feature tracking" choice, read now: on unless the player turned it off. */
    fun currentUsageTracking(): Boolean = preferences.all[USAGE_TRACKING] as? Boolean ?: true

    /**
     * The saved font choice now and after every write to [FONT_STYLE]: the String [FontStyle.key] under [FONT_STYLE];
     * absent, a string no build wrote, or a value of another type reads [FontStyle.Pixel] (iOS
     * `(getValue(for: .fontStyle) as? String).flatMap(FontStyle.init(rawValue:)) ?? .pixel`).
     */
    val fontStyle: Flow<FontStyle> = follow(FONT_STYLE, ::currentFontStyle)

    /** Saves the font choice under [FONT_STYLE] as its [FontStyle.key]. Whoever shows [fontStyle] applies it at once. */
    fun setFontStyle(style: FontStyle) {
        preferences.edit().putString(FONT_STYLE, style.key).apply()
    }

    /**
     * The saved font choice, read once, by [fontStyle]'s rule: the shell's first frame
     * ([com.pickledgames.stardewvalleyguide.ui.shell.ShellTheme]), as iOS `applySavedTheme` runs at launch.
     */
    fun currentFontStyle(): FontStyle {
        val saved = preferences.all[FONT_STYLE] as? String
        return FontStyle.entries.firstOrNull { it.key == saved } ?: FontStyle.Pixel
    }

    private fun readMuted(): Boolean = preferences.all[MUTED] as? Boolean ?: false

    /**
     * [read] now and again on every change of [key]; a null key (the file cleared, API 30+) re-reads too. The listener
     * is registered before the first read, so a write between the two is never lost (a repeat of the same value is
     * dropped by `distinctUntilChanged`); a slow collector sees the latest value (`conflate`). The listener is a local
     * the producer coroutine holds while the flow is collected (`SharedPreferences` keeps listeners weakly), and
     * `awaitClose` unregisters it when the collector cancels.
     */
    private fun <T> follow(key: String, read: () -> T): Flow<T> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (changed == null || changed == key) trySend(read())
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(read())
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().distinctUntilChanged()

    companion object {
        /** iOS `PropertyManager.StoredProperties.muted`: a Boolean. Persisted: never change it. */
        const val MUTED = "muted"

        /** iOS `PropertyManager.StoredProperties.fontStyle`: the String [FontStyle.key]. Persisted: never change it. */
        const val FONT_STYLE = "fontStyle"

        /** iOS `UsageTrackingSetting.key`: a Boolean. Persisted: never change it. */
        const val USAGE_TRACKING = "usage.trackingEnabled"

        /** The settings on the app's [StardewApp.PREFS] file. */
        fun create(context: Context): AppSettings =
            AppSettings(context.applicationContext.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE))
    }
}
