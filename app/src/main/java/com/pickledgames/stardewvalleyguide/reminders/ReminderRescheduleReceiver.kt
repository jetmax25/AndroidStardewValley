package com.pickledgames.stardewvalleyguide.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.annotation.VisibleForTesting

/**
 * Boot, app update, time-zone change and time set (declared by ASV-620): sets the alarm again from the stored plan.
 * The plan is never recomputed here, so a delivered reminder is never scheduled again.
 */
class ReminderRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in ACTIONS) scheduler(context).rearm()
    }

    companion object {
        private val ACTIONS = setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
        )

        /** Seam for tests: the scheduler, with a test's clock and zone. */
        @VisibleForTesting
        var scheduler: (Context) -> ReminderScheduler = { ReminderScheduler(it) }
    }
}
