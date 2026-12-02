package com.pickledgames.stardewvalleyguide.ui.skills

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
 * Skills' routes (ASV-300; iOS the Checklists hub's "Skills" row `AppShellCoordinator.swift:237`, its builders
 * `917-938`, `openSearchResult`'s skill case `2204-2210`). The Skills screen tickets (ASV-307, ASV-308) edit only this
 * file to put their screens on these routes; until then each shows Coming soon "Skills".
 */

/** Skills' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object SkillsRoutes {
    const val ID: String = "id"

    /** The Skills hub row's screen (the root), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Skills.route

    /** The Mastery list, on the Checklists tab. */
    val mastery: String get() = "${ChecklistsHubRoute.Skills.route}/mastery"

    /**
     * The page of the skill [id], on [tab]: a skill id (`farming`) or a search result's profession, `profession.<id>`
     * (`profession.tiller`), which the page resolves to its skill (iOS opens the profession's skill page,
     * `AppShellCoordinator.swift:2204-2210`). An id the tables do not hold shows the page's own empty state,
     * never the root: iOS falls back to `makeSkillsScreen`, but the root is a Checklists-only route.
     */
    fun skill(tab: ShellTab, id: String): String = "${tab.route}/skill/${Uri.encode(id)}"

    internal fun skillPattern(tab: ShellTab): String = "${tab.route}/skill/{$ID}"
}

/** Skills' routes on the Checklists tab only: its hub row and the Mastery list. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.skillsTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(SkillsRoutes.hub) { ComingSoonScreen(feature = ChecklistsHubRoute.Skills.title) }
    composable(SkillsRoutes.mastery) { ComingSoonScreen(feature = ChecklistsHubRoute.Skills.title) }
}

/** Skills' routes on every tab: `skill/{id}`, Coming soon "Skills". Registered once per graph. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.skillsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        SkillsRoutes.skillPattern(tab),
        arguments = listOf(navArgument(SkillsRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = ChecklistsHubRoute.Skills.title)
    }
}
