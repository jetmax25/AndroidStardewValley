package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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

    /** The shell over a window that starts with the light theme's dark icons; whether it still has them. */
    private fun darkIcons(darkTheme: Boolean = false): Boolean {
        compose.runOnUiThread { bars().isAppearanceLightStatusBars = !darkTheme }
        compose.setContent {
            StardewTheme(darkTheme = darkTheme, language = "en") { StardewShell(farmName = null, todayRoot = {}) }
        }
        compose.waitForIdle()
        return compose.runOnUiThread<Boolean> { bars().isAppearanceLightStatusBars }
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun besideTheSidebar_theIconsAreLight() = assertEquals(false, darkIcons())

    @Test
    @Config(qualifiers = "w800dp-h1280dp-night")
    fun besideTheSidebar_theDarkThemesIconsStayLight() = assertEquals(false, darkIcons(darkTheme = true))

    @Test
    @Config(qualifiers = "w411dp-h900dp")
    fun aPhonesIconsAreAsTheyWere() = assertEquals(true, darkIcons())
}
