package com.pickledgames.stardewvalleyguide.notes

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

/**
 * ASV-427: [TodoEditorModel], [NoteEditorModel], [NotesListModel] and [NotesText] over [NotesSource] and a Room
 * [FarmStore], a port of iOS `NotesEditorTests` (`Packages/NotesFeature/Tests/NotesFeatureTests/NotesEditorTests.swift`
 * at `034ccf35`) by name, on a fixed farm day (Spring 10, Year 1: absolute day 9). The forms write the store as edits
 * (no completion flag changes, observed as in [TodosListModelTest]); the due-date picker maps day, season and year to
 * `FarmDate.absoluteDay`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NotesEditorModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("notes-editor-model-test", Context.MODE_PRIVATE)
    private val optionsPreferences = context.getSharedPreferences("notes-editor-model-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmDao = room.db.getFarmDao()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val scope = room.scope()
    private var clock = Instant.ofEpochSecond(1_800_000_000)
    private var flagWrites = 0

    private val source = NotesSource(store, scope, now = { clock })

    /** iOS `NotesTestBed.todos` / `.notes`: raw stores on farm A, for the state a test starts from. */
    private val todos = TodoStore(store, farmA, today = { 9 })
    private val notes = NotesStore(store, farmA, now = { clock })

    @Before
    fun setUp() = runBlocking {
        store.selectFarm(farmA)
        store.updateContext(farmA) { it.copy(day = 10, season = Season.SPRING, year = 1) }
        Unit
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    private suspend fun todoEditor(taskId: String? = null) = source.todoEditor(taskId)!!
    private suspend fun noteEditor(noteId: String? = null) = source.noteEditor(noteId)!!

    private fun notesModel() = NotesListModel(source, displayOptions, scope, ZoneOffset.UTC, Locale.US)

    private fun NotesListModel.awaitState(predicate: (NotesListState) -> Boolean = { true }): NotesListState =
            state.await { it.isLoaded && predicate(it) }

    /** Waits for [predicate], idling the main looper (a farm switch's preference listener runs there). */
    private fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val current = value
            if (predicate(current)) return current
            check(System.currentTimeMillis() < end) { "timed out; last state: $current" }
            Thread.sleep(10)
        }
    }

    private fun flags(): Map<Pair<String, String>, Boolean> = trackerDao.allRows(farmA)
            .filter { it.domain == TodoStore.DOMAIN || it.domain == NotesStore.DOMAIN }
            .associate { (it.domain to it.entityId) to it.completed }

    private suspend fun <T> flagged(call: suspend () -> T): T {
        val before = flags()
        val result = call()
        val after = flags()
        flagWrites += (before.keys + after.keys).count { (before[it] ?: false) != (after[it] ?: false) }
        return result
    }

    @Test
    fun testAddingAToDoWithAnInGameDueDateAndRepeat() = runBlocking {
        val model = todoEditor()
        assertEquals("Add to-do", model.screenTitle)
        assertFalse(model.isEditing)
        assertFalse(model.form.value.hasDueDate)
        assertNull(model.form.value.dueDay)
        model.setTitle("  Visit the Luau ")
        model.setHasDueDate(true)
        val started = model.form.value
        assertEquals(
                "turning the due date on starts from today", listOf("Day 10", "Spring", "Year 1"),
                listOf(started.dayTitle, NotesText.season(started.season), started.yearTitle),
        )
        model.setSeason(Season.SUMMER)
        model.setDay(11)
        model.setYear(2)
        model.setRepeat(TodoRepeat.SEASONAL)
        var popped = 0
        model.onDone = { popped += 1 }
        assertTrue(flagged { model.save() })
        assertEquals(1, popped)
        val task = todos.all().first()
        assertEquals("Visit the Luau", task.title)
        assertEquals("Summer 11, Year 2", 112 + 28 + 10, task.dueDay)
        assertEquals(TodoRepeat.SEASONAL, task.repeatRule)
        assertEquals("adding changed a completion flag", 0, flagWrites)
        model.setDay(40)
        assertEquals("the day passed 28", 28, model.form.value.day)
        model.setYear(0)
        assertEquals(1, model.form.value.year)
        model.setYear(100)
        assertEquals(99, model.form.value.year)
    }

    @Test
    fun testABlankTitleSavesNothingAndStays() = runBlocking {
        val model = todoEditor()
        var popped = 0
        model.onDone = { popped += 1 }
        model.setTitle("   ")
        assertFalse(model.form.value.canSave)
        assertFalse(model.save())
        assertEquals(0, popped)
        assertTrue(todos.all().isEmpty())
    }

    @Test
    fun testEditingAndDeletingAToDoAreEditsNotCheckOffs() = runBlocking {
        val task = todos.add("Water", null, 20, TodoRepeat.NONE)!!
        todos.toggleDone(task.id)
        val model = todoEditor(task.id)
        assertEquals("Edit to-do", model.screenTitle)
        assertTrue(model.form.value.hasDueDate)
        assertEquals(listOf("Day 21", "Spring"), listOf(model.form.value.dayTitle, NotesText.season(model.form.value.season)))
        model.setTitle("Water the crops")
        model.setHasDueDate(false)
        model.setRepeat(TodoRepeat.WEEKLY)
        flagged { model.save() }
        val edited = todos.task(task.id)!!
        assertEquals("Water the crops", edited.title)
        assertNull(edited.dueDay)
        assertEquals(TodoRepeat.WEEKLY, edited.repeatRule)
        assertTrue("an edit changed the done box", edited.isDone)

        val again = todoEditor(task.id)
        flagged { again.delete() }
        assertTrue(todos.all().isEmpty())
        assertEquals("an edit or delete changed a completion flag", 0, flagWrites)
    }

    /** An edit shows the due day the to-do reads with today: a reopened daily one's next occurrence. */
    @Test
    fun editingAReopenedToDoShowsTheDayItReadsWithToday() = runBlocking {
        val daily = TodoStore(store, farmA, today = { 5 })
        val task = daily.add("Water", null, 4, TodoRepeat.DAILY)!!
        daily.toggleDone(task.id) // ticked on day 5 with its due day 4: the next occurrence is day 6
        val form = todoEditor(task.id).form.value
        assertEquals("the to-do reads open on day 9 with its next occurrence, day 6", 6, form.dueDay)
        assertEquals(listOf("Day 7", "Spring"), listOf(form.dayTitle, NotesText.season(form.season)))
    }

    @Test
    fun testNotesAddEditDeleteAndTheListNeverCheckOff() = runBlocking {
        val add = noteEditor()
        assertEquals("Add note", add.screenTitle)
        add.setText("Summer plan\nBlueberries on the east field")
        flagged { add.save() }
        val note = notes.all().first()
        assertEquals("Summer plan\nBlueberries on the east field", note.text)

        val list = notesModel()
        val first = list.awaitState { it.rows.isNotEmpty() }
        assertEquals("a row reads the note's first line", listOf("Summer plan"), first.shownTitles)
        assertTrue(first.rows.first().subtitle.startsWith("Edited "))
        assertEquals("Edited Jan 15, 2027", first.rows.first().subtitle)

        clock = clock.plusSeconds(86_400)
        val edit = noteEditor(note.id)
        assertEquals("Edit note", edit.screenTitle)
        assertEquals(note.text, edit.text.value)
        edit.setText("Fall plan")
        flagged { edit.save() }
        assertEquals("Fall plan", notes.note(note.id)?.text)
        assertTrue(notes.note(note.id)!!.edited > note.edited)

        notes.add("Another")
        list.awaitState { it.rows.size == 2 }
        list.search.value = "fall"
        assertEquals(listOf("Fall plan"), list.awaitState { it.search == "fall" }.shownTitles)
        list.search.value = "zzz"
        assertEquals(ListEmptyState.NoMatches, list.awaitState { it.search == "zzz" }.emptyState)
        list.search.value = ""
        flagged { list.delete(note.id) }
        assertEquals(listOf("Another"), list.awaitState { it.search == "" && it.rows.size == 1 }.shownTitles)
        flagged { noteEditor(notes.all().first().id).delete() }
        assertTrue(notes.all().isEmpty())
        assertTrue(list.awaitState { it.hasNone }.hasNone)
        assertEquals("a note write changed a completion flag", 0, flagWrites)
    }

    @Test
    fun testNotesArePerFarm() = runBlocking {
        notes.add("Farm A")
        val list = notesModel()
        assertEquals(listOf("Farm A"), list.awaitState { it.rows.isNotEmpty() }.shownTitles)
        store.selectFarm(farmB)
        assertEquals(emptyList<String>(), list.awaitState { it.hasNone }.shownTitles)
        store.selectFarm(farmA)
        assertEquals(listOf("Farm A"), list.awaitState { it.rows.isNotEmpty() }.shownTitles)
    }

    @Test
    fun testDatesAndRepeatsReadAsWords() {
        assertEquals("Spring 1, year 1", NotesText.date(0))
        assertEquals("Winter 28, year 1", NotesText.date(111))
        assertEquals("Spring 1, year 2", NotesText.date(112))
        assertNull(NotesText.date(-1))
        assertEquals(
                listOf("Doesn't repeat", "Every day", "Every week", "Every season"),
                TodoRepeat.entries.map(NotesText::repeatTitle),
        )
    }

    /** Swift's `split(whereSeparator: \.isNewline).first`: the first non-empty line, or the text when it has none. */
    @Test
    fun aNoteRowReadsItsFirstNonEmptyLine() {
        assertEquals("Plan", NotesListModel.firstLine("\n\r\nPlan\nMore"))
        assertEquals("One line", NotesListModel.firstLine("One line"))
        assertEquals("\n", NotesListModel.firstLine("\n"))
    }
}
