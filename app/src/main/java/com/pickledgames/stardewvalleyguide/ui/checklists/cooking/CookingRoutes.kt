package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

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
 * Cooking's routes (ASV-200; iOS `cookingDeps`, `domainDetail`'s cooking case). The Cooking screen
 * tickets edit only this file to put their screens on these routes; until then each shows Coming
 * soon "Cooking".
 */

/** Cooking's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object CookingRoutes {
    const val ID: String = "id"

    /** The Cooking hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Cooking.route

    /** The dish detail for [id] (a `Recipes.json` id, which equals its item id: `(O)194`), on [tab]. */
    fun dish(tab: ShellTab, id: String): String = "${tab.route}/dish/${Uri.encode(id)}"

    internal fun dishPattern(tab: ShellTab): String = "${tab.route}/dish/{$ID}"
}

/** The words this feature's placeholders say. English only until the languages ticket (S9, decision D9). */
object CookingStrings {
    const val TITLE: String = "Cooking"
}

/** Cooking's routes on the Checklists tab only: its hub row. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.cookingTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(CookingRoutes.hub) { ComingSoonScreen(feature = CookingStrings.TITLE) }
}

/** Cooking's routes on every tab: `dish/{id}`, Coming soon "Cooking". */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.cookingDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        CookingRoutes.dishPattern(tab),
        arguments = listOf(navArgument(CookingRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = CookingStrings.TITLE)
    }
}
