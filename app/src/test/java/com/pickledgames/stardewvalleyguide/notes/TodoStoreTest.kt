package com.pickledgames.stardewvalleyguide.notes

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.Closeable
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * ASV-426: [TodoStore] over a Room [FarmStore], a port of iOS `NotesTodosStoreTests`
 * (`Packages/FarmStorage/Tests/FarmStorageTests/NotesTodosStoreTests.swift` at `034ccf35`) by name; the note-only case
 * is in [NotesStoreTest], the cases that cover both stores are here. Stored text is pinned where iOS pins it.
 *
 * iOS's `FlagWriteSpy` counts `setCompleted` calls, which the host's check-off wrapper reports. Android has no such
 * hook and `TrackerProgressDao.writeSlots` never writes an unchanged row, so a flag write is observable only as a
 * change of a row's completion flag: [flagged] runs one store call and counts the rows of `todo` and `note` whose
 * flag it changed.
 *
 * The race cases at the end run their writers on two real threads over a database each test opens ([RacingDb]), never
 * on [RoomTestDb.io] (one thread, LANES rule 2).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TodoStoreTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("todo-store-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private var today = 0
    private val ids = ArrayDeque((1..20).map { "00000000-0000-0000-0000-%012d".format(it) })
    private val clock = Instant.ofEpochMilli(1_800_000_000_750)
    private var flagWrites = 0

    private fun todos(farmId: Long = farm) = TodoStore(store, farmId, today = { today }, newId = { ids.removeFirst() })
    private fun notes(farmId: Long = farm) = NotesStore(store, farmId, now = { clock }, newId = { ids.removeFirst() })

    private suspend fun text(domain: String, id: String, farmId: Long = farm) = store.slots(farmId, domain, id).textValue
    private suspend fun value(id: String) = store.slots(farm, TodoStore.DOMAIN, id).intValue
    private suspend fun isCompleted(id: String) = store.slots(farm, TodoStore.DOMAIN, id).completed

    /** Every `todo` / `note` row's completion flag on [farm], by domain and id. */
    private fun flags(): Map<Pair<String, String>, Boolean> = trackerDao.allRows(farm)
            .filter { it.domain == TodoStore.DOMAIN || it.domain == NotesStore.DOMAIN }
            .associate { (it.domain to it.entityId) to it.completed }

    /** Runs [call] and adds to [flagWrites] the number of completion flags it changed. */
    private suspend fun <T> flagged(call: suspend () -> T): T {
        val before = flags()
        val result = call()
        val after = flags()
        flagWrites += (before.keys + after.keys).count { (before[it] ?: false) != (after[it] ?: false) }
        return result
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    // Format (persisted)

    @Test
    fun testATodoIsStoredAsJSONWithAnIndex() = runBlocking {
        val todos = todos()
        val task = todos.add("  Ship parsnips ", "(O)24", 9, TodoRepeat.WEEKLY)!!
        assertEquals("00000000-0000-0000-0000-000000000001", task.id)
        assertEquals(
                """{"dueDay":9,"linkedEntityId":"(O)24","repeat":"weekly","title":"Ship parsnips"}""",
                text(TodoStore.DOMAIN, task.id)
        )
        assertEquals("""["00000000-0000-0000-0000-000000000001"]""", text(TodoStore.DOMAIN, "index"))
        assertFalse(isCompleted(task.id))
        assertNull(value(task.id))

        val bare = todos.add("Water")!!
        assertEquals("nil optionals are omitted", """{"repeat":"none","title":"Water"}""", text(TodoStore.DOMAIN, bare.id))
        assertEquals("oldest first", listOf(task.id, bare.id), todos.all().map { it.id })
        assertEquals("todo", TodoStore.DOMAIN)
        assertEquals("note", NotesStore.DOMAIN)
        assertEquals(ProgressScope.SHARED, ProgressScope.of(TodoStore.DOMAIN))
        assertEquals(ProgressScope.SHARED, ProgressScope.of(NotesStore.DOMAIN))
    }

    /** LANES rule 10: `/` and the control characters as Swift's `JSONEncoder` writes them; a new id is upper case. */
    @Test
    fun aStoredTodoEscapesAsSwiftAndANewIdIsAnUpperCaseUuid() = runBlocking {
        val todos = TodoStore(store, farm, today = { 0 })
        val task = todos.add("Ship 1/2 \"good\"\ttoday", "quest:a/b", null, TodoRepeat.SEASONAL)!!
        assertEquals(
                """{"linkedEntityId":"quest:a\/b","repeat":"seasonal","title":"Ship 1\/2 \"good\"\ttoday"}""",
                text(TodoStore.DOMAIN, task.id)
        )
        assertTrue(task.id, Regex("[0-9A-F]{8}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{12}").matches(task.id))
        assertEquals("Ship 1/2 \"good\"\ttoday", todos.task(task.id)!!.title)
    }

    @Test
    fun testBlankTitlesAndTextsAddNothing() = runBlocking {
        assertNull(todos().add("  \n"))
        assertNull(notes().add(" "))
        assertNull(text(TodoStore.DOMAIN, "index"))
        assertNull(text(NotesStore.DOMAIN, "index"))
        val note = notes().add("x")!!
        assertFalse(notes().update(note.id, " "))
        assertEquals("x", notes().note(note.id)?.text)
    }

    // Per farm

    @Test
    fun testNotesAndTodosArePerFarm() = runBlocking {
        val other = farmDao.insertFarm(Farm("B", FarmType.Standard))
        todos(farm).add("Farm A task")
        notes(farm).add("Farm A note")

        assertEquals("farm A's to-do leaked to B", emptyList<TodoRecord>(), todos(other).all())
        assertEquals("farm A's note leaked to B", emptyList<NoteRecord>(), notes(other).all())
        todos(other).add("Farm B task")

        assertEquals(listOf("Farm A task"), todos(farm).all().map { it.title })
        assertEquals(listOf("Farm A note"), notes(farm).all().map { it.text })
        assertEquals(listOf("Farm B task"), todos(other).all().map { it.title })
    }

    // AC4: dedupe by linkedEntityId

    @Test
    fun testAddingTheSameLinkTwiceYieldsOneOpenTask() = runBlocking {
        val todos = todos()
        val first = todos.add("Parsnip", "(O)128")!!
        val second = todos.add("Parsnip", "(O)128")!!
        assertEquals(first, second)
        assertEquals(1, todos.all().size)
        assertEquals(1, todos.all().count { it.state(today).isOpen })
    }

    @Test
    fun testADoneLinkedTaskDoesNotBlockANewOneAndNoLinkNeverDedupes() = runBlocking {
        val todos = todos()
        val first = todos.add("Pufferfish", "(O)128")!!
        todos.toggleDone(first.id)
        val again = todos.add("Pufferfish", "(O)128")!!
        assertNotEquals(first.id, again.id)
        todos.add("Same")
        todos.add("Same")
        assertEquals(4, todos.all().size)
    }

    @Test
    fun testAnUnsourcedLinkIsNeverStored() = runBlocking {
        val task = todos().add("Golden Tag", "(UNSOURCED)golden_tag")!!
        assertNull(task.linkedEntityId)
        assertFalse(text(TodoStore.DOMAIN, task.id)!!.contains("UNSOURCED"))
        assertNull("an empty link is dropped too", todos().add("Empty", "")!!.linkedEntityId)
    }

    // Box tap, derived reopening, queries

    @Test
    fun testTheBoxTapStoresTheCompletionDayAndADailyTaskReopensNextDay() = runBlocking {
        val todos = todos()
        today = 27
        val task = todos.add("Water", null, 27, TodoRepeat.DAILY)!!
        todos.toggleDone(task.id)
        assertTrue(isCompleted(task.id))
        assertEquals(27, value(task.id))
        assertFalse(todos.task(task.id)!!.state(27).isOpen)

        today = 28
        assertEquals(TodoState(isOpen = true, dueDay = 28), todos.task(task.id)!!.state(28))

        // Ticking the reopened task anchors its due on that occurrence.
        todos.toggleDone(task.id)
        val ticked = todos.task(task.id)!!
        assertEquals(28, ticked.dueDay)
        assertEquals(28, ticked.completedOn)
        assertFalse(ticked.state(28).isOpen)
        assertEquals(29, ticked.upcomingDue)

        // Unticking reads open again and clears the completion day.
        todos.toggleDone(task.id)
        assertFalse(isCompleted(task.id))
        assertNull(value(task.id))
    }

    @Test
    fun testDueOnAndOverdue() = runBlocking {
        val todos = todos()
        today = 30
        val late = todos.add("Late", null, 29, TodoRepeat.NONE)!!
        val now = todos.add("Today", null, 30, TodoRepeat.NONE)!!
        val weekly = todos.add("Weekly", null, 30, TodoRepeat.WEEKLY)!!
        todos.toggleDone(weekly.id)

        assertEquals("a done weekly task leaves its ticked day", listOf(now.id), todos.dueOn(30).map { it.id })
        assertEquals("and marks its next one", listOf(weekly.id), todos.dueOn(37).map { it.id })
        assertEquals(listOf(late.id), todos.dueOn(29).map { it.id })
        assertEquals(listOf(late.id), todos.overdue().map { it.id })
        assertTrue(todos.task(late.id)!!.isOverdue(30))
        assertFalse(todos.task(now.id)!!.isOverdue(30))
    }

    /** SVG-412: a repeating task with no due day that was never ticked reads due on the current day only. */
    @Test
    fun testAWeeklyTaskWithNoDueDayThatWasNeverTickedIsDueToday() = runBlocking {
        val todos = todos()
        today = 30
        val weekly = todos.add("Water the greenhouse", null, null, TodoRepeat.WEEKLY)!!
        val oneOff = todos.add("Someday", null, null, TodoRepeat.NONE)!!

        assertEquals("due on the current day", listOf(weekly.id), todos.dueOn(30).map { it.id })
        assertEquals("no anchor: not marked on a later day", emptyList<String>(), todos.dueOn(31).map { it.id })
        assertEquals(emptyList<String>(), todos.dueOn(29).map { it.id })
        assertFalse(todos.dueOn(30).any { it.id == oneOff.id })
        assertEquals("never overdue: it has no due day", emptyList<String>(), todos.overdue().map { it.id })

        todos.toggleDone(weekly.id)
        assertEquals("ticked today: done", emptyList<String>(), todos.dueOn(30).map { it.id })
        assertEquals("next one a week from the tick", listOf(weekly.id), todos.dueOn(37).map { it.id })
    }

    @Test
    fun testUpdateAndRemove() = runBlocking {
        val todos = todos()
        val task = todos.add("A", "(O)128")!!
        val other = todos.add("B")!!
        assertTrue(todos.update(task.id, "A2", 5, TodoRepeat.SEASONAL))
        assertEquals(
                TodoRecord(task.id, "A2", "(O)128", 5, TodoRepeat.SEASONAL, isDone = false, completedOn = null),
                todos.task(task.id)
        )
        assertFalse(todos.update(task.id, " ", null, TodoRepeat.NONE))
        assertFalse(todos.update("missing", "x", null, TodoRepeat.NONE))

        todos.remove(task.id)
        assertNull(todos.task(task.id))
        assertEquals(listOf(other.id), todos.all().map { it.id })
        assertEquals("[\"${other.id}\"]", text(TodoStore.DOMAIN, "index"))
        todos.remove(other.id)
        assertNull("an empty index is cleared", text(TodoStore.DOMAIN, "index"))
    }

    /** Gate FIX 1: editing a reopened repeating task never flips it back to done, and writes no flag. */
    @Test
    fun testEditingAReopenedTaskKeepsItOpen() = runBlocking {
        val todos = todos()
        today = 10
        val task = flagged { todos.add("Water", null, 10, TodoRepeat.DAILY) }!!
        val other = flagged { todos.add("Feed", null, 10, TodoRepeat.DAILY) }!!
        flagged { todos.toggleDone(task.id) }
        flagged { todos.toggleDone(other.id) }
        val writesAfterTicks = flagWrites
        today = 11

        // A title-only edit that sends back the displayed due day.
        val shown = todos.task(task.id)!!.state(11)
        assertEquals(TodoState(isOpen = true, dueDay = 11), shown)
        assertTrue(flagged { todos.update(task.id, "Water crops", shown.dueDay, TodoRepeat.DAILY) })
        assertEquals(TodoState(isOpen = true, dueDay = 11), todos.task(task.id)!!.state(11))
        assertNull("the edit cleared the completion day", value(task.id))
        assertTrue("the flag stays: clearing it would be a check-off", isCompleted(task.id))

        // Turning the repeat off.
        assertTrue(flagged { todos.update(other.id, "Feed", 10, TodoRepeat.NONE) })
        assertEquals(TodoState(isOpen = true, dueDay = 10), todos.task(other.id)!!.state(11))
        assertEquals("an edit wrote a completion flag", writesAfterTicks, flagWrites)

        // A done task that has not reopened keeps its completion day through an edit.
        todos.toggleDone(task.id)
        assertTrue(todos.update(task.id, "Water all", 11, TodoRepeat.DAILY))
        assertEquals(11, value(task.id))
        assertFalse(todos.task(task.id)!!.state(11).isOpen)
    }

    // G3 / R21: only the box tap writes a flag

    @Test
    fun testEditsDeletesAndAddsNeverWriteAFlag() = runBlocking {
        val todos = todos()
        val task = flagged { todos.add("A", "(O)128") }!!
        flagged { todos.add("A", "(O)128") }
        flagged { todos.update(task.id, "B", 3, TodoRepeat.DAILY) }
        val doomed = flagged { todos.add("C") }!!
        store.setCompleted(farm, TodoStore.DOMAIN, doomed.id, true) // a done task, set behind the count
        flagged { todos.remove(doomed.id) }
        assertTrue("the remove left the flag", isCompleted(doomed.id))

        val notes = notes()
        val note = flagged { notes.add("n") }!!
        flagged { notes.update(note.id, "m") }
        flagged { notes.remove(note.id) }
        assertEquals("an edit path wrote a completion flag", 0, flagWrites)

        flagged { todos.toggleDone(task.id) }
        assertEquals("the box tap is the one check-off", 1, flagWrites)
    }

    /**
     * iOS `NotesTodosCheckOffTests.testAddEditDeleteAndNotesNeverFireOnCheckOffAndTheBoxTapDoes`: adding, editing and
     * deleting a to-do and every note write change no completion flag; the to-do box tap does.
     */
    @Test
    fun onlyTheBoxWritesAFlag() = runBlocking {
        val todos = TodoStore(store, farm, today = { 12 })
        val notes = NotesStore(store, farm)

        val task = flagged { todos.add("Pufferfish", "(O)128") }!!
        flagged { todos.add("Pufferfish", "(O)128") }
        flagged { todos.update(task.id, "Catch a Pufferfish", 13, TodoRepeat.WEEKLY) }
        val doomed = flagged { todos.add("Gone") }!!
        store.setCompleted(farm, TodoStore.DOMAIN, doomed.id, true)
        flagged { todos.remove(doomed.id) }
        val note = flagged { notes.add("Summer plan") }!!
        flagged { notes.update(note.id, "Summer plan v2") }
        flagged { notes.remove(note.id) }
        assertEquals("an edit changed a completion flag", 0, flagWrites)
        assertEquals("the writes reached the real store", "[\"${task.id}\"]", text(TodoStore.DOMAIN, "index"))

        flagged { todos.toggleDone(task.id) }
        assertEquals("the to-do box is the one check-off", 1, flagWrites)
        assertTrue(isCompleted(task.id))
        assertEquals(12, value(task.id))
    }

    /**
     * ASV-427 (for ASV-429): iOS `NotesTodosCheckOffTests.testEveryRealBoxTapOfAReopenedTodoGivesTheSameFeedback`
     * from the store's side. iOS's host reads each tap's feedback from the `setCompleted(done)` it writes; here
     * [TodoStore.toggleDone] returns it. A daily to-do ticked on day 12 reopens on day 13 with its flag still set, and
     * every real tick (13, 14) still reads [TodoToggle.TICKED]; the untick reads [TodoToggle.UNTICKED]; a tap on a
     * gone, undecodable or index id writes nothing and reads [TodoToggle.NONE].
     */
    @Test
    fun toggleDoneReturnsWhatEveryRealBoxTapDid() = runBlocking {
        val todos = todos()
        today = 12
        val task = todos.add("Water crops", null, 12, TodoRepeat.DAILY)!!

        val taps = mutableListOf(todos.toggleDone(task.id))
        today = 13
        assertTrue("the daily to-do did not reopen", todos.task(task.id)!!.state(today).isOpen)
        assertTrue("the reopened flag is not still set", isCompleted(task.id))
        taps += todos.toggleDone(task.id)
        today = 14
        taps += todos.toggleDone(task.id)
        assertEquals(listOf(TodoToggle.TICKED, TodoToggle.TICKED, TodoToggle.TICKED), taps)

        assertEquals("the untick", TodoToggle.UNTICKED, todos.toggleDone(task.id))
        assertFalse(isCompleted(task.id))

        store.setText(farm, TodoStore.DOMAIN, "broken", "{not json")
        val noOps = flagged {
            listOf(todos.toggleDone("missing"), todos.toggleDone("broken"), todos.toggleDone(TrackerDomainIndex.INDEX_ID))
        }
        assertEquals(List(3) { TodoToggle.NONE }, noOps)
        assertEquals("a no-op tap wrote a flag", 0, flagWrites)
    }

    // SVG-405 follow-ups

    /** An undecodable text stays in the index through an add and a remove; `all()` still skips it. */
    @Test
    fun testAnUndecodablePayloadKeepsItsIndexEntryAcrossAddAndRemove() = runBlocking {
        val future = "future-todo"
        store.setText(farm, TodoStore.DOMAIN, future, """{"repeat":"fortnightly","title":"Later"}""")
        store.setText(farm, TodoStore.DOMAIN, "index", "[\"$future\"]")
        val todos = todos()
        assertTrue("an undecodable to-do is read", todos.all().isEmpty())
        val added = todos.add("Now")!!
        assertEquals("the add dropped it", "[\"$future\",\"${added.id}\"]", text(TodoStore.DOMAIN, "index"))
        todos.remove(added.id)
        assertEquals("the remove dropped it", "[\"$future\"]", text(TodoStore.DOMAIN, "index"))

        val oddNote = "future-note"
        store.setText(farm, NotesStore.DOMAIN, oddNote, """{"created":"yesterday","edited":"yesterday","text":"Odd"}""")
        store.setText(farm, NotesStore.DOMAIN, "index", "[\"$oddNote\"]")
        val notes = notes()
        val note = notes.add("Plain")!!
        assertEquals("the note add dropped it", "[\"$oddNote\",\"${note.id}\"]", text(NotesStore.DOMAIN, "index"))
        notes.remove(note.id)
        assertEquals("[\"$oddNote\"]", text(NotesStore.DOMAIN, "index"))
    }

    /** Hand-written JSON in the shipped key spelling, with the optional keys absent: what an older build wrote reads. */
    @Test
    fun testHandWrittenOldPayloadsDecode() = runBlocking {
        store.setText(farm, TodoStore.DOMAIN, "a", """{"repeat":"daily","title":"Old"}""")
        store.setText(farm, TodoStore.DOMAIN, "b", """{"dueDay":30,"linkedEntityId":"(O)128","repeat":"none","title":"Fish"}""")
        store.setText(farm, TodoStore.DOMAIN, "index", """["a","b"]""")
        store.setCompleted(farm, TodoStore.DOMAIN, "b", true)
        store.setValue(farm, TodoStore.DOMAIN, "b", 29)
        assertEquals(
                listOf(
                        TodoRecord("a", "Old", null, null, TodoRepeat.DAILY, isDone = false, completedOn = null),
                        TodoRecord("b", "Fish", "(O)128", 30, TodoRepeat.NONE, isDone = true, completedOn = 29)
                ),
                todos().all()
        )

        store.setText(farm, NotesStore.DOMAIN, "n", """{"created":"2026-11-01T10:00:00Z","edited":"2026-11-02T10:00:00Z","text":"Plan"}""")
        store.setText(farm, NotesStore.DOMAIN, "index", """["n"]""")
        val note = notes().all().first()
        assertEquals("Plan", note.text)
        assertEquals(Instant.parse("2026-11-01T10:00:00Z"), note.created)
        assertEquals(Instant.parse("2026-11-02T10:00:00Z"), note.edited)
    }

    /** What Swift's `try?` decode refuses reads as no to-do; unknown keys and a null optional read. */
    @Test
    fun aPayloadSwiftCannotDecodeIsSkipped() {
        for (bad in listOf(
                "not json", "[]", """{"title":"x"}""", """{"repeat":"none"}""", """{"repeat":"none","title":3}""",
                """{"repeat":"none","title":"x","dueDay":"3"}""", """{"repeat":"none","title":"x","dueDay":3.5}""",
                """{"repeat":"none","title":"x","linkedEntityId":5}""", """{"repeat":"none","title":"x"} trailing"""
        )) assertNull(bad, TodoStore.decode(bad))
        assertEquals(
                TodoStore.Payload("x", null, 4, TodoRepeat.NONE),
                TodoStore.decode("""{"extra":[1],"repeat":"none","title":"x","dueDay":4,"linkedEntityId":null}""")
        )
    }

    @Test
    fun testOpenTaskLinkedToReadsOnlyAnOpenTask() = runBlocking {
        val todos = todos()
        assertNull(todos.openTask("(O)128"))
        val task = todos.add("Pufferfish", "(O)128")!!
        assertEquals(task.id, todos.openTask("(O)128")?.id)
        todos.toggleDone(task.id)
        assertNull("a done task reads as open", todos.openTask("(O)128"))
    }

    /** The flow reads in index order and does not emit again for a write that leaves the records as they were. */
    @Test
    fun theTodosFlowIsInIndexOrderAndDistinct() = runBlocking {
        val todos = todos()
        val a = todos.add("A")!!
        val b = todos.add("B")!!
        assertEquals(listOf(a.id, b.id), todos.all().map { it.id })
        val seen = AtomicInteger(0)
        val job = room.scope().launch { todos.todos().collect { seen.incrementAndGet() } }
        waitFor { seen.get() == 1 }
        store.setValue(farm, TodoStore.DOMAIN, "unrelated", 3) // a row with no text: no record changes
        store.setText(farm, TodoStore.DOMAIN, "index", """["${b.id}","${a.id}"]""")
        waitFor { seen.get() == 2 }
        assertEquals(listOf(b.id, a.id), todos.all().map { it.id })
        job.cancel()
        assertEquals(2, seen.get())
    }

    // Locks (LANES rule 2): two real threads, a gate holding each domain read until both writers have read

    /** Two "Add to to-do" taps of one link at once store one to-do; without the lock both read none open and add. */
    @Test
    fun twoAddsOfOneLinkAtOnceStoreOneTodo() = RacingDb(context).use { racing ->
        val todos = TodoStore(racing.store, racing.farm, today = { 5 })
        val added = racing.race({ todos.add("Parsnip", "(O)24") }, { todos.add("Parsnip", "(O)24") })
        assertEquals(1, runBlocking { todos.all() }.size)
        assertEquals(added[0]!!.id, added[1]!!.id)
    }

    /** Two adds at once keep both ids in the stored index; without the lock each writes the index it read plus its own. */
    @Test
    fun twoAddsAtOnceKeepBothInTheIndex() = RacingDb(context).use { racing ->
        val todos = TodoStore(racing.store, racing.farm, today = { 5 })
        val added = racing.race({ todos.add("A") }, { todos.add("B") })
        assertEquals(added.map { it!!.id }.toSet(), racing.storedIndex(TodoStore.DOMAIN)?.toSet())
    }

    /**
     * Two box taps at once leave the task as two sequential taps would (ticked, then unticked: open, no flag, no
     * value); without the lock both read it open and both tick it.
     */
    @Test
    fun twoToggleDonesAtOnceLeaveTheTaskAsTwoSequentialTapsWould() = RacingDb(context).use { racing ->
        val todos = TodoStore(racing.store, racing.farm, today = { 5 })
        val task = runBlocking { todos.add("Water", null, 5, TodoRepeat.NONE)!! }
        racing.race({ todos.toggleDone(task.id) }, { todos.toggleDone(task.id) })
        val slots = runBlocking { racing.store.slots(racing.farm, TodoStore.DOMAIN, task.id) }
        assertFalse(slots.completed)
        assertNull(slots.intValue)
        assertTrue(runBlocking { todos.task(task.id)!!.state(5).isOpen })
    }

    /**
     * The outcome is decided inside the lock (ASV-427): two box taps at once report one tick and one untick, as two
     * sequential taps would; without the lock both read the task open and both report [TodoToggle.TICKED].
     */
    @Test
    fun twoToggleDonesAtOnceReportOneTickAndOneUntick() = RacingDb(context).use { racing ->
        val todos = TodoStore(racing.store, racing.farm, today = { 5 })
        val task = runBlocking { todos.add("Water", null, 5, TodoRepeat.NONE)!! }
        val outcomes = racing.race({ todos.toggleDone(task.id) }, { todos.toggleDone(task.id) })
        assertEquals(setOf(TodoToggle.TICKED, TodoToggle.UNTICKED), outcomes.toSet())
    }

    /**
     * Two screens (two [TodoStore] instances on one farm) share the lock: their adds of one link at once store one
     * to-do. With a lock per instance both read none open and add.
     */
    @Test
    fun twoStoresOnOneFarmShareTheLock() = RacingDb(context).use { racing ->
        val list = TodoStore(racing.store, racing.farm, today = { 5 })
        val itemPage = TodoStore(racing.store, racing.farm, today = { 5 })
        racing.race({ list.add("Parsnip", "(O)24") }, { itemPage.add("Parsnip", "(O)24") })
        assertEquals(1, runBlocking { list.all() }.size)
        assertNotNull(runBlocking { itemPage.openTask("(O)24") })
    }

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "timed out" }
            Thread.sleep(10)
        }
        Thread.sleep(100) // and nothing more arrives
    }
}

/**
 * A database a race test opens itself (LANES rule 2): a [FarmStore] on [Dispatchers.IO] (never `RoomTestDb.io`, one
 * thread), and a Room query callback that, while [race] runs, holds each read of a whole domain (the snapshot every
 * store write decides from) until both writers have read it or 1 s has passed. With the store's lock the second
 * writer cannot read until the first has written (the first waits out the second); without it both read the same
 * state. Nothing collects from it, and it is closed after both calls have returned.
 */
internal class RacingDb(context: Context) : Closeable {
    private val gate = AtomicReference<CountDownLatch?>(null)
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                val reads = gate.get()
                if (reads != null && sql.startsWith(DOMAIN_READ) && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
    private val preferences = context.getSharedPreferences("racing-db", Context.MODE_PRIVATE)
    val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.IO)
    val farm = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))

    /** Runs [first] and [second] at once on two threads, the domain reads gated; their results in order. */
    fun <T> race(first: suspend () -> T, second: suspend () -> T): List<T> {
        val pool = Executors.newFixedThreadPool(2)
        gate.set(CountDownLatch(2))
        try {
            val start = CountDownLatch(1)
            val calls = listOf(first, second).map { call ->
                pool.submit<T> {
                    start.await()
                    runBlocking { call() }
                }
            }
            start.countDown()
            return calls.map { it.get(10, TimeUnit.SECONDS) }
        } finally {
            gate.set(null)
            pool.shutdownNow()
        }
    }

    /** The stored index of [domain], decoded. */
    fun storedIndex(domain: String): List<String>? = TrackerDomainIndex.decode(
            runBlocking { store.slots(farm, domain, TrackerDomainIndex.INDEX_ID).textValue }
    )

    override fun close() {
        preferences.edit().clear().commit()
        db.close()
    }

    companion object {
        /** `TrackerProgressDao.observeDomain`, the read behind `FarmStore.progress`. */
        const val DOMAIN_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND playerId = ?"
    }
}
