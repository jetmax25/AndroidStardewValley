package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// ASV-565: iOS `MinesFloorBrowserViewModel` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/
// MinesListViewModels.swift:15-127` at `034ccf35`) without the view, English word for word.

/** One snapshot of the floor browser: iOS `MinesFloorBrowserViewModel`'s published values after `reload()`. */
data class FloorBrowserState(
    /** False until the farm's Mines rows have been read once: the list draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    /** The bands with a floor shown, in band order. */
    val sections: List<FloorBrowserModel.Section> = emptyList(),
    /** "All done" or "Nothing matches" when no floor is shown; null while one is. */
    val emptyState: ListEmptyState? = null,
    val search: String = "",
    /** The floor another screen opened this list on ([FloorBrowserModel.focus]); null when none. */
    val focusFloor: Int? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
) {
    /** Every row shown, top to bottom (iOS `shownFloors`). */
    val shownFloors: List<Int> get() = sections.flatMap { it.rows }.map { it.floor }
}

/**
 * All 120 floors, grouped by band, in floor order only (iOS `MinesFloorBrowserViewModel`): A–Z means nothing for floors,
 * so the menu has no sort section. Hide completed hides the floors already reached (`<= deepestFloor`), except the
 * focused one ([focus]). A row opens under itself to the next-floors row's detail ([expanded]). A collected chest drops
 * from its floor's row, as on the Mines home ([MinesPlanner.detail]).
 *
 * Display choices are device-wide, saved under [LIST_ID]. [state] is one flow over [MinesProgress.observe], the menu's
 * options, [search] and the focused floor. The model is keyed on farm [farmId] (DECISIONS A13): a farm switch is a new
 * model. `mines` is shared, so the reads are the host's; the list writes no progress, and [player] is the write-time
 * player its [MinesProgress] would ask (A20).
 *
 * Monster names are plain text when [showMonster] is null (iOS's optional `showMonster`).
 */
class FloorBrowserModel(
    private val tables: CaveGuideTables,
    store: FarmStore,
    /** The farm whose Mines this list shows. */
    val farmId: Long,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    player: ChecklistPlayer = ChecklistPlayer.HOST,
    /** Opens an item's detail (iOS `dependencies.openItem`). */
    openItem: (String) -> Unit,
    /** Opens a monster's page (iOS `dependencies.showMonster`); null: monster names are plain text. */
    showMonster: ((String) -> Unit)? = null,
) {
    private val itemOpener = openItem
    private val monsterShower = showMonster

    /** One band's floors (iOS `Section`). */
    data class Section(val band: MineBand, val title: String, val rows: List<MinesFloorRow>) {
        val id: String get() = band.raw
    }

    private val progress = MinesProgress(store, farmId, player)
    private val rows = MinesFloorRowBuilder(tables, monstersOpen = monsterShower != null)

    /** The search field's text ([PLACEHOLDER]): the floor number, the band, the theme, every item and monster name. */
    val search = MutableStateFlow("")

    /** Completed only (no sort), saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu =
        ListDisplayOptionsMenu.saved(listId = LIST_ID, store = displayOptions, showsSortSection = false)

    private val focusFloor = MutableStateFlow<Int?>(null)

    private val expandedState = MutableStateFlow<Set<Int>>(emptySet())

    /** The floors opened under their rows. */
    val expanded: StateFlow<Set<Int>> = expandedState.asStateFlow()

    /** The row the screen scrolls to once, then clears (sets null). */
    val scrollTarget = MutableStateFlow<Int?>(null)

    val state: StateFlow<FloorBrowserState> =
        combine(progress.observe(), menu.options, search, focusFloor, ::state)
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, FloorBrowserState())

    /** Whether monster names take a tap. */
    val monstersOpen: Boolean get() = monsterShower != null

    /** iOS `reload()`: the planner over this state, the matching rows, then the bands and the empty state. */
    private fun state(mines: MinesState, options: ListDisplayOptions, text: String, focus: Int?): FloorBrowserState {
        val planner = MinesPlanner(tables.mines.floors, tables.mines.guildShop, tables.mines.rules, mines)
        val deepest = planner.state.deepestFloor
        val showReached = options.showCompleted
        val query = StardewListSearch(text)
        val matching = tables.mines.floors.map { it.floor }.sorted()
            .mapNotNull { planner.detail(it) }
            .map { rows.row(it, deepest) }
            .filter { matches(it, query) }
        val all = matching.filter { showReached || !it.isReached || it.floor == focus }
        val sections = MineBand.entries.mapNotNull { band ->
            val inBand = all.filter { it.band == band }
            if (inBand.isEmpty()) null else Section(band, MinesText.bandName(band), inBand)
        }
        val emptyState = if (all.isEmpty()) {
            ListEmptyState.resolve(
                hidingCompleted = !showReached,
                matchesWithCompleted = matching.isNotEmpty(),
                filtersActive = query.isActive,
            )
        } else {
            null
        }
        return FloorBrowserState(true, sections, emptyState, text, focus, options)
    }

    /** The empty-state row's way out: show the reached floors, or clear the search. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    /**
     * Opens the list on [floor] (a monster's spawn row): its row expanded and scrolled to, and shown even while hide
     * completed is on, since it is the floor the player asked for. The search still applies (iOS SVG-217's decision).
     */
    fun focus(floor: Int) {
        focusFloor.value = floor
        expandedState.update { it + floor }
        scrollTarget.value = floor
    }

    fun isExpanded(floor: Int): Boolean = floor in expandedState.value

    fun toggleExpanded(floor: Int) {
        expandedState.update { if (floor in it) it - floor else it + floor }
    }

    fun openItem(id: String) {
        itemOpener(id)
    }

    /** A monster name: calls [showMonster] when the host wired it; otherwise the name is text. */
    fun showMonster(id: String) {
        monsterShower?.invoke(id)
    }

    /** One of a row's custom actions, as a screen reader or a tap on the icon would run it. */
    fun perform(action: MinesFloorRow.Action) {
        when (val target = action.target) {
            is MinesFloorRow.Action.Target.Item -> openItem(target.itemId)
            is MinesFloorRow.Action.Target.Monster -> showMonster(target.monsterId)
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R4). */
        const val LIST_ID: String = "caveGuide.floors"

        val PLACEHOLDER: String get() = tr("Search floors")

        val SCREEN_NAME: String get() = tr("Floor browser")

        /** The floor number, the band, the theme, and every item and monster name on the floor (iOS `matches`). */
        internal fun matches(row: MinesFloorRow, query: StardewListSearch): Boolean {
            if (!query.isActive) return true
            val haystack = listOf(row.title, row.subtitle) + row.icons.map { it.name } + row.monsters.map { it.name }
            return haystack.any { query.matches(it) }
        }
    }
}
