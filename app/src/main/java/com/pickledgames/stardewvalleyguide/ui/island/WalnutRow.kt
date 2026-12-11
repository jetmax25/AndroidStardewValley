package com.pickledgames.stardewvalleyguide.ui.island

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import com.pickledgames.stardewvalleyguide.island.WalnutAction
import com.pickledgames.stardewvalleyguide.island.WalnutRow
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewCheckbox
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/*
 * ASV-585: one walnut source as the tracker draws it, iOS `WalnutRowView` and `WalnutControls`
 * (`Packages/IslandFeature/Sources/IslandFeature/IslandViews.swift:121-200` at `034ccf35`), over ASV-581's [WalnutRow].
 * Named `WalnutRowView`, as iOS, because `island.WalnutRow` is the model's row.
 */

/** A walnut row's test tag (iOS `accessibilityIdentifier("island.walnut.<id>")`). */
fun walnutRowTag(id: String): String = "island.walnut.$id"

/** How many lines the row's title takes, read by the large-text test (the title is cleared from the tree). For tests. */
val WalnutRowTitleLines = SemanticsPropertyKey<Int>("WalnutRowTitleLines")
private var SemanticsPropertyReceiver.titleLines by WalnutRowTitleLines

/**
 * One walnut source (iOS `WalnutRowView`): the box (found), the hint, the facet and count, the "Needs" badge, the
 * solution or its "Reveal solution" chip, and the item chips, on the row's glass ([StardewRowMetric]'s gap and
 * surface, [StardewCheckbox]).
 *
 * One TalkBack stop (iOS R2): its label is [WalnutRow.accessibilityLabel], its state "Done" / "Not done", a button
 * (selected once found); activating it ticks the box ([toggle]). Its custom actions are the box's "Mark done" /
 * "Mark not done", then [WalnutRow.actions] in drawn order ("Reveal solution" while hidden, "Open <item>" per chip),
 * each run through [perform]. The drawn box and chips stay for touch, cleared from TalkBack.
 *
 * [toggle] is the screen's write ([WalnutTrackerModel.toggle] inside `launchEdit`, A13); [perform] is
 * [WalnutTrackerModel.perform] on this row's id.
 */
@Composable
fun WalnutRowView(
    row: WalnutRow,
    toggle: () -> Unit,
    perform: (WalnutAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StardewTheme.colors
    var lines by remember { mutableIntStateOf(1) }
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier
            .testTag(walnutRowTag(row.id))
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = IslandMetric.target)
            .background(colors.surfaceRow)
            .clearAndSetSemantics {
                contentDescription = row.accessibilityLabel
                stateDescription = if (row.isFound) StardewComponentStrings.DONE else StardewComponentStrings.NOT_DONE
                role = Role.Button
                if (row.isFound) selected = true
                titleLines = lines
                onClick { toggle(); true }
                customActions = listOf(
                    CustomAccessibilityAction(
                        if (row.isFound) StardewComponentStrings.MARK_NOT_DONE else StardewComponentStrings.MARK_DONE,
                    ) { toggle(); true },
                ) + row.actions.map { item -> CustomAccessibilityAction(item.name) { perform(item.action); true } }
            }
            .padding(StardewSpace.xs),
    ) {
        StardewCheckbox(label = row.title, isChecked = row.isFound, onToggle = toggle)
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                row.title,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle),
                onTextLayout = { lines = it.lineCount },
            )
            Text(row.detail, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary))
            if (row.needs != null) {
                Text(row.needs, style = StardewTheme.textStyle(StardewTextRole.Body))
            }
            WalnutControls(row, perform)
        }
    }
}

/**
 * A walnut row's taps, drawn for touch (iOS `WalnutControls`): the solution once revealed, else the "Reveal solution"
 * chip, then the item chips in an [IslandFlow], each named by its item. Its own composable so a test can host it apart
 * from the row, whose one stop clears them.
 */
@Composable
fun WalnutControls(row: WalnutRow, perform: (WalnutAction) -> Unit, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs), modifier = modifier) {
        if (row.isRevealed) {
            Text(row.solution, style = StardewTheme.textStyle(StardewTextRole.Body))
        } else {
            IslandChip(WalnutTrackerModel.REVEAL_TITLE) { perform(WalnutAction.Reveal) }
        }
        if (row.chips.isNotEmpty()) {
            IslandFlow(spacing = StardewSpace.xs) {
                row.chips.forEach { chip ->
                    IslandChip(chip.name) { perform(WalnutAction.Open(chip.itemId)) }
                }
            }
        }
    }
}
