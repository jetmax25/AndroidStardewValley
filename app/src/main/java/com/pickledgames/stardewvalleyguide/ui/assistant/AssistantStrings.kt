package com.pickledgames.stardewvalleyguide.ui.assistant

import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * The words of the chat and the Ask bubble: iOS `AssistantChatView`, `AssistantChatViewController` and
 * `ShellHostViewController.makeAssistantBubble` at `034ccf35`, translated when read (D9).
 */
object AssistantStrings {
    val TITLE: String get() = tr("Guide Assistant")
    val CLOSE: String get() = tr("Close")
    val SEND: String get() = tr("Send")
    val THINKING: String get() = tr("Thinking…")
    val OPEN_IN_APP: String get() = tr("Open in app")
    val PLACEHOLDER: String get() = tr("Ask about Stardew Valley…")
    val FAILURE: String get() = tr("Something went wrong answering that. Try again in a moment.")
    val ASK: String get() = tr("Ask")
    val OPEN_ASSISTANT: String get() = tr("Open guide assistant")

    /** The chat's first message, naming the engine. */
    fun greeting(engine: String): String =
        tr("Ask me about villagers, crops, fish, bundles, or anything in the bundled Stardew guides. (%@)", engine)
}
