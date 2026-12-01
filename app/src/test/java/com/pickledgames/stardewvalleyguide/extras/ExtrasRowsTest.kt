package com.pickledgames.stardewvalleyguide.extras

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** ASV-256: the Books, RaccoonRequests, FishPonds and BooksellerVisits tables over the committed assets (iOS `034ccf35`). */
class ExtrasRowsTest {

    private val tables = ExtrasTables(GuideDataTestFiles.guideData())

    @Test
    fun twentySixBooksNineteenPowerThenSevenSkillInGameOrder() = runBlocking {
        val books = tables.books()
        assertEquals(26, books.size)
        assertEquals(19, books.count { it.kind == BookKind.POWER })
        assertEquals(7, books.count { it.kind == BookKind.SKILL })
        assertEquals((1..26).toList(), books.map { it.inGameOrder })
        assertTrue(books.take(19).all { it.kind == BookKind.POWER })
        val price = books.first()
        assertEquals("price-catalogue", price.id)
        assertEquals("(UNSOURCED)PriceCatalogue", price.itemId)
        val source = price.sources.single()
        assertEquals(BookSourceKind.BOOKSELLER, source.kind)
        assertEquals(BookPrice(3000, null, BookCurrency.GOLD), source.price)
        assertTrue(books.flatMap { it.sources }.any { it.price?.currency == BookCurrency.CALICO_EGG })
    }

    @Test
    fun sixRaccoonRowsRequestsOneToFiveThenOneRepeat() = runBlocking {
        val requests = tables.raccoonRequests()
        assertEquals(6, requests.size)
        assertEquals(listOf("1", "2", "3", "4", "5", "repeat"), requests.map { it.id })
        assertEquals(5, requests.count { it.kind == RaccoonRequestKind.REQUEST })
        assertEquals(1, requests.count { it.kind == RaccoonRequestKind.REPEAT })
        assertEquals((1..5).toList(), requests.take(5).map { it.number })
        assertEquals("the-giant-stump", requests[0].questId)
        assertTrue(requests.drop(1).all { it.questId == null })
        val repeat = requests.last()
        assertNull(repeat.number)
        assertTrue(repeat.slots.isEmpty())
        val smoked = requests[0].slots.first { it.label == "Smoked fish" }
        assertEquals(listOf(Season.SPRING), smoked.options.first().seasons)
        assertEquals(25, requests[0].rewards.single().quantity)
    }

    @Test
    fun seventyThreePondsTenLegendaryAndGobyGates() = runBlocking {
        val ponds = tables.fishPonds()
        assertEquals(73, ponds.size)
        assertEquals(10, ponds.count { it.legendary })
        assertEquals((1..73).toList(), ponds.map { it.inGameOrder })
        val goby = ponds.single { it.id == "goby" }
        assertEquals(3, goby.initialCapacity)
        assertEquals(10, goby.maxCapacity)
        assertEquals(listOf(3, 5, 7), goby.gates.map { it.population })
        assertEquals(5, goby.gate(atCapacity = 5)?.population)
        assertNull(goby.gate(atCapacity = 4))
        assertTrue(ponds.filter { it.legendary }.all { it.initialCapacity == 1 && it.maxCapacity == 1 })
    }

    @Test
    fun fourBooksellerRowsInSeasonOrder() = runBlocking {
        val visits = tables.booksellerVisits()
        assertEquals(listOf("spring", "summer", "fall", "winter"), visits.map { it.season })
    }


    /**
     * ASV-258 (out-of-ticket, ported from iOS `ExtrasFixtureTests.testFishPondDecodesTwoGatesInPopulationOrder`): one
     * hand-written pond with its gates out of order decodes with them sorted by population.
     */
    @Test
    fun fixturePondDecodesTwoGatesInPopulationOrder() = runBlocking {
        val fixture = """
            {"table": "FishPonds", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
             "generatedBy": "fixture", "rows": [
             {"fishItemId": "(O)798", "id": "midnight-squid", "inGameOrder": 5, "initialCapacity": 3, "legendary": false,
              "maxCapacity": 10, "name": "Midnight Squid",
              "gates": [{"population": 8, "options": [{"itemId": "(O)560", "maxQuantity": 1, "minQuantity": 1}]},
                        {"population": 3, "options": [{"itemId": "(O)393", "maxQuantity": 3, "minQuantity": 3},
                                                      {"itemId": "(O)397", "maxQuantity": 2, "minQuantity": 2}]}],
              "produce": [{"fallback": false, "itemId": "(O)814", "maxQuantity": 2, "minPopulation": 1, "minQuantity": 1}]}]}
        """.trimIndent()
        val guideData = GuideData(GuideDataSource { path ->
            if (path == "FishPonds.json") fixture.byteInputStream() else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        val pond = ExtrasTables(guideData).fishPonds().single()
        assertEquals("midnight-squid", pond.id)
        assertEquals("(O)798", pond.fishItemId)
        assertEquals(listOf(3, 10), listOf(pond.initialCapacity, pond.maxCapacity))
        assertEquals(false, pond.legendary)
        assertEquals(listOf(3, 8), pond.gates.map { it.population })
        assertEquals(
            listOf(FishPondGateOption("(O)393", 3, 3), FishPondGateOption("(O)397", 2, 2)),
            pond.gates[0].options,
        )
        assertEquals(2, pond.gate(atCapacity = 3)?.options?.size)
        assertEquals(listOf("(O)560"), pond.gate(atCapacity = 8)?.options?.map { it.itemId })
        assertNull(pond.gate(atCapacity = 10))
        assertEquals(listOf(FishPondProduce("(O)814", 1, 1, 2, false)), pond.produce)
    }

    /**
     * ASV-258 (out-of-ticket, the pond half of iOS `ExtrasFixtureTests.testEveryBundledReferenceIsAnItem`): every fish,
     * gate option and produce id in the bundled `FishPonds.json` is an item.
     */
    @Test
    fun everyBundledPondReferenceIsAnItem() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val graph = guideData.itemGraph()
        val referenced = ExtrasTables(guideData).fishPonds().flatMap { pond ->
            listOf(pond.fishItemId) + pond.gates.flatMap { gate -> gate.options.map { it.itemId } } +
                pond.produce.map { it.itemId }
        }
        assertTrue("${referenced.size} references", referenced.size > 700)
        assertEquals(emptyList<String>(), referenced.filter { graph.item(it) == null })
    }

    @Test
    fun wordsMatchExtrasText() {
        assertEquals("Spring", ExtrasStrings.season(Season.SPRING))
        assertEquals("Winter", ExtrasStrings.season(Season.WINTER))
        assertEquals("2, 3 and 5", ExtrasStrings.and(listOf("2", "3", "5")))
        assertEquals("3 and 5", ExtrasStrings.and(listOf("3", "5")))
        assertEquals("7", ExtrasStrings.and(listOf("7")))
        assertEquals("Coral ×3", ExtrasStrings.quantity("Coral", 3, 3))
        assertEquals("Sea Urchin ×1–2", ExtrasStrings.quantity("Sea Urchin", 1, 2))
        assertEquals("Coral", ExtrasStrings.quantity("Coral", 1))
    }
}
