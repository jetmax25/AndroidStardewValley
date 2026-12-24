package com.pickledgames.stardewvalleyguide.ui.crafting

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.crafting.CraftingFilters
import com.pickledgames.stardewvalleyguide.crafting.CraftingListModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingListState
import com.pickledgames.stardewvalleyguide.crafting.CraftingRow
import com.pickledgames.stardewvalleyguide.crafting.CraftingStrings
import com.pickledgames.stardewvalleyguide.crafting.CraftingUnlockKind
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Crafting recipe list (ASV-246), iOS `CraftingListView` / `CraftingListRows` (`Packages/CraftingFeature/Sources/
 * CraftingFeature/CraftingViews.swift:33-81` at `034ccf35`) and its host (`CraftingFeature.swift:131-161`) over
 * ASV-244's [CraftingListModel]: the bar "Crafting" with the farm line, `Patterns/List`'s header ("Search recipes",
 * "Sort & filter", the pill row "Materials"; Sort, Completed, Learned, Category and Unlock in the sheet), then the
 * "Crafted X / Y" fact card, the "Ingredients I have" row (opens `crafting/materials`) and one row per recipe: box =
 * Crafted, the output's sprite, the name and the category · unlock line; the row opens `crafting/{id}`.
 *
 * - The model is keyed on the store and its farm follows [com.pickledgames.stardewvalleyguide.farm.FarmStore.currentFarm]
 *   (a farm switch re-reads the progress). The search and the session filters are held in this screen's saved state, so
 *   they last while the screen is on the back stack (Back from a recipe); the sort and show-completed are saved with the
 *   list's options (`crafting`).
 * - With no farm yet the screen shows its bar and no list, as Cooking and Fishing: the Crafted box and the chosen
 *   materials have nowhere to be stored (iOS always has a farm, so its list is never without one).
 * - [tab] is the tab the list is on: the Checklists hub row's, or any tab when a recipe id the table does not hold
 *   falls back to the list (ASV-247, iOS `AppShellCoordinator.swift:2180-2185`); a recipe opens on that tab.
 */
@Composable
fun CraftingListScreen(deps: ChecklistsDependencies, tab: ShellTab = ShellTab.Checklists, modifier: Modifier = Modifier) {
    // The farm the list is read from; the bar's farm line is the shell's (BACKLOG 10.1.8, ASV-412).
    val farm by produceState<FarmState?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = FarmState(it) }
    }
    val graph by produceState<ItemGraph?>(null, deps.guideData) { value = deps.guideData.itemGraph() }
    var savedSearch by rememberSaveable { mutableStateOf("") }
    var savedFilters by rememberSaveable(stateSaver = CraftingListMetric.filtersSaver) { mutableStateOf(CraftingFilters()) }
    val scope = rememberCoroutineScope()
    val player = rememberChecklistPlayer()
    val model = remember(deps, tab, player) {
        CraftingListModel.forCurrentFarm(deps.guideData, deps.farmStore, deps.listDisplayOptions, scope, player).also { model ->
            model.search.value = savedSearch
            CraftingListMetric.restore(model, savedFilters)
            model.openRecipe = { id -> deps.push(CraftingRoutes.recipe(tab, id)) }
            model.openMaterials = { deps.push(CraftingRoutes.materials(tab)) }
        }
    }
    LaunchedEffect(model) { model.search.collect { savedSearch = it } }
    LaunchedEffect(model) { model.currentFilters.collect { savedFilters = it } }
    val state by model.state.collectAsState()
    val current = farm?.farm
    val loadedGraph = graph

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                CraftingStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = rememberShellFarmName(),
                coop = rememberCoopChrome(CoopScreen.CRAFTING),
            )
            // The rows and the graph their sprites come from arrive together, so a row never redraws its art.
            if (current != null && loadedGraph != null && state.isLoaded) {
                CraftingList(
                    model = model,
                    state = state,
                    sprite = { row -> loadedGraph.item(row.outputItemId)?.spriteKey },
                    // An edit leaving the page cannot cancel ([launchEdit]).
                    onToggle = { row -> scope.launchEdit { model.toggleCrafted(row.id) } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** One emission of the current farm: [farm] null when there is none. */
private class FarmState(val farm: StoredFarm?)

/**
 * The list under the bar, over [model]'s [state]. [sprite] is a row's art name (the output item's `spriteKey`; null
 * draws the frame blank). The menu's saved options and the session filters are collected here, so the pills and
 * "Sort & filter · n" redraw when either changes; the open sheet redraws through `menu.refresh()`, which the model calls
 * on each session filter ([CraftingListModel]).
 */
@Composable
private fun CraftingList(
    model: CraftingListModel,
    state: CraftingListState,
    sprite: (CraftingRow) -> String?,
    onToggle: (CraftingRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val menu = model.menu
    val options by menu.options.collectAsState()
    val search by model.search.collectAsState()
    val filters by model.currentFilters.collectAsState()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val layout = remember(menu, options, filters, state.categories) { menu.layout(CraftingListModel.PILL_KEYS) }

    StardewListScreen(
        placeholder = CraftingStrings.PLACEHOLDER,
        search = search,
        onSearchChange = { model.search.value = it },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        pills = layout.pillSections(),
        onSelectPill = { section, choice -> layout.select(section, choice) },
        emptyState = state.emptyState,
        onEmptyState = { model.resolve(it) },
        modifier = modifier,
    ) {
        item(key = "crafting.count") {
            StardewFactCard(
                listOf(state.craftedText),
                Modifier.testTag(CraftingListMetric.COUNT_TAG).stardewRowInset().padding(bottom = StardewSpace.s),
            )
        }
        item(key = "crafting.materials") {
            StardewRow(
                title = CraftingStrings.INGREDIENTS_I_HAVE,
                subtitle = state.materialsSummary,
                onOpen = { model.openMaterialsPicker() },
                modifier = Modifier.testTag(CraftingListMetric.MATERIALS_TAG).stardewRowInset(),
            )
        }
        stardewColumnItems(state.rows, "crafting", key = { "crafting.recipe.${it.id}" }) { row, _ ->
            StardewRow(
                title = row.name,
                subtitle = row.subtitle,
                sprite = sprite(row),
                showsSprite = true,
                isChecked = row.isCrafted,
                onToggle = { onToggle(row) },
                onOpen = { model.open(row.id) },
                modifier = Modifier.testTag(CraftingListMetric.ROW_TAG).stardewRowInset(),
            )
        }
    }
    if (sheetOpen) {
        // The model calls `menu.refresh()` on each session filter, so the open sheet redraws on its own.
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = CraftingListModel.PILL_KEYS)
    }
}

/** The list's fixed values. */
object CraftingListMetric {
    /** The "Crafted X / Y" card's test tag (iOS `crafting.count`). */
    const val COUNT_TAG: String = "crafting_count"

    /** The "Ingredients I have" row's test tag (iOS `crafting.materials`). */
    const val MATERIALS_TAG: String = "crafting_materials"

    /** Every recipe row's test tag; its content description starts with the recipe's name. */
    const val ROW_TAG: String = "crafting_list_row"

    /** The session filters as saved state: materials, learned, category (null "All"), unlock kind's raw value. */
    internal val filtersSaver: Saver<CraftingFilters, Any> = listSaver(
        save = { listOf(it.materialsOnly, it.learnedOnly, it.category, it.unlockKind?.raw) },
        restore = { saved ->
            CraftingFilters(
                materialsOnly = saved[0] as Boolean,
                learnedOnly = saved[1] as Boolean,
                category = saved[2] as String?,
                unlockKind = (saved[3] as String?)?.let(CraftingUnlockKind::fromRaw),
            )
        },
    )

    /** Puts [filters] back on a new [model] (the screen came back from the back stack). */
    internal fun restore(model: CraftingListModel, filters: CraftingFilters) {
        model.setMaterialsOnly(filters.materialsOnly)
        model.setLearnedOnly(filters.learnedOnly)
        model.setCategory(filters.category)
        model.setUnlockKind(filters.unlockKind)
    }
}
