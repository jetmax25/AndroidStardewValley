package com.pickledgames.stardewvalleyguide.ui.itemdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileItem
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileSection
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileStack

/**
 * The "Loved by" section: its plank, then a framed villager tile per name in [villagers], in the
 * tile column rule (ASV-166), each portrait the villager's sprite by name; a pack villager with no
 * portrait draws its initials avatar (`VillagerInitialsArt`, ASV-410), while an item with no sprite
 * stays a blank frame (iOS `AppShellContentPacks.swift:16-17`). A tap calls [onOpenVillager] with the
 * name. Nothing at all when no villager loves the item.
 *
 * The screen is a plain scrolling column, so the tiles are a [StardewTileStack], the tile grid's
 * non-lazy form (iOS draws a `Grid`, not a `LazyVGrid`, for the same reason).
 *
 * iOS source (`034ccf35`): `ItemDetailView.swift:99-109` (`lovedBy`), `:275-310` (`VillagerTiles`).
 */
@Composable
fun ItemLovedBy(
    villagers: List<String>,
    onOpenVillager: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (villagers.isEmpty()) return
    val sections = remember(villagers, onOpenVillager) {
        listOf(
            StardewTileSection(
                villagers.map { name ->
                    StardewTileItem(StardewTileForm.Villager(name, portrait = name), onClick = { onOpenVillager(name) })
                },
            ),
        )
    }
    Column(modifier) {
        StardewPlank(StardewPlankForm.Plain(ItemDetailStrings.LOVED_BY))
        // The stack insets each row by the tile spacing (iOS `rowInset`); half the spacing above and
        // below the run, with the rows' own half gaps, makes iOS's `StardewSpace.s`.
        StardewTileStack(sections, Modifier.padding(vertical = StardewSpace.s / 2))
    }
}
