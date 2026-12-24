package com.pickledgames.stardewvalleyguide.widgets

import com.pickledgames.stardewvalleyguide.l10n.L10n
import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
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
        val (seed, isPro) = withContext(Dispatchers.IO) {
            WidgetSnapshotStore.create(context).read() to ProEntitlement.get(context).isPro
        }
        val writes = written()
        provideContent { LiveWidget(kind, seed, writes, isPro) }
    }

    companion object {
        /** Seam for tests: the snapshots this process writes (the store's is static and never reset). */
        @VisibleForTesting
        var written: () -> StateFlow<WidgetSnapshot?> = { WidgetSnapshotStore.lastWritten }

        /**
         * The language a running session draws in ([WidgetRefresher.onLanguageChanged] sets it): the words are not
         * state, and a snapshot written unchanged wakes nothing.
         */
        internal val language = MutableStateFlow(L10n.language)
    }
}

/**
 * [kind]'s widget over [written], the snapshots this process writes: a running Glance session does not run
 * `provideGlance` again, so the collect here is what redraws it. Until the first write it shows [seed].
 *
 * A Pro widget shows its data only if [isPro], the live entitlement, says Pro too. Pro is only ever granted (ASV-601),
 * so the check is a safeguard against a file that says Pro when the entitlement does not.
 */
@Composable
internal fun LiveWidget(
    kind: WidgetKind,
    seed: WidgetSnapshot?,
    written: StateFlow<WidgetSnapshot?>,
    isPro: StateFlow<Boolean>,
    language: StateFlow<String> = SnapshotWidget.language,
) {
    val latest by written.collectAsState()
    val pro by isPro.collectAsState()
    val drawn by language.collectAsState()
    val snapshot = (latest ?: seed)?.let { it.copy(isPro = it.isPro && pro) }
    // Keyed on the language, so everything below is made again after a change, also over an unchanged entry.
    key(drawn) { GlanceTheme { WidgetBody(WidgetTimelineLogic.entry(kind, snapshot), kind) } }
}
