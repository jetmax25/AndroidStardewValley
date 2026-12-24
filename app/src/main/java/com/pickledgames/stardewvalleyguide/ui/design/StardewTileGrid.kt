package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlin.math.ceil

/**
 * What a framed tile shows. The design system knows no villager, gift or dish: the caller hands
 * over the words and the art by iOS asset name; a name with no sprite is a blank of the same size.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewTiles.swift` (`StardewTileForm`).
 */
@Immutable
sealed interface StardewTileForm {
    /** The caption, read by TalkBack as the tile's name. */
    val name: String

    /** A sprite beside a name that wraps (iOS `.name`, legacy [L05]). */
    data class Name(override val name: String, val sprite: String?) : StardewTileForm

    /**
     * A display-face name over a framed portrait, with up to two gifts beside it (iOS `.villager`,
     * legacy [L01]). Drawn as iOS's SwiftUI tile draws it: the frame always shows, with or without
     * gifts. Legacy's one-piece quick-info art is [VillagerComposite], unframed.
     */
    data class Villager(
        override val name: String,
        val portrait: String?,
        val gifts: List<String?> = emptyList(),
    ) : StardewTileForm

    /**
     * A display-face name over one finished picture that carries its own frame and gifts, such as legacy's
     * `Villager_<Name>` quick-info art (iOS `.villager` with no gifts in the UIKit `StardewTileView`,
     * SVG-170). The picture fills the tile's width at [aspect] (width over height), pinned to the tile's
     * bottom with one hairline between it and the name above; in a taller row the name takes the slack,
     * its text centred in it, so the pictures line up along the row's bottom (iOS pins the frame to the
     * tile's bottom and stretches the name label, `StardewTiles.swift:524, 536, 587-594`). No frame or
     * fill of the tile's is drawn around it. iOS reads the aspect from
     * the image (0.5 tall without one, [DEFAULT_ASPECT]); the caller hands it over so the tile is laid
     * out before the art decodes. An aspect of 0, a negative or a non-finite one draws at
     * [DEFAULT_ASPECT] ([drawnAspect]).
     */
    data class VillagerComposite(
        override val name: String,
        val art: String?,
        val aspect: Float = DEFAULT_ASPECT,
    ) : StardewTileForm {
        /** The aspect the tile draws at: [aspect] when it is a finite positive number, else [DEFAULT_ASPECT]. */
        val drawnAspect: Float
            get() = if (aspect.isFinite() && aspect > 0f) aspect else DEFAULT_ASPECT

        companion object {
            /** iOS's width over height when the picture is missing: half as tall as wide. */
            const val DEFAULT_ASPECT: Float = 2f
        }
    }

    /** A sprite, `x1`, and the name under them (iOS `.ingredient`, legacy [L20]). */
    data class Ingredient(override val name: String, val sprite: String?, val count: Int) : StardewTileForm

    /** The name's text role. A villager tile's name is `villagerTileName` (20), not `villagerName` (24): iOS rule 06. */
    val nameRole: StardewTextRole
        get() = if (this is Villager || this is VillagerComposite) StardewTextRole.VillagerTileName else StardewTextRole.Tile

    /** What TalkBack reads after the name: the ingredient count; null for the other forms. */
    val spokenValue: String?
        get() = (this as? Ingredient)?.count?.toString()
}

/**
 * One entry of a tile's long-press menu, such as Gifts' "Gave as gift today". A disabled entry
 * still shows in the menu, dimmed, does nothing when tapped, and is left out of the TalkBack
 * actions (iOS: a custom action has no disabled state).
 *
 * iOS source: `StardewTiles.swift` (`StardewTileMenuAction`). iOS reads `isEnabled` as a closure
 * each time the menu opens; in Compose the caller's state recomposes the tile, so it is a value.
 */
@Immutable
data class StardewTileMenuAction(
    val title: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * A tile and what a tap on it does. A null [onClick] is inert: no button role, no tap. A non-empty
 * [menuActions] gives the tile a long-press menu and the same entries as TalkBack custom actions.
 * [testTag], when set, tags the tile's one semantics node for a screen's tests (Android only).
 * [key], when set, is the tile's id (Android only): when every tile of a section has one, the ids are
 * distinct and none holds `|`, [stardewTileItems] keys each row by its tiles' ids; otherwise the
 * section's rows keep their position keys. A row is one lazy item, so a tile's state moves with it
 * only when its whole row moves unchanged (the same tiles, in the same order).
 *
 * iOS source: `StardewTiles.swift` (`StardewTileItem`).
 */
@Immutable
data class StardewTileItem(
    val form: StardewTileForm,
    val onClick: (() -> Unit)? = null,
    val menuActions: List<StardewTileMenuAction> = emptyList(),
    val testTag: String? = null,
    val key: String? = null,
)

/**
 * A run of tiles under an optional plank, as the Gifts list's categories and the villager detail's
 * reactions are. iOS source: `StardewTiles.swift` (`StardewTileSection`).
 */
@Immutable
data class StardewTileSection(
    val items: List<StardewTileItem>,
    val header: StardewPlankForm? = null,
)

/**
 * The tile's one metrics source (iOS `TileMetric`): spacing from the tokens, art from
 * [StardewNamedSize.Tile]. Sprites grow with `body`, as iOS's `@ScaledMetric(relativeTo: .body)`.
 */
internal object StardewTileMetric {
    val spacing = StardewSpace.s
    val padding = StardewSpace.xs

    /** Between a sprite and the text or count beside it. */
    val gap = StardewSpace.xxs

    /** Between a name and the frame under it, the gifts and their column. */
    val hairline = StardewSpace.hairline

    /** A name sprite's inset beyond [padding], so it clears the frame's corner. */
    val nameSpriteInset = StardewSpace.hairline

    /** The hit target a name tile never draws under. */
    val minimumHeight = StardewNamedSize.Button.minimumHeight
}

/**
 * How many tiles share a row (iOS GUIDELINES rule 06, `StardewTileColumns` in `StardewTiles.swift`
 * at `034ccf35`, lines 102-194): **the most, at most three, at which every tile holds the widest
 * word of its name whole**, measured in the tile's own font at the text size now; else one. So a
 * name never breaks inside a word by the font scale alone.
 *
 * The row is the container less [StardewTileMetric.spacing] each side; a tile is the row less the
 * spacing between tiles, divided by the columns; the name's width is the tile less its form's text
 * inset. The text-size rule ([countForTextGrowth]) is only the count when there is no width yet.
 */
object StardewTileColumns {
    /** Never more tiles to a row. */
    const val MAXIMUM: Int = 3

    /** iOS `accessibilityMedium` (AX1): body 28 pt over its default 17. */
    private const val TWO_COLUMN_GROWTH: Float = 28f / 17f

    /** iOS `accessibilityExtraLarge` (AX3): body 40 pt over 17. */
    private const val ONE_COLUMN_GROWTH: Float = 40f / 17f

    /** Before a width is known: three, two from AX1's text size, one from AX3's (iOS `count(for:)`). */
    fun countForTextGrowth(growth: Float): Int = when {
        growth >= ONE_COLUMN_GROWTH -> 1
        growth >= TWO_COLUMN_GROWTH -> 2
        else -> MAXIMUM
    }

    /** The row inside a container [width] wide: [StardewTileMetric.spacing] off each side. */
    fun rowWidth(width: Dp): Dp = maxOf(width - StardewTileMetric.spacing * 2, 0.dp)

    /** One tile's width in a row of [columns]. */
    fun tileWidth(columns: Int, rowWidth: Dp): Dp {
        val n = maxOf(columns, 1)
        return (rowWidth - StardewTileMetric.spacing * (n - 1)) / n
    }

    /** What the tile takes from the name's width: the insets the tile lays the name in. [nameSprite] is the scaled name sprite. */
    fun textInset(form: StardewTileForm, nameSprite: Dp): Dp = when (form) {
        is StardewTileForm.Villager, is StardewTileForm.VillagerComposite -> 0.dp
        is StardewTileForm.Ingredient -> StardewTileMetric.padding * 2
        is StardewTileForm.Name -> StardewTileMetric.padding + StardewTileMetric.nameSpriteInset + nameSprite +
            StardewTileMetric.gap + StardewTileMetric.padding
    }

    /**
     * The rule itself: the largest n in 3, 2 at which each form's [widestWord] fits its text width,
     * else 1. A [containerWidth] of 0 falls back to [countForTextGrowth] with [textGrowth].
     */
    fun count(
        forms: List<StardewTileForm>,
        containerWidth: Dp,
        nameSprite: Dp,
        textGrowth: Float = 1f,
        widestWord: (StardewTileForm) -> Dp,
    ): Int {
        val row = rowWidth(containerWidth)
        if (row <= 0.dp) return countForTextGrowth(textGrowth)
        val measured = forms.map { it to widestWord(it) }
        for (columns in MAXIMUM downTo 2) {
            if (measured.all { (form, word) -> word <= tileWidth(columns, row) - textInset(form, nameSprite) }) return columns
        }
        return 1
    }

    /** [items] in rows of [columns], the last one short. iOS: `StardewTileColumns.rows`. */
    fun <T> rows(items: List<T>, columns: Int): List<List<T>> = items.chunked(maxOf(columns, 1))
}

/** The widest space-separated word of [name] in [style], rounded up to a whole dp. */
private fun widestWord(name: String, style: TextStyle, density: Density, measure: (String, TextStyle) -> Int): Dp =
    name.split(' ').filter { it.isNotEmpty() }.maxOfOrNull { word ->
        with(density) { ceil(measure(word, style).toDp().value).dp }
    } ?: 0.dp

/**
 * The column count for [forms] in a container [containerWidth] wide, at the text size now
 * ([StardewTileColumns]). Words are measured in each form's own font; the count is kept until the
 * forms, the width, the font or the text size change.
 */
@Composable
fun rememberStardewTileColumns(forms: List<StardewTileForm>, containerWidth: Dp): Int {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val tileStyle = StardewTheme.textStyle(StardewTextRole.Tile)
    val villagerStyle = StardewTheme.textStyle(StardewTextRole.VillagerTileName)
    val nameSprite = scaledSize(StardewNamedSize.Tile.nameSprite, StardewTextStyle.Body)
    val growth = with(density) { StardewTextStyle.Body.defaultSize.sp.toDp().value } / StardewTextStyle.Body.defaultSize
    return remember(forms, containerWidth, tileStyle, villagerStyle, nameSprite, density, growth) {
        val cache = HashMap<Pair<String, Boolean>, Dp>()
        StardewTileColumns.count(forms, containerWidth, nameSprite, growth) { form ->
            val villager = form.nameRole == StardewTextRole.VillagerTileName
            cache.getOrPut(form.name to villager) {
                widestWord(form.name, if (villager) villagerStyle else tileStyle, density) { word, style ->
                    measurer.measure(word, style, softWrap = false, maxLines = 1).size.width
                }
            }
        }
    }
}

/**
 * One framed tile (iOS `StardewTile`): one TalkBack stop named by its caption, a button when it has
 * an action, with its enabled menu entries as custom actions. The frame and sprites are art, hidden
 * from TalkBack. The caption wraps and never truncates; the tile grows with it. A long press opens
 * the menu ([StardewTileMenu]) when the item has entries.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StardewTile(item: StardewTileItem, modifier: Modifier = Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    val hasMenu = item.menuActions.isNotEmpty()
    val interaction = remember { MutableInteractionSource() }
    val gestures = when {
        item.onClick != null -> Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onLongClick = if (hasMenu) ({ menuOpen = true }) else null,
            onClick = item.onClick,
        )
        hasMenu -> Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { menuOpen = true }) }
        else -> Modifier
    }
    Box(
        modifier = modifier
            .then(gestures)
            .clearAndSetSemantics {
                contentDescription = item.form.name
                item.testTag?.let { testTag = it }
                item.form.spokenValue?.let { stateDescription = it }
                if (item.onClick != null) {
                    role = Role.Button
                    onClick { item.onClick.invoke(); true }
                }
                val enabled = item.menuActions.filter { it.enabled }
                if (enabled.isNotEmpty()) {
                    customActions = enabled.map { entry -> CustomAccessibilityAction(entry.title) { entry.onClick(); true } }
                }
            },
    ) {
        StardewTileContent(item.form)
        if (menuOpen && hasMenu) {
            StardewTileMenu(item.menuActions, onDismiss = { menuOpen = false })
        }
    }
}

@Composable
private fun StardewTileContent(form: StardewTileForm) {
    val pad = StardewTileMetric.padding
    when (form) {
        is StardewTileForm.Name -> {
            val sprite = scaledSize(StardewNamedSize.Tile.nameSprite, StardewTextStyle.Body)
            StardewTileFrame(Modifier.fillMaxSize().defaultMinSize(minHeight = StardewTileMetric.minimumHeight)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StardewTileMetric.gap),
                    modifier = Modifier.fillMaxWidth().padding(pad),
                ) {
                    StardewArtImage(form.sprite, Modifier.padding(start = StardewTileMetric.nameSpriteInset).size(sprite))
                    TileText(form.name, form.nameRole, Modifier.weight(1f))
                }
            }
        }
        is StardewTileForm.Ingredient -> {
            val sprite = scaledSize(StardewNamedSize.Tile.ingredientSprite, StardewTextStyle.Body)
            StardewTileFrame(Modifier.fillMaxSize()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(StardewTileMetric.hairline),
                    modifier = Modifier.fillMaxWidth().padding(pad),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(StardewTileMetric.gap),
                    ) {
                        StardewArtImage(form.sprite, Modifier.size(sprite))
                        Text(tr("x%lld", form.count), style = StardewTheme.textStyle(StardewTextRole.RowTitle))
                    }
                    TileText(form.name, form.nameRole, Modifier.fillMaxWidth())
                }
            }
        }
        is StardewTileForm.Villager -> {
            val portrait = scaledSize(StardewNamedSize.Tile.portrait, StardewTextStyle.Body)
            val gifts = form.gifts.take(2)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(StardewTileMetric.hairline),
                modifier = Modifier.fillMaxSize(),
            ) {
                TileText(form.name, form.nameRole, Modifier.fillMaxWidth())
                StardewTileFrame(Modifier.fillMaxWidth().weight(1f, fill = true)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(StardewTileMetric.hairline, Alignment.CenterHorizontally),
                        modifier = Modifier.height(IntrinsicSize.Min).padding(pad),
                    ) {
                        StardewPortraitArt(form.portrait, Modifier.weight(1f, fill = false).heightIn(max = portrait).aspectRatio(1f))
                        if (gifts.isNotEmpty()) {
                            Column(
                                Modifier
                                    .width(portrait / 2)
                                    .fillMaxHeight()
                                    .background(StardewTheme.colors.surfaceCard)
                                    .padding(StardewTileMetric.hairline),
                            ) {
                                gifts.forEach { StardewArtImage(it, Modifier.fillMaxWidth().weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        is StardewTileForm.VillagerComposite -> {
            // iOS `StardewTiles.swift:517-537`: the name, one hairline, then the picture at its own aspect
            // filling the width; the frame view is not drawn (`isDrawn = false`). The picture's frame is pinned to the
            // tile's bottom at the picture's own height (`pinFrameToSelf(top: nil)`, :524, :536, :587-594) and the name
            // label stretches from the top down to it, its text centred vertically as a UILabel draws it; the row is
            // `.fill` (:710-711). So a taller row's slack goes to the name, centred, and the art lines up at the bottom.
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().weight(1f)) {
                    TileText(form.name, form.nameRole, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(StardewTileMetric.hairline))
                StardewPortraitArt(form.art, Modifier.fillMaxWidth().aspectRatio(form.drawnAspect))
            }
        }
    }
}

@Composable
private fun TileText(text: String, role: StardewTextRole, modifier: Modifier) {
    Text(text, style = StardewTheme.textStyle(role), textAlign = TextAlign.Center, modifier = modifier)
}

/**
 * Up to [columns] tiles side by side at one shared height: the tallest caption sets the row's
 * height and every tile is drawn to it; a short row keeps the column width (iOS `StardewTileRow`).
 * Not lazy: one row is one item of a parent lazy list ([stardewTileItems]).
 */
@Composable
fun StardewTileRow(items: List<StardewTileItem>, columns: Int, modifier: Modifier = Modifier) {
    val n = maxOf(columns, 1)
    Row(
        horizontalArrangement = Arrangement.spacedBy(StardewTileMetric.spacing),
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
    ) {
        items.take(n).forEach { StardewTile(it, Modifier.weight(1f).fillMaxHeight()) }
        repeat(n - minOf(items.size, n)) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * Emits [sections] into a parent `LazyColumn` (iOS `StardewTileTableViewController`'s rows): each
 * section's plank (sticky when [stickyHeaders], as iOS's pinned section headers), then one lazy item
 * per row of [columns] tiles, inset by [StardewTileMetric.spacing]. [columns] comes from
 * [rememberStardewTileColumns] over every tile the list can show, measured at the list's width, so
 * a screen whose whole content is one lazy list (Villager detail) puts its tiles in the same list.
 * [keyPrefix] keeps the keys unique beside the parent's own items. A section whose tiles all carry
 * distinct [StardewTileItem.key]s without `|` keys its rows by those ids, so a row that moves whole
 * keeps its nodes; any other section keys its rows by position.
 */
@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.stardewTileItems(
    sections: List<StardewTileSection>,
    columns: Int,
    stickyHeaders: Boolean = true,
    keyPrefix: String = "stardew-tiles",
) {
    sections.forEachIndexed { sectionIndex, section ->
        if (section.items.isEmpty()) return@forEachIndexed
        section.header?.let { header ->
            val key = "$keyPrefix-$sectionIndex-header"
            if (stickyHeaders) stickyHeader(key = key) { StardewPlank(header) } else item(key = key) { StardewPlank(header) }
        }
        val ids = section.items.map { it.key }
        val byId = ids.all { it != null && KEY_SEPARATOR !in it } && ids.toSet().size == ids.size
        StardewTileColumns.rows(section.items, columns).forEachIndexed { rowIndex, row ->
            val key = if (byId) {
                "$keyPrefix-$sectionIndex-id-${row.joinToString(KEY_SEPARATOR) { it.key.orEmpty() }}"
            } else {
                "$keyPrefix-$sectionIndex-$rowIndex-$columns"
            }
            item(key = key) {
                StardewTileRow(
                    row,
                    columns,
                    Modifier.padding(horizontal = StardewTileMetric.spacing, vertical = StardewTileMetric.spacing / 2),
                )
            }
        }
    }
}

/** Joins a row's tile ids into its lazy key; a section with an id holding it keys by position. */
private const val KEY_SEPARATOR: String = "|"

/**
 * Tile sections in their own lazy list, the columns following its width and the text size (iOS
 * `StardewTileGridView`). For tiles inside a screen's own lazy list, use [stardewTileItems]; inside
 * a non-lazy scrolling column, [StardewTileStack]. No paging: a lazy list composes only the rows on
 * screen, which is what iOS's paging (SVG-486) bought its table.
 */
@Composable
fun StardewTileGrid(sections: List<StardewTileSection>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val columns = rememberStardewTileColumns(remember(sections) { sections.flatMap { s -> s.items.map { it.form } } }, maxWidth)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = askBubblePadding()) {
            stardewTileItems(sections, columns)
        }
    }
}

/**
 * Tile sections as a plain column of planks and rows that sizes itself, for a non-lazy scrolling
 * stack (iOS `StardewTileStack`). It holds no scrolling of its own.
 */
@Composable
fun StardewTileStack(sections: List<StardewTileSection>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = rememberStardewTileColumns(remember(sections) { sections.flatMap { s -> s.items.map { it.form } } }, maxWidth)
        Column {
            sections.filter { it.items.isNotEmpty() }.forEach { section ->
                section.header?.let { StardewPlank(it) }
                StardewTileColumns.rows(section.items, columns).forEach { row ->
                    StardewTileRow(
                        row,
                        columns,
                        Modifier.padding(horizontal = StardewTileMetric.spacing, vertical = StardewTileMetric.spacing / 2),
                    )
                }
            }
        }
    }
}

/**
 * A tile's long-press menu: its entries in order on an opaque [StardewColors.surfaceOnArt] plate
 * (`radius.card`), under the tile or above it when there is no room. A tap on an enabled entry runs
 * it and closes the menu; a disabled entry is dimmed to [StardewNamedSize.Button.DISABLED_TEXT_ALPHA]
 * and does nothing; a tap outside closes it. iOS draws the system context menu (`UIContextMenuInteraction`,
 * `.contextMenu`); Android has no equivalent system menu that is not Material, so it is drawn here.
 */
@Composable
fun StardewTileMenu(actions: List<StardewTileMenuAction>, onDismiss: () -> Unit) {
    Popup(
        popupPositionProvider = TileMenuPosition,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .background(StardewTheme.colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                .padding(vertical = StardewSpace.xs),
        ) {
            actions.forEach { entry ->
                Text(
                    entry.title,
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = StardewTileMetric.minimumHeight)
                        .clickable(
                            enabled = entry.enabled,
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            onDismiss()
                            entry.onClick()
                        }
                        .alpha(if (entry.enabled) 1f else StardewNamedSize.Button.DISABLED_TEXT_ALPHA)
                        .padding(horizontal = StardewSpace.l, vertical = StardewSpace.m),
                )
            }
        }
    }
}

/** Under the tile, centred on it and kept in the window; above it when it does not fit below. */
private object TileMenuPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2)
            .coerceIn(0, maxOf(windowSize.width - popupContentSize.width, 0))
        val below = anchorBounds.bottom
        val y = if (below + popupContentSize.height <= windowSize.height) below else maxOf(anchorBounds.top - popupContentSize.height, 0)
        return IntOffset(x, y)
    }
}
