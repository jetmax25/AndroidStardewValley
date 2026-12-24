package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

// ASV-512: the Traveling Cart alert's items. iOS `CartItemsViewModel` (`ShopsViewModels.swift:195-233` at `034ccf35`).

/** One snapshot of the cart's items page. */
data class CartItemsState(
    /** False until the current farm and its Center have been read once. */
    val isLoaded: Boolean = false,
    val farmId: Long? = null,
    /** The alert's items, each naming its bundle, whatever the day. */
    val lines: List<CartItemsModel.Line> = emptyList(),
    /** Whether the farm has Remixed Bundles on (the page then shows [TravelingCartAlert.REMIX_NOTE]). */
    val isRemixed: Boolean = false,
)

/**
 * The Traveling Cart alert's items: each names its bundle; one whose name the item graph knows opens its detail. A
 * plain list: no search, no saved choices, no boxes. Re-read on every change of the current farm and every check-off;
 * the rooms are keyed on the farm id, and a state is built only from a farm and the rooms read for that same farm.
 * Nothing here writes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CartItemsModel(
    /** The item graph's id for an item name, null when it does not know it (iOS `items.item(named:)?.id`). */
    private val itemIdNamed: (String) -> String?,
    farm: Flow<StoredFarm?>,
    /** A farm's standard Community Center rooms, following its check-offs ([ShopsCenter.standardRooms]). */
    standardRooms: (StoredFarm) -> Flow<List<CcRoom>>,
    scope: CoroutineScope,
) {
    /** One item the cart can sell: [itemId] is null when the item graph does not know [name] (drawn as text). */
    data class Line(val id: String, val name: String, val bundleName: String, val itemId: String?)

    /** Where the host opens an item's detail (iOS `dependencies.openItem`). */
    var openItemHandler: ((String) -> Unit)? = null

    val state: StateFlow<CartItemsState>

    init {
        val rooms = farm
            .distinctUntilChangedBy { it?.id }
            .flatMapLatest<StoredFarm?, Pair<Long?, List<CcRoom>>> { stored ->
                if (stored == null) flowOf(null to emptyList()) else standardRooms(stored).map { stored.id to it }
            }
        state = combine(farm, rooms) { stored, (roomsFarmId, read) ->
            if (stored?.id != roomsFarmId) {
                null
            } else {
                val context = stored?.context ?: FarmContext.NEW_FARM_DEFAULT
                CartItemsState(
                    isLoaded = true,
                    farmId = stored?.id,
                    lines = TravelingCartAlert.openItems(context.season, CartBundle.from(read)).map { item ->
                        Line(item.id, item.name, item.bundleName, itemIdNamed(item.name))
                    },
                    isRemixed = context.remixedBundles,
                )
            }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, CartItemsState())
    }

    val lines: List<Line> get() = state.value.lines

    /** A line's tap: the item's detail, only when the item graph knows it. */
    fun open(line: Line) {
        val id = line.itemId ?: return
        openItemHandler?.invoke(id)
    }

    companion object {
        val EMPTY_TEXT: String get() = tr("No open bundle item out of season is flagged for the Traveling Cart.")

        /** The page over the store's current farm and [center]'s standard rooms. */
        fun of(
            itemIdNamed: (String) -> String?,
            store: FarmStore,
            center: ShopsCenter,
            scope: CoroutineScope,
        ): CartItemsModel = CartItemsModel(itemIdNamed, store.currentFarm(), center::standardRooms, scope)
    }
}
