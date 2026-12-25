package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-689 (BACKLOG 15.28): a finger that moved past touch slop on a [StardewRow] opens and toggles nothing when it
 * lifts, while a shaky tap, a keyboard press, an accessibility click and the list's own scrolling still work.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class StardewRowSwipeTest {

    @get:Rule
    val compose = createComposeRule()

    private var opens = 0
    private var toggles = 0
    private var slop = 0f
    private lateinit var inputModes: InputModeManager
    private val list = LazyListState()

    private fun show() {
        compose.setContent {
            inputModes = LocalInputModeManager.current
            slop = androidx.compose.ui.platform.LocalViewConfiguration.current.touchSlop
            StardewTheme(language = "en") {
                LazyColumn(state = list, modifier = Modifier.width(400.dp).height(200.dp)) {
                    items(20) { index ->
                        StardewRow(
                            title = "Row $index",
                            isChecked = false,
                            onToggle = { toggles++ },
                            onOpen = { opens++ },
                            modifier = Modifier.testTag("row$index"),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun touch(tag: String = "row0", block: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag(tag).performTouchInput(block)
        compose.waitForIdle()
    }

    /** Down at the row's middle, through [moves] from there, and up: inside the row throughout. */
    private fun TouchInjectionScope.drag(moves: List<Offset>) {
        down(center)
        moves.forEach { moveTo(center + it) }
        up()
    }

    @Test
    fun aHorizontalSwipeThatEndsOnTheRow_doesNotOpenIt_andTheNextTapDoes() {
        show()

        touch { drag(listOf(Offset(slop * 3, 0f))) }
        touch { drag(listOf(Offset(-slop * 3, 0f))) }
        assertEquals(0, opens)

        touch { click() }
        assertEquals(1, opens)
    }

    /** Outside a scrolling parent nothing else takes the drag, so only the row can drop the tap. */
    @Test
    fun aVerticalDragOnARowThatNothingScrolls_doesNotOpenIt() {
        compose.setContent {
            StardewTheme(language = "en") {
                StardewRow(title = "Row", onOpen = { opens++ }, modifier = Modifier.width(400.dp).testTag("row0"))
            }
        }
        compose.waitForIdle()

        touch { drag(listOf(Offset(0f, height * 0.4f))) }

        assertEquals(0, opens)
    }

    /** Content that loads above a row moves it under a still finger: the finger did not move, so the tap holds. */
    @Test
    fun aRowThatMovesUnderAStillFinger_stillOpens() {
        var above by mutableStateOf(0.dp)
        compose.setContent {
            StardewTheme(language = "en") {
                Column(Modifier.width(400.dp)) {
                    Spacer(Modifier.height(above))
                    StardewRow(title = "Row", onOpen = { opens++ }, modifier = Modifier.testTag("row0"))
                }
            }
        }
        compose.waitForIdle()

        touch { down(center) }
        compose.runOnIdle { above = 20.dp }
        compose.waitForIdle()
        touch { up() }

        assertEquals(1, opens)
    }

    @Test
    fun aDragThatReturnsToItsStart_doesNotOpenIt() {
        show()

        touch { drag(listOf(Offset(slop * 4, 0f), Offset.Zero)) }

        assertEquals(0, opens)
    }

    @Test
    fun aShakyTapWithinSlop_opensIt() {
        show()

        touch { drag(listOf(Offset(slop * 0.6f, 0f), Offset(0f, slop * 0.6f))) }

        assertEquals(1, opens)
    }

    @Test
    fun aSwipeThatEndsOnTheBox_doesNotToggleIt_andATapDoes() {
        show()

        // The box is 44 dp at the row's leading end.
        fun TouchInjectionScope.onBox() = Offset(28.dp.toPx(), centerY)
        touch {
            down(onBox())
            moveBy(Offset(slop * 1.5f, 0f))
            up()
        }
        assertEquals(0, toggles)

        touch { click(onBox()) }
        assertEquals(1, toggles)
        assertEquals(0, opens)
    }

    @Test
    fun aSwipeUpOnARow_stillScrollsTheList() {
        show()

        touch("row2") { swipeUpBy(height * 2f) }

        assertTrue("the list did not scroll", list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)
        assertEquals(0, opens)
    }

    private fun TouchInjectionScope.swipeUpBy(distance: Float) {
        down(center)
        repeat(5) { moveBy(Offset(0f, -distance / 5)) }
        up()
    }

    @Test
    fun afterASwipe_theAccessibilityClickAndTheKeyboardStillOpen() {
        show()
        touch { drag(listOf(Offset(slop * 3, 0f))) }

        compose.onNodeWithTag("row0").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, opens)

        compose.runOnIdle { inputModes.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag("row0").requestFocus()
        compose.onNodeWithTag("row0").performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        assertEquals(2, opens)
    }
}
