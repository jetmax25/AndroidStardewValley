package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-166: the hearts stepper's range ("not set", then 0…cap; iOS `stepperRange`, `setStepper`),
 * its words ("Hearts: 4 of 10", "Hearts: not set") and the heart meter's spoken text (iOS
 * `FriendshipRows.swift:60-62`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewHeartsStepperTest {

    @get:Rule
    val compose = createComposeRule()

    private var hearts by mutableStateOf<Int?>(null)

    private fun show(start: Int?, cap: Int = StardewHeartMeter.CAP) {
        hearts = start
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewHeartsStepper(hearts, cap, StardewHeartsStepper.name("Abigail"), onChange = { hearts = it })
            }
        }
    }

    private fun plus() = compose.onNodeWithTag(StardewHeartsStepper.PLUS_TAG, useUnmergedTree = true).performClick()
    private fun minus() = compose.onNodeWithTag(StardewHeartsStepper.MINUS_TAG, useUnmergedTree = true).performClick()

    /** The card's value as TalkBack reads it: "4 of 10", "not set". */
    private fun spokenValue(): String? =
        compose.onNodeWithContentDescription("Hearts with Abigail").fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun fromNotSet_plusGivesZero() {
        show(null)
        assertEquals("not set", spokenValue())
        plus()
        assertEquals(0, hearts)
        assertEquals("0 of 10", spokenValue())
    }

    @Test
    fun minusAtZero_givesNotSet_andMinusAtNotSetStays() {
        show(0)
        minus()
        assertNull(hearts)
        assertEquals("not set", spokenValue())
        minus()
        assertNull(hearts)
    }

    @Test
    fun plusStopsAtTheCap() {
        show(9)
        plus()
        assertEquals(10, hearts)
        plus()
        assertEquals(10, hearts)
        assertEquals("10 of 10", spokenValue())
    }

    @Test
    fun plusStopsAtThePartnerCap() {
        show(13, cap = StardewHeartMeter.PARTNER_CAP)
        plus()
        plus()
        assertEquals(14, hearts)
    }

    @Test
    fun theRangeRules() {
        assertEquals(0, StardewHeartsStepper.increment(null, 10))
        assertNull(StardewHeartsStepper.decrement(0, 10))
        assertNull(StardewHeartsStepper.decrement(null, 10))
        assertEquals(10, StardewHeartsStepper.increment(10, 10))
        assertEquals(14, StardewHeartsStepper.increment(13, 14))
        assertEquals("Hearts: 4 of 10", StardewHeartsStepper.text(4, 10))
        assertEquals("Hearts: not set", StardewHeartsStepper.text(null, 10))
    }

    @Test
    fun talkBackHearsOneAdjustableCard() {
        show(4)
        val card = compose.onNodeWithContentDescription("Hearts with Abigail")
        val config = card.fetchSemanticsNode().config
        assertEquals("4 of 10", config.getOrNull(SemanticsProperties.StateDescription))
        assertEquals(-1f..10f, config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.range)
        card.performSemanticsAction(SemanticsActions.SetProgress) { it(-1f) }
        assertNull(hearts)
        card.performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
        assertEquals(7, hearts)
    }

    @Test
    fun theHeartMeterSaysItsHearts() {
        assertEquals("6 of 10 hearts", StardewHeartMeter.spoken(6, 10))
        assertEquals("Hearts not set", StardewHeartMeter.spoken(null, 10))
        assertEquals("12/14", StardewHeartMeter.figure(12, 14))
        assertEquals("Not set", StardewHeartMeter.figure(null, 10))
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                androidx.compose.foundation.layout.Column {
                    StardewHeartMeter(6, 10)
                    StardewHeartMeter(null, 14)
                }
            }
        }
        compose.onNodeWithContentDescription("6 of 10 hearts").assertExists()
        compose.onNodeWithContentDescription("Hearts not set").assertExists()
    }
}
