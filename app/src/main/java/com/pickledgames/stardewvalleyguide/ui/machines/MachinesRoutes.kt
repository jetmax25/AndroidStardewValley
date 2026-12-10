package com.pickledgames.stardewvalleyguide.ui.machines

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
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.machines.ArtisanTables
import com.pickledgames.stardewvalleyguide.machines.MachineListModel
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Machines' routes (ASV-400; iOS the Farm hub's "Machines" row and `openSearchResult`'s `.machine`,
 * `AppShellCoordinator.swift:2168-2173`: the machine, or the Machines root when the id is gone). Registered on every
 * tab's graph by `farmDestinations`. ASV-463 puts the Machines root ([MachinesRootScreen]) on `machines` and the Machine
 * list ([MachineListScreen]) on `machines/list`, in one nested graph whose entry holds their one source (A14), and the
 * machine page ([MachinePageScreen]) on `machine/{id}` beside it with its own per-entry source (A18), as search pushes it
 * on any tab with no list under it. ASV-464 puts the chain calculator ([ChainCalculatorScreen]) on
 * `machines/calculator?input={itemId}`, outside the group too (the harvest calculator's "See all" pushes it on any tab),
 * with its own per-entry tables (A18). ASV-481 puts the co-op player switcher on the root's bar alone
 * ([MachinesRootScreen], iOS `coopScoped(.machines, …)`, `AppShellCoordinator.swift:745`); the list, the page and the
 * calculator carry none, and no holder here keys on a player.
 */

/** Machines' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object MachinesRoutes {
    const val ID: String = "id"
    /** The calculator's query key. Part of a route: never change it. */
    const val INPUT_KEY: String = "input"

    /** The calculator's optional argument, read from [INPUT_KEY]. */
    const val INPUT_ITEM_ID: String = "itemId"

    /** The Machines root, on [tab]. */
    fun machines(tab: ShellTab): String = "${tab.route}/machines"

    /** The machine list, on [tab]. */
    fun list(tab: ShellTab): String = "${machines(tab)}/list"

    /** The machine [id] (`(BC)12`, a search result's id without `machine:`), on [tab]. */
    fun machine(tab: ShellTab, id: String): String = "${tab.route}/machine/${Uri.encode(id)}"

    /** The profit calculator on [tab], its input item [input] chosen when given. */
    fun calculator(tab: ShellTab, input: String? = null): String =
        "${machines(tab)}/calculator" + (input?.let { "?$INPUT_KEY=${Uri.encode(it)}" } ?: "")

    internal fun machinePattern(tab: ShellTab): String = "${tab.route}/machine/{$ID}"
    internal fun calculatorPattern(tab: ShellTab): String = "${machines(tab)}/calculator?$INPUT_KEY={$INPUT_ITEM_ID}"

    /**
     * The nested graph holding the Machines root and the Machine list on [tab]; its entry holds their one source
     * ([rememberMachinesSource]). `machinesGroup`, a sibling of `machines`, never a child of it, so no `machine/{id}`
     * pattern matches it.
     */
    internal fun group(tab: ShellTab): String = "${tab.route}/machinesGroup"
}

/**
 * `machines` and `machines/list` in the nested graph [MachinesRoutes.group] (the root is its start), then
 * `machine/{id}` and `machines/calculator?input={itemId}` on [tab], each registered once.
 */
fun NavGraphBuilder.machinesDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    navigation(route = MachinesRoutes.group(tab), startDestination = MachinesRoutes.machines(tab)) {
        composable(MachinesRoutes.machines(tab)) { MachinesRootScreen(deps(tab), tab) }
        composable(MachinesRoutes.list(tab)) { MachineListScreen(deps(tab), tab) }
    }
    composable(
        MachinesRoutes.machinePattern(tab),
        arguments = listOf(navArgument(MachinesRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        MachinePageScreen(deps(tab), tab, entry.arguments?.getString(MachinesRoutes.ID).orEmpty())
    }
    composable(
        MachinesRoutes.calculatorPattern(tab),
        arguments = listOf(
            navArgument(MachinesRoutes.INPUT_ITEM_ID) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    ) { entry ->
        ChainCalculatorScreen(deps(tab), entry.arguments?.getString(MachinesRoutes.INPUT_ITEM_ID))
    }
}

/**
 * What the Machines group reads once loaded: the tables ([ArtisanTables], read by the screen layer, a suspend call),
 * the item graph the rows' sprites come from, and the group's one [MachineListModel].
 */
internal class MachinesSource(val tables: ArtisanTables, val graph: ItemGraph, val list: MachineListModel)

/**
 * Where the Machines group keeps its one [MachinesSource]: a [ViewModel] whose [viewModelScope] is the list model's
 * scope, so the model's owned-ids flow stops when the holder is cleared. The model reads the owned machines per
 * `currentFarm().map { it?.id }.distinctUntilChanged()` itself (A14, LANES rule 3), so a day change or a rename never
 * rebuilds the source; `machines` is a shared domain, so nothing here keys on a player.
 */
internal class MachinesSourceHolder(
    guideData: GuideData,
    store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
) : ViewModel() {
    /** Null while the tables load (the list draws its header alone, LANES rule 6). */
    val source: StateFlow<MachinesSource?> = flow {
        val tables = ArtisanTables.load(guideData)
        emit(MachinesSource(tables, guideData.itemGraph(), MachineListModel(tables, store, displayOptions, viewModelScope)))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "machines/source"
    }
}

/**
 * The Machines group's one [MachinesSourceHolder] (A14, as `rememberFarmsModel`): it lives in the back-stack entry of
 * the nested graph [MachinesRoutes.group] on [tab], so the root and the list pushed over it share it, Back reuses it
 * (the list's model keeps its search and its options), and popping the group clears it. A screen outside the group
 * keeps it in its own entry: a test hosting a screen alone, or the root drawn in place of an unknown machine when no
 * `machinesGroup` entry is on that tab's stack; when one is (the group opened earlier on that tab), that root shares
 * the group's holder. The **holder
 * itself** is remembered, once per screen: the entry is looked up on first composition only, so a screen recomposing
 * while it fades out after its group was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberMachinesSource(deps: FarmDependencies, tab: ShellTab): MachinesSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Machines screen needs a ViewModelStoreOwner" }
    return remember(deps, tab, local) {
        val owner: ViewModelStoreOwner = deps.backStackEntry(MachinesRoutes.group(tab)) ?: local
        val factory = viewModelFactory {
            initializer { MachinesSourceHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions) }
        }
        ViewModelProvider.create(owner, factory)[MachinesSourceHolder.KEY, MachinesSourceHolder::class]
    }
}

/**
 * A machine page's or the chain calculator's own tables (A18): a [ViewModel] in the screen's back-stack entry, as each
 * is pushed on any tab (a search result, the harvest calculator's "See all") with no Machines group under it. Null
 * while [ArtisanTables.load] runs. It holds the tables alone: the screen's model is built per visit, in composition.
 */
internal class MachinePageHolder(guideData: GuideData) : ViewModel() {
    val tables: StateFlow<ArtisanTables?> = flow { emit(ArtisanTables.load(guideData)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "machines/page"
    }
}

/** The screen's [MachinePageHolder], in its own entry ([LocalViewModelStoreOwner]), remembered once per screen. */
@Composable
internal fun rememberMachinePageHolder(deps: FarmDependencies): MachinePageHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A machine page needs a ViewModelStoreOwner" }
    return remember(deps, local) {
        val factory = viewModelFactory { initializer { MachinePageHolder(deps.guideData) } }
        ViewModelProvider.create(local, factory)[MachinePageHolder.KEY, MachinePageHolder::class]
    }
}
