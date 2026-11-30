package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-209: the menu button opens its options on a tap, marks the chosen one `selected`, calls `onChoose` once with
 * the picked id and closes, and reads to TalkBack as a button named by its title with the value as its state.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewMenuButtonTest {

    @get:Rule
    val compose = createComposeRule()

    private val bundles = listOf("crops" to "Spring Crops Bundle", "forage" to "Spring Foraging Bundle", "sticky" to "Sticky Bundle")

    private fun setUp(
        chosen: String = "forage",
        picks: MutableList<String> = mutableListOf(),
        modifier: Modifier = Modifier,
    ) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                var current by remember { mutableStateOf(chosen) }
                StardewMenuButton(
                    title = "Change",
                    options = bundles.map { (id, name) -> StardewMenuOption(id, name, isChosen = id == current) },
                    value = bundles.first { it.first == current }.second,
                    onChoose = { id ->
                        picks += id
                        current = id
                    },
                    modifier = modifier,
                )
            }
        }
    }

    @Test
    fun aMinimumWidthModifier_widensTheButtonItself() {
        setUp(modifier = Modifier.width(300.dp))
        compose.onNodeWithContentDescription("Change").assertWidthIsEqualTo(300.dp)
    }

    @Test
    fun closed_showsNoOptions() {
        setUp()
        compose.onNodeWithText("Spring Crops Bundle").assertDoesNotExist()
    }

    @Test
    fun tapOpensTheOptions_inOrder_theChosenOneSelected() {
        setUp()
        compose.onNodeWithContentDescription("Change").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Spring Crops Bundle").assertIsNotSelected()
        compose.onNodeWithText("Spring Foraging Bundle").assertIsSelected()
        compose.onNodeWithText("Sticky Bundle").assertIsNotSelected()
        val tops = bundles.map { (_, name) -> compose.onNodeWithText(name).fetchSemanticsNode().boundsInWindow.top }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun pickingAnOption_callsOnChooseOnce_andCloses() {
        val picks = mutableListOf<String>()
        setUp(picks = picks)
        compose.onNodeWithContentDescription("Change").performClick()
        compose.onNodeWithText("Sticky Bundle").performClick()
        compose.waitForIdle()
        assertEquals(listOf("sticky"), picks)
        compose.onNodeWithText("Sticky Bundle").assertDoesNotExist()
        compose.onNodeWithContentDescription("Change")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Sticky Bundle"))
    }

    @Test
    fun talkBack_buttonNamedChange_withTheValueAsState() {
        setUp()
        compose.onNodeWithContentDescription("Change")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Spring Foraging Bundle"))
            .assert(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.OnClick))
    }
}
