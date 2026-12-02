package com.pickledgames.stardewvalleyguide.ui.achievements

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
 * Achievements' routes (ASV-300; iOS the Checklists hub's "Achievements" row `AppShellCoordinator.swift:239`, its
 * builders `1028-1056`, `openSearchResult`'s achievement case `2217-2222`, and Equipment's "Reward for" link
 * `1003-1010`). The Achievements screen ticket (ASV-311) edits only this file to put its screens on these routes;
 * until then each shows Coming soon "Achievements".
 */

/** Achievements' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object AchievementsRoutes {
    const val ID: String = "id"

    /** The Achievements hub row's screen (the list), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Achievements.route

    /**
     * The page of the achievement [id] (an `Achievements.json` id: `greenhorn`), on [tab]. An id the table does not
     * hold shows the Achievements list there, as iOS falls back to `makeAchievementsScreen`.
     */
    fun achievement(tab: ShellTab, id: String): String = "${tab.route}/achievement/${Uri.encode(id)}"

    internal fun achievementPattern(tab: ShellTab): String = "${tab.route}/achievement/{$ID}"
}

/** Achievements' routes on the Checklists tab only: its hub row. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.achievementsTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(AchievementsRoutes.hub) { ComingSoonScreen(feature = ChecklistsHubRoute.Achievements.title) }
}

/** Achievements' routes on every tab: `achievement/{id}`, Coming soon "Achievements". Registered once per graph. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.achievementsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        AchievementsRoutes.achievementPattern(tab),
        arguments = listOf(navArgument(AchievementsRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = ChecklistsHubRoute.Achievements.title)
    }
}
