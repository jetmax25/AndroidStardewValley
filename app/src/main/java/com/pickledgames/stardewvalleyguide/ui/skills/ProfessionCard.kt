package com.pickledgames.stardewvalleyguide.ui.skills

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import com.pickledgames.stardewvalleyguide.skills.ProfessionCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCheckbox
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/** The profession cards' test tags and layout figures. */
object ProfessionCardMetric {
    /** From this font scale on, the cards stack one under the other (iOS: at the accessibility text sizes). */
    const val STACKED_FONT_SCALE: Float = 1.3f

    /** A card: `skills.profession.<profession id>`. */
    fun tag(professionId: String): String = "skills.profession.$professionId"

    /** Whether [count] cards at [fontScale] stack: more than two, or large text. */
    fun isStacked(count: Int, fontScale: Float): Boolean = count > 2 || fontScale >= STACKED_FONT_SCALE
}

/**
 * One tier's cards (iOS `ProfessionPair`, `SkillsViews.swift:141-162` at `034ccf35`): side by side, equal in height,
 * or stacked when there are more than two (the four level-10 cards with no level-5 choice) or at font scale
 * [ProfessionCardMetric.STACKED_FONT_SCALE] and up, so nothing truncates. A tap hands the card's id to [toggle]; the
 * page model decides whether that chooses or un-chooses it.
 */
@Composable
fun ProfessionPair(cards: List<ProfessionCard>, toggle: (String) -> Unit, modifier: Modifier = Modifier) {
    if (ProfessionCardMetric.isStacked(cards.size, LocalDensity.current.fontScale)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s), modifier = modifier.fillMaxWidth()) {
            cards.forEach { card -> ProfessionCardView(card, { toggle(card.id) }) }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        ) {
            cards.forEach { card ->
                ProfessionCardView(card, { toggle(card.id) }, Modifier.weight(1f).fillMaxHeight(), fillsHeight = true)
            }
        }
    }
}

/**
 * One profession (iOS `ProfessionCardView`, `SkillsViews.swift:164-218`): on a [StardewCard], the name in `rowTitle`,
 * the effect, the figure and the relation (secondary) in `body`, then the box and its word "Chosen" / "Choose" at the
 * bottom ([fillsHeight]: in a row of equal-height cards). The whole card (≥ 44 dp) is the button; the box only shows
 * the state and takes no tap.
 *
 * One TalkBack stop: the card's words ([ProfessionCard.spokenLabel]), selected when chosen with the state word as its
 * state, a button whose click is named "Choose Tiller" / "Remove Tiller" ([ProfessionCard.actionTitle]), also offered
 * as a custom action as iOS's named action.
 */
@Composable
fun ProfessionCardView(
    card: ProfessionCard,
    toggle: () -> Unit,
    modifier: Modifier = Modifier,
    fillsHeight: Boolean = false,
) {
    val secondary = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textSecondary)
    StardewCard(
        modifier
            .defaultMinSize(minHeight = StardewNamedSize.Button.minimumHeight)
            .testTag(ProfessionCardMetric.tag(card.id))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = toggle,
            )
            .clearAndSetSemantics {
                contentDescription = card.spokenLabel
                stateDescription = card.stateText
                selected = card.isChosen
                role = Role.Button
                onClick(label = card.actionTitle) { toggle(); true }
                customActions = listOf(CustomAccessibilityAction(card.actionTitle) { toggle(); true })
            },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
            modifier = if (fillsHeight) Modifier.weight(1f) else Modifier,
        ) {
            Text(card.name, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            Text(card.effect, style = StardewTheme.textStyle(StardewTextRole.Body))
            card.figure?.let { Text(it, style = StardewTheme.textStyle(StardewTextRole.Body)) }
            card.relation?.let { Text(it, style = secondary) }
            // Side by side the box sits at the bottom of the taller card (iOS `Spacer(minLength: 0)`).
            if (fillsHeight) Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
                StardewCheckbox(card.stateText, isChecked = card.isChosen)
                Text(card.stateText, style = StardewTheme.textStyle(StardewTextRole.Body))
            }
        }
    }
}
