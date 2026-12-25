package com.pickledgames.stardewvalleyguide.ui.assistant

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.key
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.assistant.AppDestination
import com.pickledgames.stardewvalleyguide.assistant.AssistantCitation
import com.pickledgames.stardewvalleyguide.assistant.AssistantEngine
import com.pickledgames.stardewvalleyguide.assistant.AssistantLink
import com.pickledgames.stardewvalleyguide.assistant.AssistantReplyPayload
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An engine that records its questions and answers with [reply]. */
class FakeAssistantEngine(var reply: suspend (String) -> AssistantReplyPayload = { AssistantReplyPayload("ok") }) :
    AssistantEngine {
    val questions = mutableListOf<String>()
    override val displayName = "Guide Search"

    override suspend fun respond(question: String): AssistantReplyPayload {
        questions += question
        return reply(question)
    }
}

internal val abigailLink = AssistantLink(
    "abigail", "Abigail", AppDestination("villager", 0, mapOf("Villager" to "Abigail")),
)

/** The chat (ASV-682): iOS `AssistantSendButtonTests`, the view model's rules and the screen's words. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp")
class AssistantScreenTest {
    @get:Rule(order = 0) val reset = L10nReset()
    @get:Rule(order = 1) val compose = createComposeRule()

    private val engine = FakeAssistantEngine()
    private val saved = SavedStateHandle()
    private var model = AssistantViewModel(saved)
    private val announced = mutableListOf<String>()
    private val opened = mutableListOf<AssistantLink>()
    private var closed = 0
    private var shown by mutableStateOf(true)

    private fun show() = compose.setContent {
        StardewTheme(darkTheme = false, language = "en") {
            if (shown) {
                AssistantScreen(model, engine, { closed++ }, { opened += it }, announce = { _, text -> announced += text })
            }
        }
    }

    private fun send() = compose.onNodeWithTag(AssistantTags.SEND)

    @Test
    @Config(qualifiers = "w320dp-h640dp", fontScale = 1f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun thePlaceholderIsWholeInEveryLanguage() = everyPlaceholderIsWhole()

    @Test
    @Config(qualifiers = "w320dp-h640dp", fontScale = 1.3f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun thePlaceholderIsWholeInEveryLanguage_withLargeText() = everyPlaceholderIsWhole()

    /** ASV-705: "Pose une question sur Stardew Valley…" was cut at one line. */
    private fun everyPlaceholderIsWhole() {
        var language by mutableStateOf("en")
        compose.setContent {
            key(language) {
                StardewTheme(darkTheme = false, language = language) { AssistantScreen(model, engine, {}, {}) }
            }
        }
        for (next in listOf("en", "de", "es", "fr", "ja", "pt-BR", "zh-Hans")) {
            compose.runOnIdle {
                if (next != "en") L10nTestAssets.use(next)
                model.edit("")
                language = next
            }
            compose.waitForIdle()
            val words = AssistantStrings.PLACEHOLDER
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(words, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                it(layouts)
            }
            val label = layouts.single()
            assertTrue("$next: cut ${label.lineCount} ${label.size} ${label.multiParagraph.width}x${label.multiParagraph.height} ${label.didOverflowWidth} ${label.didOverflowHeight} ${label.layoutInput.constraints}", !label.hasVisualOverflow && !(0 until label.lineCount).any(label::isLineEllipsized))
            val empty = compose.onNodeWithTag(AssistantTags.FIELD).getBoundsInRoot()
            compose.runOnIdle { model.edit("a") }
            compose.waitForIdle()
            assertEquals("$next: the field keeps its height", empty, compose.onNodeWithTag(AssistantTags.FIELD).getBoundsInRoot())
        }
    }

    private fun type(text: String) = compose.onNodeWithTag(AssistantTags.FIELD).performTextInput(text)

    private fun see(text: String) {
        compose.onNodeWithTag(AssistantTags.MESSAGES).performScrollToNode(hasText(text))
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    fun theFirstScreen_hasIosWords() {
        show()
        compose.onNodeWithContentDescription("Guide Assistant").assertIsDisplayed()
        compose.onNodeWithText("Close").assertIsDisplayed()
        see(
            "Ask me about villagers, crops, fish, bundles, or anything in the bundled Stardew guides. (Guide Search)",
        )
        compose.onNodeWithText("Ask about Stardew Valley…", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Send").assertIsDisplayed()
        send().assertIsNotEnabled()
        compose.onNodeWithText("Close").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun send_isOffWhileBlank_andSendsTheTrimmedDraft() {
        show()
        type("   ")
        send().assertIsNotEnabled()
        model.send(engine)
        assertTrue("a blank draft is never sent", engine.questions.isEmpty())
        type("What does Abigail love?  ")
        send().assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(listOf("What does Abigail love?"), engine.questions)
        assertEquals("", model.draft)
        see("What does Abigail love?")
        see("ok")
    }

    @Test
    fun theKeyboardsSendKey_sends() {
        show()
        type("Legend")
        compose.onNodeWithTag(AssistantTags.FIELD).performImeAction()
        compose.waitForIdle()
        assertEquals(listOf("Legend"), engine.questions)
    }

    @Test
    fun whileAnAnswerComes_itSaysThinking_andNothingElseCanBeSent() {
        val answer = CompletableDeferred<AssistantReplyPayload>()
        engine.reply = { answer.await() }
        show()
        type("first")
        send().performClick()
        see("Thinking…")
        compose.onNodeWithTag(AssistantTags.FIELD).assert(SemanticsMatcher.expectValue(SemanticsProperties.IsEditable, false))
        model.edit("second")
        send().assertIsNotEnabled()
        compose.onNodeWithTag(AssistantTags.FIELD).performImeAction()
        model.send(engine)
        compose.waitForIdle()
        assertEquals(listOf("first"), engine.questions)
        assertEquals("a second question waits in the field", "second", model.draft)
        answer.complete(AssistantReplyPayload("done"))
        compose.waitForIdle()
        see("done")
        compose.onAllNodesWithText("Thinking…").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
    }

    @Test
    fun aReply_showsItsLinks_andItsFirstThreeSources_andRepeatedIdsDoNotClash() {
        engine.reply = {
            AssistantReplyPayload(
                "She loves Amethyst.",
                citations = listOf("One", "Two", "Three", "Four").map { AssistantCitation("same", it, "p") },
                links = listOf(abigailLink, abigailLink.copy(label = "Again")),
            )
        }
        show()
        type("q")
        send().performClick()
        compose.waitForIdle()
        see("One · Two · Three")
        see("Open in app")
        see("Again")
        compose.onNodeWithText("Abigail").performClick()
        assertEquals(listOf(abigailLink), opened)
    }

    @Test
    fun aFailure_saysSo() {
        engine.reply = { error("broken") }
        show()
        type("q")
        send().performClick()
        compose.waitForIdle()
        see("Something went wrong answering that. Try again in a moment.")
        assertTrue(model.messages.last().isError)
        assertTrue(!model.sending)
    }

    @Test
    fun eachNewReply_isSaidOnce_notAgainWhenTheScreenIsDrawnAnew() {
        engine.reply = { AssistantReplyPayload("answer to $it") }
        show()
        type("a")
        send().performClick()
        compose.waitForIdle()
        shown = false
        compose.waitForIdle()
        shown = true
        compose.waitForIdle()
        assertEquals(listOf("answer to a"), announced)
        assertNull(model.announcement)
    }

    @Test
    fun aRestoredChat_keepsTheConversationAndTheDraft() {
        engine.reply = { AssistantReplyPayload("yes", listOf(AssistantCitation("1", "Title", "p")), listOf(abigailLink)) }
        show()
        type("a")
        send().performClick()
        compose.waitForIdle()
        type("half typed")
        val before = model.messages
        val restored = AssistantViewModel(restoredHandle())
        assertEquals(before, restored.messages)
        assertEquals("half typed", restored.draft)
    }

    /** A new handle holding what [saved] holds, as after a process restore. */
    private fun restoredHandle() = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })

    @Test
    fun aQuestionAProcessDiedOn_isAnsweredAfterTheRestore() {
        engine.reply = { CompletableDeferred<AssistantReplyPayload>().await() }
        model.edit("pending")
        model.send(engine)
        model = AssistantViewModel(restoredHandle())
        engine.reply = { AssistantReplyPayload("answered") }
        show()
        compose.waitForIdle()
        assertEquals(listOf("pending", "pending"), engine.questions)
        see("answered")
    }

    @Test
    fun aConversationSavedInAnotherLanguage_isDropped() {
        model.edit("q")
        model.send(engine)
        compose.waitForIdle()
        L10nTestAssets.use("de")
        assertTrue(AssistantViewModel(restoredHandle()).messages.isEmpty())
    }

    @Test
    fun whatIsSaved_staysSmall_andKeepsTheNewest() {
        engine.reply = { AssistantReplyPayload("x".repeat(20_000) + it) }
        show()
        repeat(6) {
            model.edit("$it")
            model.send(engine)
            compose.waitForIdle()
        }
        assertEquals(12, model.messages.size)
        val kept = AssistantViewModel(restoredHandle()).messages
        assertTrue(kept.sumOf { it.text.length } <= AssistantViewModel.SAVED_CHARS)
        assertEquals(model.messages.last(), kept.last())
    }

    @Test
    fun aHugeDraft_andOneHugeReply_stayUnderTheCap() {
        engine.reply = { AssistantReplyPayload("\"".repeat(100_000)) }
        show()
        model.edit("q")
        model.send(engine)
        compose.waitForIdle()
        model.edit("d".repeat(100_000))
        assertTrue(saved.get<String>("assistant.messages")!!.length <= AssistantViewModel.SAVED_CHARS)
        assertEquals(AssistantViewModel.DRAFT_CHARS, saved.get<String>("assistant.draft")!!.length)
        val restored = AssistantViewModel(restoredHandle())
        assertTrue("the newest message survives, cut", restored.messages.single().text.isNotEmpty())
    }

    /** ASV-683: a cut at a cap never ends in half of a surrogate pair. */
    @Test
    fun theCuts_neverSplitAnEmoji() {
        val emoji = "\uD83E\uDD5A"
        model.edit("a".repeat(AssistantViewModel.DRAFT_CHARS - 1) + emoji)
        assertEquals("a".repeat(AssistantViewModel.DRAFT_CHARS - 1), saved.get<String>("assistant.draft"))
        model.edit("a".repeat(AssistantViewModel.DRAFT_CHARS - 2) + emoji + "b")
        assertEquals("a".repeat(AssistantViewModel.DRAFT_CHARS - 2) + emoji, saved.get<String>("assistant.draft"))

        // One reply over the cap on its own, all emoji: every cut point but every second one is mid-pair.
        engine.reply = { AssistantReplyPayload(emoji.repeat(AssistantViewModel.SAVED_CHARS)) }
        for (padding in 0..1) {
            model.close()
            model.edit("x".repeat(padding) + "q")
            engine.reply = { AssistantReplyPayload("x".repeat(padding) + emoji.repeat(AssistantViewModel.SAVED_CHARS)) }
            model.send(engine)
            compose.waitForIdle()
            val kept = AssistantViewModel(restoredHandle()).messages.single().text
            assertTrue(kept.length > AssistantViewModel.SAVED_CHARS / 2)
            assertEquals("padding $padding", emoji, kept.takeLast(2))
        }
    }

    @Test
    fun closing_dropsTheConversation_theDraft_andTheAnswerOnItsWay() {
        val answer = CompletableDeferred<AssistantReplyPayload>()
        engine.reply = { answer.await() }
        model.edit("q")
        model.send(engine)
        model.edit("")
        model.close()
        answer.complete(AssistantReplyPayload("late"))
        compose.waitForIdle()
        assertTrue(model.messages.isEmpty())
        assertTrue(!model.sending)
        assertTrue(AssistantViewModel(restoredHandle()).messages.isEmpty())
    }

    @Test
    @Config(qualifiers = "de-w320dp-h640dp", fontScale = 2f)
    fun atTwiceTheTextSize_inGerman_theComposerStillFits() {
        L10nTestAssets.use("de")
        show()
        type("Wo finde ich den legendären Fisch?")
        val root = compose.onNodeWithTag(AssistantTags.ROOT).fetchSemanticsNode().boundsInRoot
        val send = send().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val field = compose.onNodeWithTag(AssistantTags.FIELD).fetchSemanticsNode().boundsInRoot
        assertTrue("Send ($send) inside $root", send.right <= root.right && send.bottom <= root.bottom)
        assertTrue("the field keeps room to type: $field of $root", field.width >= root.width / 3)
        compose.onNodeWithText("Senden").assertIsDisplayed()
    }
}

/** ASV-682: the chat over a process restore, where the view model is gone and only the saved bundle is left. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h900dp")
class AssistantRestoreTest {
    @get:Rule(order = 0) val reset = L10nReset()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    @get:Rule(order = RoomTestDb.ORDER) val room = RoomTestDb()

    @Test
    fun theConversationAndTheDraftComeBackToANewViewModel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences("assistant-restore-test", Context.MODE_PRIVATE)
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        val environment = shellTestEnvironment(GuideDataTestFiles.guideData(), store)
        val engine = FakeAssistantEngine()
        fun ActivityController<ComponentActivity>.showChat() = get().setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalAssistantEngine provides engine) {
                    WithShellEnvironment(environment) { AssistantChat(onClose = {}, onOpenLink = {}) }
                }
            }
        }

        val first = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        first.showChat()
        compose.onNodeWithTag(AssistantTags.FIELD).performTextInput("kept question")
        compose.onNodeWithTag(AssistantTags.SEND).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(AssistantTags.FIELD).performTextInput("half typed")
        compose.waitForIdle()
        val bundle = Bundle()
        first.saveInstanceState(bundle).pause().stop().destroy()

        // A second activity with its own view model store: only the bundle carries anything over.
        val second = Robolectric.buildActivity(ComponentActivity::class.java).setup(bundle)
        second.showChat()
        compose.waitForIdle()
        compose.onNodeWithText("kept question").assertExists()
        compose.onNodeWithText("half typed").assertExists()
        compose.onNodeWithText("ok").assertExists()
        assertEquals("the answered question is not asked again", listOf("kept question"), engine.questions)
        second.pause().stop().destroy()
    }
}
