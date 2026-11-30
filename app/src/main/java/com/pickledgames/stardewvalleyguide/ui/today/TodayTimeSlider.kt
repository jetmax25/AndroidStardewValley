package com.pickledgames.stardewvalleyguide.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.today.TodayAggregator
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSlider
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/**
 * "Where is everyone"'s time (iOS `TodayTimeSlider`): a card with the game time in words
 * ("Sunny-day schedule at 9:00 AM", `body`, `textPrimary`, wrapping) over a [StardewSlider] across
 * the 121 ten-minute steps from 6:00 AM to 2:00 AM ([TodayAggregator.sliderTimes]). TalkBack names
 * the slider "Time" and reads the game time ("9:00 AM") as its value. A move calls [onTime] with
 * the step's game time; a time that is not a step (never stored: the view model snaps) rests on
 * the first step, as iOS's `firstIndex(of:) ?? 0`.
 *
 * iOS source (`034ccf35`): `TodayView.swift:346-380`.
 */
@Composable
internal fun TodayTimeSlider(time: Int, onTime: (Int) -> Unit) {
    val steps = TodayAggregator.sliderTimes
    StardewCard(Modifier.padding(vertical = StardewRowMetric.gap / 2)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            Text(
                TodayStrings.time(time),
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary),
            )
            StardewSlider(
                value = steps.indexOf(time).coerceAtLeast(0),
                onValueChange = { index -> onTime(steps[index.coerceIn(steps.indices)]) },
                range = steps.indices,
                label = TodayStrings.TIME,
                valueText = TodayStrings.timeText(time),
                modifier = Modifier.testTag(TodayTags.TIME_SLIDER),
            )
        }
    }
}
