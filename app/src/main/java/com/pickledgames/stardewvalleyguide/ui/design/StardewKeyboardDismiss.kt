package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import kotlin.math.abs

/**
 * The player's drag of a scrolling screen closes the keyboard (iOS `keyboardDismissMode = .onDrag` on its UIKit lists,
 * `.scrollDismissesKeyboard(.immediately)` and SwiftUI's default for scrolling content): the focused field loses focus,
 * and keeps its text. [scroll] is the interaction source of the scroll state this container scrolls with.
 *
 * Both signs are needed: the scroll has a drag ([DragInteraction]), and the finger has moved up or down past the touch
 * slop. A scroll the app makes (a restored position, a field brought into view, the keyboard resizing the screen) has no
 * finger (a nested-scroll connection would not do, as Compose reports those scrolls as user input too); a touch that
 * stops an animated scroll starts a drag without moving; and a finger that selects text in a field starts no drag.
 * TalkBack's scroll actions and a mouse wheel are not drags, and leave the keyboard open.
 *
 * Put it before `verticalScroll` in the chain: inside it, the node moves with the finger and sees no movement.
 */
@Composable
internal fun Modifier.closesKeyboardOnDrag(scroll: InteractionSource): Modifier {
    val focus = LocalFocusManager.current
    val drag = remember(scroll) { ScrollDrag() }
    LaunchedEffect(scroll, focus) {
        scroll.interactions.collect {
            when (it) {
                is DragInteraction.Start -> {
                    drag.scrolling = true
                    if (drag.moved) focus.clearFocus()
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> drag.scrolling = false
            }
        }
    }
    return pointerInput(drag, focus) {
        awaitEachGesture {
            // The initial pass: the movement is known before the scroll starts its drag.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            drag.moved = false
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) break
                if (!drag.moved && abs(change.position.y - down.position.y) > viewConfiguration.touchSlop) {
                    drag.moved = true
                    if (drag.scrolling) focus.clearFocus()
                }
            }
        }
    }
}

/** What [closesKeyboardOnDrag] knows of the gesture in progress. Read by no composition. */
private class ScrollDrag {
    var scrolling = false
    var moved = false
}
