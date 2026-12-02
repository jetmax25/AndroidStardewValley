package com.pickledgames.stardewvalleyguide.ui.perfection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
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
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersDependencies
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridScreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Perfection's routes (ASV-300; iOS the Checklists hub's "Perfection" row `AppShellCoordinator.swift:235`, its builder
 * `1127` and routes `1174-1193`). ASV-320 puts the Perfection screen ([PerfectionScreen]) on `perfection`, in one nested
 * graph whose entry holds the group's one [PerfectionSource]; the Stardrops and Shipping lists stay Coming soon
 * "Perfection" inside that group until ASV-321 swaps their content. Perfection has no every-tab page.
 */

/** Perfection's routes, all on the Checklists tab. */
object PerfectionRoutes {
    /** The Perfection hub row's screen (the calculator), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Perfection.route

    /** The Stardrops list, on the Checklists tab. */
    val stardrops: String get() = "${ChecklistsHubRoute.Perfection.route}/stardrops"

    /** The Shipping list, on the Checklists tab. */
    val shipping: String get() = "${ChecklistsHubRoute.Perfection.route}/shipping"

    /**
     * The Villagers grid pushed by the Great Friends row, on the Checklists stack (iOS `makeVillagersScreen(on:)`
     * pushes on the opener's stack, `AppShellCoordinator.swift:1186`). Its tiles push the every-tab `villager/{name}`
     * on the Checklists tab (A11).
     */
    val villagers: String get() = "${ChecklistsHubRoute.Perfection.route}/villagers"

    /**
     * The nested graph holding the screen and the pages over it; its entry holds the group's one source
     * ([rememberPerfectionSource]). `perfectionGroup`, a sibling of `perfection` (as `monstersGroup`, `skillsGroup`).
     */
    internal val group: String get() = "${ChecklistsHubRoute.Perfection.route}Group"
}

/**
 * Perfection's routes on the Checklists tab only, in the nested graph [PerfectionRoutes.group]: the hub row's screen
 * ([PerfectionScreen]), the Stardrops and Shipping lists (Coming soon until ASV-321, which reads the same group's
 * source) and the Villagers grid the Great Friends row pushes.
 */
fun NavGraphBuilder.perfectionTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = PerfectionRoutes.group, startDestination = PerfectionRoutes.hub) {
        composable(PerfectionRoutes.hub) { PerfectionScreen(deps(ShellTab.Checklists)) }
        composable(PerfectionRoutes.stardrops) { ComingSoonScreen(feature = ChecklistsHubRoute.Perfection.title) }
        composable(PerfectionRoutes.shipping) { ComingSoonScreen(feature = ChecklistsHubRoute.Perfection.title) }
        composable(PerfectionRoutes.villagers) { PerfectionVillagersScreen(deps(ShellTab.Checklists)) }
    }
}

/**
 * S3's Villagers grid on the Checklists stack, its [VillagersDependencies] built from the same environment parts the
 * Villagers tab's are (`rememberVillagersDependencies`), its item detail bound to the Checklists tab. A tile pushes
 * `villager/{name}` on the Checklists tab.
 */
@Composable
private fun PerfectionVillagersScreen(deps: ChecklistsDependencies) {
    val villagers = remember(deps) {
        VillagersDependencies(
            farmStore = deps.farmStore,
            guideData = deps.guideData,
            listDisplayOptions = deps.listDisplayOptions,
            sprite = deps.sprite,
            openItem = deps.openItem,
            showOnMap = null,
        )
    }
    VillagersGridScreen(villagers, onOpenVillager = { name -> deps.push(ShellRoutes.villager(ShellTab.Checklists, name)) })
}

/**
 * Where the Perfection screen group keeps its one [PerfectionSource]: a [ViewModel] whose [viewModelScope] is the
 * source's scope, so the source's shared flows stop when the holder is cleared. ASV-321's lists read the same holder.
 */
internal class PerfectionSourceHolder(guideData: GuideData, store: FarmStore) : ViewModel() {
    /** Null until the tables are read. */
    val source: StateFlow<PerfectionSource?> =
        flow { emit(PerfectionSource.load(guideData, store, viewModelScope)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "perfection/source"
    }
}

/**
 * The Perfection screen group's one shared [PerfectionSource] (null while it loads), as `rememberQuestsSource`
 * (DECISIONS A14). The holder lives in the back-stack entry of the nested graph [PerfectionRoutes.group], so the screen
 * and its lists read and write through the same source, Back reuses it, and popping the group clears the holder and
 * cancels the source's scope. A screen outside the group (a test hosting it alone) keeps it in its own entry. The
 * source follows the current farm itself.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberPerfectionSource(deps: ChecklistsDependencies): PerfectionSource? {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Perfection screen needs a ViewModelStoreOwner" }
    val holder = remember(deps, local) {
        val owner = deps.backStackEntry(PerfectionRoutes.group) ?: local
        val factory = viewModelFactory { initializer { PerfectionSourceHolder(deps.guideData, deps.farmStore) } }
        ViewModelProvider.create(owner, factory)[PerfectionSourceHolder.KEY, PerfectionSourceHolder::class]
    }
    return holder.source.collectAsState().value
}

/** The bar's farm line: blank until the store's first emission, as every list's (iOS `setStardewBarTitle`). */
@Composable
internal fun rememberPerfectionFarmName(deps: ChecklistsDependencies): State<String?> =
    produceState<String?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = farmDisplayName(it?.name.orEmpty()) }
    }
