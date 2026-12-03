package com.pickledgames.stardewvalleyguide.ui.buildings

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmPlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Buildings' routes (ASV-400; iOS the Farm hub's "Buildings" row and `openSearchResult`'s `.upgrade`,
 * `AppShellCoordinator.swift:2186-2191`: the upgrade, or the Buildings root when the id is gone). Registered on every
 * tab's graph by `farmDestinations`. Coming soon until sprint 6b's Buildings screens.
 */

/** Buildings' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object BuildingsRoutes {
    const val ROW_ID: String = "rowId"

    /** The Buildings root, on [tab]. */
    fun buildings(tab: ShellTab): String = "${tab.route}/buildings"

    /** The upgrade planner, on [tab]. */
    fun planner(tab: ShellTab): String = "${buildings(tab)}/planner"

    /**
     * The upgrade row [rowId] (`<kind>:<id>`, `building:coop`: a search result's id without `upgrade:`), on [tab].
     */
    fun upgrade(tab: ShellTab, rowId: String): String = "${tab.route}/upgrade/${Uri.encode(rowId)}"

    internal fun upgradePattern(tab: ShellTab): String = "${tab.route}/upgrade/{$ROW_ID}"
}

/** `buildings`, `buildings/planner` and `upgrade/{rowId}` on [tab]. */
fun NavGraphBuilder.buildingsDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    farmPlaceholder(BuildingsRoutes.buildings(tab), FarmHubRoute.Buildings)
    farmPlaceholder(BuildingsRoutes.planner(tab), FarmHubRoute.Buildings)
    farmPlaceholder(
        BuildingsRoutes.upgradePattern(tab),
        FarmHubRoute.Buildings,
        listOf(navArgument(BuildingsRoutes.ROW_ID) { type = NavType.StringType }),
    )
}
