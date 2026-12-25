package com.pickledgames.stardewvalleyguide.ui.assistant

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickledgames.stardewvalleyguide.assistant.AssistantEngine
import com.pickledgames.stardewvalleyguide.assistant.AssistantLink
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One line of the conversation (iOS `AssistantMessage`). [citations] are the titles only: nothing else is drawn. */
@Immutable
data class AssistantMessage(
    val fromUser: Boolean,
    val text: String,
    val citations: List<String> = emptyList(),
    val links: List<AssistantLink> = emptyList(),
    val isError: Boolean = false,
)

/**
 * One opening of the chat (iOS `AssistantChatViewModel`). The conversation and the draft are held in [saved], so they
 * outlive a rotation and a process restore; [close] drops them, as iOS builds the chat anew each time it is opened.
 * The greeting is not held: it is drawn in the current language. The engine is handed to each call, so the model holds
 * nothing of an activity.
 */
class AssistantViewModel(private val saved: SavedStateHandle) : ViewModel() {
    // A conversation saved in another language is dropped: an answer's text is never translated again.
    private val restored = saved.get<String>(LANGUAGE) == L10n.language

    var messages: List<AssistantMessage> by mutableStateOf(
        if (restored) saved.get<String>(MESSAGES)?.let(::decode).orEmpty() else emptyList(),
    )
        private set

    var draft: String by mutableStateOf(saved.get<String>(DRAFT).orEmpty())
        private set

    var sending: Boolean by mutableStateOf(false)
        private set

    /** A new reply not yet said to the screen reader. */
    var announcement: String? by mutableStateOf(null)
        private set

    private var job: Job? = null

    fun edit(text: String) {
        draft = text
        saved[DRAFT] = text.takeWhole(DRAFT_CHARS)
    }

    /** Sends the trimmed draft, unless it is blank or an answer is on its way. */
    fun send(engine: AssistantEngine) {
        val question = draft.trim()
        if (question.isEmpty() || sending) return
        edit("")
        add(AssistantMessage(fromUser = true, text = question))
        ask(engine, question)
    }

    /** Answers a question that a killed process left unanswered. */
    fun resume(engine: AssistantEngine) {
        val last = messages.lastOrNull() ?: return
        if (last.fromUser && !sending) ask(engine, last.text)
    }

    fun announced() {
        announcement = null
    }

    /** The chat was closed: an answer on its way has no one to read it, and the next opening starts anew. */
    fun close() {
        job?.cancel()
        sending = false
        messages = emptyList()
        announcement = null
        edit("")
        saved.remove<String>(MESSAGES)
    }

    private fun ask(engine: AssistantEngine, question: String) {
        sending = true
        job = viewModelScope.launch {
            val reply = try {
                val payload = engine.respond(question)
                AssistantMessage(
                    fromUser = false,
                    text = payload.answer,
                    citations = payload.citations.take(CITATIONS).map { it.title },
                    links = payload.links,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "The assistant could not answer", e)
                AssistantMessage(fromUser = false, text = AssistantStrings.FAILURE, isError = true)
            }
            add(reply)
            announcement = reply.text
            sending = false
        }
    }

    private fun add(message: AssistantMessage) {
        messages = messages + message
        save()
    }

    /** The newest messages that fit: saved state crosses to the system, which limits its size. */
    private fun save() {
        var kept = messages
        var json = adapter.toJson(kept)
        while (json.length > SAVED_CHARS && kept.size > 1) {
            kept = kept.drop(1)
            json = adapter.toJson(kept)
        }
        // One message larger than the cap on its own: its text is cut.
        while (json.length > SAVED_CHARS && kept.single().text.isNotEmpty()) {
            val only = kept.single()
            // A character takes up to six in JSON: a sixth of the excess never cuts too much.
            val cut = ((json.length - SAVED_CHARS) / 6).coerceAtLeast(1)
            kept = listOf(only.copy(text = only.text.takeWhole((only.text.length - cut).coerceAtLeast(0))))
            json = adapter.toJson(kept)
        }
        saved[LANGUAGE] = L10n.language
        saved[MESSAGES] = json
    }

    /** At most [length] chars, never ending in half of a surrogate pair (an emoji or a rare ideograph). */
    private fun String.takeWhole(length: Int): String {
        val cut = take(length)
        return if (cut.length < this.length && cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut
    }

    private fun decode(json: String): List<AssistantMessage>? = runCatching { adapter.fromJson(json) }.getOrNull()

    companion object {
        private const val TAG = "AssistantViewModel"
        private const val MESSAGES = "assistant.messages"
        private const val DRAFT = "assistant.draft"
        private const val LANGUAGE = "assistant.language"
        const val CITATIONS = 3
        internal const val SAVED_CHARS = 60_000
        internal const val DRAFT_CHARS = 10_000

        private val adapter by lazy {
            Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build().adapter<List<AssistantMessage>>(
                Types.newParameterizedType(List::class.java, AssistantMessage::class.java),
            )
        }
    }
}
