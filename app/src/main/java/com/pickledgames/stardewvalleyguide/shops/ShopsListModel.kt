package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

// ASV-512: the shops list. iOS `ShopsListViewModel` (`ShopsViewModels.swift:7-110` at `034ccf35`) and its
// `ShopsFarmObserver` (`ShopsFeature.swift:116-130`, a reload on every farm change) as flows.

/** One snapshot of the shops list: iOS `ShopsListViewModel` after `reload()`, plus `visibleRows`. */
data class ShopsListState(
    /** False until the current farm and its Center have been read once: the list draws only its header. */
    val isLoaded: Boolean = false,
    /** The farm the list was read on; null with no farm (the new-farm default day is used). */
    val farmId: Long? = null,
    /** The picked time (HHMM): session only, never saved. */
    val time: Int = ShopTime.DEFAULT_TIME,
    /** One row per shop, in the table's order, each with its status at [time] on the farm's day. */
    val rows: List<ShopRow> = emptyList(),
    /** [rows] as the search and the sort leave them. */
    val visibleRows: List<ShopRow> = emptyList(),
    /** The Traveling Cart's alert on the cart's days; null on any other day. */
    val cartAlert: TravelingCartAlert? = null,
    /** "Wednesday, Spring 3"; "" until loaded. */
    val dayLine: String = "",
    /** "Time: 9:00 AM". */
    val timeText: String = ShopsListModel.timeText(ShopTime.DEFAULT_TIME),
    val canStepEarlier: Boolean = true,
    val canStepLater: Boolean = true,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
)

/**
 * The shops list: one row per shop on the tracker list with no boxes, each reading its status at the picked time on the
 * farm's day; the header holds the day, the time picker and, on the cart's days, the Traveling Cart alert. iOS
 * `ShopsListViewModel` without the view.
 *
 * - List id [LIST_ID], placeholder [PLACEHOLDER]. Saved: the sort only; no "Completed" section, no extras.
 * - The time picker ([stepTime]) is model state only: 6:00 AM to 2:00 AM in 30-minute steps, [initialTime] on open
 *   (9:00 AM), saved nowhere (gate G4). The screen keeps it across a rotation with `rememberSaveable` (A13).
 * - The farm's day, its Center (restored, for the statuses) and its standard rooms (for the alert) are re-read on every
 *   change of the current farm and every check-off. The Center is keyed on the farm id (A13), and a state is built only
 *   from a farm and the Center read for that same farm.
 * - A row opens its stock through [openStockHandler]; the alert's row opens the cart's items through
 *   [openCartItemsHandler]. Nothing here writes the tracker or the Center (iOS R21).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopsListModel(
    private val tables: ShopsTables,
    private val itemName: (String) -> String?,
    /** The current farm, re-emitted on every change; null with no farm. */
    farm: Flow<StoredFarm?>,
    /** Whether a farm's Community Center is restored, following its check-offs ([ShopsCenter.restored]). */
    ccRestored: (StoredFarm) -> Flow<Boolean>,
    /** A farm's standard Community Center rooms, following its check-offs ([ShopsCenter.standardRooms]). */
    standardRooms: (StoredFarm) -> Flow<List<CcRoom>>,
    displayOptions: ListDisplayOptionsStore,
    /** The list's scope (A14): the state is collected there. */
    scope: CoroutineScope,
    /** The picker's value on open: the screen's saved session value, else 9:00 AM. */
    initialTime: Int = ShopTime.DEFAULT_TIME,
) {
    private val timeState = MutableStateFlow(initialTime)

    /** The picked time (HHMM). Model state only: never saved. */
    val time: StateFlow<Int> = timeState.asStateFlow()

    /**
     * A search text the state's [ShopsListState.visibleRows] are filtered by. The Shops list screen does not feed it:
     * the tracker list filters its rows by the screen's own saved search text (ASV-513).
     */
    val search = MutableStateFlow("")

    /** Sort only: no "Completed", no "Relevant now" (a shop row has none), saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = trackerMenu(
        listId = LIST_ID,
        store = displayOptions,
        rows = { state.value.rows },
        showsCompletedSection = false,
    )

    /** Where the host pushes a shop's stock (iOS `openStock`). */
    var openStockHandler: ((String) -> Unit)? = null

    /** Where the host pushes the cart's bundle items (iOS `openCartItems`). */
    var openCartItemsHandler: (() -> Unit)? = null

    val state: StateFlow<ShopsListState>

    init {
        val center = farm
            .distinctUntilChangedBy { it?.id }
            .flatMapLatest { stored ->
                if (stored == null) {
                    flowOf(Center(null, false, emptyList()))
                } else {
                    combine(ccRestored(stored), standardRooms(stored)) { restored, rooms ->
                        Center(stored.id, restored, rooms)
                    }
                }
            }
        state = combine(farm, center, menu.options, search, timeState) { stored, read, options, text, time ->
            if (stored?.id != read.farmId) {
                null
            } else {
                state(stored?.id, stored?.context ?: FarmContext.NEW_FARM_DEFAULT, read, options, text, time)
            }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                ShopsListState(
                    time = initialTime,
                    timeText = timeText(initialTime),
                    canStepEarlier = initialTime > ShopTime.EARLIEST,
                    canStepLater = initialTime < ShopTime.LATEST,
                ),
            )
    }

    /** The rows in order under [search] and the sort; the screen draws its own filtered rows, not these. */
    val visibleRows: List<ShopRow> get() = state.value.visibleRows

    val cartAlert: TravelingCartAlert? get() = state.value.cartAlert

    val dayLine: String get() = state.value.dayLine

    val timeText: String get() = timeText(time.value)

    val canStepEarlier: Boolean get() = time.value > ShopTime.EARLIEST

    val canStepLater: Boolean get() = time.value < ShopTime.LATEST

    /** The picker: [steps] stops of 30 minutes, kept between 6:00 AM and 2:00 AM. A display choice: saves nothing. */
    fun stepTime(steps: Int) {
        timeState.value = ShopTime.stepped(timeState.value, steps)
    }

    /** A shop's status at the picked time, as last read; null for an id the list does not hold. */
    fun status(id: String): ShopStatus? = state.value.rows.firstOrNull { it.id == id }?.status

    /** The row's tap: the shop's stock. */
    fun open(id: String) {
        openStockHandler?.invoke(id)
    }

    /** The alert's row: the cart's bundle items. */
    fun openCart() {
        openCartItemsHandler?.invoke()
    }

    /** What one farm's Center read gives the list: [farmId] is the farm it was read for. */
    private data class Center(val farmId: Long?, val restored: Boolean, val rooms: List<CcRoom>)

    private fun state(
        farmId: Long?,
        context: FarmContext,
        center: Center,
        options: ListDisplayOptions,
        searchText: String,
        time: Int,
    ): ShopsListState {
        val catalog = ShopsCatalog(tables, itemName, context, center.restored)
        val rows = catalog.rows(time)
        val today = catalog.today
        return ShopsListState(
            isLoaded = true,
            farmId = farmId,
            time = time,
            rows = rows,
            visibleRows = TrackerListRules(options).visibleRows(rows, searchText),
            cartAlert = TravelingCartAlert.make(
                weekday = today.weekday,
                cartDays = tables.openWeekdays[CART_ID].orEmpty(),
                season = context.season,
                bundles = CartBundle.from(center.rooms),
                remixed = context.remixedBundles,
            ),
            dayLine = "${ShopsCalendar.name(today.weekday)}, ${ShopsText.season(today.season)} ${today.day}",
            timeText = timeText(time),
            canStepEarlier = time > ShopTime.EARLIEST,
            canStepLater = time < ShopTime.LATEST,
            options = options,
            search = searchText,
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R17). */
        const val LIST_ID: String = "shops"

        val PLACEHOLDER: String get() = tr("Search shops")

        val TIME_LABEL: String get() = trc("ShopsFeature", "Time")

        /** The alert's row title. */
        val CART_ITEMS_ROW_TITLE: String get() = tr("Bundle items the cart can sell")

        /** The Traveling Cart's shop id: its open weekdays are the alert's days. */
        const val CART_ID: String = "traveling-cart"

        /** "Time: 9:00 AM", the picker's visible label and its accessibility name. */
        fun timeText(time: Int): String = "$TIME_LABEL: ${ShopTime.text(time)}"

        /** The list over the store's current farm and [center] (its restored state and its standard rooms). */
        fun of(
            tables: ShopsTables,
            itemName: (String) -> String?,
            store: FarmStore,
            center: ShopsCenter,
            displayOptions: ListDisplayOptionsStore,
            scope: CoroutineScope,
            initialTime: Int = ShopTime.DEFAULT_TIME,
        ): ShopsListModel = ShopsListModel(
            tables, itemName, store.currentFarm(), center::restored, center::standardRooms, displayOptions, scope,
            initialTime,
        )
    }
}
