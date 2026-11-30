package com.pickledgames.stardewvalleyguide.itemdetail

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

/**
 * The domain screen an item has, by its name ("Fishing"), for the item screen's "<name> details" button: iOS
 * `AppShellCoordinator.domainDetail(for:)` (`AppShellCoordinator.swift:2378-2410` at `034ccf35`). First match wins,
 * in iOS's order:
 *
 * 1. Fishing: a `Fish.json` row whose `itemId` is the item.
 * 2. Crops: a `Crops.json` row whose `itemId` is the item.
 * 3. Cooking: a `Recipes.json` row whose id is the item (a dish's item id is its row id).
 * 4. Museum: a `Museum.json` row whose name resolves to the item through the graph.
 * 5. Equipment: a weapon, ring, boots, hat or trinket row whose `itemId` is the item, in that table order
 *    (`EquipmentFeature.swift:127-134`).
 * 6. Books: a `Books.json` row whose `itemId` is the item (`ExtrasFeature.swift:90-92`).
 *
 * Null for an item in none, or an id the graph does not know.
 */
class ItemDomain(private val guideData: GuideData) {

    suspend fun name(itemId: String): String? {
        val graph = guideData.itemGraph()
        if (graph.item(itemId) == null) return null
        return when {
            guideData.fish().rows.any { it.itemId == itemId } -> ItemDetailStrings.DOMAIN_FISHING
            guideData.crops().rows.any { it.itemId == itemId } -> ItemDetailStrings.DOMAIN_CROPS
            guideData.recipes().rows.any { it.id == itemId } -> ItemDetailStrings.DOMAIN_COOKING
            guideData.museum().rows.any { graph.itemNamed(it.name)?.id == itemId } -> ItemDetailStrings.DOMAIN_MUSEUM
            EQUIPMENT_TABLES.any { hasItem(it, itemId) } -> ItemDetailStrings.DOMAIN_EQUIPMENT
            hasItem(BOOKS_TABLE, itemId) -> ItemDetailStrings.DOMAIN_BOOKS
            else -> null
        }
    }

    private suspend fun hasItem(table: String, itemId: String): Boolean =
        guideData.untypedTable(table).rows.any { it[ITEM_ID] == itemId }

    private companion object {
        const val ITEM_ID = "itemId"
        val EQUIPMENT_TABLES = listOf("Weapons.json", "Rings.json", "Boots.json", "Hats.json", "Trinkets.json")
        const val BOOKS_TABLE = "Books.json"
    }
}
