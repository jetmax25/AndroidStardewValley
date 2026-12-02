package com.pickledgames.stardewvalleyguide.ui.extras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.extras.ExtrasItemGroup
import com.pickledgames.stardewvalleyguide.extras.ExtrasItemLine
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace

/**
 * A plank and its item lines (ASV-259): iOS `ExtrasItemGroupView` (`Packages/ExtrasFeature/Sources/ExtrasFeature/
 * ExtrasViews.swift:27-43` at `034ccf35`), for the raccoon request's page (ASV-260) and the fish pond's (ASV-261).
 * Named apart from the model's [ExtrasItemGroup] data class (ASV-257) it draws.
 *
 * [group]'s title on a plain plank, then one [StardewRow] per line (title and optional subtitle). A line with an item
 * (`itemId` non-null) opens it: the row is a button with the opening arrow and calls [open] with the line. A line
 * without one is static text: no arrow, no click action. Each row is tagged `<tagPrefix>.<line id>`
 * ([ExtrasItemGroupMetric.lineTag]), as iOS's accessibility identifiers.
 */
@Composable
fun ExtrasItemGroupView(
    group: ExtrasItemGroup,
    tagPrefix: String,
    open: (ExtrasItemLine) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.m), modifier = modifier.fillMaxWidth()) {
        StardewPlank(StardewPlankForm.Plain(group.title))
        Column(Modifier.fillMaxWidth()) {
            group.lines.forEach { line ->
                val opens = line.itemId != null
                StardewRow(
                    title = line.title,
                    subtitle = line.subtitle,
                    accessory = if (opens) StardewRowAccessory.Opens else StardewRowAccessory.None,
                    onOpen = if (opens) ({ open(line) }) else null,
                    modifier = Modifier.testTag(ExtrasItemGroupMetric.lineTag(tagPrefix, line)),
                )
            }
        }
    }
}

/** The item group's test tags (iOS accessibility identifiers). */
object ExtrasItemGroupMetric {
    /** A line's row: `<prefix>.<line id>`. */
    fun lineTag(prefix: String, line: ExtrasItemLine): String = "$prefix.${line.id}"
}
