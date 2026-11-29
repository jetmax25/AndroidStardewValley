package com.pickledgames.stardewvalleyguide.feedback

import android.net.Uri
import android.os.Build
import com.pickledgames.stardewvalleyguide.BuildConfig

/**
 * What the player is writing to us about. Drives the subject line and the body's prompt.
 *
 * English only for now (as [com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings]):
 * the languages ticket (S9, D9) moves the words to string resources with the iOS translations.
 *
 * iOS source (`034ccf35`): `Packages/MoreFeature/Sources/MoreFeature/FeedbackComposer.swift` (`FeedbackKind`).
 */
enum class FeedbackKind(val subject: String, val prompt: String) {
    GENERAL(
        subject = "Stardew Guide Feedback",
        prompt = "Tell us what's on your mind — bugs, ideas, or questions:",
    ),
    DATA_ISSUE(
        subject = "Stardew Guide: Missing/Incorrect Info",
        prompt = "Which screen or item is missing or incorrect, and what should it say?",
    ),
}

/**
 * Device diagnostics prefilled into every feedback email. iOS: `FeedbackDiagnostics` (its
 * `iOSVersion` is the Android release here).
 */
data class FeedbackDiagnostics(
    /** "<versionName> (<versionCode>)", as iOS's "<short version> (<build>)". */
    val appVersion: String,
    val osVersion: String,
    val deviceModel: String,
) {
    companion object {
        /** This app's version and this device's Android release and model. */
        fun current(): FeedbackDiagnostics = FeedbackDiagnostics(
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            osVersion = Build.VERSION.RELEASE.orEmpty(),
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        )
    }
}

/**
 * A fully formed feedback email, independent of how it gets sent. [context] names the screen and
 * item being reported ("Item: Parsnip"); when it is null or blank the message is exactly the
 * context-free one.
 *
 * iOS source (`034ccf35`): `FeedbackComposer.swift` (`FeedbackMessage`).
 */
class FeedbackMessage(
    kind: FeedbackKind,
    diagnostics: FeedbackDiagnostics,
    context: String? = null,
    val recipient: String = SUPPORT_ADDRESS,
) {
    /** The screen and item this message reports, e.g. "Item: Parsnip"; null for plain feedback. */
    val reportedItem: String? = context?.trim()?.ifEmpty { null }

    val subject: String = reportedItem?.let { INCORRECT_INFO_SUBJECT_PREFIX + it } ?: kind.subject

    val body: String = (reportedItem?.let { "$REPORTED_ITEM_LINE_PREFIX$it\n\n" } ?: "") +
        "${kind.prompt}\n\n\n\n" +
        "----\n" +
        "App Version: ${diagnostics.appVersion}\n" +
        "Android Version: ${diagnostics.osVersion}\n" +
        "Device: ${diagnostics.deviceModel}"

    /** The diagnostics block from the body, without the free-text prompt. iOS: `diagnosticsSummary`. */
    val diagnosticsSummary: String get() = body.substringAfterLast("----\n")

    /**
     * `mailto:<recipient>?subject=…&body=…`. Every reserved character is percent-encoded, `+`
     * included (`%2B`), as iOS does, so no mail client reads it as a space.
     */
    fun mailtoUri(): Uri = Uri.parse(
        "mailto:${Uri.encode(recipient, "@")}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}",
    )

    override fun equals(other: Any?): Boolean =
        other is FeedbackMessage && recipient == other.recipient && subject == other.subject &&
            body == other.body && reportedItem == other.reportedItem

    override fun hashCode(): Int = listOf(recipient, subject, body, reportedItem).hashCode()

    override fun toString(): String = "FeedbackMessage(recipient=$recipient, subject=$subject)"

    companion object {
        const val SUPPORT_ADDRESS: String = "pickledgamesinc@gmail.com"
        const val INCORRECT_INFO_SUBJECT_PREFIX: String = "Stardew Guide: Incorrect info — "
        const val REPORTED_ITEM_LINE_PREFIX: String = "Screen and item: "
    }
}
