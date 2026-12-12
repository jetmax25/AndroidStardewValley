package com.pickledgames.stardewvalleyguide.ui.island

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.island.IslandCounter
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/*
 * ASV-585: the walnut counter card, iOS `IslandCounterCard` (`Packages/IslandFeature/Sources/IslandFeature/
 * IslandViews.swift:88-119` at `034ccf35`), over ASV-580's [IslandCounter] and ASV-581's Field Office hint.
 */

/** The card's test tag (iOS `accessibilityIdentifier("island.counter")`). */
const val ISLAND_COUNTER_TAG: String = "island.counter"

/**
 * Found, spent and available walnuts, Qi's Walnut Room with its bar and, on the walnut screen, the Field Office [hint]
 * when given: one [StardewCard] (a block of facts). Each line is its own TalkBack stop, as iOS's; the Qi line and its
 * bar are one, read as the line.
 */
@Composable
fun IslandCounterCard(counter: IslandCounter, modifier: Modifier = Modifier, hint: String? = null) {
    StardewCard(modifier.testTag(ISLAND_COUNTER_TAG)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs), modifier = Modifier.fillMaxWidth()) {
            Text(counter.foundText, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            Text(counter.balanceText, style = StardewTheme.textStyle(StardewTextRole.Body))
            // iOS `ProgressView(value:) { label }` with `.accessibilityElement(children: .ignore)`: the label over the bar.
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = counter.qiText
                    progressBarRangeInfo = ProgressBarRangeInfo(counter.qiFraction.toFloat(), 0f..1f)
                },
            ) {
                Text(counter.qiText, style = StardewTheme.textStyle(StardewTextRole.Body))
                IslandProgressBar(counter.qiFraction.toFloat())
            }
            if (hint != null) {
                Text(hint, style = StardewTheme.textStyle(StardewTextRole.Body))
            }
        }
    }
}

/** The Qi bar (iOS a linear `ProgressView` tinted `progressTint`): a 4 dp rounded track filled to [fraction]. */
@Composable
private fun IslandProgressBar(fraction: Float) {
    val colors = StardewTheme.colors
    Canvas(Modifier.fillMaxWidth().height(BAR_HEIGHT)) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(colors.progressTrack, cornerRadius = radius)
        val filled = size.width * fraction.coerceIn(0f, 1f)
        if (filled > 0f) drawRoundRect(colors.progressFill, size = Size(filled, size.height), cornerRadius = radius)
    }
}

/** iOS's default linear `ProgressView` height. */
private val BAR_HEIGHT = 4.dp
