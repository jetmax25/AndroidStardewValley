package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.Collator
import java.util.Locale

// ASV-568: iOS `MinesPrepViewModel` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesPrepViewModel.swift:1-182`
// at `034ccf35`) without the view, English word for word.

/** One snapshot of the prep checklist: iOS `MinesPrepViewModel`'s published values after `reload()`. */
data class PrepChecklistState(
    /** False until the current farm's prep rows have been read once: the list draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    /** The farm whose checks are shown; null with no farm (nothing checked, no lines). */
    val farmId: Long? = null,
    /** The categories with rows left, then "Your items" (always). */
    val sections: List<PrepChecklistModel.Section> = emptyList(),
    val emptyState: ListEmptyState? = null,
    val search: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
) {
    /** Every row shown, top to bottom, by title (iOS `shownTitles`). */
    val shownTitles: List<String> get() = sections.flatMap { it.rows }.map { it.title }
}

/**
 * What to bring into the Mines today: the prep categories with their suggested items, then the user's own lines (iOS
 * `MinesPrepViewModel`). Checks are the farm's, in the daily `minesPrep` domain ([MinesPrepChecklist]), so the farm's
 * "Next day" clears them; the lines stay. "Reset" clears the checks at once.
 *
 * - Display choices under [LIST_ID] (hide completed hides checked rows; A–Z sorts the rows inside each category,
 *   in-game keeps the data's order). No extras.
 * - The user's lines are the last section, [CUSTOM_SECTION_TITLE], in the order added, kept even when empty (its "Add an
 *   item" row is the screen's, ASV-571).
 * - A suggested row opens its item ([openItem]); its box checks it. A custom line has no item; its row action is
 *   "Remove <line>" ([Row.extraActionNames]).
 *
 * The rows follow the current farm, keyed on its id (A13), and re-read through the store's flow after each write (iOS
 * `reload()` after each control). Writes land on the farm current when they run, for the player viewed then (A20).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PrepChecklistModel(
    categories: List<MinePrepCategory>,
    /** An item's name (iOS `itemName`); null shows the raw id. */
    private val itemName: (String) -> String?,
    private val store: FarmStore,
    /** The current farm, re-emitted on every change; null with no farm. */
    private val farm: Flow<StoredFarm?>,
    private val player: ChecklistPlayer,
    displayOptions: ListDisplayOptionsStore,
    /** The screen's own scope (A14): the state is collected there. */
    scope: CoroutineScope,
) {
    /** iOS `MinesPrepViewModel.Row`: a suggested item or one of the user's lines. */
    data class Row(val kind: Kind, val title: String, val isChecked: Boolean) {
        sealed interface Kind {
            data class Suggested(val itemId: String) : Kind
            data class Custom(val line: String) : Kind
        }

        /** The row's flag id: `item.<id>` or `custom.<line>`. */
        val id: String
            get() = when (kind) {
                is Kind.Suggested -> MinesPrepChecklist.itemCheckId(kind.itemId)
                is Kind.Custom -> MinesPrepChecklist.customCheckId(kind.line)
            }

        /** The suggested item's id; null for a custom line. */
        val itemId: String? get() = (kind as? Kind.Suggested)?.itemId

        /** The custom line; null for a suggested item. */
        val line: String? get() = (kind as? Kind.Custom)?.line

        /** The row's named actions besides the box's own "Mark done": "Remove <line>" on a custom line. */
        val extraActionNames: List<String>
            get() = if (kind is Kind.Custom) listOf(removeActionName(kind.line)) else emptyList()
    }

    /** iOS `MinesPrepViewModel.Section`. */
    data class Section(
        val id: String,
        val title: String,
        /** The category's one line on what its items do; null for the custom section. */
        val purpose: String?,
        val rows: List<Row>,
    )

    /** The categories by `inGameOrder`. */
    val categories: List<MinePrepCategory> = categories.sortedBy { it.inGameOrder }

    /** The search field's text ([PLACEHOLDER]); matched against the row title. */
    val search = MutableStateFlow("")

    /** Sort (in-game / A–Z) and Completed, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(listId = LIST_ID, store = displayOptions)

    /** The host opens an item's page here (iOS `dependencies.openItem`). */
    var openItem: ((String) -> Unit)? = null

    private val snapshots: Flow<Pair<Long?, MinesPrepSnapshot>> = farm.map { it?.id }.distinctUntilChanged()
        .flatMapLatest { farmId ->
            if (farmId == null) {
                flowOf(null to MinesPrepSnapshot())
            } else {
                checklist(farmId).observe().map { farmId to it }
            }
        }

    val state: StateFlow<PrepChecklistState> =
        combine(snapshots, menu.options, search) { (farmId, snapshot), options, text ->
            state(categories = this.categories, itemName = itemName, farmId, snapshot, options, text)
        }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, PrepChecklistState())

    /** The row's box: a check-off (iOS counts it through its wrapper). The list re-reads through the store's flow. */
    suspend fun toggle(row: Row) {
        val checklist = current() ?: return
        when (val kind = row.kind) {
            is Row.Kind.Suggested -> checklist.toggle(kind.itemId)
            is Row.Kind.Custom -> checklist.toggleCustom(kind.line)
        }
    }

    /** "Add an item": an edit; a trimmed, non-empty line not already listed. Returns whether it was added. */
    suspend fun addCustomItem(line: String): Boolean = current()?.addCustomItem(line) ?: false

    /** "Remove <line>": an edit, not a check-off (iOS sends it through its edit store, past the ad hook). */
    suspend fun removeCustomItem(line: String) {
        current()?.removeCustomItem(line)
    }

    /** "Reset": an edit; clears every check now, the custom lines stay. */
    suspend fun reset() {
        current()?.resetChecks()
    }

    /**
     * The empty-state row's way out: All done shows completed rows again (the write the "Show completed" choice makes,
     * without matching its words, iOS SVG-538); No matches clears the search.
     */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    fun openItem(itemId: String) {
        openItem?.invoke(itemId)
    }

    /** The checklist of the farm current now, for a write; null with no farm. */
    private suspend fun current(): MinesPrepChecklist? = farm.first()?.id?.let(::checklist)

    private fun checklist(farmId: Long) = MinesPrepChecklist(store, farmId, categories, player)

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R4). */
        const val LIST_ID: String = "caveGuide.prep"

        val PLACEHOLDER: String get() = tr("Search prep items")

        val SCREEN_NAME: String get() = tr("Prep checklist")

        /** The custom lines' section (iOS `customSectionTitle`). */
        val CUSTOM_SECTION_TITLE: String get() = tr("Your items")

        /** The custom section's id (iOS `"custom"`). */
        const val CUSTOM_SECTION_ID: String = "custom"

        /** A custom row's named action (iOS `"Remove \(line)"`). */
        fun removeActionName(line: String): String = trc("CaveGuideFeature", "Remove %@", line)

        /**
         * The model over [tables]' prep categories, the item graph's names and the current farm of [store] (iOS
         * `init(dependencies:)`).
         */
        fun of(
            tables: CaveGuideTables,
            store: FarmStore,
            player: ChecklistPlayer,
            displayOptions: ListDisplayOptionsStore,
            scope: CoroutineScope,
        ): PrepChecklistModel = PrepChecklistModel(
            categories = tables.mines.prep,
            itemName = { tables.items.item(it)?.name },
            store = store,
            farm = store.currentFarm(),
            player = player,
            displayOptions = displayOptions,
            scope = scope,
        )

        /** iOS `reload()`: the sections, then the empty state, for [snapshot], [options] and [searchText]. */
        fun state(
            categories: List<MinePrepCategory>,
            itemName: (String) -> String?,
            farmId: Long?,
            snapshot: MinesPrepSnapshot,
            options: ListDisplayOptions,
            searchText: String,
        ): PrepChecklistState {
            val query = StardewListSearch(searchText)
            val collator = titleCollator()
            fun arranged(rows: List<Row>): List<Row> {
                val alphabetical = options.sort == ListSort.ALPHABETICAL
                val sorted = if (alphabetical) rows.sortedWith(compareBy(collator) { it.title }) else rows
                return sorted.filter { query.matches(it.title) }
            }
            val all = categories.map { category ->
                Section(
                    id = category.id.raw,
                    title = category.name,
                    purpose = category.purpose,
                    rows = arranged(
                        category.itemIds.map { id ->
                            Row(Row.Kind.Suggested(id), itemName(id) ?: id, snapshot.isChecked(id))
                        },
                    ),
                )
            } + Section(
                id = CUSTOM_SECTION_ID,
                title = CUSTOM_SECTION_TITLE,
                purpose = null,
                rows = arranged(snapshot.customItems.map { Row(Row.Kind.Custom(it), it, snapshot.isCustomChecked(it)) }),
            )
            val shown = all.map { section ->
                section.copy(rows = section.rows.filter { options.showCompleted || !it.isChecked })
            }
            // The custom section stays, for its "Add an item" row; a category with nothing left goes.
            val sections = shown.filter { it.rows.isNotEmpty() || it.id == CUSTOM_SECTION_ID }
            val anyShown = shown.any { it.rows.isNotEmpty() }
            val emptyState = if (anyShown) {
                null
            } else {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = all.any { it.rows.isNotEmpty() },
                    filtersActive = query.isActive,
                )
            }
            return PrepChecklistState(true, farmId, sections, emptyState, searchText, options)
        }

        /** iOS `localizedCaseInsensitiveCompare`: the device language's order, case ignored, accents kept. */
        private fun titleCollator(): Collator =
            Collator.getInstance(Locale.getDefault()).apply { strength = Collator.SECONDARY }
    }
}
