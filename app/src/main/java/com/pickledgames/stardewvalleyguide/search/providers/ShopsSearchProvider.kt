package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind

/**
 * Shops in global search. Port of iOS `ShopsSearchProvider`
 * (`Packages/ShopsFeature/Sources/ShopsFeature/ShopsSearchProvider.swift` at `034ccf35`): one `shop` entity per shop,
 * id `shop:<shop id>`, title the shop's name, subtitle "Owner · Location", keywords "Shop" and the owner's name, no
 * item.
 *
 * The table is read only when search reads the entities.
 */
class ShopsSearchProvider(private val guideData: GuideData) : SearchEntityProvider {

    override suspend fun searchEntities(): List<SearchEntity> = entities(guideData.shopSearchRows())

    companion object {
        const val ID_PREFIX = "shop:"
        const val KEYWORD = "Shop"

        internal fun entities(shops: List<ShopSearchRow>): List<SearchEntity> = shops.map { shop ->
            SearchEntity(
                ID_PREFIX + shop.id, SearchKind.SHOP, shop.name, "${shop.ownerName} · ${shop.location}",
                listOf(KEYWORD, shop.ownerName), null,
            )
        }

        /** The shop id a result's entity id names (the prefix dropped once), or null for another kind's. */
        fun shopId(fromEntityId: String): String? =
            if (fromEntityId.startsWith(ID_PREFIX)) fromEntityId.removePrefix(ID_PREFIX) else null
    }
}
