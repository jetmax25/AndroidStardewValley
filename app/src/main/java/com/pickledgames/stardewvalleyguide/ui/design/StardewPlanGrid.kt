package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.planner.GridPoint
import com.pickledgames.stardewvalleyguide.planner.ToolMark
import kotlin.math.floor
import kotlin.math.max

/** What one tile shows. [mark] is a tool placed on it, null for none. */
data class PlanGridCell(val watered: Boolean = false, val protected: Boolean = false, val mark: ToolMark? = null)

/** One thing drawn on a tile. [planGridGlyphs] lists them and the grid draws exactly that list. */
sealed interface PlanGridGlyph {
    /** The `planWatered` fill. */
    data object WateredFill : PlanGridGlyph

    /** The white drop on a watered tile. */
    data object DropMark : PlanGridGlyph

    /** The dashed `planProtected` outline. */
    data object ProtectedOutline : PlanGridGlyph

    /** The `planProtected` corner tick, top right. */
    data object ProtectedTick : PlanGridGlyph

    /** A placed tool's white letter square. */
    data class Mark(val mark: ToolMark) : PlanGridGlyph
}

/** What a tile in [cell]'s state draws, bottom first. No two states differ by colour alone. */
fun planGridGlyphs(cell: PlanGridCell): List<PlanGridGlyph> = buildList {
    if (cell.watered) {
        add(PlanGridGlyph.WateredFill)
        if (cell.mark == null) add(PlanGridGlyph.DropMark)
    }
    if (cell.protected) {
        add(PlanGridGlyph.ProtectedOutline)
        add(PlanGridGlyph.ProtectedTick)
    }
    cell.mark?.let { add(PlanGridGlyph.Mark(it)) }
}

/**
 * A [width] × [height] tile grid on opaque `surfaceOnArt`, fit to the width it is given (square tiles), drawn in one
 * pass from [tiles] (the tiles that show something; no node per tile). A tap reports the tile under it, (0, 0) top
 * left; a scroll that starts on it reports nothing. TalkBack meets one node: [label], [value] as its state, [onClickLabel]
 * on its click and [actions].
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewPlanGrid.swift` (`StardewPlanGrid`).
 */
@Composable
fun StardewPlanGrid(
    width: Int,
    height: Int,
    tiles: Map<GridPoint, PlanGridCell>,
    label: String,
    value: String,
    onClickLabel: String,
    onAccessibilityClick: () -> Unit,
    onTap: (x: Int, y: Int) -> Unit,
    modifier: Modifier = Modifier,
    actions: List<CustomAccessibilityAction> = emptyList(),
) {
    val colors = StardewTheme.colors
    val currentOnTap by rememberUpdatedState(onTap)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(width.toFloat() / height)
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = value
                onClick(label = onClickLabel) { onAccessibilityClick(); true }
                customActions = actions
            }
            .pointerInput(width, height) {
                detectTapGestures { position ->
                    val side = size.width.toFloat() / width
                    if (side <= 0f) return@detectTapGestures
                    val x = floor(position.x / side).toInt()
                    val y = floor(position.y / side).toInt()
                    if (x in 0 until width && y in 0 until height) currentOnTap(x, y)
                }
            }
            // Built once per snapshot and size; drawing a frame allocates nothing per tile.
            .drawWithCache {
                val side = size.width / width
                val painter = PlanCellPainter(side, colors, this)
                val xs = FloatArray(tiles.size)
                val ys = FloatArray(tiles.size)
                val glyphs = arrayOfNulls<List<PlanGridGlyph>>(tiles.size)
                var i = 0
                for ((point, cell) in tiles) {
                    xs[i] = point.x * side
                    ys[i] = point.y * side
                    glyphs[i] = planGridGlyphs(cell)
                    i++
                }
                val line = 1.dp.toPx()
                onDrawBehind {
                    drawRect(colors.surfaceOnArt)
                    for (x in 0..width) {
                        drawLine(colors.separator, Offset(x * side, 0f), Offset(x * side, height * side), line)
                    }
                    for (y in 0..height) {
                        drawLine(colors.separator, Offset(0f, y * side), Offset(width * side, y * side), line)
                    }
                    for (n in xs.indices) painter.draw(this, checkNotNull(glyphs[n]), xs[n], ys[n])
                }
            },
    )
}

/** One tile drawn as the grid draws it, for a legend: decorative (TalkBack skips it; the legend's text says it). */
@Composable
fun StardewPlanGridSample(cell: PlanGridCell, modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    Box(
        modifier
            .size(StardewNamedSize.Row.arrowSide)
            .clearAndSetSemantics {}
            .drawWithCache {
                val painter = PlanCellPainter(size.width, colors, this)
                val glyphs = planGridGlyphs(cell)
                onDrawBehind {
                    drawRect(colors.surfaceOnArt)
                    painter.draw(this, glyphs, 0f, 0f)
                }
            },
    )
}

/** Draws a tile of [side] pixels; its paths and strokes are made once, for that size. */
private class PlanCellPainter(side: Float, private val colors: StardewColors, density: Density) {
    private val inset = with(density) { 1.dp.toPx() }
    private val inner = max(0f, side - 2 * inset)
    private val innerSize = Size(inner, inner)

    /** The protected outline's width, and the white mark outline's. */
    private val outline = max(inset, side * OUTLINE)
    private val dashed = Stroke(outline, pathEffect = PathEffect.dashPathEffect(floatArrayOf(outline * 2, outline)))
    private val solid = Stroke(outline)

    private val tick = Path().apply {
        val length = inner * TICK
        moveTo(inner - length, 0f)
        lineTo(inner, 0f)
        lineTo(inner, length)
        close()
    }

    private val drop = Path().apply {
        val box = inner * (1 - 2 * DROP_INSET)
        val origin = inner * DROP_INSET
        val radius = box * 0.36f
        val centreX = origin + box / 2
        val centreY = origin + box - radius
        moveTo(centreX, origin)
        lineTo(centreX + radius * 0.87f, centreY - radius * 0.5f)
        arcTo(Rect(centreX - radius, centreY - radius, centreX + radius, centreY + radius), -30f, 240f, false)
        close()
    }

    private val letters = HashMap<Char, Path>()

    /** [letter]'s 5 × 7 pixels, centred in the tile. */
    private fun letterPath(letter: Char): Path = letters.getOrPut(letter) {
        val pixel = inner * (1 - 2 * MARK_INSET) * LETTER_HEIGHT / 7
        val left = (inner - 5 * pixel) / 2
        val top = (inner - 7 * pixel) / 2
        Path().apply {
            LETTERS.getValue(letter).forEachIndexed { y, row ->
                row.forEachIndexed { x, on ->
                    if (on == '#') {
                        addRect(Rect(left + x * pixel, top + y * pixel, left + (x + 1) * pixel, top + (y + 1) * pixel))
                    }
                }
            }
        }
    }

    fun draw(scope: DrawScope, glyphs: List<PlanGridGlyph>, left: Float, top: Float) = with(scope) {
        translate(left + inset, top + inset) {
            for (n in glyphs.indices) {
                when (val glyph = glyphs[n]) {
                    PlanGridGlyph.WateredFill -> drawRect(colors.planWatered, size = innerSize)
                    PlanGridGlyph.DropMark -> drawPath(drop, colors.textPrimary)
                    PlanGridGlyph.ProtectedOutline -> drawRect(
                        colors.planProtected,
                        topLeft = Offset(outline / 2, outline / 2),
                        size = Size(inner - outline, inner - outline),
                        style = dashed,
                    )
                    PlanGridGlyph.ProtectedTick -> drawPath(tick, colors.planProtected)
                    is PlanGridGlyph.Mark -> mark(glyph.mark)
                }
            }
        }
    }

    private fun DrawScope.mark(mark: ToolMark) {
        val margin = inner * MARK_INSET
        val side = inner - 2 * margin
        if (mark.filled) {
            drawRect(colors.textPrimary, Offset(margin, margin), Size(side, side))
            drawPath(letterPath(mark.letter), colors.surfaceOnArt)
        } else {
            drawRect(
                colors.textPrimary,
                Offset(margin + outline / 2, margin + outline / 2),
                Size(side - outline, side - outline),
                style = solid,
            )
            drawPath(letterPath(mark.letter), colors.textPrimary)
        }
    }

    private companion object {
        const val OUTLINE = 0.08f
        const val TICK = 0.35f
        const val DROP_INSET = 0.3f
        const val MARK_INSET = 0.12f

        /** The letter's height, as a share of its square's side. */
        const val LETTER_HEIGHT = 0.7f

        val LETTERS: Map<Char, List<String>> = mapOf(
            'S' to listOf(".####", "#....", "#....", ".###.", "....#", "....#", "####."),
            'Q' to listOf(".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"),
            'I' to listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"),
            'C' to listOf(".####", "#....", "#....", "#....", "#....", "#....", ".####"),
            'D' to listOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."),
        )
    }
}
