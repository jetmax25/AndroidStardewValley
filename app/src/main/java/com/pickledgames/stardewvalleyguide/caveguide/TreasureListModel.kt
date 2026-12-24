package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

// ASV-565: iOS `MinesTreasureViewModel` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/
// MinesListViewModels.swift:129-231` at `034ccf35`) without the view, English word for word.

/** One snapshot of the treasure list: iOS `MinesTreasureViewModel`'s published values after `reload()`. */
data class TreasureListState(
    /** False until the farm's Mines rows have been read once: the list draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    val rows: List<TreasureListModel.Row> = emptyList(),
    /** "All done" or "Nothing matches" when no chest is shown; null while one is. */
    val emptyState: ListEmptyState? = null,
    val search: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
)

/**
 * Every treasure floor of the floor table, reached or not, each checkable (collected) per farm (iOS
 * `MinesTreasureViewModel`). A floor deeper than the deepest floor says "Not reached yet". Sorted by floor (in-game) or
 * by the reward's name (A–Z); hide completed hides the collected chests. An unreached floor keeps its box, so a player
 * who corrects the deepest floor downwards does not lose a chest already ticked (iOS SVG-211's decision).
 *
 * Display choices are device-wide, saved under [LIST_ID]. [state] is one flow over [MinesProgress.observe], the menu's
 * options and [search]. The model is keyed on farm [farmId] (DECISIONS A13): a farm switch is a new model. `mines` is
 * shared, so the reads are the host's; [toggle] asks [player] at write time ([ChecklistPlayer.forWrite], A20).
 */
class TreasureListModel(
    private val tables: CaveGuideTables,
    store: FarmStore,
    /** The farm whose chests this list shows. */
    val farmId: Long,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    player: ChecklistPlayer = ChecklistPlayer.HOST,
    /** Opens an item's detail (iOS `dependencies.openItem`). */
    openItem: (String) -> Unit,
) {
    private val itemOpener = openItem

    /** One chest (iOS `Row`). */
    data class Row(
        val floor: Int,
        val itemId: String,
        val name: String,
        val isCollected: Boolean,
        val isReached: Boolean,
        /** Set when remixed mine rewards can put a different item in the chest. */
        val note: String?,
    ) {
        val id: Int get() = floor

        /** "Floor 10", or "Floor 110 · Not reached yet". */
        val subtitle: String get() = if (isReached) floorTitle(floor) else tr("Floor %@ · %@", floor, NOT_REACHED)
    }

    private val progress = MinesProgress(store, farmId, player)
    private val rows = MinesFloorRowBuilder(tables, monstersOpen = false)

    /** The search field's text ([PLACEHOLDER]): the reward's name or "Floor <n>". */
    val search = MutableStateFlow("")

    /** Sort (in-game / A–Z) and Completed, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(listId = LIST_ID, store = displayOptions)

    val state: StateFlow<TreasureListState> =
        combine(progress.observe(), menu.options, search, ::state)
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, TreasureListState())

    /** iOS `reload()`: every chest of the table, the search, hide completed, the sort, then the empty state. */
    private fun state(mines: MinesState, options: ListDisplayOptions, text: String): TreasureListState {
        val deepest = mines.deepestFloor
        val query = StardewListSearch(text)
        val all = tables.mines.floors.mapNotNull { floor ->
            floor.treasure?.let {
                Row(
                    floor = floor.floor,
                    itemId = it.itemId,
                    name = rows.name(it.itemId),
                    isCollected = floor.floor in mines.treasureCollected,
                    isReached = floor.floor <= deepest,
                    note = it.note,
                )
            }
        }
        val matching = all.filter { query.matches(it.name) || query.matches(floorTitle(it.floor)) }
        val shown = matching
            .filter { options.showCompleted || !it.isCollected }
            .sortedWith(
                if (options.sort == ListSort.ALPHABETICAL) compareBy({ it.name }, { it.floor }) else compareBy { it.floor },
            )
        val emptyState = if (shown.isEmpty()) {
            ListEmptyState.resolve(
                hidingCompleted = !options.showCompleted,
                matchesWithCompleted = matching.isNotEmpty(),
                filtersActive = query.isActive,
            )
        } else {
            null
        }
        return TreasureListState(true, shown, emptyState, text, options)
    }

    /** The empty-state row's way out: show the collected chests, or clear the search. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    /**
     * A check-off (iOS counts the treasure box through its wrapper): flips floor [floor]'s chest, the read and the write
     * in one transaction ([MinesProgress.toggleTreasure]); the list re-reads through the store's flow.
     */
    suspend fun toggle(floor: Int) {
        progress.toggleTreasure(floor)
    }

    fun openItem(id: String) {
        itemOpener(id)
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R4). */
        const val LIST_ID: String = "caveGuide.treasure"

        val PLACEHOLDER: String get() = tr("Search treasure")

        val SCREEN_NAME: String get() = tr("Treasure")

        /** iOS `notReached`. */
        val NOT_REACHED: String get() = trc("CaveGuideFeature", "Not reached yet")

        /** "Floor 10" (iOS `"Floor \(String(floor))"`). */
        fun floorTitle(floor: Int): String = tr("Floor %@", floor)
    }
}
