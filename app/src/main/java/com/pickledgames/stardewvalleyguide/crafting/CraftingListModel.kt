package com.pickledgames.stardewvalleyguide.crafting

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** How a recipe is learned: iOS `GDCraftingRecipe.Unlock.Kind`, in its `allCases` order. [raw] is the data's value. */
enum class CraftingUnlockKind(val raw: String) {
    DEFAULT("default"),
    SKILL_LEVEL("skillLevel"),
    FRIENDSHIP("friendship"),
    PURCHASE("purchase"),
    QUEST("quest"),
    SPECIAL_ORDER("specialOrder"),
    MASTERY("mastery"),
    OTHER("other"),
    ;

    companion object {
        fun fromRaw(raw: String): CraftingUnlockKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** One recipe as the list draws it: iOS `CraftingRow` (`CraftingViewModels.swift:10-17`). */
data class CraftingRow(
    val id: String,
    val name: String,
    /** "Artisan Equipment · Reach Farming level 3", then " · Learned" when the farm marked it. */
    val subtitle: String,
    val isCrafted: Boolean,
    val outputItemId: String,
)

/**
 * The list's filters: this screen's session state, never saved (iOS D4: `crafting` has no extras key). Null
 * [category] / [unlockKind] is "All".
 */
data class CraftingFilters(
    val materialsOnly: Boolean = false,
    val learnedOnly: Boolean = false,
    val category: String? = null,
    val unlockKind: CraftingUnlockKind? = null,
) {
    val isActive: Boolean get() = materialsOnly || learnedOnly || category != null || unlockKind != null
}

/** One snapshot of the recipe list: iOS `CraftingListViewModel` after `reload()`. */
data class CraftingListState(
    /** False until the recipes and the farm's progress have been read once. */
    val isLoaded: Boolean = false,
    val rows: List<CraftingRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Crafted 3 / 149", over every recipe whatever the filters show. */
    val craftedText: String = "",
    /** "None chosen", "3 chosen": under "Ingredients I have". */
    val materialsSummary: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
    val filters: CraftingFilters = CraftingFilters(),
    /** The categories the Category filter offers, A–Z. */
    val categories: List<String> = emptyList(),
) {
    val shownNames: List<String> get() = rows.map { it.name }

    fun row(id: String): CraftingRow? = rows.firstOrNull { it.id == id }
}

/**
 * Every crafting recipe, in-game or A–Z, searched by name, with a "Crafted" box per farm ([CraftingProgress.CRAFTING])
 * and the header "Crafted X / Y" (Y = the recipes that count for Perfection): a port of iOS `CraftingListViewModel`
 * (`Packages/CraftingFeature/Sources/CraftingFeature/CraftingViewModels.swift:18-214` at `034ccf35`).
 *
 * - Opens hiding crafted recipes (saved list [LIST_ID], fallback `showCompleted = false`); only the sort and
 *   show-completed are saved.
 * - Filters (session state, [CraftingFilters]): "I have the materials" (every ingredient's chip chosen, presence
 *   only), Learned only, Category (A–Z), Unlock (iOS `Kind.allCases` order). "Materials" is the inline pill row
 *   ([PILL_KEYS]); the rest are in the filter sheet.
 * - [progress] is the current farm's [CraftingProgress] (null with no farm); a farm switch re-reads it.
 *
 * The screen collects [state], sets [search], draws [menu] and wires [openRecipe] / [openMaterials].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CraftingListModel(
    recipes: Flow<List<CraftingRecipeRow>>,
    private val progress: Flow<CraftingProgress?>,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    /** The search field's text ([CraftingStrings.PLACEHOLDER]). */
    val search = MutableStateFlow("")

    private val filters = MutableStateFlow(CraftingFilters())

    /** The list's "Sort & filter" choices: Sort and Completed saved under [LIST_ID], then the session filters. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
        listId = LIST_ID,
        store = displayOptions,
        fallback = ListDisplayOptions(showCompleted = false),
        extraSections = { listOf(materialsSection(), learnedSection(), categorySection(), unlockSection()) },
    )

    /** Where the host pushes a recipe's detail; null opens nothing. */
    var openRecipe: ((String) -> Unit)? = null

    /** Where the host pushes the materials picker; null opens nothing. */
    var openMaterials: (() -> Unit)? = null

    private val snapshots: Flow<CraftingSnapshot> =
        progress.flatMapLatest { it?.snapshot() ?: flowOf(CraftingSnapshot()) }

    val state: StateFlow<CraftingListState> =
        combine(recipes, snapshots, menu.options, search, filters) { rows, snapshot, options, text, chosen ->
            state(rows, snapshot, options, text, chosen)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, CraftingListState())

    /** The current filters (session state). */
    val currentFilters: StateFlow<CraftingFilters> get() = filters

    /** The row's box: flips Crafted as the store holds it now, for the player viewed now; the list re-reads. */
    suspend fun toggleCrafted(recipeId: String) {
        progress.first()?.forWrite()?.toggleCrafted(recipeId)
    }

    fun open(recipeId: String) {
        openRecipe?.invoke(recipeId)
    }

    fun openMaterialsPicker() {
        openMaterials?.invoke()
    }

    fun setMaterialsOnly(isOn: Boolean) = filtered { it.copy(materialsOnly = isOn) }
    fun setLearnedOnly(isOn: Boolean) = filtered { it.copy(learnedOnly = isOn) }
    fun setCategory(value: String?) = filtered { it.copy(category = value) }
    fun setUnlockKind(value: CraftingUnlockKind?) = filtered { it.copy(unlockKind = value) }

    /** Changes the session filters, then tells the menu's drawers (the open sheet) that its sections changed. */
    private fun filtered(change: (CraftingFilters) -> CraftingFilters) {
        filters.value = change(filters.value)
        menu.refresh()
    }

    /** The empty-state row's way out: show the crafted recipes, or clear the search and every filter. */
    fun resolve(emptyState: ListEmptyState) {
        when (emptyState) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> {
                filtered { CraftingFilters() }
                search.value = ""
            }
        }
    }

    private fun materialsSection(): ListDisplayOptionsMenu.Section {
        val on = filters.value.materialsOnly
        return ListDisplayOptionsMenu.Section(
            key = MATERIALS_SECTION_KEY,
            title = CraftingStrings.MATERIALS,
            choices = listOf(
                ListDisplayOptionsMenu.Choice(CraftingStrings.ALL_RECIPES, isOn = !on, isDefault = true) { setMaterialsOnly(false) },
                ListDisplayOptionsMenu.Choice(CraftingStrings.HAVE_MATERIALS, isOn = on) { setMaterialsOnly(true) },
            ),
        )
    }

    private fun learnedSection(): ListDisplayOptionsMenu.Section {
        val on = filters.value.learnedOnly
        return ListDisplayOptionsMenu.Section(
            key = LEARNED_SECTION_KEY,
            title = CraftingStrings.LEARNED,
            choices = listOf(
                ListDisplayOptionsMenu.Choice(CraftingStrings.ANY, isOn = !on, isDefault = true) { setLearnedOnly(false) },
                ListDisplayOptionsMenu.Choice(CraftingStrings.LEARNED_ONLY, isOn = on) { setLearnedOnly(true) },
            ),
        )
    }

    private fun categorySection(): ListDisplayOptionsMenu.Section {
        val chosen = filters.value.category
        val entries = listOf(CraftingStrings.ANY to null) + state.value.categories.map { it to it }
        return ListDisplayOptionsMenu.Section(
            key = CATEGORY_SECTION_KEY,
            title = CraftingStrings.CATEGORY,
            choices = entries.map { (title, value) ->
                ListDisplayOptionsMenu.Choice(title, isOn = value == chosen, isDefault = value == null) { setCategory(value) }
            },
        )
    }

    private fun unlockSection(): ListDisplayOptionsMenu.Section {
        val chosen = filters.value.unlockKind
        val entries = listOf(CraftingStrings.ANY to null) + CraftingUnlockKind.entries.map { CraftingStrings.title(it) to it }
        return ListDisplayOptionsMenu.Section(
            key = UNLOCK_SECTION_KEY,
            title = CraftingStrings.UNLOCK,
            choices = entries.map { (title, value) ->
                ListDisplayOptionsMenu.Choice(title, isOn = value == chosen, isDefault = value == null) { setUnlockKind(value) }
            },
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R12). */
        const val LIST_ID: String = "crafting"

        // Section keys: the stable English names a pill row matches; never localized (iOS SVG-538).
        const val MATERIALS_SECTION_KEY: String = "Materials"
        const val LEARNED_SECTION_KEY: String = "Learned"
        const val CATEGORY_SECTION_KEY: String = "Category"
        const val UNLOCK_SECTION_KEY: String = "Unlock"

        /** The sections the list header shows as pill rows: "Materials" only; the rest go in the sheet. */
        val PILL_KEYS: List<String> = listOf(MATERIALS_SECTION_KEY)

        /** The categories of [recipes], A–Z. */
        fun categoriesOf(recipes: List<CraftingRecipeRow>): List<String> = recipes.map { it.category }.distinct().sorted()

        /** Presence only: every ingredient's chip is chosen. iOS `hasMaterials`. */
        fun hasMaterials(recipe: CraftingRecipeRow, chosen: Set<String>): Boolean =
            recipe.ingredients.all { IngredientChip.id(it) in chosen }

        /** The list as the farm's [snapshot], [options], [searchText] and [filters] leave it: iOS `reload()`. */
        fun state(
            recipes: List<CraftingRecipeRow>,
            snapshot: CraftingSnapshot,
            options: ListDisplayOptions,
            searchText: String,
            filters: CraftingFilters,
        ): CraftingListState {
            val query = StardewListSearch(searchText)
            val (crafted, total) = CraftingProgress.craftedCount(recipes, snapshot.crafted)
            val sorted = when (options.sort) {
                ListSort.ALPHABETICAL -> recipes.sortedWith(compareBy<CraftingRecipeRow> { it.name }.thenBy { it.inGameOrder })
                ListSort.IN_GAME -> recipes.sortedWith(compareBy<CraftingRecipeRow> { it.inGameOrder }.thenBy { it.name })
            }
            fun shown(showCompleted: Boolean): List<CraftingRow> = sorted
                .filter { recipe ->
                    query.matches(recipe.name) &&
                        (filters.category == null || recipe.category == filters.category) &&
                        (filters.unlockKind == null || recipe.unlock.kind == filters.unlockKind.raw) &&
                        (!filters.learnedOnly || recipe.id in snapshot.learned) &&
                        (!filters.materialsOnly || hasMaterials(recipe, snapshot.materials))
                }
                .map { recipe ->
                    val learned = if (recipe.id in snapshot.learned) listOf(CraftingStrings.LEARNED) else emptyList()
                    CraftingRow(
                        id = recipe.id,
                        name = recipe.name,
                        subtitle = (listOf(recipe.category, recipe.unlock.text) + learned).joinToString(" · "),
                        isCrafted = recipe.id in snapshot.crafted,
                        outputItemId = recipe.outputItemId,
                    )
                }
                .filter { showCompleted || !it.isCrafted }
            val rows = shown(options.showCompleted)
            val emptyState = if (rows.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                    filtersActive = query.isActive || filters.isActive,
                )
            } else {
                null
            }
            return CraftingListState(
                isLoaded = true,
                rows = rows,
                emptyState = emptyState,
                craftedText = CraftingStrings.crafted(crafted, total),
                materialsSummary = if (snapshot.materials.isEmpty()) {
                    CraftingStrings.NONE_CHOSEN
                } else {
                    CraftingStrings.chosen(snapshot.materials.size)
                },
                options = options,
                search = searchText,
                filters = filters,
                categories = categoriesOf(recipes),
            )
        }

        /**
         * The model over the current farm ([FarmStore.currentFarm]) as [player] views it, with [recipes]: a farm or player
         * switch re-reads its progress; a box writes for the player viewed when it runs. With no farm nothing is crafted
         * and the box writes nothing.
         */
        fun forCurrentFarm(
            recipes: Flow<List<CraftingRecipeRow>>,
            store: FarmStore,
            displayOptions: ListDisplayOptionsStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): CraftingListModel = CraftingListModel(
            recipes = recipes,
            progress = CraftingProgress.forCurrentFarm(store, player),
            displayOptions = displayOptions,
            scope = scope,
        )

        /** [forCurrentFarm] with every bundled recipe, in the iOS loader's order ([craftingRecipeRows]). */
        fun forCurrentFarm(
            guideData: GuideData,
            store: FarmStore,
            displayOptions: ListDisplayOptionsStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): CraftingListModel =
            forCurrentFarm(flow { emit(guideData.craftingRecipeRows()) }, store, displayOptions, scope, player)
    }
}
