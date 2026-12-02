package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-265: [StardewRow]'s control slot ([StardewRowControl], iOS `StardewRowCell.accessory`, SVG-174): inside the
 * glass, the row still the one TalkBack stop with the control's custom action after the box's, a touch on the control
 * running the control and not the row, and on its own line under the title at the accessibility text sizes (SVG-150).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class StardewRowControlTest {

    @get:Rule
    val compose = createComposeRule()

    private var opens = 0
    private var toggles = 0
    private var details = 0

    /**
     * The row with the control over the same row without it. [titleOnly] leaves out the box and sprite, so the rows'
     * heights are the title's column's (the layout checks).
     */
    private fun show(control: Boolean = true, fontScale: Float = 1f, titleOnly: Boolean = false) {
        val sprite = if (titleOnly) null else "Parsnip"
        val checked = if (titleOnly) null else false
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                StardewTheme(language = "en") {
                    Column(Modifier.width(400.dp)) {
                        StardewRow(
                            title = "Parsnip",
                            sprite = sprite,
                            isChecked = checked,
                            accessory = StardewRowAccessory.InPlace,
                            onToggle = { toggles++ },
                            onOpen = { opens++ },
                            control = if (control) StardewRowControl.button("Details") { details++ } else null,
                            modifier = Modifier.testTag(WITH),
                        )
                        StardewRow(
                            title = "Parsnip",
                            sprite = sprite,
                            isChecked = checked,
                            accessory = StardewRowAccessory.InPlace,
                            onToggle = {},
                            onOpen = {},
                            modifier = Modifier.testTag(WITHOUT),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun actions(tag: String): List<String> =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    @Test
    fun theRow_staysOneStop_withMarkDoneThenTheControlsAction() {
        show()

        val node = compose.onNodeWithTag(WITH).fetchSemanticsNode()
        assertEquals(listOf("Parsnip"), node.config[SemanticsProperties.ContentDescription])
        assertEquals(Role.Button, node.config[SemanticsProperties.Role])
        assertEquals(listOf(StardewComponentStrings.MARK_DONE, "Details"), actions(WITH))
        assertTrue(node.children.isEmpty())
        // The control's title is drawn, never its own node (the row clears its children's semantics).
        assertTrue(compose.onAllNodesWithText("Details").fetchSemanticsNodes().isEmpty())

        node.config[SemanticsActions.CustomActions].single { it.label == "Details" }.action()
        assertEquals(1, details)
        assertEquals(0, opens)
        assertEquals(0, toggles)
    }

    @Test
    fun byDefault_thereIsNoControl_andNoExtraAction() {
        show(control = false)

        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actions(WITH))
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actions(WITHOUT))
    }

    @Test
    fun aTapOnTheControl_runsTheControl_andATapOnTheTitle_runsTheRow() {
        show()

        compose.onNodeWithTag(WITH).performTouchInput {
            click(Offset(width - (StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx(), centerY))
        }
        compose.waitForIdle()
        assertEquals(1, details)
        assertEquals(0, opens)

        compose.onNodeWithTag(WITH).performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals(1, details)
        assertEquals(1, opens)
        assertEquals(0, toggles)
    }

    @Test
    fun atTheDefaultSize_theControlSitsBesideTheTitle() {
        show(titleOnly = true)

        // Beside the title the 44 dp control adds at most the row's own padding.
        val growth = growth()
        assertTrue("beside: $growth", growth < StardewRowMetric.minimumSide.value)
    }

    @Test
    fun atTheAccessibilitySizes_theControlGoesUnderTheTitle_onItsOwnLine() {
        show(fontScale = LARGE_TEXT_SCALE, titleOnly = true)

        // Under the title: a line of its own, at least the control's 44 dp.
        val growth = growth()
        assertTrue("under: $growth", growth >= StardewRowMetric.minimumSide.value)
    }

    /** How much taller, in dp, the row with the control is than the same row without it. */
    private fun growth(): Float {
        val with = compose.onNodeWithTag(WITH).fetchSemanticsNode().size.height
        val without = compose.onNodeWithTag(WITHOUT).fetchSemanticsNode().size.height
        val density = compose.onNodeWithTag(WITH).fetchSemanticsNode().layoutInfo.density.density
        return (with - without) / density
    }

    private companion object {
        const val WITH = "row_with_control"
        const val WITHOUT = "row_without_control"

        /** Body at 34: past iOS's first accessibility size (AX1, 28), as the catalog's large-text samples. */
        const val LARGE_TEXT_SCALE = 2f
    }
}
