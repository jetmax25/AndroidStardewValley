package com.pickledgames.stardewvalleyguide.ui.feedback

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.espresso.Espresso
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDependencies
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackFormModel
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.feedback.FeedbackResult
import com.pickledgames.stardewvalleyguide.feedback.FeedbackSubmission
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.usage.UsageSnapshot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ASV-714: the form as the player meets it, over the page that opened it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1100dp-xhdpi")
class FeedbackFormTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val composer = FeedbackComposer()
    private val sent = mutableListOf<FeedbackSubmission>()
    private var result = FeedbackResult.SENT
    private var usage: UsageSnapshot? = UsageSnapshot(emptyMap(), emptyList())
    private val dependencies = FeedbackDependencies(
        sender = { sent += it; result },
        diagnostics = { FeedbackDiagnostics("10.1.0 (1001)", "15", "Google Pixel 9") },
        language = { "en" },
        usage = { usage },
        farmData = { ByteArray(1) },
    )

    @After
    fun waitForArt() = compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }

    private fun show(kind: FeedbackKind = FeedbackKind.PROBLEM, item: String? = null, dark: Boolean = false) {
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { FeedbackFormHost(composer, dependencies) }
        }
        compose.runOnUiThread { composer.present(kind, item) }
        compose.waitForIdle()
    }

    private fun tag(tag: String) = compose.onNodeWithTag(tag)

    private fun write(text: String) = tag(FeedbackTags.MESSAGE).performTextInput(text)

    @Test
    fun aReportIsSentAndThanked() {
        show(FeedbackKind.INCORRECT_INFO, "Fish: Squid")
        compose.onNodeWithText("Fish: Squid").assertIsDisplayed()
        compose.onNodeWithText("What you're reporting: Fish: Squid").assertIsDisplayed()
        tag(FeedbackTags.SEND).assertIsNotEnabled()
        write("Wrong price")
        tag(FeedbackTags.SEND).performScrollTo().assertIsEnabled().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Thank you! Your feedback was sent.").assertIsDisplayed()
        compose.onNodeWithText("Reference: ${sent.single().reference}").assertIsDisplayed()
        // Nothing left to lose: Close does not ask.
        tag(FeedbackTags.CLOSE).performClick()
        assertNull(composer.request)
        compose.onNode(isDialog()).assertDoesNotExist()

        compose.runOnUiThread { composer.present(FeedbackKind.IDEA) }
        compose.waitForIdle()
        tag(FeedbackTags.MESSAGE).assertIsDisplayed()
        compose.onNodeWithText("What would you like the app to do?").assertExists()
        compose.onNodeWithText("Wrong price").assertDoesNotExist()
        tag(FeedbackTags.SENT).assertDoesNotExist()
    }

    @Test
    fun aFailureKeepsTheTextAndOffersARetry() {
        result = FeedbackResult.OFFLINE
        show()
        write("It crashed")
        tag(FeedbackTags.SEND).performScrollTo().performClick()
        compose.onNodeWithText("You're offline. Your message is still here.").assertIsDisplayed()
        tag(FeedbackTags.MESSAGE).assert(hasText("It crashed"))
        result = FeedbackResult.SENT
        compose.onNodeWithText("Try Again").performScrollTo().performClick()
        tag(FeedbackTags.SENT).assertIsDisplayed()
    }

    @Test
    fun theListSaysWhetherUsageGoesAlong() {
        usage = null
        show()
        compose.onNodeWithText("That feature tracking is off").assertIsDisplayed()
        compose.onNodeWithText("App 10.1.0 (1001), Android 15, Google Pixel 9, and your language").assertIsDisplayed()
        write("a")
        tag(FeedbackTags.SEND).performScrollTo().performClick()
        compose.waitForIdle()
        assertNull(sent.single().usage)
    }

    @Test
    fun backAsksBeforeTextIsLost() {
        show()
        write("a map")
        Espresso.pressBack()
        tag(FeedbackTags.DISCARD_ALERT).assertExists()
        compose.onNodeWithText("Keep Writing").performClick()
        assertNotNull(composer.request)
        tag(FeedbackTags.MESSAGE).assert(hasText("a map"))
        assertEquals(true, composer.hasUnsentText())
        Espresso.pressBack()
        compose.onNodeWithText("Discard").performClick()
        compose.waitForIdle()
        assertNull(composer.request)
    }

    @Test
    fun backClosesAnEmptyForm() {
        show()
        Espresso.pressBack()
        compose.waitForIdle()
        assertNull(composer.request)
    }

    private fun shoot(name: String) {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png")
    }

    @Test
    fun form_light() {
        show()
        shoot("feedback_form_light")
    }

    @Test
    fun form_dark() {
        show(dark = true)
        shoot("feedback_form_dark")
    }

    @Test
    fun form_failed_light() {
        result = FeedbackResult.SERVER_ERROR
        show(FeedbackKind.INCORRECT_INFO, "Fish: Squid")
        write("It sells for 100 g in winter.")
        tag(FeedbackTags.SEND).performScrollTo().performClick()
        compose.waitForIdle()
        shoot("feedback_form_failed_light")
    }

    @Test
    fun form_sent_light() {
        val model = FeedbackFormModel(SavedStateHandle(mapOf("feedback.sentReference" to "1B4E28BA-2FA2")))
        compose.setContent { StardewTheme(darkTheme = false, language = "en") { FeedbackForm(model, dependencies) {} } }
        shoot("feedback_form_sent_light")
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
