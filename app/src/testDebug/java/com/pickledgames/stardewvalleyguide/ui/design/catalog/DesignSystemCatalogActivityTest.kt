package com.pickledgames.stardewvalleyguide.ui.design.catalog

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The debug catalog starts from its debug manifest entry and shows every token family (ASV-003)
 * and every component (ASV-009). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class DesignSystemCatalogActivityTest {

    @get:Rule
    val compose = createAndroidComposeRule<DesignSystemCatalogActivity>()

    @Test
    fun showsEveryTokenFamily() {
        listOf("Colour roles", "Type roles", "Spacing", "Corner radius", "Elevation", "Motion").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun showsEveryComponent() {
        componentSections.forEach { (title, _) ->
            compose.onNodeWithText(title).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun togglesSwitchAppearanceAndFontStyle() {
        compose.onNodeWithText("Appearance: light").performClick()
        compose.onNodeWithText("Appearance: dark").assertIsDisplayed()
        compose.onNodeWithText("Font: pixel").performClick()
        compose.onNodeWithText("Font: system").assertIsDisplayed()
    }
}
