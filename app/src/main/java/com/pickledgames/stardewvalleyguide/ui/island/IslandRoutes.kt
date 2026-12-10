package com.pickledgames.stardewvalleyguide.ui.island

import androidx.navigation.NavGraphBuilder
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreHubRoute
import com.pickledgames.stardewvalleyguide.ui.explore.explorePlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Ginger Island's route (ASV-500; iOS the Explore hub's "Ginger Island" row, `makeGingerIslandScreen`,
 * `AppShellCoordinator.swift:519-522`). Registered on every tab's graph by `exploreDestinations`, so Perfection's
 * Golden Walnuts row pushes it on the Checklists tab (S7b-ASV-589). Coming soon until S7b-ASV-586 puts the walnut
 * tracker here.
 */

/** Ginger Island's route, built with the tab it is pushed on. */
object IslandRoutes {
    /** The walnut tracker, on [tab]. */
    fun island(tab: ShellTab): String = "${tab.route}/island"
}

/** `island` on [tab]. */
fun NavGraphBuilder.islandDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    explorePlaceholder(IslandRoutes.island(tab), ExploreHubRoute.GingerIsland)
}
