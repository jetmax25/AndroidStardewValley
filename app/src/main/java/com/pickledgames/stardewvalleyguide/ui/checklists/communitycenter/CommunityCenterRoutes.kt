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
 * on these routes; until then each shows Coming soon "Community Center".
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
}

/** The words this feature's placeholders say. English only until the languages ticket (S9, decision D9). */
object CommunityCenterStrings {
    const val TITLE: String = "Community Center"
}

/** The Community Center's routes on the Checklists tab only: its hub row and the shopping list. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.communityCenterTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(CommunityCenterRoutes.hub) { ComingSoonScreen(feature = CommunityCenterStrings.TITLE) }
    composable(CommunityCenterRoutes.shopping) { ComingSoonScreen(feature = CommunityCenterStrings.TITLE) }
}

/** The Community Center's routes on every tab: `bundle/{name}`, Coming soon naming the bundle. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.communityCenterDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        CommunityCenterRoutes.bundlePattern(tab),
        arguments = listOf(navArgument(CommunityCenterRoutes.NAME) { type = NavType.StringType }),
    ) { entry ->
        ComingSoonScreen(
            feature = CommunityCenterStrings.TITLE,
            farmName = entry.arguments?.getString(CommunityCenterRoutes.NAME),
        )
    }
}
