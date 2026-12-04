package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-351 review: the bar's Report word is `callout` (16) capped at [StardewTypography.BAR_BUTTON_MAXIMUM] (22), as
 * iOS caps a bar button's title, so a large font scale cannot make it outgrow the bar title. The button's width follows
 * its word: it grows from the default scale up to the cap (16 × 1.375 = 22), then stays put at 2× and 3×, as wide as
 * "Report" measured at 22 dp. ASV-449: a pressed button draws its word at [StardewReportButtonMetric.PRESSED_ALPHA].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewReportButtonTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theWord_isCappedAt22_atLargeFontScales() {
        var fontScale by mutableFloatStateOf(1f)
        var capWidth = 0f
        compose.setContent {
            val density = LocalDensity.current
            // A hand-built `Density` whose font scale multiplies every sp by the same factor (not Android 14's non-linear
            // curve), so 16 sp at a scale of 22 / 16 draws exactly 22 dp, where the cap starts.
            val scaled = Density(density.density, fontScale)
            CompositionLocalProvider(LocalDensity provides scaled) {
                StardewTheme(darkTheme = false, language = "en") {
                    // The width at the cap: "Report" in the button's own face at 22 dp (22 sp at a font scale of 1), plus
                    // the button's padding each side, never under its 44 dp hit target.
                    val measurer = rememberTextMeasurer()
                    val style = StardewTheme.textStyle(StardewTextStyle.Callout).copy(fontSize = 22.sp)
                    val atOne = Density(density.density, 1f)
                    val text = measurer.measure(StardewReportButtonMetric.TITLE, style, density = atOne).size.width
                    capWidth = with(atOne) { maxOf(text + 2 * StardewSpace.s.toPx(), StardewNamedSize.Button.minimumHeight.toPx()) }
                    StardewReportButton(onClick = {})
                }
            }
        }
        fun width(scale: Float): Float {
            compose.runOnIdle { fontScale = scale }
            compose.waitForIdle()
            val bounds = compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).fetchSemanticsNode().boundsInRoot
            return bounds.width
        }
        val atDefault = width(1f)
        val atCap = width(StardewTypography.BAR_BUTTON_MAXIMUM / CALLOUT_SIZE)
        assertTrue("the word grows up to the cap: $atDefault < $atCap", atDefault < atCap)
        val atDouble = width(2f)
        // Within a pixel of the cap's own scale (text layout rounds 16 sp x 1.375 and 22 dp apart by one); a cap of 24
        // draws 8 px wider here (checked by hand).
        assertEquals("2x draws at the cap", atCap, atDouble, 1.5f)
        assertEquals("3x draws as 2x", atDouble, width(3f), 0.5f)
        // ASV-449: not only equal to each other, but 22 dp of text: a cap of 24, or none, fails here.
        assertEquals("2x draws \"Report\" at 22 dp", capWidth, atDouble, 1f)
    }

    @Test
    fun aPressedButton_drawsItsWordAtThePressedAlpha() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                // On black, the word's tint (white) at an alpha a reads back as a grey of a × 255.
                Box(Modifier.background(Color.Black)) { StardewReportButton(onClick = {}) }
            }
        }
        val tag = StardewReportButtonMetric.TEST_TAG
        fun pixels(): IntArray {
            compose.waitForIdle()
            val image = compose.onNodeWithTag(tag).captureToImage()
            return IntArray(image.width * image.height).also { image.readPixels(it) }
        }
        val rest = pixels()
        val solid = rest.indices.filter { rest[it] == WHITE }
        assertTrue("the word draws solid white pixels at rest: ${solid.size}", solid.size >= 20)
        compose.onNodeWithTag(tag).performTouchInput { down(center) }
        val pressed = pixels()
        val grey = StardewReportButtonMetric.PRESSED_ALPHA * 255
        for (i in solid) {
            val red = (pressed[i] shr 16) and 0xFF
            assertEquals("pixel $i while pressed", grey, red.toFloat(), 1f)
        }
        compose.onNodeWithTag(tag).performTouchInput { up() }
        assertTrue("released, it draws at full strength again", pixels().contentEquals(rest))
    }

    private companion object {
        /** iOS `callout`'s default size. */
        const val CALLOUT_SIZE = 16f

        /** Opaque white as `readPixels` returns it (ARGB). */
        const val WHITE: Int = -1
    }
}
