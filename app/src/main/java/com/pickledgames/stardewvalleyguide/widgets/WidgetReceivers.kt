package com.pickledgames.stardewvalleyguide.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// The three widgets' receivers (ASV-620 declares them in the manifest; ASV-624 writes the snapshot they draw). The
// widgets themselves are in StardewWidgets.kt.

/**
 * A widget receiver that also refreshes the snapshot on an update (a widget added, a reboot, an app update).
 *
 * Glance's `onUpdate` takes the broadcast's `goAsync`, so it cannot hold the process for the refresh too: the receiver
 * sends itself [ACTION_REFRESH] and holds that broadcast instead.
 */
abstract class SnapshotWidgetReceiver : GlanceAppWidgetReceiver() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        context.sendBroadcast(Intent(ACTION_REFRESH).setComponent(ComponentName(context, javaClass)))
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REFRESH) return super.onReceive(context, intent)
        // Null outside a real broadcast (a test calling this directly).
        val pending: PendingResult? = goAsync()
        val application = context.applicationContext
        val refresh = scope.launch {
            try {
                WidgetRefresher.onWidgetAdded(application)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "The widgets could not be refreshed", e)
            }
        }
        scope.launch {
            // A slow refresh carries on, but the broadcast is not held past its time limit.
            withTimeoutOrNull(HOLD_MILLIS) { refresh.join() }
            pending?.finish()
        }
    }

    companion object {
        private const val TAG = "WidgetReceiver"
        private const val HOLD_MILLIS = 8_000L

        internal const val ACTION_REFRESH = "com.pickledgames.stardewvalleyguide.widgets.REFRESH"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

class BirthdaysWidgetReceiver : SnapshotWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BirthdaysWidget()
}

class LocatorWidgetReceiver : SnapshotWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LocatorWidget()
}

class PerfectionWidgetReceiver : SnapshotWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PerfectionWidget()
}
