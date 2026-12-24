package com.pickledgames.stardewvalleyguide.ui.planner

import androidx.navigation.NavGraphBuilder
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.goals.goalPlannerDestinations
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Goal Planner's and the Crop Planner's routes (ASV-612; iOS the Farm hub's last two rows,
 * `AppShellCoordinator.swift:268-272` at `034ccf35`), registered once per tab by `farmDestinations`.
 *
 * The contract for the Crop Planner screens (ASV-616, ASV-617):
 *
 * - The patterns are [PlannerRoutes]'s, with no arguments. ASV-616 fills `SeasonPlanDestinations.kt` (the Crop Planner
 *   root and the Season Plan); ASV-617 fills `FarmLayoutDestinations.kt` (the Farm Layout). Neither edits this file,
 *   the other's file, `FarmNavGraph.kt` or the shell.
 * - A screen gets everything from `deps(tab)`, read inside its destination: `deps.push(PlannerRoutes.seasonPlan(tab))`
 *   and `deps.push(PlannerRoutes.layout(tab))` open the pages from the root; `deps.isPro` (the app's Pro flag as a
 *   `StateFlow`, so an owner never sees the lock first) and `deps.onShowPaywall` (the shell's one paywall opener) are
 *   what a locked screen's `StardewProGate` takes. The Crop Planner root is free (iOS); the two pages are locked.
 * - `deps.openItem` and `deps.onShowPaywall` hold the shell's navigator: a model kept in a `ViewModel` must call them
 *   through a holder set from composition and cleared on dispose (DECISIONS A22, as `GoalPlannerScreen`).
 */

/** The planners' routes, each built with the tab it is pushed on. */
object PlannerRoutes {
    /** The Goal Planner, on [tab]. */
    fun goalPlanner(tab: ShellTab): String = "${tab.route}/goalPlanner"

    /** The Crop Planner's root, on [tab]. */
    fun cropPlanner(tab: ShellTab): String = "${tab.route}/cropPlanner"

    /** The Season Plan, on [tab]. */
    fun seasonPlan(tab: ShellTab): String = "${cropPlanner(tab)}/seasonPlan"

    /** The Farm Layout, on [tab]. */
    fun layout(tab: ShellTab): String = "${cropPlanner(tab)}/layout"
}

/** The planners' four routes on [tab], each registered once. */
fun NavGraphBuilder.plannerDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    goalPlannerDestinations(tab, deps)
    seasonPlanDestinations(tab, deps)
    farmLayoutDestinations(tab, deps)
}
