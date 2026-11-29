package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The art tokens (iOS GUIDELINES "Art"): which picture each place draws, and how. The pictures are
 * named here by their iOS asset name; ASV-005 exports them to drawables and ASV-009's components
 * resolve them. A missing picture is a blank, never a crash.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewArtTokens.swift` (`StardewArtToken`)
 * and `StardewArt.swift` (the art the host hands over).
 */
object StardewArtTokens {

    /** `art.backdrop`: `splash_bg` under a regular blur at 90%, on every screen. The blur follows the appearance. iOS: `StardewArtToken.Backdrop`. */
    object Backdrop {
        /** The iOS asset name. */
        const val IMAGE: String = "splash_bg"

        /** The blur view's opacity over the art. iOS: `Backdrop.blurAlpha`. */
        const val BLUR_ALPHA: Float = 0.90f
    }

    /** `art.plank`: the wood plank art, for section planks. iOS: `StardewArtToken.plank` (`StardewArt.sign`). */
    const val PLANK: String = "sign"

    /** `art.frame`: `Item-Frame`, for tiles and the detail-header frame. iOS: `StardewArtToken.frame`. */
    const val FRAME: String = "Item-Frame"

    /** `art.arrow`: the pixel arrow, for rows that open a screen. iOS: `StardewArtToken.arrow`. */
    const val ARROW: String = "arrow"

    /**
     * `art.externalMark`: rows that leave the app. iOS draws SF Symbol `arrow.up.right.square` in
     * `textPrimary` in the arrow's frame. Android has no SF Symbols; `material-icons-core` (on the
     * classpath) has no "open in new" glyph (that is only in the large `material-icons-extended`),
     * so ASV-009 draws the mark as its own `ImageVector`. iOS: `StardewArtToken.externalMarkSymbolName`.
     */
    const val EXTERNAL_MARK_IOS_SYMBOL: String = "arrow.up.right.square"

    /**
     * `art.hubIcon`: one full-colour game sprite per hub row, 48 at the default size, growing with
     * `title2` to 72, scaled nearest-neighbour, aspect-fit (never cropped or stretched).
     * iOS: `StardewArtToken.HubIcon`.
     */
    object HubIcon {
        val side: Dp = 48.dp

        /** The growth cap: 1.5 × [side]. iOS: `HubIcon.maximumGrowth`. */
        const val MAXIMUM_GROWTH: Float = 1.5f
        val maximumSide: Dp = side * MAXIMUM_GROWTH
        val textStyle: StardewTextStyle = StardewTextStyle.Title2
        val contentScale: ContentScale = ContentScale.Fit

        /** Nearest-neighbour: pixel art stays crisp. iOS: `HubIcon.magnificationFilter = .nearest`. */
        val filterQuality: FilterQuality = FilterQuality.None
    }

    /**
     * The plank art's stretch caps: 22% of the width and 28% of the height, at least 16 and 6,
     * always leaving a middle to stretch. iOS: `StardewArt.resizableSign(_:)`.
     */
    object PlankCaps {
        const val HORIZONTAL_FRACTION: Float = 0.22f
        const val VERTICAL_FRACTION: Float = 0.28f
        const val MINIMUM_HORIZONTAL: Float = 16f
        const val MINIMUM_VERTICAL: Float = 6f
    }
}
