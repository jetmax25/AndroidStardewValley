package com.pickledgames.stardewvalleyguide.ui.design

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking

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

    /**
     * The iOS imagesets whose `Contents.json` sets `"template-rendering-intent": "template"` at
     * `034ccf35`: UIKit draws them as a silhouette in the tint colour (white,
     * [StardewColors.tint]), never in their own colours. The sprite export (`SPRITES.json`) does not
     * carry the intent, so it is listed here; [StardewArtImage] tints these.
     */
    val TEMPLATE_IMAGES: Set<String> = setOf(
        "CommunityCenter_Icon",
        "Gift_Icon",
        "Map_Icon",
        "Museum_Icon",
        "Mute",
        "Unmute",
        "calandar_icon",
        "cancel",
        "clock",
        "high-low",
        "low-high",
    )

    /** Whether [iosName] is drawn as a tinted silhouette, as iOS draws a template image. */
    fun isTemplate(iosName: String?): Boolean = iosName != null && iosName in TEMPLATE_IMAGES
}

/**
 * One decoded bitmap per drawable for the whole process, decoded off the main thread. The art is
 * large (`sign` is 1346 × 1022, the sparkle 2027 × 1370), so a plank or strip must never decode its
 * own copy: every composition asks here and shares the one [ImageBitmap].
 */
object StardewArtCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bitmaps = ConcurrentHashMap<Int, Deferred<ImageBitmap>>()
    private val decoding = AtomicInteger(0)

    /** True when no decode is running. Tests wait on it before a screenshot. */
    val isIdle: Boolean get() = decoding.get() == 0

    /** The decoded bitmap for [id], or null while it is not decoded yet. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun cached(@DrawableRes id: Int): ImageBitmap? =
        bitmaps[id]?.takeIf { it.isCompleted && !it.isCancelled }?.getCompleted()

    /** Decodes [id] once, on an IO thread, and shares the result with every caller. */
    suspend fun load(context: Context, @DrawableRes id: Int): ImageBitmap = request(context, id).await()

    /** Decodes [iosNames] now and waits for them: for a host (or a test) that wants the art ready before it draws. */
    fun preload(context: Context, iosNames: Collection<String>) {
        val requests = iosNames.mapNotNull { SpriteResolver.find(context, it) }.map { request(context, it) }
        runBlocking { requests.forEach { it.await() } }
    }

    private fun request(context: Context, @DrawableRes id: Int): Deferred<ImageBitmap> {
        val resources = context.applicationContext.resources
        return bitmaps.computeIfAbsent(id) {
            decoding.incrementAndGet()
            scope.async {
                try {
                    // nodpi art: decoded at its own size, one image pixel per dp as one iOS point.
                    val options = BitmapFactory.Options().apply { inScaled = false }
                    BitmapFactory.decodeResource(resources, id, options).asImageBitmap()
                } finally {
                    decoding.decrementAndGet()
                }
            }
        }
    }
}

/**
 * The bitmap for [iosName], or null when the export has no sprite of that name or while it is
 * still decoding (a blank of the same size draws meanwhile). Shared through [StardewArtCache].
 *
 * [SpriteResolver.index] parses the manifest on first use; no ticket calls `SpriteResolver.warmUp`
 * at start-up yet (a follow-up of ASV-009 for the app shell).
 */
@Composable
fun rememberStardewBitmap(iosName: String?): ImageBitmap? {
    val context = LocalContext.current
    val id = remember(iosName) { iosName?.let { SpriteResolver.find(context, it) } } ?: return null
    val bitmap by produceState(initialValue = StardewArtCache.cached(id), id) {
        if (value == null) value = StardewArtCache.load(context, id)
    }
    return bitmap
}

/**
 * The art named [iosName], aspect-fit in [modifier]'s bounds ([StardewArtTokens.HubIcon.contentScale])
 * and scaled nearest-neighbour, hidden from accessibility (art is never a TalkBack stop). A missing
 * sprite draws an empty frame of the same size, so the text beside it still lines up. A template
 * image ([StardewArt.TEMPLATE_IMAGES]) draws as a silhouette in [StardewColors.tint], as on iOS.
 */
@Composable
fun StardewArtImage(
    iosName: String?,
    modifier: Modifier = Modifier,
) {
    val bitmap = rememberStardewBitmap(iosName)
    val tint = if (StardewArt.isTemplate(iosName)) StardewTheme.colors.tint else null
    val filter = remember(tint) { tint?.let { ColorFilter.tint(it, BlendMode.SrcIn) } }
    Box(modifier.drawBehind { bitmap?.let { drawFitted(it, filter) } })
}

/**
 * [image] aspect-fit and centred in the bounds, nearest-neighbour, its frame snapped to whole
 * pixels, so a letterboxed sprite never lands on a fraction of a pixel.
 */
internal fun DrawScope.drawFitted(image: ImageBitmap, colorFilter: ColorFilter? = null) {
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
        colorFilter = colorFilter,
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
