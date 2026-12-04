package com.pickledgames.stardewvalleyguide.ui.perfection

import android.util.Log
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
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListModels
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListSnapshot
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListTrackers
import com.pickledgames.stardewvalleyguide.perfection.PerfectionSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.CoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.HeldCoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.sourcePerPlayer
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersDependencies
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take

/*
 * Perfection's routes (ASV-300; iOS the Checklists hub's "Perfection" row `AppShellCoordinator.swift:235`, its builder
 * `1127` and routes `1174-1193`). ASV-320 puts the Perfection screen ([PerfectionScreen]) on `perfection`, in one nested
 * graph whose entry holds the group's one [PerfectionSource]. ASV-321 draws the Stardrops ([StardropsListScreen]) and
 * Shipping ([ShippingListScreen]) lists inside that group, over the same holder's [PerfectionListTrackers]. Perfection
 * has no every-tab page.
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
 * ([PerfectionScreen]), the Stardrops and Shipping lists (ASV-321, reading and writing through the same group's source)
 * and the Villagers grid the Great Friends row pushes.
 */
fun NavGraphBuilder.perfectionTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = PerfectionRoutes.group, startDestination = PerfectionRoutes.hub) {
        composable(PerfectionRoutes.hub) { PerfectionScreen(deps(ShellTab.Checklists)) }
        composable(PerfectionRoutes.stardrops) { StardropsListScreen(deps(ShellTab.Checklists)) }
        composable(PerfectionRoutes.shipping) { ShippingListScreen(deps(ShellTab.Checklists)) }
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
 * source's scope, so the source's shared flows stop when the holder is cleared. The Stardrops and Shipping lists
 * (ASV-321) read the same holder's [listTrackers], which write through that source.
 *
 * A load that throws (an unreadable table) is caught and logged, and [loadFailed] turns true, so the screen draws its
 * failure row instead of a blank group forever (ASV-448, BACKLOG 11.6.1); [source] then stays null.
 *
 * Co-op (ASV-413): the group is keyed on the farm id (inside the source) and on the viewed player ([viewer]): one
 * source and one pair of list trackers per player ([sourcePerPlayer]), so the switcher changes whose Stardrops,
 * Shipping and next-step candidates show, while the overall counts stay the highest player's (ASV-414). The ticks ask
 * [CoopViewer.playerAt] at write time.
 */
internal class PerfectionSourceHolder(guideData: GuideData, store: FarmStore, viewer: CoopViewer) : ViewModel() {
    /** The shell's latest viewer, handed in by each screen ([HeldCoopViewer]: it outlives an activity). */
    val coop: HeldCoopViewer = HeldCoopViewer(viewer)

    private val failed = MutableStateFlow(false)

    /** True once the tables failed to load; the group then never gets a source. */
    val loadFailed: StateFlow<Boolean> = failed.asStateFlow()

    /** One viewed player's source and the lists' trackers over it. */
    private class Group(val source: PerfectionSource, val trackers: PerfectionListTrackers)

    private val group: StateFlow<Group?> =
        coop.viewer.sourcePerPlayer(
            viewModelScope,
            onFailure = { error ->
                Log.e(TAG, "Perfection tables failed to load", error)
                failed.value = true
            },
        ) { scope, player ->
            val source = PerfectionSource.load(guideData, store, scope, player, coop.viewer.playerAt)
            Group(source, PerfectionSourceListTrackers.create(source, store, guideData, scope, player, coop.viewer.playerAt))
        }

    /** Null until the tables are read, and for good when they fail to ([loadFailed]). */
    val source: StateFlow<PerfectionSource?> =
        group.map { it?.source }.stateIn(viewModelScope, SharingStarted.Eagerly, group.value?.source)

    /** The two lists' trackers over [source] ([PerfectionSourceListTrackers]); null until the source is read. */
    val listTrackers: StateFlow<PerfectionListTrackers?> =
        group.map { it?.trackers }.stateIn(viewModelScope, SharingStarted.Eagerly, group.value?.trackers)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "perfection/source"

        private const val TAG = "PerfectionSource"
    }
}

/**
 * The [PerfectionListTrackers] of the group's two lists over its one [PerfectionSource] (PR #174's adapter contract,
 * DECISIONS A14):
 *
 * - [snapshots]: one [PerfectionListSnapshot.forCurrentFarm] flow shared in the holder's scope by both lists (the source
 *   exposes no spouse or museum count). It runs only while a list collects it and drops its last value when none does,
 *   so a list opened later never starts from an older visit's read.
 * - [snapshot]: a fresh cold read, `forCurrentFarm(…).first()` on a new flow, never [snapshots]' replay: the box's guard
 *   reads it under [PerfectionListModels.toggleLock], so a second tap sees the first tap's write. It reads the player
 *   viewed at write time ([playerAt], ASV-413), the one the write then lands on.
 * - The writes are the source's [PerfectionSource.toggleStardrop] / [PerfectionSource.toggleShipped], so a tick and the
 *   Perfection screen's counts come from one place. The lists' reads use the source's player.
 *
 * The guard reads the store's current farm afresh, while the source's write uses the farm its `farm` flow last
 * replayed. Only during a farm switch (made on another screen) could the two differ, for the instant before the source
 * sees the switch (ASV-321 Decisions).
 */
internal class PerfectionSourceListTrackers private constructor(
    private val source: PerfectionSource,
    private val store: FarmStore,
    private val guideData: GuideData,
    private val playerAt: suspend (farmId: Long) -> String,
    private val shared: Flow<PerfectionListSnapshot>,
) : PerfectionListTrackers {
    override fun snapshots(): Flow<PerfectionListSnapshot> = shared

    override suspend fun snapshot(): PerfectionListSnapshot {
        val farmId = store.currentFarm().first()?.id ?: return PerfectionListSnapshot()
        return PerfectionListSnapshot.forCurrentFarm(store, guideData, playerAt(farmId)).first()
    }

    override suspend fun toggleStardrop(id: String) = source.toggleStardrop(id)

    override suspend fun toggleShipped(id: String) = source.toggleShipped(id)

    companion object {
        /**
         * Over [source], its [snapshots] shared in [scope] (the source's); [playerId] is the source's, [playerAt] the
         * write-time lookup the guard reads with.
         */
        fun create(
            source: PerfectionSource,
            store: FarmStore,
            guideData: GuideData,
            scope: CoroutineScope,
            playerId: String,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): PerfectionSourceListTrackers {
            val shared = PerfectionListSnapshot.forCurrentFarm(store, guideData, playerId).shareIn(
                scope,
                SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0),
                replay = 1,
            )
            return PerfectionSourceListTrackers(source, store, guideData, playerAt, shared)
        }
    }
}

/**
 * The Perfection screen group's one holder, as `rememberQuestsSource` (DECISIONS A14). The holder lives in the
 * back-stack entry of the nested graph [PerfectionRoutes.group], so the screen and its lists read and write through the
 * same source, Back reuses it, and popping the group clears the holder and cancels the source's scope. A screen outside
 * the group (a test hosting it alone) keeps it in its own entry. The source follows the current farm itself.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberPerfectionHolder(deps: ChecklistsDependencies): PerfectionSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Perfection screen needs a ViewModelStoreOwner" }
    val viewer = rememberCoopViewer()
    return remember(deps, local, viewer) {
        val owner = deps.backStackEntry(PerfectionRoutes.group) ?: local
        val factory = viewModelFactory { initializer { PerfectionSourceHolder(deps.guideData, deps.farmStore, viewer) } }
        ViewModelProvider.create(owner, factory)[PerfectionSourceHolder.KEY, PerfectionSourceHolder::class]
            .also { it.coop.update(viewer) }
    }
}

/** The group's one shared [PerfectionSource] ([rememberPerfectionHolder]); null while it loads. */
@Composable
internal fun rememberPerfectionSource(deps: ChecklistsDependencies): PerfectionSource? =
    rememberPerfectionHolder(deps).source.collectAsState().value

/** The lists' [PerfectionListTrackers] over the same holder's source ([rememberPerfectionHolder]); null while it loads. */
@Composable
internal fun rememberPerfectionListTrackers(deps: ChecklistsDependencies): PerfectionListTrackers? =
    rememberPerfectionHolder(deps).listTrackers.collectAsState().value
