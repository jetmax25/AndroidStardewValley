package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * What a row's trailing end says about its action, and how TalkBack hears the row (iOS GUIDELINES
 * "Accessories follow the action"). The caller names the action, never the mark.
 *
 * iOS source: `StardewRow.swift` (`StardewRowContent.Accessory`).
 */
@Immutable
sealed interface StardewRowAccessory {
    /** Opens something in the app, a push or a sheet: the pixel arrow, a button. */
    data object Opens : StardewRowAccessory

    /** Leaves the app: the external mark, a button, and the hint "Opens outside the app". */
    data object LeavesApp : StardewRowAccessory

    /** Acts where it is: no mark, still a button. */
    data object InPlace : StardewRowAccessory

    /** Trailing text, read as the row's value. No tap, no button role. */
    data class Value(val text: String) : StardewRowAccessory

    /** A static row: no mark, no tap, no role. */
    data object None : StardewRowAccessory

    /** The row does something when tapped, so it is a button and a 44 dp target. iOS: `Accessory.isAction`. */
    val isAction: Boolean
        get() = this == Opens || this == LeavesApp || this == InPlace
}

/**
 * The row's one metrics source (iOS `RowMetric`): spacing from the tokens, art sizes from
 * [StardewNamedSize.Row].
 */
internal object StardewRowMetric {
    /** The glass's inset from the list's edges. iOS: `RowMetric.glassInset`. */
    val glassInset = StardewSpace.s
    val paddingVertical = StardewSpace.xxs
    val paddingHorizontal = StardewSpace.xs
    val spacing = StardewSpace.xxs
    val lineSpacing = StardewSpace.hairline
    val boxInset = StardewSpace.xxs

    /** The space between two rows, half above and half below the glass. iOS: `StardewRowCell.gap`. */
    val gap = 2.dp

    /** The hit target, never smaller (iOS `StardewCheckbox.minimumSide`). */
    val minimumSide = StardewNamedSize.Button.minimumHeight

    /** Between the tags of a `tags` row. iOS: `RowMetric.statsSpacing`. */
    val statsSpacing = StardewSpace.s

    /** The `.leading` variant's text width before scaling: at least two digits. iOS: `RowMetric.leadingWidth`. */
    val leadingWidth = 36.dp

    /** A tag or heart icon at the default text size; it grows with `body` to [StardewNamedSize.Row.iconSideMaximum]. iOS: `RowMetric.iconSide`. */
    val iconSide = 24.dp
}

/** A row tag's or the hearts figure's icon side: 24 dp grown with `body`, capped at 40 (iOS `iconView`). */
@Composable
internal fun rowIconSide(): Dp =
    scaledSize(StardewRowMetric.iconSide, StardewTextStyle.Body, maximum = StardewNamedSize.Row.iconSideMaximum)

/**
 * Whether the text is at one of iOS's accessibility sizes (`isAccessibilityCategory`: body at 28 pt
 * or more, AX1), where the hearts figure goes under the title and tags go one to a line.
 */
@Composable
internal fun isAccessibilityTextSize(): Boolean {
    val body = StardewTextStyle.Body.defaultSize
    return with(LocalDensity.current) { body.sp.toDp().value } >= ACCESSIBILITY_BODY_SIZE
}

/** iOS `accessibilityMedium` (AX1)'s body size, the first accessibility size. */
private const val ACCESSIBILITY_BODY_SIZE = 28f

/**
 * One tag under a `tags` row's title: an optional icon (iOS asset name) and its figure, such as the
 * Friendship row's heart and "6/10", "Gifted today", the cake and "×8". A tag with no text is its
 * icon alone. [spokenLabel] is what TalkBack reads for it ("6 of 10 hearts"); the figure when null.
 *
 * iOS source: `StardewRow.swift` (`StardewRowStat`).
 */
@Immutable
data class StardewRowStat(
    val icon: String?,
    val text: String,
    val spokenLabel: String? = null,
)

/**
 * The `leading` variant's [text] before the sprite, such as a birthday's day, in `rowTitle`. TalkBack reads
 * [spokenLabel] ("Spring 4") after the title.
 *
 * iOS source: `StardewRow.swift` (`StardewRowContent.Variant.leading`).
 */
@Immutable
data class StardewRowLeading(val text: String, val spokenLabel: String)

/**
 * A control of the caller's own inside a [StardewRow]'s glass (ASV-265; iOS `StardewRowCell.accessory`, SVG-174):
 * drawn by [content] at the trailing end, after any figure and before the mark, and on its own line under the title at
 * the accessibility text sizes (iOS SVG-150), so the title keeps the row's width. The row stays the one TalkBack stop:
 * the control is reached through the row's custom action [actionLabel], which runs [onAction] (iOS adds the same action,
 * `ItemInfoDetailViewController.swift:220-231`). A touch on the control goes to the control, not the row.
 *
 * [button] is the titled plain button iOS puts there (the bundle screen's "Details").
 */
@Immutable
class StardewRowControl(
    val actionLabel: String,
    val onAction: () -> Unit,
    val content: @Composable () -> Unit,
) {
    companion object {
        /**
         * A titled plain button (iOS `UIButton.Configuration.plain()`, `ItemInfoDetailViewController.detailsButton`):
         * [title] in `body` with no fill, at least 44 dp each way, its tap and the row's custom action both [onClick].
         */
        fun button(title: String, onClick: () -> Unit): StardewRowControl =
            StardewRowControl(title, onClick) { StardewRowPlainButton(title, onClick) }
    }
}

/** The enclosing row's drag flag ([noteDrags]), for a control drawn inside it. */
private val LocalStardewRowDragged = compositionLocalOf { BooleanArray(1) }

/** The plain button of [StardewRowControl.button]: no fill, `body` text, a 44 dp minimum target, `s` insets. */
@Composable
private fun StardewRowPlainButton(title: String, onClick: () -> Unit) {
    val dragged = LocalStardewRowDragged.current
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .defaultMinSize(minWidth = StardewRowMetric.minimumSide, minHeight = StardewRowMetric.minimumSide)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = { if (!dragged[0]) onClick() },
            )
            .padding(StardewSpace.s),
    ) {
        Text(title, style = StardewTheme.textStyle(StardewTextStyle.Body))
    }
}

/**
 * Legacy's Stardew box, drawn from `Check` / `Uncheck`: 44 dp at the default text size, growing
 * with `title2` to 64, never under 44. A tap calls [onToggle]; it holds no state, sound or progress
 * logic. Alone it is its own TalkBack stop, a checkbox named [label]; inside a [StardewRow] the row
 * is the stop and says the state.
 *
 * iOS source: `StardewRow.swift` (`StardewCheckbox`, `StardewCheckboxView`).
 */
@Composable
fun StardewCheckbox(
    label: String,
    isChecked: Boolean,
    modifier: Modifier = Modifier,
    onToggle: (() -> Unit)? = null,
) {
    val side = maxOf(
        StardewRowMetric.minimumSide,
        scaledSize(StardewNamedSize.Row.boxSide, maximum = StardewNamedSize.Row.boxSideMaximum),
    )
    val clickable = if (onToggle != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Checkbox,
            onClick = onToggle,
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .size(side)
            .then(clickable)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Checkbox
                toggleableState = ToggleableState(isChecked)
                stateDescription = if (isChecked) StardewComponentStrings.DONE else StardewComponentStrings.NOT_DONE
                if (onToggle != null) onClick { onToggle(); true }
            }
            .padding(StardewRowMetric.boxInset),
    ) {
        StardewArtImage(
            iosName = if (isChecked) StardewArt.CHECK else StardewArt.UNCHECK,
            modifier = Modifier.matchParentSize(),
        )
    }
}

/**
 * The glass row (iOS GUIDELINES "Row"): an optional box, an optional sprite (the sprite lead), the
 * title in `rowTitle` with an optional second line in `body`, an optional trailing figure, and the
 * mark its [accessory] sets, on [StardewColors.surfaceRow]. Text wraps and never truncates.
 *
 * One TalkBack stop: it reads the title, the subtitle and the figure; a box's state is its state
 * ("Done", "Not done") and the box's toggle is a named custom action; an action row is a button,
 * with the hint for [StardewRowAccessory.LeavesApp].
 *
 * - [sprite]: an iOS asset name or `spriteKey`. [showsSprite] keeps the sprite's frame when the
 *   name has no sprite (a blank frame, never a stand-in). By default the frame shows when a name is given.
 * - [isChecked]: null draws no box (the check-off row is a row with a box).
 * - [onOpen]: the row's own tap. The box keeps its own tap, [onToggle]. A finger that has moved past touch slop
 *   opens, toggles and presses [control]'s button for nothing when it lifts, as iOS (BACKLOG 15.28): a swipe is not a tap.
 * - [leading]: the `leading` variant (Birthdays rows): [StardewRowLeading] before the sprite.
 * - [hearts]: the `hearts` variant (Heart Events rows, ASV-166): heart, the number, heart
 *   ([heartIcon]) at the trailing end, before the mark; under the title at the accessibility
 *   sizes. TalkBack reads "4 hearts" after the title.
 * - [actions]: further TalkBack custom actions, after the box's "Mark done" / "Mark not done" (the tracker list's
 *   "Open <title>", ASV-242). A modifier's own `customActions` would replace the box's action, as the row clears and
 *   sets its own semantics.
 * - [control]: a control inside the glass (ASV-265, iOS `StardewRowCell.accessory`), trailing before the mark, under
 *   the title at the accessibility sizes; its [StardewRowControl.actionLabel] is the row's last custom action. None by
 *   default.
 * - [tags]: the `tags` variant (Friendship rows' badges, ASV-166): a line of [StardewRowStat]s under
 *   the title, left to right, a tag that does not fit starting the next line; one to a line at the
 *   accessibility sizes. TalkBack reads each tag's spoken label after the title.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewRow.swift` (`StardewRow`, the
 * `.checklist`, `.leading`, `.subtitled`, `.hearts` and `.tags` variants).
 */
@Composable
fun StardewRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    sprite: String? = null,
    showsSprite: Boolean = sprite != null,
    isChecked: Boolean? = null,
    accessory: StardewRowAccessory = StardewRowAccessory.Opens,
    detail: String? = null,
    arrowPointsDown: Boolean = false,
    onToggle: (() -> Unit)? = null,
    onOpen: (() -> Unit)? = null,
    hearts: Int? = null,
    heartIcon: String? = StardewHeartMeter.HEART_ICON,
    tags: List<StardewRowStat> = emptyList(),
    actions: List<CustomAccessibilityAction> = emptyList(),
    control: StardewRowControl? = null,
    leading: StardewRowLeading? = null,
) {
    val colors = StardewTheme.colors
    val spriteSide = scaledSize(StardewNamedSize.Row.spriteSide, maximum = StardewNamedSize.Row.spriteSide * StardewNamedSize.Row.MAXIMUM_GROWTH)
    val arrowSide = scaledSize(StardewNamedSize.Row.arrowSide, maximum = StardewNamedSize.Row.arrowSideMaximum)
    val spokenParts = listOfNotNull(leading?.spokenLabel, hearts?.let { tr("%lld hearts", it) }) + tags.map { it.spokenLabel ?: it.text }
    val spokenLabel = (listOfNotNull(title, subtitle) + spokenParts + listOfNotNull(detail)).joinToString(", ")
    val accessibilitySize = (hearts != null || tags.isNotEmpty()) && isAccessibilityTextSize()
    val controlUnderTitle = control != null && isAccessibilityTextSize()
    val spokenValue = isChecked?.let { if (it) StardewComponentStrings.DONE else StardewComponentStrings.NOT_DONE }
        ?: (accessory as? StardewRowAccessory.Value)?.text
    // Whether the finger now down has moved past touch slop; read by the taps that end its gesture.
    val dragged = remember { BooleanArray(1) }
    val drags = if (onOpen != null || onToggle != null || control != null) Modifier.noteDrags(dragged) else Modifier
    val open = if (onOpen != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = if (accessory.isAction) Role.Button else null,
            onClick = { if (!dragged[0]) onOpen() },
        )
    } else {
        Modifier
    }
    val controlContent: @Composable () -> Unit = {
        CompositionLocalProvider(LocalStardewRowDragged provides dragged) { control?.content?.invoke() }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewRowMetric.spacing),
        modifier = modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
            .background(colors.surfaceRow)
            .then(drags)
            .then(open)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(
                    spokenLabel,
                    if (accessory == StardewRowAccessory.LeavesApp) StardewComponentStrings.OPENS_OUTSIDE_APP else null,
                ).joinToString(". ")
                spokenValue?.let { stateDescription = it }
                if (isChecked == true) selected = true
                if (accessory.isAction) role = Role.Button
                if (onOpen != null) onClick { onOpen(); true }
                val toggle = if (isChecked != null && onToggle != null) {
                    listOf(
                        CustomAccessibilityAction(
                            if (isChecked) StardewComponentStrings.MARK_NOT_DONE else StardewComponentStrings.MARK_DONE,
                        ) { onToggle(); true },
                    )
                } else {
                    emptyList()
                }
                val controlAction = listOfNotNull(
                    control?.let { c -> CustomAccessibilityAction(c.actionLabel) { c.onAction(); true } },
                )
                if (toggle.isNotEmpty() || actions.isNotEmpty() || controlAction.isNotEmpty()) {
                    customActions = toggle + actions + controlAction
                }
            }
            .padding(horizontal = StardewRowMetric.paddingHorizontal, vertical = StardewRowMetric.paddingVertical),
    ) {
        if (isChecked != null) {
            StardewCheckbox(
                label = title,
                isChecked = isChecked,
                onToggle = onToggle?.let { toggle -> { if (!dragged[0]) toggle() } },
            )
        }
        if (leading != null) {
            Text(
                leading.text,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle),
                modifier = Modifier.widthIn(min = scaledSize(StardewRowMetric.leadingWidth)),
            )
        }
        if (showsSprite) {
            StardewPortraitArt(sprite, Modifier.size(spriteSide))
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewRowMetric.lineSpacing),
            modifier = Modifier.weight(1f),
        ) {
            StardewWholeWordsText(title, StardewTheme.textStyle(StardewTextRole.RowTitle))
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary),
                )
            }
            if (hearts != null && accessibilitySize) HeartsFigure(hearts, heartIcon)
            if (tags.isNotEmpty()) TagsLine(tags, oneToALine = accessibilitySize)
            if (control != null && controlUnderTitle) controlContent()
        }
        if (hearts != null && !accessibilitySize) HeartsFigure(hearts, heartIcon)
        listOfNotNull(detail, (accessory as? StardewRowAccessory.Value)?.text).forEach { trailing ->
            Text(trailing, style = StardewTheme.textStyle(StardewTextRole.RowTitleCompact), textAlign = TextAlign.End)
        }
        if (control != null && !controlUnderTitle) controlContent()
        when (accessory) {
            StardewRowAccessory.Opens -> StardewArtImage(
                if (arrowPointsDown) StardewArt.DOWN else StardewArtTokens.ARROW,
                Modifier.size(arrowSide),
            )
            StardewRowAccessory.LeavesApp -> Icon(
                imageVector = StardewExternalMark.imageVector,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(arrowSide),
            )
            else -> Unit
        }
    }
}

/**
 * Sets [dragged] once the first finger down has moved past touch slop, until that gesture ends. It only watches:
 * nothing is consumed, so a list still scrolls and a swipe-to-remove row still swipes. The flag is read on the Main
 * pass, by the tap, and cleared after it, so a later keyboard or accessibility click is never dropped. A caller that
 * puts its own tap on a [StardewRow] (no `onOpen`) puts this before it and drops the tap while `dragged[0]`.
 */
internal fun Modifier.noteDrags(dragged: BooleanArray): Modifier = pointerInput(dragged) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var travel = Offset.Zero
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                // The finger's own steps, not its place in the row: a row can move under a still finger.
                if (change != null) travel += change.positionChangeIgnoreConsumed()
                if (travel.getDistance() > viewConfiguration.touchSlop) dragged[0] = true
                awaitPointerEvent(PointerEventPass.Final)
            } while (event.changes.any { it.pressed })
        } finally {
            dragged[0] = false
        }
    }
}

/**
 * The centred row (iOS `StardewRow(form: .centered)`, the `.centered` variant): [text] in
 * `rowTitleCompact`, centred and wrapping, on [StardewColors.surfaceRow], and nothing else: no box,
 * sprite, figure or mark, and no tap. One TalkBack stop that reads the text; with [isHeading] it is a
 * heading (item detail's "Needed for" group titles), so TalkBack can jump between groups.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewRow.swift` (`Variant.centered`,
 * `StardewRow.Form.centered`; its accessory defaults to none).
 */
@Composable
fun StardewCenteredRow(
    text: String,
    modifier: Modifier = Modifier,
    isHeading: Boolean = false,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
            .background(StardewTheme.colors.surfaceRow)
            .clearAndSetSemantics {
                contentDescription = text
                if (isHeading) heading()
            }
            .padding(horizontal = StardewRowMetric.paddingHorizontal, vertical = StardewRowMetric.paddingVertical),
    ) {
        Text(
            text,
            style = StardewTheme.textStyle(StardewTextRole.RowTitleCompact),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The `hearts` variant's heart, number, heart (iOS `StardewRowCell.configure`, `.hearts`). */
@Composable
private fun HeartsFigure(count: Int, icon: String?) {
    val side = rowIconSide()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewRowMetric.spacing),
    ) {
        StardewArtImage(icon, Modifier.size(side))
        Text("$count", style = StardewTheme.textStyle(StardewTextRole.RowTitle))
        StardewArtImage(icon, Modifier.size(side))
    }
}

/**
 * The colour a row tag's template icon (the Friendship list's `Gift_Icon`) draws in: black in
 * Light, white in Dark. iOS's `tagsLine` styles only the tag's text (`StardewPalette.textColor`);
 * its `artImage` sets no style, so a template icon takes SwiftUI's default `.primary`, the
 * scheme's primary label colour, not the window tint (`StardewRow.swift:1035-1037, 1182-1188` at
 * `034ccf35`, ASV-343). Chosen here, in the row-tag path only: no colour role stands for it.
 *
 * For the row-tag path only. A template image in a UIKit-drawn place (a hub icon, a button image,
 * the tab strip) takes the window tint, [StardewColors.tint], which is [StardewArtImage]'s default:
 * do not pass this colour there.
 */
internal fun rowTagTemplateColor(isDark: Boolean): Color = if (isDark) Color.White else Color.Black

/**
 * The `tags` variant's line: each tag's icon (none when null) and its figure in `body`, wrapping
 * onto more lines as needed, a tag never breaking; one to a line at the accessibility sizes (iOS
 * `tagsLine`, `StardewTagsFlowLayout`). A template icon draws in [rowTagTemplateColor].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsLine(tags: List<StardewRowStat>, oneToALine: Boolean) {
    val side = rowIconSide()
    val iconColor = rowTagTemplateColor(StardewTheme.isDark)
    val tag: @Composable (StardewRowStat) -> Unit = { stat ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewRowMetric.lineSpacing),
        ) {
            if (stat.icon != null) StardewArtImage(stat.icon, Modifier.size(side), templateColor = iconColor)
            if (stat.text.isNotEmpty()) Text(stat.text, style = StardewTheme.textStyle(StardewTextRole.Body))
        }
    }
    if (oneToALine) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewRowMetric.lineSpacing)) { tags.forEach { tag(it) } }
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(StardewRowMetric.statsSpacing),
            verticalArrangement = Arrangement.spacedBy(StardewRowMetric.lineSpacing),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) { tags.forEach { tag(it) } }
    }
}
