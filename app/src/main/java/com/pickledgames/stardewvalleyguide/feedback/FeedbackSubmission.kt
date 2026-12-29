package com.pickledgames.stardewvalleyguide.feedback

import android.os.Build
import com.pickledgames.stardewvalleyguide.BuildConfig
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.usage.UsageSnapshot
import java.util.Locale
import java.util.UUID

/** What the player is writing about (iOS `FeedbackKind`). [key] is stored in the inbox: never change it. */
enum class FeedbackKind(val key: String, val title: String, val prompt: String) {
    PROBLEM("problem", L("Problem"), L("What went wrong, and what were you doing?")),
    IDEA("idea", L("Idea"), L("What would you like the app to do?")),
    QUESTION("question", L("Question"), L("What would you like to know?")),
    INCORRECT_INFO(
        "incorrectInfo",
        L("Missing or incorrect info"),
        L("Which screen or item is missing or incorrect, and what should it say?"),
    ),
}

/** The app and device a submission comes from. */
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
 * One submission (ASV-713, iOS `FeedbackSubmission`). [reference] is its id in the inbox, so sending it again never
 * makes a second copy. [usage] is null when feature tracking is off. [farmData] is a compressed [FarmDataExport], empty
 * when the farms could not be read.
 */
class FeedbackSubmission(
    val reference: String,
    val kind: FeedbackKind,
    val message: String,
    val reportedItem: String?,
    val email: String?,
    val diagnostics: FeedbackDiagnostics,
    val language: String,
    val usage: UsageSnapshot?,
    val farmData: ByteArray,
) {
    companion object {
        // The limits of `firebase/firestore.rules`, in code points.
        const val MESSAGE_LIMIT = 4000
        const val EMAIL_LIMIT = 254
        const val ITEM_LIMIT = 200
        const val VERSION_LIMIT = 40
        const val MODEL_LIMIT = 60
        const val USAGE_LIMIT = 60_000

        /** Short enough to read out: "1B4E28BA-2FA1". */
        fun newReference(): String = UUID.randomUUID().toString().uppercase(Locale.ROOT).take(13)
    }
}

/** How many characters the inbox's rules count in this text. */
fun String.codePointLength(): Int = codePointCount(0, length)

/** At most [limit] code points of this text, never half a character. */
fun String.takeCodePoints(limit: Int): String = if (codePointLength() <= limit) this else substring(0, offsetByCodePoints(0, limit))

enum class FeedbackResult {
    SENT,
    OFFLINE,

    /** The inbox turned it down. */
    REFUSED,
    TOO_LARGE,
    SERVER_ERROR,
}

/** Sends one submission. One already in the inbox counts as sent. */
fun interface FeedbackSender {
    suspend fun send(submission: FeedbackSubmission): FeedbackResult
}
