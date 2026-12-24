package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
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

/** One snapshot of a board's list: iOS `SpecialOrdersListViewModel` after `reload()`. */
data class SpecialOrdersListState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    /** The board's orders, in-game order. */
    val rows: List<QuestsRow> = emptyList(),
    val visibleRows: List<QuestsRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Town special orders, 3 of 18". */
    val progress: StardewPlankForm.Progress? = null,
    /** The board's orders under way. */
    val activeCards: List<ActiveOrderCard> = emptyList(),
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
)

/**
 * One board's special-order checklist with that board's orders under way pinned over it (iOS
 * `SpecialOrdersListViewModel`, `QuestsViewModels.swift:119-202`). Saved choices under [listId]. An order's box and a
 * card's "Complete" are check-offs; "Remove" is an edit.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SpecialOrdersListModel(
    val board: SpecialOrderBoard,
    private val source: QuestsSource,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    /** "Town special orders": the bar title and the progress plank. */
    val screenName: String = QuestsStrings.boardList(board)

    val placeholder: String get() = placeholder(board)

    val search = MutableStateFlow("")

    private val reads = MutableStateFlow(0)

    val menu: ListDisplayOptionsMenu =
        trackerMenu(listId = listId(board), store = displayOptions, rows = { state.value.rows })

    var openDetail: ((String) -> Unit)? = null

    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<SpecialOrdersListState> =
        combine(reads.flatMapLatest { source.catalogs() }, menu.options, search) { catalog, options, text ->
            state(board, catalog, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, SpecialOrdersListState())

    /** An order's box: a check-off, only when the order has a box on a fresh read. Then re-read. */
    suspend fun toggle(id: String) = written { progress, catalog -> catalog.toggleOrder(progress, id) }

    suspend fun complete(id: String) =
        written { progress, catalog -> QuestsListModel.completeOrder(progress, catalog, id) }

    suspend fun remove(id: String) = written { progress, catalog -> QuestsListModel.removeOrder(progress, catalog, id) }

    fun open(id: String) {
        openDetail?.invoke(id)
    }

    fun open(row: QuestItemRow) {
        row.itemId?.let { openItem?.invoke(it) }
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    private suspend fun written(action: suspend (QuestsProgress, QuestsCatalog) -> Unit) {
        source.write(action)
        reads.value += 1
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R17). */
        fun listId(board: SpecialOrderBoard): String = when (board) {
            SpecialOrderBoard.TOWN -> "quests.townOrders"
            SpecialOrderBoard.QI -> "quests.qiOrders"
        }

        fun placeholder(board: SpecialOrderBoard): String = when (board) {
            SpecialOrderBoard.TOWN -> tr("Search special orders")
            SpecialOrderBoard.QI -> tr("Search Qi orders")
        }

        fun state(
            board: SpecialOrderBoard,
            catalog: QuestsCatalog,
            options: ListDisplayOptions,
            searchText: String,
        ): SpecialOrdersListState {
            val rows = catalog.orderRows(board)
            val rules = TrackerListRules(options)
            return SpecialOrdersListState(
                isLoaded = true,
                rows = rows,
                visibleRows = rules.visibleRows(rows, searchText),
                emptyState = rules.emptyState(rows, searchText),
                progress = TrackerListRules.progress(rows, QuestsStrings.boardList(board)),
                activeCards = catalog.activeCards(board),
                options = options,
                search = searchText,
            )
        }
    }
}
