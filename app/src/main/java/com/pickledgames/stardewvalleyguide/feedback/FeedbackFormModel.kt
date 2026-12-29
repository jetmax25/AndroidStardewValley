package com.pickledgames.stardewvalleyguide.feedback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.usage.UsageSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** What the form needs from the app. None of it may hold an activity: a send outlives one. */
class FeedbackDependencies(
    val sender: FeedbackSender,
    val diagnostics: () -> FeedbackDiagnostics,
    /** The language of the app's words, such as "pt-BR". */
    val language: () -> String,
    /** Null while feature tracking is off. */
    val usage: () -> UsageSnapshot?,
    /** The player's farms, compressed; null when they cannot be read or fitted. */
    val farmData: suspend () -> ByteArray?,
)

/**
 * The feedback form's state (ASV-714, iOS `FeedbackFormModel`), kept over rotation, a language change and the process
 * being stopped in the background.
 */
class FeedbackFormModel(private val saved: SavedStateHandle) : ViewModel() {
    enum class Phase { EDITING, SENDING, FAILED, SENT }

    private var kindState by mutableStateOf(saved.get<String>(KIND)?.let(FeedbackKind::valueOf) ?: FeedbackKind.PROBLEM)
    private var messageState by mutableStateOf(saved.get<String>(MESSAGE).orEmpty())
    private var emailState by mutableStateOf(saved.get<String>(EMAIL).orEmpty())

    var kind: FeedbackKind
        get() = kindState
        set(value) {
            kindState = value
            saved[KIND] = value.name
        }

    var message: String
        get() = messageState
        set(value) {
            messageState = value.takeCodePoints(FIELD_LIMIT)
            saved[MESSAGE] = messageState
        }

    var email: String
        get() = emailState
        set(value) {
            emailState = value.takeCodePoints(FIELD_LIMIT)
            saved[EMAIL] = emailState
        }

    var reportedItem: String? by mutableStateOf(saved.get<String>(ITEM))
        private set

    /** The reference of the submission that was sent; null before. */
    var sentReference: String? by mutableStateOf(saved.get<String>(SENT))
        private set

    var phase by mutableStateOf(if (sentReference == null) Phase.EDITING else Phase.SENT)
        private set

    private var failure by mutableStateOf(FeedbackResult.SERVER_ERROR)
    private var sending: Job? = null

    /** Shows [request]: an empty form, or, when it is the one already open, what is written in it. */
    fun open(request: FeedbackRequest) {
        if (saved.get<String>(REQUEST) == request.id) return
        reset()
        saved[REQUEST] = request.id
        kind = request.kind
        reportedItem = request.reportedItem
        saved[ITEM] = request.reportedItem
    }

    /** Forgets the form, and stops a send that is under way. */
    fun reset() {
        sending?.cancel()
        sending = null
        listOf(REQUEST, KIND, MESSAGE, EMAIL, ITEM, REFERENCE, CONTENT, SENT).forEach { saved.remove<String>(it) }
        kindState = FeedbackKind.PROBLEM
        messageState = ""
        emailState = ""
        reportedItem = null
        sentReference = null
        phase = Phase.EDITING
    }

    private val trimmedMessage: String get() = message.trim()
    private val trimmedEmail: String get() = email.trim()

    private val isMessageTooLong: Boolean get() = trimmedMessage.codePointLength() > FeedbackSubmission.MESSAGE_LIMIT

    private val isEmailValid: Boolean
        get() = trimmedEmail.isEmpty() ||
            trimmedEmail.codePointLength() <= FeedbackSubmission.EMAIL_LIMIT && EMAIL_PATTERN.matches(trimmedEmail)

    val canSend: Boolean
        get() = (phase == Phase.EDITING || phase == Phase.FAILED) &&
            trimmedMessage.isNotEmpty() && !isMessageTooLong && isEmailValid

    /** Closing now would lose something the player wrote. */
    val hasUnsentText: Boolean get() = phase != Phase.SENT && (trimmedMessage.isNotEmpty() || trimmedEmail.isNotEmpty())

    /** What is wrong, said beside Send; null when nothing is. */
    val problem: String?
        get() = when {
            isMessageTooLong -> tr("Your message is too long.")
            !isEmailValid -> tr("Check the email address.")
            phase != Phase.FAILED -> null
            failure == FeedbackResult.OFFLINE -> tr("You're offline. Your message is still here.")
            failure == FeedbackResult.TOO_LARGE -> tr("Your farm data is too large to send. Your message is still here.")
            else -> tr("It couldn't be sent. Your message is still here.")
        }

    fun send(dependencies: FeedbackDependencies) {
        if (!canSend) return
        phase = Phase.SENDING
        val reference = referenceForContent()
        sending = viewModelScope.launch {
            val result = dependencies.sender.send(
                FeedbackSubmission(
                    reference = reference,
                    kind = kind,
                    message = trimmedMessage,
                    reportedItem = reportedItem,
                    email = trimmedEmail.ifEmpty { null },
                    diagnostics = dependencies.diagnostics(),
                    language = dependencies.language(),
                    usage = dependencies.usage(),
                    farmData = farmData(dependencies),
                ),
            )
            if (result == FeedbackResult.SENT) {
                saved[SENT] = reference
                sentReference = reference
                phase = Phase.SENT
            } else {
                failure = result
                phase = Phase.FAILED
            }
        }
    }

    /**
     * The reference of the last try while nothing the player wrote has changed, so a retry after a lost answer is
     * recognised as the same submission. Changed text gets a new one: under the old one the inbox would answer that it
     * has the submission already, and the change would be lost.
     */
    private fun referenceForContent(): String {
        val content = listOf(kind.key, trimmedMessage, trimmedEmail).joinToString("\u0000")
        val last = saved.get<String>(REFERENCE)
        if (last != null && saved.get<String>(CONTENT) == content) return last
        return FeedbackSubmission.newReference().also {
            saved[REFERENCE] = it
            saved[CONTENT] = content
        }
    }

    /** Farms that cannot be read never hold a message back. */
    private suspend fun farmData(dependencies: FeedbackDependencies): ByteArray = try {
        dependencies.farmData()
    } catch (_: Exception) {
        currentCoroutineContext().ensureActive()
        null
    } ?: ByteArray(0)

    companion object {
        /** What a field keeps: over the inbox's limit, so the form can say so, and small enough to save. */
        const val FIELD_LIMIT = 10_000

        private val EMAIL_PATTERN = Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")

        private const val REQUEST = "feedback.request"
        private const val KIND = "feedback.kind"
        private const val MESSAGE = "feedback.message"
        private const val EMAIL = "feedback.email"
        private const val ITEM = "feedback.item"
        private const val REFERENCE = "feedback.reference"
        private const val CONTENT = "feedback.content"
        private const val SENT = "feedback.sentReference"
    }
}
