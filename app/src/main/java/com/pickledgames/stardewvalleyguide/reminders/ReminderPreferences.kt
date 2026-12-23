package com.pickledgames.stardewvalleyguide.reminders

import android.content.Context
import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.StardewApp

/**
 * The reminder settings in the app's [StardewApp.PREFS] file under iOS's keys, never renamed (`ReminderSettings` in iOS
 * `ReminderPlanner.swift` at `034ccf35`). Absent (or wrong-typed) keys read as the defaults: off, 19:00, every category
 * on.
 */
class ReminderPreferences(private val preferences: SharedPreferences) {

    fun load(): ReminderSettings {
        val stored = preferences.all
        return ReminderSettings(
                isEnabled = stored[ENABLED] as? Boolean ?: false,
                disabled = ReminderCategory.entries.filter { stored[categoryKey(it)] == false }.toSet(),
                minutesAfterMidnight = stored[TIME] as? Int ?: ReminderSettings.DEFAULT_MINUTES_AFTER_MIDNIGHT,
        )
    }

    /** Writes every key. */
    fun save(settings: ReminderSettings) {
        val editor = preferences.edit()
                .putBoolean(ENABLED, settings.isEnabled)
                .putInt(TIME, settings.minutesAfterMidnight)
        for (category in ReminderCategory.entries) editor.putBoolean(categoryKey(category), settings.isOn(category))
        editor.apply()
    }

    companion object {
        const val ENABLED = "reminders.enabled"
        const val TIME = "reminders.time"

        /** `reminders.<ReminderCategory.raw>`. */
        fun categoryKey(category: ReminderCategory): String = "reminders.${category.raw}"

        /** The settings on the app's [StardewApp.PREFS] file. */
        fun create(context: Context): ReminderPreferences =
                ReminderPreferences(context.applicationContext.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE))
    }
}
