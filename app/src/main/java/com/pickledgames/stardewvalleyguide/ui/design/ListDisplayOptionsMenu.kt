package com.pickledgames.stardewvalleyguide.ui.design

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The "Sort & filter" choice model every list shares: iOS `ListDisplayOptionsMenu`
 * (`Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptionsMenu.swift` at `034ccf35`), without the UIKit views. It
 * owns the list's [ListDisplayOptions]: a choice saves them (unless [isSessionOnly]), updates [options] and calls
 * `onChange`.
 *
 * Sections, top to bottom: the sort (in-game, A–Z, then the list's [CustomSort]s), "Show completed" / "Hide completed", then whatever the feature adds
 * (`extraSections`). [layout] splits them into at most [MAXIMUM_PILL_ROWS] inline pill rows (drawn by
 * [StardewListHeader] through [Layout.pillSections]) and the rest, which the filter sheet (ASV-177) shows; the
 * header's "Sort & filter · n" button shows [Layout.changedCount]. Pills, sheet and [sections] call one
 * [Choice.select], so whichever a choice is made in writes the same entry.
 *
 * A feature section may read state the menu does not own (a session filter such as Crafting's "Learned only"): the
 * feature calls [refresh] after changing it, and whatever draws the sections ([StardewFilterSheet],
 * [StardewTrackerList], the `StardewSortAndFilterButton(menu)` overload) redraws on [revision] as on [options]. iOS
 * gets this for free: its sheet observes the feature's state.
 */
class ListDisplayOptionsMenu private constructor(
    private val listId: String?,
    private val store: ListDisplayOptionsStore?,
    private val customSorts: List<CustomSort>,
    private val inGameSort: InGameSort,
    /** What the list shows before anything is saved for it, and what every section's default choice is read from. */
    val fallback: ListDisplayOptions,
    private val showsSortSection: Boolean,
    private val showsCompletedSection: Boolean,
    private val extraSections: (ListDisplayOptionsMenu) -> List<Section>,
    private val onChange: (ListDisplayOptions) -> Unit,
) {
    /** True for a menu with no list id: choices change [options] for this session and write nothing (Schedule). */
    val isSessionOnly: Boolean get() = listId == null || store == null

    private val state = MutableStateFlow(
        if (listId != null && store != null) store.options(listId, fallback) else fallback,
    )

    /** The options the list shows now: the saved entry (or [fallback]), then every choice since. */
    val options: StateFlow<ListDisplayOptions> = state.asStateFlow()

    private val revisionState = MutableStateFlow(0)

    /**
     * Counts [refresh] calls: the "changed" signal for state the menu does not own (a feature's session filters). Its
     * value means nothing; a drawer collects it so a change redraws the sections. A saved-option change moves
     * [options], not this.
     */
    val revision: StateFlow<Int> = revisionState.asStateFlow()

    /**
     * Tells whatever draws this menu that a section reads differently now: call it after changing a session filter the
     * feature keeps outside [options]. Writes nothing and calls no `onChange`.
     */
    fun refresh() {
        revisionState.update { it + 1 }
    }

    /**
     * Changes the options as a menu choice does: saved (unless [isSessionOnly]), then [options], then `onChange`, so a
     * feature redrawing from `onChange` reads sections that have already taken the change.
     */
    fun update(change: (ListDisplayOptions) -> ListDisplayOptions) {
        val changed = change(state.value)
        if (listId != null && store != null) store.save(changed, listId)
        state.value = changed
        onChange(changed)
    }

    /**
     * Takes what another live copy of this list saved (a list id can be open twice), so this one does not write its
     * old choices over the newer ones. Nothing happens when the store agrees, or in a session-only menu.
     */
    fun reload() {
        if (listId == null || store == null) return
        val stored = store.options(listId, fallback)
        if (stored == state.value) return
        state.value = stored
        onChange(stored)
    }

    /**
     * Every section as it stands now: the sort when the list has it, "Completed" when it has it, then the feature's.
     * Read-only: a choice changes the options only through its [Choice.select].
     */
    val sections: List<Section>
        get() = buildList {
            if (showsSortSection) add(sortSection())
            if (showsCompletedSection) add(completedSection())
            addAll(extraSections(this@ListDisplayOptionsMenu))
        }

    /**
     * The sections for a list header that shows [pillKeys] as pill rows: the first [MAXIMUM_PILL_ROWS] of them that
     * name a section ([Section.key], never the drawn title), in the order given ("Completed" in its "Missing | All"
     * form), and every other section, in [sections]' order, for the sheet. A key past the limit goes to the sheet with
     * the rest.
     */
    fun layout(pillKeys: List<String> = emptyList()): Layout {
        val all = sections
        val pills = pillKeys.mapNotNull { key -> pillSection(key, all) }.distinctBy { it.key }.take(MAXIMUM_PILL_ROWS)
        val shown = pills.mapTo(HashSet()) { it.key }
        return Layout(pills = pills, sheet = all.filterNot { it.key in shown })
    }

    private fun pillSection(key: String, all: List<Section>): Section? =
        if (key == COMPLETED_SECTION_KEY && showsCompletedSection) completedPills() else all.firstOrNull { it.key == key }

    private fun sortSection(): Section {
        val options = state.value
        val inGame = Triple(inGameSort.title, inGameSort.pillTitle, ListSort.IN_GAME)
        val alphabetical = Triple(ALPHABETICAL_TITLE, null, ListSort.ALPHABETICAL)
        val order = if (inGameSort.followsAlphabetical) listOf(alphabetical, inGame) else listOf(inGame, alphabetical)
        // A stored key this list no longer offers counts as no custom sort: the feature falls back to `sort`, and the
        // mark falls back with it. The default is the choice `fallback` makes, read by the same rule.
        val custom = customSorts.firstOrNull { it.key == options.customSort }?.key
        val fallbackCustom = customSorts.firstOrNull { it.key == fallback.customSort }?.key
        val standard = order.map { (title, pill, sort) ->
            Choice(
                title,
                pillTitle = pill,
                isOn = custom == null && options.sort == sort,
                isDefault = fallbackCustom == null && fallback.sort == sort,
            ) {
                update { it.copy(sort = sort).withCustomSort(null) }
            }
        }
        val extra = customSorts.map { entry ->
            Choice(entry.title, isOn = custom == entry.key, isDefault = fallbackCustom == entry.key) {
                update { it.withCustomSort(entry.key) }
            }
        }
        return Section(key = SORT_SECTION_KEY, title = SORT_TITLE, choices = standard + extra)
    }

    private fun completedSection(): Section {
        val showCompleted = state.value.showCompleted
        return Section(
            key = COMPLETED_SECTION_KEY,
            title = COMPLETED_TITLE,
            choices = listOf(
                Choice(SHOW_COMPLETED_TITLE, isOn = showCompleted, isDefault = fallback.showCompleted) {
                    update { it.copy(showCompleted = true) }
                },
                Choice(HIDE_COMPLETED_TITLE, isOn = !showCompleted, isDefault = !fallback.showCompleted) {
                    update { it.copy(showCompleted = false) }
                },
            ),
        )
    }

    /** Legacy's "Missing | All" is `showCompleted`, in legacy's order. iOS `completedPills`. */
    private fun completedPills(): Section {
        val (show, hide) = completedSection().choices
        return Section(
            key = COMPLETED_SECTION_KEY,
            title = COMPLETED_TITLE,
            choices = listOf(
                hide.copy(pillTitle = MISSING_PILL_TITLE),
                show.copy(pillTitle = ALL_PILL_TITLE),
            ),
        )
    }

    /**
     * One choice of a section. [isDefault] marks the section's fallback choice, the one the list shows before the user
     * chooses (iOS SVG-478): a section is off its default when the choice that is on is not this one, whatever is
     * stored.
     */
    data class Choice(
        val title: String,
        /** The shorter word a pill shows, such as "Missing" for "Hide completed". Null is [title]. */
        val pillTitle: String? = null,
        val isOn: Boolean,
        val isDefault: Boolean = false,
        /** Art a pill draws before its words (iOS asset name), or null. */
        val icon: String? = null,
        val select: () -> Unit,
    ) {
        /** The word a pill shows: [pillTitle], else [title]. */
        val shortTitle: String get() = pillTitle ?: title
    }

    /**
     * One section: [key] is the stable English name a pill row matches (never localized), [title] the words drawn.
     */
    data class Section(
        val key: String,
        val title: String,
        val choices: List<Choice>,
        /**
         * Set for a two-way choice a filter bar may draw as one pill that flips between them, with this word on it
         * (iOS `toggleTitle`, "High / Low"). The menu and the sheet show it as any other section. Null for others.
         */
        val toggleTitle: String? = null,
    ) {
        /** A section whose key is its title. */
        constructor(title: String, choices: List<Choice>, toggleTitle: String? = null) :
            this(title, title, choices, toggleTitle)

        /** The section's fallback choice: the one marked [Choice.isDefault], the first if several are. Null when none. */
        val fallback: Choice? get() = choices.firstOrNull { it.isDefault }

        /** Whether the choice that is on is not the [fallback]. Never true with no fallback, or with nothing on. */
        val isOffDefault: Boolean
            get() {
                if (fallback == null) return false
                val on = choices.firstOrNull { it.isOn } ?: return false
                return !on.isDefault
            }

        /** The pill row [StardewListHeader] draws for this section. */
        fun pillSection(): StardewPillSection =
            StardewPillSection(title, choices.map { StardewPillChoice(it.shortTitle, it.isOn, it.icon) })

        companion object {
            /** The Order section's stable key. iOS `highLow`'s `key`. */
            const val ORDER_SECTION_KEY: String = "Order"

            /**
             * Cooking's and Crops' order: "Low to high" (the default, so "High to low" counts toward "Sort & filter
             * · n") then "High to low", under "Order", with the toggle word "High / Low". [select] gets true for
             * high first. The feature keeps the choice in its own extra. iOS `Section.highLow(isHighFirst:select:)`.
             */
            fun highLow(isHighFirst: Boolean, select: (highFirst: Boolean) -> Unit): Section = Section(
                key = ORDER_SECTION_KEY,
                title = ORDER_TITLE,
                choices = listOf(
                    Choice(LOW_TO_HIGH_TITLE, isOn = !isHighFirst, isDefault = true) { select(false) },
                    Choice(HIGH_TO_LOW_TITLE, isOn = isHighFirst) { select(true) },
                ),
                toggleTitle = HIGH_LOW_TOGGLE_TITLE,
            )
        }
    }

    /** One more entry in the sort section, after the standard ones, stored as [ListDisplayOptions.customSort]. */
    data class CustomSort(val key: String, val title: String)

    /**
     * What a list calls its in-game order, and where that choice sits in the sort section. The stored value is
     * [ListSort.IN_GAME] whatever it is called, so a rename moves no saved choice. Heart Events is [HEARTS] with a
     * fallback of A–Z: "A–Z | Hearts".
     */
    data class InGameSort(val title: String, val pillTitle: String? = null, val followsAlphabetical: Boolean = false) {
        companion object {
            /** "In-game order", "In-game" on a pill, first. iOS `InGameSort.standard`. */
            val STANDARD: InGameSort get() = InGameSort(title = tr("In-game order"), pillTitle = tr("In-game"))

            /** Heart Events' in-game order: "Hearts", after A–Z (iOS SVG-173). */
            val HEARTS: InGameSort get() = InGameSort(title = tr("Hearts"), followsAlphabetical = true)
        }
    }

    /** What a list header splits the sections into: pill rows inline, everything else in the filter sheet. */
    data class Layout(
        /** The inline pill rows, top to bottom, at most [MAXIMUM_PILL_ROWS]. */
        val pills: List<Section>,
        /** Every other section, sort first, in the menu's order. */
        val sheet: List<Section>,
    ) {
        /**
         * How many **sheet** sections are off their default choice: what "Sort & filter · 2" shows. Pill rows show
         * their choice already, so they never count; nor does a section with no default. iOS
         * `ListDisplayOptionsMenu.swift:161`.
         */
        val changedCount: Int get() = sheet.count { it.isOffDefault }

        /** Whether the header shows "Sort & filter": iOS hides the button while the sheet would be empty. */
        val showsSheetButton: Boolean get() = sheet.isNotEmpty()

        /** [pills] as [StardewListHeader]'s rows. */
        fun pillSections(): List<StardewPillSection> = pills.map { it.pillSection() }

        /**
         * Makes the choice a pill of [pillSections] stands for, as [StardewListHeader]'s `onSelectPill` reports it
         * (matched by row and choice position). False when it names no pill of this layout.
         */
        fun select(section: StardewPillSection, choice: StardewPillChoice): Boolean {
            val row = pillSections().indexOf(section)
            val pill = pills.getOrNull(row) ?: return false
            val index = section.choices.indexOf(choice)
            val picked = pill.choices.getOrNull(index) ?: return false
            picked.select()
            return true
        }
    }

    companion object {
        /** At most this many sections are inline pill rows (iOS GUIDELINES "List" 3). */
        const val MAXIMUM_PILL_ROWS: Int = StardewListMetric.MAXIMUM_PILL_ROWS

        /** The sort section's stable key. iOS `sortSectionTitle`. */
        const val SORT_SECTION_KEY: String = "Sort"

        /** The completed section's stable key. iOS `completedSectionTitle`. */
        const val COMPLETED_SECTION_KEY: String = "Completed"

        // Words the menu draws, translated on each read (ASV-660). The `_SECTION_KEY`s are identity and stay English.
        val SORT_TITLE: String get() = tr("Sort")
        val ALPHABETICAL_TITLE: String get() = tr("A–Z")
        val COMPLETED_TITLE: String get() = trc("CoreUI", "Completed")
        val SHOW_COMPLETED_TITLE: String get() = tr("Show completed")
        val HIDE_COMPLETED_TITLE: String get() = tr("Hide completed")
        val MISSING_PILL_TITLE: String get() = tr("Missing")
        val ALL_PILL_TITLE: String get() = trc("CoreUI", "All")
        val ORDER_TITLE: String get() = tr("Order")
        val LOW_TO_HIGH_TITLE: String get() = tr("Low to high")
        val HIGH_TO_LOW_TITLE: String get() = tr("High to low")
        val HIGH_LOW_TOGGLE_TITLE: String get() = tr("High / Low")

        /**
         * A menu whose choices are saved in [store] under [listId] (one of the saved list ids). [fallback] is the
         * list's choice while nothing is saved; a saved choice always wins, and nothing is written until the user
         * chooses. [customSorts] follow in-game and A–Z in the sort section.
         */
        fun saved(
            listId: String,
            store: ListDisplayOptionsStore,
            inGameSort: InGameSort = InGameSort.STANDARD,
            fallback: ListDisplayOptions = ListDisplayOptions(),
            showsSortSection: Boolean = true,
            showsCompletedSection: Boolean = true,
            extraSections: (ListDisplayOptionsMenu) -> List<Section> = { emptyList() },
            customSorts: List<CustomSort> = emptyList(),
            onChange: (ListDisplayOptions) -> Unit = {},
        ): ListDisplayOptionsMenu = ListDisplayOptionsMenu(
            listId, store, customSorts, inGameSort, fallback, showsSortSection, showsCompletedSection, extraSections,
            onChange,
        )

        /**
         * A menu with no list id: it starts at [fallback] every time and writes nothing (the Schedule screen's
         * choices last only while it is open).
         */
        fun sessionOnly(
            inGameSort: InGameSort = InGameSort.STANDARD,
            fallback: ListDisplayOptions = ListDisplayOptions(),
            showsSortSection: Boolean = true,
            showsCompletedSection: Boolean = true,
            extraSections: (ListDisplayOptionsMenu) -> List<Section> = { emptyList() },
            customSorts: List<CustomSort> = emptyList(),
            onChange: (ListDisplayOptions) -> Unit = {},
        ): ListDisplayOptionsMenu = ListDisplayOptionsMenu(
            null, null, customSorts, inGameSort, fallback, showsSortSection, showsCompletedSection, extraSections,
            onChange,
        )
    }
}
