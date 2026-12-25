package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * One entry of a [StardewMenuButton]'s drop-down: [id] is what `onChoose` receives, [title] the words drawn, and
 * [isChosen] puts the check mark on it (iOS `UIAction.state == .on`).
 */
data class StardewMenuOption(val id: String, val title: String, val isChosen: Boolean)

/**
 * How a [StardewMenuButton] is drawn. [Filled] is [StardewButton]'s look; [Row] is iOS's plain button on the row
 * glass (`FarmCreatorViewController.typeButton`): `surfaceRow`, `rowTitleCompact` in `textPrimary`, the words at
 * the leading edge.
 */
enum class StardewMenuButtonLook { Filled, Row }

/**
 * A Stardew button whose tap opens a drop-down of [options] (iOS `UIButton.stardew(title:)` with
 * `showsMenuAsPrimaryAction` and a `UIMenu` of `UIAction`s, as the Community Center slot's "Change").
 *
 * By default ([look] [StardewMenuButtonLook.Filled]) the button is [StardewButton]'s look ([StardewButtonMetric]: `rowTitle` in `textOnFill` on `fillButton`,
 * `radius.card`, 20/12 padding, 44 dp minimum, 85% when pressed), as wide as its title, as iOS's button beside a
 * spacer. A [modifier] that sets a minimum size (`fillMaxWidth()`, `widthIn(min = …)`) widens the button itself, the
 * title centred in it. The drop-down lists [options] in order on an opaque `surfaceOnArt` plate (`radius.card`) under the button
 * (above when there is no room), each 44 dp in `body`, the chosen one with a check mark in its leading slot; a
 * list taller than the window scrolls, as iOS's menu does. Picking one closes the drop-down and calls [onChoose] with
 * its id; a tap outside or Back closes it.
 *
 * TalkBack: one stop, a button named [title] with [value] (the shown choice) as its state description; each option
 * is a stop of its own, the chosen one `selected`. No Material ripple (D3).
 *
 * iOS source: `Packages/CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterSlotHeader.swift`
 * (lines 1-65) and `Packages/CoreUI/Sources/CoreUI/Components/StardewButton.swift`. iOS draws the system menu;
 * Android has no system menu that is not Material, so it is drawn here, as [StardewTileMenu] is.
 */
@Composable
fun StardewMenuButton(
    title: String,
    options: List<StardewMenuOption>,
    value: String?,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
    look: StardewMenuButtonLook = StardewMenuButtonLook.Filled,
) {
    val isRow = look == StardewMenuButtonLook.Row
    var expanded by rememberSaveable { mutableStateOf(false) }
    val colors = StardewTheme.colors
    val reduceMotion = StardewMotion.rememberReduceMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val opacity by animateFloatAsState(
        targetValue = if (pressed) StardewButtonMetric.PRESSED_OPACITY else 1f,
        animationSpec = StardewMotion.press.spec(reduceMotion),
        label = "menuButtonPressed",
    )
    Box(modifier, propagateMinConstraints = true) {
        Box(
            contentAlignment = if (isRow) Alignment.CenterStart else Alignment.Center,
            modifier = Modifier
                .defaultMinSize(minHeight = StardewButtonMetric.minimumHeight)
                .alpha(opacity)
                .background(
                    if (isRow) colors.surfaceRow else colors.fillButton,
                    RoundedCornerShape(if (isRow) StardewRadius.field else StardewButtonMetric.cornerRadius),
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = { expanded = true },
                )
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = title
                    if (value != null) stateDescription = value
                }
                .padding(
                    horizontal = if (isRow) StardewSpace.m else StardewButtonMetric.paddingHorizontal,
                    vertical = if (isRow) StardewSpace.s else StardewButtonMetric.paddingVertical,
                ),
        ) {
            Text(
                text = title,
                style = if (isRow) {
                    StardewTheme.textStyle(StardewTextRole.RowTitleCompact).copy(color = colors.textPrimary)
                } else {
                    StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textOnFill)
                },
                textAlign = if (isRow) TextAlign.Start else TextAlign.Center,
            )
        }
        if (expanded) {
            StardewMenuDropDown(
                options = options,
                onDismiss = { expanded = false },
                onChoose = { id ->
                    expanded = false
                    onChoose(id)
                },
            )
        }
    }
}

@Composable
private fun StardewMenuDropDown(options: List<StardewMenuOption>, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    val colors = StardewTheme.colors
    Popup(
        popupPositionProvider = MenuButtonPosition,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                // ASV-523: a list taller than the window scrolls, as iOS's UIMenu does (the Map's 21 hours).
                .verticalScroll(rememberScrollState())
                .padding(vertical = StardewSpace.xs),
        ) {
            options.forEach { option ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = StardewMenuButtonMetric.optionMinimumHeight)
                        .selectable(
                            selected = option.isChosen,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onChoose(option.id) },
                        )
                        .padding(horizontal = StardewSpace.l, vertical = StardewSpace.m),
                ) {
                    Box(Modifier.size(StardewMenuButtonMetric.checkSide), contentAlignment = Alignment.Center) {
                        if (option.isChosen) CheckMark()
                    }
                    Spacer(Modifier.width(StardewSpace.s))
                    Text(option.title, style = StardewTheme.textStyle(StardewTextRole.Body))
                }
            }
        }
    }
}

/** The chosen option's mark: a tick in the body text's colour, drawn so it never depends on a font glyph. */
@Composable
private fun CheckMark() {
    val color = StardewTheme.textStyle(StardewTextRole.Body).color
    Canvas(Modifier.size(StardewMenuButtonMetric.checkSide)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.15f, h * 0.55f)
            lineTo(w * 0.40f, h * 0.80f)
            lineTo(w * 0.85f, h * 0.25f)
        }
        drawPath(path, color, style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Under the button at its leading edge, kept in the window; above it when it does not fit below. */
private object MenuButtonPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val start = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right - popupContentSize.width
        val x = start.coerceIn(0, maxOf(windowSize.width - popupContentSize.width, 0))
        val below = anchorBounds.bottom
        val y = if (below + popupContentSize.height <= windowSize.height) below else maxOf(anchorBounds.top - popupContentSize.height, 0)
        return IntOffset(x, y)
    }
}

/** The drop-down's metrics: 44 dp entries as the tile menu's, and the check mark's slot. */
internal object StardewMenuButtonMetric {
    val optionMinimumHeight = StardewNamedSize.Button.minimumHeight
    val checkSide = 16.dp
}
