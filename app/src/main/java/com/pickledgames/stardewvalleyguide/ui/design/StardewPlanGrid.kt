package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.changedToUp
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

/**
 * One thing drawn on a tile. [planGridGlyphs] lists them and the grid draws that list, except [ProtectedOutline]: every
 * tile's dashed outline is drawn in one path, built from [PlanGridCell.protected], which that entry mirrors.
 */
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
                awaitEachGesture {
                    val position = awaitStillTap() ?: return@awaitEachGesture
                    val side = size.width.toFloat() / width
                    if (side <= 0f) return@awaitEachGesture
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
                // Every dashed outline in one path: hundreds of dashed draws a frame are slow.
                val outlines = Path()
                for ((point, cell) in tiles) {
                    if (cell.protected) painter.addOutline(outlines, point.x * side, point.y * side)
                }
                onDrawBehind {
                    drawRect(colors.surfaceOnArt)
                    for (x in 0..width) {
                        drawLine(colors.separator, Offset(x * side, 0f), Offset(x * side, height * side), line)
                    }
                    for (y in 0..height) {
                        drawLine(colors.separator, Offset(0f, y * side), Offset(width * side, y * side), line)
                    }
                    for (n in xs.indices) painter.draw(this, checkNotNull(glyphs[n]), xs[n], ys[n])
                    painter.drawOutlines(this, outlines)
                }
            },
    )
}

/**
 * Where one finger lifted after staying put, or null for anything else: a move past the touch slop in any direction, a
 * second finger, or another handler (the page's scroll) taking the gesture. `detectTapGestures` has no movement limit,
 * so a sideways swipe would end as a tap under the finger.
 */
private suspend fun AwaitPointerEventScope.awaitStillTap(): Offset? {
    val down = awaitFirstDown()
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.any { it.id != down.id }) return null
        val change = event.changes.firstOrNull { it.id == down.id } ?: return null
        if (change.isConsumed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) return null
        if (change.changedToUp()) {
            change.consume()
            return change.position
        }
    }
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
                val outlines = Path()
                if (cell.protected) painter.addOutline(outlines, 0f, 0f)
                onDrawBehind {
                    drawRect(colors.surfaceOnArt)
                    painter.draw(this, glyphs, 0f, 0f)
                    painter.drawOutlines(this, outlines)
                }
            },
    )
}

private const val OUTLINE = 0.08f
private const val MARK_INSET = 0.12f

/** A letter's height, as a share of its square's side. */
private const val LETTER_HEIGHT = 0.7f

/** Under this tile side, in dp, a scarecrow's outlined square takes the whole tile. */
private const val COMPACT_SIDE_DP = 16f

/** That square's outline width there, in dp: thin, so the letter is as tall as the tile allows. */
private const val COMPACT_LINE_DP = 0.5f

/** An outlined (scarecrow) mark's sizes in pixels, inside a tile's inner square. */
internal data class OutlinedMark(val margin: Float, val line: Float, val letterHeight: Float)

/**
 * The outlined mark of a tile [side] pixels wide, [dp] pixels to the dp. The letter keeps at least 1 dp clear of its
 * outline; on small tiles (30 wide on a phone) the outline moves out to the tile's edge and thins, so the letter has
 * room.
 */
internal fun planOutlinedMark(side: Float, dp: Float): OutlinedMark {
    val inner = max(0f, side - 2 * dp)
    val compact = side < COMPACT_SIDE_DP * dp
    val margin = if (compact) 0f else inner * MARK_INSET
    val line = if (compact) COMPACT_LINE_DP * dp else max(dp, side * OUTLINE)
    val square = inner - 2 * margin
    val height = max(0f, minOf(square * LETTER_HEIGHT, square - 2 * line - 2 * dp))
    return OutlinedMark(margin, line, height)
}

/** Draws a tile of [side] pixels; its paths and strokes are made once, for that size. */
private class PlanCellPainter(side: Float, private val colors: StardewColors, density: Density) {
    private val inset = with(density) { 1.dp.toPx() }
    private val outlined = planOutlinedMark(side, inset)
    private val inner = max(0f, side - 2 * inset)
    private val innerSize = Size(inner, inner)

    /** The protected outline's width. */
    private val outline = max(inset, side * OUTLINE)
    private val dashed = Stroke(outline, pathEffect = PathEffect.dashPathEffect(floatArrayOf(outline * 2, outline)))
    private val solid = Stroke(outlined.line)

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
        val height = if (letter == 'C' || letter == 'D') outlined.letterHeight else {
            inner * (1 - 2 * MARK_INSET) * LETTER_HEIGHT
        }
        val pixel = height / 7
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
                    // Drawn for all tiles at once, by [drawOutlines].
                    PlanGridGlyph.ProtectedOutline -> Unit
                    PlanGridGlyph.ProtectedTick -> drawPath(tick, colors.planProtected)
                    is PlanGridGlyph.Mark -> mark(glyph.mark)
                }
            }
        }
    }

    /** Adds the protected outline of the tile at [left], [top] to [path]. */
    fun addOutline(path: Path, left: Float, top: Float) {
        val x = left + inset + outline / 2
        val y = top + inset + outline / 2
        val length = inner - outline
        path.addRect(Rect(x, y, x + length, y + length))
    }

    fun drawOutlines(scope: DrawScope, path: Path) = scope.drawPath(path, colors.planProtected, style = dashed)

    private fun DrawScope.mark(mark: ToolMark) {
        val margin = if (mark.filled) inner * MARK_INSET else outlined.margin
        val side = inner - 2 * margin
        if (mark.filled) {
            drawRect(colors.textPrimary, Offset(margin, margin), Size(side, side))
            drawPath(letterPath(mark.letter), colors.surfaceOnArt)
        } else {
            drawRect(
                colors.textPrimary,
                Offset(margin + outlined.line / 2, margin + outlined.line / 2),
                Size(side - outlined.line, side - outlined.line),
                style = solid,
            )
            drawPath(letterPath(mark.letter), colors.textPrimary)
        }
    }

    private companion object {
        const val TICK = 0.35f
        const val DROP_INSET = 0.3f
        val LETTERS: Map<Char, List<String>> = mapOf(
            'S' to listOf(".####", "#....", "#....", ".###.", "....#", "....#", "####."),
            'Q' to listOf(".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"),
            'I' to listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"),
            'C' to listOf(".####", "#....", "#....", "#....", "#....", "#....", ".####"),
            'D' to listOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."),
        )
    }
}
