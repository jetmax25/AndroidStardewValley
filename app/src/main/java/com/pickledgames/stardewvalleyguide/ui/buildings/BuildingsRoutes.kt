package com.pickledgames.stardewvalleyguide.ui.buildings

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.buildings.BuildingsCatalog
import com.pickledgames.stardewvalleyguide.buildings.BuildingsListModel
import com.pickledgames.stardewvalleyguide.buildings.BuildingsReads
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Buildings' routes (ASV-400; iOS the Farm hub's "Buildings" row and `openSearchResult`'s `.upgrade`,
 * `AppShellCoordinator.swift:2186-2191`: the upgrade, or the Buildings root when the id is gone). Registered on every
 * tab's graph by `farmDestinations`. ASV-471 puts the Buildings list ([BuildingsListScreen]) on `buildings`, the start of
 * a nested graph whose entry holds the group's one source (A14); the list is also pushed on the Checklists tab by
 * Perfection's Obelisks and Golden Clock rows (ASV-473). The upgrade page ([UpgradePageScreen]) is on `upgrade/{rowId}`
 * beside it: pushed over the list it shares the group's source, pushed on any tab with no list under it (a search
 * result, Animals' building link) it holds its own per-entry source (A18). ASV-472 puts the
 * upgrade planner ([UpgradePlannerScreen]) on `buildings/planner`, in the group's graph: it shares the group's source,
 * under the list or as the group's only screen. ASV-481 puts the co-op player switcher on the list's bar alone
 * ([BuildingsListScreen], iOS `coopScoped(.buildings, …)`, `AppShellCoordinator.swift:798`); the page and the planner
 * carry none and follow the viewed player through [BuildingsSourceHolder]'s reads.
 */

/** Buildings' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object BuildingsRoutes {
    const val ROW_ID: String = "rowId"

    /** The Buildings root, on [tab]. */
    fun buildings(tab: ShellTab): String = "${tab.route}/buildings"

    /** The upgrade planner, on [tab]. */
    fun planner(tab: ShellTab): String = "${buildings(tab)}/planner"

    /**
     * The upgrade row [rowId] (`<kind>:<id>`, `building:coop`: a search result's id without `upgrade:`), on [tab].
     */
    fun upgrade(tab: ShellTab, rowId: String): String = "${tab.route}/upgrade/${Uri.encode(rowId)}"

    /**
     * The page of [ref] on [tab] (iOS `makeDetail(rowID:)`, and `makeDetail(buildingID:)` as
     * `UpgradeRef(UpgradeKind.BUILDING, id)`: Animals' building link).
     */
    fun upgrade(tab: ShellTab, ref: UpgradeRef): String = upgrade(tab, ref.rowId)

    internal fun upgradePattern(tab: ShellTab): String = "${tab.route}/upgrade/{$ROW_ID}"

    /**
     * The nested graph holding the Buildings list (its start) and the planner on [tab]; its entry holds their one
     * source ([rememberBuildingsSource]). `buildingsGroup`, a sibling of `buildings`, never a child of it.
     */
    internal fun group(tab: ShellTab): String = "${tab.route}/buildingsGroup"
}

/**
 * `buildings` and `buildings/planner` in the nested graph [BuildingsRoutes.group] (the list is its start), then
 * `upgrade/{rowId}` on [tab], each registered once.
 */
fun NavGraphBuilder.buildingsDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    navigation(route = BuildingsRoutes.group(tab), startDestination = BuildingsRoutes.buildings(tab)) {
        composable(BuildingsRoutes.buildings(tab)) { BuildingsListScreen(deps(tab), tab) }
        composable(BuildingsRoutes.planner(tab)) { UpgradePlannerScreen(deps(tab), tab) }
    }
    composable(
        BuildingsRoutes.upgradePattern(tab),
        arguments = listOf(navArgument(BuildingsRoutes.ROW_ID) { type = NavType.StringType }),
    ) { entry ->
        UpgradePageScreen(deps(tab), tab, entry.arguments?.getString(BuildingsRoutes.ROW_ID).orEmpty())
    }
}

/**
 * What the Buildings group reads once loaded: the catalog ([BuildingsCatalog.load], a suspend call), the item graph the
 * materials' sprites come from, the one read and write path ([reads]) and the group's one [BuildingsListModel] (built on
 * first use, so a page's own source reads no list).
 */
internal class BuildingsSource(
    val catalog: BuildingsCatalog,
    val graph: ItemGraph,
    val reads: BuildingsReads,
    listModel: () -> BuildingsListModel,
) {
    val list: BuildingsListModel by lazy(listModel)
}

/**
 * Where the Buildings group keeps its one [BuildingsSource]: a [ViewModel] whose [viewModelScope] is the list model's
 * scope. The reads key themselves on the current farm's id and its viewed player ([ChecklistPlayer.keys], LANES rule 3),
 * so a day change or a rename never rebuilds the source; each write asks [ChecklistPlayer.forWrite] when it runs
 * (sprint-6a README decision 9, A20). [player] is built on the app's `CoopPlayers`, never the shell's viewed-player flow.
 */
internal class BuildingsSourceHolder(
    guideData: GuideData,
    store: FarmStore,
    player: ChecklistPlayer,
    displayOptions: ListDisplayOptionsStore,
) : ViewModel() {
    /** Null while the catalog loads (the list draws its header alone, LANES rule 6). */
    val source: StateFlow<BuildingsSource?> = flow {
        val catalog = BuildingsCatalog.load(guideData)
        val reads = BuildingsReads(catalog, store, player)
        emit(BuildingsSource(catalog, guideData.itemGraph(), reads) { BuildingsListModel(reads, displayOptions, viewModelScope) })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "buildings/source"
    }
}

/**
 * The Buildings group's one [BuildingsSourceHolder] (A14, as `rememberMachinesSource`): it lives in the back-stack entry
 * of the nested graph [BuildingsRoutes.group] on [tab], so the list, the planner and a page pushed over them share it,
 * Back reuses it (the list keeps its options and scroll), and popping the group clears it. With [shareGroup] false, or
 * no group entry on that tab's stack (a page pushed by search or another feature, a test hosting a screen alone), it
 * lives in the screen's own entry (A18). The **holder itself** is remembered, once per screen: the entry is looked up on
 * first composition only, so a screen recomposing while it fades out after its group was popped never reads that
 * destroyed entry.
 */
@Composable
internal fun rememberBuildingsSource(
    deps: FarmDependencies,
    tab: ShellTab,
    shareGroup: Boolean = true,
): BuildingsSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Buildings screen needs a ViewModelStoreOwner" }
    val player = rememberChecklistPlayer()
    return remember(deps, tab, local, player, shareGroup) {
        val owner: ViewModelStoreOwner = (if (shareGroup) deps.backStackEntry(BuildingsRoutes.group(tab)) else null) ?: local
        val factory = viewModelFactory {
            initializer { BuildingsSourceHolder(deps.guideData, deps.farmStore, player, deps.listDisplayOptions) }
        }
        ViewModelProvider.create(owner, factory)[BuildingsSourceHolder.KEY, BuildingsSourceHolder::class]
    }
}
