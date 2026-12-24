package com.pickledgames.stardewvalleyguide.ui.equipment

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import com.pickledgames.stardewvalleyguide.equipment.CompareCell
import com.pickledgames.stardewvalleyguide.equipment.CompareStatLine
import com.pickledgames.stardewvalleyguide.equipment.CompareWeaponsModel
import com.pickledgames.stardewvalleyguide.equipment.WeaponComparison
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme

/** The comparison table's test tags and spoken words (iOS accessibility identifiers; only the spoken word is translated). */
object WeaponComparisonTableTags {
    /** The table card. */
    const val TABLE: String = "equipment.compare.table"

    /** A cell: `equipment.compare.<stat key>.<weapon id>` (iOS), the stat key never localized (R51). */
    fun cell(stat: WeaponComparison.Stat, weaponId: String): String = "equipment.compare.${stat.key}.$weaponId"

    /** What a best cell's state reads (iOS `accessibilityValue` "best"). */
    val BEST_VALUE: String get() = tr("best")

    /**
     * A cell's one TalkBack label, as iOS `WeaponComparisonCell.label`: "Galaxy Sword, Damage 60–80, best" ("Rusty
     * Sword, Damage 2–5" when it is not the best).
     */
    fun label(column: String, stat: WeaponComparison.Stat, cell: CompareCell): String =
        "$column, ${stat.title} ${cell.text}" + if (cell.isBest) ", ${CompareWeaponsModel.BEST_TITLE.lowercase()}" else ""
}

/**
 * The comparison card (ASV-316), iOS `WeaponComparisonTable` (`EquipmentViews.swift:142-174` at `034ccf35`): the
 * picked weapons' names as column heads in pick order (each a heading), then per stat its label line (secondary, not
 * spoken: each cell says it) and one cell per weapon. A best cell is outlined **and** says "Best", never colour alone.
 */
@Composable
fun WeaponComparisonTable(columns: List<String>, lines: List<CompareStatLine>, modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    StardewCard(modifier.testTag(WeaponComparisonTableTags.TABLE)) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s), modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs), verticalAlignment = Alignment.Top) {
                columns.forEach { name ->
                    Text(
                        name,
                        style = StardewTheme.textStyle(StardewTextRole.Body),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                }
            }
            lines.forEach { line ->
                Text(
                    line.title,
                    style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary),
                    modifier = Modifier.clearAndSetSemantics {},
                )
                Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs), verticalAlignment = Alignment.Top) {
                    line.cells.forEachIndexed { index, cell ->
                        WeaponComparisonCell(
                            column = columns.getOrElse(index) { "" },
                            stat = line.stat,
                            cell = cell,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/** One cell (iOS `WeaponComparisonCell`): the text, then "Best" under it and an outline when it is the best. */
@Composable
private fun WeaponComparisonCell(
    column: String,
    stat: WeaponComparison.Stat,
    cell: CompareCell,
    modifier: Modifier = Modifier,
) {
    val outline = if (cell.isBest) {
        Modifier.border(StardewSpace.xxs, StardewTheme.colors.progressFill, RoundedCornerShape(StardewRadius.field))
    } else {
        Modifier
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .testTag(WeaponComparisonTableTags.cell(stat, cell.weaponId))
            .clearAndSetSemantics {
                contentDescription = WeaponComparisonTableTags.label(column, stat, cell)
                if (cell.isBest) {
                    stateDescription = WeaponComparisonTableTags.BEST_VALUE
                    selected = true
                }
            }
            .then(outline)
            .padding(StardewSpace.xxs),
    ) {
        val style = StardewTheme.textStyle(StardewTextRole.Body)
        Text(cell.text, style = style, textAlign = TextAlign.Center)
        if (cell.isBest) Text(CompareWeaponsModel.BEST_TITLE, style = style, textAlign = TextAlign.Center)
    }
}
