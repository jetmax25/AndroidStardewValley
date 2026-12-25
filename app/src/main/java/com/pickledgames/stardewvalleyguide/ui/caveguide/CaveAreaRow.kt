package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.pickledgames.stardewvalleyguide.caveguide.CaveAreaAction
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewCheckbox
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/*
 * ASV-578: the cave-area screens' shared row and item chips, iOS `CaveAreaRowView`, `CaveAreaToggleAction` and
 * `CaveAreaItemChips` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViews.swift:289-382` at `034ccf35`).
 * The Volcano floors (ASV-578), the Forge's enchantments and the secret areas (ASV-579) draw their rows with it.
 */

/** An item chip's data (iOS `CaveAreaItemChips.items`): the item to open, its name for "Open <name>", the chip's words. */
data class CaveAreaItemChip(val itemId: String, val name: String, val title: String)

/** The shared row's chip tags. A caller names the row with its own tag; these name the parts inside it. */
object CaveAreaTags {
    /** The visible box of the row tagged [rowTag] (a 44 dp touch target; TalkBack uses the row's own click). */
    fun box(rowTag: String): String = "$rowTag.box"

    /** The [index]th item chip of the row tagged [rowTag]. */
    fun itemChip(rowTag: String, index: Int): String = "$rowTag.chip.$index"
}

/**
 * A cave-area row (iOS `CaveAreaRowView`): an optional box ([isChecked] non-null), the [title], its [lines], then
 * [chips], on the row's glass.
 *
 * One TalkBack stop (R2), as iOS's `accessibilityElement(children: .ignore)`: named [label], its state [stateText]
 * ("Reached" / "Not reached", "Done" / "Not done"; spoken only, never drawn), selected only while checked (iOS adds `.isSelected` only then), and every action in
 * [actions] a named custom action running [perform], in drawn order. A checkable row's own click is the box's toggle
 * ([onToggle]): iOS's activation and its "Mark done" / "Mark not done" action are one thing on Android (a checkbox row's
 * click, which TalkBack announces as the row's action), so the custom actions are the chips only (ASV-578's Decisions).
 * The box, the chips, the icons and the monster names stay as touch targets, each at least 44 dp, and are hidden from
 * TalkBack by the row's one node; a touch on the row's own text does nothing, as iOS's.
 *
 * [boxTag] names the visible box for tests. A row with no box ([isChecked] null, the Forge's) has no state and no click.
 */
@Composable
fun CaveAreaRow(
    title: String,
    lines: List<String>,
    label: String,
    actions: List<CaveAreaAction>,
    perform: (CaveAreaAction) -> Unit,
    modifier: Modifier = Modifier,
    isChecked: Boolean? = null,
    stateText: String? = null,
    onToggle: (() -> Unit)? = null,
    boxTag: String? = null,
    chips: @Composable () -> Unit = {},
) {
    val colors = StardewTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        verticalAlignment = Alignment.Top,
        modifier = modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .background(colors.surfaceRow)
            .clearAndSetSemantics {
                contentDescription = label
                stateText?.let { stateDescription = it }
                if (isChecked != null) {
                    role = Role.Button
                    if (isChecked) selected = true
                    if (onToggle != null) onClick { onToggle(); true }
                }
                if (actions.isNotEmpty()) {
                    customActions = actions.map { action -> CustomAccessibilityAction(action.name) { perform(action); true } }
                }
            }
            .padding(StardewSpace.xs),
    ) {
        if (isChecked != null) {
            StardewCheckbox(
                label = title,
                isChecked = isChecked,
                onToggle = onToggle,
                modifier = if (boxTag != null) Modifier.testTag(boxTag) else Modifier,
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            modifier = Modifier.weight(1f),
        ) {
            Text(title, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            lines.forEach { line ->
                Text(line, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary))
            }
            chips()
        }
    }
}

/**
 * Item chips (iOS `CaveAreaItemChips`): each a button titled [CaveAreaItemChip.title], at least 44 dp tall, that performs
 * "Open <name>". A Forge row's costs, a secret area's unlock items; drawn apart from the row so a test can host them
 * alone. Nothing is drawn for no items. [tagFor] names the [index]th chip for tests.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaveAreaItemChips(
    items: List<CaveAreaItemChip>,
    perform: (CaveAreaAction) -> Unit,
    modifier: Modifier = Modifier,
    tagFor: (index: Int) -> String? = { null },
) {
    if (items.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier,
    ) {
        items.forEachIndexed { index, item ->
            val tag = tagFor(index)
            FinderChip(
                name = item.title,
                onClick = { perform(CaveAreaAction(tr("Open %@", item.name), CaveAreaAction.Target.Item(item.itemId))) },
                modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
            )
        }
    }
}
