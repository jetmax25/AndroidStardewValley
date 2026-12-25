package com.pickledgames.stardewvalleyguide.feedback

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewAlert
import com.pickledgames.stardewvalleyguide.ui.design.StardewAlertAction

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

    /** What [alertMessage] was made from, kept to save it. */
    private var alertRequest: Pair<FeedbackKind, String?>? = null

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
            alertRequest = kind to context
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
        /** Saves what the open alert reports (nothing when none is up) and opens it again on a composer from [create]. */
        fun saver(create: () -> FeedbackComposer): Saver<FeedbackComposer, Any> = listSaver<FeedbackComposer, String?>(
            save = { composer ->
                val request = composer.alertRequest.takeIf { composer.alertMessage != null }
                if (request == null) emptyList() else listOf(request.first.name, request.second)
            },
            restore = { saved ->
                val kind = FeedbackKind.valueOf(checkNotNull(saved[0]))
                create().also {
                    it.alertRequest = kind to saved[1]
                    it.alertMessage = it.message(kind, saved[1])
                }
            },
        )

        val EMAIL_NOT_AVAILABLE: String get() = tr("Email Not Available")
        val COPY_ADDRESS: String get() = tr("Copy Address")
        val COPY_ADDRESS_AND_DEVICE_INFO: String get() = tr("Copy Address & Device Info")
        val OK: String get() = tr("OK")

        /** The alert's card, the box its actions span. */
        const val ALERT_TEST_TAG: String = "feedback.alert"
    }
}

/**
 * A [FeedbackComposer] over this screen's context, kept across recompositions. An open "Email Not Available" alert is
 * saved, so it survives rotation.
 */
@Composable
fun rememberFeedbackComposer(): FeedbackComposer {
    val context = LocalContext.current
    fun composer() = FeedbackComposer(SystemFeedbackEnvironment(context))
    return rememberSaveable(context, saver = FeedbackComposer.saver(::composer)) { composer() }
}

/**
 * Draws [composer]'s "Email Not Available" alert while it is up, as iOS's three-action `UIAlertController` draws it
 * (BACKLOG 8.3.2): a [StardewAlert] with the message and "Copy Address", "Copy Address & Device Info" and "OK" in iOS
 * order, "OK" (iOS's `.cancel`) last and bold. A tap outside keeps it; Back dismisses it. Leaving its page (a deep link)
 * closes it, so it never comes up on another one. Place it once in the screen that calls [FeedbackComposer.present]; it
 * needs a [StardewTheme].
 */
@Composable
fun FeedbackAlertHost(composer: FeedbackComposer) {
    // The page's own lifecycle (its back stack entry): no longer resumed as it is left. A redraw that only moves this
    // host happens on a resumed page, and after a rotation the alert was saved before this runs.
    val page = LocalLifecycleOwner.current
    DisposableEffect(composer, page) {
        onDispose { if (!page.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) composer.dismissAlert() }
    }
    val message = composer.alertMessage ?: return
    StardewAlert(
        title = FeedbackComposer.EMAIL_NOT_AVAILABLE,
        message = composer.alertText(message),
        actions = listOf(
            StardewAlertAction(FeedbackComposer.COPY_ADDRESS) { composer.copyAddress(message) },
            StardewAlertAction(FeedbackComposer.COPY_ADDRESS_AND_DEVICE_INFO) { composer.copyAddressAndDeviceInfo(message) },
            StardewAlertAction(FeedbackComposer.OK, isCancel = true, onClick = composer::dismissAlert),
        ),
        onDismissRequest = composer::dismissAlert,
        modifier = Modifier.testTag(FeedbackComposer.ALERT_TEST_TAG),
    )
}
