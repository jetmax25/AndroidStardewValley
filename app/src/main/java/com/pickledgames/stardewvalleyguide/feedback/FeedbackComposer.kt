package com.pickledgames.stardewvalleyguide.feedback

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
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
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(message.recipient))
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
        "Mail isn't set up on this device. Please email us at ${message.recipient}.${subjectLine(message)}"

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
        if (message.reportedItem == null) "" else "\n\nSubject: ${message.subject}"

    companion object {
        const val EMAIL_NOT_AVAILABLE: String = "Email Not Available"
        const val COPY_ADDRESS: String = "Copy Address"
        const val COPY_ADDRESS_AND_DEVICE_INFO: String = "Copy Address & Device Info"
        const val OK: String = "OK"
    }
}

/** A [FeedbackComposer] over this screen's context, kept across recompositions. */
@Composable
fun rememberFeedbackComposer(): FeedbackComposer {
    val context = LocalContext.current
    return remember(context) { FeedbackComposer(SystemFeedbackEnvironment(context)) }
}

/**
 * Draws [composer]'s "Email Not Available" alert while it is up, in Stardew roles: title, message,
 * and the three iOS actions stacked ("Copy Address", "Copy Address & Device Info", "OK").
 * Place it once in the screen that calls [FeedbackComposer.present]; it needs a [StardewTheme].
 */
@Composable
fun FeedbackAlertHost(composer: FeedbackComposer) {
    val message = composer.alertMessage ?: return
    val colors = StardewTheme.colors
    val buttonColors = ButtonDefaults.textButtonColors(contentColor = colors.tint)
    val buttonStyle = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.tint, shadow = null)
    AlertDialog(
        onDismissRequest = composer::dismissAlert,
        shape = RoundedCornerShape(StardewRadius.card),
        containerColor = colors.surfaceCard,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        title = { Text(FeedbackComposer.EMAIL_NOT_AVAILABLE, style = StardewTheme.textStyle(StardewTextRole.RowTitle)) },
        text = { Text(composer.alertText(message), style = StardewTheme.textStyle(StardewTextRole.Body)) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Center) {
                TextButton(onClick = { composer.copyAddress(message) }, colors = buttonColors) {
                    Text(FeedbackComposer.COPY_ADDRESS, style = buttonStyle)
                }
                TextButton(onClick = { composer.copyAddressAndDeviceInfo(message) }, colors = buttonColors) {
                    Text(FeedbackComposer.COPY_ADDRESS_AND_DEVICE_INFO, style = buttonStyle)
                }
                TextButton(onClick = composer::dismissAlert, colors = buttonColors) {
                    Text(FeedbackComposer.OK, style = buttonStyle)
                }
            }
        },
    )
}
