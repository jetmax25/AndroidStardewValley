package com.pickledgames.stardewvalleyguide.ui.design

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.annotation.VisibleForTesting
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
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
 * ([sampleSize]). A decode that fails (no bitmap, out of memory, or any other error) is not cached:
 * it draws the documented blank and is tried again the next time the art is asked for.
 *
 * The pending count behind [isIdle] never depends on the caller's dispatcher (ASV-179): a load is
 * counted by a job in the cache's own scope, which is never cancelled and runs on the IO pool, and
 * a composition's [tracked] work is released as soon as its coroutine is cancelled, even when the
 * dispatcher that would run its `finally` is gone (a test's main looper after the test ends).
 */
object StardewArtCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // The value type is nullable only so [request]'s mapping can return null ("map nothing"); the map never holds a null.
    private val inFlight = ConcurrentHashMap<ArtKey, Deferred<ImageBitmap?>?>()
    private val bounds = ConcurrentHashMap<Int, IntSize>()
    private val pending = AtomicInteger(0)

    /** The cache's size in bytes: an eighth of the heap, as Android's guidance for bitmap caches. */
    private val maximumBytes: Int = (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    private val bitmaps = object : LruCache<ArtKey, ImageBitmap>(maximumBytes) {
        override fun sizeOf(key: ArtKey, value: ImageBitmap): Int = value.asAndroidBitmap().allocationByteCount
    }

    /** The full decode of one drawable; a test may swap it to hold or fail a decode. */
    @VisibleForTesting
    @Volatile
    internal var decoder: (Resources, Int, BitmapFactory.Options) -> Bitmap? =
        { resources, id, options -> BitmapFactory.decodeResource(resources, id, options) }

    /**
     * Runs between [request]'s cache check and its in-flight lookup; a test may swap it to finish a
     * decode there. The re-check of the cache must stay inside the `computeIfAbsent` mapping, and
     * nothing may run between this seam and that lookup: anything placed there could miss a decode
     * that finished meanwhile (ASV-342, ASV-343).
     */
    @VisibleForTesting
    @Volatile
    internal var betweenCheckAndInsert: suspend () -> Unit = {}

    /**
     * Runs as the last step of a load's job, after the job's own release and before its result is
     * published to the caller's `await`; a test may swap it to check [isIdle] there (ASV-343).
     */
    @VisibleForTesting
    @Volatile
    internal var atLoadBodyEnd: () -> Unit = {}

    /** True when no art is being decoded or handed to a composition. Tests wait on it before a screenshot. */
    val isIdle: Boolean get() = pending.get() == 0

    /** Drops every cached bitmap, the pre-scaled ones too (the system asks an app to trim memory). */
    fun clear() {
        bitmaps.evictAll()
        StardewArtScaler.clear()
    }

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

    /**
     * The bitmap for [id] at [drawn], decoded once on an IO thread and shared; null if the decode failed.
     * The load runs and is counted in the cache's own scope: cancelling the caller only stops its wait.
     * The job holds only the application context, never the caller's (an activity may end first).
     */
    suspend fun load(context: Context, @DrawableRes id: Int, drawn: IntSize? = null): ImageBitmap? {
        val application = context.applicationContext
        return counted { request(application, id, drawn).await() }.await()
    }

    /**
     * Marks a composition's work as running until [block] (a load and the state write after it)
     * ends, so a test's idling check never sees "idle" between the decode and the redraw. The mark is
     * also released the moment the caller is cancelled, without waiting for its dispatcher to run the
     * `finally` (a disposed composition whose dispatcher is gone would otherwise hold it for ever).
     */
    internal suspend fun <T> tracked(block: suspend () -> T): T {
        val mark = Mark()
        // A child of the caller's job: cancelling the caller cancels it on the cancelling thread.
        val watcher = Job(currentCoroutineContext()[Job])
        watcher.invokeOnCompletion { mark.release() }
        try {
            return block()
        } finally {
            mark.release()
            watcher.complete()
        }
    }

    /** Decodes [iosNames] at full size now and waits: for a host (or a test) that wants the art ready before it draws. */
    fun preload(context: Context, iosNames: Collection<String>) {
        val ids = iosNames.mapNotNull { SpriteResolver.find(context, it) }
        runBlocking { ids.forEach { load(context, it) } }
    }

    /** One count on [pending], released at most once. */
    private class Mark {
        private val held = AtomicBoolean(true)

        init {
            pending.incrementAndGet()
        }

        fun release() {
            if (held.compareAndSet(true, false)) pending.decrementAndGet()
        }
    }

    /**
     * Runs [block] in the cache's scope, counted from now until the job completes, however it
     * completes. The body releases the count in its own `finally`, before the job's result is
     * published, so [isIdle] is already true when an `await` returns (ASV-343: a completion handler
     * runs after the result is visible, so a caller could see "busy" right after its load). The
     * completion handler still releases a job whose body never ran.
     */
    private fun <T> counted(block: suspend CoroutineScope.() -> T): Deferred<T> {
        val mark = Mark()
        val job = try {
            scope.async {
                try {
                    block()
                } finally {
                    mark.release()
                    atLoadBodyEnd()
                }
            }
        } catch (error: Throwable) {
            mark.release()
            throw error
        }
        job.invokeOnCompletion { mark.release() }
        return job
    }

    /** [application] is the application context ([load] passes it). */
    private suspend fun request(application: Context, @DrawableRes id: Int, drawn: IntSize?): Deferred<ImageBitmap?> {
        val resources = application.resources
        val image = bounds[id] ?: withContext(Dispatchers.IO) { decodeBounds(resources, id) }?.also { bounds[id] = it }
            ?: return CompletableDeferred(null)
        val key = ArtKey(id, sampleSize(image, drawn))
        bitmaps.get(key)?.let { return CompletableDeferred(it) }
        betweenCheckAndInsert()
        // The cache is checked again inside the map's lock for [key] (ASV-342): a decode puts its
        // bitmap before it leaves [inFlight] under that lock, so a decode that finished since the
        // check above is found here and not started again. Null maps nothing, so the hit is returned.
        var hit: ImageBitmap? = null
        // Started only once it is in the map, so its own removal can never run before it is there.
        val job = inFlight.computeIfAbsent(key) { k ->
            hit = bitmaps.get(k)
            if (hit == null) decodeJob(resources, k) else null
        }
        return job?.also { it.start() } ?: CompletableDeferred(hit)
    }

    /** The decode of [key], which leaves [inFlight] however it ends, so a failed decode is retried. */
    private fun decodeJob(resources: Resources, key: ArtKey): Deferred<ImageBitmap?> {
        lateinit var job: Deferred<ImageBitmap?>
        job = scope.async(start = CoroutineStart.LAZY) {
            try {
                decode(resources, key)?.also { bitmaps.put(key, it) }
            } finally {
                inFlight.remove(key, job)
            }
        }
        return job
    }

    private fun decode(resources: Resources, key: ArtKey): ImageBitmap? = try {
        // nodpi art: one image pixel per dp, as one iOS point, before sampling.
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inSampleSize = key.sampleSize
        }
        decoder(resources, key.id, options)?.asImageBitmap()
    } catch (error: OutOfMemoryError) {
        null
    } catch (error: Exception) {
        null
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
 * image ([StardewArt.TEMPLATE_IMAGES]) draws as a silhouette in [templateColor]: by default
 * [StardewColors.tint] (white, iOS's window tint, which UIKit template images take); a place that
 * iOS draws in SwiftUI's default `.primary` passes its own (a row tag's icon, ASV-343). Art that is
 * not a template is never tinted.
 * The art is decoded once its size is known, downsampled when it is drawn far below its own size.
 */
@Composable
fun StardewArtImage(
    iosName: String?,
    modifier: Modifier = Modifier,
    templateColor: Color = StardewTheme.colors.tint,
) {
    val context = LocalContext.current
    var drawn by remember { mutableStateOf<IntSize?>(null) }
    val bitmap = if (drawn != null) rememberStardewBitmap(iosName, drawn) else null
    val isTemplate = remember(iosName) { StardewArt.isTemplate(context, iosName) }
    val tint = if (isTemplate) templateColor else null
    val filter = remember(tint) { tint?.let { ColorFilter.tint(it, BlendMode.SrcIn) } }
    Box(
        modifier
            .onSizeChanged { drawn = it }
            .drawBehind { bitmap?.let { drawFitted(it, filter) } },
    )
}

/**
 * [image] aspect-fit and centred in the bounds, nearest-neighbour, its frame snapped to whole
 * pixels, so a letterboxed sprite never lands on a fraction of a pixel. Drawn at anything but a
 * whole multiple of its size, the art is first pre-scaled in integer arithmetic
 * ([StardewArtScaler]) and drawn 1:1, so every machine draws the same pixels (ASV-452).
 */
internal fun DrawScope.drawFitted(image: ImageBitmap, colorFilter: ColorFilter? = null) {
    if (image.width <= 0 || image.height <= 0 || size.width <= 0f || size.height <= 0f) return
    val scale = minOf(size.width / image.width, size.height / image.height)
    val width = (image.width * scale).roundToInt()
    val height = (image.height * scale).roundToInt()
    if (width <= 0 || height <= 0) return
    val drawn = if (StardewArtScaler.needsPrescale(image.width, image.height, width, height)) {
        StardewArtScaler.prescaled(image, width, height) ?: image
    } else {
        image
    }
    drawImage(
        image = drawn,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(drawn.width, drawn.height),
        dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
        dstSize = IntSize(width, height),
        filterQuality = StardewArtTokens.HubIcon.filterQuality,
        colorFilter = prescaledDrawFilter(colorFilter, prescaled = drawn !== image),
    )
}

/**
 * The colour filter of a [drawFitted] draw: the caller's own [caller] when it has one; else, for a [prescaled] sprite
 * (drawn 1:1 after [StardewArtScaler]), [IDENTITY_FILTER]; else none.
 */
internal fun prescaledDrawFilter(caller: ColorFilter?, prescaled: Boolean): ColorFilter? =
    caller ?: if (prescaled) IDENTITY_FILTER else null

/**
 * A no-op colour filter for the pre-scaled 1:1 draw (ASV-452).
 *
 * What it does: a colour filter takes the draw off Skia's sprite blitter (the path for an unscaled, unfiltered bitmap)
 * and onto the blend pipeline a scaled sprite's draw takes. Without it, the sprite blitter's blend moved
 * half-transparent edges by ±1 from the scaled draw's; under a sheet's scrim, Linux's own ±1 then made ±2, past
 * Roborazzi's per-pixel margin (PR #241's first CI run).
 *
 * What it costs: on a device the draw leaves the sprite blitter (and the GPU's draw-texture fast path) for the general
 * pipeline. Unmeasured; a frame-time trace is deferred to the S9 performance pass (ASV-546).
 *
 * Not only the tie pixels change with it: 20 of ASV-452's 45 re-recorded goldens also moved by ±1 at half-transparent
 * edges that are not ties (#241). The goldens are recorded with it, so dropping it moves them again.
 */
private val IDENTITY_FILTER = ColorFilter.colorMatrix(ColorMatrix())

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
