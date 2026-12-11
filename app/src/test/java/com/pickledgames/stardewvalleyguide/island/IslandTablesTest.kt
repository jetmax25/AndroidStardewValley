package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

/**
 * ASV-580: [IslandTables] over the bundled `guidedata/`. Ports iOS `GingerIslandTablesTests`
 * (`Packages/GuideData/Tests/GuideDataTests/PipelineGuideDataLoaderTests.swift` at `034ccf35`) by name, and
 * `IslandWiringTests.testTheTablesComeFromTheTypedLoader` (`Packages/AppShell/Tests/AppShellTests/IslandWiringTests.swift`).
 */
class IslandTablesTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val tables = runBlocking { IslandTables.of(guideData) }

    /** The number of rows in the bundled JSON, read untyped (without the island decoders). */
    private fun jsonRowCount(table: String): Int = runBlocking { guideData.untypedTable("$table.json").rows.size }

    /** A decode error throws and an unknown enum value drops a row: either shows here. */
    @Test
    fun everyAccessorReturnsEveryJSONRow() {
        assertEquals(jsonRowCount(IslandTables.WALNUTS), tables.walnuts.size)
        assertEquals(jsonRowCount(IslandTables.PARROT_UNLOCKS), tables.parrotUnlocks.size)
        assertEquals(jsonRowCount(IslandTables.TRADES), tables.trades.size)
        assertEquals(jsonRowCount(IslandTables.FIELD_OFFICE_COLLECTIONS), tables.fieldOfficeCollections.size)
        assertEquals(jsonRowCount(IslandTables.JOURNAL_SCRAPS), tables.journalScraps.size)
        assertFalse(tables.walnuts.isEmpty())
    }

    @Test
    fun wikiVerifiedTotals() {
        assertEquals(130, tables.walnuts.sumOf { it.count })
        assertEquals(116, tables.parrotUnlocks.sumOf { it.walnutCost })
        assertEquals((1..11).toList(), tables.journalScraps.map { it.number })
        assertEquals(23, tables.trades.size)
    }

    @Test
    fun decodedValues() = runBlocking {
        val frog = tables.walnuts.single { it.id == "gourmand-frog" }
        assertEquals(15, frog.count)
        assertEquals(IslandArea.ISLAND_WEST, frog.area)
        assertEquals(WalnutMethod.FARMING, frog.method)
        assertEquals("islandFarmhouse", frog.requiresUnlockId)
        assertEquals(listOf("(O)254", "(O)262", "(O)248"), frog.itemIds)

        val pudding = tables.trades.single { it.id == "banana-pudding-recipe" }
        assertEquals(TradeReceiveKind.RECIPE, pudding.receiveKind)
        assertEquals("(O)904", pudding.receiveItemId)
        assertEquals("(O)881", pudding.giveItemId)
        assertEquals(30, pudding.giveQuantity)

        val mask = tables.trades.single { it.id == "bluebird-mask" }
        assertEquals(TradeAvailability.WEEKDAYS, mask.availability)
        assertEquals(listOf("wednesday"), mask.weekdays)
        assertEquals("Bluebird Mask", guideData.itemGraph().item(mask.receiveItemId)?.name)

        val largeAnimal = tables.fieldOfficeCollections.first()
        assertEquals("Large Animal", largeAnimal.name)
        assertEquals(6, largeAnimal.slots.sumOf { it.quantity })
        assertEquals(6, largeAnimal.walnutReward)

        val west = tables.parrotUnlocks.single { it.id == "islandWest" }
        assertEquals(10, west.walnutCost)
        assertEquals(listOf("islandNorth"), west.prerequisiteIds)
        assertEquals("scrap-4-dig", tables.journalScraps.firstOrNull { it.number == 4 }?.walnutId)
    }

    /** Every item id the island tables name opens an Items row (is in the item graph). */
    @Test
    fun everyReferencedItemResolves() = runBlocking {
        val graph = guideData.itemGraph()
        val ids = tables.walnuts.flatMap { it.itemIds } +
            tables.trades.flatMap { listOf(it.giveItemId, it.receiveItemId) } +
            tables.fieldOfficeCollections.flatMap { c -> c.slots.map { it.itemId } }
        assertFalse(ids.isEmpty())
        for (id in ids) assertNotNull(id, graph.item(id))
    }

    /**
     * iOS `testTheTablesComeFromTheTypedLoader`: the bundled counts are the contrast, and a [GuideData] over other files
     * (every island table empty) yields no row: the tables come from the loader they are given, never a bundled copy.
     * The orders are iOS's: walnuts, unlocks and collections by `inGameOrder`, scraps by `number`, trades as stored.
     */
    @Test
    fun theTablesComeFromTheTypedLoader() = runBlocking {
        assertEquals(
            listOf(64, 11, 23, 4, 11),
            listOf(
                tables.walnuts.size, tables.parrotUnlocks.size, tables.trades.size, tables.fieldOfficeCollections.size,
                tables.journalScraps.size,
            ),
        )
        for (orders in listOf(
            tables.walnuts.map { it.inGameOrder },
            tables.parrotUnlocks.map { it.inGameOrder },
            tables.fieldOfficeCollections.map { it.inGameOrder },
            tables.journalScraps.map { it.number },
        )) {
            assertEquals("not in iOS's order", orders.sorted(), orders)
        }
        assertEquals("banana-pudding-recipe", tables.trades.first().id)

        val empty = IslandTables.of(overriding(TABLES.associateWith { envelope(it, "") }))
        assertEquals(
            listOf(0, 0, 0, 0, 0),
            listOf(
                empty.walnuts.size, empty.parrotUnlocks.size, empty.trades.size, empty.fieldOfficeCollections.size,
                empty.journalScraps.size,
            ),
        )
    }

    /**
     * iOS `ParrotUnlockRow.dto` is nil for an unknown area and `IslandTradeRow.dto` for an unknown kind or availability:
     * those rows are dropped. An `oddDays` trade (iOS declares the case, no bundled row uses it) is kept, and so are a
     * collection with no slots and a scrap with no walnut: iOS `FieldOfficeCollectionRow.dto` and `JournalScrapRow.dto`
     * are never nil.
     */
    @Test
    fun anUnlockOrTradeWithAnUnknownValueIsDroppedAndTheRestKept() = runBlocking {
        val unlocks = listOf(
            """{"id":"kept","name":"Kept","area":"islandNorth","walnutCost":1,"inGameOrder":1,"prerequisiteIds":[]}""",
            """{"id":"mainland","name":"Mainland","area":"mainland","walnutCost":2,"inGameOrder":2,"prerequisiteIds":[]}""",
        ).joinToString(",")
        val trades = listOf(
            trade("gift", "gift", "always"),
            trade("seasonal", "item", "seasonal"),
            trade("odd", "item", "oddDays"),
            trade("recipe", "recipe", "weekdays"),
        ).joinToString(",")
        val collections =
            """{"id":"empty","name":"Empty","inGameOrder":1,"slots":[],"walnutReward":2,"walnutId":"fo-empty"}"""
        val scraps = """{"id":"scrap-1","number":1,"location":"No clue.","walnutId":null}"""
        val islands = IslandTables.of(
            overriding(
                mapOf(
                    IslandTables.PARROT_UNLOCKS to envelope(IslandTables.PARROT_UNLOCKS, unlocks),
                    IslandTables.TRADES to envelope(IslandTables.TRADES, trades),
                    IslandTables.FIELD_OFFICE_COLLECTIONS to envelope(IslandTables.FIELD_OFFICE_COLLECTIONS, collections),
                    IslandTables.JOURNAL_SCRAPS to envelope(IslandTables.JOURNAL_SCRAPS, scraps),
                ),
            ),
        )
        assertEquals(listOf("kept"), islands.parrotUnlocks.map { it.id })
        assertEquals(listOf("odd", "recipe"), islands.trades.map { it.id })
        assertEquals(
            listOf(TradeAvailability.ODD_DAYS to TradeReceiveKind.ITEM, TradeAvailability.WEEKDAYS to TradeReceiveKind.RECIPE),
            islands.trades.map { it.availability to it.receiveKind },
        )
        assertEquals("a null weekdays reads as none", emptyList<String>(), islands.trades.first().weekdays)
        assertEquals(
            listOf(FieldOfficeCollection("empty", "Empty", 1, emptyList(), 2, "fo-empty")),
            islands.fieldOfficeCollections,
        )
        assertEquals(listOf(JournalScrap("scrap-1", 1, "No clue.", null)), islands.journalScraps)
    }

    private fun trade(id: String, kind: String, availability: String) =
        """{"id":"$id","giveItemId":"(O)88","giveQuantity":1,"receiveItemId":"(O)91","receiveQuantity":1,""" +
            """"receiveKind":"$kind","availability":"$availability","weekdays":null,"availabilityNote":null}"""

    /** iOS `WalnutRow.dto` is nil for an unknown area or method: that row is dropped, the rest kept in order. */
    @Test
    fun aWalnutWithAnUnknownAreaOrMethodIsDropped() = runBlocking {
        val rows = listOf(
            walnut("kept-late", "islandEast", "dig", 2),
            walnut("unknown-area", "mainland", "dig", 1),
            walnut("unknown-method", "islandWest", "teleport", 3),
            walnut("kept-early", "volcano", "combat", 0),
        ).joinToString(",")
        val islands = IslandTables.of(overriding(mapOf(IslandTables.WALNUTS to envelope(IslandTables.WALNUTS, rows))))
        assertEquals(listOf("kept-early", "kept-late"), islands.walnuts.map { it.id })
        assertEquals(IslandArea.VOLCANO, islands.walnuts.first().area)
        assertEquals(WalnutMethod.COMBAT, islands.walnuts.first().method)
        assertEquals("no itemIds key reads as none", emptyList<String>(), islands.walnuts.first().itemIds)
        assertEquals("the other tables are the bundled ones", 11, islands.parrotUnlocks.size)
    }

    private fun walnut(id: String, area: String, method: String, order: Int) =
        """{"id":"$id","area":"$area","method":"$method","count":1,"inGameOrder":$order,""" +
            """"requiresUnlockId":null,"hint":"h","solution":"s"}"""

    private fun envelope(table: String, rows: String) =
        """{"contentVersion":1,"gameVersion":"1.6","schemaVersion":${GuideData.SCHEMA_VERSION},"table":"$table","rows":[$rows]}"""

    /** The bundled files, with [files] (table name → JSON text) in place of those tables. */
    private fun overriding(files: Map<String, String>): GuideData = GuideData(
        GuideDataSource { path ->
            files[path.removeSuffix(".json")]?.byteInputStream() ?: File(GuideDataTestFiles.assetsDir, path).inputStream()
        },
    )

    private companion object {
        val TABLES = listOf(
            IslandTables.WALNUTS, IslandTables.PARROT_UNLOCKS, IslandTables.TRADES, IslandTables.FIELD_OFFICE_COLLECTIONS,
            IslandTables.JOURNAL_SCRAPS,
        )
    }
}
