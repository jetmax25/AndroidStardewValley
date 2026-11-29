package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ASV-128: the Stardew backdrop is never a TalkBack stop, and its blur is the documented maths. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewBackgroundTest {

    @get:Rule
    val compose = createComposeRule()

    private val artIdle = object : IdlingResource {
        override val isIdleNow: Boolean get() = StardewArtCache.isIdle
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
}
