package com.pickledgames.stardewvalleyguide.ui.farm

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The farms' routes (ASV-400; iOS the Farm hub's "Farm Settings" and "Farms" rows, `AppShellCoordinator.swift:243-252`).
 * Registered on every tab's graph by [farmDestinations]. Coming soon until ASV-402 (Farms and the editor) and ASV-403
 * (Farm Settings) put their screens here.
 */

/** The farms' routes, each built with the tab it is pushed on. */
object FarmRoutes {
    const val FARM_ID: String = "farmId"

    /** The editor's `{farmId}` for a new farm. Part of a route: never change it. */
    const val NEW_FARM_ID: Long = -1L

    /** The Farms list, on [tab]. */
    fun farms(tab: ShellTab): String = "${tab.route}/farms"

    /** The farm editor for [farmId] on [tab]; null (or [NEW_FARM_ID]) adds a farm. */
    fun editFarm(tab: ShellTab, farmId: Long? = null): String = "${farms(tab)}/edit/${farmId ?: NEW_FARM_ID}"

    /** Farm Settings, on [tab]. */
    fun farmSettings(tab: ShellTab): String = "${tab.route}/farmSettings"

    internal fun editFarmPattern(tab: ShellTab): String = "${farms(tab)}/edit/{$FARM_ID}"
}

/** `farms`, `farms/edit/{farmId}` and `farmSettings` on [tab]. */
fun NavGraphBuilder.farmRoutesDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    farmPlaceholder(FarmRoutes.farms(tab), FarmHubRoute.Farms)
    farmPlaceholder(
        FarmRoutes.editFarmPattern(tab),
        FarmHubRoute.Farms,
        listOf(navArgument(FarmRoutes.FARM_ID) { type = NavType.LongType }),
    )
    farmPlaceholder(FarmRoutes.farmSettings(tab), FarmHubRoute.FarmSettings)
}
