package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** ASV-317: the four Perfection tables over the committed assets (iOS `034ccf35`), and their drop rules. */
class PerfectionRowsTest {

    private val tables = PerfectionTables(GuideDataTestFiles.guideData())

    /**
     * iOS `testTheCategoryIdsAreTheTablesStrings`, plus the bundled weights' sum. (The overall percent that iOS
     * `testWeightsComeFromTheDecodedFixture` checks is ported by ASV-318's `PerfectionCalculatorTest`.)
     */
    @Test
    fun elevenCategoriesInTheTrackersOrderWhoseWeightsSumTo100() = runBlocking {
        val categories = tables.categories()
        assertEquals(11, categories.size)
        assertEquals(PerfectionCategoryKind.entries.toList(), categories.map { it.kind })
        assertEquals((1..11).toList(), categories.map { it.inGameOrder })
        assertEquals(100, categories.sumOf { it.weight })
        val shipped = categories.first()
        assertEquals(PerfectionCategoryRow(PerfectionCategoryKind.PRODUCE_SHIPPED, "Produce & Forage Shipped", 15, 154, 1), shipped)
        assertEquals("produceShipped", shipped.id)
    }

    @Test
    fun sevenStardropsInGameOrderWithTheirGates() = runBlocking {
        val stardrops = tables.stardrops()
        assertEquals(7, stardrops.size)
        assertEquals(
            listOf(
                "stardew-valley-fair", "mines-floor-100", "spouse-or-roommate", "krobus", "old-master-cannoli",
                "master-angler", "museum-collection",
            ),
            stardrops.map { it.id },
        )
        val byId = stardrops.associateBy { it.id }
        assertEquals(StardropGate.FAIR_FALL_16, byId.getValue("stardew-valley-fair").gate)
        assertEquals("stardew-valley-fair", byId.getValue("stardew-valley-fair").festivalId)
        assertEquals(StardropPrice(2000, StardropCurrency.STAR_TOKEN), byId.getValue("stardew-valley-fair").price)
        assertEquals(StardropGate.MUSEUM_DONATIONS_60, byId.getValue("krobus").gate)
        assertEquals(60, byId.getValue("krobus").museumDonations)
        assertEquals(95, byId.getValue("museum-collection").museumDonations)
        assertEquals(StardropGate.NONE, byId.getValue("museum-collection").gate)
        assertEquals("master-angler", byId.getValue("master-angler").achievementId)
        assertTrue(byId.getValue("master-angler").gingerIsland)
        assertEquals(12.5, byId.getValue("spouse-or-roommate").hearts!!, 0.0)
    }

    @Test
    fun oneHundredFiftyFourShippingSlotsInGameOrder() = runBlocking {
        val rows = tables.shippingCollection()
        assertEquals(154, rows.size)
        assertEquals((1..154).toList(), rows.map { it.inGameOrder })
        assertEquals(10, rows.count { it.islandOnly })
        assertEquals(100, rows.count { it.seasons.isEmpty() })
        assertEquals(listOf(Season.FALL), rows.single { it.id == "amaranth" }.seasons)
        assertEquals("(O)300", rows.single { it.id == "amaranth" }.itemId)
    }

    @Test
    fun thirtyFourFriendshipRowsByVillagerId() = runBlocking {
        val rows = tables.friendship()
        assertEquals(34, rows.size)
        assertEquals(rows.sortedBy { it.villagerId }, rows)
        assertEquals(PerfectionFriendshipRow("Abigail", 8), rows.first())
        assertEquals(mapOf(10 to 22, 8 to 12), rows.groupingBy { it.hearts }.eachCount())
    }

    /** iOS `PipelineRows.swift:1800-1880`: an unknown category id, gate, currency or season drops the row. */
    @Test
    fun anUnknownIdGateCurrencyOrSeasonDropsTheRow() = runBlocking {
        val categories = PerfectionTables(fixture(PerfectionTables.CATEGORIES, FIXTURE_CATEGORIES)).categories()
        assertEquals(listOf(PerfectionCategoryKind.OBELISKS, PerfectionCategoryKind.STARDROPS), categories.map { it.kind })
        val stardrops = PerfectionTables(fixture(PerfectionTables.STARDROPS, FIXTURE_STARDROPS)).stardrops()
        assertEquals(listOf("mines-floor-100"), stardrops.map { it.id })
        val shipping = PerfectionTables(fixture(PerfectionTables.SHIPPING_COLLECTION, FIXTURE_SHIPPING)).shippingCollection()
        assertEquals(listOf("parsnip"), shipping.map { it.id })
    }

    private fun fixture(table: String, rows: String): GuideData {
        val json = """{"table": "$table", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
            "generatedBy": "fixture", "rows": $rows}"""
        return GuideData(GuideDataSource { path ->
            if (path == "$table.json") json.byteInputStream() else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
    }

    private companion object {
        /** Two known ids out of order and one unknown. */
        const val FIXTURE_CATEGORIES = """
        [{"id": "stardrops", "name": "Stardrops", "weight": 10, "wikiTotal": 7, "inGameOrder": 7},
         {"id": "moonlightJellies", "name": "Jellies", "weight": 1, "wikiTotal": 1, "inGameOrder": 3},
         {"id": "obelisks", "name": "Obelisks", "weight": 4, "wikiTotal": 4, "inGameOrder": 2}]
        """

        /** One good row; one with gate `rainbow`; one with currency `qiGem`. */
        const val FIXTURE_STARDROPS = """
        [{"id": "mines-floor-100", "name": "Mines floor 100", "inGameOrder": 2, "source": "Floor 100.", "gate": "none",
          "gingerIsland": false},
         {"id": "rainbow", "name": "Rainbow", "inGameOrder": 1, "source": "?", "gate": "rainbow", "gingerIsland": false},
         {"id": "qi", "name": "Qi", "inGameOrder": 3, "source": "?", "gate": "none", "gingerIsland": false,
          "price": {"amount": 1, "currency": "qiGem"}}]
        """

        /** One good row and one with season `monsoon`. */
        const val FIXTURE_SHIPPING = """
        [{"id": "parsnip", "itemId": "(O)24", "name": "Parsnip", "anyFlavor": false, "page": 1, "inGameOrder": 1,
          "seasons": ["spring"], "islandOnly": false},
         {"id": "rain-root", "itemId": "(O)1", "name": "Rain Root", "anyFlavor": false, "page": 1, "inGameOrder": 2,
          "seasons": ["spring", "monsoon"], "islandOnly": false}]
        """
    }
}
