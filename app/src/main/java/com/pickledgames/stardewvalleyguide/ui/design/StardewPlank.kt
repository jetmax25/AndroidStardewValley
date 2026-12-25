package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What a plank says. The caller hands over the words and the art (by iOS asset name).
 *
 * iOS source: `StardewPlankHeader.swift` (`StardewPlankForm`).
 */
@Immutable
sealed interface StardewPlankForm {
    val title: String

    /** A heading alone, centred. */
    data class Plain(override val title: String) : StardewPlankForm

    /** "Loves +80" between [count] hearts on each side. */
    data class Reaction(override val title: String, val heart: String?, val count: Int) : StardewPlankForm

    /** A title, an optional icon and a stacked `0 / 53`, which is the Check once complete. */
    data class Progress(override val title: String, val icon: String?, val numerator: Int, val denominator: Int) :
        StardewPlankForm {
        /** Nothing is complete of nothing. iOS: `StardewPlankForm.isComplete`. */
        val isComplete: Boolean get() = numerator >= denominator && denominator > 0
    }

    /** Two headings, one at each end, over a two-column list. */
    data class Columns(override val title: String, val trailing: String) : StardewPlankForm

    /** What TalkBack reads: hearts and the Check are art, so the numbers stay in words. */
    val accessibilityLabel: String
        get() = when (this) {
            is Progress -> StardewComponentStrings.progress(title, numerator, denominator)
            is Columns -> "$title, $trailing"
            is Plain, is Reaction -> title
        }

    /** Text from the leading edge rather than the centre. iOS: `isLeadingAligned`. */
    val isLeadingAligned: Boolean get() = this is Progress || this is Columns
}

/** The only two sizes a plank's text comes in. iOS: `StardewPlankTextRole`. */
enum class StardewPlankTextRole(val textRole: StardewTextRole) {
    SectionHeader(StardewTextRole.SectionHeader),
    RowTitle(StardewTextRole.RowTitle),
}

/**
 * The legacy wood plank (`art.plank`, the `sign` art stretched behind white pixel text): a group's
 * heading, never a button. One TalkBack heading. Over [StardewColors.surfaceScreen], so a sticky
 * plank hides the rows under it whether or not the art has drawn. The text scales without limit
 * and the band grows with it.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewPlankHeader.swift` (`StardewPlank`,
 * `PlankMetric`).
 */
@Composable
fun StardewPlank(
    form: StardewPlankForm,
    modifier: Modifier = Modifier,
    role: StardewPlankTextRole = StardewPlankTextRole.SectionHeader,
) {
    val sign = rememberStardewBitmap(StardewArtTokens.PLANK)
    val heartSide = scaledSize(StardewNamedSize.Plank.heart)
    val iconSide = scaledSize(StardewNamedSize.Plank.icon)
    val checkSide = scaledSize(StardewNamedSize.Plank.check)
    val textStyle = StardewTheme.textStyle(role.textRole)
    val leading = form.isLeadingAligned
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s, Alignment.CenterHorizontally),
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .background(StardewTheme.colors.surfaceScreen)
            .drawBehind { sign?.let { drawSign(it) } }
            .clearAndSetSemantics {
                contentDescription = form.accessibilityLabel
                heading()
            }
            .padding(vertical = StardewSpace.s, horizontal = StardewSpace.l),
    ) {
        when (form) {
            is StardewPlankForm.Reaction -> Hearts(form.heart, form.count, heartSide)
            is StardewPlankForm.Progress -> if (form.icon != null) StardewArtImage(form.icon, Modifier.size(iconSide))
            else -> Unit
        }
        StardewWholeWordsText(
            form.title,
            style = textStyle.copy(textAlign = if (leading) TextAlign.Start else TextAlign.Center),
            modifier = if (leading) Modifier.weight(1f) else Modifier.weight(1f, fill = false),
        )
        when (form) {
            is StardewPlankForm.Reaction -> Hearts(form.heart, form.count, heartSide)
            is StardewPlankForm.Columns -> Text(form.trailing, style = textStyle)
            is StardewPlankForm.Progress ->
                if (form.isComplete) {
                    StardewArtImage(StardewArt.CHECK, Modifier.size(checkSide))
                } else {
                    Fraction(form.numerator, form.denominator)
                }
            is StardewPlankForm.Plain -> Unit
        }
    }
}

@Composable
private fun Hearts(heart: String?, count: Int, side: androidx.compose.ui.unit.Dp) {
    Row {
        repeat(max(count, 0)) { StardewArtImage(heart, Modifier.size(side)) }
    }
}

/** `0` over a rule over `53`, the digits one line each. iOS: `StardewPlank.fraction`. */
@Composable
private fun Fraction(numerator: Int, denominator: Int) {
    val style = StardewTheme.textStyle(StardewPlankTextRole.RowTitle.textRole)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(StardewSpace.hairline),
        modifier = Modifier.width(IntrinsicSize.Max),
    ) {
        Text("$numerator", style = style, maxLines = 1, softWrap = false)
        Box(
            Modifier
                .fillMaxWidth()
                .height(scaledSize(StardewSpace.hairline))
                .background(StardewTheme.colors.textPrimary),
        )
        Text("$denominator", style = style, maxLines = 1, softWrap = false)
    }
}

/**
 * The plank art stretched to the band, keeping its edges: the caps are
 * [StardewArtTokens.PlankCaps] of the image, squeezed when the band is smaller than two caps, as
 * UIKit squeezes a resizable image's caps. iOS: `StardewArt.resizableSign(_:)`.
 */
internal fun DrawScope.drawSign(image: ImageBitmap) {
    val caps = StardewArtTokens.PlankCaps
    val width = image.width
    val height = image.height
    if (width <= 2 || height <= 2) {
        drawStretched(image)
        return
    }
    val sourceX = min(max(caps.MINIMUM_HORIZONTAL, width * caps.HORIZONTAL_FRACTION), width / 2f - 1).roundToInt()
    val sourceY = min(max(caps.MINIMUM_VERTICAL, height * caps.VERTICAL_FRACTION), height / 2f - 1).roundToInt()
    // The image is 1x (nodpi): one image pixel is one dp, as one iOS point.
    val destinationX = min(sourceX * density, size.width / 2).roundToInt()
    val destinationY = min(sourceY * density, size.height / 2).roundToInt()
    val xs = intArrayOf(0, sourceX, width - sourceX, width)
    val ys = intArrayOf(0, sourceY, height - sourceY, height)
    val bandWidth = size.width.roundToInt()
    val bandHeight = size.height.roundToInt()
    val dxs = intArrayOf(0, destinationX, bandWidth - destinationX, bandWidth)
    val dys = intArrayOf(0, destinationY, bandHeight - destinationY, bandHeight)
    for (row in 0..2) {
        for (column in 0..2) {
            val sourceSize = IntSize(xs[column + 1] - xs[column], ys[row + 1] - ys[row])
            val destinationSize = IntSize(dxs[column + 1] - dxs[column], dys[row + 1] - dys[row])
            if (sourceSize.width <= 0 || sourceSize.height <= 0) continue
            if (destinationSize.width <= 0 || destinationSize.height <= 0) continue
            drawImage(
                image = image,
                srcOffset = IntOffset(xs[column], ys[row]),
                srcSize = sourceSize,
                dstOffset = IntOffset(dxs[column], dys[row]),
                dstSize = destinationSize,
                filterQuality = FilterQuality.None,
            )
        }
    }
}

/** The whole image stretched to the bounds (`scaleToFill`), as the wood strip draws `sign`. */
internal fun DrawScope.drawStretched(image: ImageBitmap) {
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        filterQuality = FilterQuality.None,
    )
}

/**
 * Explanatory text between sections, over the art (iOS GUIDELINES rule 03,
 * `stardewHeaderFooter`): `textSecondary` in [style] on opaque [StardewColors.surfaceOnArt], never
 * on bare art. [inset] is a grouped list's plate (`space.l` at the sides, `space.hairline` above and
 * below, `radius.plate`, the text `space.m` inside); without it the surface takes the full width, as
 * a plain list's sticky header does.
 *
 * iOS source: `Foundation/StardewFontBindings.swift` (`stardewHeaderFooter`, `StardewHeaderFooterView`).
 */
@Composable
fun StardewHeaderFooter(
    text: String,
    modifier: Modifier = Modifier,
    style: StardewTextStyle = StardewTextStyle.Footnote,
    inset: Boolean = true,
) {
    val colors = StardewTheme.colors
    val surface = if (inset) {
        Modifier
            .padding(horizontal = StardewSpace.l, vertical = StardewSpace.hairline)
            .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.plate))
    } else {
        Modifier.background(colors.surfaceOnArt)
    }
    Text(
        text = text,
        style = StardewTheme.textStyle(style).copy(color = colors.textSecondary),
        modifier = modifier
            .fillMaxWidth()
            .then(surface)
            .padding(StardewSpace.m),
    )
}
