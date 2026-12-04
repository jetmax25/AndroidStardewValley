package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.nio.IntBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-452: [StardewArtScaler] picks each destination pixel's source by integer arithmetic, so the result is the
 * same on every machine. The grids below are worked by hand from `((2d + 1) × source − 1) / (2 × destination)`: the
 * source pixel holding the destination pixel's centre, a centre on an edge (a tie) taking the lower pixel.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewArtScalerTest {

    @Test
    fun sourceIndices_takeTheLowerPixelAtATie() {
        // 2 → 3: centres at 1/3, 1.0 (a tie, between pixels 0 and 1: pixel 0) and 5/3.
        assertArrayEquals(intArrayOf(0, 0, 1), StardewArtScaler.sourceIndices(2, 3))
        // 4 → 3 (48 px art at 36 px, shrunk): centres at 2/3, 2.0 (a tie: pixel 1) and 10/3.
        assertArrayEquals(intArrayOf(0, 1, 3), StardewArtScaler.sourceIndices(4, 3))
        // 3 → 2: centres at 0.75 and 2.25.
        assertArrayEquals(intArrayOf(0, 2), StardewArtScaler.sourceIndices(3, 2))
        // 48 → 138 (the detail header): pixel 11's centre is 11.5 × 48 / 138 = 4.0 exactly (a tie: pixel 3); pixel
        // 12's is 4.34…; pixel 23's is 23.5 × 48 / 138 = 8.17…; pixel 66's is 23.13….
        val header = StardewArtScaler.sourceIndices(48, 138)
        assertEquals(3, header[11])
        assertEquals(4, header[12])
        assertEquals(8, header[23])
        assertEquals(23, header[66])
        assertEquals(47, header[137])
    }

    @Test
    fun scale_aFixedBitmap_matchesTheHandComputedGrid() {
        // 2 wide × 4 tall, each pixel 10 × row + column.
        val source = intArrayOf(
            0, 1,
            10, 11,
            20, 21,
            30, 31,
        )
        // To 3 × 3: columns [0, 0, 1] (2 → 3), rows [0, 1, 3] (4 → 3).
        val expected = intArrayOf(
            0, 0, 1,
            10, 10, 11,
            30, 30, 31,
        )
        assertArrayEquals(expected, StardewArtScaler.scale(source, 2, 4, 3, 3))
    }

    @Test
    fun needsPrescale_onlyWholeMultiplesOnBothAxesSkipIt() {
        assertFalse("1:1", StardewArtScaler.needsPrescale(48, 48, 48, 48))
        assertFalse("2x", StardewArtScaler.needsPrescale(48, 48, 96, 96))
        assertFalse("3x, not square", StardewArtScaler.needsPrescale(16, 32, 48, 96))
        assertTrue("48 in 138", StardewArtScaler.needsPrescale(48, 48, 138, 138))
        assertTrue("48 at 36", StardewArtScaler.needsPrescale(48, 48, 36, 36))
        assertTrue("half size", StardewArtScaler.needsPrescale(48, 48, 24, 24))
        assertTrue("a different multiple per axis", StardewArtScaler.needsPrescale(16, 16, 32, 48))
    }

    @Test
    fun scale_aBitmap_copiesItsWordsUntouched() {
        // Half-transparent pixels too: each destination word is a source word, unchanged.
        val words = intArrayOf(0x7F102030, 0xFF00FF00.toInt(), 0x00000000, 0x40010203)
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bitmap.copyPixelsFromBuffer(IntBuffer.wrap(words))
        val scaled = StardewArtScaler.scale(bitmap, 3, 3)
        val out = IntArray(9)
        scaled.copyPixelsToBuffer(IntBuffer.wrap(out))
        // Columns and rows both [0, 0, 1] (2 → 3).
        val (a, b, c, d) = words.toList()
        assertArrayEquals(intArrayOf(a, a, b, a, a, b, c, c, d), out)
    }

    @Test
    fun theArtCachesClear_dropsThePrescales() {
        val art = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImageBitmap()
        val first = StardewArtScaler.prescaled(art, 3, 3)
        StardewArtCache.clear()
        assertNotSame("cleared, so scaled again", first, StardewArtScaler.prescaled(art, 3, 3))
    }

    @Test
    fun prescaled_isSharedPerArtAndSize() {
        val art = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImageBitmap()
        val first = StardewArtScaler.prescaled(art, 3, 3)
        assertSame(first, StardewArtScaler.prescaled(art, 3, 3))
        assertEquals(3, first!!.width)
    }
}
