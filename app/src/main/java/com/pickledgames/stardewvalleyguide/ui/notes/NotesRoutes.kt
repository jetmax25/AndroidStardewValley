package com.pickledgames.stardewvalleyguide.ui.notes

import android.net.Uri
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/*
 * Notes & To-dos' routes (ASV-400; iOS the Farm hub's "Notes & To-dos" row and Today's `openTodo`,
 * `AppShellCoordinator.swift:664-667`, `pushTodoEditor` 1383, `makeNotesScreen` / `notesDeps` 1283-1298). Registered
 * on every tab's graph by `farmDestinations`. ASV-428 puts the screens here: the to-dos ([TodosScreen]) and the notes
 * list ([NotesListScreen]) in one nested graph whose entry holds their one [NotesSource] (A14), and the two editors
 * ([TodoEditorScreen], [NoteEditorScreen]) beside it, each with its own per-entry source (A18), since Today pushes the
 * to-do editor with no list under it (ASV-429).
 */

/** Notes & To-dos' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object NotesRoutes {
    const val ID: String = "id"

    /** The `{id}` of a new to-do or note. Part of a route: never change it. */
    const val NEW: String = "new"

    /** Notes & To-dos (the to-dos), on [tab]. */
    fun notes(tab: ShellTab): String = "${tab.route}/notes"

    /** The notes list, on [tab]. */
    fun notesList(tab: ShellTab): String = "${notes(tab)}/notes"

    /** The to-do editor for [id] on [tab]; null ([NEW]) adds a to-do. */
    fun todo(tab: ShellTab, id: String? = null): String = "${tab.route}/todo/${Uri.encode(id ?: NEW)}"

    /** The note editor for [id] on [tab]; null ([NEW]) adds a note. */
    fun note(tab: ShellTab, id: String? = null): String = "${tab.route}/note/${Uri.encode(id ?: NEW)}"

    internal fun todoPattern(tab: ShellTab): String = "${tab.route}/todo/{$ID}"
    internal fun notePattern(tab: ShellTab): String = "${tab.route}/note/{$ID}"

    /**
     * The nested graph holding the to-dos and the notes list on [tab]; its entry holds their one source
     * ([rememberNotesSource]). `notesGroup`, a sibling of `notes`, never a child of it; no `todo/{id}` or `note/{id}`
     * pattern can match it.
     */
    internal fun group(tab: ShellTab): String = "${tab.route}/notesGroup"

    /** A route's `{id}`: null for [NEW] (an add form). */
    internal fun idOf(argument: String?): String? = argument?.takeIf { it != NEW }
}

/**
 * `notes` and `notes/notes` in the nested graph [NotesRoutes.group], then `todo/{id}` and `note/{id}`, on [tab].
 * Each screen reads [deps] inside its destination, so only an opened screen needs the shell.
 */
fun NavGraphBuilder.notesDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    val id = listOf(navArgument(NotesRoutes.ID) { type = NavType.StringType })
    navigation(route = NotesRoutes.group(tab), startDestination = NotesRoutes.notes(tab)) {
        composable(NotesRoutes.notes(tab)) { TodosScreen(deps(tab), tab, farmName = rememberShellFarmName()) }
        composable(NotesRoutes.notesList(tab)) { NotesListScreen(deps(tab), tab, farmName = rememberShellFarmName()) }
    }
    composable(NotesRoutes.todoPattern(tab), arguments = id) { entry ->
        TodoEditorScreen(
            source = rememberEditorNotesSource(deps(tab)),
            taskId = NotesRoutes.idOf(entry.arguments?.getString(NotesRoutes.ID)),
            farmName = rememberShellFarmName(),
            onBack = rememberGoBack(),
        )
    }
    composable(NotesRoutes.notePattern(tab), arguments = id) { entry ->
        NoteEditorScreen(
            source = rememberEditorNotesSource(deps(tab)),
            noteId = NotesRoutes.idOf(entry.arguments?.getString(NotesRoutes.ID)),
            farmName = rememberShellFarmName(),
            onBack = rememberGoBack(),
        )
    }
}

/** Pops the screen (iOS `popViewController`), through the activity's Back, as every detail page goes back. */
@Composable
private fun rememberGoBack(): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher) { { dispatcher?.onBackPressed() } }
}

/**
 * Where a Notes & To-dos screen group keeps its one [NotesSource]: a [ViewModel] whose [viewModelScope] is the
 * source's scope, so the source's shared farm flow stops when the holder is cleared. The source keys its stores on the
 * current farm id itself (LANES rule 3).
 */
internal class NotesSourceHolder(store: FarmStore) : ViewModel() {
    val source: NotesSource = NotesSource(store, viewModelScope)

    companion object {
        /** The group holder's key in its owner's ViewModel store. */
        const val KEY: String = "notes/source"

        /** An editor's own holder's key in its entry's store (A18). */
        const val EDITOR_KEY: String = "notes/editorSource"
    }
}

/**
 * The Notes & To-dos group's one [NotesSource] (A14), as `rememberMonstersSource`: the holder lives in the back-stack
 * entry of the nested graph [NotesRoutes.group] on [tab], so the to-dos and the notes list read and write through one
 * source, Back reuses it, and popping the group clears it. A screen hosted outside the group (a test) keeps it in its
 * own owner. The **holder itself** is remembered once per screen, so a screen fading out after its group was popped
 * never reads the destroyed entry.
 */
@Composable
internal fun rememberNotesSource(deps: FarmDependencies, tab: ShellTab): NotesSource {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Notes screen needs a ViewModelStoreOwner" }
    val holder = remember(deps, tab, local) {
        holder(deps.backStackEntry(NotesRoutes.group(tab)) ?: local, deps.farmStore, NotesSourceHolder.KEY)
    }
    return holder.source
}

/**
 * An editor's own [NotesSource], in its own back-stack entry (A18): the editors are pushed off the group (and from
 * Today with no list under them); each write goes through this source once, and the lists re-read from the shared
 * store's Room flows.
 */
@Composable
internal fun rememberEditorNotesSource(deps: FarmDependencies): NotesSource {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Notes editor needs a ViewModelStoreOwner" }
    val holder = remember(deps, local) { holder(local, deps.farmStore, NotesSourceHolder.EDITOR_KEY) }
    return holder.source
}

private fun holder(owner: ViewModelStoreOwner, store: FarmStore, key: String): NotesSourceHolder {
    val factory = viewModelFactory { initializer { NotesSourceHolder(store) } }
    return ViewModelProvider.create(owner, factory)[key, NotesSourceHolder::class]
}
