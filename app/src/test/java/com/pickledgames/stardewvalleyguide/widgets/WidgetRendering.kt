package com.pickledgames.stardewvalleyguide.widgets

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.DpSize
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import kotlinx.coroutines.runBlocking
import org.robolectric.Robolectric
import kotlin.math.roundToInt

/**
 * [kind]'s widget over [snapshot] as the RemoteViews a launcher would inflate at [size], laid out in an activity
 * (Roborazzi captures a view of an activity only). The goldens (ASV-625) and the picker previews (ASV-701) both draw it.
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
internal fun widgetHost(context: Context, kind: WidgetKind, snapshot: WidgetSnapshot?, size: DpSize): View {
    val content = WidgetTimelineLogic.entry(kind, snapshot)
    val views = runBlocking {
        GlanceRemoteViews().compose(context, size) { GlanceTheme { WidgetBody(content, kind) } }.remoteViews
    }
    val density = context.resources.displayMetrics.density
    val width = (size.width.value * density).roundToInt()
    val height = (size.height.value * density).roundToInt()
    val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    val host = FrameLayout(activity)
    host.addView(views.apply(activity, host))
    activity.setContentView(host, FrameLayout.LayoutParams(width, height))
    host.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
    )
    host.layout(0, 0, width, height)
    return host
}
