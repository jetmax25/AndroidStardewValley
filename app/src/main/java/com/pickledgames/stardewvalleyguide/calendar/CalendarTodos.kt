package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.TodoRecord
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// ASV-505: what the Calendar reads of one farm's to-dos, iOS `AppShellCoordinator.todosDue(on:)` and the `todosDue`
// it passes in `calendarDeps` (`Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:584-619` at `034ccf35`).
// Reads only: ticking a to-do stays Notes & To-dos' box (iOS `sheet(for:)`'s `.todo` case).

/** The to-dos due on a date (iOS `todosDue`): season, day of the season, year. Pure: no read per call. */
typealias CalendarTodosDue = (Season, Int, Int) -> List<CalendarTodo>

/**
 * The to-dos of [todoStore]'s farm due on a date, iOS `todosDue(on:)` as written:
 * `todoStore.dueOn(FarmDate(day, season, year).absoluteDay)` as `CalendarTodo(id, title)`, in the store's order. Two
 * store reads per date, so the model does not call it: it reads through [CalendarTodoSource], whose in-memory
 * [calendarTodosDue] over one read gives the same answers. Kept as the reference the real-store test pins.
 */
fun calendarTodosDue(todoStore: TodoStore): suspend (Season, Int, Int) -> List<CalendarTodo> = { season, day, year ->
    todoStore.dueOn(FarmDate(day = day, season = season, year = year).absoluteDay).map { CalendarTodo(it.id, it.title) }
}

/**
 * [records] as a [CalendarTodosDue] on farm day [today]: [TodoStore.dueOn] over one read (the same answer as
 * [calendarTodosDue] for that read), computed in memory for each date asked.
 */
fun calendarTodosDue(records: List<TodoRecord>, today: Int): CalendarTodosDue = { season, day, year ->
    TodoStore.dueOn(records, FarmDate(day = day, season = season, year = year).absoluteDay, today)
        .map { CalendarTodo(it.id, it.title) }
}

/**
 * One farm's to-dos as the Calendar reads them. [changes] must emit the current to-dos at once, then again on every
 * change (an add, an edit, a tick): each value answers every date of one build, with no read per date. The model
 * rebuilds on every emission (`combine` does not drop a repeat), and re-collects on every farm read (a new day or a
 * farm switch), so "today" is read once per emission (iOS re-reads on appearance, `CalendarFeature.swift:153-160`).
 */
class CalendarTodoSource(val changes: Flow<CalendarTodosDue>) {
    companion object {
        /** Over [todoStore]: each [TodoStore.todos] value with [today] read once, answered by [TodoStore.dueOn]. */
        fun of(todoStore: TodoStore, today: suspend () -> Int): CalendarTodoSource =
            CalendarTodoSource(todoStore.todos().map { records -> calendarTodosDue(records, today()) })

        /**
         * Farm id → its to-dos over [store], the model's `todos` (one [TodoStore] per farm, as the Notes and Today
         * routes build it): "today" (for a repeating to-do with no day to count from) is the farm's day read fresh
         * from its row ([NotesSource.dayOf]).
         */
        fun forFarms(store: FarmStore): (Long) -> CalendarTodoSource = { farmId ->
            val today: suspend () -> Int = { NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmId }) }
            of(TodoStore(store, farmId, today), today)
        }
    }
}
