package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import java.text.Collator
import java.time.Instant
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/*
 * The Notes & To-dos models (ASV-427): iOS `TodosViewModel`, `NotesViewModel`, `TodoEditorModel` and `NoteEditorModel`
 * (`Packages/NotesFeature/Sources/NotesFeature/` at `034ccf35`) over ASV-426's [TodoStore] and [NotesStore].
 */

/**
 * The current farm's to-do and note stores (iOS `NotesFeatureDependencies.todos` / `.notes`), one pair per farm id.
 *
 * **One source per farm id (A14, LANES rule 3).** [stores] keys on `currentFarm().map { it?.id }.distinctUntilChanged()`,
 * so a day change, a rename or a context edit never builds a new pair (a farm switch does); [todosAndDay] pairs a
 * pair's to-dos with its own farm's date. The host remembers one [NotesSource] per screen group (ASV-428) and hands it to
 * every list model; an editor takes the pair it opens on ([current]).
 *
 * The stores' own `today` is read fresh from farm [FarmNotesStores.farmId]'s row at each write ([dayOf]), never from
 * the day a screen drew. To-dos and notes are shared domains (one list per farm, `ProgressScope.of`), so no player id.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesSource(
    private val store: FarmStore,
    scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
    private val newId: () -> String = { TodoStore.newUuid() },
) {
    private val builds = AtomicInteger(0)

    private val farm: SharedFlow<StoredFarm?> = store.currentFarm().shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The current farm's stores (null with no farm), rebuilt only when the current farm id changes. */
    val stores: SharedFlow<FarmNotesStores?> = farm.map { it?.id }.distinctUntilChanged()
            .map { id -> id?.let(::build) }
            .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** How many store pairs this source has built: one per farm id it has shown (the A14 test reads it). */
    internal val buildCount: Int get() = builds.get()

    /**
     * The current farm's to-dos (index order) with that same farm's day as `FarmDate.absoluteDay`: what the to-do groups
     * read (iOS `TodosViewModel.reload()` reads `today` and `store.all()` together, from the one farm it is built for).
     * Both halves come from the stores' farm [FarmNotesStores.farmId], so a pair never holds one farm's list and
     * another's day: on a farm switch nothing is emitted until the new farm's list has been read (ASV-542). A day
     * change or rename re-pairs without rebuilding the stores (A14). Empty and 0 with no farm.
     */
    fun todosAndDay(): Flow<Pair<List<TodoRecord>, Int>> = stores.flatMapLatest { s ->
        if (s == null) return@flatMapLatest flowOf(emptyList<TodoRecord>() to 0)
        val day = farm.filter { it?.id == s.farmId }.map(::dayOf).distinctUntilChanged()
        combine(s.todos.todos(), day) { todos, today -> todos to today }
    }

    /** The current farm's notes, in index order (empty with no farm). */
    fun notes(): Flow<List<NoteRecord>> = stores.flatMapLatest { it?.notes?.notes() ?: flowOf(emptyList()) }

    /** The current farm's stores now (null with no farm). */
    suspend fun current(): FarmNotesStores? = stores.first()

    /** The add ([taskId] null) or edit form on the current farm, its `today` read fresh from the farm row; null with no farm. */
    suspend fun todoEditor(taskId: String?): TodoEditorModel? {
        val farm = current() ?: return null
        return TodoEditorModel.load(farm.todos, taskId) { todayOf(farm.farmId) }
    }

    /** The add ([noteId] null) or edit form on the current farm; null with no farm. */
    suspend fun noteEditor(noteId: String?): NoteEditorModel? = current()?.let { NoteEditorModel.load(it.notes, noteId) }

    private fun build(farmId: Long): FarmNotesStores {
        builds.incrementAndGet()
        return FarmNotesStores(
                farmId = farmId,
                todos = TodoStore(store, farmId, today = { todayOf(farmId) }, newId = newId),
                notes = NotesStore(store, farmId, now = now, newId = newId),
        )
    }

    /** Farm [farmId]'s day read fresh from its row (0 when it is gone): what its stores' writes decide from. */
    private suspend fun todayOf(farmId: Long): Int = dayOf(store.farms().first().firstOrNull { it.id == farmId })

    companion object {
        /** [farm]'s date as `FarmDate.absoluteDay`; 0 (Spring 1, Year 1) with no farm. */
        fun dayOf(farm: StoredFarm?): Int = farm?.let { FarmDate.of(it.context).absoluteDay } ?: 0
    }
}

/** One farm's to-do and note stores. */
class FarmNotesStores(val farmId: Long, val todos: TodoStore, val notes: NotesStore)

/** Where a to-do is listed on a day (iOS `TodoGroup`), in drawing order. */
enum class TodoGroup(
        /** The English name the plank's test tag (`notes.group.<key>`) is built from, whatever language [title] is in. */
        val key: String,
) {
    OVERDUE("Overdue"), TODAY("Today"), UPCOMING("Upcoming"), NO_DATE("No date"), COMPLETED("Completed");

    /** The plank's words (English until S9, D9). */
    /** The plank's words; [key] stays the stored English name. */
    val title: String
        get() = when (this) {
            OVERDUE -> trc("NotesFeature", "Overdue")
            TODAY -> trc("NotesFeature", "Today")
            UPCOMING -> tr("Upcoming")
            NO_DATE -> tr("No date")
            COMPLETED -> trc("NotesFeature", "Completed")
        }
}

/** One to-do, as drawn (iOS `TodoRow`). */
data class TodoRow(
        val id: String,
        val title: String,
        /** The due date it reads with today and how it repeats: "Due Summer 3, year 1 · Every week". */
        val subtitle: String?,
        val isDone: Boolean,
)

/** One group's rows (iOS `TodoSection`). */
data class TodoSection(val group: TodoGroup, val rows: List<TodoRow>) {
    val title: String get() = group.title
    val key: String get() = group.key
}

/** One snapshot of the to-dos list: iOS `TodosViewModel` after `reload()`. */
data class TodosListState(
        /** False until the farm's to-dos have been read once (the list draws only its header meanwhile). */
        val isLoaded: Boolean = false,
        val sections: List<TodoSection> = emptyList(),
        val emptyState: ListEmptyState? = null,
        /** The farm has no to-do at all: the list shows [NotesText.TODOS_NONE_YET]. */
        val hasNone: Boolean = false,
        /** The "Notes" row's subtitle: "2 notes"; null with none. */
        val notesSubtitle: String? = null,
        val options: ListDisplayOptions = ListDisplayOptions(),
        val search: String = "",
) {
    val rows: List<TodoRow> get() = sections.flatMap { it.rows }
    val shownTitles: List<String> get() = rows.map { it.title }

    /** The titles under each group shown: `{NO_DATE: ["Pufferfish"]}`. */
    val titlesByGroup: Map<TodoGroup, List<String>> get() = sections.associate { it.group to it.rows.map(TodoRow::title) }
}

/**
 * The to-dos (iOS `TodosViewModel`, SVG-405): saved list [LIST_ID], search [PLACEHOLDER].
 *
 * - Open to-dos are grouped Overdue / Today / Upcoming / No date by the due day they read with on the farm's day
 *   ([TodoRecord.state]: a done repeating to-do whose next due day has come reads open again, with no write). Done
 *   ones follow under Completed, which the menu's "Show completed" hides.
 * - Sort: in-game (by due day, then the order added) or A–Z by title.
 * - The row's box is the one check-off ([toggle], [TodoStore.toggleDone], which decides from its fresh read). Opening,
 *   deleting and adding are edits. A row's body opens the editor ([open]), never the linked entity.
 *
 * The screen collects [state], sets [search], draws [menu] and wires [openEditor] / [openNotesList].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TodosListModel(
        private val source: NotesSource,
        displayOptions: ListDisplayOptionsStore,
        scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Sort and show-completed, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(LIST_ID, displayOptions, showsCompletedSection = true)

    /** Where the host pushes a to-do's editor (null: a new one). */
    var openEditor: ((String?) -> Unit)? = null

    /** Where the host pushes the notes list. */
    var openNotesList: (() -> Unit)? = null

    val state: StateFlow<TodosListState> =
            combine(source.todosAndDay(), source.notes().map { it.size }, menu.options, search) { (todos, today), notes, options, text ->
                state(todos, notes, today, options, text)
            }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, TodosListState())

    /** The box: the one check-off. What it did, decided by the store under its lock; [TodoToggle.NONE] with no farm. */
    suspend fun toggle(id: String): TodoToggle = source.current()?.todos?.toggleDone(id) ?: TodoToggle.NONE

    /** Swipe, long press or "Delete": an edit, never a check-off. */
    suspend fun delete(id: String) {
        source.current()?.todos?.remove(id)
    }

    fun open(id: String) {
        openEditor?.invoke(id)
    }

    fun openAdd() {
        openEditor?.invoke(null)
    }

    fun openNotes() {
        openNotesList?.invoke()
    }

    /** The empty state's way out: clear the search, or show completed again. Never a completion write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.NoMatches -> search.value = ""
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R34). */
        const val LIST_ID: String = "notes.todos"

        val PLACEHOLDER: String get() = NotesText.TODOS_PLACEHOLDER

        /** The group a to-do reads in on [today]: done → Completed; open with no due day → No date; else by due day. */
        fun group(state: TodoState, today: Int): TodoGroup {
            if (!state.isOpen) return TodoGroup.COMPLETED
            val due = state.dueDay ?: return TodoGroup.NO_DATE
            return when {
                due < today -> TodoGroup.OVERDUE
                due == today -> TodoGroup.TODAY
                else -> TodoGroup.UPCOMING
            }
        }

        /** The list as [todos] (index order), the note count, [today], [options] and [searchText] leave it. */
        fun state(
                todos: List<TodoRecord>, noteCount: Int, today: Int, options: ListDisplayOptions, searchText: String,
        ): TodosListState {
            val query = StardewListSearch(searchText)
            val grouped = linkedMapOf<TodoGroup, MutableList<Entry>>()
            todos.forEachIndexed { order, record ->
                if (!query.matches(record.title)) return@forEachIndexed
                val state = record.state(today)
                val group = group(state, today)
                if (group == TodoGroup.COMPLETED && !options.showCompleted) return@forEachIndexed
                grouped.getOrPut(group) { mutableListOf() } += Entry(record, state.dueDay, order)
            }
            val collator = titleCollator()
            val sections = TodoGroup.entries.mapNotNull { group ->
                val entries = grouped[group]?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val sorted = when {
                    options.sort == ListSort.ALPHABETICAL -> entries.sortedWith { a, b -> collator.compare(a.record.title, b.record.title) }
                    group != TodoGroup.COMPLETED -> entries.sortedWith(compareBy({ it.due ?: 0 }, { it.order }))
                    else -> entries
                }
                TodoSection(group, sorted.map { row(it.record, it.due, group) })
            }
            val hasNone = todos.isEmpty()
            val empty = when {
                sections.isNotEmpty() || hasNone -> null
                query.isActive -> ListEmptyState.NoMatches
                else -> ListEmptyState.AllDone
            }
            return TodosListState(
                    isLoaded = true, sections = sections, emptyState = empty, hasNone = hasNone,
                    notesSubtitle = NotesText.notesCount(noteCount), options = options, search = searchText,
            )
        }

        private fun row(record: TodoRecord, due: Int?, group: TodoGroup): TodoRow {
            val parts = listOfNotNull(
                    due?.let(NotesText::date)?.let(NotesText::due),
                    record.repeatRule.takeIf { it != TodoRepeat.NONE }?.let(NotesText::repeatTitle),
            )
            return TodoRow(
                    id = record.id, title = record.title, subtitle = parts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
                    isDone = group == TodoGroup.COMPLETED,
            )
        }

        /** iOS `localizedCaseInsensitiveCompare`: the device language's order, case ignored, accents kept. */
        internal fun titleCollator(): Collator =
                Collator.getInstance(Locale.getDefault()).apply { strength = Collator.SECONDARY }

        private class Entry(val record: TodoRecord, val due: Int?, val order: Int)
    }
}
