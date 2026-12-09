package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One roster entry, as drawn (iOS `AnimalRosterRow`). */
data class AnimalRosterRow(
    /** The entry's id ([RosterEntry.id]). */
    val id: String,
    /** "Clucky", "White Chicken ×2", "Cat". */
    val title: String,
    /** The type when the title is a name, then where it lives: "White Chicken · Coop", "Coop", "Pet". */
    val subtitle: String,
)

/** A section of the roster: one building, or Pets (iOS `AnimalRosterSection`). */
data class AnimalRosterSection(val id: String, val title: String, val rows: List<AnimalRosterRow>)

/** One snapshot of My animals (iOS `AnimalRosterViewModel` after `reload()`). */
data class AnimalRosterState(
    /** False until the current farm's roster has been read once: the list draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    val farmId: Long? = null,
    val sections: List<AnimalRosterSection> = emptyList(),
    /** [ListEmptyState.NoMatches] when the search hides every entry; never "all done" (nothing here is completed). */
    val emptyState: ListEmptyState? = null,
    /** The farm has no (drawable) animal or pet: the message row [AnimalsText.ROSTER_NONE_YET]. */
    val hasNone: Boolean = false,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    val rows: List<AnimalRosterRow> get() = sections.flatMap { it.rows }
    val shownTitles: List<String> get() = rows.map { it.title }
}

/**
 * My animals (ASV-466): iOS `AnimalRosterViewModel` (`AnimalRosterViewModel.swift:14-132` at `034ccf35`) over
 * ASV-465's [AnimalRosterStore] and [AnimalsBook].
 *
 * - `Patterns/List`: saved list [LIST_ID], placeholder [AnimalsText.ROSTER_PLACEHOLDER]; grouped by minimum building,
 *   Pets last; in-game (the wiki's order, then the order added) or A–Z by name ([AnimalsBook.resolved]). Nothing here
 *   is completed, so the sheet has no "Show completed" ([menu]). Search matches the display name and the type's name.
 * - A row opens the entry's page ([open]); "Add animal" opens the form ([openAdd]).
 * - [add], [update] and [remove] are edits (texts through [AnimalRosterStore], under its farm lock with a fresh read
 *   inside it), never check-offs; each runs on the farm current **when the write runs**.
 *
 * One source per farm id (A14, LANES rule 3): the roster is read per `currentFarm().map { it?.id }.distinctUntilChanged()`.
 * The domain is shared, so the model takes no player.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnimalRosterModel(
    private val store: FarmStore,
    private val book: AnimalsBook,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    private val roster = AnimalRosterStore(store)

    val search = MutableStateFlow("")

    /** Sort only, saved under [LIST_ID] (iOS `showsCompletedSection: false`). */
    val menu: ListDisplayOptionsMenu =
        ListDisplayOptionsMenu.saved(LIST_ID, displayOptions, showsCompletedSection = false)

    /** The host pushes an entry's page here (iOS `openEntry`). */
    var openEntry: ((String) -> Unit)? = null

    /** The host pushes the add form here (iOS `openEditor`). */
    var openEditor: (() -> Unit)? = null

    val state: StateFlow<AnimalRosterState> =
        combine(entries(), menu.options, search) { loaded, options, text ->
            val (farmId, entries) = loaded
            state(farmId, entries, options, text)
        }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, AnimalRosterState())

    /**
     * Adds an entry of [typeId] on the current farm (iOS `add`): a name makes it one animal, no name a group of
     * [count]. Returns the entry, or null with no farm.
     */
    suspend fun add(kind: RosterEntry.Kind, typeId: String, name: String?, count: Int): RosterEntry? {
        val farmId = currentFarmId() ?: return null
        val entry = RosterEntry(RosterEntry.newId(), kind, typeId, name, count)
        roster.add(farmId, entry)
        return entry
    }

    /** Renames entry [id] and sets its count (iOS `update`); nothing when the entry is gone. Its type stays. */
    suspend fun update(id: String, name: String?, count: Int) {
        val farmId = currentFarmId() ?: return
        val entry = roster.entry(farmId, id) ?: return
        roster.update(farmId, entry.renamed(name, count))
    }

    /** Removes the entry and its last-collected days (iOS `remove`). An edit: its ticked chores are left, unread. */
    suspend fun remove(id: String) {
        val farmId = currentFarmId() ?: return
        roster.remove(farmId, id)
    }

    fun open(id: String) {
        openEntry?.invoke(id)
    }

    fun openAdd() {
        openEditor?.invoke()
    }

    /** The empty state's way out: clear the search (iOS `resolve`). Never a write. */
    fun resolve(empty: ListEmptyState) {
        if (empty == ListEmptyState.NoMatches) search.value = ""
    }

    private suspend fun currentFarmId(): Long? = store.currentFarm().first()?.id

    /** The current farm's id and its roster, per farm id; null and empty with no farm. */
    private fun entries() = store.currentFarm().map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) flowOf(null to emptyList()) else roster.entries(id).map { id to it }
    }

    /** The list as [entries], [options] and [searchText] leave it (iOS `reload()`). */
    private fun state(
        farmId: Long?,
        entries: List<RosterEntry>,
        options: ListDisplayOptions,
        searchText: String,
    ): AnimalRosterState {
        val query = StardewListSearch(searchText)
        val resolved = book.resolved(entries, alphabetical = options.sort == ListSort.ALPHABETICAL)
        val hasNone = resolved.isEmpty()
        val result = ArrayList<AnimalRosterSection>()
        for (item in resolved) {
            if (query.isActive && !query.matches(item.displayName) && !query.matches(item.typeName)) continue
            val place = item.animal?.let { book.buildingName(it.buildingId) } ?: AnimalsText.PET
            val row = AnimalRosterRow(
                id = item.entry.id,
                title = item.displayName,
                subtitle = if (item.entry.name == null) place else AnimalsText.subtitle(item.typeName, place),
            )
            val last = result.lastOrNull()
            if (last != null && last.id == item.sectionId) result[result.size - 1] = last.copy(rows = last.rows + row)
            else result += AnimalRosterSection(item.sectionId, item.sectionTitle, listOf(row))
        }
        return AnimalRosterState(
            isLoaded = true,
            farmId = farmId,
            sections = result,
            emptyState = if (result.isEmpty() && !hasNone) ListEmptyState.NoMatches else null,
            hasNone = hasNone,
            options = options,
            search = searchText,
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R12). */
        const val LIST_ID = "animals.roster"
    }
}
