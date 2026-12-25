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
import com.pickledgames.stardewvalleyguide.extras.RaccoonRequestDetailModel
import com.pickledgames.stardewvalleyguide.extras.RaccoonRequestDetailState
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The request page's test tags (iOS accessibility identifiers). */
object RaccoonRequestTags {
    /** The page's scrolling column. */
    const val SCREEN: String = "extras.request"
    const val DONE: String = "extras.request.done"
    const val WAIT: String = "extras.request.wait"
    const val NOTE: String = "extras.request.note"

    /** The prefix of every slot and reward line's tag (`extras.request.<line id>`, [ExtrasItemGroupMetric.lineTag]). */
    const val LINE_PREFIX: String = "extras.request"
}

/**
 * A raccoon request's page, `raccoon/{id}` (ASV-260): iOS `RaccoonRequestDetailView` / `RaccoonRequestDetailContent`
 * and `ExtrasFeatureFactory.makeRequestDetail` (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:
 * 187-225`, `ExtrasFeature.swift:112-116` at `034ccf35`) over ASV-257's [RaccoonRequestDetailModel]. The bar is the
 * request's title with the farm line; then the page title, the Done box (while the request has one) or the wait note,
 * the note card (the repeat row's page), each slot as a plank and its item lines ([ExtrasItemGroupView]: an item line
 * opens its item, a text-only line is static), and the rewards group.
 *
 * Done stays on the page, as iOS (its `toggle` reloads in place, no pop): the write is an edit a quick Back press
 * cannot cancel ([launchEdit]). The source is the raccoon group's ([rememberRaccoonSource]); the model is this page's.
 * An id the table lacks shows the bar "Raccoon Requests" over the backdrop alone, as iOS's empty view controller.
 */
@Composable
fun RaccoonRequestScreen(deps: ChecklistsDependencies, id: String, modifier: Modifier = Modifier) {
    val source = rememberRaccoonSource(deps)
    // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
    val farmName = rememberShellFarmName()
    val scope = rememberCoroutineScope()
    val model = remember(source, id) {
        source?.let { RaccoonRequestDetailModel.of(id, it, scope) }?.also { it.openItem = deps.openItem }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                model?.title ?: ExtrasScreenStrings.RACCOON,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            if (model != null) {
                val state by model.state.collectAsState()
                if (state.isLoaded) {
                    RaccoonRequestContent(
                        model = model,
                        state = state,
                        onToggle = { scope.launchEdit { model.toggle() } },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** The page's column (iOS `ExtrasColumn` in `ExtrasPage`): `space.l` at the sides, `space.m` on top and apart. */
@Composable
private fun RaccoonRequestContent(
    model: RaccoonRequestDetailModel,
    state: RaccoonRequestDetailState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(RaccoonRequestTags.SCREEN)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        Text(
            model.title,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle),
            modifier = Modifier.semantics { heading() },
        )
        val wait = state.waitNote
        if (state.isToggleable) {
            StardewRow(
                title = RaccoonRequestDetailModel.DONE_TITLE,
                isChecked = state.isDone,
                accessory = StardewRowAccessory.InPlace,
                onToggle = onToggle,
                onOpen = onToggle,
                modifier = Modifier.testTag(RaccoonRequestTags.DONE),
            )
        } else if (wait != null) {
            StardewFactCard(listOf(wait), Modifier.testTag(RaccoonRequestTags.WAIT))
        }
        model.note?.let { note -> StardewFactCard(listOf(note), Modifier.testTag(RaccoonRequestTags.NOTE)) }
        model.slots.forEach { slot -> ExtrasItemGroupView(slot, RaccoonRequestTags.LINE_PREFIX, model::open) }
        model.rewards?.let { rewards -> ExtrasItemGroupView(rewards, RaccoonRequestTags.LINE_PREFIX, model::open) }
    }
}
