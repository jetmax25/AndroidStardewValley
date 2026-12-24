package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm

/**
 * One bundle of the Community Center list with the rows it shows now. [rows] is never empty in
 * [CommunityCenterListModel.sections].
 */
data class CcSection(val bundle: CcBundle, val rows: List<CcItem>)

/**
 * What the Community Center list (ASV-211) and the bundle screen (ASV-212) show of ASV-201's rooms under the list's
 * display options: iOS `CommunityCenterViewModel` sort, `showOnlyIncomplete`, `seasonFilter`, `visibleItems`,
 * `emptyState`, `plank`, `seasonSection`, `perform` (`CommunityCenterViewModel.swift:15-20`, `123-209` at
 * `034ccf35`), and the list's search (`CommunityCenterListViewController.repaint`, `:172-212`) and the bundle
 * screen's (`ItemInfoDetailViewController.repaintFromService`, `:142-172`).
 *
 * Pure: it reads no store and writes nothing but the menu's saved entry. Both screens use the **same** list id,
 * [LIST_ID], as iOS does: a choice made on one shows on the other.
 */
class CommunityCenterListModel {

    /** The options last [apply]ed: the list's saved entry, read from [menu]. */
    var options: ListDisplayOptions = ListDisplayOptions()
        private set

    /** The sort. iOS `sort`. */
    val sort: ListSort get() = options.sort

    /** "Missing": completed rows (and completed bundles) hidden. iOS `showOnlyIncomplete`. */
    val hidesCompleted: Boolean get() = !options.showCompleted

    /**
     * The season extra, null for All seasons, the default (iOS SVG-152: the one exception to "a season filter
     * defaults to the farm's season"). A value this build does not know reads as All.
     */
    val seasonFilter: Season? get() = seasonOf(options)

    /** Takes the list's options. iOS `apply`. */
    fun apply(options: ListDisplayOptions) {
        this.options = options
    }

    /**
     * Every filter but completion: a season keeps the rows available in it **or with no season** (iOS #87: a filter
     * must not hide a row it cannot judge). iOS `filteredByChoice`.
     */
    private fun filteredByChoice(bundle: CcBundle): List<CcItem> {
        val season = seasonFilter?.raw ?: return bundle.items
        return bundle.items.filter { it.seasons.isEmpty() || season in it.seasons }
    }

    /**
     * The rows of [bundle], filtered and sorted. Hide completed clears a completed bundle whole (legacy: a finished
     * bundle's spare rows are nothing left to do). Rooms and bundles keep their order; only the rows of one bundle
     * move. In-game order is the item graph's number by [CcItem.itemId], rows with none (money) after, A–Z; A–Z is by
     * name. iOS `visibleItems(in:)`.
     */
    fun visibleItems(bundle: CcBundle): List<CcItem> {
        if (hidesCompleted && bundle.isCompleted) return emptyList()
        val shown = filteredByChoice(bundle).filter { !hidesCompleted || !it.isCompleted }
        return when (sort) {
            ListSort.IN_GAME -> shown.sortedInGameOrder(id = { it.itemId }, name = { it.name })
            ListSort.ALPHABETICAL -> shown.sortedBy { it.name }
        }
    }

    /**
     * The list's sections under [search]: one per bundle, rooms and bundles in order, with its visible rows. A search
     * keeps a bundle whose name matches whole, else its rows whose name matches (iOS SVG-174); a bundle with no row
     * left is left out. iOS `CommunityCenterListViewController.repaint`.
     */
    fun sections(rooms: List<CcRoom>, search: String = ""): List<CcSection> =
        searched(rooms.flatMap { it.bundles }, search)

    /**
     * The bundle screen's rows under [search]: its visible rows whose name matches. The bundle's own name keeps
     * nothing whole here (iOS `ItemInfoDetailViewController.repaintFromService`).
     */
    fun bundleRows(bundle: CcBundle, search: String = ""): List<CcItem> {
        val query = StardewListSearch(search)
        return visibleItems(bundle).filter { query.matches(it.name) }
    }

    /**
     * What the list over [bundles] says in place of sections, null while it shows some. When the filters alone leave
     * nothing it is [filterEmptyState]; when only the search empties it, [ListEmptyState.NoMatches], whose way out is
     * clearing the search (iOS SVG-485). iOS `CommunityCenterListViewController.repaint`.
     */
    fun emptyState(bundles: List<CcBundle>, search: String = ""): ListEmptyState? {
        if (searched(bundles, search).isNotEmpty()) return null
        val byFilters = if (bundles.any { visibleItems(it).isNotEmpty() }) null else filterEmptyState(bundles)
        return byFilters ?: if (StardewListSearch(search).isActive) ListEmptyState.NoMatches else null
    }

    /**
     * The bundle screen's empty state: [filterEmptyState] when its filters leave no row, else null. A search that
     * alone empties it is not an empty state there: the screen shows [StardewListSearch.noResultsMessage], not a
     * button (iOS SVG-184, `ItemInfoDetailViewController.repaintFromService`).
     */
    fun bundleEmptyState(bundle: CcBundle): ListEmptyState? =
        if (visibleItems(bundle).isNotEmpty()) null else filterEmptyState(listOf(bundle))

    /**
     * What a screen of [bundles] says when the filters leave none of them a row: [ListEmptyState.AllDone] while Hide
     * completed hides rows the season would show, [ListEmptyState.NoMatches] while a season is chosen, else null. iOS
     * `emptyState(forAll:)`.
     */
    fun filterEmptyState(bundles: List<CcBundle>): ListEmptyState? =
        ListEmptyState.resolve(
            hidingCompleted = hidesCompleted,
            matchesWithCompleted = bundles.any { filteredByChoice(it).isNotEmpty() },
            filtersActive = seasonFilter != null,
        )

    /**
     * The bundle's plank: its name and its own count, `completed / needed`, whatever the rows hide (iOS L11; the season
     * no longer follows the count, SVG-174). iOS `plank(for:)`.
     */
    fun plank(bundle: CcBundle): StardewPlankForm.Progress =
        StardewPlankForm.Progress(bundle.name, null, bundle.completedCount, bundle.needed)

    /**
     * The empty state's way out, as the menu would: [ListEmptyState.AllDone] shows completed rows,
     * [ListEmptyState.NoMatches] clears the season. A screen whose search is active clears the search first instead
     * (iOS SVG-485). Never a check-off (iOS R21). iOS `perform(_:on:)`.
     */
    fun perform(state: ListEmptyState, menu: ListDisplayOptionsMenu) {
        menu.update {
            when (state) {
                ListEmptyState.AllDone -> it.copy(showCompleted = true)
                ListEmptyState.NoMatches -> it.withExtra(SEASON_EXTRA, null)
            }
        }
    }

    /**
     * The list's "Sort & filter", saved under [LIST_ID] in [store]: Sort, Completed, then Season ("All seasons", pill
     * "All", the default, then Spring to Winter). The header shows [PILL_SECTIONS] inline and Sort in the sheet. Every
     * choice is [apply]ed here before [onChange] runs, so a screen redrawing from [onChange] reads the new options.
     */
    fun menu(store: ListDisplayOptionsStore, onChange: (ListDisplayOptions) -> Unit = {}): ListDisplayOptionsMenu {
        val menu = ListDisplayOptionsMenu.saved(
            listId = LIST_ID,
            store = store,
            extraSections = { listOf(seasonSection(it)) },
            onChange = { changed ->
                apply(changed)
                onChange(changed)
            },
        )
        apply(menu.options.value)
        return menu
    }

    /**
     * The Season section of [menu]: stored with the list's options, defaulting to All seasons, "All" first and marked
     * the default (iOS SVG-485). iOS `seasonSection(menu:)`.
     */
    fun seasonSection(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Section {
        val chosen = seasonOf(menu.options.value)
        val entries: List<Triple<String, String?, Season?>> =
            listOf(Triple(ALL_SEASONS_TITLE, ALL_SEASONS_PILL_TITLE, null)) +
                Season.entries.map { Triple(it.displayName, null, it) }
        return ListDisplayOptionsMenu.Section(
            key = SEASON_SECTION_KEY,
            title = SEASON_SECTION_TITLE,
            choices = entries.map { (title, pill, season) ->
                ListDisplayOptionsMenu.Choice(
                    title,
                    pillTitle = pill,
                    isOn = season == chosen,
                    isDefault = season == null,
                ) {
                    menu.update { it.withExtra(SEASON_EXTRA, season?.raw) }
                }
            },
        )
    }

    private fun searched(bundles: List<CcBundle>, search: String): List<CcSection> {
        val query = StardewListSearch(search)
        return bundles.mapNotNull { bundle ->
            val rows = visibleItems(bundle)
            val kept = if (query.matches(bundle.name)) rows else rows.filter { query.matches(it.name) }
            if (kept.isEmpty()) null else CcSection(bundle, kept)
        }
    }

    companion object {
        /**
         * The one display-options entry of the list and every bundle screen. Persisted: never change it. iOS
         * `CommunityCenterViewModel.listID` (SVG-174: the entry the bundle screen always wrote).
         */
        const val LIST_ID: String = "communityCenter.items"

        /** The extra holding the season's raw value (`spring`…`winter`); absent is All. Persisted. iOS `seasonExtra`. */
        const val SEASON_EXTRA: String = "season"

        /** The Season section's stable key (never localized). iOS `seasonSectionTitle`. */
        const val SEASON_SECTION_KEY: String = "Season"

        /** The pill rows, top to bottom; Sort stays in the sheet. iOS `pillSections`. */
        val PILL_SECTIONS: List<String> = listOf(SEASON_SECTION_KEY, ListDisplayOptionsMenu.COMPLETED_SECTION_KEY)

        // Words drawn. English until the languages ticket (S9, D9).
        val SEASON_SECTION_TITLE: String get() = tr("Season")
        val ALL_SEASONS_TITLE: String get() = tr("All seasons")
        val ALL_SEASONS_PILL_TITLE: String get() = trc("CommunityCenterFeature", "All")

        /** The search field's placeholder on the list and the bundle screen. iOS `StardewListHeader.swift:270`. */
        val SEARCH_PLACEHOLDER: String get() = tr("Search bundle items")

        private fun seasonOf(options: ListDisplayOptions): Season? =
            options.extras[SEASON_EXTRA]?.let { raw -> Season.entries.firstOrNull { it.raw == raw } }
    }
}
