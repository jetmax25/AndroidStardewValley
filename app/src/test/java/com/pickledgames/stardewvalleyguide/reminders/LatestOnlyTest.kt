package com.pickledgames.stardewvalleyguide.reminders

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The screen's refreshes: one at a time, overtaken ones skipped, the last setting wins. */
class LatestOnlyTest {

    @Test
    fun overtakenRefreshesAreSkippedAndTheLastSettingWins() = runBlocking {
        // Unconfined: a work nothing holds back runs inside `run`, so one that starts beside the first is seen at once.
        val latest = LatestOnly(CoroutineScope(Dispatchers.Unconfined))
        var setting = "on"
        val seen = java.util.Collections.synchronizedList(mutableListOf<String>())
        val started = CompletableDeferred<Unit>()
        val held = CompletableDeferred<Unit>()
        val first = latest.run {
            seen += setting
            started.complete(Unit)
            held.await()
        }
        withTimeout(10_000) { started.await() }

        val later = listOf("on, 19:15", "on, 19:30", "off").map { value ->
            setting = value
            latest.run { seen += setting }
        }
        assertEquals("nothing runs beside the first", listOf("on"), seen.toList())
        assertTrue("the newest still waits its turn", later.last().isActive)
        held.complete(Unit)
        withTimeout(10_000) { (later + first).joinAll() }

        assertEquals(listOf("on", "off"), seen.toList())
    }
}
