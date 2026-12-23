package com.pickledgames.stardewvalleyguide.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.text.Text
import com.pickledgames.stardewvalleyguide.R

// The three home-screen widgets (ASV-620 declares them; ASV-624 and ASV-625 fill them in). Each needs its own
// GlanceAppWidget class: Glance tells a placed widget's kind apart by it.

class BirthdaysWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BirthdaysWidget()
}

class LocatorWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LocatorWidget()
}

class PerfectionWidgetReceiver : GlanceAppWidgetReceiver() {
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
