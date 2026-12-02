package com.pickledgames.stardewvalleyguide.equipment

import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerSection
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import com.pickledgames.stardewvalleyguide.ui.design.trackerResolve
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** One snapshot of a collection's list: iOS `EquipmentListViewModel` after `reload()`. */
data class EquipmentListState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    /** Every row of the collection, in the wiki page's order. */
    val rows: List<EquipmentRow> = emptyList(),
    /** [rows] as the search and the saved choices (hide-completed, Relevant now, sort) leave them. */
    val visibleRows: List<EquipmentRow> = emptyList(),
    /** Weapons: Swords, Daggers, Clubs, Slingshots; the other collections one unnamed section. */
    val sections: List<TrackerSection<EquipmentRow>> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Weapons, 3 of 62": the collection's title over its owned rows (iOS `progressTitle: collection.title`). */
    val progress: StardewPlankForm.Progress? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    fun row(id: String): EquipmentRow? = rows.firstOrNull { it.id == id }
}

/**
 * One collection's tracker (iOS `EquipmentListViewModel`, `EquipmentViewModels.swift:50-121`), in the wiki page's
 * order. Saved under [listId] (`equipment.<collection>`, R24): sort, show-completed and "Relevant now", offered while a
 * row is gated (island-only rows, trinkets). The only store write is the box ([toggle], a check-off), which does
 * nothing on a row the farm cannot have yet. A row opens its item through [openItem] when an Items row has it, else
 * its page through [openDetail].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EquipmentListModel(
    val collection: EquipmentCollection,
    private val source: EquipmentScreenSource,
    displayOptions: ListDisplayOptionsStore,
    /** The screen's scope: the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([placeholder]). */
    val search = MutableStateFlow("")

    /** Bumped after each write: the list then makes a fresh read, as iOS `reload()`. */
    private val reads = MutableStateFlow(0)

    /** Sort, Completed, then "Relevant now" while a row is gated (saved under [listId]). */
    val menu: ListDisplayOptionsMenu = trackerMenu(
        listId = collection.listId,
        store = displayOptions,
        rows = { state.value.rows },
    )

    /** Where the host opens an item's detail (a row whose item resolves). */
    var openItem: ((String) -> Unit)? = null

    /** Where the host pushes a row's own page (a row with no item, a name several items share). */
    var openDetail: ((String) -> Unit)? = null

    /** Frozen once shipped (R24). */
    val listId: String get() = collection.listId

    /** Frozen once shipped (R24). */
    val placeholder: String get() = collection.placeholder

    val state: StateFlow<EquipmentListState> =
        combine(reads.flatMapLatest { source.states() }, menu.options, search) { farm, options, text ->
            state(source.catalog, collection, farm, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, EquipmentListState())

    /**
     * The row's box: the owned flag, a check-off (the only write). A row the farm cannot have yet, or an id outside
     * this collection, does nothing (iOS `toggle`, `EquipmentViewModels.swift:105-109`). Then re-read.
     */
    suspend fun toggle(id: String) {
        source.toggle(id, collection)
        reads.value += 1
    }

    /** The row's own tap: its item's detail, else its page (iOS `open`, `EquipmentViewModels.swift:112-120`). */
    fun open(id: String) {
        val entry = source.catalog.entries(collection).firstOrNull { it.id == id } ?: return
        val itemId = entry.itemId
        if (itemId != null && source.catalog.hasItem(itemId)) {
            openItem?.invoke(itemId)
        } else {
            openDetail?.invoke(id)
        }
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    companion object {
        /** The list as [farm], [options] and [searchText] leave it: iOS `reload()` plus `visibleRows`. */
        fun state(
            catalog: EquipmentCatalog,
            collection: EquipmentCollection,
            farm: EquipmentFarmState,
            options: ListDisplayOptions,
            searchText: String,
        ): EquipmentListState {
            val rows = catalog.rows(collection, farm)
            val rules = TrackerListRules(options)
            return EquipmentListState(
                isLoaded = true,
                rows = rows,
                visibleRows = rules.visibleRows(rows, searchText),
                sections = rules.sections(rows, searchText),
                emptyState = rules.emptyState(rows, searchText),
                progress = TrackerListRules.progress(rows, collection.title),
                options = options,
                search = searchText,
            )
        }
    }
}
