package com.pickledgames.stardewvalleyguide.feedback

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/**
 * The platform calls the composer makes, so the fallback can be tested. iOS: `FeedbackEnvironment`.
 */
interface FeedbackEnvironment {
    /** Starts [intent]; throws [ActivityNotFoundException] when no app handles it. */
    fun startActivity(intent: Intent)

    fun copyToClipboard(text: String)
}

/** The real [FeedbackEnvironment]: [context]'s `startActivity` and the system [ClipboardManager]. */
class SystemFeedbackEnvironment(private val context: Context) : FeedbackEnvironment {
    override fun startActivity(intent: Intent) {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    override fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(FeedbackComposer.EMAIL_NOT_AVAILABLE, text))
    }
}

/**
 * Presents the best available way to email the developer: the player's mail app through
 * `ACTION_SENDTO` with the `mailto:` URI (subject and body also as extras), else the iOS
 * "Email Not Available" alert, which [FeedbackAlertHost] draws. Nothing is sent: the mail app
 * shows the composed email and the player sends it.
 *
 * Android has no MessageUI composer, so iOS's first two routes (composer, then `mailto:`) are one:
 * any installed mail app. No `resolveActivity` (so no `<queries>` entry): a device with no mail app
 * throws [ActivityNotFoundException], which takes the alert route.
 *
 * The recipient goes in the `mailto:` URI only, never also as `EXTRA_EMAIL`, so the mail app lists
 * it once, as iOS hands it over once (`setToRecipients([message.recipient])`; BACKLOG 8.3.1).
 *
 * iOS source (`034ccf35`): `FeedbackComposer.swift` (`FeedbackComposer`, `makeManualAlert`).
 */
class FeedbackComposer(
    private val environment: FeedbackEnvironment,
    private val diagnostics: () -> FeedbackDiagnostics = { FeedbackDiagnostics.current() },
) {
    enum class Route { MAIL_APP, MANUAL_ALERT }

    /** The message the alert shows, or null when no alert is up. Compose state. */
    var alertMessage: FeedbackMessage? by mutableStateOf(null)
        private set

    /** [context] ("<Screen>: <item>") ties a data-issue report to the item it is about. */
    fun message(kind: FeedbackKind, context: String? = null): FeedbackMessage =
        FeedbackMessage(kind, diagnostics(), context)

    /** Starts the feedback flow and returns the route taken. */
    fun present(kind: FeedbackKind, context: String? = null): Route {
        val message = message(kind, context)
        val intent = Intent(Intent.ACTION_SENDTO, message.mailtoUri())
            .putExtra(Intent.EXTRA_SUBJECT, message.subject)
            .putExtra(Intent.EXTRA_TEXT, message.body)
        return try {
            environment.startActivity(intent)
            Route.MAIL_APP
        } catch (_: ActivityNotFoundException) {
            alertMessage = message
            Route.MANUAL_ALERT
        }
    }

    /** The alert's words for [message]. A report also shows its subject (iOS SVG-003). */
    fun alertText(message: FeedbackMessage): String =
        tr("Mail isn't set up on this device. Please email us at %@.%@", message.recipient, subjectLine(message))

    fun copyAddress(message: FeedbackMessage) {
        environment.copyToClipboard(message.recipient)
        dismissAlert()
    }

    fun copyAddressAndDeviceInfo(message: FeedbackMessage) {
        environment.copyToClipboard("${message.recipient}${subjectLine(message)}\n\n${message.diagnosticsSummary}")
        dismissAlert()
    }

    fun dismissAlert() {
        alertMessage = null
    }

    private fun subjectLine(message: FeedbackMessage): String =
        if (message.reportedItem == null) "" else tr("\n\nSubject: %@", message.subject)

    companion object {
        val EMAIL_NOT_AVAILABLE: String get() = tr("Email Not Available")
        val COPY_ADDRESS: String get() = tr("Copy Address")
        val COPY_ADDRESS_AND_DEVICE_INFO: String get() = tr("Copy Address & Device Info")
        val OK: String get() = tr("OK")

        /** The alert's card, the box its actions span. */
        const val ALERT_TEST_TAG: String = "feedback.alert"
    }
}

/** A [FeedbackComposer] over this screen's context, kept across recompositions. */
@Composable
fun rememberFeedbackComposer(): FeedbackComposer {
    val context = LocalContext.current
    return remember(context) { FeedbackComposer(SystemFeedbackEnvironment(context)) }
}

/**
 * Draws [composer]'s "Email Not Available" alert while it is up, as iOS's three-action `UIAlertController`
 * draws it (BACKLOG 8.3.2), in Stardew roles: the title bold and centred over the centred message, then the
 * three actions stacked full width in iOS order ("Copy Address", "Copy Address & Device Info", "OK"), each
 * title centred under a one-pixel separator, at least 44 dp tall, "OK" (iOS's `.cancel`) last and bold. 270 dp wide, as iOS's alert.
 * Tapping outside or Back dismisses it. Place it once in the screen that calls [FeedbackComposer.present];
 * it needs a [StardewTheme].
 */
@Composable
fun FeedbackAlertHost(composer: FeedbackComposer) {
    val message = composer.alertMessage ?: return
    val colors = StardewTheme.colors
    val buttonStyle = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.tint, shadow = null)
    Dialog(onDismissRequest = composer::dismissAlert, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .testTag(FeedbackComposer.ALERT_TEST_TAG)
                .semantics { paneTitle = FeedbackComposer.EMAIL_NOT_AVAILABLE }
                .width(ALERT_WIDTH)
                .clip(RoundedCornerShape(StardewRadius.card))
                .background(colors.surfaceCard),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    FeedbackComposer.EMAIL_NOT_AVAILABLE,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    composer.alertText(message),
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
            }
            AlertAction(FeedbackComposer.COPY_ADDRESS, buttonStyle) { composer.copyAddress(message) }
            AlertAction(FeedbackComposer.COPY_ADDRESS_AND_DEVICE_INFO, buttonStyle) { composer.copyAddressAndDeviceInfo(message) }
            AlertAction(FeedbackComposer.OK, buttonStyle.copy(fontWeight = FontWeight.Bold), composer::dismissAlert)
        }
    }
}

/**
 * One full-width alert action: a one-pixel separator, then its centred title in a button at least
 * [StardewNamedSize.Button.minimumHeight] tall (D3's 44 dp hit target).
 */
@Composable
private fun AlertAction(title: String, style: TextStyle, onClick: () -> Unit) {
    HorizontalDivider(thickness = (1f / LocalDensity.current.density).dp, color = StardewTheme.colors.separator)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = style, textAlign = TextAlign.Center)
    }
}

/** iOS's alert width (270 pt). */
private val ALERT_WIDTH = 270.dp
