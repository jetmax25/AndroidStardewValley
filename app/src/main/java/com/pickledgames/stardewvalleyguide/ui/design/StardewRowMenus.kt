package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A row's one removing action [actionName] (iOS `.accessibilityAction(named:)` and `.contextMenu`, and on the Notes rows
 * `NotesSwipeToDelete`, `NotesViews.swift:123-169` at `034ccf35`): the accessibility action handed to [content] (the
 * row clears and sets its own semantics, so it carries the action itself), a long press that opens a
 * [StardewPopupMenu] with [actionName], and, only when [swipe] is true, a leftward swipe past
 * [StardewRemovableRowMetric.swipeThreshold] that shows an [actionName] button beside the row (a rightward one hides
 * it), tagged [swipeTag]. No confirmation, as iOS (README decision 7). The Notes rows swipe (iOS has it there); My
 * plantings does not (iOS `PlantingsView.swift:70-73`). Moved here by ASV-541 from the two copies the
 * Notes rows and My plantings had.
 */
@Composable
internal fun StardewRemovableRow(
    actionName: String,
    onRemove: () -> Unit,
    swipe: Boolean,
    modifier: Modifier = Modifier,
    swipeTag: String? = null,
    content: @Composable (actions: List<CustomAccessibilityAction>) -> Unit,
) {
    val ownReveal = rememberSaveable { mutableStateOf(false) }
    var revealed by LocalStardewRowReveal.current ?: ownReveal
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val threshold = with(LocalDensity.current) { StardewRemovableRowMetric.swipeThreshold.toPx() }
    val across = remember { FloatArray(1) }
    val actions = remember(actionName, onRemove) { listOf(CustomAccessibilityAction(actionName) { onRemove(); true }) }
    val swiping = if (swipe) {
        Modifier.draggable(
            orientation = Orientation.Horizontal,
            state = rememberDraggableState { delta -> across[0] += delta },
            onDragStarted = { across[0] = 0f },
            onDragStopped = {
                if (across[0] < -threshold) revealed = true else if (across[0] > threshold) revealed = false
            },
        )
    } else {
        Modifier
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        // The inset is inside the gestures, so a swipe that starts at the row's edge is still the row's.
        modifier = modifier
            .then(swiping)
            .pointerInput(Unit) {
                // On the Initial pass, before the row's own tap: a press held past the long-press timeout without
                // moving opens the menu, and the rest of that gesture is consumed so the row does not open too.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                .firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                        }
                    }
                    if (released == null) {
                        menuOpen = true
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }
            }
            .stardewRowInset(),
    ) {
        Box(Modifier.weight(1f)) {
            content(actions)
            if (menuOpen) {
                StardewPopupMenu(
                    options = listOf(actionName to { menuOpen = false; onRemove() }),
                    onDismiss = { menuOpen = false },
                )
            }
        }
        if (swipe && revealed) {
            StardewButton(
                title = actionName,
                onClick = {
                    revealed = false
                    onRemove()
                },
                // As wide as its words: the button fills the width it is given.
                modifier = Modifier.width(IntrinsicSize.Max).then(swipeTag?.let { Modifier.testTag(it) } ?: Modifier),
            )
        }
    }
}

/**
 * A small drop-down of [options] (words, action) over its anchor's trailing end, on an opaque `surfaceOnArt` plate
 * (`radius.card`), each 44 dp in `body`: the rows' long-press menu and the editors' pickers (iOS a system `Menu`,
 * drawn here as `StardewMenuButton`'s is). A tap outside or Back closes it. Moved here from
 * `ui/notes` by ASV-541.
 */
@Composable
internal fun StardewPopupMenu(options: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    val colors = StardewTheme.colors
    Popup(alignment = Alignment.TopEnd, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier
                .width(IntrinsicSize.Max)
                .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                .padding(vertical = StardewSpace.xs),
        ) {
            options.forEach { (title, action) ->
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = action,
                        )
                        .padding(horizontal = StardewSpace.l, vertical = StardewSpace.s),
                ) {
                    Text(title, style = StardewTheme.textStyle(StardewTextRole.Body))
                }
            }
        }
    }
}

/** [StardewRemovableRow]'s fixed values (iOS `NotesMetric`). */
internal object StardewRemovableRowMetric {
    /** How far a row is dragged sideways before the swipe counts (iOS `NotesMetric.swipeThreshold`, 50 pt). */
    val swipeThreshold = 50.dp
}
