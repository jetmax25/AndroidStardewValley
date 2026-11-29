package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The shell's goldens (ASV-007, decision A4): each of the five tabs' first screens, light and
 * dark, with a current farm named "Sunny". Tall enough that every hub row is on screen. Goldens
 * live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp-xhdpi")
class ShellScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test fun today_light() = capture(ShellTab.Today, dark = false)
    @Test fun today_dark() = capture(ShellTab.Today, dark = true)
    @Test fun villagers_light() = capture(ShellTab.Villagers, dark = false)
    @Test fun villagers_dark() = capture(ShellTab.Villagers, dark = true)
    @Test fun checklists_light() = capture(ShellTab.Checklists, dark = false)
    @Test fun checklists_dark() = capture(ShellTab.Checklists, dark = true)
    @Test fun farm_light() = capture(ShellTab.Farm, dark = false)
    @Test fun farm_dark() = capture(ShellTab.Farm, dark = true)
    @Test fun explore_light() = capture(ShellTab.Explore, dark = false)
    @Test fun explore_dark() = capture(ShellTab.Explore, dark = true)

    private fun capture(tab: ShellTab, dark: Boolean) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                StardewShell(farmName = "Sunny Farm", startTab = tab)
            }
        }
        val appearance = if (dark) "dark" else "light"
        compose.onRoot().captureRoboImage(
            "src/test/screenshots/shell_${tab.key.lowercase()}_$appearance.png",
            roborazziOptions = SPRITES,
        )
    }

    private companion object {
        /**
         * Hubs draw many sprites nearest-neighbour; Linux CI may sample a source row of a
         * non-integer-scaled sprite differently from macOS (see `ComponentScreenshotTest.MAP_SPRITE`).
         * 0.05% of a 822 by 3000 shot is about 1,200 pixels; a changed row title alone differs by
         * several thousand, so a real change still fails.
         */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
