package com.pickledgames.stardewvalleyguide.ui.planner

import androidx.navigation.NavGraphBuilder
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmPlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/**
 * The Farm Layout ([PlannerRoutes.layout]) on [tab]: Coming soon until ASV-617 puts its screen here, taking what it
 * needs from `deps(tab)` (the contract in `PlannerRoutes.kt`).
 */
@Suppress("UNUSED_PARAMETER") // ASV-617's screen reads `deps`.
fun NavGraphBuilder.farmLayoutDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    farmPlaceholder(PlannerRoutes.layout(tab), FarmHubRoute.CropPlanner)
}
