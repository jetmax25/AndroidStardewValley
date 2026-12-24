package com.pickledgames.stardewvalleyguide.ui.planner

import com.pickledgames.stardewvalleyguide.l10n.trc
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.planner.PlanDraft
import com.pickledgames.stardewvalleyguide.planner.PlanText
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanModel
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanState
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewPromoButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset

/** What the editor's controls call. */
internal class PlantingEditorActions(
    val update: ((PlanDraft) -> PlanDraft) -> Unit,
    val add: () -> Unit,
    val cancel: () -> Unit,
)

/**
 * "Add planting" (iOS `PlantingEditorView`, `SeasonPlanView.swift` at `034ccf35`): the editor of one line in a bottom
 * sheet. A swipe down, the scrim or Back closes it as "Cancel" does. The draft is the model's, so it outlives the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlantingEditorSheet(
    state: SeasonPlanState,
    fertilizers: List<GrowthModifierRow>,
    actions: PlantingEditorActions,
) {
    ModalBottomSheet(
        onDismissRequest = actions.cancel,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = StardewFilterSheetMetric.shape,
        containerColor = StardewFilterSheetMetric.containerColor(),
        dragHandle = null,
    ) {
        PlantingEditorContent(state, fertilizers, actions, Modifier.verticalScroll(rememberScrollState()))
    }
}

/** The editor without the sheet around it. */
@Composable
internal fun PlantingEditorContent(
    state: SeasonPlanState,
    fertilizers: List<GrowthModifierRow>,
    actions: PlantingEditorActions,
    modifier: Modifier = Modifier,
) {
    val draft = state.draft
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = modifier.fillMaxWidth().background(StardewTheme.colors.surfaceOnArt).padding(StardewSpace.m),
    ) {
        PlanMenu(
            title = PlanText.CROP_TITLE,
            value = state.cropChoices.firstOrNull { it.first == draft.cropItemId }?.second.orEmpty(),
            options = state.cropChoices.map { StardewMenuOption(it.first, it.second, it.first == draft.cropItemId) },
            onChoose = { id -> actions.update { it.copy(cropItemId = id) } },
            modifier = Modifier.testTag(SeasonPlanTags.CROP),
        )
        StardewStepperCard(
            text = trc("FarmPlannerFeature", "%@: %@", PlanText.COUNT_TITLE, draft.count),
            name = PlanText.COUNT_TITLE,
            value = "${draft.count}",
            canDecrement = draft.count > 1,
            canIncrement = draft.count < SeasonPlanModel.MAX_COUNT,
            // From the latest draft, so quick taps before a redraw each count, and stay in range.
            onStep = { up ->
                actions.update { it.copy(count = (it.count + if (up) 1 else -1).coerceIn(1, SeasonPlanModel.MAX_COUNT)) }
            },
            modifier = Modifier.testTag(SeasonPlanTags.COUNT),
            repeats = true,
        )
        val day = "${PlanText.season(state.season)} ${draft.plantDay}"
        StardewStepperCard(
            text = trc("FarmPlannerFeature", "%@: %@", PlanText.DAY_TITLE, day),
            name = PlanText.DAY_TITLE,
            value = day,
            canDecrement = draft.plantDay > 1,
            canIncrement = draft.plantDay < FarmDate.DAYS_PER_SEASON,
            onStep = { up ->
                actions.update {
                    it.copy(plantDay = (it.plantDay + if (up) 1 else -1).coerceIn(1, FarmDate.DAYS_PER_SEASON))
                }
            },
            modifier = Modifier.testTag(SeasonPlanTags.DAY),
            repeats = true,
        )
        PlanMenu(
            title = PlanText.FERTILIZER_TITLE,
            value = fertilizers.firstOrNull { it.id == draft.fertilizerId }?.name ?: PlanText.NO_FERTILIZER,
            options = listOf(StardewMenuOption("", PlanText.NO_FERTILIZER, draft.fertilizerId == null)) +
                fertilizers.map { StardewMenuOption(it.id, it.name, it.id == draft.fertilizerId) },
            onChoose = { id -> actions.update { it.copy(fertilizerId = id.ifEmpty { null }) } },
            modifier = Modifier.testTag(SeasonPlanTags.FERTILIZER),
        )
        PlanMenu(
            title = PlanText.REPLANT_TITLE,
            value = PlanText.replant(draft.replant),
            options = listOf(false, true).map {
                StardewMenuOption(it.toString(), PlanText.replant(it), it == draft.replant)
            },
            onChoose = { raw -> actions.update { it.copy(replant = raw.toBoolean()) } },
            modifier = Modifier.testTag(SeasonPlanTags.REPLANT),
        )
        StardewCenteredRow(PlanText.REPLANT_NOTE, Modifier.stardewRowInset().testTag(SeasonPlanTags.REPLANT_NOTE))
        PlanButton(PlanText.ADD_TITLE, actions.add, Modifier.testTag(SeasonPlanTags.ADD))
        PlanButton(PlanText.CANCEL_TITLE, actions.cancel, Modifier.testTag(SeasonPlanTags.CANCEL))
    }
}

/** A card holding a menu that names its [title] and the chosen [value] (as the Goal Planner's). */
@Composable
internal fun PlanMenu(
    title: String,
    value: String,
    options: List<StardewMenuOption>,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    StardewCard {
        StardewMenuButton(
            // The title says the value, so TalkBack gets no state as well: it would say the value twice.
            title = trc("FarmPlannerFeature", "%@: %@", title, value),
            options = options,
            value = null,
            onChoose = onChoose,
            modifier = modifier.fillMaxWidth(),
        )
    }
}

/** A centred button on the promo fill, named by what it does. */
@Composable
internal fun PlanButton(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        StardewPromoButton(title, onClick, modifier, enabled = enabled)
    }
}
