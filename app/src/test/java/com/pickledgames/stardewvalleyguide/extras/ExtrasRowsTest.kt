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

    /** A [GuideData] over the committed assets with [table] replaced by [rows] (iOS `ExtrasFixtureTests` set-up). */
    private fun fixture(table: String, rows: String): GuideData {
        val json = """{"table": "$table", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
            "generatedBy": "fixture", "rows": $rows}"""
        return GuideData(GuideDataSource { path ->
            if (path == "$table.json") json.byteInputStream() else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
    }

    /**
     * ASV-257 (out-of-ticket, ported from iOS `ExtrasFixtureTests.testBooksDecodeInPageOrderWithTheirSources`): page
     * order, not file order, and the row with the unknown kind `magic` is dropped.
     */
    @Test
    fun fixtureBooksDecodeInPageOrderWithTheirSources() = runBlocking {
        val books = ExtrasTables(fixture("Books", FIXTURE_BOOKS)).books()
        assertEquals(listOf("price-catalogue", "dwarvish-safety-manual", "bait-and-bobber"), books.map { it.id })
        assertEquals(listOf(BookKind.POWER, BookKind.POWER, BookKind.SKILL), books.map { it.kind })
        assertEquals(
            BookRow(
                id = "price-catalogue", itemId = "(UNSOURCED)PriceCatalogue", name = "Price Catalogue",
                kind = BookKind.POWER, effect = "Shows the sell price of the items in your inventory.", inGameOrder = 1,
                sources = listOf(
                    BookSource(
                        BookSourceKind.BOOKSELLER, "Sold by the Bookseller.", null, null,
                        BookPrice(3000, null, BookCurrency.GOLD), null,
                    ),
                ),
            ),
            books[0],
        )
        assertEquals(listOf(BookSourceKind.SHOP, BookSourceKind.BOOKSELLER), books[1].sources.map { it.kind })
        assertEquals("dwarf", books[1].sources[0].shopId)
        assertEquals(3, books[1].sources[1].fromYear)
        assertEquals(BookPrice(5000, 10000, BookCurrency.GOLD), books[2].sources[0].price)
        assertNull(books[2].sources[1].price)
    }

    /**
     * ASV-257 (out-of-ticket, ported from iOS `ExtrasFixtureTests.testRaccoonRequestsDecodeSlotsOptionsAndRewards`):
     * page order, and the row with the unknown season `monsoon` is dropped.
     */
    @Test
    fun fixtureRaccoonRequestsDecodeSlotsOptionsAndRewards() = runBlocking {
        val requests = ExtrasTables(fixture("RaccoonRequests", FIXTURE_RACCOON)).raccoonRequests()
        assertEquals(listOf("1", "5", "repeat"), requests.map { it.id })
        val first = requests[0]
        assertEquals(1, first.number)
        assertEquals("the-giant-stump", first.questId)
        assertEquals(listOf("Crab pot catch", "Smoked fish"), first.slots.map { it.label })
        assertEquals(
            RaccoonSlot("Crab pot catch", 1, 5, listOf(RaccoonOption(listOf("(O)372", "(O)718"), null, null, emptyList()))),
            first.slots[0],
        )
        assertEquals(listOf(listOf(Season.SPRING), listOf(Season.FALL)), first.slots[1].options.map { it.seasons })
        assertEquals(
            listOf(RaccoonReward(listOf("(UNSOURCED)CarrotSeeds", "(UNSOURCED)BroccoliSeeds"), "Seeds for the season", 25)),
            first.rewards,
        )
        val fifth = requests.single { it.id == "5" }.slots.first()
        assertEquals(2, fifth.choose)
        assertNull(fifth.quantity)
        assertEquals(listOf(20, 99), fifth.options.map { it.quantity })
        val repeat = requests[2]
        assertEquals(RaccoonRequestKind.REPEAT, repeat.kind)
        assertNull(repeat.number)
        assertTrue(repeat.slots.isEmpty())
        assertEquals(emptyList<String>(), repeat.rewards.first().itemIds)
    }

    /**
     * ASV-257 (out-of-ticket, the books and raccoon half of iOS `ExtrasFixtureTests.testEveryBundledReferenceIsAnItem`):
     * every book item and every raccoon option and reward item in the bundled tables is an item.
     */
    @Test
    fun everyBundledBookAndRaccoonReferenceIsAnItem() = runBlocking {
        val guideData = GuideDataTestFiles.guideData()
        val graph = guideData.itemGraph()
        val extras = ExtrasTables(guideData)
        val referenced = extras.books().map { it.itemId } + extras.raccoonRequests().flatMap { request ->
            request.slots.flatMap { slot -> slot.options.flatMap { it.baseItemIds } } +
                request.rewards.flatMap { it.itemIds }
        }
        assertTrue("${referenced.size} references", referenced.size > 40)
        assertEquals(emptyList<String>(), referenced.filter { graph.item(it) == null })
    }

    /** ASV-257: a table that fails to load throws (iOS records a load error and returns none; Android surfaces it). */
    @Test
    fun aFailedBooksOrRaccoonTableThrows() {
        val broken = GuideData(GuideDataSource { path ->
            if (path == "Books.json" || path == "RaccoonRequests.json") throw java.io.IOException("missing $path")
            File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        val tables = ExtrasTables(broken)
        assertTrue(runCatching { runBlocking { tables.books() } }.isFailure)
        assertTrue(runCatching { runBlocking { tables.raccoonRequests() } }.isFailure)
    }

    private companion object {
        /** iOS `ExtrasFixtureTests.books`: two power books, one skill book, one row of the unknown kind `magic`. */
        const val FIXTURE_BOOKS = """
        [{"effect": "Shows the sell price of the items in your inventory.", "id": "price-catalogue", "inGameOrder": 1,
          "itemId": "(UNSOURCED)PriceCatalogue", "kind": "power", "name": "Price Catalogue",
          "sources": [{"fromYear": null, "kind": "bookseller", "price": {"amount": 3000, "currency": "gold", "maxAmount": null},
                       "requestId": null, "shopId": null, "text": "Sold by the Bookseller."}]},
         {"effect": "Gives 250 Fishing XP.", "id": "bait-and-bobber", "inGameOrder": 20,
          "itemId": "(UNSOURCED)BaitAndBobber", "kind": "skill", "name": "Bait And Bobber",
          "sources": [{"fromYear": null, "kind": "bookseller", "price": {"amount": 5000, "currency": "gold", "maxAmount": 10000},
                       "requestId": null, "shopId": null, "text": "Sold by the Bookseller."},
                      {"fromYear": null, "kind": "other", "price": null, "requestId": null, "shopId": null,
                       "text": "Sometimes sold at the Traveling Cart."}]},
         {"effect": "Your own bombs hurt you 25% less.", "id": "dwarvish-safety-manual", "inGameOrder": 11,
          "itemId": "(UNSOURCED)DwarvishSafetyManual", "kind": "power", "name": "Dwarvish Safety Manual",
          "sources": [{"fromYear": null, "kind": "shop", "price": {"amount": 4000, "currency": "gold", "maxAmount": null},
                       "requestId": null, "shopId": "dwarf", "text": "Sold by the Dwarf in the Mines."},
                      {"fromYear": 3, "kind": "bookseller", "price": {"amount": 20000, "currency": "gold", "maxAmount": null},
                       "requestId": null, "shopId": null, "text": "Sold by the Bookseller."}]},
         {"effect": "Fixture only.", "id": "banana", "inGameOrder": 2, "itemId": "(O)91", "kind": "magic",
          "name": "Banana", "sources": []}]
        """

        /** iOS `ExtrasFixtureTests.raccoon`: requests 5 and 1 (file order), the repeat row, one row with season `monsoon`. */
        const val FIXTURE_RACCOON = """
        [{"id": "5", "inGameOrder": 5, "kind": "request", "note": null, "number": 5, "questId": null,
          "rewards": [{"itemIds": ["(UNSOURCED)JungleTank"], "label": null, "quantity": 1}],
          "slots": [{"choose": 2, "label": "Two of these, picked at random", "quantity": null,
                     "options": [{"baseItemIds": ["(O)767"], "label": null, "quantity": 20, "seasons": []},
                                 {"baseItemIds": ["(O)766"], "label": null, "quantity": 99, "seasons": []}]}]},
         {"id": "1", "inGameOrder": 1, "kind": "request", "note": null, "number": 1, "questId": "the-giant-stump",
          "rewards": [{"itemIds": ["(UNSOURCED)CarrotSeeds", "(UNSOURCED)BroccoliSeeds"], "label": "Seeds for the season",
                       "quantity": 25}],
          "slots": [{"choose": 1, "label": "Crab pot catch", "quantity": 5,
                     "options": [{"baseItemIds": ["(O)372", "(O)718"], "label": null, "quantity": null, "seasons": []}]},
                    {"choose": 1, "label": "Smoked fish", "quantity": 1,
                     "options": [{"baseItemIds": ["(O)132"], "label": null, "quantity": null, "seasons": ["spring"]},
                                 {"baseItemIds": ["(O)139"], "label": null, "quantity": null, "seasons": ["fall"]}]}]},
         {"id": "repeat", "inGameOrder": 6, "kind": "repeat", "note": "Each request after the fifth repeats one.",
          "number": null, "questId": null, "slots": [],
          "rewards": [{"itemIds": [], "label": "The next item you have not shipped", "quantity": null}]},
         {"id": "9", "inGameOrder": 9, "kind": "request", "note": null, "number": 9, "questId": null, "rewards": [],
          "slots": [{"choose": 1, "label": "x", "quantity": 1,
                     "options": [{"baseItemIds": [], "label": "x", "quantity": null, "seasons": ["monsoon"]}]}]}]
        """
    }
}
