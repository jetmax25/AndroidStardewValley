package com.pickledgames.stardewvalleyguide.ui.goals

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.planner.PlannerRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/** The Goal Planner ([PlannerRoutes.goalPlanner]) on [tab], registered by `plannerDestinations`. */
fun NavGraphBuilder.goalPlannerDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    composable(PlannerRoutes.goalPlanner(tab)) { GoalPlannerScreen(deps(tab)) }
}
