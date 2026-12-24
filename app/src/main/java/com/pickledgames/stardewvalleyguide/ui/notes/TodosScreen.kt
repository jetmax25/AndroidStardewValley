package com.pickledgames.stardewvalleyguide.ui.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.notes.NotesText
import com.pickledgames.stardewvalleyguide.notes.TodoRow
import com.pickledgames.stardewvalleyguide.notes.TodosListModel
import com.pickledgames.stardewvalleyguide.notes.TodosListState
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRemovableRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/**
 * Notes & To-dos (ASV-428), iOS `TodosView` / `TodosRows` (`Packages/NotesFeature/Sources/NotesFeature/
 * NotesViews.swift` at `034ccf35`) over ASV-427's [TodosListModel]: the bar "Notes & To-dos" with the farm line,
 * `Patterns/List`'s header ("Search to-dos", "Sort & filter": Sort and "Show completed"), then "Notes" ("2 notes"),
 * "Add to-do", "No to-dos yet…" when there are none, and the groups' planks and rows.
 *
 * A row's box is the one check-off ([TodosListModel.toggle]); its body opens the editor; "Delete" (a swipe, the
 * long-press menu or the accessibility action) is an edit. Every write runs through [launchEdit]. The search text is
 * `rememberSaveable` (A13); the model reads the group's one [com.pickledgames.stardewvalleyguide.notes.NotesSource]
 * ([rememberNotesSource], A14) and is the page's own.
 *
 * Known gap (recorded in the ticket): on a farm switch the model can draw farm A's to-dos grouped by farm B's day for
 * one emission, as its `combine` reads the to-dos and the day from two collectors; the state carries no farm id, so
 * the screen cannot gate on it.
 */
@Composable
fun TodosScreen(deps: FarmDependencies, tab: ShellTab, farmName: String?, modifier: Modifier = Modifier) {
    val source = rememberNotesSource(deps, tab)
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(source, deps) {
        TodosListModel(source, deps.listDisplayOptions, scope).also { model ->
            model.search.value = search
            model.openEditor = { id -> deps.push(NotesRoutes.todo(tab, id)) }
            model.openNotesList = { deps.push(NotesRoutes.notesList(tab)) }
        }
    }
    val state by model.state.collectAsState()
    fun setSearch(text: String) {
        search = text
        model.search.value = text
    }
    TodosList(
        state = state,
        menu = model.menu,
        farmName = farmName,
        search = search,
        onSearchChange = ::setSearch,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        onOpen = model::open,
        onDelete = { id -> scope.launchEdit { model.delete(id) } },
        onAdd = model::openAdd,
        onNotes = model::openNotes,
        onEmptyState = { empty ->
            if (empty == ListEmptyState.NoMatches) setSearch("") else model.resolve(empty)
        },
        modifier = modifier,
    )
}

/**
 * The to-dos over [state] under the bar, split from [TodosScreen] so a test drives it without a shell. Until the
 * farm's to-dos are read once ([TodosListState.isLoaded]) only the header draws (LANES rule 6).
 */
@Composable
internal fun TodosList(
    state: TodosListState,
    menu: ListDisplayOptionsMenu,
    farmName: String?,
    search: String,
    onSearchChange: (String) -> Unit,
    onToggle: (String) -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit,
    onNotes: () -> Unit,
    onEmptyState: (ListEmptyState) -> Unit,
    modifier: Modifier = Modifier,
) {
    NotesListFrame(
        title = NotesText.TITLE,
        farmName = farmName,
        placeholder = TodosListModel.PLACEHOLDER,
        menu = menu,
        search = search,
        onSearchChange = onSearchChange,
        emptyState = state.emptyState,
        onEmptyState = onEmptyState,
        modifier = modifier,
    ) {
        if (!state.isLoaded) return@NotesListFrame
        item(key = NotesTags.NOTES_ROW) {
            StardewRow(
                title = NotesText.NOTES_ROW_TITLE,
                subtitle = state.notesSubtitle,
                onOpen = onNotes,
                modifier = Modifier.testTag(NotesTags.NOTES_ROW).stardewRowInset(),
            )
        }
        item(key = NotesTags.ADD_TODO) {
            StardewRow(
                title = NotesText.ADD_TODO,
                onOpen = onAdd,
                modifier = Modifier.testTag(NotesTags.ADD_TODO).stardewRowInset(),
            )
        }
        if (state.hasNone) {
            item(key = NotesTags.NONE_YET) {
                StardewCenteredRow(NotesText.TODOS_NONE_YET, Modifier.testTag(NotesTags.NONE_YET).stardewRowInset())
            }
        }
        state.sections.forEach { section ->
            item(key = NotesTags.group(section.key)) {
                StardewPlank(StardewPlankForm.Plain(section.title), Modifier.testTag(NotesTags.group(section.key)))
            }
            stardewColumnItems(section.rows, "notes.todo.${section.key}", key = { "notes.todo.row.${it.id}" }) { row, _ -> TodoRowItem(row, onToggle, onOpen, onDelete) }
        }
    }
}

@Composable
private fun TodoRowItem(row: TodoRow, onToggle: (String) -> Unit, onOpen: (String) -> Unit, onDelete: (String) -> Unit) {
    StardewRemovableRow(
        actionName = NotesText.DELETE,
        onRemove = { onDelete(row.id) },
        swipe = true,
        modifier = Modifier.testTag(NotesTags.todo(row.title)),
        swipeTag = NotesTags.SWIPE_DELETE,
    ) { actions ->
        StardewRow(
            title = row.title,
            subtitle = row.subtitle,
            isChecked = row.isDone,
            onToggle = { onToggle(row.id) },
            onOpen = { onOpen(row.id) },
            actions = actions,
        )
    }
}

/**
 * A Notes list's frame (iOS `NotesListHostingController` over `StardewListScreen`): the bar [title] with [farmName],
 * the list's header ([placeholder], "Sort & filter" opening [menu]'s sheet), then [rows] or the [emptyState] row.
 */
@Composable
internal fun NotesListFrame(
    title: String,
    farmName: String?,
    placeholder: String,
    menu: ListDisplayOptionsMenu,
    search: String,
    onSearchChange: (String) -> Unit,
    emptyState: ListEmptyState?,
    onEmptyState: (ListEmptyState) -> Unit,
    modifier: Modifier = Modifier,
    rows: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val options by menu.options.collectAsState()
    val layout = remember(menu, options, LocalConfiguration.current) { menu.layout() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            StardewListScreen(
                placeholder = placeholder,
                search = search,
                onSearchChange = onSearchChange,
                changedCount = layout.changedCount,
                onOpenSheet = { sheetOpen = true },
                emptyState = emptyState,
                onEmptyState = onEmptyState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                rows = rows,
            )
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false })
    }
}

/** The Notes & To-dos screens' test tags: iOS's accessibility identifiers. */
internal object NotesTags {
    const val NOTES_ROW: String = "notes.notes"
    const val ADD_TODO: String = "notes.addTodo"
    const val ADD_NOTE: String = "notes.addNote"
    const val NONE_YET: String = "notes.noneYet"
    const val SWIPE_DELETE: String = "notes.swipeDelete"
    const val TITLE_FIELD: String = "notes.editor.title"
    const val DUE_DATE: String = "notes.editor.dueDate"
    const val TEXT_FIELD: String = "notes.editor.text"
    const val SAVE: String = "notes.editor.save"
    const val DELETE: String = "notes.editor.delete"

    fun group(key: String): String = "notes.group.$key"
    fun todo(title: String): String = "notes.todo.$title"
    fun note(title: String): String = "notes.note.$title"
}
