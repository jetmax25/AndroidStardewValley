package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * What the to-do form holds (iOS `TodoEditorModel`'s published fields): plain values, so a screen can keep it across a
 * configuration change and hand it back ([TodoEditorModel.restore]).
 */
data class TodoForm(
        val title: String = "",
        val hasDueDate: Boolean = false,
        val season: Season = Season.SPRING,
        val day: Int = 1,
        val year: Int = 1,
        val repeatRule: TodoRepeat = TodoRepeat.NONE,
) {
    /** A blank (trimmed) title saves nothing. The button is never dimmed (a dimmed label fails the contrast audit). */
    val canSave: Boolean get() = title.isNotBlank()

    /** "Day 10". */
    val dayTitle: String get() = NotesText.day(day)

    /** "Year 1". */
    val yearTitle: String get() = NotesText.year(year)

    /** The due day the form would save (`FarmDate.absoluteDay`); null without a due date. */
    val dueDay: Int? get() = if (hasDueDate) FarmDate(day = day, season = season, year = year).absoluteDay else null

    /** This form with its date set to [absoluteDay] (a negative day reads as Spring 1, Year 1). */
    fun withDue(absoluteDay: Int): TodoForm {
        val date = FarmDate(maxOf(absoluteDay, 0))
        return copy(season = date.season, day = date.day, year = date.year)
    }
}

/**
 * Add or edit a to-do (iOS `TodoEditorModel`, SVG-405): its title, an optional in-game due date (season, day 1–28,
 * year 1–99) and how it repeats. Saving and deleting are edits ([TodoStore.add] / [TodoStore.update] /
 * [TodoStore.remove]), never a check-off; the done box lives on the lists only.
 *
 * Built by [load] over the farm's [TodoStore] and its `today` (read fresh each time, as iOS `dependencies.today()`).
 * The screen collects [form], calls the setters, and pops on [onDone].
 */
class TodoEditorModel private constructor(
        private val todos: TodoStore,
        /** The to-do being edited; null for a new one (or an id that no longer reads). */
        val taskId: String?,
        private val today: suspend () -> Int,
        initial: TodoForm,
) {
    private val state = MutableStateFlow(initial)

    val form: StateFlow<TodoForm> = state.asStateFlow()

    /** Where the host pops the form, after a save or a delete. */
    var onDone: (() -> Unit)? = null

    val isEditing: Boolean get() = taskId != null

    /** "Add to-do" or "Edit to-do". */
    val screenTitle: String get() = if (isEditing) NotesText.EDIT_TODO else NotesText.ADD_TODO

    fun setTitle(title: String) = state.update { it.copy(title = title) }

    /** Turning the due date on starts it from today. */
    suspend fun setHasDueDate(on: Boolean) {
        val wasOn = state.value.hasDueDate
        val day = if (on && !wasOn) today() else null
        state.update { form -> (day?.let(form::withDue) ?: form).copy(hasDueDate = on) }
    }

    fun setSeason(season: Season) = state.update { it.copy(season = season) }

    /** Clamped to 1…28. */
    fun setDay(value: Int) = state.update { it.copy(day = value.coerceIn(1, FarmDate.DAYS_PER_SEASON)) }

    /** Clamped to [YEAR_RANGE]. */
    fun setYear(value: Int) = state.update { it.copy(year = value.coerceIn(YEAR_RANGE)) }

    fun setRepeat(rule: TodoRepeat) = state.update { it.copy(repeatRule = rule) }

    /** Hands back a form the screen kept (a configuration change). */
    fun restore(form: TodoForm) {
        state.value = form
    }

    /**
     * Adds or updates the to-do, then [onDone]; a blank title saves nothing and stays on the form (false). The store
     * decides from its own fresh read (an edit of a to-do deleted meanwhile writes nothing).
     */
    suspend fun save(): Boolean {
        val form = state.value
        if (!form.canSave) return false
        val id = taskId
        if (id != null) {
            todos.update(id, form.title, form.dueDay, form.repeatRule)
        } else {
            todos.add(form.title, linkedEntityId = null, dueDay = form.dueDay, repeat = form.repeatRule)
        }
        onDone?.invoke()
        return true
    }

    /** "Delete to-do", only when editing: an edit, never a check-off (no confirmation, as iOS). */
    suspend fun delete() {
        val id = taskId ?: return
        todos.remove(id)
        onDone?.invoke()
    }

    companion object {
        const val YEAR_FIRST: Int = 1
        const val YEAR_LAST: Int = 99
        val YEAR_RANGE: IntRange = YEAR_FIRST..YEAR_LAST

        /**
         * The form for [taskId] (null: a new to-do). An edit shows the due day the to-do reads with today (a reopened
         * one's next occurrence); with none, the date fields start at today.
         */
        suspend fun load(todos: TodoStore, taskId: String?, today: suspend () -> Int): TodoEditorModel {
            val task = taskId?.let { todos.task(it) }
            val day = today()
            val due = task?.state(day)?.dueDay
            val form = TodoForm(
                    title = task?.title ?: "",
                    hasDueDate = due != null,
                    repeatRule = task?.repeatRule ?: TodoRepeat.NONE,
            ).withDue(due ?: day)
            return TodoEditorModel(todos, task?.id, today, form)
        }
    }
}
