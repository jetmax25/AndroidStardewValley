package com.pickledgames.stardewvalleyguide.ui.design

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.window.Dialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo

/** [StardewTextField] (ASV-687, BACKLOG 15.31, 15.32, 11.2.1). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class StardewTextFieldTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var text by mutableStateOf("20")

    private fun field() = compose.onNodeWithTag(FIELD)

    private fun selection(): TextRange = field().fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]

    private fun shown(): String = field().fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun show(filter: (String) -> String = { it }) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewTextField(text, { text = filter(it) }, placeholder = "0", modifier = Modifier.testTag(FIELD))
            }
        }
    }

    @Test
    fun typingInTheMiddleKeepsTheCursor() {
        text = "1234"
        show()
        field().performClick()
        field().performTextInputSelection(TextRange(2))
        field().performTextInput("9")
        assertEquals("12934", text)
        assertEquals(TextRange(3), selection())
        field().performTextInput("8")
        assertEquals("129834", text)
        assertEquals(TextRange(4), selection())
    }

    @Test
    fun aTextTheCallerSetsPutsTheCursorAtItsEnd() {
        show()
        field().performClick()
        field().performTextInputSelection(TextRange(0))
        compose.runOnIdle { text = "121" }
        compose.waitForIdle()
        assertEquals("121", shown())
        assertEquals(TextRange(3), selection())
    }

    /**
     * A keyboard's composing text (a word still being written) stays composing while the caller echoes it back: the next
     * one replaces it. Driven through the field's own input connection.
     */
    @Test
    fun composingTextSurvivesTheCallersEcho() {
        text = ""
        show()
        field().performClick()
        compose.waitForIdle()
        val connection = compose.runOnIdle {
            fun editor(view: View): View? = when {
                view.onCheckIsTextEditor() && view.hasFocus() -> view
                view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { editor(view.getChildAt(it)) }
                else -> null
            }
            checkNotNull(editor(compose.activity.window.decorView)).onCreateInputConnection(EditorInfo())!!
        }
        compose.runOnIdle { connection.setComposingText("ab", 1) }
        compose.waitForIdle()
        assertEquals("ab", text)
        compose.runOnIdle { connection.setComposingText("abc", 1) }
        compose.waitForIdle()
        assertEquals("abc", text)
        assertEquals("abc", shown())
    }

    /** A caller's filter decides what the field shows; an edit it drops leaves the field as it was. */
    @Test
    fun anEditTheCallerDoesNotTakeIsNotShown() {
        text = "12"
        show(filter = { new -> new.filter(Char::isDigit).take(3) })
        field().performClick()
        field().performTextInputSelection(TextRange(2))
        field().performTextInput("a")
        assertEquals("12", shown())
        field().performTextInput("3")
        assertEquals("123", shown())
        field().performTextInput("4")
        assertEquals("123", shown())
        assertEquals("123", text)
    }

    /**
     * In a dialog, as the prompts: focused on open, and not again after a restore. The keyboard itself is not asserted:
     * Compose's test rule stands in for the input method.
     */
    @Test
    fun focusOnOpenFocusesOnceAndNotAfterARestore() {
        useTouchMode()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                var typed by rememberSaveable { mutableStateOf("20") }
                val focus = rememberStardewFocusOnOpen()
                Dialog(onDismissRequest = {}) {
                    Column {
                        Text("Prompt")
                        StardewTextField(typed, { typed = it }, placeholder = "0", focusOnOpen = focus, modifier = Modifier.testTag(FIELD))
                    }
                }
            }
        }
        compose.waitForIdle()
        field().assertIsFocused()
        assertEquals("the cursor is not at the end", TextRange(2), selection())

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        field().assertIsNotFocused()
    }

    private companion object {
        const val FIELD = "field"
    }
}
