package com.pickledgames.stardewvalleyguide.guidedata

import com.pickledgames.stardewvalleyguide.farm.Season
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.Executors

/** ASV-120: the item graph over the committed tables (iOS `034ccf35`), and the public `typedTable`. */
class ItemGraphTest {

    private val graph = runBlocking { GuideDataTestFiles.guideData().itemGraph() }

    @Test
    fun itemsAndLovedCounts() {
        assertEquals(1054, graph.allItems.size)
        assertEquals(153, graph.allItems.count { graph.lovedBy(it.id).isNotEmpty() })
    }

    @Test
    fun prismaticShardIsLovedByThirtyThreeVillagersInIdOrder() {
        val villagers = graph.lovedBy("(O)74").map { it.villagerId }
        assertEquals(33, villagers.size)
        assertEquals("Abigail", villagers.first())
        assertEquals("Wizard", villagers.last())
        assertTrue(villagers.containsAll(listOf("Kent", "Leo")))
        assertEquals(villagers.sorted(), villagers)
        assertTrue(graph.lovedBy("(O)74").all { it.taste == "love" })
    }

    @Test
    fun parsnipIsNeededForItsStandardBundleThenRecipes() {
        assertEquals(
            listOf(
                ItemUse(ItemUse.Kind.BUNDLE, "spring-crops-bundle", "Spring Crops Bundle", 1),
                ItemUse(ItemUse.Kind.RECIPE, "(O)199", "Parsnip Soup", 1),
                ItemUse(ItemUse.Kind.RECIPE, "(O)240", "Farmer's Lunch", 1),
            ),
            graph.neededFor("(O)24"),
        )
    }

    @Test
    fun prismaticShardIsNeededForTheMissingBundleThenTheMuseum() {
        assertEquals(
            listOf(
                ItemUse(ItemUse.Kind.BUNDLE, "the-missing-bundle", "The Missing Bundle", 1),
                ItemUse(ItemUse.Kind.MUSEUM, "mineral:prismatic-shard", "Prismatic Shard", 1),
            ),
            graph.neededFor("(O)74"),
        )
    }

    @Test
    fun noRemixedBundleIsNeeded() = runBlocking {
        val remixedIds = GuideDataTestFiles.guideData().bundles().rows.filter { it.variant != "standard" }.map { it.id }.toSet()
        assertTrue(remixedIds.isNotEmpty())
        val uses = graph.allItems.flatMap { graph.neededFor(it.id) }
        assertTrue(uses.none { it.kind == ItemUse.Kind.BUNDLE && it.ownerId in remixedIds })
    }

    @Test
    fun pufferfishSourcesBySeason() {
        assertEquals(emptyList<ItemSource>(), graph.sources("(O)128", Season.SPRING))
        val summer = graph.sources("(O)128", Season.SUMMER)
        assertEquals(1, summer.size)
        assertEquals("fish", summer.single().kind)
        assertEquals(summer, graph.sources("(O)128", null))
        assertEquals(emptyList<ItemSource>(), graph.sources("(O)no-such-item", null))
    }

    @Test
    fun itemsResolveByIdNameAndAlias() {
        assertEquals("(O)24", graph.itemNamed("PARSNIP")?.id)
        assertEquals("Parsnip", graph.item("(O)24")?.name)
        val aliased = graph.allItems.first { it.aliases.isNotEmpty() }
        assertEquals(aliased.id, graph.itemNamed(aliased.aliases.first().uppercase())?.id)
        assertNull(graph.itemNamed("No Such Item"))
        assertNull(graph.item("(O)no-such-item"))
    }

    @Test
    fun abigailsLovedGiftItemsAreSortedByName() {
        val loved = graph.lovedGiftItems("abigail")
        assertTrue(loved.isNotEmpty())
        assertEquals(loved.sortedWith(compareBy({ it.name }, { it.id })), loved)
        assertTrue(loved.all { item -> graph.lovedBy(item.id).any { it.villagerId == "Abigail" } })
        assertEquals(loved, graph.lovedGiftItems("ABIGAIL"))
        assertEquals(emptyList<ItemRow>(), graph.lovedGiftItems("nobody"))
    }

    @Test
    fun gameOrderReadsTheNumberAfterTheQualifier() {
        assertEquals(128, ItemGraph.gameOrder("(O)128"))
        assertEquals(74, ItemGraph.gameOrder("74"))
        assertNull(ItemGraph.gameOrder("(UNSOURCED)Goby"))
        assertNull(ItemGraph.gameOrder("(O)"))
        assertNull(ItemGraph.gameOrder("(O)Moss"))
    }

    @Test
    fun itemGraphIsBuiltOnceOnTheIoDispatcher() {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "guidedata-io") }
        try {
            val files = FileGuideDataSource(GuideDataTestFiles.assetsDir)
            val threads = mutableListOf<String>()
            val data = GuideData(
                source = { path ->
                    // Coroutine debug mode (on under tests) appends " @coroutine#n" to the thread name.
                    synchronized(threads) { threads += Thread.currentThread().name.substringBefore(" @") }
                    files.open(path)
                },
                ioDispatcher = executor.asCoroutineDispatcher(),
            )
            val (first, second) = runBlocking { data.itemGraph() to data.itemGraph() }
            assertSame(first, second)
            assertEquals("each of the five tables read once", 5, threads.size)
            assertEquals(setOf("guidedata-io"), threads.toSet())
        } finally {
            executor.shutdown()
        }
    }

    /** A table no sprint has typed, as a later ticket would type it in its own file. */
    data class WalnutRow(val id: String, val area: String, val count: Int)

    @Test
    fun typedTableTypesAnotherTableAndChecksItsEnvelope() = runBlocking {
        val data = GuideDataTestFiles.guideData()
        val walnuts = data.typedTable("Walnuts", WalnutRow::class.java)
        assertEquals("Walnuts", walnuts.table)
        assertEquals(GuideDataTestFiles.expectedRowCounts.getValue("Walnuts.json"), walnuts.rows.size)
        assertTrue(walnuts.rows.all { it.id.isNotEmpty() && it.area.isNotEmpty() && it.count > 0 })

        val wrongName = GuideData({ path ->
            check(path == "Fish.json") { path }
            """{"contentVersion":8,"gameVersion":"1.6.15","schemaVersion":1,"table":"Walnuts","rows":[]}""".byteInputStream()
        })
        try {
            wrongName.typedTable("Fish", WalnutRow::class.java)
            fail("expected the table-name guard to refuse Fish.json")
        } catch (e: IllegalStateException) {
            assertTrue(e.message, e.message!!.contains("holds table 'Walnuts', expected 'Fish'"))
        }
    }
}
