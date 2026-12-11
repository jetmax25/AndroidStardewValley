package com.pickledgames.stardewvalleyguide.ui.island

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandCounter
import com.pickledgames.stardewvalleyguide.island.IslandFixtures
import com.pickledgames.stardewvalleyguide.island.IslandSnapshot
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.island.WalnutAction
import com.pickledgames.stardewvalleyguide.island.WalnutRow
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.StardewCheckbox
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-585: the walnut row, its controls, the chips and the counter card as drawn, iOS `IslandScreenTests`
 * (`Packages/IslandFeature/Tests/IslandFeatureTests/IslandScreenTests.swift` at `034ccf35`: `:102`, `:117`, `:151`, `:219`
 * (walnut half), `:242`). iOS's accessibility elements are read here as the semantics nodes that carry a label or an
 * action; iOS's 44 pt targets are asserted at 48 dp, the Android minimum touch target. iOS's Voice Control input
 * labels have no Android API (sprint-7b README "Deferred").
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w420dp-h3000dp-mdpi")
class WalnutRowTest {

    @get:Rule
    val compose = createComposeRule()

    /** What the one composition hosts; a test hosts several views in turn (content is set once per test). */
    private class Hosted(val width: Dp, val fontScale: Float, val content: @Composable () -> Unit)

    private var hosted by mutableStateOf<Hosted?>(null)

    private fun host(width: Dp = HOST_WIDTH, fontScale: Float = 1f, content: @Composable () -> Unit) {
        val first = hosted == null
        hosted = Hosted(width, fontScale, content)
        if (first) {
            compose.setContent {
                val shown = hosted ?: return@setContent
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = shown.fontScale)) {
                    StardewTheme(darkTheme = false, language = "en") {
                        // Keyed so each hosted view starts from its own state.
                        key(shown) { Box(Modifier.width(shown.width).testTag(HOST)) { shown.content() } }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** iOS `elements(under:)`: every node, in drawn order, that TalkBack would stop on or that acts. */
    private fun elements(): List<SemanticsNode> {
        val found = mutableListOf<SemanticsNode>()
        fun walk(node: SemanticsNode) {
            val config = node.config
            val named = config.getOrNull(SemanticsProperties.ContentDescription) != null ||
                config.getOrNull(SemanticsProperties.Text) != null
            if (named || config.getOrNull(SemanticsActions.OnClick) != null) found += node
            node.children.forEach(::walk)
        }
        compose.onNodeWithTag(HOST).fetchSemanticsNode().children.forEach(::walk)
        return found
    }

    private fun SemanticsNode.label(): String =
        config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(", ")
            ?: config.getOrNull(SemanticsProperties.Text)?.joinToString(", ") { it.text }
            ?: ""

    private fun SemanticsNode.actions(): List<String> =
        config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun SemanticsNode.activate(): Boolean = config[SemanticsActions.OnClick].action?.invoke() ?: false

    /** The node's laid-out bounds in the root, unclipped by its parents (iOS `sizeThatFits`: what the view asks for). */
    private fun SemanticsNode.unclipped(): Rect = Rect(positionInRoot, size.toSize())

    private fun Float.toDp(): Float = this / compose.onRoot().fetchSemanticsNode().layoutInfo.density.density

    /** The counter card, drawn: Qi's Walnut Room says "Unlocked" at 100, not before. */
    @Test
    fun theCounterCardDrawsQisRoomStates() {
        host { IslandCounterCard(IslandCounter(found = 99, spent = 11, total = 130)) }
        assertEquals(
            listOf("Found 99 of 130 walnuts", "Spent 11 · Available 88", "Qi's Walnut Room: 99 / 100"),
            elements().map { it.label() },
        )
        // The Qi line and its bar are one node carrying the bar's progress.
        val qi = elements().last()
        assertEquals(0.99f, qi.config[SemanticsProperties.ProgressBarRangeInfo].current, 0.001f)
        host { IslandCounterCard(IslandCounter(found = 100, spent = 0, total = 130)) }
        assertEquals("Qi's Walnut Room: Unlocked", elements().last().label())
    }

    /** Beyond iOS's cases (review of #358): a found row is selected, reads "Done" and offers "Mark not done". */
    @Test
    fun aFoundRowIsSelectedAndOffersMarkNotDone() {
        host { WalnutRowView(WalnutRowFixtures.row("shrine").copy(isFound = true), toggle = {}, perform = {}) }
        val element = elements().single()
        assertEquals(true, element.config.getOrNull(SemanticsProperties.Selected))
        assertEquals("Done", element.config[SemanticsProperties.StateDescription])
        assertEquals("Mark not done", element.actions().first())
    }

    /** Beyond iOS's cases (review of #358): a touch on the drawn box ticks the row (the box keeps its own tap). */
    @Test
    fun tappingTheBoxInAWalnutRowTicksIt() {
        var toggles = 0
        host { WalnutRowView(WalnutRowFixtures.row("shrine"), toggle = { toggles++ }, perform = {}) }
        compose.onNodeWithTag(walnutRowTag("shrine")).performTouchInput {
            // The box's centre: the row's gap and padding, then half the 44 dp box.
            val inset = StardewSpace.xs + IslandMetric.target / 2
            click(Offset(inset.toPx(), (1.dp + inset).toPx()))
        }
        compose.waitForIdle()
        assertEquals("the box's tap did not tick the row", 1, toggles)
    }

    /** Beyond iOS's cases (review of #358): chips that do not fit on one line wrap onto the next. */
    @Test
    fun chipsThatDoNotFitWrapOntoTheNextLine() {
        host(width = 150.dp) {
            IslandFlow {
                IslandChip("Banana") {}
                IslandChip("Mango") {}
            }
        }
        val (first, second) = elements().map { it.unclipped() }
        assertTrue("the second chip is not on a new line: $first $second", second.top >= first.bottom)
        assertTrue("the second chip does not start its line: $second", second.left == 0f)
    }

    /**
     * AC4: a walnut row with item chips is one stop whose custom actions are the box's, "Reveal solution" and
     * "Open <item>" per chip; each acts.
     */
    @Test
    fun aWalnutRowWithChipsIsOneStopNamingRevealAndEachChip() {
        val row = WalnutRowFixtures.row("shrine")
        var toggles = 0
        val performed = mutableListOf<WalnutAction>()
        host { WalnutRowView(row, toggle = { toggles++ }, perform = { performed += it }) }
        val found = elements()
        assertEquals("the row is not one stop: ${found.map { it.label() }}", 1, found.size)
        val element = found.single()
        assertEquals(row.accessibilityLabel, element.label())
        assertEquals("Not done", element.config[SemanticsProperties.StateDescription])
        assertEquals(Role.Button, element.config[SemanticsProperties.Role])
        val actions = element.config[SemanticsActions.CustomActions]
        assertEquals(listOf("Mark done", "Reveal solution", "Open Banana", "Open Mango"), actions.map { it.label })
        actions.forEach { it.action() }
        assertEquals("Mark done did not tick the box", 1, toggles)
        assertEquals(
            listOf(WalnutAction.Reveal, WalnutAction.Open(IslandFixtures.BANANA), WalnutAction.Open(IslandFixtures.MANGO)),
            performed,
        )
        assertTrue(element.activate())
        assertEquals("activating the row did not tick the box", 2, toggles)

        // Revealed: no "Reveal solution" action; the solution is in the label.
        val revealed = WalnutRowFixtures.row("shrine", revealed = setOf("shrine"))
        host { WalnutRowView(revealed, toggle = {}, perform = {}) }
        val shown = elements().single()
        assertEquals(listOf("Mark done", "Open Banana", "Open Mango"), shown.actions())
        assertTrue(shown.label().contains("Solution: Set a Banana on the altar."))
    }

    /** Every control drawn for touch is a button with its visible text, and acts; the solution replaces "Reveal solution". */
    @Test
    fun everyDrawnControlIsAButtonThatActs() {
        val row = WalnutRowFixtures.row("shrine")
        val performed = mutableListOf<WalnutAction>()
        host { WalnutControls(row, perform = { performed += it }) }
        val found = elements()
        assertEquals(listOf("Reveal solution", "Banana", "Mango"), found.map { it.label() })
        assertTrue(found.all { it.config.getOrNull(SemanticsProperties.Role) == Role.Button })
        found.forEach { it.activate() }
        assertEquals(
            listOf(WalnutAction.Reveal, WalnutAction.Open(IslandFixtures.BANANA), WalnutAction.Open(IslandFixtures.MANGO)),
            performed,
        )

        val shown = WalnutRowFixtures.row("shrine", showsAll = true)
        host { WalnutControls(shown, perform = {}) }
        assertEquals(listOf("Set a Banana on the altar.", "Banana", "Mango"), elements().map { it.label() })
    }

    /**
     * The walnut half of iOS's 44 pt case (the parrot row is ASV-587's): the chips, the box and the row are laid out at
     * least 44 dp each way (iOS's size) and touch at least 48 dp each way (the Android minimum touch target, which
     * Compose's tap expansion gives the 44 dp box).
     */
    @Test
    fun theChipsBoxesAndRowsAre44PointTargets() {
        val row = WalnutRowFixtures.state().rows.first()
        val views: List<@Composable () -> Unit> = listOf(
            { IslandChip("Banana") {} },
            { IslandChip("Reveal solution") {} },
            { StardewCheckbox("Altar wants fruit.", isChecked = false, onToggle = {}) },
            { WalnutRowView(row, toggle = {}, perform = {}) },
        )
        views.forEachIndexed { index, view ->
            host(width = 400.dp) { view() }
            val node = elements().first()
            val laidOut = node.unclipped()
            assertTrue("view $index is laid out ${laidOut.height.toDp()} dp tall", laidOut.height.toDp() >= IOS_TARGET)
            assertTrue("view $index is laid out ${laidOut.width.toDp()} dp wide", laidOut.width.toDp() >= IOS_TARGET)
            val bounds = node.touchBoundsInRoot
            assertTrue("view $index is ${bounds.height.toDp()} dp tall", bounds.height.toDp() >= ANDROID_TARGET)
            assertTrue("view $index is ${bounds.width.toDp()} dp wide", bounds.width.toDp() >= ANDROID_TARGET)
        }
    }

    /**
     * SVG-498: the shipped golden-coconut row (unrevealed: "Reveal solution" and the "Golden Coconut" chip) at font scale
     * 2.0 in a 402 dp wide host (iOS AX5 on a 402 pt screen): it fits the width and its title wraps instead of being cut;
     * the chips alone, offered the row's text column, each fit inside it. Beyond iOS (whose column is wide enough here
     * for "Golden Coconut" on one line): offered a narrower line, the chip wraps inside it instead of running past it.
     */
    @Test
    fun atTheLargestTextSizeAWalnutRowWithChipsFitsTheScreen() {
        val guideData = GuideDataTestFiles.guideData()
        val (tables, items) = runBlocking { IslandTables.of(guideData) to guideData.itemGraph() }
        val row = WalnutRowFixtures.state(tables, itemName = { items.item(it)?.name ?: it }).rows
            .first { it.id == "golden-coconut" }
        assertFalse(row.isRevealed)
        assertEquals(listOf("Golden Coconut"), row.chips.map { it.name })

        fun fitted(fontScale: Float): SemanticsNode {
            host(width = SCREEN_WIDTH, fontScale = fontScale) { WalnutRowView(row, toggle = {}, perform = {}) }
            return compose.onNodeWithTag(walnutRowTag(row.id)).fetchSemanticsNode()
        }
        val large = fitted(1f).unclipped()
        val largestNode = fitted(LARGEST_FONT_SCALE)
        val largest = largestNode.unclipped()
        assertTrue("the font scale did not reach the row: $large $largest", largest.height > large.height)
        assertTrue("the row starts off the screen: ${largest.left}", largest.left >= 0f)
        // Ported from iOS for parity, but it cannot fail here: the row fills a 402 dp Box, so its laid-out width is the
        // Box's. The guards that do fail on an overflowing part are the chip checks below.
        assertTrue("the row is wider than the screen: ${largest.right.toDp()} dp", largest.right.toDp() <= SCREEN_WIDTH.value + 0.5f)
        assertTrue("the title did not wrap", largestNode.config[WalnutRowTitleLines] > 1)

        // The chips alone, as the row offers them its text column: each wraps inside it.
        val column = SCREEN_WIDTH - 120.dp
        host(width = column, fontScale = LARGEST_FONT_SCALE) { WalnutControls(row, perform = {}) }
        val chips = elements().filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
        assertEquals(listOf("Reveal solution", "Golden Coconut"), chips.map { it.label() })
        chips.forEach { chip ->
            val bounds = chip.unclipped()
            assertTrue("${chip.label()} is wider than its line: $bounds", bounds.left >= 0f && bounds.right.toDp() <= column.value + 0.5f)
        }

        // Beyond iOS: offered a line narrower than its words, the chip wraps inside it (taller than one line).
        host(width = NARROW_LINE, fontScale = LARGEST_FONT_SCALE) { IslandFlow { IslandChip("Golden Coconut") {} } }
        val chip = elements().single().unclipped()
        assertTrue("the chip is wider than its line: $chip", chip.left >= 0f && chip.right.toDp() <= NARROW_LINE.value + 0.5f)
        assertTrue("the chip's text did not wrap: $chip", chip.height.toDp() > ONE_LINE_CHIP_HEIGHT)
    }

    private companion object {
        const val HOST = "walnut_row_test_host"
        val HOST_WIDTH = 400.dp

        /** iOS's 402 pt screen (`IslandScreenTests.swift:535-536`). */
        val SCREEN_WIDTH = 402.dp

        /** iOS's largest accessibility text size, as `StardewRowControlTest` ports it. */
        const val LARGEST_FONT_SCALE = 2f

        /** iOS's 44 pt target, the laid-out size. */
        const val IOS_TARGET = 44f

        /** Narrower than "Golden Coconut" on one line at font scale 2.0 (281 dp with its padding). */
        val NARROW_LINE = 160.dp

        /** A one-line chip at font scale 2.0: the 44 dp frame and 12 dp above and below. */
        const val ONE_LINE_CHIP_HEIGHT = 68f

        /** iOS's 44 pt, asserted at the Android minimum touch target. */
        const val ANDROID_TARGET = 48f
    }
}

/** Walnut rows for the island UI tests: the model's pure `state` over a snapshot with nothing found. */
internal object WalnutRowFixtures {
    private val snapshot = IslandSnapshot(
        farmId = 1L,
        context = FarmContext.NEW_FARM_DEFAULT,
        playerId = ProgressScope.HOST,
        walnuts = emptySet(),
        parrotUnlocks = emptySet(),
        fieldOffice = emptySet(),
        journalScraps = emptySet(),
    )

    fun state(
        tables: IslandTables = IslandFixtures.tables,
        revealed: Set<String> = emptySet(),
        showsAll: Boolean = false,
        itemName: (String) -> String = { IslandFixtures.names[it] ?: it },
    ) = WalnutTrackerModel.state(
        tables = tables,
        snapshot = snapshot,
        options = ListDisplayOptions(
            extras = if (showsAll) mapOf(WalnutTrackerModel.SHOW_ALL_EXTRA to WalnutTrackerModel.SHOW_ALL_ON) else emptyMap(),
        ),
        searchText = "",
        revealed = revealed,
        itemName = itemName,
    )

    fun row(id: String, revealed: Set<String> = emptySet(), showsAll: Boolean = false): WalnutRow =
        state(revealed = revealed, showsAll = showsAll).rows.first { it.id == id }
}
