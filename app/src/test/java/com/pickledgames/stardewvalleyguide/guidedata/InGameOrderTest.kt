package com.pickledgames.stardewvalleyguide.guidedata

import com.pickledgames.stardewvalleyguide.checklists.fishing.Fish
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumEntry
import com.pickledgames.stardewvalleyguide.villagers.GiftReaction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-338: the one [sortedInGameOrder] gives the order each list's own copy gave, on the bundled tables. The "old"
 * comparators below are the removed copies, verbatim: `MuseumModel.sortedInGameOrder`, `FishingModel.sortedInGameOrder`
 * and the generic one `villagers/CalendarSort.kt` held (the gift lists').
 */
class InGameOrderTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val graph: ItemGraph by lazy { runBlocking { guideData.itemGraph() } }

    @Test
    fun museumRows_keepTheOldOrder() {
        val rows = runBlocking { guideData.museum().rows }.mapNotNull { row ->
            val category = MuseumCategory.fromRaw(row.kind) ?: return@mapNotNull null
            MuseumEntry(
                id = row.id,
                name = row.name,
                category = category,
                itemId = graph.itemNamed(row.name)?.id,
                description = row.description,
                locations = row.locations,
                price = row.price,
                isCompleted = false,
            )
        }
        assertTrue("Museum.json rows", rows.size > 90)
        val old = rows.sortedWith(
            compareBy<MuseumEntry, Int?>(nullsLast()) { row -> row.itemId?.let(ItemGraph::gameOrder) }
                .thenBy { it.name },
        )
        val shuffled = rows.shuffled(java.util.Random(338))
        assertEquals(old.map { it.id }, shuffled.sortedInGameOrder(id = { it.itemId }, name = { it.name }).map { it.id })
        assertEquals(old.map { it.id }, rows.sortedInGameOrder(id = { it.itemId }, name = { it.name }).map { it.id })
    }

    @Test
    fun fishRows_keepTheOldOrder() {
        val fish = runBlocking { guideData.fish().rows }.map { Fish.of(it, isCompleted = false) }
        assertTrue("Fish.json rows", fish.size > 60)
        val old = fish.sortedWith(compareBy<Fish, Int?>(nullsLast()) { ItemGraph.gameOrder(it.itemId) }.thenBy { it.name })
        val shuffled = fish.shuffled(java.util.Random(338))
        assertEquals(old.map { it.id }, shuffled.sortedInGameOrder(id = { it.itemId }, name = { it.name }).map { it.id })
        assertEquals(old.map { it.id }, fish.sortedInGameOrder(id = { it.itemId }, name = { it.name }).map { it.id })
    }

    @Test
    fun villagerGiftRows_keepTheOldOrder() {
        val reactions = runBlocking {
            GiftReaction.of(guideData.giftTastes().rows, guideData.villagers().rows, graph)
        }
        assertTrue("GiftTastes.json rows", reactions.size > 500)
        val itemId: (GiftReaction) -> String? = { graph.itemNamed(it.itemName)?.id }
        for (villager in reactions.map { it.villagerName }.distinct()) {
            val rows = reactions.filter { it.villagerName == villager }
            assertEquals(
                villager,
                oldGenericOrder(rows, itemId) { it.itemName },
                rows.sortedInGameOrder(id = itemId, name = { it.itemName }),
            )
        }
    }

    /** The removed `villagers/CalendarSort.kt` copy, verbatim. */
    private fun <T> oldGenericOrder(rows: List<T>, id: (T) -> String?, name: (T) -> String): List<T> =
        rows.map { Triple(id(it)?.let(ItemGraph::gameOrder), name(it), it) }
            .sortedWith { one, two ->
                val a = one.first
                val b = two.first
                when {
                    a != null && b != null && a != b -> a.compareTo(b)
                    a != null && b == null -> -1
                    a == null && b != null -> 1
                    else -> one.second.compareTo(two.second)
                }
            }
            .map { it.third }
}
