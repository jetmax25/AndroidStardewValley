package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What the foot of a scrolling screen leaves for the assistant bubble floating over its corner (iOS
 * `assistantBubbleClearance` and `keepLastRowClearOfAssistantBubble`): the bubble's 56 dp, its 12 dp above the tab
 * strip and 4 dp of air. It grows with the text as far as the bubble does. The shell provides it through
 * [LocalBubbleClearance] while the bubble shows; a screen drawn without the shell has none.
 */
object BubbleClearance {
    private val AT_DEFAULT_SIZE = 72.dp

    fun of(fontScale: Float, largest: Float): Dp = AT_DEFAULT_SIZE * fontScale.coerceIn(1f, largest)
}

/** The bubble clearance of the screens below: 0 where no bubble floats over them. */
val LocalBubbleClearance = compositionLocalOf { 0.dp }

/**
 * For a scrolling column: put it after `verticalScroll`, so the last line can scroll clear of the bubble. A lazy
 * list takes [clearOfAskBubble] on its content padding instead.
 */
fun Modifier.clearOfAskBubble(): Modifier = composed {
    val clearance = LocalBubbleClearance.current
    if (clearance == 0.dp) this else padding(bottom = clearance)
}

/** These content paddings with room under the last row for the bubble. */
@Composable
fun PaddingValues.clearOfAskBubble(): PaddingValues {
    val clearance = LocalBubbleClearance.current
    if (clearance == 0.dp) return this
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
        bottom = calculateBottomPadding() + clearance,
    )
}

/** The content padding of a lazy list that has none of its own. */
@Composable
fun askBubblePadding(): PaddingValues = PaddingValues().clearOfAskBubble()
