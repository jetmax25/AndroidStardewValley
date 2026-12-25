package com.pickledgames.stardewvalleyguide.feedback

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.activity.ComponentDialog
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import com.pickledgames.stardewvalleyguide.ui.design.tapOutsideTheDialog
import androidx.compose.ui.test.junit4.StateRestorationTester

/**
 * ASV-130: the feedback email's contents and the mail app → alert fallback.
 *
 * Ports of iOS `Packages/MoreFeature/Tests/MoreFeatureTests/FeedbackComposerTests.swift` (`034ccf35`):
 * - `testMessageGoesToSupportAddress`
 * - `testBodyPrefillsAppVersionIOSVersionAndDeviceModel` (the "Android Version" line)
 * - `testKindsHaveDistinctSubjects`
 * - `testDiagnosticsSummaryContainsOnlyDeviceInfo`
 * - `testMailtoURLRoundTripsSubjectAndBody`
 * - `testDataIssueWithContextNamesTheItem`
 * - `testNilOrBlankContextLeavesMessageUnchanged`
 * - `testPresentWithContextPutsItemInMailtoSubject`
 * - `testManualAlertShowsSubjectOnlyForReports`
 * - `testCurrentDiagnosticsAreNonEmpty`
 * - `testUsesMailComposerWhenMailIsAvailable` and `testFallsBackToMailtoWhenMailUnavailable`
 *   (one Android route: any mail app)
 * - `testFallsBackToManualAlertWhenNoMailClient`
 * - `testManualAlertShowsAddressAndCopyActions`
 *
 * ASV-517 (BACKLOG 8.3.1, 8.3.2): the address only in the URI; the alert's actions stacked, full width, 44 dp, buttons;
 * the second action's copy, and Back dismissing.
 *
 * Not ported: the report-button tests (`testReportButton*`, `testTheRoundReportButtonIsACapsuleAtAnyHeight`,
 * `testReportContextFormatting`): the button is ASV-131.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FeedbackComposerTest {

    @get:Rule
    val compose = createComposeRule()

    private val diagnostics = FeedbackDiagnostics(
        appVersion = "6.1.2 (614)",
        osVersion = "15",
        deviceModel = "Google Pixel 9",
    )

    private val summary = "App Version: 6.1.2 (614)\nAndroid Version: 15\nDevice: Google Pixel 9"

    private class FakeEnvironment(private val hasMailApp: Boolean) : FeedbackEnvironment {
        val started = mutableListOf<Intent>()
        val copied = mutableListOf<String>()

        override fun startActivity(intent: Intent) {
            if (!hasMailApp) throw ActivityNotFoundException()
            started += intent
        }

        override fun copyToClipboard(text: String) {
            copied += text
        }
    }

    private fun composer(env: FeedbackEnvironment) = FeedbackComposer(env) { diagnostics }

    /** The decoded `name=value` pairs of a `mailto:` URI's query. */
    private fun query(uri: Uri): Map<String, String> {
        val encodedQuery = uri.encodedSchemeSpecificPart.substringAfter('?')
        return encodedQuery.split('&').associate { pair ->
            val (name, value) = pair.split('=', limit = 2)
            name to Uri.decode(value)
        }
    }

    // Message

    @Test
    fun messageGoesToSupportAddress() {
        assertEquals("pickledgamesinc@gmail.com", FeedbackMessage(FeedbackKind.GENERAL, diagnostics).recipient)
        assertEquals("pickledgamesinc@gmail.com", FeedbackMessage.SUPPORT_ADDRESS)
    }

    @Test
    fun bodyPrefillsAppVersionAndroidVersionAndDeviceModel() {
        for (kind in FeedbackKind.entries) {
            val body = FeedbackMessage(kind, diagnostics).body
            assertTrue(kind.name, body.endsWith("----\n$summary"))
            assertTrue(kind.name, body.startsWith(kind.prompt + "\n\n\n\n----\n"))
        }
    }

    @Test
    fun kindsHaveDistinctSubjects() {
        assertEquals("Stardew Guide Feedback", FeedbackMessage(FeedbackKind.GENERAL, diagnostics).subject)
        assertEquals("Stardew Guide: Missing/Incorrect Info", FeedbackMessage(FeedbackKind.DATA_ISSUE, diagnostics).subject)
    }

    @Test
    fun diagnosticsSummaryContainsOnlyDeviceInfo() {
        assertEquals(summary, FeedbackMessage(FeedbackKind.GENERAL, diagnostics).diagnosticsSummary)
    }

    @Test
    fun mailtoUriEncodesPlusAndRoundTripsSubjectAndBody() {
        val tricky = FeedbackDiagnostics(appVersion = "1.0+beta & more", osVersion = "15", deviceModel = "x=y")
        val message = FeedbackMessage(FeedbackKind.DATA_ISSUE, tricky, context = "Item: A+B")
        val uri = message.mailtoUri()

        assertEquals("mailto", uri.scheme)
        assertTrue(uri.toString(), uri.toString().startsWith("mailto:pickledgamesinc@gmail.com?"))
        assertFalse("'+' must be percent-encoded", uri.toString().contains("+"))
        assertTrue(uri.toString().contains("%2B"))

        val items = query(uri)
        assertEquals(setOf("subject", "body"), items.keys)
        assertEquals(message.subject, items["subject"])
        assertEquals(message.body, items["body"])
    }

    // Report incorrect info

    @Test
    fun dataIssueWithContextNamesTheItem() {
        val message = composer(FakeEnvironment(hasMailApp = true)).message(FeedbackKind.DATA_ISSUE, "Item: Parsnip")

        assertEquals("Stardew Guide: Incorrect info — Item: Parsnip", message.subject)
        assertEquals("Item: Parsnip", message.reportedItem)
        assertEquals(
            "Screen and item: Item: Parsnip\n\n" +
                "Which screen or item is missing or incorrect, and what should it say?\n\n\n\n" +
                "----\n" + summary,
            message.body,
        )
        assertEquals(summary, message.diagnosticsSummary)
    }

    @Test
    fun nullOrBlankContextLeavesMessageUnchanged() {
        val composer = composer(FakeEnvironment(hasMailApp = true))
        for (kind in FeedbackKind.entries) {
            val plain = FeedbackMessage(kind, diagnostics)
            assertEquals(kind.subject, plain.subject)
            assertNull(plain.reportedItem)
            assertEquals(kind.name, plain, composer.message(kind))
            assertEquals(kind.name, plain, composer.message(kind, null))
            assertEquals(kind.name, plain, composer.message(kind, "  "))
        }
    }

    @Test
    fun presentWithContextPutsItemInMailtoSubjectAndExtras() {
        val env = FakeEnvironment(hasMailApp = true)
        val composer = composer(env)

        assertEquals(FeedbackComposer.Route.MAIL_APP, composer.present(FeedbackKind.DATA_ISSUE, "Item: Parsnip"))

        val intent = env.started.single()
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("mailto", intent.data?.scheme)
        assertEquals("pickledgamesinc@gmail.com", intent.data!!.encodedSchemeSpecificPart.substringBefore('?'))
        val subject = "Stardew Guide: Incorrect info — Item: Parsnip"
        assertEquals(subject, query(intent.data!!)["subject"])
        assertEquals(subject, intent.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(composer.message(FeedbackKind.DATA_ISSUE, "Item: Parsnip").body, intent.getStringExtra(Intent.EXTRA_TEXT))
        // BACKLOG 8.3.1: the address reaches the mail app once, in the URI, as iOS hands it over once.
        assertFalse(intent.hasExtra(Intent.EXTRA_EMAIL))
        assertNull(composer.alertMessage)
    }

    @Test
    fun manualAlertShowsSubjectOnlyForReports() {
        val composer = composer(FakeEnvironment(hasMailApp = false))
        val report = composer.alertText(composer.message(FeedbackKind.DATA_ISSUE, "Item: Parsnip"))
        assertEquals(
            "Mail isn't set up on this device. Please email us at pickledgamesinc@gmail.com." +
                "\n\nSubject: Stardew Guide: Incorrect info — Item: Parsnip",
            report,
        )
        assertEquals(
            "Mail isn't set up on this device. Please email us at pickledgamesinc@gmail.com.",
            composer.alertText(composer.message(FeedbackKind.DATA_ISSUE)),
        )
    }

    @Test
    fun copyAddressAndDeviceInfoCopiesTheSubjectForAReport() {
        val env = FakeEnvironment(hasMailApp = false)
        val composer = composer(env)
        composer.present(FeedbackKind.DATA_ISSUE, "Item: Parsnip")
        composer.copyAddressAndDeviceInfo(composer.alertMessage!!)

        assertEquals(
            "pickledgamesinc@gmail.com\n\nSubject: Stardew Guide: Incorrect info — Item: Parsnip\n\n$summary",
            env.copied.single(),
        )
        assertNull(composer.alertMessage)
    }

    @Test
    fun currentDiagnosticsAreNonEmpty() {
        val current = FeedbackDiagnostics.current()
        assertTrue(current.appVersion.matches(Regex(".+ \\(\\d+\\)")))
        assertEquals(android.os.Build.VERSION.RELEASE, current.osVersion)
        assertFalse(current.deviceModel.isEmpty())
        assertNotEquals("null null", current.deviceModel)
    }

    // Fallback routing

    @Test
    fun usesTheMailAppWhenOneIsInstalled() {
        val env = FakeEnvironment(hasMailApp = true)
        assertEquals(FeedbackComposer.Route.MAIL_APP, composer(env).present(FeedbackKind.GENERAL))
        assertEquals("mailto", env.started.single().data?.scheme)
    }

    @Test
    fun fallsBackToManualAlertWhenNoMailApp() {
        val env = FakeEnvironment(hasMailApp = false)
        val composer = composer(env)
        assertEquals(FeedbackComposer.Route.MANUAL_ALERT, composer.present(FeedbackKind.GENERAL))
        assertEquals(composer.message(FeedbackKind.GENERAL), composer.alertMessage)
    }

    /** At the goldens' size and density, where the actions' text alone is under 44 dp tall. */
    @Test
    @Config(qualifiers = "w410dp-h1000dp-xhdpi")
    fun manualAlertShowsAddressAndCopyActions() {
        val env = FakeEnvironment(hasMailApp = false)
        val composer = composer(env)
        composer.present(FeedbackKind.GENERAL)
        compose.setContent { StardewTheme { FeedbackAlertHost(composer) } }

        compose.onNodeWithText("Email Not Available").assertIsDisplayed()
        compose.onNodeWithText("pickledgamesinc@gmail.com", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Copy Address").assertIsDisplayed()
        compose.onNodeWithText("Copy Address & Device Info").assertIsDisplayed()

        // BACKLOG 8.3.2: iOS's three-action alert stacks them top to bottom, each as wide as the alert.
        val alert = compose.onNodeWithTag(FeedbackComposer.ALERT_TEST_TAG).getBoundsInRoot()
        val actions = listOf("Copy Address", "Copy Address & Device Info", "OK")
            .map { compose.onNodeWithText(it).getBoundsInRoot() }
        assertTrue(actions.toString(), actions[0].bottom <= actions[1].top && actions[1].bottom <= actions[2].top)
        for (bounds in actions) {
            assertEquals(actions[0].width, bounds.width)
            assertEquals(alert.left, bounds.left)
            assertEquals(alert.right, bounds.right)
            assertTrue(bounds.toString(), bounds.height >= StardewNamedSize.Button.minimumHeight)
        }
        for (title in listOf("Copy Address", "Copy Address & Device Info", "OK")) {
            compose.onNodeWithText(title).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }

        compose.onNodeWithText("Email Not Available").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithTag(FeedbackComposer.ALERT_TEST_TAG)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Email Not Available"))

        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("Email Not Available").assertDoesNotExist()
        assertNull(composer.alertMessage)
        assertTrue("OK copies nothing: ${env.copied}", env.copied.isEmpty())
    }

    @Test
    fun copyAddressAndDeviceInfoActionCopiesAddressSubjectAndDeviceInfo() {
        val env = FakeEnvironment(hasMailApp = false)
        val composer = composer(env)
        composer.present(FeedbackKind.DATA_ISSUE, "Item: Parsnip")
        compose.setContent { StardewTheme { FeedbackAlertHost(composer) } }

        compose.onNodeWithText("Copy Address & Device Info").performClick()

        assertEquals(
            listOf("pickledgamesinc@gmail.com\n\nSubject: Stardew Guide: Incorrect info — Item: Parsnip\n\n$summary"),
            env.copied,
        )
        compose.onNodeWithText("Email Not Available").assertDoesNotExist()
        assertNull(composer.alertMessage)
    }

    @Test
    fun backDismissesTheAlert() {
        val env = FakeEnvironment(hasMailApp = false)
        val composer = composer(env)
        composer.present(FeedbackKind.GENERAL)
        compose.setContent { StardewTheme { FeedbackAlertHost(composer) } }
        compose.onNodeWithText("Email Not Available").assertIsDisplayed()

        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        compose.runOnUiThread { dialog.onBackPressedDispatcher.onBackPressed() }

        compose.onNodeWithText("Email Not Available").assertDoesNotExist()
        assertNull(composer.alertMessage)
        assertTrue(env.copied.isEmpty())
    }

    /** ASV-687 (BACKLOG 15.7): as iOS's alert, a tap outside keeps it. */
    @Test
    fun aTapOutsideKeepsTheAlertOpen() {
        val composer = composer(FakeEnvironment(hasMailApp = false))
        composer.present(FeedbackKind.GENERAL)
        compose.setContent { StardewTheme { FeedbackAlertHost(composer) } }
        compose.onNodeWithText("Email Not Available").assertIsDisplayed()

        compose.runOnUiThread { tapOutsideTheDialog() }
        compose.waitForIdle()

        compose.onNodeWithText("Email Not Available").assertIsDisplayed()
        assertEquals(composer.message(FeedbackKind.GENERAL), composer.alertMessage)
    }

    /** ASV-687: the open alert is saved, so a rotation keeps it, and a closed one stays closed. */
    @Test
    fun theOpenAlertSurvivesARestore() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)
        val restoration = StateRestorationTester(compose)
        lateinit var composer: FeedbackComposer
        restoration.setContent {
            composer = rememberFeedbackComposer()
            StardewTheme { FeedbackAlertHost(composer) }
        }
        compose.runOnIdle { composer.present(FeedbackKind.DATA_ISSUE, "Item: Parsnip") }
        compose.onNodeWithText("Email Not Available").assertIsDisplayed()
        val first = composer

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Subject: Stardew Guide: Incorrect info — Item: Parsnip", substring = true).assertIsDisplayed()
        assertTrue("not a new composer", composer !== first)

        compose.onNodeWithText("OK").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Email Not Available").assertDoesNotExist()
    }

    /** The real environment on a device with no mail app: the alert shows and "Copy Address" fills the clipboard. */
    @Test
    fun withNoMailAppTheDialogShowsAndCopyAddressFillsTheClipboard() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).checkActivities(true)
        val composer = FeedbackComposer(SystemFeedbackEnvironment(application)) { diagnostics }

        assertEquals(FeedbackComposer.Route.MANUAL_ALERT, composer.present(FeedbackKind.DATA_ISSUE, "Item: Parsnip"))
        compose.setContent { StardewTheme { FeedbackAlertHost(composer) } }

        compose.onNodeWithText("Email Not Available").assertIsDisplayed()
        compose.onNodeWithText("Subject: Stardew Guide: Incorrect info — Item: Parsnip", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Copy Address").performClick()

        val clipboard = application.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals("pickledgamesinc@gmail.com", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        compose.onNodeWithText("Email Not Available").assertDoesNotExist()
    }
}
