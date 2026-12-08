package com.pickledgames.stardewvalleyguide.machines

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.MachineRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * What the Machines screens read: iOS `ArtisanFeatureDependencies`' tables (`ArtisanFeature.swift:12-61` at
 * `034ccf35`): the machines in table order ([MachineTables.machines]) and FarmCalc's catalog (items and machine
 * recipes, the recipes in `id` order).
 */
class ArtisanTables(
    val machines: List<MachineRow>,
    val catalog: FarmCalcCatalog,
) {
    private val recipesByMachine: Map<String, List<MachineRecipeRow>> = catalog.machineRecipes.groupBy { it.machineItemId }

    /** The machine [id] names; null when the table does not hold it. */
    fun machine(id: String): MachineRow? = machines.firstOrNull { it.id == id }

    /** The item's name in the Items table, else the machine's, else its raw id: no invented name (iOS `name(of:)`). */
    fun name(id: String): String = catalog.items[id]?.name ?: machine(id)?.name ?: id

    /** The recipes machine [machineId] runs, in the table's `id` order (iOS `recipes(of:)`). */
    fun recipes(machineId: String): List<MachineRecipeRow> = recipesByMachine[machineId].orEmpty()

    companion object {
        /** The bundled tables: `Machines.json` and FarmCalc's catalog over the active packs' items. */
        suspend fun load(guideData: GuideData): ArtisanTables =
            ArtisanTables(MachineTables(guideData).machines(), FarmCalcCatalog.load(guideData))
    }
}

/** One machine on the Machine list (iOS `MachineRow`): its box ("Owned"), its name, its source and recipe count. */
data class MachineListRow(
    val id: String,
    val name: String,
    /** "Crafting recipe learned at Farming level 8 · 6 recipes"; the source alone with no recipe. */
    val subtitle: String,
    val isOwned: Boolean,
)

/** One snapshot of the Machine list (iOS `MachineListViewModel` after `reload()`). */
data class MachineListState(
    /** False until the current farm's machines have been read once: the list draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    /** The farm the rows were read on; null with no farm. */
    val farmId: Long? = null,
    val rows: List<MachineListRow> = emptyList(),
    /** The shared empty-state row, when the search or hide-completed leaves nothing. */
    val emptyState: ListEmptyState? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    val names: List<String> get() = rows.map { it.name }
}

/**
 * The Machine list: iOS `MachineListViewModel` (`MachineViewModels.swift:23-104` at `034ccf35`) without the view.
 *
 * - Every machine of [ArtisanTables.machines], in-game by (`inGameOrder`, name) or A–Z by (name, `inGameOrder`).
 * - The search ([ArtisanText.PLACEHOLDER]) matches the machine's name or the name of any recipe output it makes.
 * - A row's subtitle is the source's text, then " · N recipes" (left out at 0).
 * - Saved under [LIST_ID]: the sort and show-completed; hide-completed hides the owned machines.
 * - The box ([toggleOwned]) is a check-off ([MachinesProgress]); the farm is the current one **when the write runs**,
 *   and the row is flipped from the stored flag, never from the drawn row.
 * - A row opens its machine ([openMachine], the screen pushes `machine/{id}`).
 *
 * **One source per farm id (A14, LANES rule 3).** The owned ids are read per `currentFarm().map { it?.id }
 * .distinctUntilChanged()`, so a day change or a rename never re-reads them. `machines` is a shared domain, so the
 * model takes no player (LANES rule 12 binds per-player domains); every co-op player writes the host's row.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MachineListModel(
    private val tables: ArtisanTables,
    private val store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    private val progress = MachinesProgress(store)

    /** The search field's text. */
    val search = MutableStateFlow("")

    /** Sort (In-game order, A–Z) and Completed, saved under [LIST_ID] (iOS `menu`). */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(LIST_ID, displayOptions)

    /** The host pushes the machine's page here (iOS `openMachine`). */
    var openMachine: ((String) -> Unit)? = null

    /** The list after every owned flag, farm switch, choice and keystroke. */
    val state: StateFlow<MachineListState> =
        combine(owned(), menu.options, search) { snapshot, options, text ->
            state(tables, snapshot.farmId, snapshot.owned, options, text)
        }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, MachineListState())

    /** The row's box: a check-off on the current farm, flipped from the stored flag (iOS `toggleOwned`). */
    suspend fun toggleOwned(id: String) {
        val farmId = store.currentFarm().first()?.id ?: return
        progress.toggleOwned(farmId, id)
    }

    fun open(id: String) {
        openMachine?.invoke(id)
    }

    /** The empty-state row's way out: show the owned machines, or clear the search (iOS `resolve`). */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    private class Owned(val farmId: Long?, val owned: Set<String>)

    private fun owned(): Flow<Owned> = store.currentFarm().map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) flowOf(Owned(null, emptySet())) else progress.ownedIds(id).map { Owned(id, it) }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R12). */
        const val LIST_ID: String = "artisan.machines"

        /** The list as [owned], [options] and [searchText] leave it (iOS `reload()`). */
        fun state(
            tables: ArtisanTables,
            farmId: Long?,
            owned: Set<String>,
            options: ListDisplayOptions,
            searchText: String,
        ): MachineListState {
            val query = StardewListSearch(searchText)
            val sorted = if (options.sort == ListSort.ALPHABETICAL) {
                tables.machines.sortedWith(compareBy<MachineRow>({ it.name }, { it.inGameOrder }))
            } else {
                tables.machines.sortedWith(compareBy<MachineRow>({ it.inGameOrder }, { it.name }))
            }
            val all = sorted
                .filter { machine ->
                    !query.isActive || query.matches(machine.name) ||
                        tables.recipes(machine.id).any { query.matches(tables.name(it.output.itemId)) }
                }
                .map { machine -> row(tables, machine, machine.id in owned) }
            val rows = if (options.showCompleted) all else all.filterNot { it.isOwned }
            val empty = if (rows.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = all.isNotEmpty(),
                    filtersActive = query.isActive,
                )
            } else {
                null
            }
            return MachineListState(
                isLoaded = true, farmId = farmId, rows = rows, emptyState = empty, options = options, search = searchText,
            )
        }

        /** A machine's row: "<source> · N recipes", the count left out at 0. */
        fun row(tables: ArtisanTables, machine: MachineRow, isOwned: Boolean): MachineListRow {
            val count = tables.recipes(machine.id).size
            val subtitle = listOfNotNull(machine.source.text, count.takeIf { it > 0 }?.let(ArtisanText::recipes))
                .joinToString(" · ")
            return MachineListRow(machine.id, machine.name, subtitle, isOwned)
        }
    }
}
