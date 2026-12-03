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
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * ASV-427: [TodosListModel] over [NotesSource] and a Room [FarmStore], a port of iOS `TodosViewModelTests`
 * (`Packages/NotesFeature/Tests/NotesFeatureTests/TodosViewModelTests.swift` at `034ccf35`) by name, on a fixed farm
 * day (Spring 10, Year 1: absolute day 9), plus [aDayChangeReGroupsWithoutRebuildingTheSource] (A14).
 *
 * iOS's `CheckOffCountingStore` counts the `setCompleted` calls the host's check-off hook sees; Android has no such hook
 * and the DAO never writes an unchanged row, so a check-off is observed as a changed completion flag ([flagged], as
 * `TodoStoreTest`). iOS's `NotesTestBed.todos` / `.notes` are [todos] / [notes]: raw stores on farm A, outside the
 * models, for the state a test starts from.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TodosListModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("todos-list-model-test", Context.MODE_PRIVATE)
    private val optionsPreferences = context.getSharedPreferences("todos-list-model-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmDao = room.db.getFarmDao()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val scope = room.scope()
    private var flagWrites = 0

    private val todos = TodoStore(store, farmA, today = { dayOf(farmA) })
    private val notes = NotesStore(store, farmA, now = { Instant.ofEpochSecond(1_800_000_000) })

    private suspend fun dayOf(farmId: Long) = NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmId })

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

    private fun source() = NotesSource(store, scope)

    private fun todosModel(source: NotesSource = source()) = TodosListModel(source, displayOptions, scope)

    private fun TodosListModel.awaitState(predicate: (TodosListState) -> Boolean = { true }): TodosListState =
            state.await { it.isLoaded && predicate(it) }

    /**
     * Waits for a state matching [predicate], idling the main looper meanwhile: a farm switch reaches the source
     * through a `SharedPreferences` listener, which Robolectric delivers on the (paused) main looper.
     */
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

    /** Every `todo` / `note` row's completion flag on farm A. */
    private fun flags(): Map<Pair<String, String>, Boolean> = trackerDao.allRows(farmA)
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

    @Test
    fun testTheListIDAndPlaceholderAreTheFrozenOnes() {
        assertEquals("notes.todos", TodosListModel.LIST_ID)
        assertEquals("Search to-dos", TodosListModel.PLACEHOLDER)
        assertEquals("notes.notes", NotesListModel.LIST_ID)
        assertEquals("Search my notes", NotesListModel.PLACEHOLDER)
        assertEquals("Notes & To-dos", NotesText.TITLE)
        assertEquals("Notes", NotesText.NOTES_ROW_TITLE)
        assertEquals("Add to-do", NotesText.ADD_TODO)
        assertEquals("No to-dos yet. Add one with Add to-do, or from an item's page.", NotesText.TODOS_NONE_YET)
    }

    /** Ticket box: grouping into Overdue / Today / Upcoming / No date for a fixed farm date (Spring 10, Year 1). */
    @Test
    fun testGroupsForAFixedFarmDate() = runBlocking {
        assertEquals(9, dayOf(farmA))
        todos.add("Ship parsnips", null, 8, TodoRepeat.NONE) // Spring 9: overdue
        todos.add("Water crops", null, 9, TodoRepeat.DAILY) // today
        todos.add("Buy seeds", null, 12, TodoRepeat.NONE) // Spring 13: upcoming
        todos.add("Egg Festival", null, 10, TodoRepeat.NONE) // Spring 11: upcoming
        todos.add("Pufferfish", "(O)128") // no date
        val done = todos.add("Fix the fence")!!
        todos.toggleDone(done.id)

        val state = todosModel().awaitState { it.rows.size == 6 && it.titlesByGroup[TodoGroup.COMPLETED] != null }
        assertEquals(listOf("Overdue", "Today", "Upcoming", "No date", "Completed"), state.sections.map { it.title })
        assertEquals(
                "Upcoming is by due day, not the order added",
                mapOf(
                        TodoGroup.OVERDUE to listOf("Ship parsnips"), TodoGroup.TODAY to listOf("Water crops"),
                        TodoGroup.UPCOMING to listOf("Egg Festival", "Buy seeds"),
                        TodoGroup.NO_DATE to listOf("Pufferfish"), TodoGroup.COMPLETED to listOf("Fix the fence"),
                ),
                state.titlesByGroup,
        )
        val rows = state.rows.associateBy { it.title }
        assertEquals("Due Spring 9, year 1", rows["Ship parsnips"]?.subtitle)
        assertEquals("Due Spring 10, year 1 · Every day", rows["Water crops"]?.subtitle)
        assertNull(rows["Pufferfish"]?.subtitle)
        assertEquals(true, rows["Fix the fence"]?.isDone)
        assertEquals(false, rows["Water crops"]?.isDone)
    }

    @Test
    fun testTheGroupRuleAtItsEdges() {
        assertEquals(TodoGroup.OVERDUE, TodosListModel.group(TodoState(isOpen = true, dueDay = 8), today = 9))
        assertEquals(TodoGroup.TODAY, TodosListModel.group(TodoState(isOpen = true, dueDay = 9), today = 9))
        assertEquals(TodoGroup.UPCOMING, TodosListModel.group(TodoState(isOpen = true, dueDay = 10), today = 9))
        assertEquals(TodoGroup.NO_DATE, TodosListModel.group(TodoState(isOpen = true, dueDay = null), today = 9))
        assertEquals(TodoGroup.COMPLETED, TodosListModel.group(TodoState(isOpen = false, dueDay = 3), today = 9))
    }

    /**
     * The hide-completed toggle is the list's `showCompleted`; with everything done and hidden the list offers "All
     * done — show completed?", whose tap shows them again.
     */
    @Test
    fun testHideCompletedHidesTheCompletedGroupAndTheEmptyStateShowsItAgain() = runBlocking {
        val task = todos.add("Fix the fence")!!
        todos.toggleDone(task.id)
        val model = todosModel()
        assertEquals(listOf("Fix the fence"), model.awaitState { it.rows.any(TodoRow::isDone) }.shownTitles)
        model.menu.update { it.copy(showCompleted = false) }
        val hidden = model.awaitState { it.rows.isEmpty() }
        assertEquals(emptyList<String>(), hidden.shownTitles)
        assertFalse("the toggle was not saved", displayOptions.options("notes.todos").showCompleted)
        assertEquals(ListEmptyState.AllDone, hidden.emptyState)
        model.resolve(ListEmptyState.AllDone)
        val shown = model.awaitState { it.rows.isNotEmpty() }
        assertEquals(listOf("Fix the fence"), shown.shownTitles)
        assertNull(shown.emptyState)
    }

    /**
     * The amended box, from the list's side: a daily to-do ticked today reads under Completed, and after Next day reads
     * open under Today with tomorrow's date; an unticked one-off due today reads Overdue.
     */
    @Test
    fun testADailyToDoReopensAfterNextDayAndAMissedOneIsOverdue() = runBlocking {
        todos.add("Water crops", null, 9, TodoRepeat.DAILY)
        todos.add("Ship parsnips", null, 9, TodoRepeat.NONE)
        val model = todosModel()
        val water = model.awaitState { it.rows.size == 2 }.rows.first { it.title == "Water crops" }
        assertEquals(TodoToggle.TICKED, model.toggle(water.id))
        val ticked = model.awaitState { it.titlesByGroup[TodoGroup.COMPLETED] != null }
        assertEquals(listOf("Water crops"), ticked.titlesByGroup[TodoGroup.COMPLETED])
        assertEquals(listOf("Ship parsnips"), ticked.titlesByGroup[TodoGroup.TODAY])

        store.advanceDay(farmA) // the source follows the farm's day
        val next = model.awaitState { it.titlesByGroup[TodoGroup.OVERDUE] != null }
        assertEquals("the daily to-do did not reopen", listOf("Water crops"), next.titlesByGroup[TodoGroup.TODAY])
        assertEquals(listOf("Ship parsnips"), next.titlesByGroup[TodoGroup.OVERDUE])
        assertNull(next.titlesByGroup[TodoGroup.COMPLETED])
        assertEquals("Due Spring 11, year 1 · Every day", next.rows.first { it.title == "Water crops" }.subtitle)
    }

    /** R21: the box is the one check-off; delete and the store's add and edit are not. */
    @Test
    fun testOnlyTheBoxIsACheckOff() = runBlocking {
        val task = todos.add("Water crops")!!
        val other = todos.add("Gone")!!
        val model = todosModel()
        model.awaitState { it.rows.size == 2 }
        flagged { model.delete(other.id) }
        assertEquals(listOf("Water crops"), model.awaitState { it.rows.size == 1 }.shownTitles)
        assertNull("the delete did not reach the store", store.slots(farmA, TodoStore.DOMAIN, other.id).textValue)
        assertEquals("the delete changed a completion flag", 0, flagWrites)
        assertEquals(TodoToggle.TICKED, flagged { model.toggle(task.id) })
        assertEquals("the box is the one check-off", 1, flagWrites)
        assertTrue(store.slots(farmA, TodoStore.DOMAIN, task.id).completed)
    }

    @Test
    fun testSearchSortAndNoMatches() = runBlocking {
        todos.add("Water crops")
        todos.add("Buy seeds")
        val model = todosModel()
        assertEquals(
                "in-game keeps the order added", listOf("Water crops", "Buy seeds"),
                model.awaitState { it.rows.size == 2 }.shownTitles,
        )
        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        assertEquals(listOf("Buy seeds", "Water crops"), model.awaitState { it.options.sort == ListSort.ALPHABETICAL }.shownTitles)
        model.search.value = "seed"
        assertEquals(listOf("Buy seeds"), model.awaitState { it.search == "seed" }.shownTitles)
        model.search.value = "zzz"
        assertEquals(ListEmptyState.NoMatches, model.awaitState { it.search == "zzz" }.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        assertEquals(2, model.awaitState { it.search == "" }.shownTitles.size)
    }

    /** Farm A ≠ farm B, followed live through the farm switch. */
    @Test
    fun testToDosArePerFarm() = runBlocking {
        todos.add("Farm A task")
        val model = todosModel()
        assertEquals(listOf("Farm A task"), model.awaitState { it.rows.isNotEmpty() }.shownTitles)
        store.selectFarm(farmB)
        val onB = model.awaitState { it.hasNone }
        assertEquals(emptyList<String>(), onB.shownTitles)
        assertTrue(onB.hasNone)
        store.selectFarm(farmA)
        assertEquals(listOf("Farm A task"), model.awaitState { it.rows.isNotEmpty() }.shownTitles)
    }

    @Test
    fun testTheNotesRowCountsNotes() = runBlocking {
        val model = todosModel()
        assertNull(model.awaitState().notesSubtitle)
        notes.add("One")
        notes.add("Two")
        assertEquals("2 notes", model.awaitState { it.notesSubtitle == "2 notes" }.notesSubtitle)
        assertEquals("1 note", NotesText.notesCount(1))
    }

    /**
     * A14 (LANES rule 3): the source keys on the farm id only, so Next day and a rename re-group the list without
     * building a second pair of stores; a farm switch builds one.
     */
    @Test
    fun aDayChangeReGroupsWithoutRebuildingTheSource() = runBlocking {
        todos.add("Ship parsnips", null, 9, TodoRepeat.NONE)
        val source = source()
        val model = todosModel(source)
        assertEquals(listOf("Ship parsnips"), model.awaitState { it.rows.isNotEmpty() }.titlesByGroup[TodoGroup.TODAY])
        val before = source.current()

        store.advanceDay(farmA)
        assertEquals(
                listOf("Ship parsnips"),
                model.awaitState { it.titlesByGroup[TodoGroup.OVERDUE] != null }.titlesByGroup[TodoGroup.OVERDUE],
        )
        store.updateFarm(farmA, "A renamed", FarmType.Standard)
        store.farms().first { list -> list.any { it.name == "A renamed" } }
        assertSame("a day change or rename rebuilt the source", before, source.current())
        assertEquals(1, source.buildCount)

        store.selectFarm(farmB)
        model.awaitState { it.hasNone }
        assertEquals("a farm switch did not build its own source", 2, source.buildCount)
    }
}
