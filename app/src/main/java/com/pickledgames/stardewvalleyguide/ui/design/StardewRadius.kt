package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Corner radii (iOS GUIDELINES "Corner radius"), iOS points as dp.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewRadius.swift`.
 */
object StardewRadius {
    /** 4: text fields. iOS: `StardewRadius.field`. */
    val field: Dp = 4.dp

    /** 10: detail-header plates; the section header/footer plate; the chat draft field. iOS: `StardewRadius.plate`. */
    val plate: Dp = 10.dp

    /** 12.5: the promo button. iOS: `StardewRadius.promo`. */
    val promo: Dp = 12.5.dp

    /** 15: cards, Stardew buttons, the stats plate, chat bubbles. iOS: `StardewRadius.card`. */
    val card: Dp = 15.dp

    /**
     * `radius.capsule`: half the height. Pills, the Ask bubble, chat chips. In Compose a
     * `RoundedCornerShape(50)` draws the same for any height. iOS: `StardewRadius.capsule(height:)`.
     */
    fun capsule(height: Dp): Dp = height / 2

    /** The capsule as a shape that follows its own height. iOS: `StardewRadius.capsule(height:)`. */
    val capsuleShape: RoundedCornerShape = RoundedCornerShape(percent = 50)

    /** Every fixed radius with its iOS name. For the catalog and tests. */
    val steps: List<Pair<String, Dp>> = listOf(
        "field" to field,
        "plate" to plate,
        "promo" to promo,
        "card" to card,
    )
}
