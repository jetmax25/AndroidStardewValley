package com.pickledgames.stardewvalleyguide.ui.quests

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.quests.QuestsSource
import com.pickledgames.stardewvalleyguide.quests.SpecialOrderBoard
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Quests' and special orders' routes (ASV-240; iOS `makeQuestsScreen`, `openSearchResult`'s quest case
 * `AppShellCoordinator.swift:2192-2197`). The Quests screen tickets edit only this file to put their screens on
 * these routes: the hub row and a board's list show their lists (ASV-252); `quest/{id}` shows the quest's or
 * order's page, or the Quests list for an id neither table holds (ASV-253).
 */

/** Quests' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object QuestsRoutes {
    const val ID: String = "id"
    const val BOARD: String = "board"

    /** The Quests hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Quests.route

    /** A special orders board's list ([board]: `town` or `qi`), on the Checklists tab. */
    fun orders(board: String): String = orders(ShellTab.Checklists, board)

    /**
     * A special orders board's list on [tab] (ASV-330): the Quests list pushes it on its own tab, as iOS pushes on the
     * opener's stack, and that list shows on any tab as an unknown quest id's fallback. On Checklists it is [orders].
     */
    fun orders(tab: ShellTab, board: String): String =
        "${tab.route}/${ChecklistsHubRoute.Quests.slug}/orders/${Uri.encode(board)}"

    /** The page of the quest or special order [id] (`a-dark-reagent`), on [tab]. */
    fun quest(tab: ShellTab, id: String): String = "${tab.route}/quest/${Uri.encode(id)}"

    /** The nested graph holding the hub's screen and the boards' lists ([questsTabDestinations]). */
    internal val group: String get() = "${ChecklistsHubRoute.Quests.route}/group"

    internal val ordersPattern: String get() = ordersPattern(ShellTab.Checklists)
    private fun ordersPattern(tab: ShellTab): String = "${tab.route}/${ChecklistsHubRoute.Quests.slug}/orders/{$BOARD}"

    /**
     * The board route [questsDestinations] registers on [tab]: on every tab but Checklists, and null there, where the
     * nested graph [group] already registers it (decision A11: one registration per route and graph).
     */
    internal fun perTabOrdersPattern(tab: ShellTab): String? = ordersPattern(tab).takeIf { tab != ShellTab.Checklists }
    internal fun questPattern(tab: ShellTab): String = "${tab.route}/quest/{$ID}"
}

/** The words this feature's screens say. English only until the languages ticket (S9, decision D9). */
object QuestsScreenStrings {
    /** The hub row's screen and its bar title (iOS `QuestsFeatureFactory.title`). */
    val TITLE: String get() = tr("Quests")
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
        ) { entry -> SpecialOrdersBoard(deps, ShellTab.Checklists, entry.arguments?.getString(QuestsRoutes.BOARD)) }
    }
}

/** A board's special orders on [tab], or Coming soon "Quests" for a board [raw] that is neither `town` nor `qi`. */
@Composable
private fun SpecialOrdersBoard(deps: ChecklistsDependenciesProvider, tab: ShellTab, raw: String?) {
    val board = raw?.let(SpecialOrderBoard::fromRaw)
    if (board == null) {
        // ComingSoonScreen translates the English it is handed.
        ComingSoonScreen(feature = L("Quests"))
    } else {
        SpecialOrdersListScreen(deps(tab), tab, board)
    }
}

/**
 * Quests' routes on every tab: `quest/{id}`, the page of a quest or special order ([QuestDetailScreen], ASV-253) on
 * [tab]. It stays outside the nested graph [QuestsRoutes.group] (decision A11's one owner per route), so a search
 * result or an item's link opens it on any tab; an id neither table holds shows the Quests list on [tab] instead (iOS
 * `openSearchResult`'s quest case, `AppShellCoordinator.swift:2192-2197`). ASV-330: that list's board rows push
 * `quests/orders/{board}` on [tab], registered here on every tab but Checklists ([QuestsRoutes.perTabOrdersPattern]).
 * Off Checklists the board reads its own source (no group entry is on that tab's stack), as the quest page does there.
 */
fun NavGraphBuilder.questsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    QuestsRoutes.perTabOrdersPattern(tab)?.let { pattern ->
        composable(pattern, arguments = listOf(navArgument(QuestsRoutes.BOARD) { type = NavType.StringType })) { entry ->
            SpecialOrdersBoard(deps, tab, entry.arguments?.getString(QuestsRoutes.BOARD))
        }
    }
    composable(
        QuestsRoutes.questPattern(tab),
        arguments = listOf(navArgument(QuestsRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        QuestDetailScreen(deps(tab), tab, entry.arguments?.getString(QuestsRoutes.ID).orEmpty())
    }
}

/**
 * Where a quests screen group keeps its one [QuestsSource]: a [ViewModel] whose [viewModelScope] is the source's
 * scope, so the source's shared progress stops when the holder is cleared.
 */
internal class QuestsSourceHolder(guideData: GuideData, store: FarmStore, player: ChecklistPlayer) : ViewModel() {
    /** Null until the tables and the item graph are read. Re-keys itself on the viewed player ([ChecklistPlayer]). */
    val source: StateFlow<QuestsSource?> =
        flow { emit(QuestsSource.load(guideData, store, viewModelScope, player)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Builds the holder over [deps]' tables and store, reading and writing as [player] (ASV-412). */
    class Factory(private val deps: ChecklistsDependencies, private val player: ChecklistPlayer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            QuestsSourceHolder(deps.guideData, deps.farmStore, player) as T
    }
}

/**
 * The quests screen group's one shared [QuestsSource] (null while it loads). It lives in the back-stack entry of the
 * nested graph [QuestsRoutes.group] (the story list and the boards' lists, and the quest page `quest/{id}` while it is
 * pushed over them on the Checklists tab), so every screen of the group reads and writes through the same source, a
 * new visit (Back from a page, a tab switch) reuses it, and closing the group (popping its last screen) clears the
 * holder and cancels the source's scope. Outside that graph it lives in the calling screen's own entry: ASV-330's
 * every-tab quest page `quest/{id}` (opened on another tab or from a search result, with no list under it), the
 * fallback Quests list and board lists it shows or pushes there, or a screen hosted alone in a test. Each such entry
 * holds its own per-entry source (DECISIONS A18): its writes go through that one source and the list beneath re-reads
 * the shared store, so nothing shows stale.
 *
 * The **holder itself** is remembered, once per screen, not the owner it came from (ASV-253, review note on #135):
 * Navigation throws when a destroyed back-stack entry's ViewModels are read, and a screen still recomposes while it
 * animates out after its group's entry was popped. So the entry is looked up and the holder fetched only on first
 * composition; later recompositions read the remembered holder and never touch the entry again.
 */
@Composable
internal fun rememberQuestsSource(deps: ChecklistsDependencies): QuestsSource? {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A quests screen needs a ViewModelStoreOwner" }
    val player = rememberChecklistPlayer()
    val holder = remember(deps, local, player) {
        val owner = deps.backStackEntry(QuestsRoutes.group) ?: local
        ViewModelProvider(owner.viewModelStore, QuestsSourceHolder.Factory(deps, player))[SOURCE_KEY, QuestsSourceHolder::class.java]
    }
    return holder.source.collectAsState().value
}

private const val SOURCE_KEY = "quests/source"
