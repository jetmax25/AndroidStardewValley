package com.pickledgames.stardewvalleyguide.feedback

import com.pickledgames.stardewvalleyguide.feedback.FirestoreFeedbackSender.Answer
import com.pickledgames.stardewvalleyguide.usage.UsageSnapshot
import com.squareup.moshi.JsonReader
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** ASV-713: the one request, and what each answer means. */
class FirestoreFeedbackSenderTest {
    private val inbox = FeedbackInbox("http://localhost:1", "demo-feedback", "a key")

    private fun submission(
        message: String = "Squid sells for more in winter 🦑",
        usage: UsageSnapshot? = UsageSnapshot(mapOf("action.search" to 1), listOf(UsageSnapshot.Event("action.search", 5))),
        device: FeedbackDiagnostics = FeedbackDiagnostics("10.1.0 (1001)", "15", "Google Pixel 9"),
        email: String? = "player@example.com",
        item: String? = "Fish: Squid",
    ) = FeedbackSubmission(
        "1B4E28BA-2FA2", FeedbackKind.INCORRECT_INFO, message, item, email, device, "pt-BR", usage, "farm".toByteArray(),
    )

    private fun json(bytes: ByteArray): Any? = JsonReader.of(Buffer().write(bytes)).readJsonValue()

    @Suppress("UNCHECKED_CAST")
    private fun fields(submission: FeedbackSubmission): Map<String, Map<String, String>> {
        val body = json(FirestoreFeedbackSender.body(submission, "demo-feedback")) as Map<String, List<Map<String, Map<String, Any>>>>
        return body.getValue("writes").single().getValue("update")["fields"] as Map<String, Map<String, String>>
    }

    private fun send(post: suspend (String, Map<String, String>, ByteArray) -> Answer, proof: FeedbackProof = FeedbackProof { emptyMap() }) =
        runBlocking { FirestoreFeedbackSender(inbox, proof, post).send(submission()) }

    /** The very request `firebase/tests` sends to the real rules on the emulator. */
    @Test
    fun theBodyIsTheOneTheRulesAreTestedWith() {
        val golden = listOf("../firebase", "firebase").map { File(it, "tests/golden_commit_android.json") }.first { it.exists() }
        assertEquals(json(golden.readBytes()), json(FirestoreFeedbackSender.body(submission(), "demo-feedback")))
    }

    @Test
    fun withTrackingOffNoUsageIsSent() {
        val fields = fields(submission(usage = null, email = null, item = null))
        assertEquals("off", fields.getValue("usageState")["stringValue"])
        for (absent in listOf("usage", "email", "reportedItem")) assertFalse(absent, absent in fields)
    }

    @Test
    fun everyTextFitsTheRules() {
        val fields = fields(submission(message = "🦑".repeat(4001), device = FeedbackDiagnostics("", "", "x".repeat(99))))
        assertEquals("🦑".repeat(4000), fields.getValue("message")["stringValue"])
        assertEquals("?", fields.getValue("appVersion")["stringValue"])
        assertEquals("?", fields.getValue("androidVersion")["stringValue"])
        assertEquals("x".repeat(60), fields.getValue("deviceModel")["stringValue"])
    }

    /** The fault found on iOS: a busy database also answers 409, with nothing stored. */
    @Test
    fun onlyAlreadyExistsMeansTheSubmissionIsThere() {
        fun answer(body: String) = FirestoreFeedbackSender.result(Answer(409, body))
        assertEquals(FeedbackResult.SENT, answer("""{"error":{"code":409,"message":"Document already exists","status":"ALREADY_EXISTS"}}"""))
        for (body in listOf(
            """{"error":{"code":409,"message":"Too much contention, ALREADY_EXISTS","status":"ABORTED"}}""",
            """{"error":{"code":409}}""", """[{"error":{"status":"ABORTED"}}]""", "ALREADY_EXISTS", "<html>", "",
        )) assertEquals(body, FeedbackResult.SERVER_ERROR, answer(body))
    }

    @Test
    fun everyOtherStatusHasItsResult() {
        val expected = mapOf(
            200 to FeedbackResult.SENT, 302 to FeedbackResult.SERVER_ERROR, 400 to FeedbackResult.REFUSED,
            401 to FeedbackResult.REFUSED, 403 to FeedbackResult.REFUSED, 413 to FeedbackResult.TOO_LARGE,
            429 to FeedbackResult.SERVER_ERROR, 500 to FeedbackResult.SERVER_ERROR, 503 to FeedbackResult.SERVER_ERROR,
        )
        assertEquals(expected, expected.mapValues { FirestoreFeedbackSender.result(Answer(it.key, "")) })
    }

    @Test
    fun aLostConnectionIsOffline() {
        for (error in listOf(UnknownHostException(), SocketTimeoutException())) {
            assertEquals(FeedbackResult.OFFLINE, send({ _, _, _ -> throw error }))
        }
        assertEquals(FeedbackResult.SERVER_ERROR, send({ _, _, _ -> throw IOException() }))
    }

    @Test
    fun withoutProofNothingIsSent() {
        var posts = 0
        val post = { _: String, _: Map<String, String>, _: ByteArray -> posts++; Answer(200, "") }
        assertEquals(FeedbackResult.OFFLINE, send(post) { throw FeedbackOffline(IOException()) })
        assertEquals(FeedbackResult.SERVER_ERROR, send(post) { throw IllegalStateException("no Play") })
        // A time limit inside the proof is a failure to show, not the form being closed.
        assertEquals(FeedbackResult.SERVER_ERROR, send(post) { withTimeout(1) { awaitCancellation() } })
        assertEquals(0, posts)
    }

    @Test
    fun withoutAnInboxNothingIsSent() = runBlocking {
        val sender = FirestoreFeedbackSender(inbox.copy(projectId = ""), { emptyMap() }, { _, _, _ -> error("sent") })
        assertEquals(FeedbackResult.SERVER_ERROR, sender.send(submission()))
    }

    @Test
    fun closingTheFormStopsTheSend() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val send = async(start = CoroutineStart.UNDISPATCHED) {
            FirestoreFeedbackSender(inbox, { started.complete(Unit); awaitCancellation() }, { _, _, _ -> error("sent") }).send(submission())
        }
        started.await()
        send.cancel()
        send.join()
        assertTrue(send.isCancelled)
    }

    /** Discard while the server is slow: the connection is cut at once, well before its 30 second limit. */
    @Test
    fun discardingCutsTheConnection() = runBlocking<Unit> {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val here = inbox.copy(endpoint = "http://127.0.0.1:${server.localPort}")
            val send = async(Dispatchers.Default) { FirestoreFeedbackSender(here, { emptyMap() }).send(submission()) }
            val socket = withContext(Dispatchers.IO) { server.accept() }
            socket.soTimeout = 5_000
            withContext(Dispatchers.IO) { socket.getInputStream().read() }
            withTimeout(5_000) { send.cancelAndJoin() }
            // The rest of the request, then the end of the stream: the client closed it.
            withContext(Dispatchers.IO) { runCatching { socket.getInputStream().readBytes() } }
                .exceptionOrNull()?.let { assertFalse("still open", it is SocketTimeoutException) }
        }
    }

    /** The real HTTP code against a server on this machine. */
    @Test
    fun overHttp() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var status = 200
        var answer = "{}"
        val seen = mutableListOf<Triple<String, String?, Int>>()
        server.createContext("/") { exchange ->
            val body = exchange.requestBody.readBytes()
            seen += Triple(exchange.requestURI.toString(), exchange.requestHeaders.getFirst("X-Firebase-AppCheck"), body.size)
            val bytes = answer.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val here = inbox.copy(endpoint = "http://127.0.0.1:${server.address.port}")
        val sender = FirestoreFeedbackSender(here, { mapOf("X-Firebase-AppCheck" to "token") })
        try {
            assertEquals(FeedbackResult.SENT, sender.send(submission()))
            status = 409
            answer = """{"error":{"code":409,"status":"ABORTED"}}"""
            assertEquals(FeedbackResult.SERVER_ERROR, sender.send(submission()))
            answer = """{"error":{"code":409,"status":"ALREADY_EXISTS"}}"""
            assertEquals(FeedbackResult.SENT, sender.send(submission()))
        } finally {
            server.stop(0)
        }
        val size = FirestoreFeedbackSender.body(submission(), "demo-feedback").size
        val url = "/v1/projects/demo-feedback/databases/(default)/documents:commit?key=a+key"
        assertEquals(List(3) { Triple(url, "token", size) }, seen)
        assertEquals("nothing listens now", FeedbackResult.OFFLINE, sender.send(submission()))
    }
}
