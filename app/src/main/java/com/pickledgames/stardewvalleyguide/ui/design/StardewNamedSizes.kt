package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Art geometry and fixed frames, iOS points as dp (iOS GUIDELINES "Named sizes"). Not spacing and
 * not on the spacing scale. The groups follow the iOS metric enums whose values they are; the
 * components that read them arrive in ASV-009.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewNamedSizes.swift` for [Tile],
 * [Detail] and [Button]; the rest are the GUIDELINES "Named sizes" table, whose iOS values live in
 * each component's metric enum.
 */
object StardewNamedSize {
    /** `TileMetric`'s art geometry. iOS: `StardewNamedSize.Tile`. */
    object Tile {
        val nameSprite: Dp = 24.dp
        val ingredientSprite: Dp = 40.dp
        val portrait: Dp = 72.dp

        /** The frame art's opaque edge, a multiplier of the tile width. iOS GUIDELINES: `TileMetric.frameInset`. */
        const val FRAME_INSET: Float = 0.055f
    }

    /** `DetailMetric`'s art geometry. iOS: `StardewNamedSize.Detail`. */
    object Detail {
        val frame: Dp = 96.dp
        val lineIcon: Dp = 32.dp
    }

    /** `StardewButtonMetric`'s fixed frame. iOS: `StardewNamedSize.Button`. */
    object Button {
        /** The hit target (iOS GUIDELINES Accessibility 6). */
        val minimumHeight: Dp = 44.dp

        /** White at 70% on a disabled button. iOS GUIDELINES: `StardewButtonMetric.disabledTextAlpha`. */
        const val DISABLED_TEXT_ALPHA: Float = 0.7f
    }

    /** `PlankMetric`'s art geometry. iOS GUIDELINES "Named sizes". */
    object Plank {
        val heart: Dp = 30.dp
        val icon: Dp = 48.dp
        val check: Dp = 44.dp
    }

    /**
     * `StatsMetric`'s art geometry. iOS GUIDELINES "Named sizes". No `qualityIcon`: the quality star draws at
     * [valueIcon]'s side, as iOS does (unused token removed by ASV-339).
     */
    object Stats {
        val valueIcon: Dp = 18.dp
        val phaseImage: Dp = 40.dp
        val lineIcon: Dp = 32.dp
    }

    /** `StardewPromoButtonMetric`'s fixed frame. iOS GUIDELINES "Named sizes". */
    object PromoButton {
        val maximumWidth: Dp = 300.dp
        val minimumHeight: Dp = 75.dp
        val sparkleStartX: Dp = 50.dp
        val sparkleStartY: Dp = 300.dp

        /** iOS GUIDELINES: `StardewPromoButtonMetric.sparkleOpacity`. */
        const val SPARKLE_OPACITY: Float = 0.25f
    }

    /** `RowMetric`'s art geometry. iOS GUIDELINES "Named sizes". */
    object Row {
        val spriteSide: Dp = 48.dp
        val boxSide: Dp = 44.dp
        val boxSideMaximum: Dp = 64.dp
        val arrowSide: Dp = 24.dp
        val arrowSideMaximum: Dp = 36.dp
        val leadingWidth: Dp = 36.dp
        val iconSideMaximum: Dp = 40.dp

        /** A row's sprite and box grow with `title2` up to this multiple of their default size. */
        const val MAXIMUM_GROWTH: Float = 1.5f
    }
}
