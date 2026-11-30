package com.pickledgames.stardewvalleyguide.ui.itemdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.itemdetail.NeededForGroup
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory

/**
 * The "Needed for" section, always shown: its plank, then "Nothing listed in the guide yet." as a
 * centred row when [groups] is empty; otherwise each group's title ("Bundles", "Recipes") as a centred
 * row that TalkBack reads as a heading, then its rows. A row whose owner is an item (a recipe's dish)
 * has the `Opens` mark and a tap that [onOpenItem] opens; the others are plain text.
 *
 * iOS source (`034ccf35`): `ItemDetailView.swift:111-131` (`neededFor`), `ItemDetailViewModel.swift:204`.
 */
@Composable
fun ItemNeededFor(
    groups: List<NeededForGroup>,
    onOpenItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        StardewPlank(StardewPlankForm.Plain(ItemDetailStrings.NEEDED_FOR))
        ItemDetailRows {
            if (groups.isEmpty()) StardewCenteredRow(ItemDetailStrings.NOTHING_NEEDED)
            groups.forEach { group ->
                StardewCenteredRow(group.title, isHeading = true)
                group.rows.forEach { row ->
                    val id = row.itemId
                    StardewRow(
                        title = row.text,
                        accessory = if (id != null) StardewRowAccessory.Opens else StardewRowAccessory.None,
                        onOpen = id?.let { { onOpenItem(it) } },
                    )
                }
            }
        }
    }
}
