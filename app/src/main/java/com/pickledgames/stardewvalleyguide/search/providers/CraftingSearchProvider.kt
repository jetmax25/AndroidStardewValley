package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Crafting recipes in global search: one [SearchKind.CRAFTING] entity per recipe, id `crafting:<recipe id>`, its
 * unlock as the subtitle, no item (so the result opens the recipe, not the item screen). Port of iOS
 * `CraftingSearchProvider` (`Packages/CraftingFeature/Sources/CraftingFeature/CraftingSearchProvider.swift` at
 * `034ccf35`). The table is read only when search reads the entities.
 */
class CraftingSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(guideData.craftingRecipeRows())

    companion object {
        const val ID_PREFIX = "crafting:"

        fun entities(recipes: List<CraftingRecipeRow>): List<SearchEntity> = recipes.map { recipe ->
            SearchEntity(ID_PREFIX + recipe.id, SearchKind.CRAFTING, recipe.name, recipe.unlock.text, listOf("Crafting"), null)
        }

        /** The recipe id a result's entity id names (the prefix dropped once), or null for another kind's. */
        fun recipeId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
