package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.core.view.WindowCompat
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-705: beside the sidebar the light theme's dark status icons could not be read; on a phone they stay. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShellStatusBarTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun bars() = WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView)

    /** The window's size as the shell reads it, so a test can leave the split without a new window. */
    private var size by mutableStateOf(IntSize.Zero)

    /**
     * The shell over a window that starts with dark icons, whatever its theme; whether it still has them.
     */
    private fun darkIcons(darkTheme: Boolean = false): Boolean {
        compose.runOnUiThread { bars().isAppearanceLightStatusBars = true }
        compose.setContent {
            val real = LocalWindowInfo.current
            val info = remember(real) {
                object : WindowInfo {
                    override val isWindowFocused get() = real.isWindowFocused
                    override val containerSize get() = size.takeIf { it != IntSize.Zero } ?: real.containerSize
                }
            }
            CompositionLocalProvider(LocalWindowInfo provides info) {
                StardewTheme(darkTheme = darkTheme, language = "en") { StardewShell(farmName = null, todayRoot = {}) }
            }
        }
        compose.waitForIdle()
        return icons()
    }

    private fun icons(): Boolean = compose.runOnUiThread<Boolean> { bars().isAppearanceLightStatusBars }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun besideTheSidebar_theIconsAreLight() = assertEquals(false, darkIcons())

    @Test
    @Config(qualifiers = "w800dp-h1280dp-night")
    fun besideTheSidebar_theDarkThemesIconsAreLightToo() = assertEquals(false, darkIcons(darkTheme = true))

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun leavingTheSidebar_putsTheIconsBack() {
        assertEquals(false, darkIcons())
        compose.runOnIdle { size = IntSize(400, 900) }
        compose.waitForIdle()
        assertEquals(true, icons())
    }

    @Test
    @Config(qualifiers = "w411dp-h900dp")
    fun aPhonesIconsAreAsTheyWere() = assertEquals(true, darkIcons())
}
