package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Community Center's routes (ASV-200; iOS `makeCommunityCenterScreen`, `communityCenterDeps`,
 * `makeBundleScreen`). The Community Center screen tickets edit only this file to put their screens
 * on these routes: the hub row shows the Community Center list (ASV-211); `bundle/{name}` the bundle screen
 * (ASV-212); the shopping list shows Coming soon "Community Center" until ASV-214.
 */

/** The Community Center's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object CommunityCenterRoutes {
    const val NAME: String = "name"

    /** The Community Center hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.CommunityCenter.route

    /** The Community Center's shopping list, on the Checklists tab. */
    val shopping: String get() = "$hub/shopping"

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
 * shopping list (Coming soon until ASV-214).
 */
fun NavGraphBuilder.communityCenterTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(CommunityCenterRoutes.hub) { CommunityCenterScreen(deps(ShellTab.Checklists), ShellTab.Checklists) }
    composable(CommunityCenterRoutes.shopping) { ComingSoonScreen(feature = CommunityCenterStrings.TITLE) }
}

/**
 * The Community Center's routes on every tab: `bundle/{name}`, the bundle screen ([BundleScreen]) on [tab] over the
 * farm's rooms, and `bundle-record/{name}` (ASV-265), the same screen over the standard records (a search result), or
 * the Community Center screen there for a name not in those rooms (iOS `AppShellCoordinator.swift:2236-2244`).
 * Registered once per graph (decision A11: the last registration of a route wins).
 */
fun NavGraphBuilder.communityCenterDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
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
