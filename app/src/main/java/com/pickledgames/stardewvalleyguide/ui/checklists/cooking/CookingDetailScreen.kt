package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.DishDetail
import com.pickledgames.stardewvalleyguide.checklists.cooking.DishIngredient
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsBlock
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsQuality
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileItem
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileSection
import com.pickledgames.stardewvalleyguide.ui.design.rememberStardewTileColumns
import com.pickledgames.stardewvalleyguide.ui.design.rememberToggleThenGoBack
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewReport
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.design.stardewTileItems
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * The dish detail (ASV-220), iOS `CookingDetailViewController` (`Packages/CookingFeature/Sources/CookingFeature/
 * CookingDetailViewController.swift:1-200` at `034ccf35`) over ASV-207's [CookingModel.detail]: the bar with the dish's
 * name alone (iOS sets only `title = recipe.name`; a detail has no farm line), shown from the first frame the id
 * resolves; the framed header (sprite, name); ASV-210's stats block with one normal-quality row and no
 * star; a "Recipe" plank over the ingredients as framed tiles ("x2" over "Egg"); a "How To Get" plank over a centred
 * row per source ("—" with none); "Mark Complete" / "Mark Incomplete" at the foot.
 *
 * [itemId] is the route's id, the dish's **item** id (`(O)194`), as item detail's "Cooking details" opens it (iOS
 * `AppShellCoordinator.swift:2392-2394`); [CookingModel.dishId] maps it to the dish's `legacyKey`. An id no dish has
 * shows the Cooking list ([CookingScreen]) instead.
 *
 * An ingredient with an item id is a tile that opens its item screen ([ChecklistsDependencies.openItem]); the generic
 * "Fish" of Sashimi and Maki Roll has none and is an inert tile (iOS SVG-177). The toggle flips the dish's cooked flag
 * (`eventIds` / `legacyKey`, [CookingModel.toggle]), then goes back ([onBack]), as iOS calls `onToggle` and then
 * `popViewController` (D1), through the shared [rememberToggleThenGoBack] (ASV-216): Back cannot cancel the write, and
 * it acts **once per visit**: a second tap while the popped page fades out (it stays composed and on top for the
 * NavHost's exit transition) is dropped, both because the entry is no longer resumed and by a remembered one-shot
 * flag. Its title and
 * TalkBack state ("Cooked, checked") follow the store, so reopening the page shows the new state (iOS `retitleToggle`
 * in `viewWillAppear`). [onBack] defaults to the activity's back dispatcher, which pops the shell's tab stack.
 *
 * With no farm yet the screen shows its bar and nothing under it, as the list does: there is nowhere to store a dish.
 */
@Composable
fun CookingDetailScreen(
    itemId: String,
    deps: ChecklistsDependencies,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = rememberBack(),
) {
    val player = rememberChecklistPlayer()
    val model = remember(deps.farmStore, deps.guideData, deps.listDisplayOptions, player) {
        CookingModel(deps.farmStore, deps.guideData, deps.listDisplayOptions, player)
    }
    val lookup by produceState<DishLookup?>(null, deps.guideData, itemId) {
        val row = CookingModel.dishRows(deps.guideData).firstOrNull { it.id == itemId }
        value = DishLookup(row?.legacyKey, row?.name.orEmpty())
    }
    val found = lookup
    if (found == null) {
        // The id resolves off the table in a frame or two: the page's background meanwhile.
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val dishId = found.dishId
    if (dishId == null) {
        CookingScreen(deps, modifier)
        return
    }
    // The farm the toggle writes to (no bar line: iOS gives a detail only its title).
    val farm by produceState<DetailFarm?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = DetailFarm(it) }
    }
    val current = farm?.farm
    // Keyed on the farm's id, so another farm's save never shows; the graph the sprites come from arrives with it.
    val loaded by produceState<LoadedDish?>(null, model, dishId, current?.id) {
        value = null
        if (current != null) {
            val graph = deps.guideData.itemGraph()
            model.detail(current, dishId).collect { detail -> value = detail?.let { LoadedDish(it, graph) } }
        }
    }
    val scope = rememberCoroutineScope()
    // One toggle per visit, only while resumed: the popped page stays tappable through the exit fade (ASV-220 review).
    val toggleThenGoBack = rememberToggleThenGoBack(scope, onBack)
    val shown = loaded
    // iOS `ReportableScreen`: "Dish: Fried Egg", read when tapped (ASV-352).
    val report = stardewReport(deps.feedback) { CookingDetailMetric.reportContext(found.name) }
    CookingDetail(
        detail = shown?.detail,
        barTitle = found.name,
        onReport = report,
        sprite = { id, name -> CookingListMetric.itemSprite(id, name, shown?.graph) },
        onOpenItem = deps.openItem,
        onToggle = {
            val detail = shown?.detail
            if (current != null && detail != null) toggleThenGoBack { model.toggle(current, detail.dish) }
        },
        modifier = modifier,
    )
}

/** Back as the system Back does: the activity's [androidx.activity.OnBackPressedDispatcher] (the shell's NavHost). */
@Composable
private fun rememberBack(): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher) { { dispatcher?.onBackPressed() } }
}

/** The route's item id resolved: [dishId] null when no dish is that item; [name] the bar title. */
private class DishLookup(val dishId: Int?, val name: String)

/** One emission of the current farm: [farm] null when there is none. */
private class DetailFarm(val farm: StoredFarm?)

/** One read of the dish on the farm, with the item graph its sprites come from. */
private class LoadedDish(val detail: DishDetail, val graph: ItemGraph)

/**
 * The page over [detail] (null while it loads, or with no farm: the bar alone), under [barTitle] alone. [sprite] is iOS `deps.sprite(itemID, name)`: the art for an item id, or for a name with no item. Split from
 * [CookingDetailScreen] so the page can be driven without a shell. [onReport] is the bar's Report ([StardewBarTitle]);
 * null draws none.
 *
 * One lazy list, as iOS's one table: header and stats (iOS `tableHeaderView`), the two planked sections (sticky, as a
 * plain table's section headers), the toggle (iOS `tableFooterView`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CookingDetail(
    detail: DishDetail?,
    barTitle: String,
    sprite: (itemId: String?, name: String) -> String?,
    onOpenItem: (String) -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onReport: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(barTitle, Modifier.padding(vertical = StardewSpace.s), onReport = onReport)
            if (detail != null) {
                val tiles = remember(detail.ingredients, sprite, onOpenItem) {
                    detail.ingredients.map { CookingDetailMetric.tile(it, sprite, onOpenItem) }
                }
                val sections = listOf(StardewTileSection(tiles, StardewPlankForm.Plain(CookingStrings.RECIPE)))
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val columns = rememberStardewTileColumns(remember(tiles) { tiles.map { it.form } }, maxWidth)
                    LazyColumn(
                        Modifier.fillMaxSize().testTag(CookingDetailMetric.LIST_TAG),
                        contentPadding = PaddingValues(bottom = StardewSpace.xl).clearOfAskBubble(),
                    ) {
                        item(key = "cooking.detail.top") {
                            Column(
                                Modifier.padding(start = StardewSpace.s, end = StardewSpace.s, bottom = StardewSpace.s),
                            ) {
                                StardewDetailHeader(
                                    name = detail.name,
                                    art = StardewDetailArt.Sprite(sprite(detail.itemId, detail.name)),
                                )
                                StardewStatsBlock(listOf(CookingDetailMetric.statsRow(detail)))
                            }
                        }
                        stardewTileItems(sections, columns, keyPrefix = "cooking.detail.recipe")
                        stickyHeader(key = "cooking.detail.howToGet") {
                            StardewPlank(StardewPlankForm.Plain(CookingStrings.HOW_TO_GET))
                        }
                        itemsIndexed(detail.sources, key = { index, _ -> "cooking.detail.source.$index" }) { _, source ->
                            StardewCenteredRow(source, Modifier.stardewRowInset())
                        }
                        item(key = "cooking.detail.toggle") {
                            StardewButton(
                                title = CookingStrings.toggleTitle(detail.isCompleted),
                                onClick = onToggle,
                                modifier = Modifier
                                    .padding(StardewSpace.l)
                                    .testTag(CookingDetailMetric.TOGGLE_TAG)
                                    .semantics {
                                        stateDescription = CookingStrings.cookedState(detail.isCompleted)
                                        selected = detail.isCompleted
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The dish detail's fixed values and its pieces built from the model. */
object CookingDetailMetric {
    /** The page's lazy list. */
    const val LIST_TAG: String = "cooking_detail_list"

    /** The Mark Complete / Mark Incomplete button. */
    const val TOGGLE_TAG: String = "cooking_detail_toggle"

    /** The bar Report's context, "Dish: Fried Egg" (iOS `CookingDetailViewController.reportContext`). */
    fun reportContext(name: String): String = "Dish: $name"

    /** The one stats row: normal quality, no star, gold / health / energy (iOS `statRow`). */
    fun statsRow(detail: DishDetail): StardewStatsRow = StardewStatsRow(
        quality = StardewStatsQuality.Normal,
        gold = detail.stats.gold,
        health = detail.stats.health,
        energy = detail.stats.energy,
    )

    /**
     * An ingredient's tile (iOS `ingredientTiles`): its sprite by item id, else by name; a tap that opens its item
     * screen only when it has an item id, so the generic "Fish" is inert.
     */
    fun tile(
        ingredient: DishIngredient,
        sprite: (itemId: String?, name: String) -> String?,
        onOpenItem: (String) -> Unit,
    ): StardewTileItem {
        val form = StardewTileForm.Ingredient(ingredient.name, sprite(ingredient.itemId, ingredient.name), ingredient.count)
        val itemId = ingredient.itemId ?: return StardewTileItem(form)
        return StardewTileItem(form, onClick = { onOpenItem(itemId) })
    }
}
