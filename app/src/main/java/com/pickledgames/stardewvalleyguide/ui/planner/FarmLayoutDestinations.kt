package com.pickledgames.stardewvalleyguide.ui.planner

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/** The Farm Layout ([PlannerRoutes.layout]) on [tab], registered by `plannerDestinations`. */
fun NavGraphBuilder.farmLayoutDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    composable(PlannerRoutes.layout(tab)) { FarmLayoutScreen(deps(tab)) }
}
