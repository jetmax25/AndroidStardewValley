package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

// ASV-582: the Parrot unlocks checklist's model, iOS `ParrotUnlockRow` and `ParrotUnlocksViewModel`
// (`Packages/IslandFeature/Sources/IslandFeature/IslandViewModels.swift:325-439` at `034ccf35`), over ASV-580's
// [IslandSource]. The screen is ASV-587's.

/** One parrot unlock (iOS `ParrotUnlockRow`): its cost, whether it is bought (the box), and whether the farm can afford it. */
data class ParrotUnlockRow(
    override val id: String,
    val name: String,
    /** The area's words ([IslandText.area]). */
    val area: String,
    val cost: Int,
    val isBought: Boolean,
    /** The farm's walnuts found minus spent ([IslandCounter.available]). */
    val available: Int,
    /** The unlock's `inGameOrder` field from the data (the in-game sort's key), not its position in the table. */
    override val inGameOrder: Int,
) : TrackerRow {
    override val title: String get() = name
    override val isCompleted: Boolean get() = isBought

    /** "Affordable now" exactly when `available >= cost`. */
    val isAffordable: Boolean get() = available >= cost

    /** "Bought", "Affordable now", or "Needs 4 more walnuts". */
    val stateText: String
        get() {
            if (isBought) return ParrotUnlocksModel.BOUGHT_TEXT
            if (isAffordable) return ParrotUnlocksModel.AFFORDABLE_TEXT
            val short = cost - available
            return if (short == 1) tr("Needs 1 more walnut") else tr("Needs %@ more walnuts", short)
        }

    /** "Island North · 10 walnuts · Affordable now". */
    override val subtitle: String get() = "$area · ${IslandText.walnuts(cost)} · $stateText"
}

/** One snapshot of the Parrot unlocks list: iOS `ParrotUnlocksViewModel` after `reload()`. */
data class ParrotUnlocksState(
    /** False until the island source's first read has answered (LANES rule 6: the screen draws only its header). */
    val isLoaded: Boolean = false,
    /** The pinned row under [ParrotUnlocksModel.NEXT_TITLE]: the first unbought unlock, when the list shows it. */
    val next: ParrotUnlockRow? = null,
    /** The rest, under [ParrotUnlocksModel.REST_TITLE]. */
    val rows: List<ParrotUnlockRow> = emptyList(),
    val counter: IslandCounter = IslandCounter(0, 0, 0),
    val emptyState: ListEmptyState? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    /** Every row shown, top to bottom: the pinned one first (iOS `shownRows`). */
    val shownRows: List<ParrotUnlockRow> get() = listOfNotNull(next) + rows
}

/**
 * The Parrot unlocks checklist (iOS `ParrotUnlocksViewModel`): every unlock as a checkable row (bought), with its cost
 * and "Affordable now"; the next unbought unlock in in-game order is pinned above the rest under "Next".
 *
 * iOS decisions (SVG-202): list id [LIST_ID], placeholder [PLACEHOLDER]; hide-completed hides bought unlocks; the sort
 * (in-game / A–Z) orders the rest; search matches the name and the area. The pinned unlock is chosen from every unbought
 * unlock by (in-game order, name), whatever the search and sort; it is drawn only while the list shows it. The only
 * write is the box ([toggle], a check-off) on the shared `parrotUnlocks` domain.
 */
class ParrotUnlocksModel(
    private val source: IslandSource,
    displayOptions: ListDisplayOptionsStore,
    /** The page's own scope (its `rememberCoroutineScope()`): the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Sort and Completed, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = trackerMenu(LIST_ID, displayOptions, rows = { state.value.shownRows })

    val state: StateFlow<ParrotUnlocksState> =
        combine(source.snapshots, menu.options, search) { snapshot, options, text ->
            if (snapshot == null) ParrotUnlocksState() else state(source.tables, snapshot, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, ParrotUnlocksState())

    /** The row's box: bought / not bought. */
    suspend fun toggle(unlockId: String) {
        // A check-off on iOS (`tracker.toggle(.parrotUnlocks, …)` through the host's wrapper; `IslandWiringTests`
        // `testTheBoxesAreCheckOffsAndNothingElseIs`). [FarmStore.writes] reports it.
        source.toggle(IslandDomains.PARROT_UNLOCKS, unlockId)
    }

    /** The empty state's way out: show the bought unlocks, or clear the search (iOS `resolve`). Never a completion write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID: String = "island.parrotUnlocks"

        val PLACEHOLDER: String get() = tr("Search unlocks")

        /** The bar title: the walnut tracker's header row names the same screen (one copy of the text, as iOS). */
        val SCREEN_NAME: String get() = WalnutTrackerModel.PARROT_UNLOCKS_TITLE
        val AFFORDABLE_TEXT: String get() = tr("Affordable now")
        val BOUGHT_TEXT: String get() = trc("IslandFeature", "Bought")
        val NEXT_TITLE: String get() = trc("IslandFeature", "Next")
        val REST_TITLE: String get() = tr("Unlocks")

        /** The list as [snapshot], [options] and [searchText] leave it: iOS `reload()`. */
        internal fun state(
            tables: IslandTables,
            snapshot: IslandSnapshot,
            options: ListDisplayOptions,
            searchText: String,
        ): ParrotUnlocksState {
            val counter = snapshot.counter(tables)
            val query = StardewListSearch(searchText)
            val unlocks = tables.parrotUnlocks
            val all = unlocks.map { unlock ->
                ParrotUnlockRow(
                    unlock.id, unlock.name, IslandText.area(unlock.area), unlock.walnutCost,
                    unlock.id in snapshot.parrotUnlocks, counter.available, unlock.inGameOrder,
                )
            }
            val nextId = unlocks.filter { it.id !in snapshot.parrotUnlocks }
                .minWithOrNull(compareBy<ParrotUnlock> { it.inGameOrder }.thenBy { it.name })?.id
            val order = if (options.sort == ListSort.ALPHABETICAL) {
                compareBy<ParrotUnlockRow> { it.name }.thenBy { it.inGameOrder }
            } else {
                compareBy<ParrotUnlockRow> { it.inGameOrder }.thenBy { it.name }
            }
            fun shown(showCompleted: Boolean): List<ParrotUnlockRow> = all
                .filter { showCompleted || !it.isBought }
                .filter { !query.isActive || query.matches(it.name) || query.matches(it.area) }
                .sortedWith(order)
            val visible = shown(options.showCompleted)
            val emptyState = if (visible.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                    filtersActive = query.isActive,
                )
            } else {
                null
            }
            return ParrotUnlocksState(
                isLoaded = true,
                next = visible.firstOrNull { it.id == nextId },
                rows = visible.filter { it.id != nextId },
                counter = counter,
                emptyState = emptyState,
                options = options,
                search = searchText,
            )
        }
    }
}
