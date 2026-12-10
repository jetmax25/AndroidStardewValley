package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-541: the design system's removable row ([StardewRemovableRow]) on a test host, one row without the swipe (My
 * plantings, iOS `PlantingsView.swift:70-73`) and one with it (the Notes rows, iOS `NotesSwipeToDelete`,
 * `NotesViews.swift:123-169`). Both carry the TalkBack action and the long-press [StardewPopupMenu] named by their
 * `actionName`; only the swipe row shows the button a leftward swipe reveals, tagged by its caller.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class StardewRowMenusTest {

    @get:Rule
    val compose = createComposeRule()

    private val removed = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    private fun showRows() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    TestRow(PLAIN_TITLE, REMOVE, swipe = false, tag = PLAIN_TAG)
                    TestRow(SWIPE_TITLE, DELETE, swipe = true, tag = SWIPE_TAG)
                }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun TestRow(title: String, actionName: String, swipe: Boolean, tag: String) {
        StardewRemovableRow(
            actionName = actionName,
            onRemove = { removed += title },
            swipe = swipe,
            modifier = Modifier.testTag(tag),
            swipeTag = SWIPE_BUTTON_TAG,
        ) { actions ->
            StardewRow(title = title, onOpen = { opened += title }, actions = actions)
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun count(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().size

    @Test
    fun aRemovableRowWithoutSwipe_ignoresASwipe_andWithSwipe_revealsTheButton() {
        showRows()

        // Each row's one TalkBack stop carries its action by name.
        for ((title, name) in listOf(PLAIN_TITLE to REMOVE, SWIPE_TITLE to DELETE)) {
            val node = compose.onNode(hasContentDescription(title, substring = true) and hasClickAction()).fetchSemanticsNode()
            assertEquals(listOf(name), node.config[SemanticsActions.CustomActions].map { it.label })
        }

        // The row without the swipe: a leftward swipe shows no button and removes nothing.
        compose.onNodeWithTag(PLAIN_TAG).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(0, count(hasTestTag(SWIPE_BUTTON_TAG)))
        assertEquals(0, count(hasText(REMOVE)))
        assertEquals(emptyList<String>(), removed)

        // The row with the swipe: the same swipe reveals its named button; its tap removes that row.
        compose.onNodeWithTag(SWIPE_TAG).performTouchInput { swipeLeft() }
        waitFor(hasTestTag(SWIPE_BUTTON_TAG) and hasText(DELETE))
        assertEquals(1, count(hasTestTag(SWIPE_BUTTON_TAG)))
        compose.onNodeWithTag(SWIPE_BUTTON_TAG).performClick()
        compose.waitUntil(TIMEOUT) { removed == listOf(SWIPE_TITLE) }
        compose.waitUntil(TIMEOUT) { count(hasTestTag(SWIPE_BUTTON_TAG)) == 0 }

        // Both rows' long press opens the menu with the given name; choosing it removes that row, opening nothing.
        compose.onNodeWithTag(PLAIN_TAG).performTouchInput { longClick() }
        waitFor(hasText(REMOVE) and hasClickAction())
        compose.onNode(hasText(REMOVE) and hasClickAction()).performClick()
        compose.waitUntil(TIMEOUT) { removed == listOf(SWIPE_TITLE, PLAIN_TITLE) }

        compose.onNodeWithTag(SWIPE_TAG).performTouchInput { longClick() }
        waitFor(hasText(DELETE) and hasClickAction())
        compose.onNode(hasText(DELETE) and hasClickAction()).performClick()
        compose.waitUntil(TIMEOUT) { removed == listOf(SWIPE_TITLE, PLAIN_TITLE, SWIPE_TITLE) }
        assertEquals("a long press opened the row", emptyList<String>(), opened)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val PLAIN_TITLE = "Cauliflower ×1"
        const val SWIPE_TITLE = "Water crops"
        const val REMOVE = "Remove planting"
        const val DELETE = "Delete"
        const val PLAIN_TAG = "test.row.plain"
        const val SWIPE_TAG = "test.row.swipe"
        const val SWIPE_BUTTON_TAG = "test.row.swipeButton"
    }
}
