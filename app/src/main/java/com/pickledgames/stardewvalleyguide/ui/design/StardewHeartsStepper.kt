package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlin.math.roundToInt

/**
 * The hearts stepper's range and words (iOS `VillagerRelationshipModel` / `FriendshipEditorModel`:
 * `notSet`, `stepperRange`, `setStepper`, `heartsText`, `heartsValue`). The range is "not set"
 * ([NOT_SET], −1), then 0…cap.
 */
object StardewHeartsStepper {
    /** The stepper's value for "not set". iOS: `notSet`. */
    const val NOT_SET: Int = -1

    /** Test tags of the touch buttons (TalkBack hears the card, not the buttons). */
    const val MINUS_TAG: String = "hearts_stepper_minus"
    const val PLUS_TAG: String = "hearts_stepper_plus"

    /** The stepper's value: the hearts, or [NOT_SET]. */
    fun value(hearts: Int?): Int = hearts ?: NOT_SET

    /** The hearts a stepper [value] stores: [NOT_SET] (or below) clears them; anything else is capped. iOS: `setStepper`. */
    fun hearts(value: Int, cap: Int): Int? = if (value <= NOT_SET) null else minOf(value, cap)

    /** + : "not set" gives 0; stops at [cap]. */
    fun increment(hearts: Int?, cap: Int): Int? = hearts(minOf(value(hearts) + 1, cap), cap)

    /** − : 0 gives "not set"; "not set" stays. */
    fun decrement(hearts: Int?, cap: Int): Int? = hearts(value(hearts) - 1, cap)

    /** The card's words: "Hearts: 4 of 10", or "Hearts: not set". iOS: `VillagerRelationshipModel.heartsText`. */
    fun text(hearts: Int?, cap: Int): String = StardewHeartMeter.clamp(hearts, cap)?.let { tr("Hearts: %@ of %@", it, cap) } ?: tr("Hearts: not set")

    /** TalkBack's value: "4 of 10", or "not set". iOS: `heartsValue`. */
    fun spokenValue(hearts: Int?, cap: Int): String = StardewHeartMeter.clamp(hearts, cap)?.let { tr("%@ of %@", it, cap) } ?: tr("not set")

    /** TalkBack's name: "Hearts with Abigail". iOS: `heartsName`. */
    fun name(villagerName: String): String = tr("Hearts with %@", villagerName)
}

/**
 * The hearts card (iOS `heartsCard`, `VillagerRelationshipViews.swift` and `FriendshipViews.swift`):
 * [text] in `body` on a [StardewCard], then − and + at the trailing end. The range is "not set",
 * then 0…[cap]: + from "not set" gives 0 and stops at [cap]; − at 0 gives "not set". A button at its
 * end of the range is dimmed and does nothing, as the system stepper's is. [onChange] gets the new
 * hearts (null for "not set").
 *
 * One TalkBack stop, as iOS's adjustable card: named [spokenName] ("Hearts with Abigail"), its
 * value "4 of 10" or "not set", adjusted by TalkBack's own slider gestures (`setProgress`). The −
 * and + buttons stay for touch only, hidden from TalkBack. iOS tints its stepper white (`stepperTint`);
 * here the buttons are white `rowTitle` signs on [StardewColors.fillButton], 44 dp.
 */
@Composable
fun StardewHeartsStepper(
    hearts: Int?,
    cap: Int,
    spokenName: String,
    onChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    text: String = StardewHeartsStepper.text(hearts, cap),
) {
    val shown = StardewHeartMeter.clamp(hearts, cap)
    val value = StardewHeartsStepper.value(shown)
    StardewCard(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = spokenName
            stateDescription = StardewHeartsStepper.spokenValue(shown, cap)
            progressBarRangeInfo = ProgressBarRangeInfo(
                current = value.toFloat(),
                range = StardewHeartsStepper.NOT_SET.toFloat()..cap.toFloat(),
                steps = maxOf(cap, 0),
            )
            setProgress { target ->
                val next = StardewHeartsStepper.hearts(target.roundToInt().coerceIn(StardewHeartsStepper.NOT_SET, cap), cap)
                if (next != shown) onChange(next)
                true
            }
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
            StepperButton("−", enabled = value > StardewHeartsStepper.NOT_SET, tag = StardewHeartsStepper.MINUS_TAG) {
                onChange(StardewHeartsStepper.decrement(shown, cap))
            }
            StepperButton("+", enabled = value < cap, tag = StardewHeartsStepper.PLUS_TAG) {
                onChange(StardewHeartsStepper.increment(shown, cap))
            }
        }
    }
}

@Composable
private fun StepperButton(sign: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(StardewNamedSize.Button.minimumHeight)
            .testTag(tag)
            .semantics { hideFromAccessibility() }
            .background(StardewTheme.colors.fillButton, RoundedCornerShape(StardewRadius.field))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else StardewNamedSize.Button.DISABLED_TEXT_ALPHA),
    ) {
        Text(sign, style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textOnFill))
    }
}
