package com.pickledgames.stardewvalleyguide.crafting

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One chip as the picker draws it: iOS `ChipRow` (`CraftingViewModels.swift:219-226`). */
data class ChipRow(
    val chip: IngredientChip,
    val isSelected: Boolean,
    /** [MaterialsPickerModel.IN_SEASON_TEXT], or null. */
    val subtitle: String?,
) {
    val id: String get() = chip.id
}

/** One snapshot of the picker: iOS `MaterialsPickerViewModel` after `reload()`. */
data class MaterialsPickerState(
    /** False until the recipes, the item graph and the farm's chips have been read once. */
    val isLoaded: Boolean = false,
    /** Every distinct ingredient chip, by (title, id), whatever the search. */
    val chips: List<IngredientChip> = emptyList(),
    /** The chips the search leaves, each with whether the farm chose it and its "In season now" badge. */
    val rows: List<ChipRow> = emptyList(),
    val search: String = "",
    /** "No results for “zzz”" when the search finds nothing; null otherwise. */
    val noResultsMessage: String? = null,
) {
    fun row(id: String): ChipRow? = rows.firstOrNull { it.id == id }
}

/**
 * "Ingredients I have": every distinct ingredient of every recipe (items and categories), A–Z, searchable, each a chip
 * the farm keeps ([CraftingProgress.MATERIALS_ID], an edit, never a check-off), with "In season now" on a seasonal item
 * whose season is the farm's. A port of iOS `MaterialsPickerViewModel`
 * (`Packages/CraftingFeature/Sources/CraftingFeature/CraftingViewModels.swift:228-307` at `034ccf35`).
 *
 * - [progress] is the current farm's [CraftingProgress] (null with no farm: nothing is chosen and a tap writes
 *   nothing); [season] is the current farm's season. A farm switch re-reads both.
 * - The search is the screen's own field ([PLACEHOLDER]), not a list.
 *
 * The screen collects [state], sets [search] and calls [toggle].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MaterialsPickerModel(
    recipes: Flow<List<CraftingRecipeRow>>,
    items: Flow<ItemGraph>,
    private val progress: Flow<CraftingProgress?>,
    season: Flow<Season>,
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Told after every choice (the list re-reads its filter). The list also follows the store on its own. */
    var onChange: (() -> Unit)? = null

    private val catalog: Flow<Pair<List<IngredientChip>, ItemGraph>> =
        combine(recipes, items) { rows, graph -> chips(rows, graph) to graph }

    private val chosen: Flow<Set<String>> =
        progress.flatMapLatest { it?.snapshot()?.map { snapshot -> snapshot.materials } ?: flowOf(emptySet()) }

    val state: StateFlow<MaterialsPickerState> =
        combine(catalog, chosen, season, search) { (chips, graph), selected, farmSeason, text ->
            state(chips, graph::item, selected, farmSeason, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, MaterialsPickerState())

    /**
     * Chooses or drops [chipId] on the current farm for the player viewed now (sorted JSON text, none when empty), then
     * tells [onChange].
     */
    suspend fun toggle(chipId: String) {
        progress.first()?.forWrite()?.toggleMaterial(chipId)
        onChange?.invoke()
    }

    companion object {
        /** The screen's title, equal to the list's row that opens it. */
        val SCREEN_NAME: String get() = CraftingStrings.INGREDIENTS_I_HAVE

        /** The search placeholder. Frozen once shipped (iOS R12). */
        val PLACEHOLDER: String get() = tr("Search ingredients")

        val IN_SEASON_TEXT: String get() = tr("In season now")

        /** "Any Fish": a category chip's or line's words. */
        fun anyCategory(category: String): String = tr("Any %@", category)

        /**
         * Every distinct ingredient of [recipes] as a chip (the first ingredient to name a chip id wins), titled with
         * the item's name in [items] (else its raw id, no invented name) or "Any <Category>", by (title, id).
         */
        fun chips(recipes: List<CraftingRecipeRow>, items: ItemGraph): List<IngredientChip> {
            val chips = LinkedHashMap<String, IngredientChip>()
            for (ingredient in recipes.flatMap { it.ingredients }) {
                val id = IngredientChip.id(ingredient)
                if (id in chips) continue
                val itemId = ingredient.itemId
                val title = if (itemId != null) items.item(itemId)?.name ?: itemId else anyCategory(ingredient.category ?: "")
                chips[id] = IngredientChip(id = id, title = title, itemId = itemId)
            }
            return chips.values.sortedWith(compareBy<IngredientChip>({ it.title }, { it.id }))
        }

        /**
         * iOS D6: the item has sources, none of them all year (no seasons), [season] is among their seasons and they
         * list fewer than all four seasons. A category (no item) never qualifies.
         */
        fun isInSeason(item: ItemRow, season: Season): Boolean {
            if (item.sources.isEmpty() || item.sources.any { it.seasons.isEmpty() }) return false
            val seasons = item.sources.flatMap { it.seasons }.toSet()
            return season.raw in seasons && seasons.size < Season.entries.size
        }

        /** The picker as [chosen], [season] and [searchText] leave it: iOS `reload()`. */
        fun state(
            chips: List<IngredientChip>,
            item: (String) -> ItemRow?,
            chosen: Set<String>,
            season: Season,
            searchText: String,
        ): MaterialsPickerState {
            val query = StardewListSearch(searchText)
            val rows = chips
                .filter { query.matches(it.title) }
                .map { chip ->
                    val inSeason = chip.itemId?.let(item)?.let { isInSeason(it, season) } ?: false
                    ChipRow(chip = chip, isSelected = chip.id in chosen, subtitle = if (inSeason) IN_SEASON_TEXT else null)
                }
            return MaterialsPickerState(
                isLoaded = true,
                chips = chips,
                rows = rows,
                search = searchText,
                noResultsMessage = if (query.isActive && rows.isEmpty()) query.noResultsMessage else null,
            )
        }

        /**
         * The picker over the current farm ([FarmStore.currentFarm]) as [player] views it: its chips and its season
         * (spring with no farm, iOS `FarmContext.newFarmDefault`); a farm switch re-reads both, a player switch the chips.
         */
        fun forCurrentFarm(
            recipes: Flow<List<CraftingRecipeRow>>,
            items: Flow<ItemGraph>,
            store: FarmStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): MaterialsPickerModel {
            val farm = store.currentFarm()
            return MaterialsPickerModel(
                recipes = recipes,
                items = items,
                progress = CraftingProgress.forCurrentFarm(store, player),
                season = farm.map { it?.context?.season ?: Season.SPRING }.distinctUntilChanged(),
                scope = scope,
            )
        }

        /** [forCurrentFarm] with every bundled recipe ([craftingRecipeRows]) and the bundled item graph. */
        fun forCurrentFarm(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): MaterialsPickerModel = forCurrentFarm(
            recipes = flow { emit(guideData.craftingRecipeRows()) },
            items = flow { emit(guideData.itemGraph()) },
            store = store,
            scope = scope,
            player = player,
        )
    }
}
