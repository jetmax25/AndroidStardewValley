package com.pickledgames.stardewvalleyguide.ui.quests

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.quests.QuestsSource
import com.pickledgames.stardewvalleyguide.quests.SpecialOrderBoard
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Quests' and special orders' routes (ASV-240; iOS `makeQuestsScreen`, `openSearchResult`'s quest case
 * `AppShellCoordinator.swift:2192-2197`). The Quests screen tickets edit only this file to put their screens on
 * these routes: the hub row and a board's list show their lists (ASV-252); `quest/{id}` shows Coming soon "Quests"
 * until ASV-253.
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

    /** The nested graph holding the hub's screen and the boards' lists ([questsTabDestinations]). */
    internal val group: String get() = "${ChecklistsHubRoute.Quests.route}/group"

    internal val ordersPattern: String get() = "${ChecklistsHubRoute.Quests.route}/orders/{$BOARD}"
    internal fun questPattern(tab: ShellTab): String = "${tab.route}/quest/{$ID}"
}

/** The words this feature's screens say. English only until the languages ticket (S9, decision D9). */
object QuestsScreenStrings {
    /** The hub row's screen and its bar title (iOS `QuestsFeatureFactory.title`). */
    const val TITLE: String = "Quests"
}

/**
 * Quests' routes on the Checklists tab only: its hub row (the story list, [QuestsListScreen]) and a board's special
 * orders ([SpecialOrdersListScreen]), in one nested graph [QuestsRoutes.group]. That graph's back-stack entry holds
 * the group's one [QuestsSource] ([rememberQuestsSource]); it leaves the back stack, and the source's scope is
 * cancelled, when the group's last screen is popped. An unknown board shows Coming soon "Quests".
 */
fun NavGraphBuilder.questsTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = QuestsRoutes.group, startDestination = QuestsRoutes.hub) {
        composable(QuestsRoutes.hub) { QuestsListScreen(deps(ShellTab.Checklists), ShellTab.Checklists) }
        composable(
            QuestsRoutes.ordersPattern,
            arguments = listOf(navArgument(QuestsRoutes.BOARD) { type = NavType.StringType }),
        ) { entry ->
            val board = entry.arguments?.getString(QuestsRoutes.BOARD)?.let(SpecialOrderBoard::fromRaw)
            if (board == null) {
                ComingSoonScreen(feature = QuestsScreenStrings.TITLE)
            } else {
                SpecialOrdersListScreen(deps(ShellTab.Checklists), ShellTab.Checklists, board)
            }
        }
    }
}

/** Quests' routes on every tab: `quest/{id}`, Coming soon "Quests" until ASV-253. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.questsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        QuestsRoutes.questPattern(tab),
        arguments = listOf(navArgument(QuestsRoutes.ID) { type = NavType.StringType }),
    ) {
        ComingSoonScreen(feature = QuestsScreenStrings.TITLE)
    }
}

/**
 * Where a quests screen group keeps its one [QuestsSource]: a [ViewModel] whose [viewModelScope] is the source's
 * scope, so the source's shared progress stops when the holder is cleared.
 */
internal class QuestsSourceHolder(guideData: GuideData, store: FarmStore) : ViewModel() {
    /** Null until the tables and the item graph are read. */
    val source: StateFlow<QuestsSource?> =
        flow { emit(QuestsSource.load(guideData, store, viewModelScope)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/**
 * The quests screen group's one shared [QuestsSource] (null while it loads). It lives in the back-stack entry of the
 * nested graph [QuestsRoutes.group] (the story list and the boards' lists; ASV-253's quest page reads it the same way
 * when opened from them), so every screen of the group reads and writes through the same source, a new visit (Back
 * from a page, a tab switch) reuses it, and closing the group (popping its last screen) clears the holder and cancels
 * the source's scope. It is never rebuilt on recomposition. Outside that graph (a screen hosted alone in a test, or
 * opened on another tab) it lives in the calling screen's own entry.
 */
@Composable
internal fun rememberQuestsSource(deps: ChecklistsDependencies): QuestsSource? {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A quests screen needs a ViewModelStoreOwner" }
    // Looked up once per screen: while the screen animates out, its group's entry may already be popped.
    val owner = remember(deps, local) { deps.backStackEntry(QuestsRoutes.group) ?: local }
    val holder = viewModel(viewModelStoreOwner = owner, key = SOURCE_KEY) {
        QuestsSourceHolder(deps.guideData, deps.farmStore)
    }
    return holder.source.collectAsState().value
}

private const val SOURCE_KEY = "quests/source"
