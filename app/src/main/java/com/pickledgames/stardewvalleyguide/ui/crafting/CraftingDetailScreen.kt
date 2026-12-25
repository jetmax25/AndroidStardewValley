package com.pickledgames.stardewvalleyguide.ui.crafting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.crafting.CraftingDetailModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingDetailState
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * A recipe's page (ASV-247), iOS `CraftingDetailView` / `CraftingDetailContent` (`Packages/CraftingFeature/Sources/
 * CraftingFeature/CraftingViews.swift:169-223` at `034ccf35`) and its host (`CraftingFeature.swift:187-208`) over
 * ASV-245's [CraftingDetailModel]: the bar with the recipe's name alone (iOS sets only `title`), the name as the
 * page's heading (`screenTitle`), the rows Crafted (box), Learned (box) and "Makes …" (the output's sprite, opens the
 * item), the plank "How to learn it" over a fact card ("Artisan Equipment · Reach Farming level 3") and, for a
 * friendship unlock, "Show Gus" (the villager, pushed on [tab]), then the plank "Ingredients" over one row per item
 * ingredient (opens the item) and a fact card of the category ingredients ("Any Fish").
 *
 * - Crafted and Learned are check-offs written in place with [launchEdit] (iOS writes and reloads; it does not go
 *   back), and the boxes follow the store, so the list's box and this page's agree.
 * - [recipeId] is the route's id; an id the table does not hold shows the recipe list on [tab] (iOS
 *   `openSearchResult`'s crafting case, `AppShellCoordinator.swift:2180-2185`).
 * - The model follows the current farm (a farm switch re-reads its flags). With no farm yet the page shows its bar
 *   and nothing under it, as the list does.
 */
@Composable
fun CraftingDetailScreen(
    recipeId: String,
    tab: ShellTab,
    deps: ChecklistsDependencies,
    modifier: Modifier = Modifier,
) {
    val catalog by produceState<RecipeCatalog?>(null, deps.guideData) {
        value = RecipeCatalog(deps.guideData.craftingRecipeRows(), deps.guideData.itemGraph())
    }
    val loaded = catalog
    if (loaded == null) {
        // The table loads in a frame or two: the page's background meanwhile.
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val scope = rememberCoroutineScope()
    val player = rememberChecklistPlayer()
    val model = remember(loaded, recipeId, deps, tab, player) {
        CraftingDetailModel.forCurrentFarm(recipeId, loaded.recipes, loaded.graph, deps.farmStore, scope, player)?.also { model ->
            model.openItem = deps.openItem
            model.showVillager = { name -> deps.push(CraftingRoutes.villager(tab, name)) }
        }
    }
    if (model == null) {
        CraftingListScreen(deps, tab, modifier)
        return
    }
    val farm by produceState<DetailFarm?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = DetailFarm(it) }
    }
    val state by model.state.collectAsState()
    CraftingDetail(
        model = model,
        state = state.takeIf { farm?.farm != null },
        sprite = { itemId -> loaded.graph.item(itemId)?.spriteKey },
        onToggleCrafted = { scope.launchEdit { model.toggleCrafted() } },
        onToggleLearned = { scope.launchEdit { model.toggleLearned() } },
        modifier = modifier,
    )
}

/** Every recipe and the item graph the names and sprites come from, read once. */
private class RecipeCatalog(val recipes: List<CraftingRecipeRow>, val graph: ItemGraph)

/** One emission of the current farm: [farm] null when there is none. */
private class DetailFarm(val farm: StoredFarm?)

/**
 * The page over [model] under the bar, once [state] is loaded (null, or not yet loaded: the bar alone). [sprite] is
 * an item's art name (its `spriteKey`; null draws nothing in the frame).
 */
@Composable
private fun CraftingDetail(
    model: CraftingDetailModel,
    state: CraftingDetailState?,
    sprite: (itemId: String) -> String?,
    onToggleCrafted: () -> Unit,
    onToggleLearned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(model.title, Modifier.padding(vertical = StardewSpace.s))
            if (state != null && state.isLoaded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag(CraftingDetailMetric.PAGE_TAG)
                        .verticalScroll(rememberScrollState()).clearOfAskBubble()
                        .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m),
                ) {
                    Text(
                        model.recipe.name,
                        style = StardewTheme.textStyle(StardewTextRole.ScreenTitle),
                        modifier = Modifier.semantics { heading() },
                    )
                    Column {
                        StardewRow(
                            title = CraftingDetailModel.CRAFTED_TITLE,
                            isChecked = state.isCrafted,
                            accessory = StardewRowAccessory.InPlace,
                            onToggle = onToggleCrafted,
                            onOpen = onToggleCrafted,
                            modifier = Modifier.testTag(CraftingDetailMetric.CRAFTED_TAG),
                        )
                        StardewRow(
                            title = CraftingDetailModel.LEARNED_TITLE,
                            isChecked = state.isLearned,
                            accessory = StardewRowAccessory.InPlace,
                            onToggle = onToggleLearned,
                            onOpen = onToggleLearned,
                            modifier = Modifier.testTag(CraftingDetailMetric.LEARNED_TAG),
                        )
                        StardewRow(
                            title = model.outputTitle,
                            sprite = sprite(model.recipe.outputItemId),
                            showsSprite = true,
                            onOpen = { model.openOutput() },
                            modifier = Modifier.testTag(CraftingDetailMetric.OUTPUT_TAG),
                        )
                    }
                    StardewPlank(StardewPlankForm.Plain(CraftingDetailModel.UNLOCK_TITLE))
                    StardewFactCard(listOf(model.unlockText), Modifier.testTag(CraftingDetailMetric.UNLOCK_TAG))
                    model.villagerTitle?.let { villager ->
                        StardewRow(
                            title = villager,
                            onOpen = { model.openUnlock() },
                            modifier = Modifier.testTag(CraftingDetailMetric.VILLAGER_TAG),
                        )
                    }
                    StardewPlank(StardewPlankForm.Plain(CraftingDetailModel.INGREDIENTS_TITLE))
                    Column {
                        model.ingredientRows.forEach { row ->
                            StardewRow(
                                title = row.title,
                                sprite = sprite(row.itemId),
                                showsSprite = true,
                                onOpen = { model.open(row) },
                                modifier = Modifier.testTag(CraftingDetailMetric.INGREDIENT_TAG),
                            )
                        }
                    }
                    if (model.categoryLines.isNotEmpty()) {
                        StardewFactCard(model.categoryLines, Modifier.testTag(CraftingDetailMetric.CATEGORIES_TAG))
                    }
                    Spacer(Modifier.height(StardewSpace.xl))
                }
            }
        }
    }
}

/** The recipe page's fixed values. */
object CraftingDetailMetric {
    /** The page's scrolling column. */
    const val PAGE_TAG: String = "crafting_detail_page"
    const val CRAFTED_TAG: String = "crafting_detail_crafted"
    const val LEARNED_TAG: String = "crafting_detail_learned"

    /** The "Makes …" row. */
    const val OUTPUT_TAG: String = "crafting_detail_output"

    /** The "How to learn it" fact card. */
    const val UNLOCK_TAG: String = "crafting_detail_unlock"

    /** The "Show <villager>" row of a friendship unlock. */
    const val VILLAGER_TAG: String = "crafting_detail_villager"

    /** Every item ingredient's row; its content description is the row's title ("Wood × 40"). */
    const val INGREDIENT_TAG: String = "crafting_detail_ingredient"

    /** The category ingredients' fact card. */
    const val CATEGORIES_TAG: String = "crafting_detail_categories"
}
