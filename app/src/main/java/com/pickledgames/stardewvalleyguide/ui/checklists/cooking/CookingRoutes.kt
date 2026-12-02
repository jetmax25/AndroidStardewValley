package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Cooking's routes (ASV-200; iOS `cookingDeps`, `domainDetail`'s cooking case). The Cooking screen
 * tickets edit only this file to put their screens on these routes: the hub row shows the Cooking
 * list (ASV-219); `dish/{id}` shows the dish detail (ASV-220).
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

/** Cooking's routes on the Checklists tab only: its hub row, the Cooking list (ASV-219). */
fun NavGraphBuilder.cookingTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(CookingRoutes.hub) { CookingScreen(deps(ShellTab.Checklists)) }
}

/**
 * Cooking's routes on every tab: `dish/{id}`, the dish detail ([CookingDetailScreen], ASV-220) for the item id `id`;
 * an id no dish has shows the Cooking list. Registered once per graph (Navigation keeps the last registration).
 */
fun NavGraphBuilder.cookingDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        CookingRoutes.dishPattern(tab),
        arguments = listOf(navArgument(CookingRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        CookingDetailScreen(itemId = entry.arguments?.getString(CookingRoutes.ID).orEmpty(), deps = deps(tab))
    }
}
