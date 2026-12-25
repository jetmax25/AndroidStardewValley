package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.activity.ComponentDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** [StardewAlert] (ASV-687, BACKLOG 15.7). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class StardewAlertTest {

    @get:Rule
    val compose = createComposeRule()

    private var up by mutableStateOf(true)
    private val taps = mutableListOf<String>()

    private fun show(title: String = TITLE, message: String = MESSAGE, second: String = "Go") {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                if (up) {
                    StardewAlert(
                        title = title,
                        message = message,
                        actions = listOf(
                            StardewAlertAction(second) { taps += "go" },
                            StardewAlertAction(CANCEL, isCancel = true) { up = false },
                        ),
                        onDismissRequest = {
                            taps += "dismiss"
                            up = false
                        },
                        modifier = Modifier.testTag(CARD),
                    )
                }
            }
        }
    }

    @Test
    fun aTapOutsideTheCardKeepsItOpen() {
        show()
        compose.onNodeWithText(TITLE).assertIsDisplayed()

        compose.runOnUiThread { tapOutsideTheDialog() }
        compose.waitForIdle()
        // And on the scrim, inside the dialog's window.
        compose.onNode(isDialog()).performTouchInput { click(Offset(2f, 2f)) }
        compose.waitForIdle()

        compose.onNodeWithTag(CARD).assertIsDisplayed()
        assertEquals(emptyList<String>(), taps)
    }

    @Test
    fun systemBackAsksToDismiss() {
        show()
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        compose.runOnUiThread { dialog.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertEquals(listOf("dismiss"), taps)
    }

    /** TalkBack: the pane is named by the title, and the title and message are one stop. */
    @Test
    fun talkBackReadsTheTitleWithTheMessage() {
        show()
        compose.onNodeWithTag(CARD)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, TITLE))
        val stop = compose.onNodeWithText(TITLE).fetchSemanticsNode().config
        assertEquals(listOf(TITLE, MESSAGE), stop.getOrNull(SemanticsProperties.Text)?.map { it.text })
    }

    /** Two short titles: one row, the cancel one leading though it is given last, as iOS's alert. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun twoActionsSitSideBySideWithCancelLeading() {
        show()
        val go = compose.onNodeWithText("Go").getBoundsInRoot()
        val cancel = compose.onNodeWithText(CANCEL).getBoundsInRoot()
        val card = compose.onNodeWithTag(CARD).getBoundsInRoot()
        assertEquals("not one row", cancel.top, go.top)
        assertTrue("Cancel does not lead: $cancel $go", cancel.right <= go.left)
        assertEquals(card.left, cancel.left)
        assertEquals(card.right, go.right)
        for (bounds in listOf(go, cancel)) assertTrue("under 48 dp: ${bounds.height}", bounds.height >= 48.dp)
        compose.onNodeWithText(CANCEL).performClick()
        compose.onNodeWithText(TITLE).assertDoesNotExist()
    }

    /** A title too long for half the card: stacked, the cancel one last. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun twoActionsStackWhenATitleDoesNotFitHalfTheCard() {
        show(second = "Einstellungen jetzt zurücksetzen")
        val long = compose.onNodeWithText("Einstellungen jetzt zurücksetzen").getBoundsInRoot()
        val cancel = compose.onNodeWithText(CANCEL).getBoundsInRoot()
        assertTrue("not stacked with Cancel last: $long $cancel", long.bottom <= cancel.top)
        assertEquals(long.width, cancel.width)
        for (bounds in listOf(long, cancel)) assertTrue("under 48 dp: ${bounds.height}", bounds.height >= 48.dp)
    }

    /** Long German text at twice the font size on a short screen: the card stays on screen and scrolls to its end. */
    @Test
    @Config(qualifiers = "w320dp-h420dp", fontScale = 2f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aTallAlertScrollsInsteadOfClipping() {
        show(GERMAN_TITLE, GERMAN_MESSAGE.repeat(3))
        val card = compose.onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        assertTrue("the card leaves the screen: $card", card.top >= 0.dp && card.bottom <= 420.dp)
        compose.onNodeWithText(CANCEL).performScrollTo().assertIsDisplayed()
        assertTrue(compose.onNodeWithText(CANCEL).getBoundsInRoot().height >= 48.dp)
        compose.onNodeWithText(CANCEL).performClick()
        compose.onNodeWithText(GERMAN_TITLE).assertDoesNotExist()
    }

    private companion object {
        const val CARD = "alert"
        const val TITLE = "Title"
        const val MESSAGE = "The message."
        const val CANCEL = "Cancel"
        const val GERMAN_TITLE = "Datenschutzeinstellungen nicht verfügbar"
        const val GERMAN_MESSAGE =
            "Die Datenschutzoptionen konnten nicht geöffnet werden. Bitte überprüfe deine Internetverbindung. "
    }
}
