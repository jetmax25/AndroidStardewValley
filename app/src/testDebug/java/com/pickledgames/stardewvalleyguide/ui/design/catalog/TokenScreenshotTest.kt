package com.pickledgames.stardewvalleyguide.ui.design.catalog

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Token goldens (ASV-003, decision A4): the colour roles and the type ramp, light and dark, from
 * the debug catalog's own sections. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them and `./gradlew verifyRoborazziDebug` fails on any
 * difference.
 *
 * Light and dark are the same picture today: iOS keeps one palette for both appearances (its 3a
 * Q1). The pair is recorded so a role that starts to differ shows up here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// A plain Application: the real one starts ads, billing and Dagger, which a token shot does not need.
@Config(application = Application::class, sdk = [35], qualifiers = "w420dp-h1400dp-xhdpi")
class TokenScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun colourRoles_light() = capture("tokens_colours_light", dark = false) { ColourRolesSection() }

    @Test
    fun colourRoles_dark() = capture("tokens_colours_dark", dark = true) { ColourRolesSection() }

    @Test
    fun typeRamp_light() = capture("tokens_type_light", dark = false) { TypeRampSection() }

    @Test
    fun typeRamp_dark() = capture("tokens_type_dark", dark = true) { TypeRampSection() }

    /** The System font choice: no pixel face, so no hard shadow. */
    @Test
    fun typeRamp_systemFont_light() =
        capture("tokens_type_system_light", dark = false, fontStyle = FontStyle.System) { TypeRampSection() }

    private fun capture(
        name: String,
        dark: Boolean,
        fontStyle: FontStyle = FontStyle.Pixel,
        content: @Composable () -> Unit,
    ) {
        compose.setContent {
            StardewTheme(darkTheme = dark, fontStyle = fontStyle, language = "en") {
                Box(
                    Modifier
                        .testTag(TAG)
                        .width(420.dp)
                        .background(StardewTheme.colors.surfaceScreen)
                        .padding(StardewSpace.l),
                ) {
                    content()
                }
            }
        }
        compose.onNodeWithTag(TAG).captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TAG = "tokens"
    }
}
