package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * ASV-705: Android gives a page's search field the focus by itself out of touch mode (a dialog over the page has just
 * closed, say). That must not bring up the keyboard; a tap must.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SearchFieldKeyboardTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun keyboardShown(): Boolean = compose.runOnUiThread<Boolean> {
        shadowOf(compose.activity.getSystemService(InputMethodManager::class.java)).isSoftInputVisible
    }

    private fun field() = compose.onNode(hasSetTextAction())

    private val requester = FocusRequester()

    private fun show() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewSearchField("", {}, "Search", Modifier.focusRequester(requester))
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun focusHandedOutOfTouchModeBringsUpNoKeyboard() {
        show()
        compose.runOnUiThread { useTouchMode(compose.activity, touching = false) }
        // As the platform's focus hand-out does: the focus alone, with no tap and no screen reader's action.
        compose.runOnUiThread { requester.requestFocus() }
        compose.waitForIdle()
        field().assertIsFocused()
        assertFalse(keyboardShown())
    }

    @Test
    fun aTapBringsUpTheKeyboard() {
        show()
        compose.runOnUiThread { useTouchMode(compose.activity) }
        field().performClick()
        compose.waitForIdle()
        assertTrue(keyboardShown())
    }
}
