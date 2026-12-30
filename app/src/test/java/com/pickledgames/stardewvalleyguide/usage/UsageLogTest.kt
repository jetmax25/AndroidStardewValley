package com.pickledgames.stardewvalleyguide.usage

import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.ui.shell.DetailColumns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASV-712: what the log keeps, and what it never does. */
class UsageLogTest {
    private var enabled = true
    private var now = 1_000L
    private val log = UsageLog({ enabled }) { now }

    @Test
    fun countsAndTimesEachFeature() {
        log.record(UsageFeature.SEARCH)
        now += 2_900
        log.record(UsageFeature.SEARCH)
        log.onWrite(FarmWrite.QuietOnly)
        assertEquals(
            UsageSnapshot(
                mapOf("action.search" to 2),
                listOf(UsageSnapshot.Event("action.search", 0), UsageSnapshot.Event("action.search", 2)),
            ),
            log.snapshot(),
        )
    }

    @Test
    fun offRecordsNothingAndAnswersNull() {
        log.record(UsageFeature.SEARCH)
        enabled = false
        log.record(UsageFeature.ASSISTANT)
        assertNull(log.snapshot())
        log.clear()
        enabled = true
        assertEquals(UsageSnapshot(emptyMap(), emptyList()), log.snapshot())
    }

    @Test
    fun aVisitIsRecordedOncePerEntryAndColumn() {
        log.visit("content", "a", "tab/{tab}/item/{id}?from={from}")
        log.visit("content", "a", "tab/{tab}/item/{id}?from={from}")
        log.visit("detail/Farm", "b", DetailColumns.EMPTY)
        log.visit("detail/Farm", "c", "tab/Farm/crop/{id}")
        assertEquals(mapOf("tab/item" to 1, "tab/Farm/crop" to 1), log.snapshot()!!.counts)
    }

    @Test
    fun keepsTheLatestEventsAndEveryCount() {
        repeat(UsageLog.EVENT_LIMIT + 7) { log.record(UsageFeature.CHECK_OFF) }
        val snapshot = log.snapshot()!!
        assertEquals(UsageLog.EVENT_LIMIT, snapshot.events.size)
        assertEquals(UsageLog.EVENT_LIMIT + 7, snapshot.counts[UsageFeature.CHECK_OFF])
    }

    @Test
    fun jsonIsCompactAndDropsTheOldestEventsFirst() {
        val events = (0 until 100).map { UsageSnapshot.Event("action.search", it) }
        val snapshot = UsageSnapshot(mapOf("b" to 2, "a" to 1), events)
        assertTrue(snapshot.json(60_000).startsWith("""{"counts":{"a":1,"b":2},"events":[{"feature":"action.search","second":0},"""))
        val short = snapshot.json(500)
        assertTrue(short, short.length <= 500 && short.endsWith("""{"feature":"action.search","second":99}]}"""))
        assertEquals("""{"counts":{"a":1,"b":2},"events":[]}""", snapshot.json(1))
    }
}
