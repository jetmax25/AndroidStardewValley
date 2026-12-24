package com.pickledgames.stardewvalleyguide.ui.equipment

import android.net.Uri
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
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCollection
import com.pickledgames.stardewvalleyguide.equipment.EquipmentDestination
import com.pickledgames.stardewvalleyguide.equipment.EquipmentScreenSource
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.CoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.sourcePerPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Equipment's routes (ASV-300; iOS the Checklists hub's "Equipment" row `AppShellCoordinator.swift:241`, its builders
 * `987-1013`, the item screen's "Equipment details" `domainDetail` `2400-2405` with
 * `EquipmentFeature.swift:127-134`). ASV-315 puts the root, the five lists and the row page on them; ASV-316 the
 * comparison (`equipment/compare`, [CompareWeaponsScreen]).
 */

/** Equipment's routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object EquipmentRoutes {
    const val COLLECTION: String = "collection"
    const val ROW_ID: String = "rowId"
    const val ITEM_ID: String = "itemId"

    /** The Equipment hub row's screen (the root), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Equipment.route

    /** The list of one collection ([collection] names it: weapons, rings, …), on the Checklists tab. */
    fun list(collection: String): String = "${ChecklistsHubRoute.Equipment.route}/list/${Uri.encode(collection)}"

    /** The page of the equipment row [rowId] (a row id of its collection's table), on the Checklists tab. */
    fun row(rowId: String): String = "${ChecklistsHubRoute.Equipment.route}/row/${Uri.encode(rowId)}"

    /** The weapon comparison, on the Checklists tab. */
    val compare: String get() = "${ChecklistsHubRoute.Equipment.route}/compare"

    /**
     * The equipment page of the item [itemId] (`(W)4`), on [tab]: the item screen's "Equipment details". The page
     * resolves the item to its row, as iOS `rowID(forItem:)` (`EquipmentFeature.swift:127-134`).
     */
    fun item(tab: ShellTab, itemId: String): String = "${tab.route}/equipment/item/${Uri.encode(itemId)}"

    /**
     * Where a root row goes (iOS `EquipmentFeatureFactory.make(_:dependencies:)`): a collection's list
     * (`equipment/list/<raw>`) or the comparison. Both are Checklists-only routes, pushed only from the root, which is
     * itself only on the Checklists tab.
     */
    fun route(destination: EquipmentDestination): String = when (destination) {
        is EquipmentDestination.Collection -> list(destination.collection.raw)
        EquipmentDestination.Comparison -> compare
    }

    /**
     * The nested graph holding the root, the lists, a row's page and the comparison ([equipmentTabDestinations]); its
     * entry holds the group's one [EquipmentScreenSource]. Not `equipment/group`, which a later `equipment/{…}`
     * pattern would also match.
     */
    internal val group: String get() = "${ChecklistsHubRoute.Equipment.route}Group"

    internal val listPattern: String get() = "${ChecklistsHubRoute.Equipment.route}/list/{$COLLECTION}"
    internal val rowPattern: String get() = "${ChecklistsHubRoute.Equipment.route}/row/{$ROW_ID}"
    internal fun itemPattern(tab: ShellTab): String = "${tab.route}/equipment/item/{$ITEM_ID}"
}

/**
 * The Equipment screens' bar title, equal to the hub row's title (iOS `EquipmentFeatureFactory.title`, R23), read through
 * the catalog.
 */
object EquipmentScreenStrings {
    val TITLE: String get() = tr("Equipment")

    /** The row drawn under the root's bar when the Equipment tables failed to load (Android only; ASV-537, 13.4.3). */
    val LOAD_FAILED: String get() = tr("Equipment could not be loaded.")
}

/**
 * Equipment's routes on the Checklists tab only: the hub row's root ([EquipmentRootScreen]), a collection's list
 * ([EquipmentListScreen]), a row's page ([EquipmentPageScreen], for a row with no item) and the comparison
 * ([CompareWeaponsScreen]). All sit in the nested graph [EquipmentRoutes.group], whose back-stack entry holds the group's one
 * [EquipmentScreenSource] ([rememberEquipmentSource]); an item's equipment page opened above them reads the same one.
 */
fun NavGraphBuilder.equipmentTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = EquipmentRoutes.group, startDestination = EquipmentRoutes.hub) {
        composable(EquipmentRoutes.hub) { EquipmentRootScreen(deps(ShellTab.Checklists)) }
        composable(
            EquipmentRoutes.listPattern,
            arguments = listOf(navArgument(EquipmentRoutes.COLLECTION) { type = NavType.StringType }),
        ) { entry ->
            EquipmentListScreen(
                deps(ShellTab.Checklists),
                EquipmentCollection.fromRaw(entry.arguments?.getString(EquipmentRoutes.COLLECTION).orEmpty()),
            )
        }
        composable(
            EquipmentRoutes.rowPattern,
            arguments = listOf(navArgument(EquipmentRoutes.ROW_ID) { type = NavType.StringType }),
        ) { entry ->
            EquipmentPageScreen(
                deps(ShellTab.Checklists),
                ShellTab.Checklists,
                EquipmentPageTarget.Row(entry.arguments?.getString(EquipmentRoutes.ROW_ID).orEmpty()),
            )
        }
        composable(EquipmentRoutes.compare) { CompareWeaponsScreen(deps(ShellTab.Checklists)) }
    }
}

/**
 * Equipment's routes on every tab: `equipment/item/{itemId}`, the item's equipment page ([EquipmentPageScreen]), whose
 * "Reward for" rows push `achievement/<id>` on the same [tab]. Registered once per graph.
 */
fun NavGraphBuilder.equipmentDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        EquipmentRoutes.itemPattern(tab),
        arguments = listOf(navArgument(EquipmentRoutes.ITEM_ID) { type = NavType.StringType }),
    ) { entry ->
        EquipmentPageScreen(
            deps(tab),
            tab,
            EquipmentPageTarget.Item(entry.arguments?.getString(EquipmentRoutes.ITEM_ID).orEmpty()),
        )
    }
}

/**
 * Where an Equipment screen group keeps its one [EquipmentScreenSource]: a [ViewModel] whose [viewModelScope] is the
 * source's scope, so the source's shared progress stops when the holder is cleared. The source follows the current
 * farm itself and keeps one `EquipmentProgress` per farm id (a day change or a context edit keeps it; a farm switch
 * makes the new farm's).
 *
 * The holder keeps the [CoopViewer] it was built with across an activity recreation: its reads are the farm's own
 * `CoopPlayers.viewedPlayer(farmId)` ([rememberCoopViewer], ASV-496), never the shell's flow.
 *
 * A load that throws (an unreadable table) is caught and logged, and [loadFailed] turns true, so the root draws its
 * failure row instead of crashing through [viewModelScope] (ASV-537, BACKLOG 13.4.3; Perfection's shape, ASV-448).
 */
internal class EquipmentSourceHolder(guideData: GuideData, store: FarmStore, viewer: CoopViewer) : ViewModel() {
    private val failed = MutableStateFlow(false)

    /** True once the tables failed to load; the group then never gets a source. */
    val loadFailed: StateFlow<Boolean> = failed.asStateFlow()

    /**
     * Null until the five tables, the achievements and the item names are read. Co-op (ASV-413): one source per viewed
     * player ([sourcePerPlayer]); its box asks [CoopViewer.playerAt] at write time.
     */
    val source: StateFlow<EquipmentScreenSource?> =
        viewer.sourcePerPlayer(
            viewModelScope,
            onFailure = { error ->
                Log.e(TAG, "Equipment tables failed to load", error)
                failed.value = true
            },
        ) { scope, player ->
            EquipmentScreenSource.load(guideData, store, scope, player, viewer.playerAt)
        }

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "equipment/source"

        private const val TAG = "EquipmentSource"
    }
}

/**
 * The Equipment screen group's one shared [EquipmentScreenSource] (null while it loads), as Books'
 * `rememberBooksSource` (DECISIONS A14). The holder lives in the back-stack entry of the nested graph
 * [EquipmentRoutes.group], so the root, a list and a page opened above them on the Checklists tab read and write through
 * the same source (one lock, one progress instance), Back reuses it, and popping the root clears the holder and cancels
 * the source's scope. Outside that graph (an item's equipment page on another tab, or a screen hosted alone in a test)
 * it lives in the calling screen's own entry.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberEquipmentSource(deps: ChecklistsDependencies): EquipmentScreenSource? =
    rememberEquipmentHolder(deps).source.collectAsState().value

/**
 * The group's [EquipmentSourceHolder] behind [rememberEquipmentSource], remembered as that says: the root reads
 * its source and its [EquipmentSourceHolder.loadFailed].
 */
@Composable
internal fun rememberEquipmentHolder(deps: ChecklistsDependencies): EquipmentSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "An Equipment screen needs a ViewModelStoreOwner" }
    val viewer = rememberCoopViewer()
    return remember(deps, local) {
        val owner = deps.backStackEntry(EquipmentRoutes.group) ?: local
        val factory = viewModelFactory { initializer { EquipmentSourceHolder(deps.guideData, deps.farmStore, viewer) } }
        ViewModelProvider.create(owner, factory)[EquipmentSourceHolder.KEY, EquipmentSourceHolder::class]
    }
}
