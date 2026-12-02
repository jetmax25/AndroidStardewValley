package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Museum's routes (ASV-200; iOS `museumDeps`, `makeMuseumRecordScreen`, `domainDetail`'s museum
 * case). The Museum screen tickets edit only this file to put their screens on these routes: the hub
 * row shows the Museum list (ASV-215); `museum/{id}` shows the museum detail (ASV-216), or the Museum list for an id
 * with no row.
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

/** The Museum's routes on the Checklists tab only: its hub row, the Museum list (ASV-215). */
fun NavGraphBuilder.museumTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(MuseumRoutes.hub) { MuseumScreen(deps(ShellTab.Checklists), ShellTab.Checklists) }
}

/**
 * The Museum's routes on every tab: `museum/{id}`, the museum detail ([MuseumDetailScreen]) for a row id or an item
 * id, the Museum list on [tab] for an id with no row. Registered once per graph (decision A11: the last registration
 * of a route wins).
 */
fun NavGraphBuilder.museumDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        MuseumRoutes.museumPattern(tab),
        arguments = listOf(navArgument(MuseumRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        MuseumDetailScreen(deps(tab), tab, entry.arguments?.getString(MuseumRoutes.ID).orEmpty())
    }
}
