package com.pickledgames.stardewvalleyguide.ui.itemdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickledgames.stardewvalleyguide.itemdetail.SellPrice
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.scaledSize

/** The sell-price card's metrics. iOS: `SellPrices` (`ItemDetailView.swift`). */
internal object SellPricesMetric {
    /** iOS asset `Gold`: the coin beside each price (`StardewTheme.current.art.gold`). */
    const val GOLD_ART: String = "Gold"

    /** The coin's side at the default text size, grown with `body`. iOS: `@ScaledMetric(relativeTo: .body) iconSide = 18`. */
    val iconSide = 18.dp

    /** The space between two rows' glass, half above and half below the card. iOS: `StardewRowCell.gap`. */
    val gap = 2.dp

    /**
     * The `body` size iOS's first accessibility text size (AX1) draws, over its default 17: from that
     * size up, a quality and its price stack (iOS `dynamicTypeSize.isAccessibilitySize`).
     */
    const val ACCESSIBILITY_BODY_SIZE: Float = 28f
}

/**
 * Whether the text is at iOS's accessibility sizes (AX1 and up), measured as `body`'s drawn size
 * over its default, as [scaledSize] measures growth: Android has one font scale for all text.
 */
@Composable
internal fun isAccessibilityTextSize(): Boolean {
    val body = StardewTextStyle.Body.defaultSize
    val drawn = with(LocalDensity.current) { body.sp.toDp().value }
    return drawn >= SellPricesMetric.ACCESSIBILITY_BODY_SIZE
}

/**
 * iOS's stats line under the item's name: each price beside the `Gold` coin on a [StardewCard], since
 * body text may not sit on bare art. The quality is at the leading edge and the price at the trailing
 * one; at the accessibility sizes the two stack, where sharing a line would break both mid-word.
 * [missingPrice] ("Sell price not listed") replaces the lines when there is no price.
 *
 * One TalkBack stop per price, read as its quality and its price.
 *
 * iOS source (`034ccf35`): `ItemDetailView.swift:210-273` (`SellPrices`).
 */
@Composable
fun SellPrices(prices: List<SellPrice>, missingPrice: String?, modifier: Modifier = Modifier) {
    StardewCard(modifier.padding(vertical = SellPricesMetric.gap / 2)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
            if (missingPrice != null) PriceText(missingPrice)
            val stacked = isAccessibilityTextSize()
            prices.forEach { price -> PriceLine(price, stacked) }
        }
    }
}

@Composable
private fun PriceLine(price: SellPrice, stacked: Boolean) {
    val iconSide = scaledSize(SellPricesMetric.iconSide, style = StardewTextStyle.Body)
    val value: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs)) {
            StardewArtImage(SellPricesMetric.GOLD_ART, Modifier.size(iconSide))
            PriceText(price.price)
        }
    }
    val line = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    if (stacked) {
        Column(line, verticalArrangement = Arrangement.spacedBy(StardewSpace.hairline)) {
            PriceText(price.quality)
            value()
        }
    } else {
        Row(line, verticalAlignment = Alignment.CenterVertically) {
            PriceText(price.quality)
            Spacer(Modifier.weight(1f))
            value()
        }
    }
}

@Composable
private fun PriceText(text: String) {
    Text(text, style = StardewTheme.textStyle(StardewTextRole.Body))
}
