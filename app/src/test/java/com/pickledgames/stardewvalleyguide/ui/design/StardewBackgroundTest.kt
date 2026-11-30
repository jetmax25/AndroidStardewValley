package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-128: the Stardew backdrop is never a TalkBack stop, and its blur is the documented maths.
 * ASV-108: a resize keeps the last blur on screen, blurs once when it settles, shares identical
 * requests, and the cache empties when the system trims memory.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewBackgroundTest {

    @get:Rule
    val compose = createComposeRule()

    private val artIdle = object : IdlingResource {
        override val isIdleNow: Boolean get() = StardewArtCache.isIdle
    }

    private val app: Application get() = org.robolectric.RuntimeEnvironment.getApplication()

    @Before
    fun resetBlur() {
        StardewBackdropBlur.computeGate = null
        StardewBackdropBlur.clear()
    }

    @After
    fun releaseGate() {
        StardewBackdropBlur.computeGate = null
    }

    private fun nodeCount(): Int =
        compose.onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun backdrop_addsNoTalkBackNode() {
        compose.registerIdlingResource(artIdle)
        val withBackdrop = mutableStateOf(false)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                if (withBackdrop.value) {
                    StardewBackground(Modifier.size(200.dp, 300.dp)) { Text("Today") }
                } else {
                    Box(Modifier.size(200.dp, 300.dp)) { Text("Today") }
                }
            }
        }
        compose.waitForIdle()
        val plain = nodeCount()
        withBackdrop.value = true
        compose.waitForIdle()
        assertEquals(plain, nodeCount())
    }

    @Test
    fun modifier_addsNoTalkBackNode() {
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = true, language = "en") {
                Box(Modifier.size(200.dp, 300.dp).stardewBackground())
            }
        }
        compose.waitForIdle()
        // The root alone: the backdrop draws, and says nothing.
        assertEquals(1, nodeCount())
    }

    @Test
    fun blur_keepsAFlatImageFlat_andSoftensAnEdge() {
        val flat = IntArray(16 * 16) { 0xFF336699.toInt() }
        assertArrayEquals(flat, StardewBackdropBlur.blur(flat, 16, 16, 3f))

        val edge = IntArray(32) { if (it < 16) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val blurred = StardewBackdropBlur.blur(edge, 32, 1, 3f)
        val middle = blurred[15] and 0xFF
        assertNotEquals(0, middle)
        assertNotEquals(255, middle)
    }

    @Test
    fun boxRadii_sumToTheGaussiansVariance() {
        for (sigma in listOf(7.5f, 19f, 30f)) {
            val variance = StardewBackdropBlur.boxRadii(sigma).sumOf { r -> ((2 * r + 1) * (2 * r + 1) - 1) / 12.0 }
            assertEquals(sigma * sigma.toDouble(), variance, sigma * sigma * 0.1)
        }
    }

    @Test
    fun composite_isNinetyPercentBlurOverTheArt_andFollowsTheAppearance() {
        val grey = IntArray(4) { 0xFF808080.toInt() }
        val light = StardewBackdropBlur.composite(grey, 2, 2, 1f, dark = false)[0]
        val dark = StardewBackdropBlur.composite(grey, 2, 2, 1f, dark = true)[0]
        // Light: 0.9 × (0.3 × 255 + 0.7 × 128) + 0.1 × 128 = 162.2; dark: 0.9 × (0.73 × 28.05 + 0.27 × 128) + 0.1 × 128 = 62.3.
        assertEquals(162, light and 0xFF)
        assertEquals(62, dark and 0xFF)
    }

    private fun rootPixels(): IntArray {
        val image = compose.onRoot().captureToImage()
        val pixels = IntArray(image.width * image.height)
        image.readPixels(pixels)
        return pixels
    }

    /** The share of [pixels] that are exactly [colour]: 1 when only `surfaceScreen` draws. */
    private fun shareOf(pixels: IntArray, colour: Int): Double = pixels.count { it == colour } / pixels.size.toDouble()

    /** Advances the test clock until [condition] holds or about five seconds of real time pass. */
    private fun advanceUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < end) {
            compose.mainClock.advanceTimeBy(16)
            Thread.sleep(5)
        }
        assertTrue("timed out", condition())
    }

    @Test
    fun resize_keepsThePreviousBlurUntilTheNewOneIsReady_thenSwaps() {
        compose.registerIdlingResource(artIdle)
        val width = mutableStateOf(200.dp)
        var screen = 0
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                screen = StardewTheme.colors.surfaceScreen.toArgb()
                Box(Modifier.size(width.value, 300.dp).stardewBackground())
            }
        }
        compose.waitForIdle()
        val before = rootPixels()
        assertTrue("the first blur draws", shareOf(before, screen) < 0.5)
        assertEquals(1, StardewBackdropBlur.computations.get())

        // Hold the next blur, then resize: the previous blur must stay on screen meanwhile.
        val gate = CompletableDeferred<Unit>()
        StardewBackdropBlur.computeGate = { gate.await() }
        compose.unregisterIdlingResource(artIdle)
        width.value = 260.dp
        Snapshot.sendApplyNotifications()
        advanceUntil { StardewBackdropBlur.computations.get() == 2 }
        compose.mainClock.advanceTimeBy(100)
        val pending = rootPixels()
        assertTrue("the previous blur stays while the new one is made", shareOf(pending, screen) < 0.5)

        gate.complete(Unit)
        compose.registerIdlingResource(artIdle)
        compose.waitForIdle()
        val after = rootPixels()
        assertTrue("the new blur draws", shareOf(after, screen) < 0.5)
        assertEquals(pending.size, after.size)
        assertTrue("the new blur replaced the previous one", !pending.contentEquals(after))
    }

    @Test
    fun rapidResizes_startAtMostTwoBlurs() {
        compose.registerIdlingResource(artIdle)
        val width = mutableStateOf(200.dp)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Box(Modifier.size(width.value, 300.dp).stardewBackground())
            }
        }
        compose.waitForIdle()
        StardewBackdropBlur.computations.set(0)
        compose.mainClock.autoAdvance = false
        repeat(20) { step ->
            width.value = (205 + 5 * step).dp
            Snapshot.sendApplyNotifications()
            compose.mainClock.advanceTimeBy(32)
        }
        // The test clock drives the settle delay; waitForIdle does not advance it for the art's idling check.
        compose.mainClock.advanceTimeBy(StardewBackdropBlur.RESIZE_SETTLE_MS + 50)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        val started = StardewBackdropBlur.computations.get()
        assertTrue("20 resizes started $started blurs", started in 1..2)
    }

    private fun smallArt(): ImageBitmap =
        Bitmap.createBitmap(IntArray(64) { 0xFF336699.toInt() }, 8, 8, Bitmap.Config.ARGB_8888).asImageBitmap()

    @Test
    fun identicalConcurrentRequests_computeOnce() {
        val art = smallArt()
        val gate = CompletableDeferred<Unit>()
        StardewBackdropBlur.computeGate = { gate.await() }
        runBlocking {
            val first = async(Dispatchers.Default) { StardewBackdropBlur.make(art, 1, 2f, dark = false) }
            while (StardewBackdropBlur.computations.get() == 0) Thread.sleep(1)
            val second = async(Dispatchers.Default) { StardewBackdropBlur.make(art, 1, 2f, dark = false) }
            Thread.sleep(50)
            gate.complete(Unit)
            val a = first.await()
            val b = second.await()
            assertNotNull(a)
            assertSame(a, b)
        }
        assertEquals(1, StardewBackdropBlur.computations.get())
    }

    @Test
    fun trimMemory_emptiesTheCache() {
        val art = smallArt()
        runBlocking { StardewBackdropBlur.make(art, 1, 2f, dark = true) }
        assertNotNull(StardewBackdropBlur.cached(1, 2f, dark = true))
        StardewBackdropBlur.watchMemory(app)
        app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        assertNull(StardewBackdropBlur.cached(1, 2f, dark = true))
    }

    @Test
    fun prewarm_cachesTheBlurForTheWindow() {
        val window = IntSize(1080, 2400)
        runBlocking { StardewBackdropBlur.prewarm(app, window, dark = true).join() }
        val id = SpriteResolver.find(app, StardewArtTokens.Backdrop.IMAGE)!!
        val art = StardewArtCache.cached(id)!!
        val sigma = StardewBackdropBlur.sigmaInArt(IntSize(art.width, art.height), window, app.resources.displayMetrics.density, dark = true)
        assertNotNull(StardewBackdropBlur.cached(id, sigma, dark = true))
        assertEquals(1, StardewBackdropBlur.computations.get())
    }

    @Test
    fun blur_stopsWhenItsJobIsCancelled() {
        val job = Job().apply { cancel() }
        assertThrows(CancellationException::class.java) {
            StardewBackdropBlur.blur(IntArray(16 * 16), 16, 16, 3f, job)
        }
    }
}
