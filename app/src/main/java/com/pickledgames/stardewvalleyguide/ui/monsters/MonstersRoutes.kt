package com.pickledgames.stardewvalleyguide.ui.monsters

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
 * Monsters' routes (ASV-300; iOS the Checklists hub's "Monsters" row `AppShellCoordinator.swift:230`, its builders
 * `546-569`, `openSearchResult`'s monster case `2155-2160`). The Monsters screen tickets (ASV-303, ASV-304) edit only
 * this file to put their screens on these routes; until then each shows Coming soon "Monsters".
 */

/** Monsters' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object MonstersRoutes {
    const val ID: String = "id"

    /** The Monsters hub row's screen (the root), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Monsters.route

    /** The Kill goals list (the Adventurer's Guild eradication goals), on the Checklists tab. */
    val goals: String get() = "${ChecklistsHubRoute.Monsters.route}/goals"

    /** The monster list, on the Checklists tab. */
    val list: String get() = "${ChecklistsHubRoute.Monsters.route}/list"

    /**
     * The page of the monster [id] (a `Monsters.json` id: `green-slime`), on [tab]. An id the table does not hold
     * shows the page's own empty state (the bar "Monsters" over the backdrop), never the root: iOS falls back to
     * `makeMonstersScreen`, but the root and its pages are Checklists-only routes (ASV-304).
     */
    fun monster(tab: ShellTab, id: String): String = "${tab.route}/monster/${Uri.encode(id)}"

    internal fun monsterPattern(tab: ShellTab): String = "${tab.route}/monster/{$ID}"
}

/** Monsters' routes on the Checklists tab only: its hub row, the Kill goals and the monster list. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.monstersTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(MonstersRoutes.hub) { ComingSoonScreen(feature = ChecklistsHubRoute.Monsters.title) }
    composable(MonstersRoutes.goals) { ComingSoonScreen(feature = ChecklistsHubRoute.Monsters.title) }
    composable(MonstersRoutes.list) { ComingSoonScreen(feature = ChecklistsHubRoute.Monsters.title) }
}

/** Monsters' routes on every tab: `monster/{id}`, Coming soon "Monsters". Registered once per graph. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.monstersDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        MonstersRoutes.monsterPattern(tab),
        arguments = listOf(navArgument(MonstersRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = ChecklistsHubRoute.Monsters.title)
    }
}
