package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt

/**
 * A switch with its title on a [StardewCard] (iOS: a SwiftUI `Toggle` in a `StardewCard` with
 * `.stardewToggleTint()`, item detail's "Show all seasons"): [title] in `rowTitle`, wrapping, then the
 * switch. Its on track is [StardewColors.controlOn] (never the progress fill), its off track
 * [StardewColors.controlOff], and its thumb white and the same size in both states, as iOS draws it
 * (Material 3 shrinks an off thumb to 16 dp unless the thumb has content of a real size, so it gets
 * an empty [SwitchDefaults.IconSize] spacer). The thumb is [StardewColors.textOnFill]: the palette
 * has no thumb or white fill role, and `textOnFill` is the white drawn on a filled control.
 *
 * The whole card, its padding included, is one TalkBack stop, a switch named by its title that says
 * "On" or "Off"; a tap anywhere on it calls [onCheckedChange] with the other state. It holds no
 * state of its own.
 *
 * iOS source: `Foundation/StardewTheme+SwiftUI.swift` (`StardewPalette.toggleTint`,
 * `stardewToggleTint()`), `ItemDetailFeature/ItemDetailView.swift` (the "Show all seasons" card).
 */
@Composable
fun StardewSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StardewTheme.colors
    StardewCard(
        modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            // On the card, before its padding: the whole card toggles.
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight),
        ) {
            Text(title, style = StardewTheme.textStyle(StardewTextRole.RowTitle), modifier = Modifier.weight(1f))
            Switch(
                checked = checked,
                // The card is the control: the switch only draws, so TalkBack has one stop.
                onCheckedChange = null,
                // Material keeps the full-size thumb only for content with a non-zero intrinsic size.
                thumbContent = { Spacer(Modifier.size(SwitchDefaults.IconSize)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.textOnFill,
                    checkedTrackColor = colors.controlOn,
                    checkedBorderColor = Color.Transparent,
                    checkedIconColor = Color.Transparent,
                    uncheckedThumbColor = colors.textOnFill,
                    uncheckedTrackColor = colors.controlOff,
                    uncheckedBorderColor = Color.Transparent,
                    uncheckedIconColor = Color.Transparent,
                ),
            )
        }
    }
}

/**
 * A slider over the whole numbers of [range] (iOS: a SwiftUI `Slider` with `step: 1`, Today's time
 * slider): it snaps to each step and calls [onValueChange] with the step it rests on. The filled
 * track is [StardewColors.progressFill] (iOS `StardewPalette.progressTint`); the rest is
 * [StardewColors.controlOff], the system's dark fill that iOS's `Slider` keeps for its unfilled track
 * (`progressTrack` is for progress bars only). The thumb is a white ([StardewColors.textOnFill])
 * disc with `elevation.floating`'s soft shadow, standing in for the system thumb's; no tick marks,
 * as iOS draws none. Never under 44 dp tall.
 *
 * TalkBack names it [label] and reads [valueText] as its value (iOS `accessibilityLabel` and
 * `accessibilityValue`: "Time", "9:00 AM"), not a percentage.
 *
 * iOS source: `TodayFeature/TodayView.swift` (`TodayTimeSlider`), `StardewPalette.progressTint`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StardewSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    label: String,
    valueText: String,
    modifier: Modifier = Modifier,
) {
    val colors = StardewTheme.colors
    Slider(
        value = value.coerceIn(range).toFloat(),
        onValueChange = { raw ->
            val step = sliderStep(raw, range)
            if (step != value) onValueChange(step)
        },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        // Material counts the steps between the two ends.
        steps = (range.last - range.first - 1).coerceAtLeast(0),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
            .semantics {
                contentDescription = label
                stateDescription = valueText
            },
        // Drawn here, not Material's: a round white thumb on one continuous track, no gap, stop dot or ticks.
        thumb = {
            Box(
                Modifier
                    .size(StardewSliderMetric.thumbSide)
                    .shadow(
                        StardewElevation.floating.radius,
                        CircleShape,
                        ambientColor = colors.shadowSoft.copy(alpha = StardewElevation.floating.opacity),
                        spotColor = colors.shadowSoft.copy(alpha = StardewElevation.floating.opacity),
                    )
                    .background(colors.textOnFill, CircleShape),
            )
        },
        track = { state ->
            val span = state.valueRange.endInclusive - state.valueRange.start
            val fraction = if (span > 0f) ((state.value - state.valueRange.start) / span).coerceIn(0f, 1f) else 0f
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(StardewSliderMetric.trackHeight),
            ) {
                val radius = CornerRadius(size.height / 2, size.height / 2)
                drawRoundRect(colors.controlOff, cornerRadius = radius)
                drawRoundRect(colors.progressFill, size = Size(size.width * fraction, size.height), cornerRadius = radius)
            }
        },
    )
}

/** The slider's drawing. iOS: the system slider's look (a 4 pt track, a 28 pt round thumb). */
internal object StardewSliderMetric {
    val trackHeight = 4.dp
    val thumbSide = 28.dp
}

/** The whole step of [range] nearest [raw]; a value past either end rests on that end. */
internal fun sliderStep(raw: Float, range: IntRange): Int = raw.roundToInt().coerceIn(range)
