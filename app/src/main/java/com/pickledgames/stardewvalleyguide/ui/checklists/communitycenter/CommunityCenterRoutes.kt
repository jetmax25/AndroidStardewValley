package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Community Center's routes (ASV-200; iOS `makeCommunityCenterScreen`, `communityCenterDeps`,
 * `makeBundleScreen`). The Community Center screen tickets edit only this file to put their screens
 * on these routes: the hub row shows the Community Center list (ASV-211); `bundle/{name}` the bundle screen
 * (ASV-212); `communityCenter/shopping` the shopping list (ASV-214), on every tab since ASV-443.
 */

/** The Community Center's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object CommunityCenterRoutes {
    const val NAME: String = "name"

    /** The Community Center hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.CommunityCenter.route

    /** The Community Center's shopping list, on the Checklists tab: `shopping(ShellTab.Checklists)`. */
    val shopping: String get() = "$hub/shopping"

    /**
     * The shopping list on [tab] (ASV-443, BACKLOG 11.1.3): the Community Center list a bundle page's unknown-name
     * fallback hosts on any tab pushes it there, as iOS pushes on the stack it was opened from
     * (`CommunityCenterListViewController.swift:154-158`, `openShoppingList`, on the navigation controller
     * `AppShellCoordinator.swift:2237-2244` built the fallback list on). On Checklists it is [shopping], the hub's own path.
     */
    fun shopping(tab: ShellTab): String = "${tab.route}/${ChecklistsHubRoute.CommunityCenter.slug}/shopping"

    /**
     * The shopping route [communityCenterDestinations] registers on [tab]: [shopping] on every tab but Checklists, and
     * null there, where [communityCenterTabDestinations] already registers it (decision A11: one registration per route
     * and graph).
     */
    internal fun perTabShopping(tab: ShellTab): String? = shopping(tab).takeIf { tab != ShellTab.Checklists }

    /** The bundle named [name] (`Bundles.json` `name`, as iOS opens it by name), on [tab]. */
    fun bundle(tab: ShellTab, name: String): String = "${tab.route}/bundle/${Uri.encode(name)}"

    internal fun bundlePattern(tab: ShellTab): String = "${tab.route}/bundle/{$NAME}"

    /**
     * The standard bundle record named [name] on [tab], whatever the farm's Remixed setting (ASV-265): where a search
     * result opens, as iOS `makeBundleDetail(name:)` reads the service's records only, "search lists standard bundles
     * alone" (`CommunityCenterFeature.swift:84-93`, SVG-206).
     */
    fun standardBundle(tab: ShellTab, name: String): String = "${tab.route}/bundle-record/${Uri.encode(name)}"

    internal fun standardBundlePattern(tab: ShellTab): String = "${tab.route}/bundle-record/{$NAME}"
}

/**
 * The Community Center's routes on the Checklists tab only: its hub row, the Community Center list (ASV-211), and the
 * shopping list ([ShoppingListScreen], ASV-214). Registered once, on the Checklists graph.
 */
fun NavGraphBuilder.communityCenterTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(CommunityCenterRoutes.hub) { CommunityCenterScreen(deps(ShellTab.Checklists), ShellTab.Checklists) }
    composable(CommunityCenterRoutes.shopping) { ShoppingListScreen(deps(ShellTab.Checklists)) }
}

/**
 * The Community Center's routes on every tab: `bundle/{name}`, the bundle screen ([BundleScreen]) on [tab] over the
 * farm's rooms, and `bundle-record/{name}` (ASV-265), the same screen over the standard records (a search result), or
 * the Community Center screen there for a name not in those rooms (iOS `AppShellCoordinator.swift:2236-2244`); and
 * (ASV-443) `communityCenter/shopping`, the shopping list that screen's shopping row pushes, on every tab but Checklists
 * ([CommunityCenterRoutes.perTabShopping]). Registered once per graph (decision A11: the last registration of a route
 * wins).
 */
fun NavGraphBuilder.communityCenterDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    CommunityCenterRoutes.perTabShopping(tab)?.let { route -> composable(route) { ShoppingListScreen(deps(tab)) } }
    composable(
        CommunityCenterRoutes.bundlePattern(tab),
        arguments = listOf(navArgument(CommunityCenterRoutes.NAME) { type = NavType.StringType }),
    ) { entry ->
        BundleScreen(deps(tab), tab, entry.arguments?.getString(CommunityCenterRoutes.NAME).orEmpty())
    }
    composable(
        CommunityCenterRoutes.standardBundlePattern(tab),
        arguments = listOf(navArgument(CommunityCenterRoutes.NAME) { type = NavType.StringType }),
    ) { entry ->
        BundleScreen(deps(tab), tab, entry.arguments?.getString(CommunityCenterRoutes.NAME).orEmpty(), standardSet = true)
    }
}
