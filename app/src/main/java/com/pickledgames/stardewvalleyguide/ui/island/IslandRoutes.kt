package com.pickledgames.stardewvalleyguide.ui.island

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel.Destination
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Ginger Island's routes (ASV-500; iOS the Explore hub's "Ginger Island" row, `makeGingerIslandScreen`,
 * `AppShellCoordinator.swift:513-540` at `034ccf35`, and `IslandFeatureFactory.make` / `screen(for:)`,
 * `IslandFeature.swift:66-95`). Registered on every tab's graph by `exploreDestinations`, so Perfection's Golden Walnuts
 * row pushes it on the Checklists tab (S7b-ASV-589). ASV-586 puts the walnut tracker ([IslandRootScreen]) on `island`,
 * in one nested graph per tab whose entry holds the group's one [IslandSource] ([rememberIslandSource], A14), with the
 * four screens its header rows push registered in that graph as Coming soon until their screen tickets (ASV-587 the
 * Parrot unlocks, Field Office and Journal Scraps; ASV-588 the Island Trader) put them here.
 */

/** Ginger Island's routes, built with the tab they are pushed on. */
object IslandRoutes {
    /** The walnut tracker, on [tab]. */
    fun island(tab: ShellTab): String = "${tab.route}/island"

    /** The Parrot unlocks list, on [tab]. */
    fun parrotUnlocks(tab: ShellTab): String = "${island(tab)}/parrotUnlocks"

    /** The Island Trader, on [tab]. */
    fun trader(tab: ShellTab): String = "${island(tab)}/trader"

    /** The Field Office, on [tab]. */
    fun fieldOffice(tab: ShellTab): String = "${island(tab)}/fieldOffice"

    /** The Journal Scraps list, on [tab]. */
    fun journalScraps(tab: ShellTab): String = "${island(tab)}/journalScraps"

    /** Where a header row of the root goes, on [tab] (iOS `IslandFeatureFactory.screen(for:)`). */
    fun route(tab: ShellTab, destination: Destination): String = when (destination) {
        Destination.PARROT_UNLOCKS -> parrotUnlocks(tab)
        Destination.TRADER -> trader(tab)
        Destination.FIELD_OFFICE -> fieldOffice(tab)
        Destination.JOURNAL_SCRAPS -> journalScraps(tab)
    }

    /**
     * The nested graph on [tab] holding the root and the four screens it pushes; its entry holds their one source
     * ([rememberIslandSource]). `islandGroup`, a sibling of `island`, never a child of it.
     */
    internal fun group(tab: ShellTab): String = "${tab.route}/islandGroup"
}

/**
 * `island` and the four screens its header rows push on [tab], in the nested graph [IslandRoutes.group]: the walnut
 * tracker ([IslandRootScreen]) and, until ASV-587 / 588, Coming soon naming each pushed screen's bar title (the header
 * row's title) with the farm line. Every screen reads the group's one [IslandSource].
 */
fun NavGraphBuilder.islandDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    navigation(route = IslandRoutes.group(tab), startDestination = IslandRoutes.island(tab)) {
        composable(IslandRoutes.island(tab)) { IslandRootScreen(deps(tab), tab) }
        WalnutTrackerModel.browseRows.forEach { row ->
            composable(IslandRoutes.route(tab, row.destination)) {
                ComingSoonScreen(feature = row.title, farmName = rememberShellFarmName())
            }
        }
    }
}

/**
 * Where the Ginger Island screen group keeps its one [IslandSource] (A14): a [ViewModel] whose [viewModelScope] is the
 * source's scope, so the source's shared progress stops when the holder is cleared.
 *
 * Built once, never per player: the source keys itself on the current farm's id (inside [IslandSource.snapshots]) and,
 * within that farm, follows its viewed player ([ChecklistPlayer.viewedOn], `coop.viewedPlayer(farmId)`, 6a LANES rule
 * 12, A20); its writes ask [ChecklistPlayer.forWrite] at write time. So no `CoopViewer.sourcePerPlayer` here: that
 * would follow the same per-farm flow twice and rebuild a source that already re-keys itself.
 */
internal class IslandSourceHolder(guideData: GuideData, store: FarmStore, player: ChecklistPlayer) : ViewModel() {
    private val failed = MutableStateFlow(false)

    /** True once the island tables failed to load; the group then never gets a source. */
    val loadFailed: StateFlow<Boolean> = failed.asStateFlow()

    /** Null until the island tables and the item graph are read. */
    val source: StateFlow<IslandSource?> =
        flow { emit(IslandSource.load(guideData, store, player, viewModelScope)) }
            .catch { error ->
                // A table that cannot be read must not escape `viewModelScope` and crash the process (ASV-537,
                // BACKLOG 13.4.3): the root draws its failure row instead.
                Log.e(TAG, "Island tables failed to load", error)
                failed.value = true
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "island/source"

        private const val TAG = "IslandSource"
    }
}

/**
 * The Ginger Island group's one shared [IslandSource] on [tab] (null while it loads), as `rememberQuestsSource`
 * (A14). The holder lives in the back-stack entry of the nested graph [IslandRoutes.group], so the root and the
 * screens it pushes read and write through the same source, Back reuses it, and popping the group clears the holder
 * and cancels the source's scope. A screen outside the group (a test hosting it alone) keeps it in its own entry.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberIslandSource(deps: ExploreDependencies, tab: ShellTab): IslandSource? =
    rememberIslandHolder(deps, tab).source.collectAsState().value

/** The group's [IslandSourceHolder] behind [rememberIslandSource], remembered as that says; the root also reads its failure. */
@Composable
internal fun rememberIslandHolder(deps: ExploreDependencies, tab: ShellTab): IslandSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Ginger Island screen needs a ViewModelStoreOwner" }
    val player = rememberChecklistPlayer()
    return remember(deps, tab, local, player) {
        val owner = deps.backStackEntry(IslandRoutes.group(tab)) ?: local
        val factory = viewModelFactory { initializer { IslandSourceHolder(deps.guideData, deps.farmStore, player) } }
        ViewModelProvider.create(owner, factory)[IslandSourceHolder.KEY, IslandSourceHolder::class]
    }
}
