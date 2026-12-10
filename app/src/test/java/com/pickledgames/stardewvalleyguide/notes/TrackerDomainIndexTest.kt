package com.pickledgames.stardewvalleyguide.notes

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-425: a port of iOS `IndexUnionTests` (`Packages/FarmStorage/Tests/FarmStorageTests/IndexUnionTests.swift` at
 * `034ccf35`, SVG-530) at the index level, over a Room [FarmStore]: the to-do, note and goal stores (ASV-426, S8) do
 * not exist yet, so each store `add` is its text row plus the index write iOS's store makes, and `remove` clears the
 * text and drops the id from the index. `testAStoreThatCannotListReadsTheIndexAlone` is not ported: `FarmStore`
 * always lists a domain's rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TrackerDomainIndexTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(
            farmDao, room.db.getTrackerProgressDao(),
            context.getSharedPreferences("tracker-domain-index-test", Context.MODE_PRIVATE), room.io
    )
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val ids = ArrayDeque((1..20).map { "00000000-0000-0000-0000-%012d".format(it) })

    /** An entry added the way iOS's JSON stores add one: its text row, then the index with its id appended. */
    private suspend fun add(index: TrackerDomainIndex, domain: String, text: String): String {
        val id = ids.removeFirst()
        store.setText(farm, domain, id, text)
        index.write(index.current() + id)
        return id
    }

    /** iOS's store `remove`: the text cleared, the id dropped from the index. A to-do's done flag stays. */
    private suspend fun remove(index: TrackerDomainIndex, domain: String, id: String) {
        store.setText(farm, domain, id, null)
        index.write(index.current() - id)
    }

    /** Device A's index survives sync with only its own entry; device B's payload row arrived beside it. */
    private suspend fun simulateSyncKeptOneIndex(domain: String, keep: List<String>) =
            store.setText(farm, domain, TrackerDomainIndex.INDEX_ID, TrackerDomainIndex.encode(keep))

    @Test
    fun testTheTodoIndexReadsAsTheUnionOfIndexAndLivePayloadRows() = runBlocking {
        val index = TrackerDomainIndex(store, farm, "todo")
        val a = add(index, "todo", """{"repeat":"none","title":"Ship parsnips"}""")
        val b = add(index, "todo", """{"repeat":"none","title":"Water crops"}""")
        val gone = add(index, "todo", """{"repeat":"none","title":"Old"}""")
        store.setCompleted(farm, "todo", gone, true)
        remove(index, "todo", gone)
        simulateSyncKeptOneIndex("todo", keep = listOf(b))
        assertEquals("index order, then the live rest", listOf(b, a), index.current())
        assertFalse("a removed to-do has no text and stays gone", gone in index.current())

        // The next write persists the union.
        val third = add(index, "todo", """{"repeat":"none","title":"Third"}""")
        val stored = TrackerDomainIndex.decode(store.slots(farm, "todo", TrackerDomainIndex.INDEX_ID).textValue)
        assertEquals(setOf(a, b, third), stored?.toSet())
        assertEquals(third, index.current().last())
    }

    @Test
    fun testTheNotesIndexReadsAsTheUnion() = runBlocking {
        val index = TrackerDomainIndex(store, farm, "note")
        val first = add(index, "note", """{"created":"1970-01-01T00:00:00Z","edited":"1970-01-01T00:00:00Z","text":"Buy seeds"}""")
        val second = add(index, "note", """{"created":"1970-01-01T00:00:00Z","edited":"1970-01-01T00:00:00Z","text":"Visit Robin"}""")
        simulateSyncKeptOneIndex("note", keep = listOf(first))
        assertEquals(listOf(first, second), index.current())
    }

    @Test
    fun testTheGoalIndexReadsAsTheUnion() = runBlocking {
        val index = TrackerDomainIndex(store, farm, "goal")
        val cc = add(index, "goal", """{"kind":"communityCenter"}""")
        val perfection = add(index, "goal", """{"kind":"perfection"}""")
        simulateSyncKeptOneIndex("goal", keep = listOf(perfection))
        assertEquals(setOf(cc, perfection), index.current().toSet())
    }

    @Test
    fun testTheInMemoryListingIsPerFarmAndSkipsRowsWithoutText() = runBlocking {
        val other = farmDao.insertFarm(Farm("B", FarmType.Standard))
        store.setText(farm, "todo", "b", "x")
        store.setText(farm, "todo", "a", "y")
        store.setCompleted(farm, "todo", "flagOnly", true)
        store.setValue(farm, "todo", "valueOnly", 3)
        store.setText(other, "todo", "other", "z")
        assertEquals(listOf("other"), TrackerDomainIndex(store, other, "todo").current())
        assertEquals(listOf("a", "b"), TrackerDomainIndex(store, farm, "todo").current())
    }

    /** The expected text is what Swift's `JSONEncoder().encode` printed for the same array (checked on macOS). */
    @Test
    fun aWrittenIndexIsIosJsonText() = runBlocking {
        val index = TrackerDomainIndex(store, farm, "todo")
        val ids = listOf("B5A1C2D3-0000-4000-8000-00000000000A", "a/b", "q\"\\\n\u0001\u001fé\u000c\b")
        index.write(ids)
        assertEquals(
                """["B5A1C2D3-0000-4000-8000-00000000000A","a\/b","q\"\\\n\u0001\u001fé\f\b"]""",
                store.slots(farm, "todo", TrackerDomainIndex.INDEX_ID).textValue
        )
        assertEquals(ids, index.current())
    }

    /**
     * ASV-542 (LANES rule 3): [TrackerDomainIndex.ids] emits only a changed index. A completion flag set on a listed
     * to-do changes its row but not the ids, so it adds no emission; adding a to-do (its text row, then the index
     * write) emits once. The flag's re-query is let through Room before the add starts ([settle]), so the two never
     * coalesce into one emission.
     */
    @Test
    fun ids_doesNotReEmitAnUnchangedIndex() = runBlocking {
        val index = TrackerDomainIndex(store, farm, "todo")
        val first = "00000000-0000-0000-0000-0000000000A1"
        val second = "00000000-0000-0000-0000-0000000000A2"
        store.setText(farm, "todo", first, """{"repeat":"none","title":"Ship parsnips"}""")
        index.write(listOf(first))
        val emissions = CopyOnWriteArrayList<List<String>>()
        room.scope(Dispatchers.IO).launch { index.ids().collect { emissions += it } }
        await(emissions) { emissions.lastOrNull() == listOf(first) }

        store.setCompleted(farm, "todo", first, true)
        settle()
        assertTrue("the flag is written", store.slots(farm, "todo", first).completed)
        // iOS `add`: the text row, then the index with the id appended.
        store.setText(farm, "todo", second, """{"repeat":"none","title":"Water crops"}""")
        index.write(listOf(first, second))
        settle()
        await(emissions) { emissions.lastOrNull() == listOf(first, second) }
        assertEquals(listOf(listOf(first), listOf(first, second)), emissions.toList())
    }

    /** Lets Room's thread run what a write queued: the invalidation refresh, then the observer's re-query. */
    private suspend fun settle() = repeat(4) { withContext(room.io) {} }

    private suspend fun await(seen: List<List<String>>, condition: () -> Boolean) {
        val met = withTimeoutOrNull(10_000) { while (!condition()) delay(5) }
        checkNotNull(met) { "timed out; emissions: $seen" }
    }

    @Test
    fun anEmptyIndexClearsTheRow() = runBlocking {
        val index = TrackerDomainIndex(store, farm, "note")
        index.write(listOf("x"))
        index.write(emptyList())
        assertNull(store.slots(farm, "note", TrackerDomainIndex.INDEX_ID).textValue)
        assertEquals(emptyList<String>(), store.progress(farm, "note").first().keys.toList())
        assertEquals(emptyList<String>(), index.current())
    }

    @Test
    fun anIndexThatIsNotAJsonArrayOfStringsReadsAsEmpty() = runBlocking {
        val index = TrackerDomainIndex(store, farm, "todo")
        store.setText(farm, "todo", "live", "{}")
        for (bad in listOf("not json", "[1,2]", "[\"a\",null]", "{\"a\":1}", "[\"a\"] trailing")) {
            store.setText(farm, "todo", TrackerDomainIndex.INDEX_ID, bad)
            assertEquals(bad, listOf("live"), index.current())
        }
    }
}
