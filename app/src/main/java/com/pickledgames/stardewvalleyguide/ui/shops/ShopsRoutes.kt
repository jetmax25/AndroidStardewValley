package com.pickledgames.stardewvalleyguide.ui.shops

import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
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
import com.pickledgames.stardewvalleyguide.shops.ShopStockModel
import com.pickledgames.stardewvalleyguide.shops.ShopTime
import com.pickledgames.stardewvalleyguide.shops.ShopsCenter
import com.pickledgames.stardewvalleyguide.shops.ShopsListModel
import com.pickledgames.stardewvalleyguide.shops.ShopsTables
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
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
 * and the cart's items here; ASV-514 draws a shop's page, opened from the list at its picked time (iOS
 * `makeStock(shopID:time:)`, `ShopsFeature.swift:84-107`) and from search at 9:00 AM (`AppShellCoordinator.swift:2214`).
 */

/** Shops' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object ShopsRoutes {
    const val ID: String = "id"

    /** The shop page's optional time (HHMM) query key and argument. Part of a route: never change it. */
    const val TIME: String = "time"

    /** The Shops list, on [tab]. */
    fun shops(tab: ShellTab): String = "${tab.route}/shops"

    /** The shop [id] (`Shops.json`, a search result's id without `shop:`), its stock at 9:00 AM, on [tab]. */
    fun shop(tab: ShellTab, id: String): String = "${tab.route}/shop/${Uri.encode(id)}"

    /**
     * The shop [id]'s stock with its status at [time] (HHMM, the Shops list's picked time), on [tab]: the same
     * destination as [shop], its optional `time` argument given. The default time (9:00 AM) is written as no argument,
     * so the route reads the same as a search result's.
     */
    fun shop(tab: ShellTab, id: String, time: Int): String =
        if (time == ShopTime.DEFAULT_TIME) shop(tab, id) else "${shop(tab, id)}?$TIME=$time"

    /** The open bundle items the Traveling Cart can sell (the alert's row), on [tab]. */
    fun cartItems(tab: ShellTab): String = "${tab.route}/shops/cartItems"

    internal fun shopPattern(tab: ShellTab): String = "${tab.route}/shop/{$ID}?$TIME={$TIME}"

    /**
     * The time a shop route's arguments name: its `time` when it is a stop of the picker ([ShopTime.pickerValues], the
     * only times the list can pass), else 9:00 AM ([ShopTime.DEFAULT_TIME]): a crafted route's "abc" or "9999" reads as
     * a search result's.
     */
    internal fun time(arguments: Bundle?): Int =
        arguments?.getString(TIME)?.toIntOrNull()?.takeIf { it in ShopTime.pickerValues } ?: ShopTime.DEFAULT_TIME
}

/**
 * `shops`, `shop/{id}?time={time}` and `shops/cartItems` on [tab]. iOS mounts no co-op chrome on any Shops screen
 * (`makeShopsScreen` is not `coopScoped`: the screens take no tracker).
 */
fun NavGraphBuilder.shopsDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    composable(ShopsRoutes.shops(tab)) {
        ShopsListDestination(deps(tab), tab)
    }
    composable(
        ShopsRoutes.shopPattern(tab),
        arguments = listOf(
            navArgument(ShopsRoutes.ID) { type = NavType.StringType },
            navArgument(ShopsRoutes.TIME) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    ) { entry ->
        val id = entry.arguments?.getString(ShopsRoutes.ID).orEmpty()
        ShopStockDestination(deps(tab), tab, shopId = id, time = ShopsRoutes.time(entry.arguments))
    }
    composable(ShopsRoutes.cartItems(tab)) {
        CartItemsDestination(deps(tab))
    }
}

/**
 * The Shops list over the entry's [ShopsListHolder]: on `shops`, and in place of a shop's page whose id the tables no
 * longer hold ([ShopStockDestination]). A row opens its shop at the list's picked time (iOS
 * `makeStock(shopID:time: viewModel?.time)`, `ShopsFeature.swift:84-87`).
 *
 * The time is kept in the screen's saved state from the model's [ShopsListModel.time] and handed back as the model's
 * `initialTime` when the entry's holder is rebuilt (A13; never a store, gate G4); the search text is saved state too.
 * The row's and the alert's openers are set from composition and cleared on dispose (A22).
 */
@Composable
private fun ShopsListDestination(deps: ExploreDependencies, tab: ShellTab) {
    var search by rememberSaveable { mutableStateOf("") }
    val loaded = rememberShopsListLoaded(deps)
    val model = loaded?.model
    val push by rememberUpdatedState(deps.push)
    if (model != null) {
        DisposableEffect(model, tab) {
            model.openStockHandler = { id -> push(ShopsRoutes.shop(tab, id, model.time.value)) }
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
 * The Shops list's loaded model from the [LocalViewModelStoreOwner]'s [ShopsListHolder]; null while the tables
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

/** What the Shops list reads once loaded (after [ShopsTables.load], a suspend call): the list's model. */
internal class ShopsListLoaded(val model: ShopsListModel)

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
        emit(ShopsListLoaded(model))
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
 * `shop/{id}?time={time}`: the shop's page over the entry's [ShopStockHolder], or, for an id the tables no longer hold,
 * the Shops list in place, as iOS falls back to Shops when `makeStock` returns nil (`AppShellCoordinator.swift:
 * 2211-2216`; sprint-7a LANES rule 16). The page's background alone while the tables load. A row's item opens the item
 * page on the same tab ([ExploreDependencies.openItem]), the opener set from composition and cleared on dispose (A22).
 */
@Composable
private fun ShopStockDestination(deps: ExploreDependencies, tab: ShellTab, shopId: String, time: Int) {
    val loaded = rememberShopStockLoaded(deps, shopId, time)
    if (loaded == null) {
        Box(Modifier.fillMaxSize().stardewBackground())
        return
    }
    val model = loaded.model
    if (model == null) {
        ShopsListDestination(deps, tab)
        return
    }
    val openItem by rememberUpdatedState(deps.openItem)
    DisposableEffect(model) {
        model.openItemHandler = { id -> openItem(id) }
        onDispose { model.openItemHandler = null }
    }
    ShopStockScreen(model, farmName = rememberShellFarmName())
}

/**
 * A shop's page from the [LocalViewModelStoreOwner]'s [ShopStockHolder]; null while the tables load, a null model for
 * an id they do not hold. The search text is kept in the screen's saved state from the model's [ShopStockModel.search]
 * and handed back when the owner has no holder yet (the saved state restored after the process was recreated: A13);
 * the time comes back with the route's own argument.
 */
@Composable
internal fun rememberShopStockLoaded(deps: ExploreDependencies, shopId: String, time: Int): ShopStockLoaded? {
    var savedSearch by rememberSaveable { mutableStateOf("") }
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "A shop's page needs a ViewModelStoreOwner" }
    val holder = remember(deps.guideData, deps.farmStore, deps.listDisplayOptions, owner) {
        val factory = viewModelFactory {
            initializer {
                ShopStockHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions, shopId, time, savedSearch)
            }
        }
        ViewModelProvider.create(owner, factory)[ShopStockHolder.KEY, ShopStockHolder::class]
    }
    val loaded by holder.loaded.collectAsState()
    val model = loaded?.model
    if (model != null) {
        LaunchedEffect(model) { model.search.collect { savedSearch = it } }
    }
    return loaded
}

/** What a shop's page reads once loaded: its model, null when the tables hold no shop of that id. */
internal class ShopStockLoaded(val model: ShopStockModel?)

/**
 * Where a shop's page keeps its [ShopStockModel]: a [ViewModel] on the page's own back-stack entry (A22), whose
 * [viewModelScope] is the model's scope, so a tab switch or Back from an item keeps the search, the sort and the
 * scroll. The tables load first (no Shops list model is built), then the page's model is built at [time] over the
 * store's current farm (it follows a farm switch and keys its Center on the farm id, A13) and the production Center.
 */
internal class ShopStockHolder(
    guideData: GuideData,
    store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
    shopId: String,
    time: Int,
    initialSearch: String,
) : ViewModel() {
    /** Null while the tables load. */
    val loaded: StateFlow<ShopStockLoaded?> = flow {
        val tables = ShopsTables.load(guideData)
        val graph = guideData.itemGraph()
        val model = ShopStockModel.of(
            shopId = shopId,
            time = time,
            tables = tables,
            itemName = { graph.item(it)?.name },
            store = store,
            center = ShopsCenter(CommunityCenterRooms(store, guideData)),
            displayOptions = displayOptions,
            scope = viewModelScope,
        )
        model?.search?.value = initialSearch
        emit(ShopStockLoaded(model))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "shops/stock"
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
