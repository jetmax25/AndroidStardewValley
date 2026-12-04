package com.pickledgames.stardewvalleyguide.ui.crops

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.isAccessibilityTextSize

/** One phase of a [GrowthStrip]: its label and its art by iOS asset name (null, or a name with no art, is a blank). */
@Immutable
data class GrowthStage(val title: String, val image: String?)

/**
 * The crop page's growth (ASV-421), iOS `StardewGrowthStrip` (`Packages/CoreUI/Sources/CoreUI/Components/
 * StardewStats.swift` at `034ccf35`), feature-local as only the crop page draws it: each phase's label ("Planting",
 * "Day: 2"…) over its art, across in equal columns 4 dp apart, then the harvest and, for a crop that regrows, the
 * regrowth, sharing the width 24 dp apart, each centred in its half; 12 dp between the two rows, on the `surfaceCard`
 * plate (`radius.card`, 8 dp inside).
 *
 * - The art is [GrowthStripMetric.phaseImage] (40 dp, iOS `StatsMetric.phaseImage`), fixed: at the goldens' xhdpi it is
 *   80 px, where the 48 × 48 and 55 × 80 phase art (and every other phase size the goldens draw) is tie-free (LANES
 *   rule 4, `CropPagesScreenshotTest.thePhaseAndFigureArt_isDrawnAtATieFreeSize`).
 * - At the accessibility text sizes, and wherever a phase's longest word is wider than its column (iOS `wordsDoNotFit`:
 *   "Plantin / g"), the phases and the outcomes stack, one below the next, so a label never breaks mid-word.
 * - TalkBack: each phase is one stop read by its label; the art is hidden.
 */
@Composable
fun GrowthStrip(
    stages: List<GrowthStage>,
    harvest: GrowthStage?,
    regrowth: GrowthStage?,
    modifier: Modifier = Modifier,
) {
    val outcomes = listOfNotNull(harvest, regrowth)
    val accessibilitySize = isAccessibilityTextSize()
    val measurer = rememberTextMeasurer()
    val style = StardewTheme.textStyle(StardewTextRole.Body)
    val density = LocalDensity.current
    // The widest word of any phase's label, measured once per label set and text style.
    val widestWord = remember(stages, style, density) {
        stages.flatMap { it.title.split(' ') }.filter { it.isNotEmpty() }
            .maxOfOrNull { word -> with(density) { measurer.measure(word, style).size.width.toDp() } } ?: 0.dp
    }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .testTag(GrowthStripMetric.TAG)
            .background(StardewTheme.colors.surfaceCard, RoundedCornerShape(StardewRadius.card))
            .padding(StardewSpace.s),
    ) {
        val count = stages.size.coerceAtLeast(1)
        val column = (maxWidth - GrowthStripMetric.phaseGap * (count - 1)) / count
        val stacked = accessibilitySize || widestWord > column
        Column(verticalArrangement = Arrangement.spacedBy(GrowthStripMetric.rowGap), modifier = Modifier.fillMaxWidth()) {
            StageLine(stages, stacked, GrowthStripMetric.phaseGap)
            if (outcomes.isNotEmpty()) StageLine(outcomes, stacked, GrowthStripMetric.outcomeGap)
        }
    }
}

/** [stages] across in equal columns [gap] apart, or stacked one below the next. */
@Composable
private fun StageLine(stages: List<GrowthStage>, stacked: Boolean, gap: Dp) {
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
            stages.forEach { StageView(it, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
            stages.forEach { StageView(it, Modifier.weight(1f)) }
        }
    }
}

/** One phase: its label over its art, one TalkBack stop read by the label. */
@Composable
private fun StageView(stage: GrowthStage, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        modifier = modifier
            .testTag(GrowthStripMetric.STAGE_TAG)
            .clearAndSetSemantics { contentDescription = stage.title },
    ) {
        Text(
            stage.title,
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        StardewArtImage(stage.image, Modifier.size(GrowthStripMetric.phaseImage))
    }
}

/** The growth strip's sizes and test tags. */
object GrowthStripMetric {
    /** The strip's test tag. */
    const val TAG: String = "crop_growth_strip"

    /** Every phase's test tag (the harvest and regrowth too); its content description is its label. */
    const val STAGE_TAG: String = "crop_growth_stage"

    /** A phase's art (iOS `StatsMetric.phaseImage`). */
    val phaseImage: Dp = StardewNamedSize.Stats.phaseImage

    /** Between two phases across (iOS `phases.spacing`). */
    val phaseGap: Dp = StardewSpace.xxs

    /** Between the harvest and the regrowth (iOS `outcomes.spacing`). */
    val outcomeGap: Dp = StardewSpace.xl

    /** Between the phases and the outcomes (iOS `column.spacing`). */
    val rowGap: Dp = StardewSpace.m
}
