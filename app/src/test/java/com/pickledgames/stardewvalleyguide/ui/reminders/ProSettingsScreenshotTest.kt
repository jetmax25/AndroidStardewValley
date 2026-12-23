package com.pickledgames.stardewvalleyguide.ui.reminders

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.reminders.NotificationAccess
import com.pickledgames.stardewvalleyguide.reminders.ProSettingsModel
import com.pickledgames.stardewvalleyguide.reminders.ReminderPreferences
import com.pickledgames.stardewvalleyguide.reminders.ReminderSettings
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** `pro_settings_{locked,on}_{light,dark}`. `./gradlew recordRoborazziDebug` rewrites them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class ProSettingsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("pro-settings-screenshot-test", Context.MODE_PRIVATE)

    @After
    fun waitForArt() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
        prefs.edit().clear().commit()
    }

    @Test fun locked_light() = capture("pro_settings_locked_light", dark = false, pro = false)

    @Test fun locked_dark() = capture("pro_settings_locked_dark", dark = true, pro = false)

    @Test fun on_light() = capture("pro_settings_on_light", dark = false, pro = true)

    @Test fun on_dark() = capture("pro_settings_on_dark", dark = true, pro = true)

    private fun capture(name: String, dark: Boolean, pro: Boolean) {
        val preferences = ReminderPreferences(prefs)
        preferences.save(ReminderSettings(isEnabled = true))
        val access = object : NotificationAccess {
            override fun needsRequest() = false
            override fun allowed() = true
        }
        val model = ProSettingsModel(preferences, MutableStateFlow(pro), access) {}
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        })
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { ProSettingsScreen(model, onShowPaywall = {}) }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
