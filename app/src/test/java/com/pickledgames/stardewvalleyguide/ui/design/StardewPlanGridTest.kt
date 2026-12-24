package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.planner.CoverageTool
import com.pickledgames.stardewvalleyguide.planner.GridPoint
import com.pickledgames.stardewvalleyguide.planner.LayoutText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ASV-617: iOS `StardewPlanGridTests.swift` and the plan colours of `StardewContrastTests.swift` at `034ccf35`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewPlanGridTest {

    @get:Rule
    val compose = createComposeRule()

    private val sprinkler = LayoutText.mark(CoverageTool.IRIDIUM_SPRINKLER)

    @Test
    fun aWateredTileCarriesADropMarkNotOnlyTheFill() {
        assertEquals(
            listOf(PlanGridGlyph.WateredFill, PlanGridGlyph.DropMark),
            planGridGlyphs(PlanGridCell(watered = true)),
        )
    }

    @Test
    fun aProtectedTileIsADashedOutlineAndACornerTick() {
        assertEquals(
            listOf(PlanGridGlyph.ProtectedOutline, PlanGridGlyph.ProtectedTick),
            planGridGlyphs(PlanGridCell(protected = true)),
        )
    }

    @Test
    fun aWateredAndProtectedTileShowsBothShapes() {
        assertEquals(
            listOf(
                PlanGridGlyph.WateredFill, PlanGridGlyph.DropMark,
                PlanGridGlyph.ProtectedOutline, PlanGridGlyph.ProtectedTick,
            ),
            planGridGlyphs(PlanGridCell(watered = true, protected = true)),
        )
    }

    @Test
    fun aToolTileShowsItsSymbolAndAnEmptyTileNothing() {
        assertEquals(listOf(PlanGridGlyph.Mark(sprinkler)), planGridGlyphs(PlanGridCell(mark = sprinkler)))
        // A watered tile with a tool on it keeps the fill and drops the drop.
        assertEquals(
            listOf(PlanGridGlyph.WateredFill, PlanGridGlyph.Mark(sprinkler)),
            planGridGlyphs(PlanGridCell(watered = true, mark = sprinkler)),
        )
        assertEquals(emptyList<PlanGridGlyph>(), planGridGlyphs(PlanGridCell()))
    }

    @Test
    fun noTwoStatesDifferByColourAlone() {
        val states = listOf(
            PlanGridCell(),
            PlanGridCell(watered = true),
            PlanGridCell(protected = true),
            PlanGridCell(watered = true, protected = true),
        ) + CoverageTool.values().map { PlanGridCell(mark = LayoutText.mark(it)) }
        val shapes = states.map { state -> planGridGlyphs(state).filter { it != PlanGridGlyph.WateredFill } }
        assertEquals(shapes.toString(), states.size, shapes.toSet().size)
    }

    @Test
    fun theGridIsOneElementWithItsLabel() {
        compose.setContent {
            StardewTheme(language = "en") {
                StardewPlanGrid(
                    width = 30,
                    height = 30,
                    tiles = (0 until 30).associate { GridPoint(it, it) to PlanGridCell(watered = true) },
                    label = "Layout grid",
                    value = "30 by 30",
                    onClickLabel = "Tap a tile",
                    onAccessibilityClick = {},
                    onTap = { _, _ -> },
                    modifier = Modifier.width(300.dp),
                )
            }
        }
        val all = ArrayList<SemanticsNode>()
        fun visit(node: SemanticsNode) {
            node.children.forEach {
                all += it
                visit(it)
            }
        }
        visit(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        assertEquals(1, all.size)
        assertEquals(listOf("Layout grid"), all.single().config[SemanticsProperties.ContentDescription])
        assertEquals("30 by 30", all.single().config[SemanticsProperties.StateDescription])
    }

    /** 30 wide on a 360 dp phone (336 dp of grid): the C and D letters stay clear of their outline. */
    @Test
    fun aScarecrowLetterStaysClearOfItsOutlineOnSmallTiles() {
        for (dp in listOf(1f, 2f, 3f)) {
            for (gridWidth in listOf(328f, 336f, 386f, 600f)) {
                for (columns in listOf(5, 15, 30)) {
                    val side = gridWidth / columns * dp
                    val mark = planOutlinedMark(side, dp)
                    val inner = side - 2 * dp
                    val gap = (inner - 2 * mark.margin - 2 * mark.line - mark.letterHeight) / 2
                    val case = "$columns wide in $gridWidth dp at $dp: $mark"
                    assertTrue(case, gap >= dp - 0.01f)
                    assertTrue(case, mark.letterHeight >= 4.5f * dp)
                }
            }
        }
    }

    /** ASV-693 18.1.10: 30 wide on a 360 dp phone is about 12 dp a tile; the outline is thin, the letter tall. */
    @Test
    fun aScarecrowLetterIsSevenDpTallAtATwelveDpTile() {
        for (dp in listOf(1f, 2f, 3f)) {
            val side = 12 * dp
            val mark = planOutlinedMark(side, dp)
            val gap = (side - 2 * dp - 2 * mark.margin - 2 * mark.line - mark.letterHeight) / 2
            assertTrue("$mark at $dp", mark.letterHeight >= 7 * dp - 0.01f)
            assertTrue("$mark at $dp", gap >= dp - 0.01f)
        }
    }

    /** iOS `StardewContrastTests`: the grid's states are graphics, 3:1 on the ground and on a watered fill. */
    @Test
    fun planColoursContrast() {
        for (colors in listOf(StardewColors.light, StardewColors.dark)) {
            val ground = colors.surfaceOnArt
            val watered = colors.planWatered.compositeOver(ground)
            assertContrast("watered tile on the grid ground", colors.planWatered, ground)
            assertContrast("protected outline on the grid ground", colors.planProtected, ground)
            assertContrast("protected outline on a watered tile", colors.planProtected, watered)
            assertContrast("tool mark on a watered tile", colors.textPrimary, watered)
            assertContrast("tool mark on the grid ground", colors.textPrimary, ground)
        }
    }

    private fun assertContrast(name: String, foreground: Color, background: Color) {
        val a = foreground.compositeOver(background).luminance()
        val b = background.luminance()
        val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
        assertTrue("$name is $ratio:1", ratio >= 3f)
    }
}
