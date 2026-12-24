package com.pickledgames.stardewvalleyguide.ui.planner

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/**
 * The Crop Planner's root ([PlannerRoutes.cropPlanner]) and Season Plan ([PlannerRoutes.seasonPlan]) on [tab]
 * (ASV-616).
 */
fun NavGraphBuilder.seasonPlanDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    composable(PlannerRoutes.cropPlanner(tab)) {
        val dependencies = deps(tab)
        CropPlannerScreen(
            onSeasonPlan = { dependencies.push(PlannerRoutes.seasonPlan(tab)) },
            onLayout = { dependencies.push(PlannerRoutes.layout(tab)) },
        )
    }
    composable(PlannerRoutes.seasonPlan(tab)) { SeasonPlanScreen(deps(tab)) }
}
