package com.pickledgames.stardewvalleyguide.usage

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavBackStackEntry
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.ui.shell.DetailColumns
import com.squareup.moshi.JsonWriter
import okio.Buffer

/** The actions the log names beside the screens. Stored in the inbox: never change them. */
object UsageFeature {
    const val CHECK_OFF = "action.checkOff"
    const val SEARCH = "action.search"
    const val SAVE_IMPORT = "action.saveImport"
    const val ASSISTANT = "action.assistant"

    /**
     * What the log calls the screen registered at [route]: the pattern without its arguments and query, so it can hold
     * no item, villager or text. Null for a detail column with nothing in it.
     */
    fun screen(route: String): String? {
        if (route == DetailColumns.EMPTY) return null
        return route.substringBefore('?').split('/').filter { it.isNotEmpty() && '{' !in it }.joinToString("/")
    }
}

/** What a session's log held at one moment: every feature's count, and the latest [events], oldest first. */
data class UsageSnapshot(val counts: Map<String, Int>, val events: List<Event>) {
    /** [second]: whole seconds since the session began. */
    data class Event(val feature: String, val second: Int)

    /** Compact JSON of at most [limit] characters; the oldest events go first when it is longer. */
    fun json(limit: Int): String {
        var kept = events
        while (true) {
            val text = write(kept)
            if (text.length <= limit || kept.isEmpty()) return text
            kept = kept.drop(maxOf(1, kept.size / 10))
        }
    }

    private fun write(events: List<Event>): String {
        val buffer = Buffer()
        JsonWriter.of(buffer).use { json ->
            json.beginObject().name("counts").beginObject()
            for ((feature, count) in counts.toSortedMap()) json.name(feature).value(count)
            json.endObject().name("events").beginArray()
            for (event in events) {
                json.beginObject().name("feature").value(event.feature).name("second").value(event.second).endObject()
            }
            json.endArray().endObject()
        }
        return buffer.readUtf8()
    }
}

/**
 * The features used since the app started, in memory only (ASV-712, iOS SVG-568). Nothing here leaves the device; a
 * feedback submission takes a [snapshot]. [isEnabled] is the saved "Feature tracking" choice, read each time.
 */
class UsageLog(private val isEnabled: () -> Boolean, private val now: () -> Long = SystemClock::elapsedRealtime) {
    private val start = now()
    private val counts = HashMap<String, Int>()
    private val events = ArrayDeque<UsageSnapshot.Event>()
    private val visits = HashMap<String, String>()

    @Synchronized
    fun record(feature: String) {
        if (!isEnabled()) return
        counts[feature] = (counts[feature] ?: 0) + 1
        events += UsageSnapshot.Event(feature, ((now() - start) / 1000).toInt())
        if (events.size > EVENT_LIMIT) events.removeFirst()
    }

    /**
     * The screen on top of [column] is the back stack entry [entry], registered at [route]. The same entry again (the
     * activity re-created) is the same visit.
     */
    @Synchronized
    fun visit(column: String, entry: String, route: String) {
        if (visits.put(column, entry) == entry) return
        UsageFeature.screen(route)?.let(::record)
    }

    /** What a store write counts as: a check-off or a save import. */
    fun onWrite(write: FarmWrite) {
        when (write) {
            is FarmWrite.CheckOff -> if (write.changed) record(UsageFeature.CHECK_OFF)
            is FarmWrite.Imported -> record(UsageFeature.SAVE_IMPORT)
            FarmWrite.QuietOnly -> Unit
        }
    }

    /** Forgets the session so far. */
    @Synchronized
    fun clear() {
        counts.clear()
        events.clear()
    }

    /** Null while tracking is off. */
    @Synchronized
    fun snapshot(): UsageSnapshot? = if (isEnabled()) UsageSnapshot(counts.toMap(), events.toList()) else null

    companion object {
        const val EVENT_LIMIT = 500
    }
}

/** The app's [UsageLog], from `ShellServices`; null (a shell drawn without services) records nothing. */
val LocalUsageLog = staticCompositionLocalOf<UsageLog?> { null }

/** Records [entry], the screen on top of [column], once per visit. */
@Composable
fun RecordScreen(column: String, entry: NavBackStackEntry?) {
    val log = LocalUsageLog.current ?: return
    LaunchedEffect(column, entry?.id) {
        val route = entry?.destination?.route ?: return@LaunchedEffect
        log.visit(column, entry.id, route)
    }
}

/** Records [feature] each time [active] turns true; not again when the page is re-created while it is. */
@Composable
fun RecordAction(feature: String, active: Boolean) {
    val log = LocalUsageLog.current ?: return
    var recorded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active && !recorded) log.record(feature)
        recorded = active
    }
}
