package com.pickledgames.stardewvalleyguide.ui.crafting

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.crafting.ChipRow
import com.pickledgames.stardewvalleyguide.crafting.MaterialsPickerModel
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSearchField
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * "Ingredients I have" (ASV-247), iOS `MaterialsPickerView` / `MaterialsPickerContent` (`Packages/CraftingFeature/
 * Sources/CraftingFeature/CraftingViews.swift:85-126` at `034ccf35`) and its host (`CraftingFeature.swift:163-185`)
 * over ASV-245's [MaterialsPickerModel]: the bar "Ingredients I have" with the farm line, the screen's own search
 * field ("Search ingredients", iOS `CraftingSearchField`), the centred "No results for …" row, then one check-off row
 * per chip: an item chip's sprite (a category chip's frame stays blank), the chip's title and "In season now" when it
 * is. The row and its box both choose or drop the chip (iOS `onToggle` and `onOpen` both call `toggle`).
 *
 * - The model follows [com.pickledgames.stardewvalleyguide.farm.FarmStore.currentFarm] (a farm switch re-reads the
 *   chips and the season); the list behind it re-reads the store on its own, so the model's `onChange` is not wired.
 * - A tap writes with [launchEdit] on this screen's (main) scope, so Back right after a tap cannot drop the write.
 * - The search text is held in this screen's saved state.
 * - With no farm yet the screen shows its bar and nothing else, as the recipe list does.
 */
@Composable
fun MaterialsPickerScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val farm by produceState<PickerFarm?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = PickerFarm(it) }
    }
    val graph by produceState<ItemGraph?>(null, deps.guideData) { value = deps.guideData.itemGraph() }
    var savedSearch by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val player = rememberChecklistPlayer()
    val model = remember(deps.farmStore, deps.guideData, player) {
        MaterialsPickerModel.forCurrentFarm(deps.guideData, deps.farmStore, scope, player).also { it.search.value = savedSearch }
    }
    LaunchedEffect(model) { model.search.collect { savedSearch = it } }
    val state by model.state.collectAsState()
    val search by model.search.collectAsState()
    val current = farm?.farm
    val loadedGraph = graph

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                MaterialsPickerModel.SCREEN_NAME,
                Modifier.padding(vertical = StardewSpace.s),
                // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
                farm = rememberShellFarmName(),
            )
            if (current != null && loadedGraph != null && state.isLoaded) {
                val list = rememberLazyListState()
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().testTag(MaterialsPickerMetric.LIST_TAG)
                        .closesKeyboardOnDrag(list.interactionSource),
                    state = list,
                    contentPadding = PaddingValues(bottom = StardewSpace.xl).clearOfAskBubble(),
                ) {
                    item(key = "crafting.materials.search") {
                        StardewSearchField(
                            value = search,
                            onValueChange = { model.search.value = it },
                            placeholder = MaterialsPickerModel.PLACEHOLDER,
                            modifier = Modifier
                                .testTag(MaterialsPickerMetric.SEARCH_TAG)
                                .padding(start = StardewSpace.m, end = StardewSpace.m, bottom = StardewSpace.s)
                                .fillMaxWidth(),
                        )
                    }
                    state.noResultsMessage?.let { message ->
                        item(key = "crafting.materials.noResults") {
                            StardewCenteredRow(message, Modifier.stardewRowInset())
                        }
                    }
                    items(state.rows, key = { "crafting.chip.${it.id}" }) { row ->
                        val toggle = { scope.launchEdit { model.toggle(row.id) }; Unit }
                        StardewRow(
                            title = row.chip.title,
                            subtitle = row.subtitle,
                            sprite = MaterialsPickerMetric.sprite(row, loadedGraph),
                            showsSprite = true,
                            isChecked = row.isSelected,
                            accessory = StardewRowAccessory.InPlace,
                            onToggle = toggle,
                            onOpen = toggle,
                            modifier = Modifier.testTag(MaterialsPickerMetric.ROW_TAG).stardewRowInset(),
                        )
                    }
                }
            }
        }
    }
}

/** One emission of the current farm: [farm] null when there is none. */
private class PickerFarm(val farm: StoredFarm?)

/** The picker's fixed values. */
object MaterialsPickerMetric {
    /** The picker's lazy list. */
    const val LIST_TAG: String = "crafting_materials_list"

    /** The search field (iOS `crafting.materials.search`). */
    const val SEARCH_TAG: String = "crafting_materials_search"

    /** Every chip row's test tag; its content description starts with the chip's title. */
    const val ROW_TAG: String = "crafting_chip_row"

    /** A chip's art name: an item chip's `spriteKey` (null draws nothing in the frame); a category chip has none. */
    fun sprite(row: ChipRow, graph: ItemGraph): String? = row.chip.itemId?.let { graph.item(it)?.spriteKey }
}
