package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * A stats row's quality: legacy's four rows. `Normal` is `GDRarity.common`. iOS: `StardewStatsView.Quality`.
 * [title] is the English key; it is translated where it is spoken.
 */
enum class StardewStatsQuality(val title: String) {
    Normal(L("Normal")),
    Silver(L("Silver")),
    Gold(L("Gold")),
    Iridium(L("Iridium")),
    ;

    /**
     * The star the app draws for this quality, by iOS asset name (`Rarity.xcassets`): none for [Normal], as iOS's
     * callers hand `nil` for the normal row.
     */
    val star: String?
        get() = when (this) {
            Normal -> null
            Silver -> StardewStatsMetric.SILVER_STAR
            Gold -> StardewStatsMetric.GOLD_STAR
            Iridium -> StardewStatsMetric.IRIDIUM_STAR
        }
}

/**
 * One quality row of a [StardewStatsBlock]: the [quality] (its title is spoken), the [star] drawn at the leading edge
 * (an iOS asset name such as `Gold_Icon`; null is a blank, the normal row's look), then the sell price, health and
 * energy. A null value draws "—" and is left out of what TalkBack reads.
 *
 * iOS source: `StardewStatsView.Row` (`Components/StardewStats.swift`). iOS's `gold` is never nil; it is nullable here
 * as the ticket asks, under the same "—" rule as the other two.
 */
@Immutable
data class StardewStatsRow(
    val quality: StardewStatsQuality,
    val star: String? = quality.star,
    val gold: Int?,
    val health: Int?,
    val energy: Int?,
) {
    /**
     * What TalkBack reads for the row, iOS's `Row.accessibilityText`: "Gold quality: 1125 gold, 15 energy, 35 health"
     * (spoken gold, energy, health; drawn gold, health, energy). A missing value is left out.
     */
    val accessibilityText: String
        get() {
            val parts = listOfNotNull(
                gold?.let { tr("%@ gold", it) },
                energy?.let { tr("%@ energy", it) },
                health?.let { tr("%@ health", it) },
            )
            val name = tr(quality.title)
            return if (parts.isEmpty()) tr("%@ quality", name) else tr("%@ quality: %@", name, parts.joinToString(", "))
        }

    /** The three values as drawn, in legacy's order on screen (gold, health, energy); a missing one is "—". */
    internal val shownValues: List<String>
        get() = listOf(gold, health, energy).map { it?.toString() ?: StardewStatsMetric.MISSING_VALUE }
}

/** The stats block's sizes. iOS: `StatsMetric` (`Components/StardewStats.swift`). */
internal object StardewStatsMetric {
    /**
     * A value's icon at the default text size; it grows with `body`. The quality star is drawn at the same scaled
     * side, as iOS does (`StatsMetric.valueIcon`).
     */
    val valueIcon: Dp = StardewNamedSize.Stats.valueIcon


    /** The art beside each value. iOS: `StardewArt.gold`, `health`, `energy` (the host's `Gold`, `Health`, `Energy`). */
    const val GOLD_ART: String = "Gold"
    const val HEALTH_ART: String = "Health"
    const val ENERGY_ART: String = "Energy"

    /** The quality stars (iOS `Rarity.xcassets`). */
    const val SILVER_STAR: String = "Silver_Icon"
    const val GOLD_STAR: String = "Gold_Icon"
    const val IRIDIUM_STAR: String = "Iridium_Icon_Icon"

    /** A value missing from the data. iOS: `StardewStatsView.missingValueText`. */
    const val MISSING_VALUE: String = "—"
}

/**
 * The quality rows of a fish's or a dish's detail (iOS `StardewStatsBlock` / `StardewStatsView`): each row a quality
 * star, then the sell price, health and energy, each beside its icon (`Gold`, `Health`, `Energy`), in `body`, on the
 * `surfaceCard` plate (`radius.card`, 8/12 padding, 4 between rows). Across, the three values share the row in equal
 * columns; at the accessibility text sizes ([isAccessibilityTextSize]) they stack under the star, so nothing clips.
 * The icons grow with `body` from 18 dp.
 *
 * TalkBack: each row is one stop of static text read as [StardewStatsRow.accessibilityText]; the icons are hidden.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewStats.swift` (lines 14-40, 41-235, 522-597).
 */
@Composable
fun StardewStatsBlock(rows: List<StardewStatsRow>, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        modifier = modifier
            .fillMaxWidth()
            .background(StardewTheme.colors.surfaceCard, RoundedCornerShape(StardewRadius.card))
            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
    ) {
        rows.forEach { StardewStatsRowView(it) }
    }
}

@Composable
private fun StardewStatsRowView(row: StardewStatsRow) {
    val side = scaledSize(StardewStatsMetric.valueIcon, StardewTextStyle.Body)
    val stacked = isAccessibilityTextSize()
    // Legacy's order on screen: gold, health, energy.
    val values = listOf(StardewStatsMetric.GOLD_ART, StardewStatsMetric.HEALTH_ART, StardewStatsMetric.ENERGY_ART)
        .zip(row.shownValues)
    Row(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = row.accessibilityText },
    ) {
        StardewArtImage(row.star, Modifier.size(side))
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                values.forEach { (art, value) -> StatsValue(art, value, side) }
            }
        } else {
            values.forEach { (art, value) -> StatsValue(art, value, side, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun StatsValue(art: String, value: String, side: Dp, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        StardewArtImage(art, Modifier.size(side))
        Text(
            text = value,
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary),
        )
    }
}
