package com.pickledgames.stardewvalleyguide.ui.design

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.flow.first

/**
 * What a list's search field holds, and whether a name matches it: anywhere in the name, ignoring
 * case and diacritics. Spaces around the text mean nothing; an empty field matches every row.
 *
 * iOS source: `StardewListHeader.swift` (`StardewListSearch`).
 */
@Immutable
data class StardewListSearch(private val raw: String = "") {
    val text: String = raw.trim()
    val isActive: Boolean get() = text.isNotEmpty()

    /** The row a list shows when the search alone leaves nothing. Not a button: clearing the field is the way out. */
    val noResultsMessage: String get() = StardewComponentStrings.noResults(text)

    fun matches(name: String): Boolean = !isActive || fold(name).contains(fold(text))

    private fun fold(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase(Locale.ROOT)

    private companion object {
        val DIACRITICS = Regex("\\p{Mn}+")
    }
}

/**
 * What a list or section says when it has no rows to show, in place of an empty list. Both are a
 * way out: the row is a button.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/ListEmptyState.swift`.
 */
enum class ListEmptyState {
    AllDone,
    NoMatches,
    ;

    /** The row's words, read each time so a language change reaches them. */
    val message: String
        get() = when (this) {
            AllDone -> StardewComponentStrings.ALL_DONE
            NoMatches -> StardewComponentStrings.NO_MATCHES
        }

    companion object {
        /**
         * For a list showing nothing. [matchesWithCompleted]: whether the same filters would show rows
         * if completed ones were not hidden. Null when no filter is why the list is empty.
         * iOS: `ListEmptyState.resolve`.
         */
        fun resolve(hidingCompleted: Boolean, matchesWithCompleted: Boolean, filtersActive: Boolean): ListEmptyState? =
            when {
                hidingCompleted && matchesWithCompleted -> AllDone
                filtersActive -> NoMatches
                else -> null
            }
    }
}

/**
 * The empty state's row: [ListEmptyState.message] centred in the body style, in [StardewColors.tint],
 * as one button (at least 44 dp) that takes the way out (show completed, clear filters).
 *
 * iOS source: `ListEmptyState.swift` (`ListEmptyStateView`).
 */
@Composable
fun StardewListEmptyState(state: ListEmptyState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewListMetric.minimumHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Text(
            text = state.message,
            style = StardewTheme.textStyle(StardewTextStyle.Body).copy(color = StardewTheme.colors.tint),
            textAlign = TextAlign.Center,
        )
    }
}

internal object StardewListMetric {
    /** A control's height in the list header. iOS: `StardewFilterBar.minimumHeight`. */
    val minimumHeight = StardewNamedSize.Button.minimumHeight

    /** At most this many pill rows inline; the rest are in the filter sheet. iOS: `ListDisplayOptionsMenu.maximumPillRows`. */
    const val MAXIMUM_PILL_ROWS: Int = 2
}

/**
 * A list's search field (iOS `StardewListHeaderView.field`): typed text and the placeholder in
 * [StardewColors.textOnFill] on a [StardewColors.fillButton] field (`radius.field`), in the body
 * style, at least 44 dp tall. Also the hubs' global search slot.
 *
 * [trailing] sits inside the field at its trailing end, after the text (iOS `rightView`): global
 * search's "Clear" button (ASV-142), which draws itself only while there is text. A caller passes
 * it always or never, so the text field keeps one place in the layout. Without it the field is
 * unchanged.
 */
@Composable
fun StardewSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = StardewTheme.colors
    val style = StardewTheme.textStyle(StardewTextStyle.Body).copy(color = colors.textOnFill)
    // Handles and the selection highlight in the field's text colour, as iOS tints the field with
    // `onFilledText`; Material's would be `primary` (`fillButton`), invisible on this fill.
    val selection = remember(colors.textOnFill) {
        TextSelectionColors(handleColor = colors.textOnFill, backgroundColor = colors.textOnFill.copy(alpha = SELECTION_ALPHA))
    }
    CompositionLocalProvider(LocalTextSelectionColors provides selection) {
        SearchFieldBody(value, onValueChange, placeholder, style, modifier, trailing)
    }
}

/** The selection highlight's opacity over the field. */
private const val SELECTION_ALPHA: Float = 0.4f

@Composable
private fun SearchFieldBody(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    modifier: Modifier,
    trailing: (@Composable () -> Unit)?,
) {
    val colors = StardewTheme.colors
    // A [TextFieldState] field, not the `value` one, which shows the keyboard on every focus. [value] stays the
    // truth: the player's edits are reported as they are made, and a change from outside (Clear) is written back.
    val state = rememberTextFieldState(value)
    val report by rememberUpdatedState(onValueChange)
    // Typing brings the field back into view when the list has moved past it, as the `value` field does by itself:
    // after a frame, when the page the words ask for has been laid out.
    val view = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (!state.text.contentEquals(value)) state.setTextAndPlaceCursorAtEnd(value)
        if (focused) {
            withFrameNanos {}
            view.bringIntoView()
        }
    }
    BasicTextField(
        state = state,
        inputTransformation = InputTransformation {
            if (!asCharSequence().contentEquals(originalText)) report(asCharSequence().toString())
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = style,
        cursorBrush = SolidColor(colors.textOnFill),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
            // Only a tap brings the keyboard. Out of touch mode (after a key press) Android hands the page's first
            // field the focus by itself, as when a dialog over it closes, and the keyboard came up (ASV-705).
            showKeyboardOnFocus = false,
        ),
        modifier = modifier
            .bringIntoViewRequester(view)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = placeholder },
        decorator = { field ->
            val surface = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = StardewListMetric.minimumHeight)
                .background(colors.fillButton, RoundedCornerShape(StardewRadius.field))
            if (trailing == null) {
                Box(contentAlignment = Alignment.CenterStart, modifier = surface.padding(horizontal = StardewSpace.s)) {
                    if (state.text.isEmpty()) Text(placeholder, style = style, maxLines = 1)
                    field()
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = surface.padding(start = StardewSpace.s)) {
                    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.weight(1f)) {
                        if (state.text.isEmpty()) Text(placeholder, style = style, maxLines = 1)
                        field()
                    }
                    trailing()
                }
            }
        },
    )
}

/**
 * "Sort & filter" as `chrome.control` draws it on Android (the iOS 18–25 fallback): a
 * [StardewColors.fillButton] capsule with its title in [StardewColors.textOnFill], in the body role.
 * The title carries the count of non-default facets; TalkBack hears the words and the count as the
 * value. iOS: `StardewSortAndFilterButton`, `ListDisplayOptionsButton.style`/`show`.
 */
@Composable
fun StardewSortAndFilterButton(changedCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = StardewListMetric.minimumHeight)
            .background(colors.fillButton, StardewRadius.capsuleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = StardewComponentStrings.SORT_AND_FILTER
                role = Role.Button
                if (changedCount > 0) stateDescription = "$changedCount"
                onClick { onClick(); true }
            }
            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.xs),
    ) {
        Text(
            StardewComponentStrings.sortAndFilter(changedCount),
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textOnFill),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** One choice of an inline pill row: its words, whether it is on, and an optional icon (iOS asset name). */
@Immutable
data class StardewPillChoice(val title: String, val isOn: Boolean, val icon: String? = null)

/**
 * The width over the height of [iosName]'s art, read from the file's header (no pixels are decoded), or null when the
 * name has no art. For art drawn at its own aspect: a pill's icon, a legendary fish's location pictures.
 */
@Composable
internal fun rememberStardewArtAspect(iosName: String?): Float? {
    val context = LocalContext.current
    return remember(iosName) {
        val id = iosName?.let { SpriteResolver.find(context, it) } ?: return@remember null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, id, options)
        if (options.outWidth > 0 && options.outHeight > 0) options.outWidth.toFloat() / options.outHeight else null
    }
}

/** One inline pill row (a list display option, such as Season or Missing | All). */
@Immutable
data class StardewPillSection(val title: String, val choices: List<StardewPillChoice>)

/**
 * A pill (iOS `StardewPill`): off, its words in [StardewColors.textOnFill] with the hard shadow on a
 * [StardewColors.fillButton] capsule; on, the fill turned over: the button's black, opaque, on a
 * [StardewColors.textOnFill] capsule, no shadow. Choosing one animates by `motion.standard`, which
 * Reduce Motion turns into a snap. At least 44 dp tall and wide (BACKLOG 16.1.5). One TalkBack button, selected when on (iOS: a
 * button with the selected trait).
 */
@Composable
fun StardewPill(choice: StardewPillChoice, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    val reduceMotion = StardewMotion.rememberReduceMotion()
    val onWords = colors.fillButton.copy(alpha = 1f)
    val fill by animateColorAsState(
        targetValue = if (choice.isOn) colors.textOnFill else colors.fillButton,
        animationSpec = StardewMotion.standard.spec(reduceMotion),
        label = "pillFill",
    )
    val words by animateColorAsState(
        targetValue = if (choice.isOn) onWords else colors.textOnFill,
        animationSpec = StardewMotion.standard.spec(reduceMotion),
        label = "pillWords",
    )
    val base = StardewTheme.textStyle(StardewTextRole.Body)
    val style = if (choice.isOn) base.copy(color = words, shadow = null) else base.copy(color = words)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs, Alignment.CenterHorizontally),
        modifier = modifier
            .defaultMinSize(minWidth = StardewListMetric.minimumHeight, minHeight = StardewListMetric.minimumHeight)
            .background(fill, StardewRadius.capsuleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect,
            )
            .clearAndSetSemantics {
                contentDescription = choice.title
                role = Role.Button
                selected = choice.isOn
                onClick { onSelect(); true }
            }
            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.xs),
    ) {
        if (choice.icon != null) {
            // iOS draws the art as tall as a line of the words at its own aspect (`.frame(height: font.lineHeight)`,
            // `.aspectRatio(.fit)`): Sunny's 42 × 30 art is about 22 × 15 pt there. A height alone left the box 0 wide,
            // so the width is set from the art's aspect (a square until the art is found).
            val lineHeight = with(LocalDensity.current) {
                rememberTextMeasurer().measure(choice.title, style, maxLines = 1).let { it.getLineBottom(0) - it.getLineTop(0) }.toDp()
            }
            val aspect = rememberStardewArtAspect(choice.icon) ?: 1f
            StardewArtImage(choice.icon, Modifier.size(width = lineHeight * aspect, height = lineHeight))
        }
        Text(choice.title, style = style, textAlign = TextAlign.Center)
    }
}

/**
 * The list header (iOS GUIDELINES "List" 2–3): the controls row (the list's search field, then
 * "Sort & filter"), then at most two rows of pills, each wrapping onto further lines rather than
 * cutting a word. Every other facet and the sort live in the filter sheet [onOpenSheet] opens.
 *
 * iOS source: `StardewListHeader.swift` (`StardewListHeaderView`).
 */
@Composable
fun StardewListHeader(
    placeholder: String,
    search: String,
    onSearchChange: (String) -> Unit,
    changedCount: Int,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier,
    pills: List<StardewPillSection> = emptyList(),
    onSelectPill: (section: StardewPillSection, choice: StardewPillChoice) -> Unit = { _, _ -> },
    keepsPillsTogether: Boolean = false,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        modifier = modifier
            .fillMaxWidth()
            .padding(start = StardewSpace.m, end = StardewSpace.m, top = StardewSpace.xxs, bottom = StardewSpace.s),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        ) {
            StardewSearchField(search, onSearchChange, placeholder, Modifier.weight(1f))
            StardewSortAndFilterButton(changedCount, onOpenSheet)
        }
        pills.take(StardewListMetric.MAXIMUM_PILL_ROWS).forEach { section ->
            val rowModifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = section.title }
            val content = @Composable {
                section.choices.forEach { choice ->
                    StardewPill(choice, onSelect = { onSelectPill(section, choice) })
                }
            }
            if (keepsPillsTogether) {
                TogetherPillRows(rowModifier, content)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    modifier = rowModifier,
                ) { content() }
            }
        }
    }
}

/**
 * The indices of pills of [widths] on each line of a row [maxWidth] wide, [gap] apart: as many as fit on a line. When the
 * last line would hold one pill alone ("Hates", BACKLOG 10.5.2), pills move down to it: the last one of the line above,
 * or, where that line has only two, one from each line down from the nearest line with three or more. Nothing moves when
 * no line has one to spare or a line would not fit its new pill.
 */
internal fun pillLines(widths: List<Int>, gap: Int, maxWidth: Int): List<List<Int>> {
    val lines = mutableListOf<MutableList<Int>>()
    var used = 0
    widths.forEachIndexed { index, width ->
        if (lines.isEmpty() || used + gap + width > maxWidth) {
            lines.add(mutableListOf(index))
            used = width
        } else {
            lines.last().add(index)
            used += gap + width
        }
    }
    if (lines.size < 2 || lines.last().size != 1) return lines
    val spare = lines.indexOfLast { it.size > 2 }
    if (spare < 0) return lines
    val moved = lines.map { it.toMutableList() }
    for (line in spare until moved.lastIndex) moved[line + 1].add(0, moved[line].removeAt(moved[line].lastIndex))
    val fits = moved.all { line -> line.sumOf { widths[it] } + gap * (line.size - 1) <= maxWidth || line.size == 1 }
    return if (fits) moved else lines
}

/** A pill row that wraps as [pillLines], `space.xs` apart. */
@Composable
private fun TogetherPillRows(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = StardewSpace.xs.roundToPx()
        val pills = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val lines = pillLines(pills.map { it.width }, gap, constraints.maxWidth)
        val heights = lines.map { line -> line.maxOf { pills[it].height } }
        val height = heights.sum() + gap * (lines.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, constraints.constrainHeight(height)) {
            var y = 0
            lines.forEachIndexed { row, line ->
                var x = 0
                line.forEach {
                    pills[it].placeRelative(x, y)
                    x += pills[it].width + gap
                }
                y += heights[row] + gap
            }
        }
    }
}

/**
 * `Patterns/List` (iOS GUIDELINES "List"), top to bottom and nothing else: the [StardewListHeader],
 * then [rows], or in their place the empty state's row when [emptyState] is set. The bar is the
 * host's. Rows sit `space.s` in from the list's sides (iOS `RowMetric.glassInset`).
 *
 * iOS source: `Patterns/List/StardewListScreen.swift`.
 */
@Composable
fun StardewListScreen(
    placeholder: String,
    search: String,
    onSearchChange: (String) -> Unit,
    changedCount: Int,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier,
    pills: List<StardewPillSection> = emptyList(),
    onSelectPill: (section: StardewPillSection, choice: StardewPillChoice) -> Unit = { _, _ -> },
    emptyState: ListEmptyState? = null,
    onEmptyState: (ListEmptyState) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
    rows: LazyListScope.() -> Unit,
) {
    val state = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
    LaunchedEffect(state) { state.restoreWhenRowsArrive() }
    StardewColumnsLazyColumn(state, modifier = modifier, contentPadding = contentPadding) {
        item(key = "stardew.list.header") {
            StardewListHeader(
                placeholder = placeholder,
                search = search,
                onSearchChange = onSearchChange,
                changedCount = changedCount,
                onOpenSheet = onOpenSheet,
                pills = pills,
                onSelectPill = onSelectPill,
            )
        }
        if (emptyState != null) {
            item(key = "stardew.list.empty") {
                StardewListEmptyState(emptyState, onClick = { onEmptyState(emptyState) })
            }
        } else {
            rows()
        }
    }
}

/**
 * A [StardewListScreen]'s scroll position, kept across a push and pop (iOS keeps a table's offset on Back; #113, note 3).
 *
 * A plain saved `LazyListState` loses its place when the list's rows arrive after the screen (a page popped back over a
 * list that loads on composition): its first measure sees only the header (every list that loads draws the header
 * alone until its rows come), clamps the restored index to it, and saves that. So a restored position is also held here
 * as [pending], and settled once, when the rows first arrive ([restoreWhenRowsArrive]): applied if the list has an item
 * at its index, else the list goes to its last item (a table keeps its offset clamped to its content). A scroll by the
 * player first drops it. While it is held, a save keeps the held position, not the clamped one, so a page pushed before
 * the rows arrive still comes back to it.
 *
 * A list must draw its rows in one step: a list that showed a few rows first and the rest later would settle on the
 * first few (clamped), as if the list had come back shorter. While it loads a list draws only its header, and a loaded
 * list never draws its header alone: with no rows it draws its empty-state row (a header-only first measure is what
 * [restoreWhenRowsArrive] still treats as loading).
 */
@Stable
internal class StardewListScrollState(index: Int = 0, offset: Int = 0, unit: Int = index, height: Int = 0) {
    val list = LazyListState(index, offset)

    /** The list's columns (ASV-672): all one-column items until a [StardewColumnsLazyColumn] counts them. */
    val columns = StardewColumnsState()

    /** The restored position still to settle: null on a new list, and once settled or given up. */
    var pending: Position? by mutableStateOf(if (index > 0 || offset > 0) Position(index, offset, unit, height) else null)
        private set

    /**
     * A saved place: the lazy item and the offset in it, and [unit], the item's place in the one-column list, which
     * holds when the window has a different number of columns on the way back. [height] is the item's height when it was
     * saved (0 when not known): an item whose words wrap differently at another width keeps the same share of itself
     * above the top edge (ASV-673).
     */
    @Immutable
    data class Position(val index: Int, val offset: Int, val unit: Int, val height: Int = 0)

    /** Scrolls to [position] in the layout the list has now; an offset holds only in the same lazy item. */
    private suspend fun scrollTo(position: Position, itemCount: Int = Int.MAX_VALUE) {
        val index = columns.lazyIndexOf(position.unit)
        when {
            itemCount <= index -> list.scrollToItem(itemCount - 1)
            index == position.index -> {
                list.scrollToItem(index, position.offset)
                if (position.offset > 0 && position.height > 0) keepShare(position)
            }
            else -> list.scrollToItem(index)
        }
    }

    /**
     * Scales [position]'s offset when its item is now another height than when it was saved, so a shorter item does not
     * push the list past it (BACKLOG: the villager page after a rotation).
     */
    private suspend fun keepShare(position: Position) {
        list.scrollToItem(position.index)
        val height = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == position.index }?.size ?: return
        val offset = (position.offset.toLong() * height / position.height).toInt()
        list.scrollToItem(position.index, offset.coerceIn(0, maxOf(0, height - 1)))
    }

    /**
     * Settles [pending] once. A first measure with anything past the header has its rows: the `LazyListState` restored
     * itself there, or clamped to the last item. A first measure of the header alone waits for the rows (the item count
     * grows), then scrolls to the held position, or to the last item when the list is shorter. A player's scroll before
     * that drops it.
     */
    suspend fun restoreWhenRowsArrive() {
        val target = pending ?: return
        val first = snapshotFlow { list.layoutInfo.totalItemsCount }.first { it > 0 }
        if (first <= HEADER_ITEMS) {
            val (scrolling, count) = snapshotFlow { list.isScrollInProgress to list.layoutInfo.totalItemsCount }
                .first { (scrolling, count) -> scrolling || count > first }
            if (!scrolling) scrollTo(target, count)
        } else if (!list.isScrollInProgress && columns.lazyIndexOf(target.unit) != target.index) {
            // Saved with another number of columns: the list restored its item index, which is another row now.
            scrollTo(target)
        }
        pending = null
    }

    /**
     * Settles [pending] once [ready] says every row is there, for a page whose late rows can sit above the held position
     * or arrive after rows the first measure already drew (ASV-693). A player's scroll before that drops it. It also
     * waits for the list's first measure, so rows that are ready at once are not scrolled to before the list has counted
     * its items and columns.
     */
    suspend fun restoreOnceReady(ready: () -> Boolean) {
        val target = pending ?: return
        val (scrolling, _) = snapshotFlow {
            list.isScrollInProgress to (ready() && list.layoutInfo.totalItemsCount > 0)
        }.first { (scrolling, done) -> scrolling || done }
        // No wait for a frame: applying the rows' change recounts the list's items before this resumes.
        if (!scrolling) scrollTo(target)
        pending = null
    }

    companion object {
        /** The items a [StardewListScreen] draws before its rows: its header. */
        private const val HEADER_ITEMS = 1

        val Saver: Saver<StardewListScrollState, *> = listSaver<StardewListScrollState, Int>(
            save = { state ->
                val held = state.pending
                if (held != null) {
                    listOf(held.index, held.offset, held.unit, held.height)
                } else {
                    val index = state.list.firstVisibleItemIndex
                    val height = state.list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.size ?: 0
                    listOf(index, state.list.firstVisibleItemScrollOffset, state.columns.unitOf(index), height)
                }
            },
            restore = { StardewListScrollState(it[0], it[1], it[2], it.getOrElse(3) { 0 }) },
        )
    }
}

/**
 * The saved scroll position of a page's own `LazyColumn` (its `state` is the result's `list`) whose rows are read after
 * the page is drawn: kept until [ready], then applied ([StardewListScrollState.restoreOnceReady]).
 */
@Composable
internal fun rememberLateRowsScrollState(ready: Boolean): StardewListScrollState {
    val state = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
    val currentReady by rememberUpdatedState(ready)
    LaunchedEffect(state) { state.restoreOnceReady { currentReady } }
    return state
}

/** A row's place in a [StardewListScreen] or hub: `space.s` from each side (iOS `RowMetric.glassInset`). */
fun Modifier.stardewRowInset(): Modifier = padding(horizontal = StardewRowMetric.glassInset)
