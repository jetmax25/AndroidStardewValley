package com.pickledgames.stardewvalleyguide.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace

/** What Birthdays shows in place of its villager rows, if anything. */
internal enum class TodayBirthdaysPlaceholder { Loading, Failed, None, Empty }

/**
 * Birthdays' placeholder for [state]:
 * - no day yet and the day failed: "Today could not be loaded." (Android only, ASV-126);
 * - no day yet and one is loading, or the farm has not emitted (blank date): the loading row;
 * - a day with no birthday villager: "No birthdays today.";
 * - otherwise none (the villager rows).
 */
internal fun birthdaysPlaceholder(state: TodayUiState): TodayBirthdaysPlaceholder = when {
    state.snapshot == null && state.dayFailed -> TodayBirthdaysPlaceholder.Failed
    state.snapshot == null && (state.isLoading || state.dateText.isEmpty()) -> TodayBirthdaysPlaceholder.Loading
    state.birthdayRows.isEmpty() -> TodayBirthdaysPlaceholder.Empty
    else -> TodayBirthdaysPlaceholder.None
}

/**
 * "Birthdays today" (iOS `TodayView.birthdays`): the plank, then the loading row, "No birthdays
 * today." or each birthday villager's row (their face; opens the villager) followed by their loved
 * gifts' rows ("Alex loves it · in season" / "Alex loves it"; each opens its item), in season first.
 *
 * iOS source (`034ccf35`): `TodayView.swift:73-110`.
 */
@Composable
internal fun TodayBirthdays(
    state: TodayUiState,
    onOpenVillager: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    sprite: TodaySprite,
) {
    // One TalkBack group: beside another card, this one is read whole.
    Column(Modifier.semantics { isTraversalGroup = true }) {
        StardewPlank(StardewPlankForm.Plain(TodayStrings.BIRTHDAYS_TODAY))
        Column(Modifier.padding(horizontal = TodayMetric.rowInset).padding(bottom = StardewSpace.m)) {
            when (birthdaysPlaceholder(state)) {
                TodayBirthdaysPlaceholder.Loading ->
                    StardewCenteredRow(TodayStrings.LOADING, Modifier.testTag(TodayTags.LOADING))
                TodayBirthdaysPlaceholder.Failed ->
                    StardewCenteredRow(TodayStrings.LOAD_FAILED, Modifier.testTag(TodayTags.BIRTHDAYS_LOAD_FAILED))
                TodayBirthdaysPlaceholder.Empty ->
                    StardewCenteredRow(TodayStrings.NO_BIRTHDAYS, Modifier.testTag(TodayTags.NO_BIRTHDAYS))
                TodayBirthdaysPlaceholder.None -> Unit
            }
            state.birthdayRows.forEach { villager ->
                StardewRow(
                    title = villager.name,
                    sprite = sprite(null, villager.name),
                    showsSprite = true,
                    onOpen = { onOpenVillager(villager.name) },
                    modifier = Modifier.testTag(TodayTags.birthday(villager.villagerId)),
                )
                villager.lovedGifts.forEach { gift ->
                    StardewRow(
                        title = gift.item.name,
                        subtitle = TodayStrings.gift(gift, villager.name),
                        sprite = sprite(gift.item.id, gift.item.name),
                        showsSprite = true,
                        onOpen = { onOpenItem(gift.item.id) },
                        modifier = Modifier.testTag(TodayTags.gift(gift.item.id)),
                    )
                }
            }
        }
    }
}
