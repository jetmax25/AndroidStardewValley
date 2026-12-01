package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Fishing's routes (ASV-200; iOS `fishingDeps`, `domainDetail`'s fishing case). The Fishing screen
 * tickets edit only this file to put their screens on these routes: the hub row, and `fishing` on
 * every other tab, show the Fishing list (ASV-217); `fish/{id}` shows the fish detail (ASV-218).
 */

/** Fishing's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object FishingRoutes {
    const val ID: String = "id"

    /** The Fishing hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Fishing.route

    /**
     * The Fishing list on [tab] (`tab/<key>/fishing`), as a link from that tab pushes it (iOS pushes Fishing on the
     * opener's stack, as Today's Fishing link does). On the Checklists tab it is the hub row's own route, [hub].
     */
    fun list(tab: ShellTab): String = "${tab.route}/${ChecklistsHubRoute.Fishing.slug}"

    /** The fish detail for [id] (a `Fish.json` id, which equals its item id: `(O)128`), on [tab]. */
    fun fish(tab: ShellTab, id: String): String = "${tab.route}/fish/${Uri.encode(id)}"

    internal fun fishPattern(tab: ShellTab): String = "${tab.route}/fish/{$ID}"

    /**
     * The list route [fishingDestinations] registers on [tab]: [list] on every tab but Checklists, and null there,
     * where the hub row ([fishingTabDestinations]) already registers that same route. Navigation 2.10.2 silently keeps
     * the last of two registrations of one route, so each route is registered once per graph.
     */
    internal fun perTabList(tab: ShellTab): String? = list(tab).takeIf { tab != ShellTab.Checklists }
}

/** Fishing's routes on the Checklists tab only: its hub row, the Fishing list (ASV-217). */
fun NavGraphBuilder.fishingTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(FishingRoutes.hub) { FishingScreen(deps(ShellTab.Checklists), ShellTab.Checklists) }
}

/**
 * Fishing's routes on every tab: `fishing`, the Fishing list (ASV-217), on every tab but Checklists
 * ([FishingRoutes.perTabList]), and `fish/{id}`, the fish detail (ASV-218), registered once per tab; an id `Fish.json`
 * does not have shows the Fishing list there.
 */
fun NavGraphBuilder.fishingDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    FishingRoutes.perTabList(tab)?.let { route -> composable(route) { FishingScreen(deps(tab), tab) } }
    composable(
        FishingRoutes.fishPattern(tab),
        arguments = listOf(navArgument(FishingRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        FishDetailScreen(deps(tab), tab, entry.arguments?.getString(FishingRoutes.ID).orEmpty())
    }
}
