package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreHubRoute
import com.pickledgames.stardewvalleyguide.ui.explore.explorePlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Cave Guide's routes (ASV-500; iOS the Explore hub's "Cave Guide" row, `makeCaveGuideScreen`,
 * `AppShellCoordinator.swift:474-477`, and the monster page's floor push, `:559-569`). Registered on every tab's graph
 * by `exploreDestinations`, so the monster page pushes a floor on its own tab (S7b-ASV-570). Coming soon until
 * S7b-ASV-569 (the root) and S7b-ASV-570 (the floor) put the screens here.
 */

/** The Cave Guide's routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object CaveGuideRoutes {
    const val AREA: String = "area"
    const val FLOOR: String = "floor"

    /** The Cave Guide's root, on [tab]. */
    fun caveGuide(tab: ShellTab): String = "${tab.route}/caveGuide"

    /** Floor [floor] of [area] (`mines`, iOS `makeFloor(area:floor:)`), on [tab]. */
    fun floor(tab: ShellTab, area: String, floor: Int): String = "${caveGuide(tab)}/floor/${Uri.encode(area)}/$floor"

    internal fun floorPattern(tab: ShellTab): String = "${caveGuide(tab)}/floor/{$AREA}/{$FLOOR}"
}

/** `caveGuide` and `caveGuide/floor/{area}/{floor}` on [tab]. */
fun NavGraphBuilder.caveGuideDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    explorePlaceholder(CaveGuideRoutes.caveGuide(tab), ExploreHubRoute.CaveGuide)
    explorePlaceholder(
        CaveGuideRoutes.floorPattern(tab),
        ExploreHubRoute.CaveGuide,
        listOf(
            navArgument(CaveGuideRoutes.AREA) { type = NavType.StringType },
            navArgument(CaveGuideRoutes.FLOOR) { type = NavType.IntType },
        ),
    )
}
