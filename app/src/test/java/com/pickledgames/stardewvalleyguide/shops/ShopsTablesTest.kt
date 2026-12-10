package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopClosureRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopExtraClosure
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [ShopsTables] over the bundled `guidedata/`: iOS `ShopsWiringTests.testTheDefaultDependenciesCarryTheBundledTables`
 * (`Packages/AppShell/Tests/AppShellTests/ShopsWiringTests.swift:31` at `034ccf35`, its table half), plus the field
 * mapping and iOS's drop rules (`PipelineRows.swift:1591-1633`, `:1159-1183`).
 */
class ShopsTablesTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val tables = ShopsFixtures.bundled

    @Test
    fun theDefaultDependenciesCarryTheBundledTables() = runBlocking {
        assertEquals(17, tables.shops.size)
        assertEquals("shops by id", tables.shops.map { it.id }.sorted(), tables.shops.map { it.id })
        assertEquals("Pierre's General Store", tables.shop("pierres-general-store")?.name)
        val calendar = CalendarTables(guideData)
        assertEquals(calendar.shopClosures().mapNotNull(ShopClosure::of), tables.closures)
        assertFalse(tables.closures.isEmpty())
        assertEquals(FestivalTables.load(guideData).festivals, tables.festivals)
        assertEquals(
            "the cart's days are its recurring event's",
            listOf(FarmWeekday.FRIDAY, FarmWeekday.SUNDAY),
            tables.openWeekdays["traveling-cart"],
        )
        assertEquals(false, tables.openWeekdays["pierres-general-store"]?.contains(FarmWeekday.WEDNESDAY))
        assertEquals(17, tables.openWeekdays.size)
        assertEquals("a shop with no closure row opens every day", FarmWeekday.entries, tables.openWeekdays["krobus"])
        assertEquals(
            listOf(FarmWeekday.WEDNESDAY, FarmWeekday.THURSDAY, FarmWeekday.FRIDAY, FarmWeekday.SATURDAY, FarmWeekday.SUNDAY),
            tables.openWeekdays["marnies-ranch"],
        )
    }

    /** Every row of `Shops.json` decodes (none is dropped) and each field lands where the file has it. */
    @Test
    fun theTableDecodesEveryRow() = runBlocking {
        val raw = guideData.untypedTable("Shops.json").rows
        assertEquals("a Shops.json row was dropped", raw.size, tables.shops.size)
        for (row in raw) {
            val shop = checkNotNull(tables.shop(row["id"] as String)) { "no ${row["id"]}" }
            assertEquals(row["name"], shop.name)
            assertEquals(row["ownerVillagerId"], shop.ownerVillagerId)
            assertEquals(row["ownerName"], shop.ownerName)
            assertEquals(row["location"], shop.location)
            assertEquals((row["open"] as Number).toInt(), shop.open)
            assertEquals((row["close"] as Number).toInt(), shop.close)
            assertEquals(row["note"], shop.note)
            assertEquals(row["stockRotates"], shop.stockRotates)
            val stock = row["stock"] as List<*>
            assertEquals("${shop.id} stock", stock.size, shop.stock.size)
            for ((index, any) in stock.withIndex()) {
                val s = any as Map<*, *>
                val typed = shop.stock[index]
                val where = "${shop.id} stock $index"
                assertEquals(where, s["kind"], typed.kind.raw)
                assertEquals(where, s["itemId"], typed.itemId)
                assertEquals(where, s["refId"], typed.refId)
                assertEquals(where, s["name"], typed.name)
                assertEquals(where, (s["price"] as Number).toInt(), typed.price)
                assertEquals(where, s["currency"], typed.currency.raw)
                assertEquals(where, s["currencyItemId"], typed.currencyItemId)
                assertEquals(where, s["seasons"], typed.seasons.map { it.raw })
                assertEquals(where, s["condition"], typed.condition)
            }
        }
        val closures = guideData.untypedTable("ShopClosures.json").rows
        assertEquals("a ShopClosures.json row was dropped", closures.size, tables.closures.size)
        for (row in closures) {
            val closure = checkNotNull(tables.closures.firstOrNull { it.id == row["id"] }) { "no closure ${row["id"]}" }
            val where = "closure ${closure.id}"
            assertEquals(where, row["shopName"], closure.shopName)
            assertEquals(where, row["closedWeekdays"], closure.closedWeekdays.map { it.raw })
            assertEquals(where, row["closedOnFestivals"], closure.closedOnFestivals)
            assertEquals(where, row["note"], closure.note)
            val extra = (row["extraClosures"] as List<*>).map { it as Map<*, *> }
            assertEquals(
                where,
                extra.map { Triple(it["season"], (it["day"] as Number).toInt(), it["note"]) },
                closure.extraClosures.map { Triple(it.season.raw, it.day, it.note) },
            )
        }
        assertTrue("closedOnFestivals is never read as one value", tables.closures.map { it.closedOnFestivals }.toSet().size == 2)
        val kinds = tables.shops.flatMap { shop -> shop.stock.map { it.kind } }.toSet()
        assertEquals("every stock kind is in the bundled table", StockKind.entries.toSet(), kinds)
    }

    /** iOS `ShopRow.dto` and `ShopClosureRow.dto`: an unknown stock kind, currency or season drops the shop; an
     *  unknown weekday or season drops the closure; an unknown recurring kind leaves the shop its closure days. */
    @Test
    fun anUnknownValueDropsTheRowAsIos() {
        val stock = ShopJson.StockJson("item", "(O)472", null, "Parsnip Seeds", 20, "gold", null, listOf("spring"), null)
        fun shop(id: String, vararg rows: ShopJson.StockJson) =
            ShopJson(id, id, null, "Owner", "Town", 900, 1700, null, false, rows.toList())
        val closure = ShopClosureRow("a", "A", listOf("monday"), false, emptyList(), null)
        val cart = RecurringEventRow("a", "travelingCart", listOf("friday"), null, emptyList(), null, "")
        val read = ShopsTables.of(
            shops = listOf(
                shop("a", stock),
                shop("b", stock, stock.copy(kind = "furniture")),
                shop("c", stock.copy(currency = "stardrops")),
                shop("d", stock.copy(seasons = listOf("spring", "monsoon"))),
            ),
            closures = listOf(closure, closure.copy(id = "b", closedWeekdays = listOf("funday"))),
            recurring = listOf(cart),
            festivals = emptyList(),
        )
        assertEquals(listOf("a"), read.shops.map { it.id })
        assertEquals(listOf("a"), read.closures.map { it.id })
        assertEquals(listOf(FarmWeekday.FRIDAY), read.openWeekdays["a"])
        assertNull(ShopClosure.of(closure.copy(extraClosures = listOf(
            ShopExtraClosure("monsoon", 1, "x"),
        ))))
        val unknownKind = ShopsTables.of(
            listOf(shop("a", stock)), listOf(closure), listOf(cart.copy(kind = "parade")), emptyList(),
        )
        assertEquals(FarmWeekday.entries - FarmWeekday.MONDAY, unknownKind.openWeekdays["a"])
        val closureDays = FarmWeekday.entries - FarmWeekday.MONDAY
        for ((what, event) in listOf(
            "a dated event with no weekdays" to RecurringEventRow("a", "nightMarket", emptyList(), "winter", listOf(15), null, ""),
            "an unknown season" to cart.copy(season = "monsoon"),
            "an unknown weekday" to cart.copy(weekdays = listOf("friday", "funday")),
        )) {
            val opens = ShopsTables.of(listOf(shop("a", stock)), listOf(closure), listOf(event), emptyList()).openWeekdays["a"]
            assertEquals("$what keeps the closure's days", closureDays, opens)
        }
        assertTrue(read.shop("b") == null)
        val unsorted = ShopsTables.of(listOf(shop("z", stock), shop("a", stock)), emptyList(), emptyList(), emptyList())
        assertEquals("shops by id", listOf("a", "z"), unsorted.shops.map { it.id })
    }
}
