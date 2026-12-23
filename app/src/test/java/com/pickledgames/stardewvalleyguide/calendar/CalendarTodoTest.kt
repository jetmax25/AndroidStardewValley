package com.pickledgames.stardewvalleyguide.calendar

import android.app.Application
import com.pickledgames.stardewvalleyguide.calendar.CalendarEngineTest.Fixtures
import com.pickledgames.stardewvalleyguide.calendar.CalendarTestBed.Companion.todoKey
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.notes.TodoToggle
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch

/**
 * ASV-505: the Calendar marks the farm's to-dos due on a day. Ports iOS `CalendarTodoTests`
 * (`CalendarFeatureTests/CalendarTodoTests.swift` at `034ccf35`) by name over a fixed `todosDue` (the bed's [todos],
 * as iOS's), and `TodoLinkWiringTests.testATodoDueSummer9MarksTheCalendarUntilItIsDone`
 * (`AppShellTests/TodoLinkWiringTests.swift:106-131`) over a real [TodoStore]. A day with to-dos due draws the `todo`
 * kind, its content description (iOS "VoiceOver label") and its sheet name each one ("To-do: <title>"), "Upcoming 7
 * days" lists them, and the marks follow the store (a completed to-do is no longer due) and the `filter.todo` toggle.
 * Every wait's predicate is the asserted condition.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CalendarTodoTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private lateinit var bed: CalendarTestBed

    /** The sheet's closure line for the fixture's Tuesday Shop: its name, then the shop's note. */
    private val shut = "Tuesday Shop closed · ${CalendarTestBed.TUESDAY_SHOP_NOTE}"

    /** The farm is on Summer 1, year 1. Two to-dos are due Summer 9 and one Summer 4. */
    @Before
    fun setUp() {
        bed = CalendarTestBed(room, "calendar-todo-test", Season.SUMMER to 1)
        bed.todos = mapOf(
            todoKey(Season.SUMMER, 9, 1) to listOf(CalendarTodo("t1", "Buy seeds"), CalendarTodo("t2", "Water the melons")),
            todoKey(Season.SUMMER, 4, 1) to listOf(CalendarTodo("t3", "Ship parsnips")),
        )
    }

    private fun CalendarModel.assertTodoDays(days: List<Int>, message: String = "") =
        state.assertEventually(days, message) { s -> if (s.isLoaded) s.days(showing = CalendarEntryKind.TODO) else null }

    @Test
    fun theDaysWithTodosDueCarryTheTodoKindAndNoOtherDayDoes() {
        val model = bed.model()
        model.assertTodoDays(listOf(4, 9))
        // Summer 9 is a Tuesday: the fixture's Tuesday Shop is shut; the to-do comes after it (kind order).
        assertEquals(listOf(CalendarEntryKind.SHOP_CLOSURE, CalendarEntryKind.TODO), model.state.value.cells[8].kinds)
        assertTrue("the host was not asked for Summer 9", todoKey(Season.SUMMER, 9, 1) in bed.todoDaysAsked)
    }

    @Test
    fun aCellsVoiceOverLabelNamesEachTodo() {
        val model = bed.model()
        model.state.assertEventually("Summer 9, Tuesday: Tuesday Shop closed; To-do: Buy seeds; To-do: Water the melons") {
            it.cells.getOrNull(8)?.label
        }
        assertEquals("Summer 4, Thursday: To-do: Ship parsnips", model.state.value.cells[3].label)
        assertEquals("Summer 5, Friday: Traveling Cart; Krobus's special", model.state.value.cells[4].label)
    }

    /** Tapping the day lists its to-dos with the day's other entries. */
    @Test
    fun tappingTheDayListsItsTodos() {
        val model = bed.model()
        model.assertTodoDays(listOf(4, 9))
        model.select(9)
        model.assertSheet("Summer 9 · Tuesday") { it?.title }
        val sheet = model.daySheet.value!!
        assertEquals(listOf(shut, "To-do: Buy seeds", "To-do: Water the melons"), sheet.facts)
        assertEquals(emptyList<CalendarDaySheet.Row>(), sheet.rows)
    }

    /**
     * Review N1 of #326 (S7a close-out): opening a day's sheet builds that one day, never the month (iOS `select` builds
     * one): once the month is drawn, the only date the sheet asks `todosDue` about is its own.
     */
    @Test
    fun openingADaysSheetBuildsOnlyThatDay() {
        val model = bed.model()
        model.assertTodoDays(listOf(4, 9))
        bed.todoDaysAsked.clear()
        model.select(9)
        model.assertSheet("Summer 9 · Tuesday") { it?.title }
        assertEquals(setOf(todoKey(Season.SUMMER, 9, 1)), bed.todoDaysAsked.toSet())
    }

    /**
     * S7a close-out: a cell tapped while the next page is still being built opens the drawn month's day (iOS `select`
     * reads the grid's `season` / `year`), not the page's. The next month's build is held on [CalendarTestBed.dueGate].
     */
    @Test
    fun aCellTappedWhileTheNextPageBuildsOpensTheDrawnMonthsDay() {
        val model = bed.model()
        model.assertTodoDays(listOf(4, 9))
        val gate = CountDownLatch(1)
        bed.dueGate = gate
        try {
            model.showNextSeason()
            model.select(4)
        } finally {
            bed.dueGate = null
            gate.countDown()
        }
        model.assertSheet("Summer 4 · Thursday", "the tap opened the page's month, not the drawn one") { it?.title }
        model.state.assertEventually("Fall · Year 1") { it.monthTitle }
    }

    /**
     * Review of #342: the other trigger, a new day. With the grid following the farm on Summer 28, the farm moves to
     * Fall 1 and a cell is tapped while the Fall month is still being built: the drawn Summer's day opens.
     */
    @Test
    fun aCellTappedWhileANewDaysMonthBuildsOpensTheDrawnMonthsDay() {
        bed.farmBed.setDate(Season.SUMMER, 28)
        val model = bed.model()
        model.state.assertEventually("Summer · Year 1" to listOf(28)) { s ->
            if (s.isLoaded) s.monthTitle to s.todayDays else null
        }
        assertTrue("the grid does not follow the farm", model.followsFarm)
        val gate = CountDownLatch(1)
        bed.dueGate = gate
        try {
            bed.todoDaysStarted.clear()
            bed.farmBed.setDate(Season.FALL, 1)
            // The model has read the new day: the Fall month's build has started and is held on the gate.
            bed.todoDaysStarted.let { started ->
                val deadline = System.currentTimeMillis() + FestivalTestBed.TIMEOUT
                while (started.toList().none { it.season == Season.FALL }) {
                    assertTrue("the Fall build never started", System.currentTimeMillis() < deadline)
                    Thread.sleep(10)
                }
            }
            assertEquals("Summer · Year 1", model.state.value.monthTitle)
            model.select(4)
        } finally {
            bed.dueGate = null
            gate.countDown()
        }
        model.assertSheet("Summer 4 · Thursday", "the tap opened the new day's month, not the drawn one") { it?.title }
        model.state.assertEventually("Fall · Year 1") { it.monthTitle }
    }

    @Test
    fun upcomingSevenDaysListsADueTodo() {
        val model = bed.model()
        model.state.assertEventually("To-do: Ship parsnips") { s -> s.upcoming.firstOrNull { it.day.day == 4 }?.subtitle }
        val summer4 = model.state.value.upcoming.first { it.day.day == 4 }
        assertNull("Summer 9 is past the next 7 days", model.state.value.upcoming.firstOrNull { it.day.day == 9 })
        model.open(summer4)
        model.assertSheet(listOf("To-do: Ship parsnips")) { it?.facts }
    }

    /**
     * Once the to-do is completed the host no longer reports it due, and the mark goes on the next read (iOS on
     * appearing; here on the store's change), the open sheet with it.
     */
    @Test
    fun aCompletedTodoLosesItsMark() {
        val model = bed.model()
        model.assertTodoDays(listOf(4, 9))
        model.select(9)
        model.assertSheet(listOf(shut, "To-do: Buy seeds", "To-do: Water the melons")) { it?.facts }
        bed.todos = bed.todos + (todoKey(Season.SUMMER, 9, 1) to listOf(CalendarTodo("t2", "Water the melons")))
        model.state.assertEventually(false to true) { s ->
            val label = s.cells[8].label
            label.contains("Buy seeds") to label.contains("To-do: Water the melons")
        }
        model.assertSheet(listOf(shut, "To-do: Water the melons")) { it?.facts }

        bed.todos = emptyMap()
        model.assertTodoDays(emptyList())
        assertEquals(listOf(CalendarEntryKind.SHOP_CLOSURE), model.state.value.cells[8].kinds)
    }

    /** The marks obey the `filter.todo` toggle, saved under that key; the other kinds stay. */
    @Test
    fun hideTodosTakesTheMarksAwayAndIsSavedUnderFilterTodo() {
        val model = bed.model()
        model.assertTodoDays(listOf(4, 9))
        model.setShown(false, CalendarEntryKind.TODO)
        model.assertTodoDays(emptyList())
        assertEquals(listOf(CalendarEntryKind.SHOP_CLOSURE), model.state.value.cells[8].kinds)
        assertNull("a hidden to-do still lists its day", model.state.value.upcoming.firstOrNull { it.day.day == 4 })
        model.select(9)
        model.assertSheet(listOf(shut)) { it?.facts }
        assertEquals(mapOf("filter.todo" to "off"), bed.savedExtras())
        // While hidden nothing asks for to-dos: a new sheet and a new page build with no `todosDue` call.
        bed.todoDaysAsked.clear()
        model.select(4)
        model.assertSheet("Summer 4 · Thursday") { it?.title }
        model.showNextSeason()
        model.state.assertEventually("Fall · Year 1") { it.monthTitle }
        assertEquals("todosDue was asked while to-dos are hidden", emptySet<CalendarDate>(), bed.todoDaysAsked.toSet())
        model.showToday()

        model.setShown(true, CalendarEntryKind.TODO)
        model.state.assertEventually(listOf(CalendarEntryKind.SHOP_CLOSURE, CalendarEntryKind.TODO)) { it.cells[8].kinds }
        assertEquals(emptyMap<String, String>(), bed.savedExtras())
    }

    /**
     * The implementer's case (review): a farm switch shows only the new farm's to-dos and stops watching the old
     * farm's. Farm A has a to-do due Summer 9, farm B one due Summer 4.
     */
    @Test
    fun aFarmSwitchShowsOnlyTheNewFarmsTodos() {
        val summer = FarmContext.NEW_FARM_DEFAULT.copy(season = Season.SUMMER, day = 1, year = 1)
        val farmA = StoredFarm(501, "A", summer)
        val farmB = StoredFarm(502, "B", summer)
        bed.setTodos(farmA.id, mapOf(todoKey(Season.SUMMER, 9, 1) to listOf(CalendarTodo("a", "A's"))))
        bed.setTodos(farmB.id, mapOf(todoKey(Season.SUMMER, 4, 1) to listOf(CalendarTodo("b", "B's"))))
        val farm = MutableStateFlow<StoredFarm?>(farmA)
        val model = bed.model(farm = farm)
        model.state.assertEventually(farmA.id to listOf(9)) { it.farmId to it.days(showing = CalendarEntryKind.TODO) }
        bed.watchedFarms.assertEventually(setOf(farmA.id)) { it }

        farm.value = farmB
        model.state.assertEventually(farmB.id to listOf(4), "the old farm's to-dos are still marked") {
            it.farmId to it.days(showing = CalendarEntryKind.TODO)
        }
        bed.watchedFarms.assertEventually(setOf(farmB.id), "the old farm's to-dos are still watched") { it }
        // A change to the old farm's to-dos: the marks are still farm B's. This wait passes at once, so it cannot see a
        // late update; the `watchedFarms` check above is what pins that the old farm's watch was dropped.
        bed.setTodos(farmA.id, mapOf(todoKey(Season.SUMMER, 10, 1) to listOf(CalendarTodo("a2", "A's too"))))
        model.state.assertEventually(listOf(4)) { it.days(showing = CalendarEntryKind.TODO) }
    }

    /**
     * The implementer's case (review N1): over a real [TodoStore], a repeating to-do with no due day is due on the farm's
     * own day ([TodoStore.dueOn]'s "today"), read again on every farm read, so the mark moves with a new day.
     */
    @Test
    fun anUnanchoredRepeatingTodoIsMarkedOnTheFarmsDay() {
        val farmBed = bed.farmBed
        val store = farmBed.store
        val todoStore = TodoStore(
            store, farmBed.farm,
            today = { NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmBed.farm }) },
        )
        assertNotNull(farmBed.timed { todoStore.add(title = "Water the crops", repeat = TodoRepeat.DAILY) })
        val model = CalendarModel(
            Fixtures.engine(), FestivalTables.of(Fixtures.festivals), CalendarTestBed.NOTED_SHOPS,
            CalendarTestBed.NOTED_EVENTS, CalendarTestBed::itemName, store, bed.displayOptions,
            room.scope(Dispatchers.Default), todos = CalendarTodoSource.forFarms(store),
        )
        model.assertTodoDays(listOf(1), "an unanchored repeat is not due on the farm's day")
        bed.advanceDay()
        model.assertTodoDays(listOf(2), "the mark did not move with the farm's day")
    }

    /** The filter sheet has a "To-dos" section whose choices name the kind. */
    @Test
    fun theFilterSheetHasATodosSection() {
        val model = bed.model()
        val section = model.menu.sections.firstOrNull { it.title == "To-dos" }
        assertNotNull(section)
        assertEquals(listOf("Show to-dos", "Hide to-dos"), section!!.choices.map { it.title })
        assertEquals(9, model.menu.sections.size)
    }

    /** A to-do is dated by season and year: paging to Summer of year 2 shows none of year 1's. */
    @Test
    fun aTodoIsMarkedOnlyInItsOwnYear() {
        val model = bed.model()
        model.assertTodoDays(listOf(4, 9))
        repeat(4) { model.showNextSeason() }
        model.state.assertEventually("Summer · Year 2" to emptyList<Int>()) {
            it.monthTitle to it.days(showing = CalendarEntryKind.TODO)
        }
    }

    /**
     * Over a real [TodoStore] (Room): a to-do due Summer 9 marks the Calendar until it is ticked. iOS's check-off
     * count (`adHooks.checkOffs`) is not asserted here (what `FarmStore.writes` reports is `FarmWriteTest`'s); the
     * tick's completion flag is.
     */
    @Test
    fun aTodoDueSummer9MarksTheCalendarUntilItIsDone() {
        val farmBed = bed.farmBed
        val store = farmBed.store
        val todoStore = TodoStore(
            store, farmBed.farm,
            today = { NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmBed.farm }) },
        )
        val summer9 = FarmDate(day = 9, season = Season.SUMMER).absoluteDay
        val todo = farmBed.timed { todoStore.add(title = "Buy melon seeds", dueDay = summer9) }
        assertNotNull(todo)
        val due = calendarTodosDue(todoStore)
        assertEquals(
            listOf(CalendarTodo(todo!!.id, "Buy melon seeds")), farmBed.timed { due(Season.SUMMER, 9, 1) },
        )
        assertEquals(emptyList<CalendarTodo>(), farmBed.timed { due(Season.SUMMER, 10, 1) })

        val model = CalendarModel(
            Fixtures.engine(), FestivalTables.of(Fixtures.festivals), CalendarTestBed.NOTED_SHOPS,
            CalendarTestBed.NOTED_EVENTS, CalendarTestBed::itemName, store, bed.displayOptions,
            room.scope(Dispatchers.Default), todos = CalendarTodoSource.forFarms(store),
        )
        model.state.assertEventually(true to true) { s ->
            val cell = s.cells.getOrNull(8)
            (cell?.kinds?.contains(CalendarEntryKind.TODO) == true) to (cell?.label?.contains("To-do: Buy melon seeds") == true)
        }
        model.select(9)
        model.assertSheet(true) { it?.facts?.contains("To-do: Buy melon seeds") == true }

        // Rule 17: the box's completion flag is the check-off written (its report is `FarmWriteTest`'s).
        assertEquals(TodoToggle.TICKED, farmBed.timed { todoStore.toggleDone(todo.id) })
        assertTrue(farmBed.timed { todoStore.task(todo.id) }!!.isDone)
        model.state.assertEventually(false, "a done to-do still marks its day") { s ->
            s.cells.getOrNull(8)?.kinds?.contains(CalendarEntryKind.TODO)
        }
        model.assertSheet(false) { it?.facts?.contains("To-do: Buy melon seeds") }
    }
}
