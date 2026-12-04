package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-449 (BACKLOG 11.8.7): [StardewButton]'s icon form (iOS `UIButton.stardew` with an image on top, the villager
 * page's Schedule button): one TalkBack button named by its title alone, the icon art only; disabled, it does not fire
 * and its icon dims to `Button.DISABLED_TEXT_ALPHA`, as the title does.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewButtonTest {

    @get:Rule
    val compose = createComposeRule()

    private var taps = 0
    private var enabled by mutableStateOf(true)

    private fun showIconButton() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewButton("Schedule", onClick = { taps++ }, enabled = enabled) {
                    Box(Modifier.size(ICON_SIDE).background(ICON))
                }
            }
        }
    }

    @Test
    fun iconForm_isOneTalkBackButtonNamedByItsTitle() {
        showIconButton()
        assertEquals("one stop", 1, compose.onAllNodesWithContentDescription("Schedule").fetchSemanticsNodes().size)
        val button = compose.onNodeWithContentDescription("Schedule")
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals("the title and icon are inside the one stop", 0, button.fetchSemanticsNode().children.size)
        compose.onNodeWithText("Schedule").assertDoesNotExist()
        button.assertIsEnabled().performClick()
        assertEquals(1, taps)
    }

    @Test
    fun iconForm_disabled_doesNotFire_andDimsItsIcon() {
        showIconButton()
        val button = compose.onNodeWithContentDescription("Schedule")
        fun pixels(): Pair<Int, IntArray> {
            compose.waitForIdle()
            val image = button.captureToImage()
            return image.width to IntArray(image.width * image.height).also { image.readPixels(it) }
        }
        val (width, on) = pixels()
        val icon = on.indices.filter { on[it] == ICON.toArgb() }
        val iconPx = with(compose.density) { ICON_SIDE.roundToPx() }
        assertEquals("the whole icon draws at full strength when enabled", iconPx * iconPx, icon.size)

        compose.runOnIdle { enabled = false }
        button.assertIsNotEnabled()
        button.performClick()
        assertEquals("a disabled button does not fire", 0, taps)
        val (_, off) = pixels()
        // The fill is drawn behind the icon: sample it at the top centre, inside the padding.
        val fill = off[width * 2 + width / 2]
        val alpha = StardewNamedSize.Button.DISABLED_TEXT_ALPHA
        for (i in icon) {
            for (shift in listOf(16, 8, 0)) {
                val expected = ((fill shr shift) and 0xFF) * (1 - alpha) + ((ICON.toArgb() shr shift) and 0xFF) * alpha
                assertEquals("pixel $i channel $shift disabled", expected, ((off[i] shr shift) and 0xFF).toFloat(), 1.5f)
            }
        }
        assertTrue("disabled, the icon is no longer drawn at full strength", icon.none { off[it] == ICON.toArgb() })
    }

    private companion object {
        val ICON = Color(0xFFFF0000)
        val ICON_SIDE = 24.dp
    }
}
