package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Museum's routes (ASV-200; iOS `museumDeps`, `makeMuseumRecordScreen`, `domainDetail`'s museum
 * case). The Museum screen tickets edit only this file to put their screens on these routes; until
 * then each shows Coming soon "Museum".
 */

/** The Museum's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object MuseumRoutes {
    const val ID: String = "id"

    /** The Museum hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Museum.route

    /**
     * The museum detail for [id], on [tab]: a `Museum.json` row id (`lostbook:1`, from a search result) or an
     * item id (`(O)96`, from the item screen's "Museum details", resolved to the first row whose name maps to it,
     * iOS `AppShellCoordinator.swift:2397`). The two forms never collide.
     */
    fun museum(tab: ShellTab, id: String): String = "${tab.route}/museum/${Uri.encode(id)}"

    internal fun museumPattern(tab: ShellTab): String = "${tab.route}/museum/{$ID}"
}

/** The words this feature's placeholders say. English only until the languages ticket (S9, decision D9). */
object MuseumStrings {
    const val TITLE: String = "Museum"
}

/** The Museum's routes on the Checklists tab only: its hub row. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.museumTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(MuseumRoutes.hub) { ComingSoonScreen(feature = MuseumStrings.TITLE) }
}

/** The Museum's routes on every tab: `museum/{id}`, Coming soon "Museum". */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.museumDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        MuseumRoutes.museumPattern(tab),
        arguments = listOf(navArgument(MuseumRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = MuseumStrings.TITLE)
    }
}
