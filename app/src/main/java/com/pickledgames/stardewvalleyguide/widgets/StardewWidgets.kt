package com.pickledgames.stardewvalleyguide.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

// The three home-screen widgets (ASV-625; iOS `StardewGuideWidgets.swift` at `034ccf35`). Each needs its own
// GlanceAppWidget class: Glance tells a placed widget's kind apart by it.

class BirthdaysWidget : SnapshotWidget(WidgetKind.BIRTHDAYS)

class LocatorWidget : SnapshotWidget(WidgetKind.LOCATOR)

class PerfectionWidget : SnapshotWidget(WidgetKind.PERFECTION)

/** A widget drawing the snapshot the app writes. */
abstract class SnapshotWidget(private val kind: WidgetKind) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Read before provideContent, so the first frame has the file's snapshot in a process that wrote none.
        val seed = withContext(Dispatchers.IO) { WidgetSnapshotStore.create(context).read() }
        provideContent { LiveWidget(kind, seed, WidgetSnapshotStore.lastWritten) }
    }
}

/**
 * [kind]'s widget over [written], the snapshots this process writes: a running Glance session does not run
 * `provideGlance` again, so the collect here is what redraws it. Until the first write it shows [seed].
 */
@Composable
internal fun LiveWidget(kind: WidgetKind, seed: WidgetSnapshot?, written: StateFlow<WidgetSnapshot?>) {
    val latest by written.collectAsState()
    GlanceTheme { WidgetBody(WidgetTimelineLogic.entry(kind, latest ?: seed), kind) }
}
