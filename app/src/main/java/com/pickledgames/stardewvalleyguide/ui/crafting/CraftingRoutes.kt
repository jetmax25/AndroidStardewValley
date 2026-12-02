package com.pickledgames.stardewvalleyguide.ui.crafting

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Crafting's routes (ASV-240; iOS `makeCraftingScreen`, `craftingDeps` `AppShellCoordinator.swift:1066-1080`,
 * `openSearchResult`'s crafting case). The Crafting screen tickets edit only this file to put their screens on
 * these routes: the hub row shows the recipe list (ASV-246); `crafting/materials` shows the "Ingredients I have"
 * picker and `crafting/{id}` the recipe's page (ASV-247).
 */

/** Crafting's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object CraftingRoutes {
    const val ID: String = "id"

    /** The Crafting hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Crafting.route

    /** The "Ingredients I have" picker (the ingredients the farm has chosen), on the Checklists tab. */
    val materials: String get() = materials(ShellTab.Checklists)

    /**
     * The "Ingredients I have" picker on [tab] (ASV-330): the recipe list pushes it on its own tab, as iOS pushes on the
     * opener's stack (`craftingDeps`), and that list shows on any tab as an unknown recipe id's fallback.
     */
    fun materials(tab: ShellTab): String = "${tab.route}/${ChecklistsHubRoute.Crafting.slug}/materials"

    /** The recipe detail for [id] (a `CraftingRecipes.json` id: `(BC)10`), on [tab]. */
    fun recipe(tab: ShellTab, id: String): String = "${tab.route}/crafting/${Uri.encode(id)}"

    /** A friendship unlock's villager, on the same tab (iOS `showVillager`, `AppShellCoordinator.swift:1075-1078`). */
    fun villager(tab: ShellTab, name: String): String = ShellRoutes.villager(tab, name)

    internal fun recipePattern(tab: ShellTab): String = "${tab.route}/crafting/{$ID}"

    /**
     * The picker route [craftingDestinations] registers on [tab]: [materials] on every tab but Checklists, and null
     * there, where [craftingTabDestinations] already registers it (decision A11: one registration per route and graph).
     */
    internal fun perTabMaterials(tab: ShellTab): String? = materials(tab).takeIf { tab != ShellTab.Checklists }
}

/**
 * Crafting's routes on the Checklists tab only: its hub row (the recipe list, ASV-246) and the "Ingredients I have"
 * picker (ASV-247). The literal `crafting/materials` also fits `crafting/{id}`; Navigation matches an exact route
 * before a pattern, so it opens the picker, never a recipe with id `materials`.
 */
fun NavGraphBuilder.craftingTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(CraftingRoutes.hub) { CraftingListScreen(deps(ShellTab.Checklists), ShellTab.Checklists) }
    composable(CraftingRoutes.materials) { MaterialsPickerScreen(deps(ShellTab.Checklists)) }
}

/**
 * Crafting's routes on every tab: `crafting/{id}`, the recipe's page ([CraftingDetailScreen], ASV-247); an id the
 * table does not hold shows the recipe list on that tab. ASV-330: that list's "Ingredients I have" row pushes
 * `crafting/materials` on the same tab, registered here on every tab but Checklists ([CraftingRoutes.perTabMaterials]);
 * as on Checklists, the literal route wins over `crafting/{id}`. Each registered once per graph.
 */
fun NavGraphBuilder.craftingDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    CraftingRoutes.perTabMaterials(tab)?.let { route -> composable(route) { MaterialsPickerScreen(deps(tab)) } }
    composable(
        CraftingRoutes.recipePattern(tab),
        arguments = listOf(navArgument(CraftingRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        CraftingDetailScreen(recipeId = entry.arguments?.getString(CraftingRoutes.ID).orEmpty(), tab = tab, deps = deps(tab))
    }
}
