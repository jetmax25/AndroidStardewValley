package com.pickledgames.stardewvalleyguide.ui.secretnotes

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Secret Notes' routes (ASV-240; iOS `makeSecretNotesScreen`, `secretNotesDeps` `AppShellCoordinator.swift:854-875`,
 * `openSearchResult`'s secret note case). The Secret Notes screen tickets edit only this file to put their screens
 * on these routes; until then each shows Coming soon "Secret Notes".
 */

/** Secret Notes' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object SecretNotesRoutes {
    const val ID: String = "id"

    /** The Secret Notes hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.SecretNotes.route

    /** The page of the note [id] (`note-1`), on [tab]. */
    fun note(tab: ShellTab, id: String): String = "${tab.route}/secretNote/${Uri.encode(id)}"

    /** The lost books row's Museum screen (iOS `openMuseum`, `AppShellCoordinator.swift:867-870`), on the Checklists tab. */
    val museum: String get() = MuseumRoutes.hub

    internal fun notePattern(tab: ShellTab): String = "${tab.route}/secretNote/{$ID}"
}

/** The words this feature's placeholders say. English only until the languages ticket (S9, decision D9). */
object SecretNotesStrings {
    const val TITLE: String = "Secret Notes"
}

/** Secret Notes' routes on the Checklists tab only: its hub row. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.secretNotesTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(SecretNotesRoutes.hub) { ComingSoonScreen(feature = SecretNotesStrings.TITLE) }
}

/** Secret Notes' routes on every tab: `secretNote/{id}`, Coming soon "Secret Notes". */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.secretNotesDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        SecretNotesRoutes.notePattern(tab),
        arguments = listOf(navArgument(SecretNotesRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = SecretNotesStrings.TITLE)
    }
}
