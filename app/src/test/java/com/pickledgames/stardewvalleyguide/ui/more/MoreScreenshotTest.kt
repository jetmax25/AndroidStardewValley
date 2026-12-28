package com.pickledgames.stardewvalleyguide.ui.more

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.more.AboutAttribution
import com.pickledgames.stardewvalleyguide.more.packAttributions
import kotlinx.coroutines.runBlocking
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.more.FontStyleSetting
import com.pickledgames.stardewvalleyguide.more.MoreModel
import com.pickledgames.stardewvalleyguide.more.MoreTags
import com.pickledgames.stardewvalleyguide.more.PrivacyOptionsPresenting
import com.pickledgames.stardewvalleyguide.more.SoundEffectsSetting
import com.pickledgames.stardewvalleyguide.settings.AppSettings
import com.pickledgames.stardewvalleyguide.ui.design.FontStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The More screen's goldens (ASV-518): `more_root_light` and `more_root_dark` (Pixel font marked, sound on, no pack:
 * Contact, Sound, Text and About with their footers) and `more_root_system_font_light` (System font saved, so marked,
 * and drawn through the shell's own [ShellTheme], as the app applies it); `more_attributions_light` scrolls to About
 * with the fixture pack's attribution row, read through `packAttributions` (the exit demo's evidence). ASV-519:
 * `more_privacy_light` with a presenter that says the entry point is required (Contact, Privacy, Sound, Text, About),
 * and `more_privacy_unavailable_light`, the alert after the form fails (`captureScreenRoboImage`: the alert is its own
 * window). The model reads a test settings file and a
 * fixed version. No sprite is scaled (the rows' arrows draw at their exact size; the external mark and the check mark
 * are vectors), so the goldens are exact on every platform: no threshold. `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class MoreScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("more-screenshot-test", Context.MODE_PRIVATE)

    @After
    fun waitForArt() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
        prefs.edit().clear().commit()
    }

    @Test fun root_light() = capture("more_root_light", dark = false, font = FontStyle.Pixel)

    @Test fun root_dark() = capture("more_root_dark", dark = true, font = FontStyle.Pixel)

    @Test fun root_system_font_light() = capture("more_root_system_font_light", dark = false, font = FontStyle.System)

    /** The sprint's exit demo cites this one: About with an installed pack's attribution (the fixture pack). */
    @Test fun attributions_light() = capture(
        "more_attributions_light",
        dark = false,
        font = FontStyle.Pixel,
        attributions = runBlocking {
            packAttributions(GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = true))
        },
    )

    @Test fun privacy_light() = capture("more_privacy_light", dark = false, font = FontStyle.Pixel, privacy = FixedPrivacy(error = null))

    /** The Privacy row tapped with a presenter whose form fails: "Privacy Options Unavailable" over the screen. */
    @Test fun privacy_unavailable_light() = capture(
        "more_privacy_unavailable_light",
        dark = false,
        font = FontStyle.Pixel,
        privacy = FixedPrivacy(error = IllegalStateException("UMP")),
        tapPrivacy = true,
    )

    private fun capture(
        name: String,
        dark: Boolean,
        font: FontStyle,
        attributions: List<AboutAttribution> = emptyList(),
        privacy: PrivacyOptionsPresenting? = null,
        tapPrivacy: Boolean = false,
    ) {
        prefs.edit().clear().putBoolean(AppSettings.MUTED, false).putString(AppSettings.FONT_STYLE, font.key).commit()
        val settings = AppSettings(prefs)
        val model = MoreModel(
            soundEffects = SoundEffectsSetting(settings.isMuted, settings::setMuted),
            fontStyle = FontStyleSetting(settings.fontStyle, settings::setFontStyle),
            proSettings = null,
            attributions = attributions,
            diagnostics = { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") },
            openUrl = {},
            sendFeedback = {},
            privacyOptions = privacy,
        )
        val feedback = FeedbackComposer(NoEnvironment)
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            if (font == FontStyle.System) {
                // The shell's own theme path: the saved choice applied as the app applies it.
                ShellTheme(settings) { MoreScreen(model, feedback) }
            } else {
                StardewTheme(darkTheme = dark, language = "en") { MoreScreen(model, feedback) }
            }
        }
        compose.waitUntil(TIMEOUT) {
            // About's first row: with the Privacy section listed, the last ones are below the shot's edge.
            compose.onAllNodes(hasTestTag(MoreTags.ABOUT_VERSION)).fetchSemanticsNodes().isNotEmpty()
        }
        if (attributions.isNotEmpty()) {
            compose.onNodeWithTag(MoreTags.ROOT).performScrollToNode(hasTestTag(MoreTags.aboutPack(0)))
        }
        if (tapPrivacy) {
            compose.onNodeWithTag(MoreTags.PRIVACY_OPTIONS).performClick()
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasTestTag(MoreScreenMetric.PRIVACY_ALERT_TAG)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            captureScreenRoboImage("src/test/screenshots/$name.png")
            return
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    /** A presenter that says the entry point is required and completes at once with [error]. */
    private class FixedPrivacy(private val error: Throwable?) : PrivacyOptionsPresenting {
        override val isRequired: Boolean = true

        override fun present(activity: Activity, completion: (Throwable?) -> Unit) = completion(error)
    }

    private object NoEnvironment : FeedbackEnvironment {
        override fun startActivity(intent: Intent) = Unit

        override fun copyToClipboard(text: String) = Unit
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
