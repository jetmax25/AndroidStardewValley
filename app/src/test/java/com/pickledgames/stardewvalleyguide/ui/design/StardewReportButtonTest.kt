package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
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
 * its word: it grows from the default scale up to the cap (16 × 1.375 = 22), then stays put at 2× and 3×.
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
        compose.setContent {
            val density = LocalDensity.current
            // A linear font scale, so 22 / 16 is exactly where the cap starts.
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                StardewTheme(darkTheme = false, language = "en") { StardewReportButton(onClick = {}) }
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
    }

    private companion object {
        /** iOS `callout`'s default size. */
        const val CALLOUT_SIZE = 16f
    }
}
