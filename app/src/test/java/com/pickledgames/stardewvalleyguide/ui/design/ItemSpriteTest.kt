package com.pickledgames.stardewvalleyguide.ui.design

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleItemNames
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcItem
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.farm.CcKey
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterListMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingListMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.GiftsListContent
import com.pickledgames.stardewvalleyguide.ui.villagers.GiftsListSections
import com.pickledgames.stardewvalleyguide.ui.villagers.sprite
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-348: [ItemSprite.of] returns exactly what each of the three copies it replaced returned (Cooking's `itemSprite`,
 * Community Center's `sprite`, the Gifts list's `sprite`; their pre-ASV-348 bodies are copied below as the oracles), for
 * every id of `Recipes.json`, the bundle items and the gift tables, with the item graph and before it loads. The old
 * functions, now delegates, are checked against the same oracles.
 */
class ItemSpriteTest {
    private val guideData = GuideDataTestFiles.guideData()
    private val graph: ItemGraph = runBlocking { guideData.itemGraph() }

    @Test
    fun everyRecipeId_matchesTheOldCookingCopy() = runBlocking {
        val recipes = guideData.recipes().rows
        val pairs = recipes.map { Dish.of(it, isCompleted = false).let { d -> d.itemId to d.name } } +
            recipes.flatMap { row -> row.ingredients.map { it.itemId to it.name } }
        assertTrue(pairs.size > 100)
        assertTrue("the generic \"Fish\" ingredient has no id", pairs.any { it.first == null })
        for ((id, name) in pairs) {
            for (g in listOf(graph, null)) {
                val old = oldCooking(id, name, g)
                assertEquals("$id $name", old, ItemSprite.of(g, id, name))
                assertEquals("$id $name", old, CookingListMetric.itemSprite(id, name, g))
            }
        }
        val dishes = CookingModel.dishRows(guideData).map { Dish.of(it, isCompleted = false) }
        for (dish in dishes) assertEquals(dish.name, oldCooking(dish.itemId, dish.name, graph), CookingListMetric.sprite(dish, graph))
    }

    @Test
    fun everyBundleItem_matchesTheOldCommunityCenterCopy() = runBlocking {
        val items = guideData.bundles().rows.flatMap { it.items }.map { item ->
            CcItem(
                name = item.name, quantity = item.quantity, itemId = item.itemId ?: BundleItemNames.itemId(item.name, graph),
                seasons = item.seasons, guide = "", travelingMerchant = item.travelingMerchant,
                alternativeGroup = item.alternativeGroup, key = CcKey("test", item.name), isCompleted = false,
            )
        }
        assertTrue(items.size > 100)
        assertTrue("a money row", items.any { CommunityCenterListMetric.isMoney(it) })
        assertTrue("an item with no spriteKey", items.any { it.itemId != null && graph.item(it.itemId!!)?.spriteKey == null })
        for (item in items) {
            for (g in listOf(graph, null)) {
                val old = oldCommunityCenter(item, g)
                assertEquals(item.name, old, CommunityCenterListMetric.sprite(item, g))
                // The helper is the id branch: an item row with an id draws exactly what the old copy drew.
                val id = item.itemId
                if (id != null && !CommunityCenterListMetric.isMoney(item)) assertEquals(item.name, old, ItemSprite.of(g, id, item.name))
            }
        }
    }

    @Test
    fun everyGiftItem_matchesTheOldGiftsCopy_blankWithNoSpriteKey() = runBlocking {
        val content = GiftsListContent.load(guideData)
        val pairs = content.model.uniqueItems.map { content.itemIdForName(it.name) to it.name }
        assertTrue(pairs.size > 100)
        // ASV-449 (BACKLOG 11.9.12): the Items table's own spriteKey, not the graph built from it, so a count that the
        // data catch-up changes is not pinned.
        val table = guideData.items().rows.associate { it.id to it.spriteKey }
        var blank = 0
        for ((id, name) in pairs) {
            for (g in listOf(graph, null)) {
                val old = oldGifts(g, id, name)
                assertEquals("$id $name", old, ItemSprite.of(g, id, name))
                assertEquals("$id $name", old, GiftsListSections.sprite(g, id, name))
            }
            assertEquals("$id $name", oldGifts(graph, id, name), content.sprite(id, name))
            if (id != null) assertEquals("$id $name draws its Items row's spriteKey", table[id], ItemSprite.of(graph, id, name))
            if (id != null && ItemSprite.of(graph, id, name) == null) {
                blank++
                // A gift item draws blank only when its row has no spriteKey, as on iOS (BACKLOG 9.1.8).
                assertTrue("$id $name is in the Items table", table.containsKey(id))
                assertNull("$id $name draws blank, so its row has no spriteKey", table[id])
            }
        }
        assertTrue("some gift items have no spriteKey", blank > 0)
    }

    @Test
    fun noIdIsTheName_anIdWithNoSpriteKeyIsBlank() {
        assertEquals("Fish", ItemSprite.of(graph, null, "Fish"))
        assertEquals("Fish", ItemSprite.of(null, null, "Fish"))
        assertNull(ItemSprite.of(graph, "(O)829", "Ginger"))
        assertNull(ItemSprite.of(null, "(O)24", "Parsnip"))
        assertEquals(graph.item("(O)24")!!.spriteKey, ItemSprite.of(graph, "(O)24", "Parsnip"))
    }

    private companion object {
        /** `CookingListMetric.itemSprite` before ASV-348. */
        fun oldCooking(itemId: String?, name: String, graph: ItemGraph?): String? =
            if (itemId == null) name else graph?.item(itemId)?.spriteKey

        /** `CommunityCenterListMetric.sprite` before ASV-348. */
        fun oldCommunityCenter(item: CcItem, graph: ItemGraph?): String? {
            if (CommunityCenterListMetric.isMoney(item)) return CommunityCenterListMetric.GOLD_ART
            val itemId = item.itemId
            if (itemId == null) return if (graph == null) null else item.name
            return graph?.item(itemId)?.spriteKey
        }

        /** `GiftsListSections.sprite` before ASV-348. */
        fun oldGifts(graph: ItemGraph?, id: String?, name: String): String? =
            if (id == null) name else graph?.item(id)?.spriteKey
    }
}
