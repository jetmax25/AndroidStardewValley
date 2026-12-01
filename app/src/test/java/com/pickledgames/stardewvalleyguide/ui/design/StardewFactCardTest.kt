package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ASV-243: the fact card is one TalkBack stop (iOS `QuestsFactCard`, `QuestsViews.swift:16-35`). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewFactCardTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(lines: List<String>, spokenLabel: String? = null) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewFactCard(lines, spokenLabel = spokenLabel)
            }
        }
    }

    @Test
    fun threeLines_areOneNodeLabelledByTheLinesJoined() {
        show(listOf("a", "b", "c"))
        assertEquals(1, compose.onAllNodesWithContentDescription("a, b, c").fetchSemanticsNodes().size)
        // The lines are not separate stops: no node in the merged tree carries a line's text.
        assertEquals(0, compose.onAllNodesWithText("a").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("b").fetchSemanticsNodes().size)
    }

    @Test
    fun spokenLabel_winsWhenSet() {
        show(listOf("a", "b", "c"), spokenLabel = "Three facts")
        compose.onNodeWithContentDescription("Three facts").assertExists()
        assertEquals(0, compose.onAllNodesWithContentDescription("a, b, c").fetchSemanticsNodes().size)
    }
}
