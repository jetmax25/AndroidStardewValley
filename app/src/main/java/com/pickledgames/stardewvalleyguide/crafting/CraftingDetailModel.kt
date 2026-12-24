package com.pickledgames.stardewvalleyguide.crafting

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The farm's flags on a recipe's page. */
data class CraftingDetailState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    val isCrafted: Boolean = false,
    val isLearned: Boolean = false,
)

/**
 * A recipe's page: "Crafted" and "Learned" (the farm's check-offs), what it makes (→ the item), its ingredients (each
 * item → the item; the categories as lines in one card) and how it is learned (a friendship unlock → the villager). A
 * port of iOS `CraftingDetailViewModel` (`Packages/CraftingFeature/Sources/CraftingFeature/CraftingViewModels.swift:316-409`
 * at `034ccf35`). Quantities are shown, never enforced.
 *
 * Made through [of] / [forCurrentFarm], which give null for an unknown recipe id. [progress] is the current farm's
 * [CraftingProgress] (null with no farm: nothing is ticked and a toggle writes nothing); a farm switch re-reads it.
 * The host wires [openItem] and [showVillager].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CraftingDetailModel private constructor(
    val recipe: CraftingRecipeRow,
    private val items: ItemGraph,
    private val progress: Flow<CraftingProgress?>,
    scope: CoroutineScope,
) {
    /** One item ingredient: "Wood × 50", opening [itemId]. */
    data class IngredientRow(val title: String, val itemId: String) {
        val id: String get() = itemId
    }

    /** Where the host pushes an item's page; null opens nothing. */
    var openItem: ((String) -> Unit)? = null

    /** Where the host shows a villager; null shows nothing. */
    var showVillager: ((String) -> Unit)? = null

    val state: StateFlow<CraftingDetailState> =
        progress.flatMapLatest { farm ->
            farm?.snapshot()?.map { snapshot ->
                CraftingDetailState(isLoaded = true, isCrafted = recipe.id in snapshot.crafted, isLearned = recipe.id in snapshot.learned)
            } ?: flowOf(CraftingDetailState(isLoaded = true))
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, CraftingDetailState())

    /** The bar title: the recipe's name. */
    val title: String get() = recipe.name

    /** "Makes Chest", "Makes Torch × 5". */
    val outputTitle: String
        get() = tr("Makes %@", CraftingStrings.quantity(recipe.outputQuantity, name(recipe.outputItemId)))

    /** The item ingredients, in the recipe's order. */
    val ingredientRows: List<IngredientRow>
        get() = recipe.ingredients.mapNotNull { ingredient ->
            ingredient.itemId?.let { IngredientRow(CraftingStrings.quantity(ingredient.count, name(it)), it) }
        }

    /** "Any Fish": the category ingredients, which open nothing (one card). */
    val categoryLines: List<String>
        get() = recipe.ingredients.mapNotNull { ingredient ->
            val category = ingredient.category
            if (ingredient.itemId != null || category == null) {
                null
            } else {
                CraftingStrings.quantity(ingredient.count, MaterialsPickerModel.anyCategory(category))
            }
        }

    /** "Artisan Equipment · Reach Farming level 3". */
    val unlockText: String get() = "${recipe.category} · ${recipe.unlock.text}"

    /** "Show Gus" for a friendship unlock that names its villager; null otherwise. */
    val villagerTitle: String? get() = unlockVillager?.let { trc("CraftingFeature", "Show %@", it) }

    private val unlockVillager: String?
        get() = recipe.unlock.villagerId.takeIf { recipe.unlock.kind == CraftingUnlockKind.FRIENDSHIP.raw }

    /** Flips Crafted as the store holds it now, for the player viewed now (a check-off); the state re-reads. */
    suspend fun toggleCrafted() {
        progress.first()?.forWrite()?.toggleCrafted(recipe.id)
    }

    /** Flips Learned as the store holds it now, for the player viewed now (a check-off, iOS D5); the state re-reads. */
    suspend fun toggleLearned() {
        progress.first()?.forWrite()?.toggleLearned(recipe.id)
    }

    fun openOutput() {
        openItem?.invoke(recipe.outputItemId)
    }

    fun open(row: IngredientRow) {
        openItem?.invoke(row.itemId)
    }

    /** A friendship unlock's villager; nothing for another kind. */
    fun openUnlock() {
        unlockVillager?.let { showVillager?.invoke(it) }
    }

    /** The item's name in the item graph, else its raw id: no invented name. iOS `name(of:)`. */
    private fun name(itemId: String): String = items.item(itemId)?.name ?: itemId

    companion object {
        val CRAFTED_TITLE: String get() = tr("Crafted")
        val LEARNED_TITLE: String get() = CraftingStrings.LEARNED
        val INGREDIENTS_TITLE: String get() = tr("Ingredients")
        val UNLOCK_TITLE: String get() = tr("How to learn it")

        /** The page for [recipeId] among [recipes]; null for an unknown id. */
        fun of(
            recipeId: String,
            recipes: List<CraftingRecipeRow>,
            items: ItemGraph,
            progress: Flow<CraftingProgress?>,
            scope: CoroutineScope,
        ): CraftingDetailModel? =
            recipes.firstOrNull { it.id == recipeId }?.let { CraftingDetailModel(it, items, progress, scope) }

        /**
         * [of] over the current farm ([FarmStore.currentFarm]) as [player] views it; a farm or player switch re-reads it,
         * and a toggle writes for the player viewed when it runs.
         */
        fun forCurrentFarm(
            recipeId: String,
            recipes: List<CraftingRecipeRow>,
            items: ItemGraph,
            store: FarmStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): CraftingDetailModel? = of(
            recipeId = recipeId,
            recipes = recipes,
            items = items,
            progress = CraftingProgress.forCurrentFarm(store, player),
            scope = scope,
        )

        /** [forCurrentFarm] with every bundled recipe ([craftingRecipeRows]) and the bundled item graph. */
        suspend fun forCurrentFarm(
            recipeId: String,
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): CraftingDetailModel? =
            forCurrentFarm(recipeId, guideData.craftingRecipeRows(), guideData.itemGraph(), store, scope, player)
    }
}
