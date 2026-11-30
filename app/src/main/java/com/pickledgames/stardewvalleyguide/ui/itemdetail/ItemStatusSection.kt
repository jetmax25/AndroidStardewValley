package com.pickledgames.stardewvalleyguide.ui.itemdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.itemdetail.ItemStatusEntry
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory

/**
 * The "Your status" section: its plank, a check-off row per [status] entry (the box, the `InPlace`
 * mark, and the whole row's tap toggling it where it is, as the box's own tap does), then the fixed
 * "Shipped" row with "Not tracked yet" and no mark.
 *
 * iOS source (`034ccf35`): `ItemDetailView.swift:133-147` (`yourStatus`).
 */
@Composable
fun ItemStatusSection(
    status: List<ItemStatusEntry>,
    onToggle: (ItemStatusEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        StardewPlank(StardewPlankForm.Plain(ItemDetailStrings.YOUR_STATUS))
        ItemDetailRows {
            status.forEach { entry ->
                val toggle = { onToggle(entry) }
                StardewRow(
                    title = entry.title,
                    isChecked = entry.isDone,
                    accessory = StardewRowAccessory.InPlace,
                    onToggle = toggle,
                    onOpen = toggle,
                )
            }
            StardewRow(
                title = ItemDetailStrings.SHIPPED,
                subtitle = ItemDetailStrings.NOT_TRACKED_YET,
                accessory = StardewRowAccessory.None,
            )
        }
    }
}
