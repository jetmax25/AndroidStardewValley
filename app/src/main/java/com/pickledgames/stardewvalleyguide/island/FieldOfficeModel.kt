package com.pickledgames.stardewvalleyguide.island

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

// ASV-583: the Field Office checklist's model, iOS `FieldOfficeSlotRow`, `FieldOfficeSection` and `FieldOfficeViewModel`
// (`Packages/IslandFeature/Sources/IslandFeature/IslandChecklistViewModels.swift:11-146` at `034ccf35`), over ASV-580's
// [IslandSource]. The screen is ASV-587's. The model's words live here, not in `IslandText` (ASV-584 edits that file
// at the same time); the reward line's "N walnuts" is `IslandText.walnuts`.

/** One Field Office slot (iOS `FieldOfficeSlotRow`): the box (donated), the item (a chip that opens it), the quantity. */
data class FieldOfficeSlotRow(
    /** The tracker id, `<collectionId>.<itemId>` ([FieldOfficeProgress.slotId]). */
    override val id: String,
    val itemId: String,
    val name: String,
    val quantity: Int,
    val isDonated: Boolean,
    /** The slot's place in its collection's table order (the in-game sort keeps it). */
    override val inGameOrder: Int,
) : TrackerRow {
    override val title: String get() = name
    override val isCompleted: Boolean get() = isDonated
    override val linkedItemId: String get() = itemId

    /** "×2" when the slot asks for more than one; null for one. */
    val quantityText: String? get() = if (quantity > 1) "×$quantity" else null

    /** The chip's custom-action name: "Open Fossilized Leg". */
    val actionName: String get() = "Open $name"

    /** "Fossilized Leg, 2 to donate", or the name alone for one. */
    val accessibilityLabel: String get() = if (quantity > 1) "$name, $quantity to donate" else name
}

/** One collection under its plank (iOS `FieldOfficeSection`): "Large Animal", 2 of 5 donated. */
data class FieldOfficeSection(
    val id: String,
    val title: String,
    val donated: Int,
    val total: Int,
    /** The slots shown (hide-completed and the search leave these); [donated] and [total] count every slot. */
    val rows: List<FieldOfficeSlotRow>,
) {
    /** The plank's progress: "1 of 2 donated". */
    val progressText: String get() = FieldOfficeModel.donatedText(donated, total)
}

/** One snapshot of the Field Office: iOS `FieldOfficeViewModel` after `reload()`. */
data class FieldOfficeState(
    /** False until the island source's first read has answered (LANES rule 6: the screen draws only its header). */
    val isLoaded: Boolean = false,
    val sections: List<FieldOfficeSection> = emptyList(),
    /** The rewards card, one line per collection in in-game order: "Large Animal: 6 walnuts · Earned". */
    val rewardLines: List<String> = emptyList(),
    /** "Earned 7 of 11 walnuts". */
    val rewardTotal: String = "",
    val emptyState: ListEmptyState? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    /** Every slot row shown, top to bottom. */
    val rows: List<FieldOfficeSlotRow> get() = sections.flatMap { it.rows }
}

/**
 * The Field Office checklist (iOS `FieldOfficeViewModel`): a rewards card (each collection's walnut reward, marked earned
 * when every slot is donated), then each collection's slots.
 *
 * iOS decisions (SVG-203): list id [LIST_ID], placeholder [PLACEHOLDER]; hide-completed hides donated slots (a collection
 * with none left drops; its reward stays on the card); in-game sorts collections by `inGameOrder` and slots in table
 * order, A–Z sorts both by name; the search matches the item and the collection name. The saved choices are the sort
 * and show-completed under [LIST_ID] ([trackerMenu]; no row has a relevance, so no "Relevant now"). The only write is
 * the box ([toggle], a check-off) on the shared `fieldOffice` domain: the host's row whoever is viewed.
 */
class FieldOfficeModel(
    private val source: IslandSource,
    displayOptions: ListDisplayOptionsStore,
    /** The page's own scope (its `rememberCoroutineScope()`): the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Sort and Completed, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = trackerMenu(LIST_ID, displayOptions, rows = { state.value.rows })

    /** Where the host opens an item's detail (a slot's chip). */
    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<FieldOfficeState> =
        combine(source.snapshots, menu.options, search) { snapshot, options, text ->
            if (snapshot == null) FieldOfficeState() else state(source, snapshot.fieldOffice, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, FieldOfficeState())

    /** The slot's box: donated / not donated. */
    suspend fun toggle(slotId: String) {
        // A check-off on iOS (`tracker.toggle(.fieldOffice, …)` through the host's wrapper; `IslandWiringTests`
        // `testTheSlotAndScrapBoxesAreCheckOffsAndTheTradersControlsAreNot`). S8 wires the hook in `IslandSource.toggle`.
        source.toggle(IslandDomains.FIELD_OFFICE, slotId)
    }

    /** A slot's item chip: the item's detail. Writes nothing. */
    fun open(itemId: String) {
        openItem?.invoke(itemId)
    }

    /** The empty state's way out: show the donated slots, or clear the search (iOS `resolve`). Never a completion write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID: String = "island.fieldOffice"

        const val PLACEHOLDER: String = "Search fossils"
        const val SCREEN_NAME: String = "Field Office"
        const val EARNED_TEXT: String = "Earned"

        /** "1 of 2 donated". */
        fun donatedText(donated: Int, total: Int): String = "$donated of $total donated"

        /** "Earned 7 of 11 walnuts". */
        fun rewardTotalText(earned: Int, total: Int): String = "Earned $earned of $total walnuts"

        /** The list as [donatedIds], [options] and [searchText] leave it: iOS `reload()`. */
        internal fun state(
            source: IslandSource,
            donatedIds: Set<String>,
            options: ListDisplayOptions,
            searchText: String,
        ): FieldOfficeState {
            val collections = source.tables.fieldOfficeCollections
            val byGame = collections.sortedWith(compareBy<FieldOfficeCollection> { it.inGameOrder }.thenBy { it.name })
            val rewardLines = byGame.map { collection ->
                val progress = if (FieldOfficeProgress.isEarned(collection, donatedIds)) {
                    EARNED_TEXT
                } else {
                    donatedText(FieldOfficeProgress.donated(collection, donatedIds), collection.slots.size)
                }
                "${collection.name}: ${IslandText.walnuts(collection.walnutReward)} · $progress"
            }
            val rewardTotal = rewardTotalText(
                FieldOfficeProgress.earnedWalnuts(collections, donatedIds),
                collections.sumOf { it.walnutReward },
            )

            val query = StardewListSearch(searchText)
            val alphabetical = options.sort == ListSort.ALPHABETICAL
            fun shown(showCompleted: Boolean): List<FieldOfficeSection> {
                val ordered = if (alphabetical) {
                    collections.sortedWith(compareBy<FieldOfficeCollection> { it.name }.thenBy { it.inGameOrder })
                } else {
                    byGame
                }
                return ordered.mapNotNull { collection ->
                    var rows = collection.slots.mapIndexed { index, slot ->
                        val id = FieldOfficeProgress.slotId(collection, slot)
                        FieldOfficeSlotRow(
                            id, slot.itemId, source.itemName(slot.itemId), slot.quantity, id in donatedIds, index,
                        )
                    }
                    if (alphabetical) rows = rows.sortedWith(compareBy<FieldOfficeSlotRow> { it.name }.thenBy { it.id })
                    val collectionMatches = query.isActive && query.matches(collection.name)
                    val visible = rows.filter { showCompleted || !it.isDonated }
                        .filter { !query.isActive || collectionMatches || query.matches(it.name) }
                    if (visible.isEmpty()) {
                        null
                    } else {
                        FieldOfficeSection(collection.id, collection.name, rows.count { it.isDonated }, rows.size, visible)
                    }
                }
            }
            val sections = shown(options.showCompleted)
            val emptyState = if (sections.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                    filtersActive = query.isActive,
                )
            } else {
                null
            }
            return FieldOfficeState(true, sections, rewardLines, rewardTotal, emptyState, options, searchText)
        }
    }
}
