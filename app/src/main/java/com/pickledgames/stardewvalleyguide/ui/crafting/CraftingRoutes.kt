package com.pickledgames.stardewvalleyguide.ui.crafting

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * Crafting's routes (ASV-240; iOS `makeCraftingScreen`, `craftingDeps` `AppShellCoordinator.swift:1066-1080`,
 * `openSearchResult`'s crafting case). The Crafting screen tickets edit only this file to put their screens on
 * these routes; until then each shows Coming soon "Crafting".
 */

/** Crafting's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object CraftingRoutes {
    const val ID: String = "id"

    /** The Crafting hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Crafting.route

    /** The materials list (the recipes' summed ingredients), on the Checklists tab. */
    val materials: String get() = "${ChecklistsHubRoute.Crafting.route}/materials"

    /** The recipe detail for [id] (a `CraftingRecipes.json` id: `(BC)10`), on [tab]. */
    fun recipe(tab: ShellTab, id: String): String = "${tab.route}/crafting/${Uri.encode(id)}"

    /** A friendship unlock's villager, on the same tab (iOS `showVillager`, `AppShellCoordinator.swift:1075-1078`). */
    fun villager(tab: ShellTab, name: String): String = ShellRoutes.villager(tab, name)

    internal fun recipePattern(tab: ShellTab): String = "${tab.route}/crafting/{$ID}"
}

/** The words this feature's placeholders say. English only until the languages ticket (S9, decision D9). */
object CraftingStrings {
    const val TITLE: String = "Crafting"
}

/** Crafting's routes on the Checklists tab only: its hub row and the materials list. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.craftingTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(CraftingRoutes.hub) { ComingSoonScreen(feature = CraftingStrings.TITLE) }
    composable(CraftingRoutes.materials) { ComingSoonScreen(feature = CraftingStrings.TITLE) }
}

/** Crafting's routes on every tab: `crafting/{id}`, Coming soon "Crafting". */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.craftingDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        CraftingRoutes.recipePattern(tab),
        arguments = listOf(navArgument(CraftingRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = CraftingStrings.TITLE)
    }
}
