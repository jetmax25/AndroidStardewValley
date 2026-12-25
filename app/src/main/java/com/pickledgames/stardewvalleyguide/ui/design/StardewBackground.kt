package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.runtime.compositionLocalOf
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * The themed Stardew backdrop behind [content]: `surfaceScreen`, then `splash_bg` aspect-fill, then
 * the blur at [StardewArtTokens.Backdrop.BLUR_ALPHA], following the appearance, and nothing over the
 * blur. Hidden from TalkBack: it adds no semantics node. iOS: `StardewBackground` /
 * `.stardewBackground()` (`StardewTheme+SwiftUI.swift`), which hosts `makeBackdropView`.
 *
 * Where to apply it: on the element that fills the whole screen, before any insets padding, so it
 * also draws under the status and navigation bars as iOS's `.ignoresSafeArea()` backdrop does.
 * Never after `verticalScroll` (or on a scrolling child): it would stretch over the whole scroll
 * content and its blur would shrink to almost nothing. A resize (the keyboard, a pane divider) keeps
 * the last blurred image on screen until the blur for the settled size is ready.
 */
@Composable
fun StardewBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.stardewBackground(), content = content)
}

/**
 * Draws the Stardew backdrop behind this element ([StardewBackground]); adds no semantics. Apply it
 * to the full-screen root before insets padding and never after `verticalScroll` (see
 * [StardewBackground]).
 */
fun Modifier.stardewBackground(): Modifier = composed {
    val raise = LocalBackdropRaise.current
    val dark = StardewTheme.isDark
    val screen = StardewTheme.colors.surfaceScreen
    val density = LocalDensity.current.density
    var drawn by remember { mutableStateOf<IntSize?>(null) }
    val art = drawn?.let { rememberBackdropArt(IntSize(it.width, it.height + raise), density, dark) }
    this
        .onSizeChanged { drawn = it }
        // Drawn as for an element [raise] px taller that ends where this one does, and cut to this one.
        .drawBehind { clipRect { inset(left = 0f, top = -raise.toFloat(), right = 0f, bottom = 0f) { drawBackdrop(screen, art) } } }
}

/**
 * How far above a page its backdrop starts, in px: a page under a row that shows the backdrop of their shared place (the
 * detail column's "Close") continues that picture instead of starting it again (ASV-673).
 */
internal val LocalBackdropRaise = compositionLocalOf { 0 }

/**
 * How Android draws iOS's `UIBlurEffect(style: .regular)`, which iOS does not publish: the values the
 * system effect is known to use, the light style in the light appearance and the dark style in the
 * dark one. The blur is a three-pass box blur (a Gaussian to within a few percent) done once in the
 * art's own pixels, off the main thread, on every API level (ASV-128 decisions).
 */
internal object StardewBackdropBlur {
    /** The blur's standard deviation, in dp on screen. */
    fun radiusDp(dark: Boolean): Float = if (dark) 20f else 30f

    /** The saturation the system blur applies to what it blurs. */
    const val SATURATION: Float = 1.8f

    /** The grey (0 black … 1 white) the system blur lays over the blurred art. */
    fun tintGrey(dark: Boolean): Float = if (dark) 0.11f else 1f

    /** The opacity of [tintGrey] over the blurred art. */
    fun tintAlpha(dark: Boolean): Float = if (dark) 0.73f else 0.30f

    /**
     * `splash_bg` (ARGB [pixels], [width] × [height]) as the screen shows it: the art at
     * `1 − alpha`, under the blurred, saturated and tinted art at [StardewArtTokens.Backdrop.BLUR_ALPHA].
     * [sigma] is the blur in the art's own pixels. Integer and float maths only: the same pixels on
     * every machine. A cancelled [job] stops it between lines (a `CancellationException`).
     */
    fun composite(pixels: IntArray, width: Int, height: Int, sigma: Float, dark: Boolean, job: Job? = null): IntArray {
        val blurred = blur(pixels, width, height, sigma, job)
        job?.ensureActive()
        val grey = tintGrey(dark) * 255f
        val ta = tintAlpha(dark)
        val alpha = StardewArtTokens.Backdrop.BLUR_ALPHA
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            val b = blurred[i]
            var r = ((b shr 16) and 0xFF).toFloat()
            var g = ((b shr 8) and 0xFF).toFloat()
            var bl = (b and 0xFF).toFloat()
            // Saturation about Rec. 709 luminance, as Core Image's colour matrix.
            val luma = 0.2126f * r + 0.7152f * g + 0.0722f * bl
            r = luma + (r - luma) * SATURATION
            g = luma + (g - luma) * SATURATION
            bl = luma + (bl - luma) * SATURATION
            r = ta * grey + (1 - ta) * r.coerceIn(0f, 255f)
            g = ta * grey + (1 - ta) * g.coerceIn(0f, 255f)
            bl = ta * grey + (1 - ta) * bl.coerceIn(0f, 255f)
            val s = pixels[i]
            val sr = ((s shr 16) and 0xFF).toFloat()
            val sg = ((s shr 8) and 0xFF).toFloat()
            val sb = (s and 0xFF).toFloat()
            out[i] = (0xFF shl 24) or
                (channel(alpha * r + (1 - alpha) * sr) shl 16) or
                (channel(alpha * g + (1 - alpha) * sg) shl 8) or
                channel(alpha * bl + (1 - alpha) * sb)
        }
        return out
    }

    private fun channel(value: Float): Int = value.roundToInt().coerceIn(0, 255)

    /** Three box blurs approximating a Gaussian of [sigma] pixels, edges clamped; stops when [job] is cancelled. */
    fun blur(pixels: IntArray, width: Int, height: Int, sigma: Float, job: Job? = null): IntArray {
        if (sigma <= 0f || width <= 0 || height <= 0) return pixels.copyOf()
        var current = pixels.copyOf()
        var scratch = IntArray(pixels.size)
        for (radius in boxRadii(sigma)) {
            boxPass(current, scratch, width, height, radius, horizontal = true, job)
            boxPass(scratch, current, width, height, radius, horizontal = false, job)
        }
        return current
    }

    /** The three box radii whose sum of variances is sigma² (Kovesi's "fast almost-Gaussian"). */
    internal fun boxRadii(sigma: Float, passes: Int = 3): IntArray {
        val ideal = sqrt(12f * sigma * sigma / passes + 1f)
        var lower = floor(ideal).toInt()
        if (lower % 2 == 0) lower--
        val upper = lower + 2
        val m = ((12f * sigma * sigma - passes * lower * lower - 4f * passes * lower - 3f * passes) / (-4f * lower - 4f)).roundToInt()
        return IntArray(passes) { i -> ((if (i < m) lower else upper) - 1) / 2 }
    }

    private fun boxPass(source: IntArray, target: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean, job: Job?) {
        val lines = if (horizontal) height else width
        val length = if (horizontal) width else height
        val window = 2 * radius + 1
        for (line in 0 until lines) {
            job?.ensureActive()
            fun index(at: Int): Int {
                val clamped = at.coerceIn(0, length - 1)
                return if (horizontal) line * width + clamped else clamped * width + line
            }
            var r = 0
            var g = 0
            var b = 0
            for (k in -radius..radius) {
                val p = source[index(k)]
                r += (p shr 16) and 0xFF
                g += (p shr 8) and 0xFF
                b += p and 0xFF
            }
            for (at in 0 until length) {
                target[index(at)] = (0xFF shl 24) or
                    (((r + window / 2) / window) shl 16) or
                    (((g + window / 2) / window) shl 8) or
                    ((b + window / 2) / window)
                val out = source[index(at - radius)]
                val inn = source[index(at + radius + 1)]
                r += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                g += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                b += (inn and 0xFF) - (out and 0xFF)
            }
        }
    }

    /** The aspect-fill scale of an [image] into [bounds]. */
    fun fillScale(image: IntSize, bounds: IntSize): Float =
        max(bounds.width.toFloat() / image.width, bounds.height.toFloat() / image.height)

    /** The blur in the art's pixels for a backdrop [bounds] pixels big: half-pixel steps, so a resize by a pixel reuses the cache. */
    fun sigmaInArt(image: IntSize, bounds: IntSize, density: Float, dark: Boolean): Float {
        val scale = fillScale(image, bounds)
        if (scale <= 0f) return 0f
        return (radiusDp(dark) * density / scale * 2f).roundToInt() / 2f
    }

    private data class Key(val id: Int, val sigma: Float, val dark: Boolean)

    /** The composited backdrop for each blur and appearance asked for lately (rotation, a theme change). */
    private val cache = LruCache<Key, ImageBitmap>(4)

    /** One composite being made, and how many callers wait for it; it is cancelled when the last one leaves. */
    private class InFlight(val result: Deferred<ImageBitmap?>) {
        var waiters = 0
    }

    private val inFlight = HashMap<Key, InFlight>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** How many composites have been started since the last [clear]. Tests read it. */
    internal val computations = AtomicInteger(0)

    /** Runs at the start of each composite, on its thread. Tests hold a composite here; null in the app. */
    @Volatile
    internal var computeGate: (suspend () -> Unit)? = null

    @Volatile
    private var watched: Context? = null

    /** How long a size must hold before a new blur starts, so an animated resize blurs once, at its end. */
    const val RESIZE_SETTLE_MS: Long = 150

    fun cached(id: Int, sigma: Float, dark: Boolean): ImageBitmap? = cache.get(Key(id, sigma, dark))

    /** Drops every cached composite and resets [computations]. Work in flight still finishes. */
    fun clear() {
        cache.evictAll()
        computations.set(0)
    }

    /**
     * Empties the cache whenever the system asks the app to trim memory, or memory is low. Registered
     * once per application, from here rather than from the app class, so the cache owns its lifetime.
     */
    fun watchMemory(context: Context) {
        val app = context.applicationContext
        if (watched === app) return
        synchronized(this) {
            if (watched === app) return
            app.registerComponentCallbacks(
                object : ComponentCallbacks2 {
                    override fun onTrimMemory(level: Int) = cache.evictAll()

                    override fun onConfigurationChanged(newConfig: Configuration) = Unit

                    @Deprecated("Deprecated in Java")
                    override fun onLowMemory() = cache.evictAll()
                },
            )
            watched = app
        }
    }

    /**
     * The composited backdrop, made on a background thread from the art [StardewArtCache] decoded.
     * Callers asking for the same blur and appearance at once share one composite; it stops (the blur
     * checks between lines) once every caller has been cancelled.
     */
    suspend fun make(art: ImageBitmap, id: Int, sigma: Float, dark: Boolean): ImageBitmap? {
        val key = Key(id, sigma, dark)
        cache.get(key)?.let { return it }
        val entry = synchronized(inFlight) {
            cache.get(key)?.let { return it }
            inFlight.getOrPut(key) { InFlight(scope.async { compute(art, key) }) }.also { it.waiters++ }
        }
        try {
            return entry.result.await()
        } finally {
            synchronized(inFlight) {
                entry.waiters--
                if (entry.waiters == 0) {
                    if (inFlight[key] === entry) inFlight.remove(key)
                    if (!entry.result.isCompleted) entry.result.cancel()
                }
            }
        }
    }

    private suspend fun compute(art: ImageBitmap, key: Key): ImageBitmap? {
        computations.incrementAndGet()
        computeGate?.invoke()
        val job = coroutineContext[Job]
        return try {
            val source = art.asAndroidBitmap()
            val width = source.width
            val height = source.height
            val pixels = IntArray(width * height)
            source.getPixels(pixels, 0, width, 0, 0, width, height)
            val out = composite(pixels, width, height, key.sigma, key.dark, job)
            Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
        } catch (error: OutOfMemoryError) {
            null
        }?.also { cache.put(key, it) }
    }

    /**
     * Starts the backdrop for a window [sizePx] pixels big in the [dark] or light appearance now, so
     * the first screen that draws it finds it cached. For the Compose shell's activity (ASV-131/134), from the
     * window metrics, as `SpriteResolver.warmUp` is called. Returns at once; the job is for tests.
     */
    fun prewarm(context: Context, sizePx: IntSize, dark: Boolean): Job {
        val app = context.applicationContext
        watchMemory(app)
        return scope.launch {
            if (sizePx.width <= 0 || sizePx.height <= 0) return@launch
            val id = SpriteResolver.find(app, StardewArtTokens.Backdrop.IMAGE) ?: return@launch
            val art = StardewArtCache.load(app, id) ?: return@launch
            val sigma = sigmaInArt(IntSize(art.width, art.height), sizePx, app.resources.displayMetrics.density, dark)
            make(art, id, sigma, dark)
        }
    }
}

/** A finished backdrop on screen, and the appearance it was made for. */
private class ShownBackdrop(val image: ImageBitmap, val dark: Boolean)

/**
 * The finished backdrop for a backdrop [bounds] pixels big, or null while the art decodes (or when
 * there is none): `surfaceScreen` alone draws until then, as on iOS before the image is set. After a
 * resize or an appearance change the last finished backdrop stays on screen until the new one is
 * ready; a resize first waits [StardewBackdropBlur.RESIZE_SETTLE_MS] for the size to settle, and a
 * superseded blur is cancelled.
 */
@Composable
private fun rememberBackdropArt(bounds: IntSize, density: Float, dark: Boolean): ImageBitmap? {
    val context = LocalContext.current
    val id = remember { SpriteResolver.find(context, StardewArtTokens.Backdrop.IMAGE) } ?: return null
    val source = rememberStardewBitmap(StardewArtTokens.Backdrop.IMAGE) ?: return null
    if (bounds.width <= 0 || bounds.height <= 0) return null
    val sigma = StardewBackdropBlur.sigmaInArt(IntSize(source.width, source.height), bounds, density, dark)
    val shown = remember(id) { mutableStateOf<ShownBackdrop?>(null) }
    val ready = StardewBackdropBlur.cached(id, sigma, dark)
    LaunchedEffect(id, sigma, dark, source) {
        StardewBackdropBlur.watchMemory(context)
        StardewBackdropBlur.cached(id, sigma, dark)?.let {
            shown.value = ShownBackdrop(it, dark)
            return@LaunchedEffect
        }
        StardewArtCache.tracked {
            val previous = shown.value
            // A new blur while one is on screen in this appearance is a resize: let it settle first.
            if (previous != null && previous.dark == dark) delay(StardewBackdropBlur.RESIZE_SETTLE_MS)
            StardewBackdropBlur.make(source, id, sigma, dark)?.let { shown.value = ShownBackdrop(it, dark) }
        }
    }
    return ready ?: shown.value?.image
}

/** `surfaceScreen`, then [art] aspect-fill and centred (UIKit `scaleAspectFill`), clipped to the bounds. */
private fun DrawScope.drawBackdrop(screen: Color, art: ImageBitmap?) {
    drawRect(screen)
    if (art == null || art.width <= 0 || art.height <= 0 || size.width <= 0f || size.height <= 0f) return
    val scale = max(size.width / art.width, size.height / art.height)
    val width = ceil(art.width * scale).toInt()
    val height = ceil(art.height * scale).toInt()
    clipRect {
        drawImage(
            image = art,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(art.width, art.height),
            dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
            dstSize = IntSize(width, height),
            filterQuality = FilterQuality.Low,
        )
    }
}
