package com.pickledgames.stardewvalleyguide.ui.shops

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreHubRoute
import com.pickledgames.stardewvalleyguide.ui.explore.explorePlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Shops' routes (ASV-500; iOS the Explore hub's "Shops" row, `makeShopsScreen`, `AppShellCoordinator.swift:881-883`,
 * and a shop search result, `:2211-2215`). Registered on every tab's graph by `exploreDestinations`, so search pushes a
 * shop on the searched tab. Coming soon until ASV-513 (the Shops list) and ASV-514 (a shop's page) put the screens
 * here.
 */

/** Shops' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object ShopsRoutes {
    const val ID: String = "id"

    /** The Shops list, on [tab]. */
    fun shops(tab: ShellTab): String = "${tab.route}/shops"

    /** The shop [id] (`Shops.json`, a search result's id without `shop:`), its stock, on [tab]. */
    fun shop(tab: ShellTab, id: String): String = "${tab.route}/shop/${Uri.encode(id)}"

    internal fun shopPattern(tab: ShellTab): String = "${tab.route}/shop/{$ID}"
}

/** `shops` and `shop/{id}` on [tab]. */
fun NavGraphBuilder.shopsDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    explorePlaceholder(ShopsRoutes.shops(tab), ExploreHubRoute.Shops)
    explorePlaceholder(
        ShopsRoutes.shopPattern(tab),
        ExploreHubRoute.Shops,
        listOf(navArgument(ShopsRoutes.ID) { type = NavType.StringType }),
    )
}
