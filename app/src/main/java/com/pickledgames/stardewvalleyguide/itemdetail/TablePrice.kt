package com.pickledgames.stardewvalleyguide.itemdetail

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.MuseumRow
import com.pickledgames.stardewvalleyguide.guidedata.RecipeRow

/**
 * A sell price from the tables the item graph does not carry: a dish's `stats.price`, else the museum item's
 * price. Lost books store 0, which is not a price. iOS `AppShellCoordinator.tablePrice` (`:2468-2478` at
 * `034ccf35`); a dish's item id is its `Recipes.json` row id, and the museum rows are `Museum.json`, the table
 * iOS seeds its museum records from.
 */
class TablePrice(
    private val graph: ItemGraph,
    private val recipes: List<RecipeRow>,
    private val museum: List<MuseumRow>,
) {
    operator fun invoke(id: String): Int? {
        if (graph.item(id) == null) return null
        recipes.firstOrNull { it.id == id }?.stats?.price?.takeIf { it > 0 }?.let { return it }
        return museum.firstOrNull { (it.price ?: 0) > 0 && graph.itemNamed(it.name)?.id == id }?.price
    }

    companion object {
        suspend fun load(guideData: GuideData): TablePrice =
            TablePrice(guideData.itemGraph(), guideData.recipes().rows, guideData.museum().rows)
    }
}
