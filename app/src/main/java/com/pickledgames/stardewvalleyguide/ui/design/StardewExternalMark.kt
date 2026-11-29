package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * `art.externalMark`: the mark of a row that leaves the app. iOS draws SF Symbol
 * `arrow.up.right.square` ([StardewArtTokens.EXTERNAL_MARK_IOS_SYMBOL]); `material-icons-core` has
 * no "open in new" glyph, so this draws the same figure: a rounded square, open at its top-right
 * corner, with an arrow leaving through the gap. One stroke colour, set by the `Icon`'s tint
 * ([StardewColors.textPrimary]), as iOS draws it in `textPrimary`.
 *
 * iOS source: `StardewRow.swift` (`Mark.external`), GUIDELINES "External-link mark".
 */
object StardewExternalMark {
    val imageVector: ImageVector by lazy {
        ImageVector.Builder(
            name = "StardewExternalMark",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // The square, its top-right corner left open for the arrow.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(11f, 3.5f)
                horizontalLineTo(6f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 3.5f, y1 = 6f)
                verticalLineTo(18f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 6f, y1 = 20.5f)
                horizontalLineTo(18f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 20.5f, y1 = 18f)
                verticalLineTo(13f)
            }
            // The arrow: its shaft from the middle to the corner, and its head.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10f, 14f)
                lineTo(20.5f, 3.5f)
                moveTo(14f, 3.5f)
                horizontalLineTo(20.5f)
                verticalLineTo(10f)
            }
        }.build()
    }
}
