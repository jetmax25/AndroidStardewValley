package com.pickledgames.stardewvalleyguide.ui.extras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.extras.FishPondCatalog
import com.pickledgames.stardewvalleyguide.extras.FishPondDetailModel
import com.pickledgames.stardewvalleyguide.extras.FishPondDetailState
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The pond page's test tags (iOS accessibility identifiers). */
object FishPondTags {
    /** The page's scrolling column. */
    const val SCREEN: String = "extras.pond"
    const val ADD: String = "extras.pond.add"
    const val CAPACITY: String = "extras.pond.capacity"
    const val NO_QUEST: String = "extras.pond.noQuest"
    const val REMOVE: String = "extras.pond.remove"
    const val ONE_POND: String = "extras.pond.onePond"

    /** The prefix of the open quest's lines' tags (`extras.pond.open.<line id>`, [ExtrasItemGroupMetric.lineTag]). */
    const val OPEN_PREFIX: String = "extras.pond.open"

    /** The prefix of every quest and produce line's tag (`extras.pond.<line id>`). */
    const val LINE_PREFIX: String = "extras.pond"
}

/**
 * A fish's pond page, `fishPonds/pond/{id}` (ASV-261): iOS `FishPondDetailView` / `FishPondDetailContent` /
 * `PondCapacityCard` and `ExtrasFeatureFactory.makeFishPondDetail` (`Packages/ExtrasFeature/Sources/ExtrasFeature/
 * ExtrasViews.swift:298-376`, `ExtrasFeature.swift:152-156` at `034ccf35`) over ASV-258's [FishPondDetailModel]. The bar
 * is the fish's name with the farm line; then the page title and:
 * - with no pond of this fish: the row "Add to my ponds";
 * - with one: the capacity card ([StardewStepperCard] "Pond capacity", stepping through the fish's allowed capacities
 *   only), the quest open at that capacity (or the "No quest is open" card), and the row "Remove from my ponds";
 * - always: the card "One pond per fish is tracked.", every quest by population, and the produce. A line opens its item.
 *
 * Add, a step and Remove stay on the page, as iOS (each reloads in place, no pop): each write is an edit a quick Back
 * press cannot cancel ([launchEdit]). The source is the group's ([rememberFishPondSource]); the model is this page's.
 * An id the table lacks shows the bar "Fish Ponds" over the backdrop alone, as iOS's missing page.
 */
@Composable
fun FishPondScreen(deps: ChecklistsDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val source = rememberFishPondSource(deps, tab)
    // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
    val farmName = rememberShellFarmName()
    val scope = rememberCoroutineScope()
    val model = remember(source, id) {
        source?.let { FishPondDetailModel.of(id, it, scope) }?.also { it.openItem = deps.openItem }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                model?.title ?: FishPondsStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            if (model != null) {
                val state by model.state.collectAsState()
                if (state.isLoaded) {
                    FishPondContent(
                        model = model,
                        state = state,
                        onAdd = { scope.launchEdit { model.addPond() } },
                        onStep = { up -> scope.launchEdit { model.step(up) } },
                        onRemove = { scope.launchEdit { model.removePond() } },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** The page's column (iOS `ExtrasColumn` in `ExtrasPage`): `space.l` at the sides, `space.m` on top and apart. */
@Composable
private fun FishPondContent(
    model: FishPondDetailModel,
    state: FishPondDetailState,
    onAdd: () -> Unit,
    onStep: (up: Boolean) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(FishPondTags.SCREEN)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        Text(
            model.title,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle),
            modifier = Modifier.semantics { heading() },
        )
        val capacity = state.capacity
        if (capacity == null) {
            StardewRow(
                title = FishPondDetailModel.ADD_TITLE,
                accessory = StardewRowAccessory.InPlace,
                onOpen = onAdd,
                modifier = Modifier.testTag(FishPondTags.ADD),
            )
        } else {
            // The fish's allowed capacities only: the ends are the first and the last of them (iOS `step(up:)`).
            val index = model.capacities.indexOf(FishPondCatalog.snap(capacity, model.capacities))
            StardewStepperCard(
                text = state.capacityText,
                name = FishPondDetailModel.CAPACITY_NAME,
                value = capacity.toString(),
                canDecrement = index > 0,
                canIncrement = index in 0 until model.capacities.lastIndex,
                onStep = onStep,
                modifier = Modifier.testTag(FishPondTags.CAPACITY),
            )
            val quest = state.openQuest
            if (quest != null) {
                ExtrasItemGroupView(quest, FishPondTags.OPEN_PREFIX, model::open)
            } else {
                StardewFactCard(listOf(FishPondDetailModel.NO_QUEST_NOTE), Modifier.testTag(FishPondTags.NO_QUEST))
            }
            StardewRow(
                title = FishPondDetailModel.REMOVE_TITLE,
                accessory = StardewRowAccessory.InPlace,
                onOpen = onRemove,
                modifier = Modifier.testTag(FishPondTags.REMOVE),
            )
        }
        StardewFactCard(listOf(FishPondDetailModel.ONE_POND_NOTE), Modifier.testTag(FishPondTags.ONE_POND))
        model.gates.forEach { gate -> ExtrasItemGroupView(gate, FishPondTags.LINE_PREFIX, model::open) }
        model.produce?.let { produce -> ExtrasItemGroupView(produce, FishPondTags.LINE_PREFIX, model::open) }
    }
}
