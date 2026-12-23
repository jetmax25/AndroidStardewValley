package com.pickledgames.stardewvalleyguide.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.text.Text
import com.pickledgames.stardewvalleyguide.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// The three home-screen widgets (ASV-620 declares them; ASV-624 and ASV-625 fill them in). Each needs its own
// GlanceAppWidget class: Glance tells a placed widget's kind apart by it.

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

class BirthdaysWidget : PlaceholderWidget()

class LocatorWidget : PlaceholderWidget()

class PerfectionWidget : PlaceholderWidget()

abstract class PlaceholderWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { PlaceholderContent() }
    }
}

@Composable
internal fun PlaceholderContent() {
    Text(LocalContext.current.getString(R.string.widget_needs_app))
}
