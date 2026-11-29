package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * The shadows (iOS GUIDELINES "Elevation"). There is no other shadow: rows, cards, tiles, planks
 * and footer plates are flat. Colours come from the role table ([StardewColors.textShadow],
 * [StardewColors.shadowSoft]), never from this file.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewElevation.swift`.
 */
object StardewElevation {

    /**
     * `elevation.textHard`: the hard text shadow. **Pixel face only**, and it follows the face
     * actually drawn: the system font draws no shadow ([StardewTypography.textStyle] decides).
     * iOS: `StardewElevation.TextHard`.
     */
    object TextHard {
        /** At or below this drawn size (dp, the sp size converted by the density) the offset is [smallOffset]. iOS: `TextHard.threshold`. */
        const val THRESHOLD_SP: Float = 20f

        /** 1 × 1 at a drawn size ≤ 20. iOS: `TextHard.smallOffset`. */
        val smallOffset: DpOffset = DpOffset(1.dp, 1.dp)

        /** 2 × 2 above 20. iOS: `TextHard.largeOffset`. */
        val largeOffset: DpOffset = DpOffset(2.dp, 2.dp)

        /** Hard: no blur. iOS: `TextHard.blur`. */
        const val BLUR: Float = 0f

        /** The offset for text drawn at [drawnSize] (dp, the role's sp converted by the density). iOS: `TextHard.offset(forPointSize:)`. */
        fun offset(drawnSize: Float): DpOffset = if (drawnSize > THRESHOLD_SP) largeOffset else smallOffset
    }

    /** A soft shadow: [StardewColors.shadowSoft] at [opacity], blurred by [radius], moved by [offset]. iOS: `StardewElevation.Soft`. */
    @Immutable
    data class Soft(val opacity: Float, val radius: Dp, val offset: DpOffset)

    /** `elevation.floating`: the Ask bubble. `shadowSoft` at 0.35, radius 6, offset (0, 2). iOS: `StardewElevation.floating`. */
    val floating: Soft = Soft(opacity = 0.35f, radius = 6.dp, offset = DpOffset(0.dp, 2.dp))

    /** `elevation.promo`: the promo button. `shadowSoft` at 1.0, radius 3, offset (0, 3). iOS: `StardewElevation.promo`. */
    val promo: Soft = Soft(opacity = 1f, radius = 3.dp, offset = DpOffset(0.dp, 3.dp))
}
