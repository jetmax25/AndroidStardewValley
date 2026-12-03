package com.pickledgames.stardewvalleyguide.ui.notes

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmPlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Notes & To-dos' routes (ASV-400; iOS the Farm hub's "Notes & To-dos" row and Today's `openTodo`,
 * `AppShellCoordinator.swift:664-667`, `pushTodoEditor` 1383). Registered on every tab's graph by `farmDestinations`.
 * Coming soon until ASV-428 puts the screens here.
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
}

/** `notes`, `notes/notes`, `todo/{id}` and `note/{id}` on [tab]. */
fun NavGraphBuilder.notesDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    val id = listOf(navArgument(NotesRoutes.ID) { type = NavType.StringType })
    farmPlaceholder(NotesRoutes.notes(tab), FarmHubRoute.NotesAndTodos)
    farmPlaceholder(NotesRoutes.notesList(tab), FarmHubRoute.NotesAndTodos)
    farmPlaceholder(NotesRoutes.todoPattern(tab), FarmHubRoute.NotesAndTodos, id)
    farmPlaceholder(NotesRoutes.notePattern(tab), FarmHubRoute.NotesAndTodos, id)
}
