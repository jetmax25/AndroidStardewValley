package com.pickledgames.stardewvalleyguide.ui.extras

import android.app.Application
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.pickledgames.stardewvalleyguide.extras.ExtrasItemGroup
import com.pickledgames.stardewvalleyguide.extras.ExtrasItemLine
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-259: [ExtrasItemGroupView]'s plank and lines: an item line is a button calling `open`; a text line is static. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class ExtrasItemGroupTest {

    @get:Rule
    val compose = createComposeRule()

    private val item = ExtrasItemLine(id = "coral", title = "Coral ×3", subtitle = "Any one", itemId = "(O)393")
    private val text = ExtrasItemLine(id = "any-fish", title = "Any fish", subtitle = null, itemId = null)
    private val group = ExtrasItemGroup(id = "slot-1", title = "Bring one", lines = listOf(item, text))
    private val opened = mutableListOf<ExtrasItemLine>()

    private fun show() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ExtrasItemGroupView(group, tagPrefix = PREFIX, open = { opened += it })
            }
        }
        compose.waitForIdle()
    }

    private fun tag(line: ExtrasItemLine) = ExtrasItemGroupMetric.lineTag(PREFIX, line)

    @Test
    fun thePlankShowsTheGroupsTitle_andTheLinesAreTaggedByPrefixAndId() {
        show()
        assertTrue(compose.onAllNodes(hasContentDescription("Bring one")).fetchSemanticsNodes().isNotEmpty())
        assertEquals("extras.request.coral", tag(item))
        compose.onNodeWithTag(tag(item))
        compose.onNodeWithTag(tag(text))
    }

    @Test
    fun aLineWithAnItem_isAButtonThatCallsOpen() {
        show()
        val node = compose.onNodeWithTag(tag(item))
        node.assertHasClickAction()
        assertEquals(Role.Button, node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        node.performClick()
        assertEquals(listOf(item), opened)
    }

    @Test
    fun aLineWithoutAnItem_hasNoClickAction() {
        show()
        val node = compose.onNodeWithTag(tag(text))
        node.assertHasNoClickAction()
        assertNull(node.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick))
        assertTrue(opened.isEmpty())
    }

    private companion object {
        const val PREFIX = "extras.request"
    }
}
