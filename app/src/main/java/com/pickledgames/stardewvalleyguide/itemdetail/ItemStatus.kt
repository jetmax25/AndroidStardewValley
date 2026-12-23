package com.pickledgames.stardewvalleyguide.itemdetail

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.farm.CcKey
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.toggleCommunityCenter
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Where a "Your status" row's check-off is stored: `tracker_progress` on farm [farmId], [domain] / [entityId]. It names
 * no player: a write asks for the one viewed when it runs (DECISIONS A20).
 */
data class ItemStatusKey(val farmId: Long, val domain: String, val entityId: String)

/** One "Your status" row: iOS `ItemStatusEntry`. [key] is where tapping it toggles. */
data class ItemStatusEntry(val title: String, val isDone: Boolean, val key: ItemStatusKey)

/**
 * What "Your status" shows for an item on a farm, read from [FarmStore] by the keys the lists use: iOS
 * `AppShellCoordinator.itemStatus` (`AppShellCoordinator.swift:2480-2520` at `034ccf35`).
 *
 * In order:
 * - "Caught": the `Fish.json` row whose `itemId` is the item; [TrackerDomains.FISH], entity = the row id (= the item
 *   id), per-player.
 * - "Cooked" (ASV-207): the dish row ([CookingModel.dishRows], `Recipes.json`) whose id is the item;
 *   [TrackerDomains.COOKED_DISHES] (`eventIds`), entity = the row's `legacyKey` as a decimal string, per-player.
 * - "Donated": one per `Museum.json` row whose name resolves to the item through the graph; [TrackerDomains.MUSEUM],
 *   entity = the row id (ASV-008 keys).
 * - One per **standard** Community Center record ([CommunityCenterSlots.standardRecords], iOS
 *   `communityCenterService.rooms()`) whose name resolves to the item through the graph, whatever the farm's remix
 *   setting or route; always [TrackerDomains.CC_STANDARD]. A record whose name resolves to no item ("Parsnip High
 *   Quality") shows on none. Titled by the bundle, or "<bundle>: <record>" when the record's name differs (Wood and
 *   More Wood sit in one bundle).
 *
 * An id the graph does not know has no rows. The fixed "Shipped" row is the screen's, not an entry.
 *
 * On a co-op farm "Caught" and "Cooked" are per player; "Donated" and the bundle rows are shared, and [FarmStore]
 * stores them under the host whatever the player.
 */
class ItemStatus(
    private val store: FarmStore,
    private val guideData: GuideData,
    /** Whose rows [toggle] writes: asked when it runs. */
    private val player: ChecklistPlayer,
    private val slots: CommunityCenterSlots = CommunityCenterSlots(store, guideData),
) {

    /** [itemId]'s rows on [farm] as [playerId] sees them; re-emits on every check-off of the four domains. */
    fun entries(farm: StoredFarm, itemId: String, playerId: String): Flow<List<ItemStatusEntry>> =
        combine(
            store.completedIds(farm.id, TrackerDomains.FISH, playerId),
            store.completedIds(farm.id, TrackerDomains.COOKED_DISHES, playerId),
            store.completedIds(farm.id, TrackerDomains.MUSEUM, playerId),
            slots.standardRecords(farm),
        ) { caught, cooked, donated, records ->
            val graph = guideData.itemGraph()
            val item = graph.item(itemId) ?: return@combine emptyList()
            fun key(domain: String, entityId: String) = ItemStatusKey(farm.id, domain, entityId)
            val entries = mutableListOf<ItemStatusEntry>()
            guideData.fish().rows.firstOrNull { it.itemId == itemId }?.let { fish ->
                entries += ItemStatusEntry(ItemDetailStrings.CAUGHT, fish.id in caught, key(TrackerDomains.FISH, fish.id))
            }
            CookingModel.dishRows(guideData).firstOrNull { it.id == itemId }?.let { dish ->
                val entity = dish.legacyKey.toString()
                entries += ItemStatusEntry(ItemDetailStrings.COOKED, entity in cooked, key(TrackerDomains.COOKED_DISHES, entity))
            }
            guideData.museum().rows.filter { graph.itemNamed(it.name)?.id == itemId }.forEach { row ->
                entries += ItemStatusEntry(ItemDetailStrings.DONATED, row.id in donated, key(TrackerDomains.MUSEUM, row.id))
            }
            records.filter { graph.itemNamed(it.itemName)?.id == itemId }.forEach { record ->
                entries += ItemStatusEntry(
                    title = if (record.itemName == item.name) record.bundleName
                    else ItemDetailStrings.bundleRecord(record.bundleName, record.itemName),
                    isDone = record.completed,
                    key = key(record.key.domain, record.key.entityId),
                )
            }
            entries
        }

    /**
     * A check-off: flips [entry]'s flag for the player viewed now ([ChecklistPlayer.forWrite]), the read and the write
     * in one transaction.
     */
    suspend fun toggle(entry: ItemStatusEntry) {
        val key = entry.key
        if (key.domain == TrackerDomains.CC_STANDARD) {
            // Shared, so the host's row whatever the player; the helper also reports a completed bundle.
            store.toggleCommunityCenter(guideData, key.farmId, CcKey(key.domain, key.entityId))
        } else {
            store.toggleCompleted(key.farmId, key.domain, key.entityId, player.forWrite(key.farmId))
        }
    }
}
