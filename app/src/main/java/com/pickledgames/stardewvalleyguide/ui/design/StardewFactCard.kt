package com.pickledgames.stardewvalleyguide.ui.design

import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * A block of facts (iOS `QuestsFactCard`, `QuestsViews.swift:16-35`; the same card is copied in
 * `CraftingViews`, `SecretNotesViews` and `ExtrasViews`): [lines] in `body` on a [StardewCard],
 * `space.xs` apart. One TalkBack stop, as iOS's `.accessibilityElement(children: .ignore)`: its
 * label is [spokenLabel], or the lines joined ", ".
 */
@Composable
fun StardewFactCard(lines: List<String>, modifier: Modifier = Modifier, spokenLabel: String? = null) {
    StardewCard(
        modifier.clearAndSetSemantics {
            contentDescription = spokenLabel ?: lines.joinToString(", ")
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
            modifier = Modifier.fillMaxWidth(),
        ) {
            lines.forEach { line ->
                Text(line, style = StardewTheme.textStyle(StardewTextRole.Body))
            }
        }
    }
}

/** The stepper card's test tags and TalkBack action names. */
object StardewStepperCard {
    /** Test tags of the touch buttons (TalkBack hears the card, not the buttons). */
    const val MINUS_TAG: String = "stepper_card_minus"
    const val PLUS_TAG: String = "stepper_card_plus"

    /** TalkBack's custom actions (the system stepper's "Increment" / "Decrement" on iOS). */
    val INCREASE: String get() = tr("Increase")
    val DECREASE: String get() = tr("Decrease")

    /**
     * Where the card sits on TalkBack's slider, for `setProgress`: the card knows only whether it
     * can step, not its whole range, so the slider has three places: 0 at the bottom end, 2 at the
     * top end, 1 in between (or when it can step neither way). A target above the current place
     * steps up once; one below steps down once. TalkBack reads [value] (the state description), not
     * the place.
     */
    fun place(canDecrement: Boolean, canIncrement: Boolean): Float = when {
        !canDecrement && canIncrement -> 0f
        canDecrement && !canIncrement -> 2f
        else -> 1f
    }
}

/**
 * A card with a value stepped up and down (iOS `PondCapacityCard`, `ExtrasViews.swift:345-376`):
 * [text] in `body` on a [StardewCard], − and + at the trailing end, at least 44 dp tall. The buttons
 * look like [StardewHeartsStepper]'s (white `rowTitle` signs on [StardewColors.fillButton], 44 dp;
 * iOS `stardewStepperTint`); a button at its end ([canDecrement], [canIncrement] false) is dimmed
 * and does nothing. [onStep] gets `true` for +, `false` for −.
 *
 * One TalkBack stop, as iOS's adjustable card: named [name] ("Pond capacity"), its value [value]
 * ("5"), adjusted by TalkBack's slider gestures (`setProgress`, see [StardewStepperCard.place]) or its
 * Increase / Decrease actions. The − and + buttons stay for touch only, hidden from TalkBack.
 *
 * With [repeats], holding − or + steps again and again, as iOS's `Stepper` does; a tap still steps once.
 */
@Composable
fun StardewStepperCard(
    text: String,
    name: String,
    value: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onStep: (up: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    repeats: Boolean = false,
) {
    fun step(up: Boolean): Boolean {
        if (if (up) !canIncrement else !canDecrement) return false
        onStep(up)
        return true
    }
    val place = StardewStepperCard.place(canDecrement, canIncrement)
    StardewCard(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = name
            stateDescription = value
            progressBarRangeInfo = ProgressBarRangeInfo(current = place, range = 0f..2f, steps = 1)
            setProgress { target ->
                when {
                    target > place -> step(up = true)
                    target < place -> step(up = false)
                    else -> false
                }
            }
            customActions = listOf(
                CustomAccessibilityAction(StardewStepperCard.INCREASE) { step(up = true) },
                CustomAccessibilityAction(StardewStepperCard.DECREASE) { step(up = false) },
            )
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier.defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight),
        ) {
            Text(
                text,
                style = StardewTheme.textStyle(StardewTextRole.Body),
                modifier = Modifier.weight(1f).clearAndSetSemantics {},
            )
            StepperCardButton("−", canDecrement, StardewStepperCard.MINUS_TAG, repeats) { onStep(false) }
            StepperCardButton("+", canIncrement, StardewStepperCard.PLUS_TAG, repeats) { onStep(true) }
        }
    }
}

/** How long a stepper button is held before it repeats, and how often it then steps. */
private const val REPEAT_AFTER_MILLIS = 500L
private const val REPEAT_EVERY_MILLIS = 100L

/** The − / + button: [StardewHeartsStepper]'s look (that file is left as is, so the look is repeated here). */
@Composable
private fun StepperCardButton(sign: String, enabled: Boolean, tag: String, repeats: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    // Whether the press under way has stepped already, so its release adds no step of its own.
    val held = remember { booleanArrayOf(false) }
    if (repeats) {
        val step by rememberUpdatedState(onClick)
        val canStep by rememberUpdatedState(enabled)
        LaunchedEffect(interaction) {
            interaction.interactions.collectLatest { event ->
                // A release or a cancelled press (a scroll took it) ends the repeating, being the next event.
                if (event is PressInteraction.Press) {
                    held[0] = false
                    delay(REPEAT_AFTER_MILLIS)
                    while (canStep) {
                        held[0] = true
                        step()
                        delay(REPEAT_EVERY_MILLIS)
                    }
                } else if (event is PressInteraction.Cancel) {
                    held[0] = false
                }
            }
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(StardewNamedSize.Button.minimumHeight)
            .testTag(tag)
            .semantics { hideFromAccessibility() }
            .background(StardewTheme.colors.fillButton, RoundedCornerShape(StardewRadius.field))
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = { if (held[0]) held[0] = false else onClick() },
            )
            .alpha(if (enabled) 1f else StardewNamedSize.Button.DISABLED_TEXT_ALPHA),
    ) {
        Text(sign, style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textOnFill))
    }
}
