package com.pickledgames.stardewvalleyguide.feedback

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The "Email Not Available" alert's goldens (ASV-517, BACKLOG 8.3.2, decision A4), light and dark
 * (`feedback_email_not_available_{light,dark}`): a report about "Item: Parsnip" on a device with no mail app, so the
 * message carries the subject line; the bold centred title over the centred message, then "Copy Address",
 * "Copy Address & Device Info" and a bold "OK" stacked full width under hairline separators, as iOS's three-action
 * `UIAlertController`. `captureScreenRoboImage`, as the alert is its own window. Fixed diagnostics; the alert draws no
 * sprite, so the goldens compare exactly. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class FeedbackAlertScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test fun emailNotAvailable_light() = capture("feedback_email_not_available_light", dark = false)

    @Test fun emailNotAvailable_dark() = capture("feedback_email_not_available_dark", dark = true)

    private fun capture(name: String, dark: Boolean) {
        val noMailApp = object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = throw ActivityNotFoundException()
            override fun copyToClipboard(text: String) = Unit
        }
        val composer = FeedbackComposer(noMailApp) {
            FeedbackDiagnostics(appVersion = "6.1.2 (614)", osVersion = "15", deviceModel = "Google Pixel 9")
        }
        composer.present(FeedbackKind.DATA_ISSUE, "Item: Parsnip")
        compose.setContent { StardewTheme(darkTheme = dark) { FeedbackAlertHost(composer) } }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Subject: Stardew Guide: Incorrect info — Item: Parsnip", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
