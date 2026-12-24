package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.l10n.tr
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

// ASV-582: the Journal Scraps checklist's model, iOS `JournalScrapRow` and `JournalScrapsViewModel`
// (`Packages/IslandFeature/Sources/IslandFeature/IslandChecklistViewModels.swift:148-231` at `034ccf35`), over ASV-580's
// [IslandSource]. The screen is ASV-587's.

/** One journal scrap (iOS `JournalScrapRow`): the box (found), "Journal Scrap 10", and where its clue points. */
data class JournalScrapRow(
    override val id: String,
    val number: Int,
    val location: String,
    val isFound: Boolean,
) : TrackerRow {
    /** "Journal Scrap 10". */
    override val title: String get() = tr("Journal Scrap %@", number)
    override val isCompleted: Boolean get() = isFound
    override val inGameOrder: Int get() = number

    /** The clue, drawn under the title. */
    override val subtitle: String get() = location
}

/** One snapshot of the Journal Scraps list: iOS `JournalScrapsViewModel` after `reload()`. */
data class JournalScrapsState(
    /** False until the island source's first read has answered (LANES rule 6: the screen draws only its header). */
    val isLoaded: Boolean = false,
    val rows: List<JournalScrapRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
)

/**
 * The Journal Scraps checklist (iOS `JournalScrapsViewModel`): numbered rows, found or not, per player.
 *
 * iOS decisions (SVG-203): list id [LIST_ID], placeholder [PLACEHOLDER]; in-game sorts by number, A–Z by the clue's text
 * (A–Z on "Journal Scrap N" would read 1, 10, 11, 2); hide-completed hides found scraps; search matches the title and
 * the clue. The only write is the box ([toggle], a check-off) on the per-player `journalScraps` domain: the player
 * viewed when the box is tapped ([IslandSource.toggle], A20).
 */
class JournalScrapsModel(
    private val source: IslandSource,
    displayOptions: ListDisplayOptionsStore,
    /** The page's own scope (its `rememberCoroutineScope()`): the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Sort and Completed, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = trackerMenu(LIST_ID, displayOptions, rows = { state.value.rows })

    val state: StateFlow<JournalScrapsState> =
        combine(source.snapshots, menu.options, search) { snapshot, options, text ->
            if (snapshot == null) JournalScrapsState() else state(source.tables, snapshot.journalScraps, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, JournalScrapsState())

    /** The row's box: found / not found, for the player viewed now. */
    suspend fun toggle(scrapId: String) {
        // A check-off on iOS (`tracker.toggle(.journalScraps, …)` through the host's wrapper; `IslandWiringTests`
        // `testTheSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot`). [FarmStore.writes] reports it.
        source.toggle(IslandDomains.JOURNAL_SCRAPS, scrapId)
    }

    /** The empty state's way out: show the found scraps, or clear the search (iOS `resolve`). Never a completion write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID: String = "island.journalScraps"

        val PLACEHOLDER: String get() = tr("Search scraps")

        /** The bar title: the walnut tracker's header row names the same screen (one copy of the text, as iOS). */
        val SCREEN_NAME: String get() = WalnutTrackerModel.JOURNAL_SCRAPS_TITLE

        /** The list as [foundIds] (the viewed player's), [options] and [searchText] leave it: iOS `reload()`. */
        internal fun state(
            tables: IslandTables,
            foundIds: Set<String>,
            options: ListDisplayOptions,
            searchText: String,
        ): JournalScrapsState {
            val query = StardewListSearch(searchText)
            val all = tables.journalScraps.map { JournalScrapRow(it.id, it.number, it.location, it.id in foundIds) }
            val order = if (options.sort == ListSort.ALPHABETICAL) {
                compareBy<JournalScrapRow> { it.location }.thenBy { it.number }
            } else {
                compareBy<JournalScrapRow> { it.number }.thenBy { it.id }
            }
            fun shown(showCompleted: Boolean): List<JournalScrapRow> = all
                .filter { showCompleted || !it.isFound }
                .filter { !query.isActive || query.matches(it.title) || query.matches(it.location) }
                .sortedWith(order)
            val rows = shown(options.showCompleted)
            val emptyState = if (rows.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                    filtersActive = query.isActive,
                )
            } else {
                null
            }
            return JournalScrapsState(true, rows, emptyState, options, searchText)
        }
    }
}
