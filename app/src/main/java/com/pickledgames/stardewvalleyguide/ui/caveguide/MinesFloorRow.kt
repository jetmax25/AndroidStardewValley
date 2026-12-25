package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextDecoration
import com.pickledgames.stardewvalleyguide.caveguide.MinesFloorRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.StardewPortraitArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver

/*
 * ASV-569: one floor as the Mines screens draw it, iOS `MinesFloorRowView`, `MinesItemIconButton`, `MinesMonsterNameButton`
 * and `CaveGuideFlow` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViews.swift:163-308` at `034ccf35`). Drawn
 * by the Mines home's next floors and, from ASV-570, by the floor browser's open row.
 */

/** The Cave Guide screens' shared metrics (iOS `CaveGuideMetric`). */
object CaveGuideMetric {
    /** As a row's glass sits in its list (iOS `StardewSpace.s`). */
    val rowInset = StardewSpace.s

    /** An icon's hit target, at least 44 dp (iOS `StardewCheckbox.minimumSide`, GUIDELINES Accessibility 6). */
    val iconTarget = StardewRowMetric.minimumSide
}

/** The floor row's test tags (iOS `caveGuide.floor.<n>`). */
object MinesFloorRowTags {
    fun floor(floor: Int): String = "caveGuide.floor.$floor"
}

/**
 * One floor: its title and band line, its item icons (each a 44 dp button that opens the item), its monsters (buttons
 * when [MinesFloorRow.monstersOpen], text otherwise) and its possible special floors.
 *
 * One TalkBack stop whose description is [MinesFloorRow.accessibilityLabel]: every tap the row offers is also a named
 * custom action ("Open Copper Ore", "Show Normal Earth"), [perform] running it, and the buttons inside are hidden from
 * TalkBack. iOS's Voice Control input labels (`accessibilityUserInputLabels`) have no Android API and are not ported.
 * [sprite] is the item's art by id and name (iOS `dependencies.sprite(itemID, name)`): its iOS asset name, or null.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MinesFloorRowView(
    row: MinesFloorRow,
    sprite: (itemId: String, name: String) -> String?,
    perform: (MinesFloorRow.Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StardewTheme.colors
    val actions = row.actions
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        modifier = modifier
            .testTag(MinesFloorRowTags.floor(row.floor))
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .background(colors.surfaceRow)
            .clearAndSetSemantics {
                contentDescription = row.accessibilityLabel
                customActions = actions.map { action -> CustomAccessibilityAction(action.name) { perform(action); true } }
            }
            .padding(StardewSpace.xs),
    ) {
        Text(row.title, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
        Text(row.subtitle, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary))
        if (row.icons.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            ) {
                row.icons.forEach { icon ->
                    MinesItemIconButton(
                        name = icon.name,
                        sprite = sprite(icon.itemId, icon.name),
                        onClick = { perform(MinesFloorRow.Action(tr("Open %@", icon.name), MinesFloorRow.Action.Target.Item(icon.itemId))) },
                    )
                }
            }
        }
        if (row.monsters.isNotEmpty()) {
            if (row.monstersOpen) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                ) {
                    row.monsters.forEach { monster ->
                        MinesMonsterNameButton(
                            name = monster.name,
                            onClick = {
                                perform(MinesFloorRow.Action(trc("CaveGuideFeature", "Show %@", monster.name), MinesFloorRow.Action.Target.Monster(monster.id)))
                            },
                        )
                    }
                }
            } else {
                row.monstersText?.let { Text(it, style = StardewTheme.textStyle(StardewTextRole.Body)) }
            }
        }
        row.specialFloorsText?.let {
            Text(it, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary))
        }
    }
}

/**
 * An item's sprite as a button (iOS `MinesItemIconButton`): a 44 dp square target ([CaveGuideMetric.iconTarget], GUIDELINES
 * Accessibility 6), the art inside, or the card background filling the square when [sprite] is null or has no art (iOS
 * `StardewPalette.cardBackground`), so the button can be seen. A button named [name].
 */
@Composable
fun MinesItemIconButton(name: String, sprite: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Whether the export has the art at all, so a sprite still decoding does not flash the square.
    val hasArt = remember(sprite) { sprite != null && SpriteResolver.find(context, sprite) != null }
    val blank = StardewTheme.colors.surfaceCard
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(CaveGuideMetric.iconTarget)
            .then(if (hasArt) Modifier else Modifier.background(blank))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = name
            },
    ) {
        StardewPortraitArt(sprite, Modifier.size(CaveGuideMetric.iconTarget))
    }
}

/** A monster's name on a floor row once `showMonster` is wired (iOS `MinesMonsterNameButton`): underlined text, at least 44 dp tall and wide. */
@Composable
fun MinesMonsterNameButton(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = CaveGuideMetric.iconTarget, minHeight = CaveGuideMetric.iconTarget)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = name
            },
    ) {
        Text(name, style = StardewTheme.textStyle(StardewTextRole.Body).copy(textDecoration = TextDecoration.Underline))
    }
}
