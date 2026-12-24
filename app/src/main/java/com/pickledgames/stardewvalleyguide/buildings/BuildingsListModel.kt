package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

/** One snapshot of the Buildings checklist: iOS `BuildingsListViewModel` after `reload()`, plus `visibleRows`. */
data class BuildingsListState(
    /** False until the current farm's progress has been read once: the list draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    /** The farm the rows were read on; null with no farm. */
    val farmId: Long? = null,
    /** The player whose tool levels and renovations the rows show. */
    val playerId: String? = null,
    /** Every row, in the checklist's order. */
    val rows: List<BuildingsRow> = emptyList(),
    /** [rows] as the search and the saved choices leave them. */
    val visibleRows: List<BuildingsRow> = emptyList(),
    val sections: List<TrackerSection<BuildingsRow>> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Built, 3 of 58": every row, whatever is shown. */
    val progress: StardewPlankForm.Progress? = null,
    /** Under the pinned "Upgrade planner" row: "No targets yet", "2 targets · 14,000g". */
    val plannerSummary: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    fun row(ref: UpgradeRef): BuildingsRow? = rows.firstOrNull { it.ref == ref }
}

/**
 * The built / upgraded checklist: iOS `BuildingsListViewModel` (`BuildingsViewModels.swift:10-86` at `034ccf35`)
 * without the view. Three sections (Buildings, Tool upgrades, House & renovations) on the tracker list, one box per row,
 * "Relevant now" from each row's prerequisite, and the pinned "Upgrade planner" row ([plannerSummary]).
 *
 * - List id [LIST_ID], placeholder [PLACEHOLDER]; saved: sort, show-completed and "Relevant now" only.
 * - A building's or a renovation's box is a check-off, a tool level's box the tool's value, an edit ([toggle],
 *   [BuildingsCatalog.toggle]). A lower tier shown built by a later one draws no box and reads "Upgraded".
 * - A row opens its page ([openRow]); the pinned row opens the planner ([openPlanner]).
 *
 * One source per farm id and viewed player ([BuildingsReads], LANES rule 3, sprint-6a README decision 9); each write
 * lands on the farm current and the player viewed when it runs.
 */
class BuildingsListModel(
    private val reads: BuildingsReads,
    displayOptions: ListDisplayOptionsStore,
    /**
     * The group holder's scope (A14; `BuildingsSourceHolder`'s `viewModelScope`, `ui/buildings/BuildingsRoutes.kt`): the
     * state is collected there, so the list's state outlives a page or the planner pushed over it.
     */
    scope: CoroutineScope,
) {
    constructor(
        catalog: BuildingsCatalog,
        store: FarmStore,
        player: ChecklistPlayer,
        displayOptions: ListDisplayOptionsStore,
        scope: CoroutineScope,
    ) : this(BuildingsReads(catalog, store, player), displayOptions, scope)

    private val catalog = reads.catalog

    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Sort, Completed, "Relevant now" (saved under [LIST_ID]). */
    val menu: ListDisplayOptionsMenu = trackerMenu(listId = LIST_ID, store = displayOptions, rows = { state.value.rows })

    /** The host pushes a row's page here (iOS `openRow`), with its [UpgradeRef.rowId]. */
    var openRow: ((String) -> Unit)? = null

    /** The host pushes the planner here (iOS `openPlanner`). */
    var openPlanner: (() -> Unit)? = null

    val state: StateFlow<BuildingsListState> =
        combine(reads.reads(), menu.options, search) { read, options, text -> state(catalog, read, options, text) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, BuildingsListState())

    /** The row's box (iOS `toggle`): on the farm current and for the player viewed when the write runs. */
    suspend fun toggle(rowId: String) {
        val ref = UpgradeRef.parse(rowId) ?: return
        val progress = reads.forWrite() ?: return
        catalog.toggle(progress, ref)
    }

    /** The row's own tap: its page. */
    fun open(rowId: String) {
        openRow?.invoke(rowId)
    }

    fun openPlannerScreen() {
        openPlanner?.invoke()
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R17). */
        const val LIST_ID: String = "buildings"

        val SCREEN_TITLE: String get() = tr("Buildings")

        val PLACEHOLDER: String get() = tr("Search buildings")

        /** The progress plank: "Built, 3 of 58". */
        val PROGRESS_TITLE: String get() = tr("Built")

        /** The pinned row's title: the planner's. */
        val PLANNER_ROW_TITLE: String get() = UpgradePlannerModel.SCREEN_TITLE

        /** The list as [read], [options] and [searchText] leave it (iOS `reload()` and `visibleRows`). */
        fun state(
            catalog: BuildingsCatalog,
            read: BuildingsRead?,
            options: ListDisplayOptions,
            searchText: String,
        ): BuildingsListState {
            if (read == null) return BuildingsListState(isLoaded = true, options = options, search = searchText)
            val rows = catalog.rows(read.snapshot, read.context.gingerIslandUnlocked)
            val rules = TrackerListRules(options)
            return BuildingsListState(
                isLoaded = true,
                farmId = read.farmId,
                playerId = read.playerId,
                rows = rows,
                visibleRows = rules.visibleRows(rows, searchText),
                sections = rules.sections(rows, searchText),
                emptyState = rules.emptyState(rows, searchText),
                progress = TrackerListRules.progress(rows, PROGRESS_TITLE),
                plannerSummary = UpgradePlannerModel.summary(catalog.targets(read.snapshot)),
                options = options,
                search = searchText,
            )
        }
    }
}
