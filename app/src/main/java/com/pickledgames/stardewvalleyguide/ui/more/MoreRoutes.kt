package com.pickledgames.stardewvalleyguide.ui.more

import androidx.navigation.NavGraphBuilder
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreHubRoute
import com.pickledgames.stardewvalleyguide.ui.explore.explorePlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * More's route (ASV-500; iOS the Explore hub's "More" row, `makeMoreScreen`, `AppShellCoordinator.swift:1203-1218`).
 * Registered on every tab's graph by `exploreDestinations`. Coming soon until ASV-518 puts the More screen here.
 */

/** More's route, built with the tab it is pushed on. */
object MoreRoutes {
    /** The More screen, on [tab]. */
    fun more(tab: ShellTab): String = "${tab.route}/more"
}

/** `more` on [tab]. */
fun NavGraphBuilder.moreDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    explorePlaceholder(MoreRoutes.more(tab), ExploreHubRoute.More)
}
