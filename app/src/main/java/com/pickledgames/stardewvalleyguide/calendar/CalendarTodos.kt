package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

// ASV-505: what the Calendar reads of one farm's to-dos, iOS `AppShellCoordinator.todosDue(on:)` and the `todosDue`
// it passes in `calendarDeps` (`Packages/AppShell/Sources/AppShell/AppShellCoordinator.swift:584-619` at `034ccf35`).
// Reads only: ticking a to-do stays Notes & To-dos' box (iOS `sheet(for:)`'s `.todo` case).

/**
 * The to-dos of [todoStore]'s farm due on a date, as the Calendar marks them (iOS `todosDue(on:)`):
 * `todoStore.dueOn(FarmDate(day, season, year).absoluteDay)` as `CalendarTodo(id, title)`, in the store's order.
 */
fun calendarTodosDue(todoStore: TodoStore): suspend (Season, Int, Int) -> List<CalendarTodo> = { season, day, year ->
    todoStore.dueOn(FarmDate(day = day, season = season, year = year).absoluteDay).map { CalendarTodo(it.id, it.title) }
}

/**
 * One farm's to-dos as the Calendar reads them: [due] answers a date (iOS `todosDue`), and [changes] emits on every
 * change of the farm's to-dos (an add, an edit, a tick), so the model re-reads (iOS re-reads on appearance,
 * `CalendarFeature.swift:153-160`). Each emission is compared by value, so emit the changed data, not a constant.
 */
class CalendarTodoSource(
    val changes: Flow<Any?>,
    val due: suspend (Season, Int, Int) -> List<CalendarTodo>,
) {
    companion object {
        /** Over [todoStore]: its [TodoStore.todos] flow and [calendarTodosDue]. */
        fun of(todoStore: TodoStore): CalendarTodoSource =
            CalendarTodoSource(todoStore.todos(), calendarTodosDue(todoStore))

        /**
         * Farm id → its to-dos over [store], the model's `todos` (one [TodoStore] per farm, as the Notes and Today
         * routes build it): "today" (for a repeating to-do with no day to count from) is the farm's day read fresh
         * from its row ([NotesSource.dayOf]).
         */
        fun forFarms(store: FarmStore): (Long) -> CalendarTodoSource = { farmId ->
            val today: suspend () -> Int = { NotesSource.dayOf(store.farms().first().firstOrNull { it.id == farmId }) }
            of(TodoStore(store, farmId, today))
        }
    }
}
