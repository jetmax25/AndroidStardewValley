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
import kotlinx.coroutines.flow.update

/*
 * ASV-581: the Golden Walnut tracker's model, iOS `WalnutRow`, `WalnutSection` and `WalnutTrackerViewModel`
 * (`Packages/IslandFeature/Sources/IslandFeature/IslandViewModels.swift:1-323` at `034ccf35`) over ASV-580's
 * [IslandSource]. Screens are ASV-585 (row, chips, counter card) and ASV-586 (the root).
 */

/** A tap a walnut row offers besides its box (iOS `WalnutRow.Action`). */
sealed interface WalnutAction {
    /** Show this row's solution for the rest of the session. */
    data object Reveal : WalnutAction

    /** Open the chip's item. */
    data class Open(val itemId: String) : WalnutAction
}

/** One named row action, in drawn order (iOS's `(name:, action:)` tuple). */
data class WalnutRowAction(val name: String, val action: WalnutAction)

/**
 * One walnut source as the list draws it (iOS `WalnutRow`): the hint first (always shown), the solution only once
 * revealed, the "Needs" badge and the item chips.
 */
data class WalnutRow(
    val id: String,
    /** The hint: the row's title, always visible. */
    val title: String,
    /** The other facet and the count: "Puzzles · 3 walnuts" grouped by area, "Island East · 3 walnuts" by method. */
    val detail: String,
    val isFound: Boolean,
    /** "Needs: Island West" while the unlock the source needs is not bought; null once it is, or when it needs none. */
    val needs: String?,
    val solution: String,
    val isRevealed: Boolean,
    val chips: List<Chip>,
) {
    data class Chip(val itemId: String, val name: String) {
        /** The chip's custom-action name: "Open Banana". */
        val actionName: String get() = tr("Open %@", name)
    }

    /** "Reveal solution" while the solution is hidden, then "Open <item>" per chip. */
    val actions: List<WalnutRowAction>
        get() = (if (isRevealed) emptyList() else listOf(WalnutRowAction(WalnutTrackerModel.REVEAL_TITLE, WalnutAction.Reveal))) +
            chips.map { WalnutRowAction(it.actionName, WalnutAction.Open(it.itemId)) }

    val accessibilityLabel: String
        get() = (
            listOf(title, detail) + listOfNotNull(needs) +
                (if (isRevealed) tr("Solution: %@", solution) else tr("Solution hidden")) +
                (if (chips.isEmpty()) emptyList() else listOf(tr("Items: %@", chips.joinToString(", ") { it.name })))
            ).joinToString(", ")
}

/** A group of walnut rows under one plank: an area or a method (iOS `WalnutSection`). */
data class WalnutSection(
    val title: String,
    val rows: List<WalnutRow>,
    /** The area's or method's English name, the same in every language; [title] is what is drawn. */
    val id: String = title,
)

/** One header row under the counter: the pushed screen's bar title and where it opens. */
data class WalnutBrowseRow(val title: String, val destination: WalnutTrackerModel.Destination)

/** One snapshot of the walnut screen: iOS `WalnutTrackerViewModel` after `reload()`. */
data class WalnutTrackerState(
    /** False until the source's first read has answered: the screen draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    val sections: List<WalnutSection> = emptyList(),
    val counter: IslandCounter = IslandCounter(0, 0, 0),
    /** [IslandText.LOCKED_BANNER] while the farm's Ginger Island flag is off. */
    val lockedBanner: String? = null,
    val emptyState: ListEmptyState? = null,
    val grouping: WalnutTrackerModel.Grouping = WalnutTrackerModel.Grouping.AREA,
    val showsAllSolutions: Boolean = false,
    val reachableFirst: Boolean = true,
    /** "3 of 11 bought", the parrot row's second line. */
    val parrotSummary: String = "",
    /** Each header row's second line: "3 of 11 bought", "23 trades", "1 of 4 collections complete", "2 of 11 found". */
    val browseSubtitles: Map<WalnutTrackerModel.Destination, String> = emptyMap(),
    /** "Field Office rewards earned: 7 walnuts — check the matching walnut rows"; null with nothing earned. */
    val fieldOfficeHint: String? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    /** Every row shown, top to bottom. */
    val rows: List<WalnutRow> get() = sections.flatMap { it.rows }
}

/**
 * The Ginger Island screen (iOS `WalnutTrackerViewModel`): the walnut counter, Qi's Walnut Room, the locked banner, the
 * header rows to the other island screens, and every walnut source grouped by area (default) or method.
 *
 * - Saved under [LIST_ID] (device-wide, never per farm): sort, show-completed and three extras: [GROUP_KEY] =
 *   [GROUP_METHOD] (absent: by area), [SHOW_ALL_EXTRA] = [SHOW_ALL_ON] (absent: hidden; the same bytes as Secret
 *   Notes', iOS gate G1, under this list's own id) and [REACHABLE_FIRST_KEY] = [REACHABLE_FIRST_OFF] (absent: on).
 * - A walnut has no name: the row's title is its hint and A–Z sorts by it.
 * - "Reveal" is per row and lasts this model's life ([reveal]); it is never saved.
 * - Search matches the hint, the area and the method, never the solution.
 * - The box writes through the source ([IslandSource.toggle]): the player is looked up there at write time (A20).
 *
 * The screen collects [state], sets [search], draws [menu] and wires [openItem] / [onOpen].
 */
class WalnutTrackerModel(
    private val source: IslandSource,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    enum class Grouping { AREA, METHOD }

    /** Where a header row goes (iOS SVG-203 `Destination`). */
    enum class Destination { PARROT_UNLOCKS, TRADER, FIELD_OFFICE, JOURNAL_SCRAPS }

    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** The rows revealed this session: model memory only, never saved (iOS `revealed`). */
    private val revealed = MutableStateFlow<Set<String>>(emptySet())

    /** Where the host opens an item's page (a chip's tap). */
    var openItem: ((String) -> Unit)? = null

    /** Where the host pushes a header row's screen. */
    var onOpen: ((Destination) -> Unit)? = null

    /**
     * Sort, Completed, then Group by, Solutions and Locked areas; saved under [LIST_ID]. Walnut rows carry no
     * relevance, so no "Relevant now" section (iOS's menu has none).
     */
    val menu: ListDisplayOptionsMenu = trackerMenu(
        listId = LIST_ID,
        store = displayOptions,
        rows = { emptyList<TrackerRow>() },
        extraSections = { menu -> listOf(groupSection(menu), showAllSection(menu), reachableSection(menu)) },
    )

    val state: StateFlow<WalnutTrackerState> =
        combine(source.snapshots, menu.options, search, revealed) { snapshot, options, text, shown ->
            if (snapshot == null) {
                WalnutTrackerState(options = options, search = text)
            } else {
                state(source.tables, snapshot, options, text, shown, source::itemName)
            }
        }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, WalnutTrackerState())

    /** The row's box: found / not found on the current farm, through the source. */
    suspend fun toggle(walnutId: String) {
        // A check-off on iOS ("the row's box … a check-off through the host's wrapper"); [FarmStore.writes]
        // reports it.
        source.toggle(IslandDomains.WALNUTS, walnutId)
    }

    /** Shows this row's solution for the rest of the session. Writes nothing. */
    fun reveal(walnutId: String) {
        revealed.update { it + walnutId }
    }

    fun perform(action: WalnutAction, walnutId: String) {
        when (action) {
            WalnutAction.Reveal -> reveal(walnutId)
            is WalnutAction.Open -> openItem?.invoke(action.itemId)
        }
    }

    /** A header row's tap. */
    fun open(destination: Destination) {
        onOpen?.invoke(destination)
    }

    /** A pill: "Method" saves [GROUP_KEY] = [GROUP_METHOD]; "Area" removes it. */
    fun setGrouping(grouping: Grouping) {
        menu.update { it.withExtra(GROUP_KEY, if (grouping == Grouping.METHOD) GROUP_METHOD else null) }
    }

    /** "Show solutions": saves [SHOW_ALL_EXTRA] = [SHOW_ALL_ON], or removes it. A display choice, never a check-off. */
    fun setShowsAllSolutions(on: Boolean) {
        menu.update { it.withExtra(SHOW_ALL_EXTRA, if (on) SHOW_ALL_ON else null) }
    }

    /** "Reachable first": saves [REACHABLE_FIRST_KEY] = [REACHABLE_FIRST_OFF], or removes it (on). */
    fun setReachableFirst(on: Boolean) {
        menu.update { it.withExtra(REACHABLE_FIRST_KEY, if (on) null else REACHABLE_FIRST_OFF) }
    }

    /** The empty state's way out: show the found rows, or clear the search. Never a completion write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    /** "Group by": "Area" (the default) or "Method". */
    internal fun groupSection(menu: ListDisplayOptionsMenu = this.menu): ListDisplayOptionsMenu.Section {
        val grouping = grouping(menu.options.value)
        return ListDisplayOptionsMenu.Section(
            key = GROUP_SECTION_KEY,
            title = GROUP_SECTION_TITLE,
            choices = listOf(
                ListDisplayOptionsMenu.Choice(AREA_TITLE, isOn = grouping == Grouping.AREA, isDefault = true) {
                    setGrouping(Grouping.AREA)
                },
                ListDisplayOptionsMenu.Choice(METHOD_TITLE, isOn = grouping == Grouping.METHOD) {
                    setGrouping(Grouping.METHOD)
                },
            ),
        )
    }

    /** "Solutions": "Hide solutions" (the default) or "Show solutions". */
    internal fun showAllSection(menu: ListDisplayOptionsMenu = this.menu): ListDisplayOptionsMenu.Section {
        val on = showsAllSolutions(menu.options.value)
        return ListDisplayOptionsMenu.Section(
            key = SHOW_ALL_SECTION_KEY,
            title = SHOW_ALL_SECTION_TITLE,
            choices = listOf(
                ListDisplayOptionsMenu.Choice(HIDE_SOLUTIONS_TITLE, isOn = !on, isDefault = true) {
                    setShowsAllSolutions(false)
                },
                ListDisplayOptionsMenu.Choice(SHOW_SOLUTIONS_TITLE, isOn = on) { setShowsAllSolutions(true) },
            ),
        )
    }

    /** "Locked areas": "Reachable first" (the default) or "Island order". */
    internal fun reachableSection(menu: ListDisplayOptionsMenu = this.menu): ListDisplayOptionsMenu.Section {
        val on = reachableFirst(menu.options.value)
        return ListDisplayOptionsMenu.Section(
            key = REACHABLE_SECTION_KEY,
            title = REACHABLE_SECTION_TITLE,
            choices = listOf(
                ListDisplayOptionsMenu.Choice(REACHABLE_FIRST_TITLE, isOn = on, isDefault = true) {
                    setReachableFirst(true)
                },
                ListDisplayOptionsMenu.Choice(ISLAND_ORDER_TITLE, isOn = !on) { setReachableFirst(false) },
            ),
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID: String = "island.walnuts"

        /** The root's bar title (iOS `IslandFeatureFactory.title`). */
        val SCREEN_NAME: String get() = tr("Ginger Island")
        val PLACEHOLDER: String get() = tr("Search walnuts")

        /** Saved extras. Persisted: never change a key or value (iOS LANES-ui §5). */
        const val GROUP_KEY: String = "group"
        const val GROUP_METHOD: String = "method"

        /** The same key and value as `SecretNotesListModel.SHOW_ALL_EXTRA` / `SHOW_ALL_ON` (iOS gate G1). */
        const val SHOW_ALL_EXTRA: String = "spoilers.showAll"
        const val SHOW_ALL_ON: String = "on"
        const val REACHABLE_FIRST_KEY: String = "reachableFirst"
        const val REACHABLE_FIRST_OFF: String = "off"

        /** The three sections' stable keys (what a pill row names them by; never localized) and their words. */
        const val GROUP_SECTION_KEY: String = "Group by"
        const val SHOW_ALL_SECTION_KEY: String = "Solutions"
        const val REACHABLE_SECTION_KEY: String = "Locked areas"
        val GROUP_SECTION_TITLE: String get() = tr("Group by")
        val SHOW_ALL_SECTION_TITLE: String get() = tr("Solutions")
        val REACHABLE_SECTION_TITLE: String get() = tr("Locked areas")
        val AREA_TITLE: String get() = tr("Area")
        val METHOD_TITLE: String get() = tr("Method")
        val HIDE_SOLUTIONS_TITLE: String get() = tr("Hide solutions")
        val SHOW_SOLUTIONS_TITLE: String get() = tr("Show solutions")
        val REACHABLE_FIRST_TITLE: String get() = tr("Reachable first")
        val ISLAND_ORDER_TITLE: String get() = tr("Island order")
        val REVEAL_TITLE: String get() = tr("Reveal solution")

        // The header rows' titles: the pushed screens' bar titles (iOS each model's `screenName`). The trader's is its
        // model's; ASV-582 sets the parrot and scraps screen names from these.
        val PARROT_UNLOCKS_TITLE: String get() = tr("Parrot unlocks")
        val TRADER_TITLE: String get() = IslandTraderModel.SCREEN_NAME
        val FIELD_OFFICE_TITLE: String get() = tr("Field Office")
        val JOURNAL_SCRAPS_TITLE: String get() = tr("Journal Scraps")

        /** The header's rows under the counter, in order. */
        val browseRows: List<WalnutBrowseRow> get() = listOf(
            WalnutBrowseRow(PARROT_UNLOCKS_TITLE, Destination.PARROT_UNLOCKS),
            WalnutBrowseRow(TRADER_TITLE, Destination.TRADER),
            WalnutBrowseRow(FIELD_OFFICE_TITLE, Destination.FIELD_OFFICE),
            WalnutBrowseRow(JOURNAL_SCRAPS_TITLE, Destination.JOURNAL_SCRAPS),
        )

        fun grouping(options: ListDisplayOptions): Grouping =
            if (options.extras[GROUP_KEY] == GROUP_METHOD) Grouping.METHOD else Grouping.AREA

        fun showsAllSolutions(options: ListDisplayOptions): Boolean = options.extras[SHOW_ALL_EXTRA] == SHOW_ALL_ON

        fun reachableFirst(options: ListDisplayOptions): Boolean = options.extras[REACHABLE_FIRST_KEY] != REACHABLE_FIRST_OFF

        /** "3 of 11 bought". */
        fun bought(bought: Int, total: Int): String = tr("%@ of %@ bought", bought, total)

        /** "1 of 4 collections complete". */
        fun collectionsComplete(complete: Int, total: Int): String = tr("%@ of %@ collections complete", complete, total)

        /** "2 of 11 found". */
        fun found(found: Int, total: Int): String = tr("%@ of %@ found", found, total)

        /** "Field Office rewards earned: 7 walnuts — check the matching walnut rows". */
        fun fieldOfficeHint(walnuts: Int): String =
            tr("Field Office rewards earned: %@ — check the matching walnut rows", IslandText.walnuts(walnuts))

        /** "Needs: Island West". */
        fun needs(unlockName: String): String = tr("Needs: %@", unlockName)

        /** The screen as [snapshot], [options], [searchText] and [revealed] leave it: iOS `reload()`. */
        fun state(
            tables: IslandTables,
            snapshot: IslandSnapshot,
            options: ListDisplayOptions,
            searchText: String,
            revealed: Set<String>,
            itemName: (String) -> String,
        ): WalnutTrackerState {
            val grouping = grouping(options)
            val showsAll = showsAllSolutions(options)
            val reachableFirst = reachableFirst(options)
            val bought = tables.parrotUnlocks.count { it.id in snapshot.parrotUnlocks }
            val parrotSummary = bought(bought, tables.parrotUnlocks.size)
            val collections = tables.fieldOfficeCollections
            val complete = collections.count { FieldOfficeProgress.isEarned(it, snapshot.fieldOffice) }
            val scrapsFound = tables.journalScraps.count { it.id in snapshot.journalScraps }
            val earned = FieldOfficeProgress.earnedWalnuts(collections, snapshot.fieldOffice)

            val unlockNames = tables.parrotUnlocks.reversed().associate { it.id to it.name } // First wins, as iOS.
            val query = StardewListSearch(searchText)

            fun row(walnut: IslandWalnut): WalnutRow {
                val facet = if (grouping == Grouping.AREA) IslandText.method(walnut.method) else IslandText.area(walnut.area)
                val needs = walnut.requiresUnlockId?.let { id ->
                    if (id in snapshot.parrotUnlocks) null else needs(unlockNames[id] ?: id)
                }
                return WalnutRow(
                    id = walnut.id,
                    title = walnut.hint,
                    detail = "$facet · ${IslandText.walnuts(walnut.count)}",
                    isFound = walnut.id in snapshot.walnuts,
                    needs = needs,
                    solution = walnut.solution,
                    isRevealed = showsAll || walnut.id in revealed,
                    chips = walnut.itemIds.map { WalnutRow.Chip(it, itemName(it)) },
                )
            }

            val walnutById = tables.walnuts.reversed().associateBy { it.id } // First wins, as iOS.
            // Grouped by the English name, so a section and its id are the same in every language.
            fun sectionKey(walnut: IslandWalnut): String =
                if (grouping == Grouping.AREA) IslandText.areaKey(walnut.area) else IslandText.methodKey(walnut.method)

            fun shown(showCompleted: Boolean): List<WalnutSection> {
                val matching = tables.walnuts.filter { walnut ->
                    !query.isActive || query.matches(walnut.hint) || query.matches(IslandText.area(walnut.area)) ||
                        query.matches(IslandText.method(walnut.method))
                }
                // iOS compares the (hint, order) tuples with String `<`, not a collator.
                val sorted = if (options.sort == ListSort.ALPHABETICAL) {
                    matching.sortedWith(compareBy<IslandWalnut> { it.hint }.thenBy { it.inGameOrder })
                } else {
                    matching.sortedWith(compareBy<IslandWalnut> { it.inGameOrder }.thenBy { it.hint })
                }
                val rows = sorted.map(::row).filter { showCompleted || !it.isFound }
                val keys = when (grouping) {
                    Grouping.AREA -> IslandArea.entries.map { IslandText.areaKey(it) to IslandText.area(it) }
                    Grouping.METHOD -> WalnutMethod.entries.map { IslandText.methodKey(it) to IslandText.method(it) }
                }
                return keys.mapNotNull { (key, title) ->
                    var inSection = rows.filter { r -> walnutById[r.id]?.let(::sectionKey) == key }
                    // Reachable first: rows whose unlock is not bought go after the rest, keeping the sort (stable).
                    if (reachableFirst) inSection = inSection.filter { it.needs == null } + inSection.filter { it.needs != null }
                    if (inSection.isEmpty()) null else WalnutSection(title, inSection, id = key)
                }
            }

            val sections = shown(options.showCompleted)
            return WalnutTrackerState(
                isLoaded = true,
                sections = sections,
                counter = snapshot.counter(tables),
                lockedBanner = if (snapshot.gingerIslandUnlocked) null else IslandText.LOCKED_BANNER,
                emptyState = if (sections.isEmpty()) {
                    ListEmptyState.resolve(
                        hidingCompleted = !options.showCompleted,
                        matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                        filtersActive = query.isActive,
                    )
                } else {
                    null
                },
                grouping = grouping,
                showsAllSolutions = showsAll,
                reachableFirst = reachableFirst,
                parrotSummary = parrotSummary,
                browseSubtitles = mapOf(
                    Destination.PARROT_UNLOCKS to parrotSummary,
                    Destination.TRADER to IslandText.trades(tables.trades.size),
                    Destination.FIELD_OFFICE to collectionsComplete(complete, collections.size),
                    Destination.JOURNAL_SCRAPS to found(scrapsFound, tables.journalScraps.size),
                ),
                fieldOfficeHint = if (earned > 0) fieldOfficeHint(earned) else null,
                options = options,
                search = searchText,
            )
        }
    }
}
