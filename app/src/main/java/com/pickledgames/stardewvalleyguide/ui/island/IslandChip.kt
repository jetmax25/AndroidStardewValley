package com.pickledgames.stardewvalleyguide.ui.island

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace

/*
 * ASV-585: the Ginger Island screens' item chip and the flow that wraps chips onto lines, iOS `IslandMetric`,
 * `IslandChip`, `IslandChipWidth` and `IslandFlow` (`Packages/IslandFeature/Sources/IslandFeature/IslandViews.swift:10-16,
 * 202-240, 337-374` at `034ccf35`). Drawn by the walnut row (ASV-585) and the Island Trader (ASV-588).
 */

/** The island screens' shared metrics (iOS `IslandMetric`). */
object IslandMetric {
    /** As a row's glass sits in its list (iOS `StardewSpace.s`). */
    val rowInset: Dp = StardewSpace.s

    /** A control's hit target, at least 44 dp (iOS `StardewCheckbox.minimumSide`, GUIDELINES Accessibility 6). */
    val target: Dp = StardewRowMetric.minimumSide
}

/**
 * A chip (iOS `IslandChip`): a Stardew button ([StardewButton], no ripple) whose text is framed at least
 * [IslandMetric.target] each way inside the button's own padding, so the chip is at least 84 × 68 dp, as iOS's `.stardew`
 * style around a 44 pt frame. As wide as its words, but never wider than its line: past that it takes the line's width
 * and its text wraps (iOS `IslandChipWidth`, SVG-498). One TalkBack stop, a button named [title] (its visible text).
 */
@Composable
fun IslandChip(title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    StardewButton(
        title = title,
        onClick = onClick,
        modifier = modifier
            // The ideal (one-line) width, capped by the width offered: iOS `IslandChipWidth.capped`.
            .width(IntrinsicSize.Max)
            .defaultMinSize(
                minWidth = IslandMetric.target + StardewButtonMetric.paddingHorizontal * 2,
                minHeight = IslandMetric.target + StardewButtonMetric.paddingVertical * 2,
            ),
    )
}

/** Lays its children left to right, [spacing] apart, wrapping to a new line when the width runs out (iOS `IslandFlow`). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IslandFlow(modifier: Modifier = Modifier, spacing: Dp = StardewSpace.xs, content: @Composable () -> Unit) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        content()
    }
}
