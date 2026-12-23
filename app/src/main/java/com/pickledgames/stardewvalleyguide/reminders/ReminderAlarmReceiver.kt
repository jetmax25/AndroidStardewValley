package com.pickledgames.stardewvalleyguide.reminders

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.R

/**
 * The reminder alarm (declared by ASV-620): posts one notification per stored request and forgets the plan. Without
 * permission to notify it posts nothing and still forgets it. The words are written here, from the stored facts.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        scheduler(context).deliver { plan -> post(context, plan) }
    }

    companion object {
        /** Seam for tests: the scheduler, with a test's clock and zone. */
        @VisibleForTesting
        var scheduler: (Context) -> ReminderScheduler = { ReminderScheduler(it) }

        /** Posts a due plan, for the alarm and for a refresh that finds one. Without permission to notify, nothing. */
        fun post(context: Context, plan: List<ReminderRequest>) {
            if (!mayNotify(context)) return
            ReminderScheduler.createChannel(context)
            val manager = context.getSystemService(NotificationManager::class.java)
            for (request in plan) {
                val text = ReminderStrings.render(request.facts)
                val notification = Notification.Builder(context, ReminderScheduler.CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_reminder)
                        .setContentTitle(text.title)
                        .setContentText(text.body)
                        .setStyle(Notification.BigTextStyle().bigText(text.body))
                        .setContentIntent(openToday(context))
                        .setAutoCancel(true)
                        .build()
                manager.notify(request.id, 0, notification)
            }
        }

        private fun mayNotify(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED) {
                return false
            }
            return context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        }

        /** The tap opens Today (ASV-625 routes it inside the shell). */
        private fun openToday(context: Context): PendingIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(Intent.ACTION_VIEW, Uri.parse("stardewguide://today"))
                        .setPackage(context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
