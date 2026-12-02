package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartsStepper
import com.pickledgames.stardewvalleyguide.ui.design.StardewMessage
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress

/**
 * A villager's page on the Friendship tracker (ASV-176), iOS `FriendshipEditorView` /
 * `FriendshipEditorHostingController` (`Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViews.swift` at
 * `034ccf35`) over ASV-175's [FriendshipEditorModel] on the current farm. Under the bar (the villager's name over the
 * farm line), one lazy list: the hearts card ("6 of 10 hearts", − and +; "not set" under 0), the **Dating** switch for
 * a dateable villager who is not the farm's partner, then the **Gifts** row, which opens the villager's detail, where
 * gifts are logged, through [onOpenVillager] (by `Villagers.json` name).
 *
 * Both controls are edits (`friendshipHearts` an int, `friendshipDating` the text `on`), never a check-off, written in
 * tap order by [FriendshipEditorEdits]: nothing acts until the farm's value has loaded, and two quick taps on + are two
 * steps. With no farm there is nowhere to write, so the page shows the **Gifts** row alone (iOS draws no control that
 * writes nowhere). [name] the table does not have shows the bar and a message.
 */
@Composable
fun FriendshipEditorScreen(
    name: String,
    deps: VillagersDependencies,
    onOpenVillager: (name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val villager by produceState<FriendshipEditorVillager?>(null, deps.guideData, name) {
        value = FriendshipEditorVillager(deps.guideData.villagers().rows.firstOrNull { it.name == name })
    }
    val farm by produceState<FriendshipEditorFarm?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = FriendshipEditorFarm(it) }
    }
    val row = villager?.row
    val farmId = farm?.farm?.id
    val openVillager by rememberUpdatedState(onOpenVillager)
    val model = remember(row, deps.farmStore, farmId) {
        if (row != null && farmId != null) {
            FriendshipEditorModel(row, FriendshipProgress(deps.farmStore, farmId), showVillager = { openVillager(row.name) })
        } else {
            null
        }
    }
    val scope = rememberCoroutineScope()
    // One per model: a farm switch starts one that has not loaded, so no tap acts on the other farm's value.
    val edits = remember(model, scope) { model?.let { FriendshipEditorEdits(it, scope) } }
    LaunchedEffect(model, edits) {
        if (model != null && edits != null) model.state.collect { edits.onStore(it) }
    }
    FriendshipEditor(
        title = name,
        farmName = farm?.displayName,
        found = villager?.let { it.row != null },
        state = edits?.shown,
        onStepHearts = { delta -> edits?.stepHearts(delta) },
        onToggleDating = { edits?.toggleDating() },
        onOpenGifts = { if (model != null) model.openGifts() else row?.let { onOpenVillager(it.name) } },
        modifier = modifier,
    )
}

/** The table's row for the page's name, once read: [row] null for a name the table lacks. */
private class FriendshipEditorVillager(val row: VillagerRow?)

/** One emission of the current farm: [farm] null when there is none. */
private class FriendshipEditorFarm(val farm: StoredFarm?) {
    val displayName: String get() = farm?.displayName ?: farmDisplayName("")
}

/**
 * The page as drawn. [found] is null while the table loads (the bar only), false for a name it lacks (the message).
 * [state] null (not loaded, or no farm) draws neither the hearts card nor the switch. [onStepHearts] gets one step on
 * the stepper's scale, +1 or −1 (or a TalkBack jump), worked out against the value the card was drawn with.
 */
@Composable
internal fun FriendshipEditor(
    title: String,
    farmName: String?,
    found: Boolean?,
    state: FriendshipEditorState?,
    onStepHearts: (delta: Int) -> Unit,
    onToggleDating: () -> Unit,
    onOpenGifts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            when (found) {
                null -> Unit
                false -> StardewMessage(VillagerDetailStrings.notFound(title))
                true -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                    contentPadding = PaddingValues(horizontal = FriendshipEditorMetric.inset, vertical = StardewSpace.s),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    if (state != null) {
                        item(key = FriendshipEditorMetric.HEARTS_TAG) {
                            // The card's − and + report the value they would set from `basis`; the step is the
                            // difference, so a second tap before the card redraws is a second step.
                            val basis = StardewHeartsStepper.value(state.hearts)
                            StardewHeartsStepper(
                                hearts = state.hearts,
                                cap = state.cap,
                                spokenName = state.heartsName,
                                onChange = { next -> onStepHearts(StardewHeartsStepper.value(next) - basis) },
                                text = state.heartsText,
                                modifier = Modifier.testTag(FriendshipEditorMetric.HEARTS_TAG),
                            )
                        }
                        if (state.offersDating) {
                            item(key = FriendshipEditorMetric.DATING_TAG) {
                                StardewSwitch(
                                    title = FriendshipEditorModel.DATING_TITLE,
                                    checked = state.isDating,
                                    onCheckedChange = { onToggleDating() },
                                    modifier = Modifier.testTag(FriendshipEditorMetric.DATING_TAG),
                                )
                            }
                        }
                    }
                    item(key = FriendshipEditorMetric.GIFTS_TAG) {
                        // An `.opens` row, the entry to another screen (iOS lessons, SVG-207).
                        StardewRow(
                            FriendshipEditorModel.GIFTS_TITLE,
                            accessory = StardewRowAccessory.Opens,
                            onOpen = onOpenGifts,
                            modifier = Modifier.testTag(FriendshipEditorMetric.GIFTS_TAG),
                        )
                    }
                }
            }
        }
    }
}

/** The page's fixed values. */
object FriendshipEditorMetric {
    /** The page's side inset, as `StardewRowCell`'s glass sits in its table (iOS `FriendshipMetric.rowInset`). */
    val inset = StardewSpace.s

    /** Test tags: iOS's accessibility identifiers. */
    const val HEARTS_TAG: String = "friendship.hearts"
    const val DATING_TAG: String = "friendship.dating"
    const val GIFTS_TAG: String = "friendship.gifts"
}
