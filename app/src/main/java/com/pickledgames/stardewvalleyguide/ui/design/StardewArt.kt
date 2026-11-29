package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver

/**
 * The components' one way to the art: an iOS asset name (`sign`, `Item-Frame`, `Arrow`, a
 * `spriteKey`) resolved to the exported `sv_*` drawable through [SpriteResolver] (ASV-005), drawn
 * nearest-neighbour. A name with no exported sprite is a blank, never the placeholder sprite and
 * never a crash, as iOS's `StardewArt` treats a `nil` image ("no invented data").
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Foundation/StardewArt.swift` (the host hands CoreUI
 * its art; on Android the drawables are in the app).
 */
object StardewArt {
    /** `StardewArt.check`: a checked box, and a complete plank's Check. */
    const val CHECK: String = "Check"

    /** `StardewArt.uncheck`: an unchecked box. */
    const val UNCHECK: String = "Uncheck"

    /** `StardewArt.down`: the arrow of a row that expands in place (`arrowPointsDown`). */
    const val DOWN: String = "Down"

    /** The promo button's sparkle (`BG_FX_sparkle`, iOS `StardewPromoButtonStyle`). */
    const val SPARKLE: String = "BG_FX_sparkle"
}

/**
 * The bitmap for [iosName], or null when the export has no sprite of that name. Resolved once per
 * name. [SpriteResolver.index] parses the manifest on first use; ASV-007's start-up warms it.
 */
@Composable
fun rememberStardewBitmap(iosName: String?): ImageBitmap? {
    val context = LocalContext.current
    val id = remember(iosName) { iosName?.let { SpriteResolver.find(context, it) } } ?: return null
    return ImageBitmap.imageResource(id)
}

/**
 * The art named [iosName], aspect-fit in [modifier]'s bounds ([StardewArtTokens.HubIcon.contentScale])
 * and scaled nearest-neighbour, hidden
 * from accessibility (art is never a VoiceOver/TalkBack stop). A missing sprite draws an empty
 * frame of the same size, so the text beside it still lines up.
 */
@Composable
fun StardewArtImage(
    iosName: String?,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberStardewBitmap(iosName)
    Box(modifier.drawBehind { bitmap?.let { drawFitted(it) } })
}

/**
 * [image] aspect-fit and centred in the bounds, nearest-neighbour, its frame snapped to whole
 * pixels: a letterboxed sprite (such as `Map`) never lands on a fraction of a pixel, so it draws
 * the same on every machine (and in every screenshot golden).
 */
internal fun DrawScope.drawFitted(image: ImageBitmap) {
    if (image.width <= 0 || image.height <= 0 || size.width <= 0f || size.height <= 0f) return
    val scale = minOf(size.width / image.width, size.height / image.height)
    val width = (image.width * scale).roundToInt()
    val height = (image.height * scale).roundToInt()
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
        dstSize = IntSize(width, height),
        filterQuality = StardewArtTokens.HubIcon.filterQuality,
    )
}

/**
 * [base] grown with the text size as iOS's `UIFontMetrics(forTextStyle: style)` grows it, capped at
 * [maximum]. Android has one font scale for all text, so the growth is [style]'s drawn size over
 * its default size (Android 14+'s non-linear scaling included, as the text's own).
 */
@Composable
fun scaledSize(base: Dp, style: StardewTextStyle = StardewTextStyle.Title2, maximum: Dp? = null): Dp {
    val density = LocalDensity.current
    val growth = with(density) { style.defaultSize.sp.toDp().value } / style.defaultSize
    val scaled = (base.value * growth).dp
    return if (maximum != null && scaled > maximum) maximum else scaled
}
