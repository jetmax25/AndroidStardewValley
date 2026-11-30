package com.pickledgames.stardewvalleyguide.ui.quests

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
 * Quests' and special orders' routes (ASV-240; iOS `makeQuestsScreen`, `openSearchResult`'s quest case
 * `AppShellCoordinator.swift:2192-2197`). The Quests screen tickets edit only this file to put their screens on
 * these routes; until then each shows Coming soon "Quests".
 */

/** Quests' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object QuestsRoutes {
    const val ID: String = "id"
    const val BOARD: String = "board"

    /** The Quests hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Quests.route

    /** A special orders board's list ([board]: `town` or `qi`), on the Checklists tab. */
    fun orders(board: String): String = "${ChecklistsHubRoute.Quests.route}/orders/${Uri.encode(board)}"

    /** The page of the quest or special order [id] (`a-dark-reagent`), on [tab]. */
    fun quest(tab: ShellTab, id: String): String = "${tab.route}/quest/${Uri.encode(id)}"

    internal val ordersPattern: String get() = "${ChecklistsHubRoute.Quests.route}/orders/{$BOARD}"
    internal fun questPattern(tab: ShellTab): String = "${tab.route}/quest/{$ID}"
}

/** The words this feature's placeholders say. English only until the languages ticket (S9, decision D9). */
object QuestsStrings {
    const val TITLE: String = "Quests"
}

/** Quests' routes on the Checklists tab only: its hub row and a board's special orders. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.questsTabDestinations(deps: ChecklistsDependenciesProvider) {
    composable(QuestsRoutes.hub) { ComingSoonScreen(feature = QuestsStrings.TITLE) }
    composable(
        QuestsRoutes.ordersPattern,
        arguments = listOf(navArgument(QuestsRoutes.BOARD) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = QuestsStrings.TITLE)
    }
}

/** Quests' routes on every tab: `quest/{id}`, Coming soon "Quests". */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.questsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        QuestsRoutes.questPattern(tab),
        arguments = listOf(navArgument(QuestsRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = QuestsStrings.TITLE)
    }
}
