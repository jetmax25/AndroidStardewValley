package com.pickledgames.stardewvalleyguide.machines

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farmcalc.MachineRecipeRow
import com.pickledgames.stardewvalleyguide.farmcalc.MachineValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One recipe on a machine's page (iOS `MachineDetailViewModel.RecipeRow`); the row opens [outputItemId]'s item page. */
data class MachineRecipeListRow(
    /** The recipe's table id (`keg:wine`). */
    val id: String,
    /** "Any Fruit → Wine", "5 × Grapes → Raisins". */
    val title: String,
    /** "6.3 days · 3 × the input's price", "50 minutes · 2 × the input's price + 50g · uses 1 Coal". */
    val detail: String,
    val outputItemId: String,
)

/** The page's "Owned" box as last read (iOS `isOwned`). */
data class MachineDetailState(
    /** False until the current farm's flag has been read once. */
    val isLoaded: Boolean = false,
    /** The farm the flag was read on; null with no farm. */
    val farmId: Long? = null,
    val isOwned: Boolean = false,
)

/**
 * A machine's page: iOS `MachineDetailViewModel` (`MachineViewModels.swift:111-182` at `034ccf35`) without the view.
 * Built through [of], which gives no model for an id the table does not hold: the route then shows the Machines root
 * instead (iOS `openSearchResult`, `AppShellCoordinator.swift:2168-2173`; ASV-463).
 *
 * - "Owned" ([ArtisanText.OWNED_TITLE]) is the Machine list's flag on the current farm ([MachinesProgress]); its box
 *   ([toggleOwned]) is a check-off, flipped from the stored flag on the farm current **when the write runs**.
 * - "Open <machine>" ([openTitle]) opens the machine's own item page ([openMachineItem]).
 * - The Recipes plank ([ArtisanText.RECIPES_TITLE], [recipeRows]): the machine's recipes in the table's `id` order, each
 *   opening its output's item page ([open]).
 *
 * The flag is read per `currentFarm().map { it?.id }.distinctUntilChanged()` (A14, LANES rule 3); `machines` is shared,
 * so the model takes no player.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MachineDetailModel private constructor(
    val machine: MachineRow,
    private val tables: ArtisanTables,
    private val store: FarmStore,
    scope: CoroutineScope,
    private val openItem: (String) -> Unit,
) {
    private val progress = MachinesProgress(store)

    /** "Open Keg": the machine's own item page. */
    val openTitle: String = ArtisanText.open(machine.name)

    /** The machine's recipes, in the table's `id` order. */
    val recipeRows: List<MachineRecipeListRow> = tables.recipes(machine.id).map { recipeRow(tables, it) }

    val state: StateFlow<MachineDetailState> =
        store.currentFarm().map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
            if (id == null) {
                flowOf(MachineDetailState(isLoaded = true))
            } else {
                progress.ownedIds(id).map { MachineDetailState(isLoaded = true, farmId = id, isOwned = machine.id in it) }
            }
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, MachineDetailState())

    /** The "Owned" box: a check-off on the current farm, flipped from the stored flag (iOS `toggleOwned`). */
    suspend fun toggleOwned() {
        val farmId = store.currentFarm().first()?.id ?: return
        progress.toggleOwned(farmId, machine.id)
    }

    fun openMachineItem() {
        openItem(machine.id)
    }

    fun open(row: MachineRecipeListRow) {
        openItem(row.outputItemId)
    }

    companion object {
        /** The page of machine [machineId]; null for an id [tables] does not hold (iOS `init?`). */
        fun of(
            machineId: String,
            tables: ArtisanTables,
            store: FarmStore,
            scope: CoroutineScope,
            openItem: (String) -> Unit = {},
        ): MachineDetailModel? =
            tables.machine(machineId)?.let { MachineDetailModel(it, tables, store, scope, openItem) }

        /**
         * A recipe's row (iOS `recipeRows`): "N × Input → Output" (the count only above 1; "Any <category>" for a
         * category), and "time · <p>g each" or "<m> × the input's price[ + <a>g]", then "uses N <fuel>".
         */
        fun recipeRow(tables: ArtisanTables, recipe: MachineRecipeRow): MachineRecipeListRow {
            val input = recipe.input
            val inputName = input.itemId?.let(tables::name) ?: input.category?.let(ArtisanText::anyOf) ?: "?"
            val inputText = if (input.quantity > 1) "${input.quantity} × $inputName" else inputName
            val parts = buildList {
                add(ArtisanText.time(recipe.processingTime))
                add(
                    when (val value = recipe.value) {
                        is MachineValue.Fixed -> ArtisanText.each(value.price)
                        is MachineValue.Formula -> ArtisanText.formula(value.multiplier, value.addend)
                    },
                )
                recipe.fuel?.let { add(ArtisanText.uses(it.quantity, tables.name(it.itemId))) }
            }
            return MachineRecipeListRow(
                id = recipe.id,
                title = "$inputText → ${tables.name(recipe.output.itemId)}",
                detail = parts.joinToString(" · "),
                outputItemId = recipe.output.itemId,
            )
        }
    }
}
