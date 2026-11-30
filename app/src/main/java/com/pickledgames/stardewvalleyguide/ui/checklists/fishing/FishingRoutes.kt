package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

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
 * Fishing's routes (ASV-200; iOS `fishingDeps`, `domainDetail`'s fishing case). The Fishing screen
 * tickets edit only this file to put their screens on these routes; until then each shows Coming
 * soon "Fishing".
 */

/** Fishing's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object FishingRoutes {
    const val ID: String = "id"

    /** The Fishing hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Fishing.route

    /** The fish detail for [id] (a `Fish.json` id, which equals its item id: `(O)128`), on [tab]. */
    fun fish(tab: ShellTab, id: String): String = "${tab.route}/fish/${Uri.encode(id)}"

    internal fun fishPattern(tab: ShellTab): String = "${tab.route}/fish/{$ID}"
}

/** The words this feature's placeholders say. English only until the languages ticket (S9, decision D9). */
object FishingStrings {
    const val TITLE: String = "Fishing"
}

/** Fishing's routes on the Checklists tab only: its hub row. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.fishingTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(FishingRoutes.hub) { ComingSoonScreen(feature = FishingStrings.TITLE) }
}

/** Fishing's routes on every tab: `fish/{id}`, Coming soon "Fishing". */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.fishingDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        FishingRoutes.fishPattern(tab),
        arguments = listOf(navArgument(FishingRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = FishingStrings.TITLE)
    }
}
