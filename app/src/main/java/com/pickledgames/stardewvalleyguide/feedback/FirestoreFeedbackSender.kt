package com.pickledgames.stardewvalleyguide.feedback

import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okio.Buffer
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Base64

/**
 * Where submissions go. The key names the project and can be read in any copy of the app: `firebase/firestore.rules` and
 * App Check are what guard the inbox.
 */
data class FeedbackInbox(val endpoint: String, val projectId: String, val apiKey: String) {
    /** False in a release build made without `feedback.properties`. */
    val isConfigured: Boolean get() = projectId.isNotEmpty() && apiKey.isNotEmpty()

    val url: String
        get() = "$endpoint/v1/projects/$projectId/databases/(default)/documents:commit?key=" +
            URLEncoder.encode(apiKey, Charsets.UTF_8.name())
}

/** Proof that a request comes from this app, as request headers. Throws [IOException] when offline. */
fun interface FeedbackProof {
    suspend fun headers(): Map<String, String>
}

/**
 * Sends a submission to the project's Firestore inbox with one REST request (ASV-713, iOS
 * `FirestoreFeedbackSubmitter`). Without a [proof] nothing is sent.
 */
class FirestoreFeedbackSender(
    private val inbox: FeedbackInbox,
    private val proof: FeedbackProof,
    private val post: suspend (url: String, headers: Map<String, String>, body: ByteArray) -> Answer = ::postOverHttp,
) : FeedbackSender {

    class Answer(val status: Int, val body: String)

    override suspend fun send(submission: FeedbackSubmission): FeedbackResult {
        if (!inbox.isConfigured) return FeedbackResult.SERVER_ERROR
        return try {
            val headers = proof.headers()
            result(post(inbox.url, headers, withContext(Dispatchers.Default) { body(submission, inbox.projectId) }))
        } catch (e: Exception) {
            // The form was closed. Any other cancellation is a failure in there, which the player must see.
            currentCoroutineContext().ensureActive()
            if (isOffline(e)) FeedbackResult.OFFLINE else FeedbackResult.SERVER_ERROR
        }
    }

    companion object {
        private const val TIMEOUT_MILLIS = 30_000

        fun result(answer: Answer): FeedbackResult = when (answer.status) {
            in 200..299 -> FeedbackResult.SENT
            // This reference is already in the inbox: an earlier try arrived and only its answer was lost. A busy
            // database also answers 409, with "ABORTED", having stored nothing, so only the named reason counts.
            409 -> if (reason(answer.body) == "ALREADY_EXISTS") FeedbackResult.SENT else FeedbackResult.SERVER_ERROR
            400, 401, 403 -> FeedbackResult.REFUSED
            413 -> FeedbackResult.TOO_LARGE
            else -> FeedbackResult.SERVER_ERROR
        }

        /** `error.status` of a Google API's error answer; null when it is not one. */
        private fun reason(body: String): String? = try {
            val answer = JsonReader.of(Buffer().writeUtf8(body)).readJsonValue() as? Map<*, *>
            (answer?.get("error") as? Map<*, *>)?.get("status") as? String
        } catch (_: Exception) {
            null
        }

        private fun isOffline(e: Exception): Boolean =
            e is UnknownHostException || e is SocketException || e is SocketTimeoutException || e is FeedbackOffline

        /** One create: `exists: false` refuses to overwrite, and the server sets the time. */
        fun body(submission: FeedbackSubmission, projectId: String): ByteArray {
            val buffer = Buffer()
            JsonWriter.of(buffer).use { json ->
                json.beginObject().name("writes").beginArray().beginObject()
                json.name("update").beginObject()
                json.name("name")
                    .value("projects/$projectId/databases/(default)/documents/feedback/${submission.reference}")
                json.name("fields").beginObject()
                json.fields(submission)
                json.endObject().endObject()
                json.name("updateTransforms").beginArray().beginObject()
                json.name("fieldPath").value("createdAt").name("setToServerValue").value("REQUEST_TIME")
                json.endObject().endArray()
                json.name("currentDocument").beginObject().name("exists").value(false).endObject()
                json.endObject().endArray().endObject()
            }
            return buffer.readByteArray()
        }

        private fun JsonWriter.fields(submission: FeedbackSubmission) {
            fun field(name: String, type: String, value: String) {
                name(name).beginObject().name(type).value(value).endObject()
            }

            fun text(name: String, value: String?, limit: Int) {
                if (value != null) field(name, "stringValue", value.takeCodePoints(limit))
            }
            val device = submission.diagnostics
            field("schema", "integerValue", "1")
            text("platform", "android", FeedbackSubmission.VERSION_LIMIT)
            text("kind", submission.kind.key, FeedbackSubmission.VERSION_LIMIT)
            text("message", submission.message, FeedbackSubmission.MESSAGE_LIMIT)
            text("reportedItem", submission.reportedItem, FeedbackSubmission.ITEM_LIMIT)
            text("email", submission.email, FeedbackSubmission.EMAIL_LIMIT)
            // The rules refuse an empty text, which a device may report.
            text("appVersion", device.appVersion.ifEmpty { "?" }, FeedbackSubmission.VERSION_LIMIT)
            text("androidVersion", device.osVersion.ifEmpty { "?" }, FeedbackSubmission.VERSION_LIMIT)
            text("deviceModel", device.deviceModel.ifEmpty { "?" }, FeedbackSubmission.MODEL_LIMIT)
            text("language", submission.language, FeedbackSubmission.VERSION_LIMIT)
            text("usageState", if (submission.usage == null) "off" else "recorded", FeedbackSubmission.VERSION_LIMIT)
            text("usage", submission.usage?.json(FeedbackSubmission.USAGE_LIMIT), FeedbackSubmission.USAGE_LIMIT)
            field("farmData", "bytesValue", Base64.getEncoder().encodeToString(submission.farmData))
        }

        /** Cancelled (the player discarded the form), it cuts the connection: a blocked write or read ignores an interrupt. */
        private suspend fun postOverHttp(url: String, headers: Map<String, String>, body: ByteArray): Answer = coroutineScope {
            val connection = URL(url).openConnection() as HttpURLConnection
            val answer = async(Dispatchers.IO) { runInterruptible { exchange(connection, headers, body) } }
            try {
                answer.await()
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { connection.disconnect() }
            }
        }

        private fun exchange(connection: HttpURLConnection, headers: Map<String, String>, body: ByteArray): Answer {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(body.size)
            connection.setRequestProperty("Content-Type", "application/json")
            headers.forEach(connection::setRequestProperty)
            connection.connect()
            // Discarded while connecting: nothing of the message has left yet.
            if (Thread.interrupted()) throw InterruptedException()
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val stream = if (status < 400) connection.inputStream else connection.errorStream
            return Answer(status, stream?.use { it.readBytes().decodeToString() }.orEmpty())
        }
    }
}

/** The [FeedbackProof] could not be had because there is no connection. */
class FeedbackOffline(cause: Throwable) : IOException(cause)
