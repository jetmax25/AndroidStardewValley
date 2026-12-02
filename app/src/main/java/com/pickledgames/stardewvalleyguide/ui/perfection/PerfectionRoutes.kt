package com.pickledgames.stardewvalleyguide.ui.perfection

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen

/*
 * Perfection's routes (ASV-300; iOS the Checklists hub's "Perfection" row `AppShellCoordinator.swift:235`, its builder
 * `1127` and routes `1174-1193`). The Perfection screen tickets (ASV-320, ASV-321) edit only this file: ASV-320 wraps
 * these routes in the group's nested graph. Until then each shows Coming soon "Perfection". Perfection has no
 * every-tab page.
 */

/** Perfection's routes, all on the Checklists tab. */
object PerfectionRoutes {
    /** The Perfection hub row's screen (the calculator), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Perfection.route

    /** The Stardrops list, on the Checklists tab. */
    val stardrops: String get() = "${ChecklistsHubRoute.Perfection.route}/stardrops"

    /** The Shipping list, on the Checklists tab. */
    val shipping: String get() = "${ChecklistsHubRoute.Perfection.route}/shipping"
}

/** Perfection's routes on the Checklists tab only: its hub row, the Stardrops and the Shipping lists. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.perfectionTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(PerfectionRoutes.hub) { ComingSoonScreen(feature = ChecklistsHubRoute.Perfection.title) }
    composable(PerfectionRoutes.stardrops) { ComingSoonScreen(feature = ChecklistsHubRoute.Perfection.title) }
    composable(PerfectionRoutes.shipping) { ComingSoonScreen(feature = ChecklistsHubRoute.Perfection.title) }
}
