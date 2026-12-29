package com.pickledgames.stardewvalleyguide.feedback

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.util.UUID

/** What opened the form. [id] tells one opening from the next. */
data class FeedbackRequest(val kind: FeedbackKind, val reportedItem: String?, val id: String = UUID.randomUUID().toString())

/**
 * Opens the feedback form (ASV-714, iOS SVG-570). Every page's Report and More's two Contact rows call [present]; the
 * shell draws the one form while [request] is set
 * ([com.pickledgames.stardewvalleyguide.ui.feedback.FeedbackFormHost]).
 */
class FeedbackComposer(request: FeedbackRequest? = null) {
    /** The open form, or null. Compose state. */
    var request: FeedbackRequest? by mutableStateOf(request)
        private set

    /** Whether the open form holds text a link must not throw away; the form sets it. */
    var hasUnsentText: () -> Boolean = { false }

    /** Opens the form. [context] ("<Screen>: <item>") ties a report to what it is about. */
    fun present(kind: FeedbackKind, context: String? = null) {
        request = FeedbackRequest(kind, context?.trim()?.ifEmpty { null }?.takeCodePoints(FeedbackSubmission.ITEM_LIMIT))
    }

    fun close() {
        request = null
        hasUnsentText = { false }
    }

    /** A widget or notification link opens a page: the form goes, unless something is written in it. */
    fun closeForLink() {
        if (!hasUnsentText()) close()
    }

    companion object {
        val Saver: Saver<FeedbackComposer, Any> = listSaver<FeedbackComposer, String?>(
            save = { composer -> composer.request?.let { listOf(it.kind.name, it.reportedItem, it.id) }.orEmpty() },
            restore = { (kind, item, id) ->
                FeedbackComposer(FeedbackRequest(FeedbackKind.valueOf(checkNotNull(kind)), item, checkNotNull(id)))
            },
        )
    }
}

/** The shell's [FeedbackComposer]. An open form is saved, so it survives rotation. */
@Composable
fun rememberFeedbackComposer(): FeedbackComposer = rememberSaveable(saver = FeedbackComposer.Saver) { FeedbackComposer() }
