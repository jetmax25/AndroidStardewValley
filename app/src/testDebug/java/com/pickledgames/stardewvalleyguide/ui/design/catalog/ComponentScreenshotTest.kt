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
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Component goldens (ASV-009, decision A4): every component the ticket lists, light and dark, from
 * the debug catalog's own sections (`ComponentCatalog.kt`), on [StardewColors.surfaceScreen]. Goldens
 * live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Light and dark are the same picture today, as the token goldens are: iOS keeps one palette for
 * both appearances (only the backdrop's blur differs, and no component draws the backdrop).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// A plain Application: the real one starts ads, billing and Dagger, which a component shot does not need.
@Config(application = Application::class, sdk = [35], qualifiers = "w420dp-h1400dp-xhdpi")
class ComponentScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test fun woodTabStrip_light() = capture("component_wood_tab_strip_light", dark = false) { WoodTabStripSection() }
    @Test fun woodTabStrip_dark() = capture("component_wood_tab_strip_dark", dark = true) { WoodTabStripSection() }

    @Test fun hubRow_light() = capture("component_hub_row_light", dark = false) { HubRowSection() }
    @Test fun hubRow_dark() = capture("component_hub_row_dark", dark = true) { HubRowSection() }

    @Test fun hubScreen_light() = capture("component_hub_screen_light", dark = false) { HubScreenSection() }
    @Test fun hubScreen_dark() = capture("component_hub_screen_dark", dark = true) { HubScreenSection() }

    @Test fun listScreen_light() = capture("component_list_screen_light", dark = false) { ListScreenSection() }
    @Test fun listScreen_dark() = capture("component_list_screen_dark", dark = true) { ListScreenSection() }

    @Test fun spriteRow_light() = capture("component_row_sprite_light", dark = false) { SpriteRowSection() }
    @Test fun spriteRow_dark() = capture("component_row_sprite_dark", dark = true) { SpriteRowSection() }

    @Test fun detailHeader_light() = capture("component_detail_header_light", dark = false) { DetailHeaderSection() }
    @Test fun detailHeader_dark() = capture("component_detail_header_dark", dark = true) { DetailHeaderSection() }

    @Test fun sectionHeader_light() = capture("component_section_header_light", dark = false) { SectionHeaderSection() }
    @Test fun sectionHeader_dark() = capture("component_section_header_dark", dark = true) { SectionHeaderSection() }

    @Test fun checkOffRow_light() = capture("component_checkoff_row_light", dark = false) { CheckOffRowSection() }
    @Test fun checkOffRow_dark() = capture("component_checkoff_row_dark", dark = true) { CheckOffRowSection() }

    @Test fun emptyState_light() = capture("component_empty_state_light", dark = false) { EmptyStateSection() }
    @Test fun emptyState_dark() = capture("component_empty_state_dark", dark = true) { EmptyStateSection() }

    @Test fun proGate_light() = capture("component_pro_gate_light", dark = false) { ProGateSection() }
    @Test fun proGate_dark() = capture("component_pro_gate_dark", dark = true) { ProGateSection() }

    private fun capture(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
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
        compose.onNodeWithTag(TAG).captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = OPTIONS)
    }

    private companion object {
        const val TAG = "component"

        /**
         * At most 0.1% of the pixels may differ. Large sprites drawn small (the `Map` hub icon,
         * nearest-neighbour) sample a different source row on Linux CI than on macOS: one row of
         * 53 pixels, 0.011% of the hub-row shot. Anything a reviewer could see is far above this.
         */
        val OPTIONS = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.001f))
    }
}
