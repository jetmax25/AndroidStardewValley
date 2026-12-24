package com.pickledgames.stardewvalleyguide.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import com.pickledgames.stardewvalleyguide.calendar.PrizeShopModel
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/** The prize shop's test tags and words (iOS accessibility identifiers and strings, `FestivalViews.swift:209-326`). */
object PrizeShopMetric {
    /** The "I have" number field (iOS `PrizeShopSection.fieldIdentifier`). */
    const val FIELD_TAG: String = "calendar.prizeShop.have"

    /** The "I have N" stepper row, one TalkBack stop (iOS `calendar.prizeShop.stepper`). */
    const val STEPPER_TAG: String = "calendar.prizeShop.stepper"

    /** The stepper's − and + buttons (touch only). */
    const val MINUS_TAG: String = "calendar.prizeShop.minus"
    const val PLUS_TAG: String = "calendar.prizeShop.plus"

    /** The row of "I have", the field and the currency, its "I have" and its currency (no TalkBack stop: layout tests). */
    const val HAVE_ROW_TAG: String = "calendar.prizeShop.haveRow"
    const val WORDS_TAG: String = "calendar.prizeShop.words"
    const val CURRENCY_TAG: String = "calendar.prizeShop.currency"

    /** The stepper's name and the words before the field. */
    val I_HAVE: String get() = trc("CalendarFeature", "I have")

    /** The field's placeholder (iOS `TextField("0", …)`). */
    const val PLACEHOLDER: String = "0"

    /** A prize row (iOS `calendar.prizeShop.row.<index>`). */
    fun rowTag(index: Int): String = "calendar.prizeShop.row.$index"

    /** The field's TalkBack name (iOS "I have, <currency>"). */
    fun fieldName(currencyName: String): String = "$I_HAVE, $currencyName"

    /** The stepper's value (iOS "<N> <currency>"). */
    fun stepperValue(have: Int, currencyName: String): String = "$have $currencyName"

    /** The field's box: at least 88 × 44 dp (iOS `frame(minWidth: target * 2, minHeight: target)`). */
    val fieldMinimumWidth = FestivalDetailMetric.target * 2
}

/**
 * The festival page's prize shop (ASV-509): iOS `PrizeShopSection` (`FestivalViews.swift:209-259` at `034ccf35`) over
 * ASV-503's [PrizeShopModel]. A plank "<currency> shop" / "<currency> prizes"; a card with the explanation, "I have"
 * and its number field, and the "I have N" stepper; then a row per prize "<title>, <subtitle>[, Affordable / Reached]",
 * each opening its item through [PrizeShopModel.open].
 *
 * "I have N" is a what-if for this visit (iOS keeps it in the page's model, in memory only): it is `rememberSaveable`
 * here (A13), so it survives a rotation, a tab switch and a process death, and it is never written to the farm (not a
 * check-off and not an edit of saved state: nothing for LANES rule 17 to wire). [initialHave] is the count the page
 * opens with (0 in the app; a golden starts at 100).
 */
@Composable
fun PrizeShopSection(shop: PrizeShopModel, modifier: Modifier = Modifier, initialHave: Int = 0) {
    var have by rememberSaveable { mutableIntStateOf(shop.setHave(initialHave)) }
    // iOS `@State text`: what the field shows, set back to the count after each edit or step.
    var text by rememberSaveable { mutableStateOf(if (have == 0) "" else "$have") }
    val inset = StardewSpace.s
    val body = StardewTheme.textStyle(StardewTextRole.Body)
    Column(modifier) {
        StardewPlank(StardewPlankForm.Plain(shop.title))
        StardewCard(Modifier.padding(horizontal = inset, vertical = StardewSpace.s)) {
            Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                Text(shop.explanation, style = body)
                PrizeShopHaveRow(
                    words = { Text(
                            PrizeShopMetric.I_HAVE,
                            style = body,
                            modifier = Modifier.testTag(PrizeShopMetric.WORDS_TAG).clearAndSetSemantics {},
                        ) },
                    field = {
                        PrizeShopHaveField(text, shop.currencyName) { new ->
                            have = shop.setHave(new)
                            text = if (have == 0 && new.isEmpty()) "" else "$have"
                        }
                    },
                    currency = {
                        Text(
                            shop.currencyName,
                            style = body,
                            modifier = Modifier.testTag(PrizeShopMetric.CURRENCY_TAG).clearAndSetSemantics {},
                        )
                    },
                    modifier = Modifier.testTag(PrizeShopMetric.HAVE_ROW_TAG),
                )
                PrizeShopStepperRow(shop, have) { delta ->
                    have = shop.setHave(have + delta)
                    text = "$have"
                }
            }
        }
        Column(Modifier.padding(start = inset, end = inset, bottom = StardewSpace.m)) {
            shop.rows(have).forEach { row ->
                StardewRow(
                    title = row.title,
                    subtitle = row.subtitle,
                    detail = row.stateText,
                    onOpen = { shop.open(row) },
                    modifier = Modifier.testTag(PrizeShopMetric.rowTag(row.id)),
                )
            }
        }
    }
}

/**
 * "I have", the field, then the currency, [StardewSpace.xs] apart and centred on one line (iOS's `HStack`,
 * `FestivalViews.swift:227-240`). The field takes the spare width, as iOS's `TextField` does, but never less than
 * [PrizeShopMetric.fieldMinimumWidth] (iOS `frame(minWidth: target * 2)`): the words are measured first in the width
 * left after the field's minimum, then the currency in at most half of what the words leave (the `HStack` offers it and
 * the field half each, BACKLOG 15.35), so a long currency or a large font wraps the currency instead of squeezing the
 * field.
 * Intrinsic height is not implemented (the default is used): do not host this row under `IntrinsicSize`.
 */
@Composable
internal fun PrizeShopHaveRow(
    words: @Composable () -> Unit,
    field: @Composable () -> Unit,
    currency: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(words, field, currency), modifier = modifier) { measurables, constraints ->
        val gap = StardewSpace.xs.roundToPx()
        val fieldMinimum = PrizeShopMetric.fieldMinimumWidth.roundToPx()
        val bounded = constraints.hasBoundedWidth
        val rowWidth = if (bounded) constraints.maxWidth else Constraints.Infinity
        val forWords = if (bounded) maxOf(0, rowWidth - fieldMinimum - 2 * gap) else Constraints.Infinity
        val wordsPlaced = measurables[0].first().measure(Constraints(maxWidth = forWords))
        val forCurrency = if (bounded) {
            val left = maxOf(0, rowWidth - wordsPlaced.width - 2 * gap)
            minOf(left / 2, maxOf(0, left - fieldMinimum))
        } else {
            Constraints.Infinity
        }
        val currencyPlaced = measurables[2].first().measure(Constraints(maxWidth = forCurrency))
        val fieldWidth = if (bounded) {
            maxOf(fieldMinimum, rowWidth - wordsPlaced.width - currencyPlaced.width - 2 * gap)
        } else {
            fieldMinimum
        }
        val fieldPlaced = measurables[1].first().measure(Constraints.fixedWidth(fieldWidth))
        val width = wordsPlaced.width + fieldPlaced.width + currencyPlaced.width + 2 * gap
        val height = maxOf(wordsPlaced.height, fieldPlaced.height, currencyPlaced.height)
        layout(constraints.constrainWidth(width), constraints.constrainHeight(height)) {
            var x = 0
            for (placeable in listOf(wordsPlaced, fieldPlaced, currencyPlaced)) {
                placeable.placeRelative(x, (height - placeable.height) / 2)
                x += placeable.width + gap
            }
        }
    }
}

/**
 * The "I have" field (iOS `PrizeShopHaveField`, `FestivalViews.swift:261-289`): a number keyboard, the button fill, at
 * least [PrizeShopMetric.fieldMinimumWidth] by 44 dp; a tap anywhere in the box focuses it (the box is the field's
 * decoration). TalkBack names it "I have, <currency>". [onChange] gets every edit.
 */
@Composable
internal fun PrizeShopHaveField(
    text: String,
    currencyName: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
) {
    val colors = StardewTheme.colors
    val style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textPrimary)
    BasicTextField(
        value = text,
        onValueChange = onChange,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(colors.textPrimary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
            .testTag(PrizeShopMetric.FIELD_TAG)
            .semantics { contentDescription = PrizeShopMetric.fieldName(currencyName) },
        decorationBox = { field ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .defaultMinSize(minWidth = PrizeShopMetric.fieldMinimumWidth, minHeight = FestivalDetailMetric.target)
                    .background(colors.fillButton, RoundedCornerShape(StardewRadius.field))
                    .padding(horizontal = StardewSpace.s),
            ) {
                if (text.isEmpty()) Text(PrizeShopMetric.PLACEHOLDER, style = style.copy(color = colors.textSecondary))
                field()
            }
        },
    )
}

/**
 * "I have 21 Calico Eggs" and its − / + (iOS `PrizeShopStepperRow`, `FestivalViews.swift:291-326`): one TalkBack stop
 * named "I have", its value "<N> <currency>", adjusted by TalkBack's slider gestures (`setProgress`: a target above N
 * adds one, below takes one) or the kit's Increase / Decrease actions. [onStep] gets +1 or −1; the model clamps to
 * 0…999. As iOS's `Stepper(onIncrement:onDecrement:)`, neither end is ever disabled (D1): a step past a bound changes
 * nothing. The buttons have [StardewStepperCard]'s look, 44 dp, no ripple (D3), hidden from TalkBack. No card-less
 * stepper row exists in the kit yet (BACKLOG 15.6), so the row is built here.
 */
@Composable
internal fun PrizeShopStepperRow(shop: PrizeShopModel, have: Int, onStep: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(PrizeShopMetric.STEPPER_TAG)
            .semantics(mergeDescendants = true) {
                contentDescription = PrizeShopMetric.I_HAVE
                stateDescription = PrizeShopMetric.stepperValue(have, shop.currencyName)
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = have.toFloat(),
                    range = 0f..PrizeShopModel.MAXIMUM.toFloat(),
                    steps = PrizeShopModel.MAXIMUM - 1,
                )
                setProgress { target ->
                    when {
                        target > have -> onStep(1)
                        target < have -> onStep(-1)
                    }
                    true
                }
                customActions = listOf(
                    CustomAccessibilityAction(StardewStepperCard.INCREASE) { onStep(1); true },
                    CustomAccessibilityAction(StardewStepperCard.DECREASE) { onStep(-1); true },
                )
            }
            .defaultMinSize(minHeight = FestivalDetailMetric.target)
            .padding(vertical = StardewSpace.xxs),
    ) {
        Text(
            shop.haveText(have),
            style = StardewTheme.textStyle(StardewTextRole.Body),
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
        )
        PrizeShopStepButton("−", PrizeShopMetric.MINUS_TAG) { onStep(-1) }
        PrizeShopStepButton("+", PrizeShopMetric.PLUS_TAG) { onStep(1) }
    }
}

/** A − / + button: [StardewStepperCard]'s look (white `rowTitle` sign on the button fill, 44 dp), always enabled. */
@Composable
private fun PrizeShopStepButton(sign: String, tag: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(StardewNamedSize.Button.minimumHeight)
            .testTag(tag)
            .semantics { hideFromAccessibility() }
            .background(StardewTheme.colors.fillButton, RoundedCornerShape(StardewRadius.field))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        Text(sign, style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textOnFill))
    }
}
