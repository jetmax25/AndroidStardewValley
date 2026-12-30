package com.pickledgames.stardewvalleyguide.feedback

import androidx.lifecycle.SavedStateHandle
import com.pickledgames.stardewvalleyguide.usage.UsageSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ASV-714: the form's state. */
@OptIn(ExperimentalCoroutinesApi::class)
class FeedbackFormModelTest {
    private val sent = mutableListOf<FeedbackSubmission>()
    private var answer: suspend () -> FeedbackResult = { FeedbackResult.SENT }
    private var farm: suspend () -> ByteArray? = { byteArrayOf(1) }
    private var usage: UsageSnapshot? = UsageSnapshot(emptyMap(), emptyList())
    private val dependencies = FeedbackDependencies(
        sender = { sent += it; answer() },
        diagnostics = { FeedbackDiagnostics("1", "15", "Pixel") },
        language = { "fr" },
        usage = { usage },
        farmData = { farm() },
    )
    private val saved = SavedStateHandle()
    private val model = FeedbackFormModel(saved)

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun sendsWhatIsWritten() {
        model.open(FeedbackRequest(FeedbackKind.INCORRECT_INFO, "Fish: Squid"))
        assertFalse(model.canSend)
        model.message = "  wrong price \n"
        model.email = " player@example.com "
        model.send(dependencies)
        val one = sent.single()
        assertEquals(listOf("wrong price", "player@example.com", "Fish: Squid", "fr"), listOf(one.message, one.email, one.reportedItem, one.language))
        assertEquals(FeedbackKind.INCORRECT_INFO, one.kind)
        assertEquals(1, one.farmData.size)
        assertEquals(FeedbackFormModel.Phase.SENT, model.phase)
        assertEquals(one.reference, model.sentReference)
        assertTrue(one.reference, Regex("[0-9A-F]{8}-[0-9A-F]{4}").matches(one.reference))
        assertFalse(model.hasUnsentText)
        model.send(dependencies)
        assertEquals("sent once", 1, sent.size)
    }

    @Test
    fun aFailureKeepsTheTextAndARetryKeepsTheReference() {
        model.message = "wrong price"
        for (result in FeedbackResult.entries - FeedbackResult.SENT) {
            answer = { result }
            model.send(dependencies)
            assertEquals(FeedbackFormModel.Phase.FAILED, model.phase)
            assertTrue(model.problem, model.problem!!.endsWith("Your message is still here."))
            assertEquals("wrong price", model.message)
        }
        assertEquals("the same submission", 1, sent.map { it.reference }.toSet().size)
    }

    /** Under the first try's reference a changed text would count as already sent, and the change be lost. */
    @Test
    fun changedTextIsANewSubmission() {
        answer = { FeedbackResult.OFFLINE }
        model.message = "wrong price"
        model.send(dependencies)
        model.message = "wrong price in winter"
        model.send(dependencies)
        assertNotEquals(sent[0].reference, sent[1].reference)
    }

    @Test
    fun theLimitsAndTheAddressAreChecked() {
        model.message = "🦑".repeat(4000)
        assertTrue(model.canSend)
        model.message += "a"
        assertFalse(model.canSend)
        assertEquals("Your message is too long.", model.problem)
        model.message = "a"
        for (bad in listOf("a", "a@b", "a b@c.d", "a@b.c@d.e", "a".repeat(250) + "@b.co")) {
            model.email = bad
            assertFalse(bad, model.canSend)
            assertEquals("Check the email address.", model.problem)
        }
        model.email = "a@b.co"
        assertTrue(model.canSend)
        assertNull(model.problem)
    }

    @Test
    fun farmsThatCannotBeReadHoldNothingBack() {
        model.message = "a"
        farm = { error("disk") }
        usage = null
        model.send(dependencies)
        assertEquals(0, sent.single().farmData.size)
        assertNull(sent.single().usage)
        assertEquals(FeedbackFormModel.Phase.SENT, model.phase)
    }

    /** The process was stopped after a try: the same text, the same reference; a new opening starts empty. */
    @Test
    fun survivesTheProcess() {
        val request = FeedbackRequest(FeedbackKind.IDEA, null)
        model.open(request)
        model.message = "a map"
        answer = { FeedbackResult.OFFLINE }
        model.send(dependencies)

        val restored = FeedbackFormModel(saved)
        restored.open(request)
        assertEquals("a map", restored.message)
        assertEquals(FeedbackKind.IDEA, restored.kind)
        answer = { FeedbackResult.SENT }
        restored.send(dependencies)
        assertEquals(sent[0].reference, sent[1].reference)
        assertEquals(FeedbackFormModel.Phase.SENT, FeedbackFormModel(saved).phase)

        restored.open(FeedbackRequest(FeedbackKind.IDEA, null))
        assertEquals("", restored.message)
        assertEquals(FeedbackFormModel.Phase.EDITING, restored.phase)
    }

    @Test
    fun aClosedFormTakesNoLateAnswer() {
        val late = CompletableDeferred<FeedbackResult>()
        answer = { late.await() }
        model.message = "a"
        model.send(dependencies)
        assertEquals(FeedbackFormModel.Phase.SENDING, model.phase)
        assertFalse(model.canSend)
        model.reset()
        late.complete(FeedbackResult.SENT)
        assertEquals(FeedbackFormModel.Phase.EDITING, model.phase)
        assertNull(model.sentReference)
    }
}
