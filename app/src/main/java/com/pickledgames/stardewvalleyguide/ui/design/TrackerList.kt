package com.pickledgames.stardewvalleyguide.ui.design

import java.text.Collator
import java.util.Locale

/**
 * One row of a tracker list: what [TrackerListRules] filters and sorts and [StardewTrackerList] (ASV-242) draws. iOS
 * `TrackerRow` (`Packages/CoreUI/Sources/CoreUI/Patterns/List/Tracker/TrackerRow.swift` at `034ccf35`). The design
 * layer knows no domain type, so a feature implements this on its own row value. Completion is the feature's (its
 * tracker store); this is only what the row says now.
 *
 * Only [id], [title], [isCompleted] and [inGameOrder] are required; every other member has a default that changes
 * nothing.
 */
interface TrackerRow {
    /** The row's stable id (iOS `Identifiable.id`): what a toggle or an open reports. */
    val id: String

    val title: String

    /** Whether the farm has done it. Drawn as the box, and what hide-completed hides. */
    val isCompleted: Boolean

    /** The game's own order: the In-game sort. */
    val inGameOrder: Int

    /** A second line under the title, searched with it. */
    val subtitle: String? get() = null

    /** The section the row is drawn under. Null is the list's unnamed section. */
    val sectionTitle: String? get() = null

    /**
     * Whether the row matters on the farm's current day. Null: no context filter applies, and "Relevant now" never
     * hides it.
     */
    val relevantNow: Boolean? get() = null

    /** The item the row names, opened through the list's item opener. */
    val linkedItemId: String? get() = null

    /** A short figure at the trailing end ("24 / 30"), read after the title. */
    val trailingText: String? get() = null

    /** A word after the subtitle ("Computed"), read with it. */
    val badge: String? get() = null

    /** False draws no box and offers no "Mark done". */
    val isToggleable: Boolean get() = true
}

/** One titled group of a tracker's visible rows. [title] null is the list's unnamed section. iOS `TrackerSection`. */
data class TrackerSection<R : TrackerRow>(val title: String?, val rows: List<R>) {
    /** The section's stable id: its title, or "" for the unnamed one. */
    val id: String get() = title ?: ""
}

/**
 * The pure rules that turn a tracker's rows into what it shows, under the list's [options]: iOS `TrackerListState`'s
 * rows half (`TrackerListState.swift:69-138`). The options are the list's one [ListDisplayOptions] entry, read from its
 * [ListDisplayOptionsMenu] (`menu.options.value`): hide-completed is `showCompleted`, the sort is `sort`, and "Relevant
 * now" is the extra [TrackerListState.RELEVANT_NOW_EXTRA]. Nothing here writes.
 */
class TrackerListRules(val options: ListDisplayOptions) {

    /** "Relevant now": on unless the options say off. */
    val relevantNow: Boolean get() = TrackerListState.relevantNow(options)

    /**
     * What the list shows, in order. The search (title and subtitle, case- and accent-insensitive, trimmed) applies
     * first, then hide-completed, then "Relevant now", which drops only rows whose `relevantNow` is false; then the
     * sort: `inGameOrder`, or the title A–Z (case-insensitive, by the device's language) with `inGameOrder` breaking
     * ties.
     */
    fun <R : TrackerRow> visibleRows(rows: List<R>, search: String = ""): List<R> {
        val query = StardewListSearch(search)
        val shown = rows.filter { row ->
            when {
                query.isActive && !matches(row, query) -> false
                !options.showCompleted && row.isCompleted -> false
                relevantNow && row.relevantNow == false -> false
                else -> true
            }
        }
        val inGame = compareBy<R> { it.inGameOrder }
        return if (options.sort == ListSort.ALPHABETICAL) {
            val collator = titleCollator()
            shown.sortedWith(Comparator<R> { a, b -> collator.compare(a.title, b.title) }.then(inGame))
        } else {
            shown.sortedWith(inGame)
        }
    }

    /**
     * The visible rows under their `sectionTitle`. Sections keep the order of their first row in the game (the lowest
     * `inGameOrder` among **all** the section's rows, shown or not), whatever the sort, so a section never moves when
     * the sort changes; ties go by title, the unnamed section as "". A section with no visible row is left out.
     */
    fun <R : TrackerRow> sections(rows: List<R>, search: String = ""): List<TrackerSection<R>> {
        val first = HashMap<String?, Int>()
        for (row in rows) {
            first[row.sectionTitle] = minOf(first[row.sectionTitle] ?: Int.MAX_VALUE, row.inGameOrder)
        }
        val grouped = LinkedHashMap<String?, MutableList<R>>()
        for (row in visibleRows(rows, search)) {
            grouped.getOrPut(row.sectionTitle) { mutableListOf() }.add(row)
        }
        return grouped.entries
            .sortedWith(compareBy<Map.Entry<String?, MutableList<R>>> { first[it.key] ?: 0 }.thenBy { it.key ?: "" })
            .map { TrackerSection(it.key, it.value.toList()) }
    }

    /**
     * What the list says in place of rows when it shows none ([ListEmptyState.resolve]): "All done" when only
     * hide-completed hides them, "Nothing matches" when the search or "Relevant now" does, null when there are rows to
     * show, or when there are no rows at all and no search is typed.
     *
     * A list with no rows at all gets null while no search is typed (with one typed it is "Nothing matches"), as
     * iOS's `TrackerListState.emptyState` does (`TrackerListState.swift:113-127` at `034ccf35`; D1).
     * [StardewTrackerList] then draws no empty row: only its progress plank (when its `progressTitle` is non-null)
     * and its header. A caller whose list can load with no rows draws its own empty row, in its `header` or its own
     * [StardewListEmptyState], when `rows` is empty and this is null (LANES rule 6).
     */
    fun <R : TrackerRow> emptyState(rows: List<R>, search: String = ""): ListEmptyState? {
        if (visibleRows(rows, search).isNotEmpty()) return null
        val showingCompleted = TrackerListRules(options.copy(showCompleted = true))
        val relevantHides = relevantNow && rows.any { it.relevantNow == false }
        return ListEmptyState.resolve(
            hidingCompleted = !options.showCompleted,
            matchesWithCompleted = showingCompleted.visibleRows(rows, search).isNotEmpty(),
            filtersActive = StardewListSearch(search).isActive || relevantHides,
        )
    }

    companion object {
        /**
         * The list's one progress plank: rows completed over **all** rows, whatever is shown ("title, 3 of 12"). iOS
         * `TrackerListState.progress`.
         */
        fun <R : TrackerRow> progress(rows: List<R>, title: String, icon: String? = null): StardewPlankForm.Progress =
            StardewPlankForm.Progress(title, icon, numerator = rows.count { it.isCompleted }, denominator = rows.size)

        /** Whether the menu offers "Relevant now": some row has a non-null `relevantNow`. */
        fun <R : TrackerRow> offersRelevantNow(rows: List<R>): Boolean = rows.any { it.relevantNow != null }

        private fun matches(row: TrackerRow, query: StardewListSearch): Boolean =
            query.matches(row.title) || row.subtitle?.let(query::matches) == true

        /** iOS `localizedCaseInsensitiveCompare`: the device language's order, case ignored, accents kept. */
        private fun titleCollator(): Collator =
            Collator.getInstance(Locale.getDefault()).apply { strength = Collator.SECONDARY }
    }
}

/**
 * The tracker list's "Sort & filter": Sort, Completed (unless [showsCompletedSection] is false, for a list whose rows
 * have no completion), then "Relevant now" ([TrackerListState.relevantNowSection]) while
 * [TrackerListRules.offersRelevantNow] is true of [rows], then the feature's own [extraSections]. Every choice saves
 * [listId]'s entry in [store]; [onChange] is where the feature redraws. iOS `TrackerListState.makeMenu`
 * (`TrackerListState.swift:150-180`).
 */
fun <R : TrackerRow> trackerMenu(
    listId: String,
    store: ListDisplayOptionsStore,
    rows: () -> List<R>,
    showsCompletedSection: Boolean = true,
    fallback: ListDisplayOptions = ListDisplayOptions(),
    extraSections: (ListDisplayOptionsMenu) -> List<ListDisplayOptionsMenu.Section> = { emptyList() },
    onChange: (ListDisplayOptions) -> Unit = {},
): ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
    listId = listId,
    store = store,
    fallback = fallback,
    showsCompletedSection = showsCompletedSection,
    extraSections = { menu ->
        if (TrackerListRules.offersRelevantNow(rows())) {
            listOf(TrackerListState.relevantNowSection(menu)) + extraSections(menu)
        } else {
            extraSections(menu)
        }
    },
    onChange = onChange,
)

/**
 * The empty state's way out, as a display-choice change: never a completion write (iOS R21). iOS
 * `TrackerListView.resolve` (`TrackerListView.swift:93-105`).
 */
enum class TrackerWayOut {
    /** "All done": show completed rows again. */
    SHOW_COMPLETED,

    /** "Nothing matches" with a search: clear the search. */
    CLEAR_SEARCH,

    /** "Nothing matches" with no search: turn "Relevant now" off ("Show all"). */
    SHOW_ALL,
    ;

    /**
     * Makes the change: [menu] for a saved choice, [clearSearch] for the list's search field. Named `take` (ASV-242,
     * was `apply`): `apply` shadowed Kotlin's scope function, so `wayOut.apply { … }` compiled and changed nothing.
     */
    fun take(menu: ListDisplayOptionsMenu, clearSearch: () -> Unit) {
        when (this) {
            SHOW_COMPLETED -> menu.update { it.copy(showCompleted = true) }
            CLEAR_SEARCH -> clearSearch()
            SHOW_ALL -> menu.update {
                it.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF)
            }
        }
    }
}

/** Which [TrackerWayOut] the empty state [empty] offers while the list's search is [search]. */
fun trackerResolve(empty: ListEmptyState, search: String): TrackerWayOut = when (empty) {
    ListEmptyState.AllDone -> TrackerWayOut.SHOW_COMPLETED
    ListEmptyState.NoMatches ->
        if (StardewListSearch(search).isActive) TrackerWayOut.CLEAR_SEARCH else TrackerWayOut.SHOW_ALL
}
