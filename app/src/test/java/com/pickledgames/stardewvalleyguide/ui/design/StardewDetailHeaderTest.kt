package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-345: the detail header's badge (iOS `StardewDetailHeader.Badge`, SVG-170): an image after the name
 * with a label of its own, read after the name and before the line; with no badge the header is as before.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The catalog shot's width, where "Abigail" and the heart fit on one line (a narrower plate wraps the name, as iOS does).
@Config(application = Application::class, sdk = [35], qualifiers = "w420dp-h800dp-xhdpi")
class StardewDetailHeaderTest {

    @get:Rule
    val compose = createComposeRule()

    private val heart = StardewDetailBadge(StardewHeartMeter.HEART_ICON, LABEL)
    private var badge by mutableStateOf<StardewDetailBadge?>(null)

    private fun show(initial: StardewDetailBadge?) {
        badge = initial
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewDetailHeader("Abigail", StardewDetailArt.Portrait("Abigail"), line = "Fall 13", lineIcon = "Fall", badge = badge)
            }
        }
        compose.waitForIdle()
    }

    private fun name(): SemanticsNode = compose.onNode(hasText("Abigail") and isHeading()).fetchSemanticsNode()

    private fun line(): SemanticsNode = compose.onNode(hasText("Fall 13")).fetchSemanticsNode()

    /** Every text or label in TalkBack's order (the unmerged tree, depth first). */
    private fun spokenOrder(): List<String> {
        val out = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.Text)?.let { texts -> out += texts.joinToString { it.text } }
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.let { out += it }
            node.children.forEach(::walk)
        }
        walk(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return out
    }

    @Test
    fun withABadge_theHeartFollowsTheName_onItsLine_andIsAnnouncedCanBeMarried() {
        show(heart)
        val badges = compose.onAllNodesWithContentDescription(LABEL).fetchSemanticsNodes()
        assertEquals(1, badges.size)
        val node = badges.single()
        assertEquals(Role.Image, node.config.getOrNull(SemanticsProperties.Role))
        val name = name().boundsInRoot
        val drawn = node.boundsInRoot
        // After the name, on its line: it starts right of the name and its centre is within the name's height.
        assertTrue("badge $drawn not after the name $name", drawn.left >= name.right)
        assertTrue("badge $drawn not on the name's line $name", drawn.center.y in name.top..name.bottom)
        assertTrue(drawn.width > 0f && drawn.width == drawn.height)
        // Read as iOS's `accessibilityElements`: the name, the badge, then the line.
        assertEquals(listOf("Abigail", LABEL, "Fall 13"), spokenOrder())
    }

    @Test
    fun withoutABadge_nothingIsAnnounced() {
        show(null)
        assertEquals(0, compose.onAllNodesWithContentDescription(LABEL).fetchSemanticsNodes().size)
        assertEquals(listOf("Abigail", "Fall 13"), spokenOrder())
    }

    /**
     * The badge sits in the name's row, so the name and the line keep their leading edge and size. (The name's
     * row is as tall as the taller of the name and the badge, as iOS's centred `nameRow`; the plate is centred
     * on the frame, so the text may shift a pixel or two vertically.)
     */
    @Test
    fun theBadge_keepsTheNameAndTheLineAtTheirLeadingEdge_andSize() {
        show(null)
        val plainName = name().boundsInRoot
        val plainLine = line().boundsInRoot
        badge = heart
        compose.waitForIdle()
        val name = name().boundsInRoot
        val line = line().boundsInRoot
        assertEquals(plainName.left, name.left)
        assertEquals(plainName.size, name.size)
        assertEquals(plainLine.left, line.left)
        assertEquals(plainLine.size, line.size)
    }

    private companion object {
        const val LABEL = "Can be married"
    }
}
