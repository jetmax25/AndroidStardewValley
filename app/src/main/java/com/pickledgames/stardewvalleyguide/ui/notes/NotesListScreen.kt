package com.pickledgames.stardewvalleyguide.ui.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.notes.NotesListModel
import com.pickledgames.stardewvalleyguide.notes.NotesListState
import com.pickledgames.stardewvalleyguide.notes.NotesText
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRemovableRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/**
 * The notes (ASV-428), iOS `NotesListView` / `NotesRows` (`NotesViews.swift` at `034ccf35`) over ASV-427's
 * [NotesListModel]: the bar "Notes" with the farm line, the header ("Search my notes", "Sort & filter": newest first or
 * A–Z), "Add note", "No notes yet…" when there are none, then each note (its first line, "Edited Nov 14, 2026"). A row
 * opens its editor; "Delete" is a swipe, the long-press menu or the accessibility action, an edit through
 * [launchEdit]. It reads the group's one source ([rememberNotesSource]); the search text is `rememberSaveable`.
 */
@Composable
fun NotesListScreen(deps: FarmDependencies, tab: ShellTab, farmName: String?, modifier: Modifier = Modifier) {
    val source = rememberNotesSource(deps, tab)
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(source, deps) {
        NotesListModel(source, deps.listDisplayOptions, scope).also { model ->
            model.search.value = search
            model.openEditor = { id -> deps.push(NotesRoutes.note(tab, id)) }
        }
    }
    val state by model.state.collectAsState()
    fun setSearch(text: String) {
        search = text
        model.search.value = text
    }
    NotesList(
        state = state,
        menu = model.menu,
        farmName = farmName,
        search = search,
        onSearchChange = ::setSearch,
        onOpen = model::open,
        onDelete = { id -> scope.launchEdit { model.delete(id) } },
        onAdd = model::openAdd,
        onEmptyState = { empty -> if (empty == ListEmptyState.NoMatches) setSearch("") },
        modifier = modifier,
    )
}

/** The notes over [state] under the bar; only the header until the notes are read once (LANES rule 6). */
@Composable
internal fun NotesList(
    state: NotesListState,
    menu: ListDisplayOptionsMenu,
    farmName: String?,
    search: String,
    onSearchChange: (String) -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit,
    onEmptyState: (ListEmptyState) -> Unit,
    modifier: Modifier = Modifier,
) {
    NotesListFrame(
        title = NotesText.NOTES_TITLE,
        farmName = farmName,
        placeholder = NotesListModel.PLACEHOLDER,
        menu = menu,
        search = search,
        onSearchChange = onSearchChange,
        emptyState = state.emptyState,
        onEmptyState = onEmptyState,
        modifier = modifier,
    ) {
        if (!state.isLoaded) return@NotesListFrame
        item(key = NotesTags.ADD_NOTE) {
            StardewRow(
                title = NotesText.ADD_NOTE,
                onOpen = onAdd,
                modifier = Modifier.testTag(NotesTags.ADD_NOTE).stardewRowInset(),
            )
        }
        if (state.hasNone) {
            item(key = NotesTags.NONE_YET) {
                StardewCenteredRow(NotesText.NOTES_NONE_YET, Modifier.testTag(NotesTags.NONE_YET).stardewRowInset())
            }
        }
        stardewColumnItems(state.rows, "notes", key = { "notes.note.row.${it.id}" }) { row, _ ->
            StardewRemovableRow(
                actionName = NotesText.DELETE,
                onRemove = { onDelete(row.id) },
                swipe = true,
                modifier = Modifier.testTag(NotesTags.note(row.title)),
                swipeTag = NotesTags.SWIPE_DELETE,
            ) { actions ->
                StardewRow(title = row.title, subtitle = row.subtitle, onOpen = { onOpen(row.id) }, actions = actions)
            }
        }
    }
}
