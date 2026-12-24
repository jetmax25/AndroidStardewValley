package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerSection
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import com.pickledgames.stardewvalleyguide.ui.design.trackerResolve
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

/** One snapshot of a shop's page: iOS `ShopStockViewModel` after `reload()`, plus `visibleRows` and `facts`. */
data class ShopStockState(
    /** False until the current farm and its Center have been read once: the page draws only its header. */
    val isLoaded: Boolean = false,
    /** The farm the page was read on; null with no farm (the new-farm default day is used). */
    val farmId: Long? = null,
    /** The shop's status at the page's time on the farm's day; null until loaded. */
    val status: ShopStatus? = null,
    /** Every stock row, in the table's order. */
    val rows: List<ShopStockRow> = emptyList(),
    /** [rows] as the search, "Relevant now" and the sort leave them. */
    val visibleRows: List<ShopStockRow> = emptyList(),
    val sections: List<TrackerSection<ShopStockRow>> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** The facts card, one line each ([ShopStockModel.facts]); "" until loaded. */
    val facts: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
)

/**
 * One shop's page: one facts card (owner, place, hours, open days, status at [time], notes), then its stock on the
 * tracker list with no boxes, in-game or A–Z; "Relevant now" (on by default) hides what is out of season for the farm.
 * iOS `ShopStockViewModel` (`ShopsViewModels.swift:112-193` at `034ccf35`) without the view.
 *
 * - List id [LIST_ID], placeholder [PLACEHOLDER]: one entry for every shop (the id names the list, not the shop), so
 *   the sort and "Relevant now" carry from shop to shop. No "Completed" section. Nothing here writes the tracker.
 * - The farm's day and its Center are re-read on every change of the current farm; the Center is keyed on the farm id
 *   (A13), and a state is built only from a farm and the Center read for that same farm.
 * - A row's item opens through the host's [openItemHandler] ([openItem]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopStockModel internal constructor(
    val shop: Shop,
    /** The time (HHMM) the status is read at: the list's picked time, never saved. */
    val time: Int,
    private val tables: ShopsTables,
    private val itemName: (String) -> String?,
    /** The current farm, re-emitted on every change; null with no farm. */
    farm: Flow<StoredFarm?>,
    /** Whether a farm's Community Center is restored, following its check-offs ([ShopsCenter.restored]). */
    ccRestored: (StoredFarm) -> Flow<Boolean>,
    displayOptions: ListDisplayOptionsStore,
    /** The page's own scope (A14): the state is collected there. */
    scope: CoroutineScope,
) {
    val title: String get() = shop.name

    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Sort, then "Relevant now" while some row has a season; no "Completed" (saved under [LIST_ID]). */
    val menu: ListDisplayOptionsMenu = trackerMenu(
        listId = LIST_ID,
        store = displayOptions,
        rows = { state.value.rows },
        showsCompletedSection = false,
    )

    /** Where the host opens an item's detail (iOS `dependencies.openItem`). */
    var openItemHandler: ((String) -> Unit)? = null

    val state: StateFlow<ShopStockState>

    init {
        val center = farm
            .distinctUntilChangedBy { it?.id }
            .flatMapLatest { stored -> (stored?.let(ccRestored) ?: flowOf(false)).map { stored?.id to it } }
        state = combine(farm, center, menu.options, search) { stored, (centerFarmId, restored), options, text ->
            if (stored?.id != centerFarmId) {
                null
            } else {
                state(stored?.id, stored?.context ?: FarmContext.NEW_FARM_DEFAULT, restored, options, text)
            }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, ShopStockState())
    }

    /** The facts card as last read: "" until loaded. */
    val facts: String get() = state.value.facts

    /** The rows the list shows now, in order (search, "Relevant now", sort). */
    val visibleRows: List<ShopStockRow> get() = state.value.visibleRows

    /** A row's item: the item's detail through the host. */
    fun openItem(itemId: String) {
        openItemHandler?.invoke(itemId)
    }

    /** The empty state's way out: a display-choice change or clearing the search, never a write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    private fun state(
        farmId: Long?,
        context: FarmContext,
        ccRestored: Boolean,
        options: ListDisplayOptions,
        searchText: String,
    ): ShopStockState {
        val catalog = ShopsCatalog(tables, itemName, context, ccRestored)
        val status = catalog.status(shop, time)
        val rows = catalog.stockRows(shop)
        val rules = TrackerListRules(options)
        return ShopStockState(
            isLoaded = true,
            farmId = farmId,
            status = status,
            rows = rows,
            visibleRows = rules.visibleRows(rows, searchText),
            sections = rules.sections(rows, searchText),
            emptyState = rules.emptyState(rows, searchText),
            facts = facts(shop, tables, time, status),
            options = options,
            search = searchText,
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R17). */
        const val LIST_ID: String = "shops.stock"

        val PLACEHOLDER: String get() = tr("Search stock")

        val NO_STOCK_TEXT: String get() = tr("The app lists none of this shop's stock.")

        val ROTATING_STOCK_TEXT: String get() = tr("Part of the stock changes from day to day and is not listed.")

        /**
         * The page of shop [shopId] at [time], or null when the tables hold no such shop (iOS `init?`). [itemName] is
         * the item graph's name for an id (null: the graph does not know it).
         */
        fun of(
            shopId: String,
            time: Int = ShopTime.DEFAULT_TIME,
            tables: ShopsTables,
            itemName: (String) -> String?,
            farm: Flow<StoredFarm?>,
            ccRestored: (StoredFarm) -> Flow<Boolean>,
            displayOptions: ListDisplayOptionsStore,
            scope: CoroutineScope,
        ): ShopStockModel? {
            val shop = tables.shop(shopId) ?: return null
            return ShopStockModel(shop, time, tables, itemName, farm, ccRestored, displayOptions, scope)
        }

        /** [of] over the store's current farm and [center]'s restored state. */
        fun of(
            shopId: String,
            time: Int = ShopTime.DEFAULT_TIME,
            tables: ShopsTables,
            itemName: (String) -> String?,
            store: FarmStore,
            center: ShopsCenter,
            displayOptions: ListDisplayOptionsStore,
            scope: CoroutineScope,
        ): ShopStockModel? =
            of(shopId, time, tables, itemName, store.currentFarm(), center::restored, displayOptions, scope)

        /**
         * The facts card, one line each, joined by newline (iOS `facts`): who and where, hours, open days, the status
         * at [time], then the closure's note, the shop's note, that part of the stock rotates (when it lists some),
         * and the no-stock line (when it lists none).
         */
        fun facts(shop: Shop, tables: ShopsTables, time: Int, status: ShopStatus): String {
            val closure = tables.closures.firstOrNull { it.id == shop.id }
            val days = tables.openWeekdays[shop.id] ?: FarmWeekday.entries
            val lines = mutableListOf(
                tr("Run by %@, %@", shop.ownerName, shop.location),
                tr("Hours: %@ to %@", ShopTime.text(shop.open), ShopTime.text(shop.close)),
                // A key of its own: iOS's "Open %@" is the verb ("to open"). `%1$@` keeps the two apart and reads the same.
                tr("Open %1\$@", ShopsText.days(days)),
                tr("At %@: %@", ShopTime.text(time), status.text),
            )
            closure?.note?.let(lines::add)
            shop.note?.let(lines::add)
            if (shop.stockRotates && shop.stock.isNotEmpty()) lines += ROTATING_STOCK_TEXT
            if (shop.stock.isEmpty()) lines += NO_STOCK_TEXT
            return lines.joinToString("\n")
        }
    }
}
