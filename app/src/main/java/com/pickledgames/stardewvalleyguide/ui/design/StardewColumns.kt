package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.ui.shell.ShellLayout
import com.pickledgames.stardewvalleyguide.ui.shell.ShellLayoutChooser
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull

/**
 * How many columns a list's rows take on a wide window (ASV-672), and the two containers that lay them out.
 *
 * Columns follow the width the rows are **offered** where they stand (the content column, or narrower beside a detail
 * page), less the rows' own inset, never the window's width. Only the split layout ([ShellLayout.SPLIT]) has more than
 * one. Rows fill the columns left to right, then down, so the list's order is the order read; a line of the grid is as
 * tall as its tallest cell, cells top-aligned, and a short last line keeps the column width.
 *
 * iOS source (`034ccf35`): `Patterns/List/StardewListColumns.swift` (SVG-461).
 */
object StardewColumns {
    /** No column is narrower than this. */
    val minimumWidth: Dp = 320.dp

    /** The gap between two columns. */
    val gap: Dp = StardewSpace.s

    const val MAXIMUM: Int = 3

    /** 1 unless [regular] with a positive, finite [widthDp]; else the most columns, at most [maximum], that fit. */
    fun count(widthDp: Float, regular: Boolean, maximum: Int = MAXIMUM): Int {
        if (!regular || !widthDp.isFinite() || widthDp <= 0f) return 1
        // The hundredth of a dp keeps a width that fits exactly from losing a column to the px rounding.
        val fitting = floor((widthDp + gap.value + 0.01f) / (minimumWidth.value + gap.value)).toInt()
        return fitting.coerceIn(1, maximum.coerceAtLeast(1))
    }
}

/** Whether the window draws the split layout: the shell's own rule, so a page needs nothing handed down. */
@Composable
internal fun rememberRegularWidth(): Boolean {
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density
    return ShellLayoutChooser.layout((window.width / density).roundToInt(), (window.height / density).roundToInt()) ==
        ShellLayout.SPLIT
}

/**
 * One lazy list's columns: the width it is offered, and how many one-column items each of its lazy items holds, so a
 * scroll position can be carried between layouts. A "unit" is an item's index in the one-column list.
 */
@Stable
internal class StardewColumnsState {
    var regular by mutableStateOf(false)
    private var widthPx by mutableIntStateOf(0)
    private var density = 1f
    private var inset: Dp = StardewRowMetric.glassInset
    private var maximum = StardewColumns.MAXIMUM

    /** Units per lazy item, as the last run of the list's content emitted them; empty before (every item is one). */
    var units: List<Int> = emptyList()

    /** The unit the list was at when its column count changed, until the list has scrolled back to it. */
    var anchor by mutableStateOf<Int?>(null)

    private val reveals = HashMap<Any, MutableState<Boolean>>()

    /** Whether the row keyed [key] is swiped open, held here because a row that changes line is composed anew. */
    fun revealFor(key: Any): MutableState<Boolean> = reveals.getOrPut(key) { mutableStateOf(false) }

    /** The columns for rows inset [inset] from each side of the list, at most [maximum]. */
    fun count(inset: Dp, maximum: Int): Int {
        this.inset = inset
        this.maximum = maximum
        return count(widthPx)
    }

    private fun count(width: Int): Int = StardewColumns.count(width / density - 2 * inset.value, regular, maximum)

    /** The list is about to be measured [width] px wide. A new column count remembers where [list] was. */
    fun offer(width: Int, density: Float, list: LazyListState) {
        Snapshot.withoutReadObservation {
            val before = widthPx
            this.density = density
            if (before == width) return@withoutReadObservation
            if (before > 0 && count(before) != count(width)) anchor = unitOf(list.firstVisibleItemIndex)
            widthPx = width
        }
    }

    /** The first unit of lazy item [index]. */
    fun unitOf(index: Int): Int {
        var unit = 0
        for (i in 0 until minOf(index, units.size)) unit += units[i]
        return unit + (index - units.size).coerceAtLeast(0)
    }

    /** The lazy item that holds [unit]. */
    fun lazyIndexOf(unit: Int): Int {
        var left = unit
        units.forEachIndexed { index, size ->
            if (left < size) return index
            left -= size
        }
        return units.size + left
    }
}

/** Keeps [list] at the same rows when its offered width changes its column count while it stays on screen. */
@Composable
internal fun KeepRowsAcrossColumns(columns: StardewColumnsState, list: LazyListState) {
    LaunchedEffect(columns, list) {
        snapshotFlow { columns.anchor }.filterNotNull().collect { unit ->
            columns.anchor = null
            val index = columns.lazyIndexOf(unit)
            // The same item at the top (a list of tiles, or of headers) keeps its offset.
            if (unit > 0 && index != list.firstVisibleItemIndex) list.scrollToItem(index)
        }
    }
}

/**
 * The lazy list of a screen whose rows may stand in columns: [content]'s [stardewColumnItems] are laid out for the
 * width this list is measured at, and [scroll] counts its items so it can restore its position in either layout.
 */
@Composable
internal fun StardewColumnsLazyColumn(
    scroll: StardewListScrollState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: LazyListScope.() -> Unit,
) {
    val regular = rememberRegularWidth()
    if (scroll.columns.regular != regular) scroll.columns.regular = regular
    KeepRowsAcrossColumns(scroll.columns, scroll.list)
    LazyColumn(
        modifier = modifier.closesKeyboardOnDrag(scroll.list.interactionSource).layout { measurable, constraints ->
            if (constraints.hasBoundedWidth) scroll.columns.offer(constraints.maxWidth, density, scroll.list)
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        },
        state = scroll.list,
        contentPadding = contentPadding.clearOfAskBubble(),
    ) {
        val scope = StardewColumnsScope(this, scroll.columns)
        scope.content()
        scroll.columns.units = scope.units
    }
}

/** A [LazyListScope] that counts what it emits. */
internal class StardewColumnsScope(
    private val list: LazyListScope,
    val columns: StardewColumnsState,
) : LazyListScope {
    val units = ArrayList<Int>()

    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        units.add(1)
        list.item(key, contentType, content)
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit,
    ) {
        repeat(count) { units.add(1) }
        list.items(count, key, contentType, itemContent)
    }

    override fun stickyHeader(key: Any?, contentType: Any?, content: @Composable LazyItemScope.(Int) -> Unit) {
        units.add(1)
        list.stickyHeader(key, contentType, content)
    }

    /** One grid line holding [holds] one-column items. */
    fun line(holds: Int, key: Any, content: @Composable LazyItemScope.() -> Unit) {
        units.add(holds)
        list.item(key, COLUMNS_CONTENT_TYPE, content)
    }
}

/** In a grid cell, where its row's swiped-open state is held; null elsewhere (the row saves its own). */
internal val LocalStardewRowReveal = compositionLocalOf<MutableState<Boolean>?> { null }

private const val COLUMNS_CONTENT_TYPE = "stardew.columns"

/**
 * [items] as a list's rows. In one column (and in any list that is not a [StardewColumnsLazyColumn]) this is
 * `items(items, key)`: the same keys, content types and order. In more, one lazy item per grid line, keyed by [group]
 * and the line's place, so a key stays when rows are ticked, filtered or added and never repeats; [group] must differ
 * between a list's calls.
 *
 * [inset] is what each cell insets its own glass by on each side, so the columns stand [StardewColumns.gap] apart.
 * [units] is how many one-column items a cell stands for. [cell] is told whether it stands in the last line.
 */
internal fun <T> LazyListScope.stardewColumnItems(
    items: List<T>,
    group: String,
    key: (T) -> Any,
    inset: Dp = StardewRowMetric.glassInset,
    maximum: Int = StardewColumns.MAXIMUM,
    units: (T) -> Int = { 1 },
    cell: @Composable (item: T, inLastLine: Boolean) -> Unit,
) {
    val scope = this as? StardewColumnsScope
    val count = scope?.columns?.count(inset, maximum) ?: 1
    if (scope == null || count == 1) {
        items(items.size, key = { key(items[it]) }) { cell(items[it], it == items.lastIndex) }
        return
    }
    val lines = items.chunked(count)
    lines.forEachIndexed { index, line ->
        scope.line(line.sumOf(units), "stardew.columns.$group.$index") {
            Layout(
                content = {
                    line.forEach { item ->
                        key(key(item)) {
                            CompositionLocalProvider(LocalStardewRowReveal provides scope.columns.revealFor(key(item))) {
                                // One TalkBack group: a cell of several stops is read whole before the cell beside it.
                                Column(Modifier.semantics { isTraversalGroup = true }) { cell(item, index == lines.lastIndex) }
                            }
                        }
                    }
                },
            ) { measurables, constraints -> columnsLine(measurables, constraints, count, inset) }
        }
    }
}

/** The columns a list that is not lazy gives [StardewRowMetric.glassInset]-inset rows: how many the list offers. */
internal fun LazyListScope.stardewColumnCount(inset: Dp = StardewRowMetric.glassInset): Int =
    (this as? StardewColumnsScope)?.columns?.count(inset, StardewColumns.MAXIMUM) ?: 1

/**
 * [content]'s children as cells of a grid, for rows that are not lazy (Today's cards, a page's own column). Each child
 * is one cell; a cell with more than one TalkBack stop marks itself a traversal group (`isTraversalGroup`), or the
 * cells beside it are read between its stops. Out of the split layout this is [content] alone, in the caller's column.
 */
@Composable
internal fun StardewColumnsGrid(
    modifier: Modifier = Modifier,
    inset: Dp = StardewRowMetric.glassInset,
    maximum: Int = StardewColumns.MAXIMUM,
    content: @Composable () -> Unit,
) {
    if (!rememberRegularWidth()) {
        content()
        return
    }
    Layout(content, modifier) { measurables, constraints ->
        val count = StardewColumns.count(constraints.maxWidth / density - 2 * inset.value, true, maximum)
        if (count == 1) {
            // As the caller's column would stack them.
            val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)) }
            layout(constraints.maxWidth, placeables.sumOf { it.height }) {
                var y = 0
                placeables.forEach { it.place(0, y); y += it.height }
            }
        } else {
            columnsLine(measurables, constraints, count, inset)
        }
    }
}

/** [measurables] filled into [count] columns a line at a time; a cell is its column plus [inset] at each side. */
private fun MeasureScope.columnsLine(
    measurables: List<Measurable>,
    constraints: Constraints,
    count: Int,
    inset: Dp,
): MeasureResult {
    val width = constraints.maxWidth
    val insetPx = inset.toPx()
    val gapPx = StardewColumns.gap.toPx()
    val column = (width - 2 * insetPx - (count - 1) * gapPx) / count
    val placeables = measurables.mapIndexed { index, measurable ->
        // Rounded from the shared edges, so the columns' rounding never adds up past the list's width.
        val x = (index % count) * (column + gapPx)
        val cell = (x + column + 2 * insetPx).roundToInt() - x.roundToInt()
        x.roundToInt() to measurable.measure(Constraints(minWidth = cell, maxWidth = cell))
    }
    val heights = placeables.chunked(count).map { line -> line.maxOf { it.second.height } }
    return layout(width, heights.sum()) {
        var y = 0
        placeables.chunked(count).forEachIndexed { index, line ->
            line.forEach { (x, placeable) -> placeable.place(x, y) }
            y += heights[index]
        }
    }
}
