package com.pickledgames.stardewvalleyguide.ui.planner

import androidx.navigation.NavGraphBuilder
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmPlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/**
 * The Crop Planner's root ([PlannerRoutes.cropPlanner]) and Season Plan ([PlannerRoutes.seasonPlan]) on [tab]: Coming
 * soon until ASV-616 puts its screens here, taking what they need from `deps(tab)` (the contract in
 * `PlannerRoutes.kt`).
 */
@Suppress("UNUSED_PARAMETER") // ASV-616's screens read `deps`.
fun NavGraphBuilder.seasonPlanDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    farmPlaceholder(PlannerRoutes.cropPlanner(tab), FarmHubRoute.CropPlanner)
    farmPlaceholder(PlannerRoutes.seasonPlan(tab), FarmHubRoute.CropPlanner)
}
