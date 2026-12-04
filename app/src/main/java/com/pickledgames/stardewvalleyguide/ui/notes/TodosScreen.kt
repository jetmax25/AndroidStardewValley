package com.pickledgames.stardewvalleyguide.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.pickledgames.stardewvalleyguide.notes.NotesText
import com.pickledgames.stardewvalleyguide.notes.TodoRow
import com.pickledgames.stardewvalleyguide.notes.TodosListModel
import com.pickledgames.stardewvalleyguide.notes.TodosListState
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.withTimeoutOrNull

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
            items(section.rows, key = { "notes.todo.row.${it.id}" }) { row -> TodoRowItem(row, onToggle, onOpen, onDelete) }
        }
    }
}

@Composable
private fun TodoRowItem(row: TodoRow, onToggle: (String) -> Unit, onOpen: (String) -> Unit, onDelete: (String) -> Unit) {
    NotesDeletable(onDelete = { onDelete(row.id) }, modifier = Modifier.testTag(NotesTags.todo(row.title))) { actions ->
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
    val layout = remember(menu, options) { menu.layout() }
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

/**
 * A row's "Delete" (iOS `notesDeletable` / `NotesSwipeToDelete`): the accessibility action handed to [content] (the
 * row clears and sets its own semantics, so it carries the action itself), a long press that opens a menu with
 * "Delete", and a leftward swipe past [NotesMetric.swipeThreshold] that shows a "Delete" button beside the row (a
 * rightward one hides it). No confirmation, as iOS (README decision 7).
 */
@Composable
internal fun NotesDeletable(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (actions: List<CustomAccessibilityAction>) -> Unit,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val threshold = with(LocalDensity.current) { NotesMetric.swipeThreshold.toPx() }
    val across = remember { FloatArray(1) }
    val actions = remember(onDelete) { listOf(CustomAccessibilityAction(NotesText.DELETE) { onDelete(); true }) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        // The inset is inside the gestures, so a swipe that starts at the row's edge is still the row's.
        modifier = modifier
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta -> across[0] += delta },
                onDragStarted = { across[0] = 0f },
                onDragStopped = {
                    if (across[0] < -threshold) revealed = true else if (across[0] > threshold) revealed = false
                },
            )
            .pointerInput(Unit) {
                // On the Initial pass, before the row's own tap: a press held past the long-press timeout without
                // moving opens the menu, and the rest of that gesture is consumed so the row does not open too.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                .firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                        }
                    }
                    if (released == null) {
                        menuOpen = true
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }
            }
            .stardewRowInset(),
    ) {
        Box(Modifier.weight(1f)) {
            content(actions)
            if (menuOpen) {
                NotesPopupMenu(
                    options = listOf(NotesText.DELETE to { menuOpen = false; onDelete() }),
                    onDismiss = { menuOpen = false },
                )
            }
        }
        if (revealed) {
            StardewButton(
                title = NotesText.DELETE,
                onClick = {
                    revealed = false
                    onDelete()
                },
                // As wide as its word: the button fills the width it is given.
                modifier = Modifier.width(IntrinsicSize.Max).testTag(NotesTags.SWIPE_DELETE),
            )
        }
    }
}

/**
 * A small drop-down of [options] (words, action) over its anchor's trailing end, on an opaque `surfaceOnArt` plate
 * (`radius.card`), each 44 dp in `body`: the long-press menu and the editors' pickers (iOS a system `Menu`, drawn here
 * as `StardewMenuButton`'s is). A tap outside or Back closes it.
 */
@Composable
internal fun NotesPopupMenu(options: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    val colors = StardewTheme.colors
    Popup(alignment = Alignment.TopEnd, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier
                .width(IntrinsicSize.Max)
                .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                .padding(vertical = StardewSpace.xs),
        ) {
            options.forEach { (title, action) ->
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = action,
                        )
                        .padding(horizontal = StardewSpace.l, vertical = StardewSpace.s),
                ) {
                    Text(title, style = StardewTheme.textStyle(StardewTextRole.Body))
                }
            }
        }
    }
}

/** The Notes & To-dos screens' fixed values (iOS `NotesMetric`). */
internal object NotesMetric {
    /** How far a row is dragged sideways before the swipe counts (iOS 50 pt). */
    val swipeThreshold = 50.dp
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
