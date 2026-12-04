package com.pickledgames.stardewvalleyguide.ui.design

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.nio.IntBuffer

/**
 * Nearest-neighbour scaling done in integer arithmetic, so pixel art draws the same pixels on every
 * machine (ASV-452, LANES rule 4).
 *
 * Skia's `FilterQuality.None` samples each destination pixel at its centre,
 * `src = floor((dst + 0.5) × srcLength / dstLength)`, in floating point. Where that position lands exactly on a
 * source pixel's edge (a tie: 48 px art in 138 px, 48 px art at 36 px), the Mac and Linux round it to
 * different sides, so the goldens differed by about 100 px. [sourceIndices] computes the same centre
 * sample exactly in integer arithmetic and settles a tie one fixed way, on the lower pixel (the one
 * whose right edge the centre lies on), which is what Skia picked at every tie on the Mac, where the goldens
 * are recorded (ASV-452 measured 2 → 3, 48 → 36, 48 → 138 and others: every non-tie pixel and every
 * tie agreed). [drawFitted] draws the art this pre-scaled at 1:1, which every machine copies pixel
 * for pixel.
 *
 * A whole-multiple enlargement (1×, 2×, 3×, …) never ties (`(dst + 0.5) / k` is never a whole number),
 * so it keeps Skia's own scaling: [needsPrescale] is false.
 */
object StardewArtScaler {

    /** Whether drawing [source] at [width] × [height] could tie: anything but the same whole multiple on both axes. */
    fun needsPrescale(sourceWidth: Int, sourceHeight: Int, width: Int, height: Int): Boolean {
        if (sourceWidth <= 0 || sourceHeight <= 0 || width <= 0 || height <= 0) return false
        if (width % sourceWidth != 0 || height % sourceHeight != 0) return true
        return width / sourceWidth != height / sourceHeight
    }

    /**
     * For each of [destinationLength] pixels, the source pixel (of [sourceLength]) whose area holds
     * its centre, `(d + ½) × sourceLength / destinationLength`; a centre exactly on an edge (a tie)
     * takes the pixel on its left (or above). In integers: `((2d + 1) × sourceLength − 1) / (2 × destinationLength)`,
     * in `Long` so no size overflows. Off a tie the − 1 changes nothing, as the quotient is not whole.
     */
    fun sourceIndices(sourceLength: Int, destinationLength: Int): IntArray {
        require(sourceLength > 0 && destinationLength > 0) { "lengths must be positive: $sourceLength, $destinationLength" }
        val numerator = sourceLength.toLong()
        val denominator = 2L * destinationLength
        return IntArray(destinationLength) { d -> (((2L * d + 1) * numerator - 1) / denominator).toInt() }
    }

    /**
     * [source] (row-major, [sourceWidth] × [sourceHeight], one word per pixel, copied as is) scaled
     * to [width] × [height] nearest-neighbour by [sourceIndices] on each axis.
     */
    fun scale(source: IntArray, sourceWidth: Int, sourceHeight: Int, width: Int, height: Int): IntArray {
        require(source.size == sourceWidth * sourceHeight) { "source holds ${source.size} pixels, not $sourceWidth × $sourceHeight" }
        val columns = sourceIndices(sourceWidth, width)
        val rows = sourceIndices(sourceHeight, height)
        val out = IntArray(width * height)
        for (y in 0 until height) {
            val from = rows[y] * sourceWidth
            val to = y * width
            for (x in 0 until width) out[to + x] = source[from + columns[x]]
        }
        return out
    }

    /**
     * [image] scaled to [width] × [height] by [scale]. The words are copied raw
     * ([Bitmap.copyPixelsToBuffer]): no per-pixel conversion, and cheaper than `getPixels`/`setPixels`.
     */
    fun scale(image: Bitmap, width: Int, height: Int): Bitmap {
        val source = if (image.config == Bitmap.Config.ARGB_8888) image else image.copy(Bitmap.Config.ARGB_8888, false)
        val pixels = IntArray(source.width * source.height)
        source.copyPixelsToBuffer(IntBuffer.wrap(pixels))
        val scaled = scale(pixels, source.width, source.height, width, height)
        val colorSpace = source.colorSpace
        val out = if (colorSpace != null) {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888, source.hasAlpha(), colorSpace)
        } else {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }
        out.isPremultiplied = source.isPremultiplied
        out.copyPixelsFromBuffer(IntBuffer.wrap(scaled))
        return out
    }

    /** One cached pre-scale: the decoded art (by identity) at one drawn size. */
    private data class Key(val image: ImageBitmap, val width: Int, val height: Int)

    /** Bounded by bytes, as [StardewArtCache]: a sixteenth of the heap. */
    private val maximumBytes: Int = (Runtime.getRuntime().maxMemory() / 16).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    /**
     * An entry is weighed with the source art its key holds, as the key keeps that art alive after
     * [StardewArtCache] has let it go.
     */
    private val cache = object : LruCache<Key, ImageBitmap>(maximumBytes) {
        override fun sizeOf(key: Key, value: ImageBitmap): Int =
            value.asAndroidBitmap().allocationByteCount + key.image.asAndroidBitmap().allocationByteCount
    }

    /** [image] at [width] × [height], pre-scaled once per art and size and shared; null when the scale fails. */
    fun prescaled(image: ImageBitmap, width: Int, height: Int): ImageBitmap? {
        val key = Key(image, width, height)
        cache.get(key)?.let { return it }
        val scaled = try {
            scale(image.asAndroidBitmap(), width, height).asImageBitmap()
        } catch (error: OutOfMemoryError) {
            return null
        } catch (error: Exception) {
            return null
        }
        cache.put(key, scaled)
        return scaled
    }

    /** Drops every pre-scaled bitmap (with [StardewArtCache.clear]). */
    fun clear() = cache.evictAll()
}
