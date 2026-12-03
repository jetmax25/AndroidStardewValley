package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-343: a row tag's template icon draws in iOS's `.primary` (black in Light, white in Dark);
 * the same image with no caller colour (the tab strip, the bar) keeps the white tint in both; a
 * tag's ordinary art is never tinted.
 *
 * Each case draws the art and, beside it, the same layout with a name that has no sprite (a blank
 * of the same size). The pixels that differ are the art's, and their colours are what is checked.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewRowTagIconTest {

    @get:Rule
    val compose = createComposeRule()

    private val artIdle = object : IdlingResource {
        override val isIdleNow: Boolean get() = StardewArtCache.isIdle
    }

    @Before
    fun waitForArt() = compose.registerIdlingResource(artIdle)

    @After
    fun stopWaiting() = compose.unregisterIdlingResource(artIdle)

    @Test
    fun giftIconInARowTag_drawsBlackInLight() {
        val art = artColours(dark = false) { name, tag -> TagRow(name, tag) }
        assertTrue("the gift draws black pixels in Light (was ${art.black} black, ${art.white} white)", art.black >= MINIMUM_PIXELS)
        assertEquals("no white gift pixels in Light", 0, art.white)
    }

    @Test
    fun giftIconInARowTag_drawsWhiteInDark() {
        val art = artColours(dark = true) { name, tag -> TagRow(name, tag) }
        assertTrue("the gift draws white pixels in Dark (was ${art.black} black, ${art.white} white)", art.white >= MINIMUM_PIXELS)
        assertEquals("no black gift pixels in Dark", 0, art.black)
    }

    @Test
    fun giftIconWithNoCallerColour_drawsWhiteInLight() = assertDefaultTintIsWhite(dark = false)

    @Test
    fun giftIconWithNoCallerColour_drawsWhiteInDark() = assertDefaultTintIsWhite(dark = true)

    private fun assertDefaultTintIsWhite(dark: Boolean) {
        val art = artColours(dark) { name, tag ->
            // As the wood tab strip draws its icons: no caller colour, so the default tint.
            Box(Modifier.testTag(tag).size(ICON_BOX.dp).background(BACKDROP)) { StardewArtImage(name, Modifier.size(ICON_BOX.dp)) }
        }
        assertTrue("dark=$dark: white pixels (was ${art.white})", art.white >= MINIMUM_PIXELS)
        assertEquals("dark=$dark: no black pixels", 0, art.black)
    }

    @Test
    fun nonTemplateArtInARowTag_isNotTinted() {
        val art = artColours(dark = false, name = "Friendship_Icon") { name, tag -> TagRow(name, tag) }
        assertTrue("the heart keeps its own colours (was ${art.coloured} coloured pixels)", art.coloured >= MINIMUM_PIXELS)
    }

    @Test
    fun rowTagTemplateColour_isThePrimaryLabelColour() {
        assertEquals(Color.Black, rowTagTemplateColor(isDark = false))
        assertEquals(Color.White, rowTagTemplateColor(isDark = true))
    }

    @Composable
    private fun TagRow(icon: String, tag: String) {
        StardewRow(
            title = "Abigail",
            accessory = StardewRowAccessory.None,
            tags = listOf(StardewRowStat(icon = icon, text = "")),
            modifier = Modifier.testTag(tag),
        )
    }

    /** Draws [content] with [name] and with a name that has no sprite, and counts the differing pixels by colour. */
    private fun artColours(dark: Boolean, name: String = "Gift_Icon", content: @Composable (String, String) -> Unit): ArtColours {
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                Column {
                    content(name, WITH_ART)
                    content(NO_SUCH_ART, BLANK)
                }
            }
        }
        compose.waitForIdle()
        val drawn = compose.onNodeWithTag(WITH_ART).captureToImage().toPixelMap()
        val blank = compose.onNodeWithTag(BLANK).captureToImage().toPixelMap()
        assertEquals(blank.width, drawn.width)
        assertEquals(blank.height, drawn.height)
        var black = 0
        var white = 0
        var coloured = 0
        for (x in 0 until drawn.width) {
            for (y in 0 until drawn.height) {
                val pixel = drawn[x, y]
                if (pixel == blank[x, y]) continue
                when {
                    pixel == Color.Black -> black++
                    pixel == Color.White -> white++
                    pixel.red != pixel.green || pixel.green != pixel.blue -> coloured++
                }
            }
        }
        return ArtColours(black, white, coloured)
    }

    private data class ArtColours(val black: Int, val white: Int, val coloured: Int)

    private companion object {
        const val WITH_ART = "art"
        const val BLANK = "blank"
        const val NO_SUCH_ART = "No_Such_Art_ASV343"
        const val ICON_BOX = 32
        const val MINIMUM_PIXELS = 20
        val BACKDROP = Color(0xFF808080)
    }
}
