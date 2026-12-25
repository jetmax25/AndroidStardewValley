package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import com.pickledgames.stardewvalleyguide.assistant.AssistantCitation
import com.pickledgames.stardewvalleyguide.assistant.AssistantEngine
import com.pickledgames.stardewvalleyguide.assistant.AssistantReplyPayload
import com.pickledgames.stardewvalleyguide.ui.assistant.AskBubble
import com.pickledgames.stardewvalleyguide.ui.assistant.abigailLink
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantScreen
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantStrings
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantTags
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import androidx.compose.runtime.remember
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-682: the chat and the Ask bubble are translated; what was asked and answered is not translated again. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class AssistantL10nTest {
    @get:Rule(order = 0) val reset = L10nReset()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val sweep by lazy {
        L10nSweep(compose, "assistant", "component", seeded = listOf("question", "answer", "Source", "Abigail"))
    }

    /** Named as [com.pickledgames.stardewvalleyguide.assistant.RetrievalEngine] names itself. */
    private class Engine(private val answer: CompletableDeferred<AssistantReplyPayload>?) : AssistantEngine {
        override val displayName: String get() = tr("Guide Search")

        override suspend fun respond(question: String): AssistantReplyPayload = answer?.await()
            ?: if (question == "question") {
                AssistantReplyPayload(
                    "answer",
                    listOf(AssistantCitation("1", "Source", "p")),
                    listOf(abigailLink),
                )
            } else {
                error("broken")
            }
    }

    private fun chat(engine: AssistantEngine, vararg questions: String) = sweep.screen(
        open = {
            for (question in questions) {
                compose.onNodeWithTag(AssistantTags.FIELD).performTextInput(question)
                compose.onNodeWithTag(AssistantTags.SEND).performClick()
                compose.waitForIdle()
            }
        },
    ) {
        StardewTheme(darkTheme = false) {
            val model = remember { AssistantViewModel(SavedStateHandle()) }
            AssistantScreen(model, engine, {}, {}, announce = { _, _ -> })
        }
    }

    @Test fun emptyChat() = chat(Engine(null))

    @Test fun answersAndAnError() = chat(Engine(null), "question", "question")

    @Test fun anError() = chat(Engine(null), "answer")

    @Test fun thinking() = chat(Engine(CompletableDeferred()), "question")

    @Test
    fun bubble() = sweep.screen { StardewTheme(darkTheme = false) { AskBubble(onClick = {}) } }

    @Test
    fun german() {
        L10nTestAssets.use("de")
        assertEquals("Fragen", AssistantStrings.ASK)
        assertEquals("Guide-Assistenten öffnen", AssistantStrings.OPEN_ASSISTANT)
        assertEquals("Guide-Assistent", AssistantStrings.TITLE)
        assertEquals("Senden", AssistantStrings.SEND)
        assertEquals(
            "Frag mich nach Dorfbewohnern, Nutzpflanzen, Fischen, Bündeln oder allem aus den mitgelieferten " +
                "Stardew-Guides. (Guide-Suche)",
            AssistantStrings.greeting(tr("Guide Search")),
        )
    }
}
