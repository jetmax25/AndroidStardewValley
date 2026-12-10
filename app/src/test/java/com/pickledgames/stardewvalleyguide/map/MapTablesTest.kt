package com.pickledgames.stardewvalleyguide.map

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * [MapTables] (ASV-520): iOS `MapPinsFixtureTests` (`Packages/GuideData/Tests/GuideDataTests/MapPinsFixtureTests.swift`
 * at `034ccf35`), case by case. The fixture (`test/resources/map/MapPins.fixture.json`) is iOS's rows and meta as one
 * envelope, written to a temporary directory as `MapPins.json` and read through a [FileGuideDataSource], as iOS writes
 * it to a temporary directory for `PipelineGuideDataLoader`.
 */
class MapTablesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val errors = mutableListOf<String>()

    private val fixture: String by lazy {
        MapTablesTest::class.java.getResourceAsStream("/map/MapPins.fixture.json")!!
            .use { it.readBytes().toString(Charsets.UTF_8) }
    }

    private fun tables(json: String = fixture): MapTables {
        val dir = folder.newFolder()
        File(dir, "MapPins.json").writeText(json)
        return MapTables(GuideData(FileGuideDataSource(dir))) { errors += it }
    }

    private fun mapPins(json: String = fixture): MapPins = runBlocking { tables(json).mapPins() }

    /** The fixture with its `rows` replaced, or its `meta` removed (iOS `loader(rows:meta:)`). */
    private fun fixtureWith(rows: String? = null, dropMeta: Boolean = false): String {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val adapter = Moshi.Builder().build().adapter<Map<String, Any?>>(type).serializeNulls()
        val envelope = adapter.fromJson(fixture)!!.toMutableMap()
        if (rows != null) envelope["rows"] = Moshi.Builder().build().adapter(List::class.java).fromJson(rows)
        if (dropMeta) envelope.remove("meta")
        return adapter.toJson(envelope)
    }

    @Test
    fun theFixtureDecodesValueByValue() {
        val map = mapPins()
        assertEquals(MapImage("Rotated Map", 538, 818), map.image)
        assertEquals(listOf("calico-desert", "oasis"), map.offMapLocationIds)
        assertEquals(
            listOf(
                "forage:beach:party-shell", "forage:secret-woods:common-mushroom",
                "location:beach", "location:farm", "location:stardrop-saloon",
            ),
            map.pins.map { it.id },
        )
        assertEquals(3, map.pins.count { it.kind == MapPinKind.LOCATION })
        assertEquals(2, map.pins.count { it.kind == MapPinKind.FORAGE })
        assertEquals(
            MapPin("location:farm", MapPinKind.LOCATION, "farm", null, null, null, 0.6013, 0.4358, emptyList()),
            map.pin("farm"),
        )
        assertEquals(
            MapPin(
                "forage:secret-woods:common-mushroom", MapPinKind.FORAGE, null, "(O)404", null, "secret-woods",
                0.5344, 0.0984, listOf(Season.SPRING, Season.FALL),
            ),
            map.pins[1],
        )
        assertNull(map.pin("oasis"))
        assertEquals(emptyList<String>(), errors)
    }

    @Test
    fun aSharedWikiNameKeepsItsTextAndNoItem() {
        val shell = mapPins().pins.first { it.id == "forage:beach:party-shell" }
        assertNull(shell.itemId)
        assertEquals("Party Shell", shell.text)
        assertEquals(listOf(Season.SUMMER), shell.seasons)
    }

    @Test
    fun foragePinsBySeason() {
        val map = mapPins()
        assertEquals(listOf("forage:secret-woods:common-mushroom"), map.foragePins(Season.FALL).map { it.id })
        assertEquals(listOf("forage:beach:party-shell"), map.foragePins(Season.SUMMER).map { it.id })
        assertTrue(map.foragePins(Season.WINTER).isEmpty())
    }

    @Test
    fun aPinOffTheImageOrOfAnUnknownKindOrSeasonIsDropped() {
        val rows = """
            [{"id": "a", "kind": "location", "locationId": "farm", "itemId": null, "text": null, "area": null,
              "x": 1.2, "y": 0.5, "seasons": []},
             {"id": "b", "kind": "pin", "locationId": "farm", "itemId": null, "text": null, "area": null,
              "x": 0.5, "y": 0.5, "seasons": []},
             {"id": "c", "kind": "forage", "locationId": null, "itemId": "(O)404", "text": null, "area": "beach",
              "x": 0.5, "y": 0.5, "seasons": ["monsoon"]},
             {"id": "d", "kind": "location", "locationId": "farm", "itemId": null, "text": null, "area": null,
              "x": 0, "y": 1, "seasons": []}]
        """.trimIndent()
        assertEquals(listOf("d"), mapPins(fixtureWith(rows = rows)).pins.map { it.id })
    }

    @Test
    fun aTableWithoutMetaIsUnreadable() {
        val tables = tables(fixtureWith(dropMeta = true))
        val map = runBlocking { tables.mapPins() }
        assertSame(MapPins.EMPTY, map)
        assertTrue("$errors", errors.any { it.startsWith("MapPins:") })
        // Read once per MapTables: a second call answers from the first read, logging nothing new.
        assertSame(map, runBlocking { tables.mapPins() })
        assertEquals(1, errors.size)
    }

    /** Android-only: `pin(locationId)` answers location pins only, as iOS `pin(locationID:)` filters on the kind. */
    @Test
    fun aForagePinIsNeverTheLocationPin() {
        val forage = MapPin("forage:farm:x", MapPinKind.FORAGE, locationId = "farm", x = 0.5, y = 0.5)
        assertNull(MapPins(null, listOf(forage), emptyList()).pin("farm"))
    }

    /** Android-only: a cancelled first read is rethrown, logs nothing and is not cached as [MapPins.EMPTY]. */
    @Test
    fun aCancelledFirstReadIsNotCachedAsEmpty() {
        val tables = tables()
        var cancelled = false
        runBlocking {
            try {
                coroutineScope {
                    cancel()
                    tables.mapPins()
                }
            } catch (e: CancellationException) {
                cancelled = true
            }
        }
        assertTrue("first read was cancelled", cancelled)
        assertEquals(emptyList<String>(), errors)
        assertEquals(5, runBlocking { tables.mapPins() }.pins.size)
    }

    /** Android-only: the y bound, which no iOS case covers. Below the image is dropped; (1, 0) is kept. */
    @Test
    fun aPinBelowTheImageIsDropped() {
        val rows = """
            [{"id": "e", "kind": "location", "locationId": "farm", "itemId": null, "text": null, "area": null,
              "x": 0.5, "y": 1.0001, "seasons": []},
             {"id": "f", "kind": "location", "locationId": "farm", "itemId": null, "text": null, "area": null,
              "x": 1, "y": 0, "seasons": []}]
        """.trimIndent()
        assertEquals(listOf("f"), mapPins(fixtureWith(rows = rows)).pins.map { it.id })
    }

    // Bundled tables

    private val bundled = GuideDataTestFiles.guideData()

    private fun bundledPins(): MapPins = runBlocking { MapTables(bundled) { errors += it }.mapPins() }

    @Test
    fun everyScheduleLocationIsPinnedOrOffTheMapNeverBoth() = runBlocking {
        val map = bundledPins()
        val known = bundled.untypedTable("ScheduleLocations.json").rows.map { it["id"] as String }.toSet()
        val pinned = map.pins.filter { it.kind == MapPinKind.LOCATION }.mapNotNull { it.locationId }
        val offMap = map.offMapLocationIds.toSet()
        assertEquals(39, known.size)
        assertEquals(pinned.size, pinned.toSet().size)
        assertEquals(emptySet<String>(), pinned.toSet() intersect offMap)
        assertEquals(known, pinned.toSet() union offMap)
        assertEquals(32, pinned.size)
        assertEquals(7, offMap.size)
        assertEquals(emptyList<String>(), errors)
    }

    @Test
    fun bundledPinsAreOnTheImageAndForageItemsResolve() = runBlocking {
        val map = bundledPins()
        val graph = bundled.itemGraph()
        assertEquals(MapImage("Rotated Map", 538, 818), map.image)
        assertEquals(106, map.pins.size)
        for (pin in map.pins) {
            assertTrue(pin.id, pin.x in 0.0..1.0 && pin.y in 0.0..1.0)
        }
        val forage = map.pins.filter { it.kind == MapPinKind.FORAGE }
        assertEquals(74, forage.size)
        for (pin in forage) {
            val itemId = pin.itemId
            assertNotNull(pin.id, itemId)
            assertNotNull(pin.id, graph.item(itemId!!))
            assertFalse(pin.id, pin.seasons.isEmpty())
        }
        assertEquals(emptyList<String>(), errors)
    }
}
