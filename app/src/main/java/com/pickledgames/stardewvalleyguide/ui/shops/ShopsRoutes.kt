package com.pickledgames.stardewvalleyguide.ui.shops

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.shops.CartItemsModel
import com.pickledgames.stardewvalleyguide.shops.CartItemsState
import com.pickledgames.stardewvalleyguide.shops.ShopTime
import com.pickledgames.stardewvalleyguide.shops.ShopsCenter
import com.pickledgames.stardewvalleyguide.shops.ShopsListModel
import com.pickledgames.stardewvalleyguide.shops.ShopsTables
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Shops' routes (ASV-500; iOS the Explore hub's "Shops" row, `makeShopsScreen`, `AppShellCoordinator.swift:881-883`,
 * the cart's items, `ShopsFeature.swift:93-95` `openCartItems`, and a shop search result, `:2211-2215`). Registered on
 * every tab's graph by `exploreDestinations`, so search pushes a shop on the searched tab. ASV-513 draws the Shops list
 * and the cart's items here; ASV-514 draws a shop's page.
 */

/** Shops' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object ShopsRoutes {
    const val ID: String = "id"

    /** The Shops list, on [tab]. */
    fun shops(tab: ShellTab): String = "${tab.route}/shops"

    /** The shop [id] (`Shops.json`, a search result's id without `shop:`), its stock, on [tab]. */
    fun shop(tab: ShellTab, id: String): String = "${tab.route}/shop/${Uri.encode(id)}"

    /** The open bundle items the Traveling Cart can sell (the alert's row), on [tab]. */
    fun cartItems(tab: ShellTab): String = "${tab.route}/shops/cartItems"

    internal fun shopPattern(tab: ShellTab): String = "${tab.route}/shop/{$ID}"
}

/**
 * `shops`, `shop/{id}` and `shops/cartItems` on [tab]. iOS mounts no co-op chrome on any Shops screen
 * (`makeShopsScreen` is not `coopScoped`: the screens take no tracker).
 */
fun NavGraphBuilder.shopsDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    composable(ShopsRoutes.shops(tab)) {
        ShopsListDestination(deps(tab), tab)
    }
    composable(
        ShopsRoutes.shopPattern(tab),
        arguments = listOf(navArgument(ShopsRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        val id = entry.arguments?.getString(ShopsRoutes.ID).orEmpty()
        ShopsListDestination(deps(tab), tab, shopId = id)
    }
    composable(ShopsRoutes.cartItems(tab)) {
        CartItemsDestination(deps(tab))
    }
}

/**
 * The Shops list over the entry's [ShopsListHolder]. On `shop/{id}` ([shopId] given), an id the tables hold is the
 * shop's page (Coming soon until ASV-514); one they no longer hold draws the Shops list in place, as iOS falls back
 * to Shops when `makeStock` returns nil (`AppShellCoordinator.swift:2211-2216`).
 *
 * The time is kept in the screen's saved state from the model's [ShopsListModel.time] and handed back as the model's
 * `initialTime` when the entry's holder is rebuilt (A13; never a store, gate G4); the search text is saved state too.
 * The row's and the alert's openers are set from composition and cleared on dispose (A22).
 */
@Composable
private fun ShopsListDestination(deps: ExploreDependencies, tab: ShellTab, shopId: String? = null) {
    var search by rememberSaveable { mutableStateOf("") }
    val loaded = rememberShopsListLoaded(deps)
    val model = loaded?.model
    if (shopId != null && loaded?.tables?.shops?.any { it.id == shopId } == true) {
        ComingSoonScreen(feature = ExploreHubRoute.Shops.title)
        return
    }
    val push by rememberUpdatedState(deps.push)
    if (model != null) {
        DisposableEffect(model, tab) {
            model.openStockHandler = { id -> push(ShopsRoutes.shop(tab, id)) }
            model.openCartItemsHandler = { push(ShopsRoutes.cartItems(tab)) }
            onDispose {
                model.openStockHandler = null
                model.openCartItemsHandler = null
            }
        }
    }
    ShopsListScreen(
        model = model,
        farmName = rememberShellFarmName(),
        search = search,
        onSearchChange = { search = it },
    )
}

/**
 * The Shops list's loaded tables and model from the [LocalViewModelStoreOwner]'s [ShopsListHolder]; null while they
 * load. The picked time is kept in the screen's saved state from the model's [ShopsListModel.time] and handed back as
 * `initialTime` when the owner has no holder yet (the saved state restored after the process was recreated: A13; never
 * a store, gate G4).
 */
@Composable
internal fun rememberShopsListLoaded(deps: ExploreDependencies): ShopsListLoaded? {
    var savedTime by rememberSaveable { mutableIntStateOf(ShopTime.DEFAULT_TIME) }
    val holder = rememberShopsListHolder(deps, initialTime = savedTime)
    val loaded by holder.loaded.collectAsState()
    val model = loaded?.model
    if (model != null) {
        LaunchedEffect(model) { model.time.collect { savedTime = it } }
    }
    return loaded
}

/** What the Shops list reads once loaded: the tables ([ShopsTables.load], a suspend call) and the list's model. */
internal class ShopsListLoaded(val tables: ShopsTables, val model: ShopsListModel)

/**
 * Where the Shops list keeps its [ShopsListModel]: a [ViewModel] on the screen's own back-stack entry (A22), whose
 * [viewModelScope] is the model's scope, so a tab switch or Back from a shop keeps the picked time, the sort and the
 * scroll. The tables load first, then the model is built over the store's current farm (it follows a farm switch and
 * keys its Center on the farm id, A13) and the production Center ([ShopsCenter] over [CommunityCenterRooms]).
 */
internal class ShopsListHolder(
    guideData: GuideData,
    store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
    initialTime: Int,
) : ViewModel() {
    /** Null while the tables load (the bar alone). */
    val loaded: StateFlow<ShopsListLoaded?> = flow {
        val tables = ShopsTables.load(guideData)
        val graph = guideData.itemGraph()
        val center = ShopsCenter(CommunityCenterRooms(store, guideData))
        val model = ShopsListModel.of(
            tables = tables,
            itemName = { graph.item(it)?.name },
            store = store,
            center = center,
            displayOptions = displayOptions,
            scope = viewModelScope,
            initialTime = initialTime,
        )
        emit(ShopsListLoaded(tables, model))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "shops/list"
    }
}

/**
 * The screen's [ShopsListHolder] in [LocalViewModelStoreOwner] (the screen's entry). The holder itself is remembered
 * once per screen (A14); [initialTime] is read only when the entry has no holder yet (a new visit, or the saved state
 * restored after the process was recreated).
 */
@Composable
private fun rememberShopsListHolder(deps: ExploreDependencies, initialTime: Int): ShopsListHolder {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The Shops list needs a ViewModelStoreOwner" }
    return remember(deps.guideData, deps.farmStore, deps.listDisplayOptions, owner) {
        val factory = viewModelFactory {
            initializer { ShopsListHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions, initialTime) }
        }
        ViewModelProvider.create(owner, factory)[ShopsListHolder.KEY, ShopsListHolder::class]
    }
}

/**
 * The cart's items over the entry's [CartItemsHolder]; a known item's row opens the item page on the same tab
 * ([ExploreDependencies.openItem]), the opener set from composition and cleared on dispose (A22).
 */
@Composable
private fun CartItemsDestination(deps: ExploreDependencies) {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The cart's items need a ViewModelStoreOwner" }
    val holder = remember(deps.guideData, deps.farmStore, owner) {
        val factory = viewModelFactory { initializer { CartItemsHolder(deps.guideData, deps.farmStore) } }
        ViewModelProvider.create(owner, factory)[CartItemsHolder.KEY, CartItemsHolder::class]
    }
    val loaded by holder.loaded.collectAsState()
    val current = loaded
    if (current == null) {
        CartItemsScreen(CartItemsState(), graph = null, onOpen = {})
        return
    }
    val model = current.model
    val openItem by rememberUpdatedState(deps.openItem)
    DisposableEffect(model) {
        model.openItemHandler = { id -> openItem(id) }
        onDispose { model.openItemHandler = null }
    }
    val state by model.state.collectAsState()
    CartItemsScreen(state, current.graph, onOpen = model::open)
}

/** What the cart's items read once loaded: the item graph (names to ids, sprites) and the page's model. */
internal class CartItemsLoaded(val graph: ItemGraph, val model: CartItemsModel)

/**
 * Where the cart's items keep their [CartItemsModel]: a [ViewModel] on the page's own back-stack entry (A22), whose
 * [viewModelScope] is the model's scope; the model follows the store's current farm and its check-offs.
 */
internal class CartItemsHolder(guideData: GuideData, store: FarmStore) : ViewModel() {
    /** Null while the item graph loads (the bar alone). */
    val loaded: StateFlow<CartItemsLoaded?> = flow {
        val graph = guideData.itemGraph()
        val center = ShopsCenter(CommunityCenterRooms(store, guideData))
        emit(CartItemsLoaded(graph, CartItemsModel.of({ graph.itemNamed(it)?.id }, store, center, viewModelScope)))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "shops/cartItems"
    }
}
