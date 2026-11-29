package com.pickledgames.stardewvalleyguide.ui.design

import android.content.Context
import android.content.res.Resources
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteIndex
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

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

    /** The drawables [TEMPLATE_IMAGES] resolve to through [index] (`sv_clock`, `sv_map_icon`, …). */
    fun templateDrawables(index: SpriteIndex): Set<String> = TEMPLATE_IMAGES.mapNotNull { index.drawableName(it) }.toSet()

    @Volatile
    private var templates: Set<String>? = null

    /**
     * Whether [iosName] draws as a tinted silhouette, as iOS draws a template image. Matched by the
     * drawable the name resolves to, so any spelling [SpriteResolver] accepts (`"Clock"`, `"map_icon"`)
     * tints as the iOS name does.
     */
    fun isTemplate(context: Context, iosName: String?): Boolean {
        if (iosName.isNullOrBlank()) return false
        val index = SpriteResolver.index(context)
        val set = templates ?: templateDrawables(index).also { templates = it }
        return index.drawableName(iosName) in set
    }
}

/** One cached decode: a drawable at one power-of-two sample size. */
private data class ArtKey(@DrawableRes val id: Int, val sampleSize: Int)

/**
 * Decoded art, shared by every composition: each drawable is decoded once per sample size, off the
 * main thread, and kept in a cache bounded by bytes (an eighth of the heap), least recently used
 * first out. A plank or strip never decodes its own copy of `sign` (1346 × 1022); art drawn far
 * below its own size (the template `clock` is 2000 × 2000) is decoded downsampled to what is drawn
 * ([sampleSize]). A decode that fails (no bitmap, or out of memory) is not cached: it draws the
 * documented blank and is tried again the next time the art is asked for.
 */
object StardewArtCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap<ArtKey, Deferred<ImageBitmap?>>()
    private val bounds = ConcurrentHashMap<Int, IntSize>()
    private val pending = AtomicInteger(0)

    /** The cache's size in bytes: an eighth of the heap, as Android's guidance for bitmap caches. */
    private val maximumBytes: Int = (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    private val bitmaps = object : LruCache<ArtKey, ImageBitmap>(maximumBytes) {
        override fun sizeOf(key: ArtKey, value: ImageBitmap): Int = value.asAndroidBitmap().allocationByteCount
    }

    /** True when no art is being decoded or handed to a composition. Tests wait on it before a screenshot. */
    val isIdle: Boolean get() = pending.get() == 0

    /** Drops every cached bitmap (the system asks an app to trim memory). */
    fun clear() = bitmaps.evictAll()

    /**
     * The largest power of two to sample [image] by, so the decode is still at least the size it is
     * drawn at when aspect-fit into [drawn] (pixels). 1 when [drawn] is unknown (the art fills a
     * band: planks, the strip, frames).
     */
    fun sampleSize(image: IntSize, drawn: IntSize?): Int {
        if (drawn == null || drawn.width <= 0 || drawn.height <= 0 || image.width <= 0 || image.height <= 0) return 1
        val fit = minOf(drawn.width.toFloat() / image.width, drawn.height.toFloat() / image.height)
        var sample = 1
        while (fit * sample * 2 <= 1f) sample *= 2
        return sample
    }

    /** The cached bitmap for [id] drawn at [drawn], or null when it is not decoded yet. Never decodes. */
    fun cached(@DrawableRes id: Int, drawn: IntSize? = null): ImageBitmap? {
        val size = bounds[id] ?: return if (drawn == null) bitmaps.get(ArtKey(id, 1)) else null
        return bitmaps.get(ArtKey(id, sampleSize(size, drawn)))
    }

    /** The bitmap for [id] at [drawn], decoded once on an IO thread and shared; null if the decode failed. */
    suspend fun load(context: Context, @DrawableRes id: Int, drawn: IntSize? = null): ImageBitmap? {
        pending.incrementAndGet()
        try {
            return request(context, id, drawn).await()
        } finally {
            pending.decrementAndGet()
        }
    }

    /**
     * Marks a composition's load as running until [block] (the load and the state write after it)
     * ends, so a test's idling check never sees "idle" between the decode and the redraw.
     */
    internal suspend fun <T> tracked(block: suspend () -> T): T {
        pending.incrementAndGet()
        try {
            return block()
        } finally {
            pending.decrementAndGet()
        }
    }

    /** Decodes [iosNames] at full size now and waits: for a host (or a test) that wants the art ready before it draws. */
    fun preload(context: Context, iosNames: Collection<String>) {
        val ids = iosNames.mapNotNull { SpriteResolver.find(context, it) }
        runBlocking { ids.forEach { load(context, it) } }
    }

    private suspend fun request(context: Context, @DrawableRes id: Int, drawn: IntSize?): Deferred<ImageBitmap?> {
        val resources = context.applicationContext.resources
        val image = bounds[id] ?: withContext(Dispatchers.IO) { decodeBounds(resources, id) }?.also { bounds[id] = it }
            ?: return CompletableDeferred(null)
        val key = ArtKey(id, sampleSize(image, drawn))
        bitmaps.get(key)?.let { return CompletableDeferred(it) }
        return inFlight.computeIfAbsent(key) {
            scope.async {
                val bitmap = try {
                    // nodpi art: one image pixel per dp, as one iOS point, before sampling.
                    val options = BitmapFactory.Options().apply {
                        inScaled = false
                        inSampleSize = key.sampleSize
                    }
                    BitmapFactory.decodeResource(resources, id, options)?.asImageBitmap()
                } catch (error: OutOfMemoryError) {
                    null
                }
                if (bitmap != null) bitmaps.put(key, bitmap)
                inFlight.remove(key)
                bitmap
            }
        }
    }

    private fun decodeBounds(resources: Resources, @DrawableRes id: Int): IntSize? {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeResource(resources, id, options)
        return if (options.outWidth > 0 && options.outHeight > 0) IntSize(options.outWidth, options.outHeight) else null
    }
}

/**
 * The bitmap for [iosName], or null when the export has no sprite of that name, while it is still
 * decoding, or when its decode failed (a blank of the same size draws). Shared through
 * [StardewArtCache]. [drawn] (pixels) lets a small drawing of large art decode downsampled; null
 * decodes at full size. A new name or size swaps the art at once: the state is keyed by both.
 *
 * [SpriteResolver.index] parses the manifest on first use; the Compose shell's debug-only activity
 * calls `SpriteResolver.warmUp` at start-up (ASV-007), so that first use is usually already done.
 */
@Composable
fun rememberStardewBitmap(iosName: String?, drawn: IntSize? = null): ImageBitmap? {
    val context = LocalContext.current
    val id = remember(iosName) { iosName?.let { SpriteResolver.find(context, it) } } ?: return null
    val state = remember(id, drawn) { mutableStateOf(StardewArtCache.cached(id, drawn)) }
    LaunchedEffect(id, drawn) {
        if (state.value == null) StardewArtCache.tracked { state.value = StardewArtCache.load(context, id, drawn) }
    }
    return state.value
}

/**
 * The art named [iosName], aspect-fit in [modifier]'s bounds ([StardewArtTokens.HubIcon.contentScale])
 * and scaled nearest-neighbour, hidden from accessibility (art is never a TalkBack stop). A missing
 * sprite draws an empty frame of the same size, so the text beside it still lines up. A template
 * image ([StardewArt.TEMPLATE_IMAGES]) draws as a silhouette in [StardewColors.tint], as on iOS.
 * The art is decoded once its size is known, downsampled when it is drawn far below its own size.
 */
@Composable
fun StardewArtImage(
    iosName: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var drawn by remember { mutableStateOf<IntSize?>(null) }
    val bitmap = if (drawn != null) rememberStardewBitmap(iosName, drawn) else null
    val isTemplate = remember(iosName) { StardewArt.isTemplate(context, iosName) }
    val tint = if (isTemplate) StardewTheme.colors.tint else null
    val filter = remember(tint) { tint?.let { ColorFilter.tint(it, BlendMode.SrcIn) } }
    Box(
        modifier
            .onSizeChanged { drawn = it }
            .drawBehind { bitmap?.let { drawFitted(it, filter) } },
    )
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
