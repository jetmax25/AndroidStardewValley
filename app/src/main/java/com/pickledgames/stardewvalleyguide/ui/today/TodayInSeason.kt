package com.pickledgames.stardewvalleyguide.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/**
 * "In season now" (iOS `TodayView.inSeason`): the plank, then Crops and Fish with their counts
 * (each opens its list) and the Forage section. When the tables could not be read, "Today could not
 * be loaded." stands above the rows, whose zero counts would otherwise read as an empty season
 * (Android only, ASV-126); the rows still open their lists. The counts (Crops, Fish, Forage) are
 * drawn only once the tables have been read ([TodayUiState.inSeasonLoaded], ASV-135), so a "0"
 * never stands for a count not yet read.
 *
 * iOS source (`034ccf35`): `TodayView.swift:112-122`.
 */
@Composable
internal fun TodayInSeason(
    state: TodayUiState,
    onOpenCrops: () -> Unit,
    onOpenFishing: () -> Unit,
    onToggleForageExpanded: () -> Unit,
    onToggleForage: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    sprite: TodaySprite,
) {
    // One TalkBack group: beside another card, this one is read whole.
    Column(Modifier.semantics { isTraversalGroup = true }) {
        StardewPlank(StardewPlankForm.Plain(TodayStrings.IN_SEASON_NOW))
        Column(Modifier.padding(horizontal = TodayMetric.rowInset)) {
            if (state.inSeasonFailed) {
                StardewCenteredRow(TodayStrings.LOAD_FAILED, Modifier.testTag(TodayTags.IN_SEASON_LOAD_FAILED))
            }
            val loaded = state.inSeasonLoaded
            StardewRow(TodayStrings.CROPS, detail = state.cropCount.toString().takeIf { loaded }, onOpen = onOpenCrops)
            StardewRow(TodayStrings.FISH, detail = state.fishCount.toString().takeIf { loaded }, onOpen = onOpenFishing)
            ForageSection(state, onToggleForageExpanded, onToggleForage, onOpenItem, sprite)
        }
    }
}

/**
 * The Forage row, its always-visible caption card "Foraging bundle items only" (`body`,
 * `textSecondary`, wrapping), and, while open, a row per forage item: its sprite and its box (a tap
 * on the box toggles it and opens nothing; the row's body opens the item).
 *
 * The toggle row (iOS `ForageToggleRow`) shows the count and the arrow, pointing down while open;
 * TalkBack reads its value "Expanded" or "Collapsed".
 *
 * iOS source (`034ccf35`): `TodayView.swift:133-175`.
 */
@Composable
private fun ForageSection(
    state: TodayUiState,
    onToggleExpanded: () -> Unit,
    onToggleForage: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    sprite: TodaySprite,
) {
    val expanded = state.isForageExpanded
    val value = if (expanded) TodayStrings.EXPANDED else TodayStrings.COLLAPSED
    StardewRow(
        title = TodayStrings.FORAGE,
        detail = state.forage.size.toString().takeIf { state.inSeasonLoaded },
        arrowPointsDown = expanded,
        onOpen = onToggleExpanded,
        modifier = Modifier
            .testTag(TodayTags.FORAGE)
            .semantics { stateDescription = value },
    )
    StardewCard(Modifier.padding(vertical = StardewRowMetric.gap / 2)) {
        Text(
            TodayStrings.FORAGE_CAPTION,
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textSecondary),
        )
    }
    if (expanded) {
        state.forage.forEach { item ->
            StardewRow(
                title = item.name,
                sprite = sprite(item.id, item.name),
                showsSprite = true,
                isChecked = item.isDone,
                onToggle = { onToggleForage(item.id) },
                onOpen = { onOpenItem(item.id) },
                modifier = Modifier.testTag(TodayTags.forageItem(item.id)),
            )
        }
    }
}
