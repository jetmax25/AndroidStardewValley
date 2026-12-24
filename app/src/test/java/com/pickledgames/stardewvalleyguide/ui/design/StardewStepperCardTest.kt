package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.ui.test.performTouchInput
import android.app.Application
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ASV-243: the stepper card is one adjustable TalkBack stop (iOS `PondCapacityCard`, `ExtrasViews.swift:345-376`). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewStepperCardTest {

    @get:Rule
    val compose = createComposeRule()

    private val steps = mutableListOf<Boolean>()

    private fun show(canDecrement: Boolean = true, canIncrement: Boolean = true, repeats: Boolean = false) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewStepperCard(
                    text = "Capacity: 5",
                    name = "Pond capacity",
                    value = "5",
                    canDecrement = canDecrement,
                    canIncrement = canIncrement,
                    onStep = { steps += it },
                    repeats = repeats,
                )
            }
        }
    }

    private fun card() = compose.onNodeWithContentDescription("Pond capacity")

    private fun action(label: String): Boolean =
        card().fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == label }.action()

    @Test
    fun oneNode_namedWithItsValue() {
        show()
        assertEquals(1, compose.onAllNodesWithContentDescription("Pond capacity").fetchSemanticsNodes().size)
        assertEquals("5", card().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test
    fun incrementAction_callsOnStepUp() {
        show()
        assertTrue(action(StardewStepperCard.INCREASE))
        assertTrue(action(StardewStepperCard.DECREASE))
        card().performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        assertEquals(listOf(true, false, true), steps)
    }

    /** ASV-693 18.1.11: a held button repeats; its release adds no step; a tap steps once. */
    @Test
    fun aHeldButtonRepeatsUntilReleased_andATapStepsOnce() {
        show(repeats = true)
        val plus = compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true)
        plus.performClick()
        compose.waitForIdle()
        assertEquals(1, steps.size)

        compose.mainClock.autoAdvance = false
        plus.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(2_000)
        val held = steps.size
        assertTrue("held for two seconds: $held steps", held > 5)
        plus.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(2_000)
        assertEquals(held, steps.size)

        compose.mainClock.autoAdvance = true
        plus.performClick()
        compose.waitForIdle()
        assertEquals(held + 1, steps.size)
    }

    @Test
    fun atTheTopEnd_plusIsDisabled_andIncrementDoesNothing() {
        show(canIncrement = false)
        compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true).assertIsNotEnabled()
        compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true).performClick()
        assertFalse(action(StardewStepperCard.INCREASE))
        card().performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        assertEquals(emptyList<Boolean>(), steps)
        // The other way still works.
        compose.onNodeWithTag(StardewStepperCard.MINUS_TAG, useUnmergedTree = true).performClick()
        assertEquals(listOf(false), steps)
    }
}
