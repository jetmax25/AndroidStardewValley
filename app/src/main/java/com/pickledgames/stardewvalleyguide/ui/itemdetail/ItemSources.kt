package com.pickledgames.stardewvalleyguide.ui.itemdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailState
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch

/**
 * The "How to get it now" section: its plank, then the empty or out-of-season message as a centred
 * row, a row per source (its conditions as the second line; the `Opens` mark and a tap only when the
 * source names another item, which [onOpenItem] opens), and the "Show all seasons" switch on a card
 * only when it would reveal more ([ItemDetailState.canShowAllSeasons]).
 *
 * iOS source (`034ccf35`): `ItemDetailView.swift` (`howToGetIt`).
 */
@Composable
fun ItemSources(
    state: ItemDetailState,
    onShowAllSeasons: (Boolean) -> Unit,
    onOpenItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        StardewPlank(StardewPlankForm.Plain(ItemDetailStrings.HOW_TO_GET_IT_NOW))
        ItemDetailRows {
            (state.noSourcesMessage ?: state.notInSeasonMessage)?.let { StardewCenteredRow(it) }
            state.sources.forEach { source ->
                val id = source.itemId
                StardewRow(
                    title = source.title,
                    subtitle = source.conditions,
                    accessory = if (id != null) StardewRowAccessory.Opens else StardewRowAccessory.None,
                    onOpen = id?.let { { onOpenItem(it) } },
                )
            }
            if (state.canShowAllSeasons) {
                StardewSwitch(
                    title = ItemDetailStrings.SHOW_ALL_SEASONS,
                    checked = state.showAllSeasons,
                    onCheckedChange = onShowAllSeasons,
                )
            }
        }
    }
}
