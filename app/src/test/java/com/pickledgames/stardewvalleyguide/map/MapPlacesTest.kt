package com.pickledgames.stardewvalleyguide.map

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleFilters
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * [MapPlaces] (ASV-522): iOS `MapWiringTests` (`Packages/AppShell/Tests/AppShellTests/MapWiringTests.swift` at
 * `034ccf35`), the wiring cases and the focus halves of the "Show on map" cases (their screen halves are ASV-524's),
 * plus Android-only cases for the viewed player (DECISIONS A20) and a failed read. The fixture tables
 * (`test/resources/map/Schedules.fixture.json`, `MapPins.wiring.fixture.json`) are iOS's `fixtureContent()` tables,
 * written to a temporary directory as iOS writes them for `PipelineGuideDataLoader`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MapPlacesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val folder = TemporaryFolder()

    private val db = room.db
    private val preferences = context.getSharedPreferences("map-places-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val bundled = GuideDataTestFiles.guideData()
    private val errors = mutableListOf<String>()

    @Before
    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun resource(name: String): String =
        MapPlacesTest::class.java.getResourceAsStream("/map/$name")!!.use { it.readBytes().toString(Charsets.UTF_8) }

    /** iOS `fixtureContent()`: Abigail at the trailer from 7:00, Sandy in the desert (off the map), a summer Grape pin. */
    private fun fixtureGuideData(pins: Boolean = true, extraPinRows: List<String> = emptyList(), villagers: Boolean = false): GuideData {
        val dir = folder.newFolder()
        File(dir, "Schedules.json").writeText(resource("Schedules.fixture.json"))
        if (pins) {
            val table = resource("MapPins.wiring.fixture.json")
                .replace("\"rows\": [", "\"rows\": [" + extraPinRows.joinToString("") { "$it," })
            File(dir, "MapPins.json").writeText(table)
        }
        if (villagers) File(dir, "Villagers.json").writeText(File(GuideDataTestFiles.assetsDir, "Villagers.json").readText())
        return GuideData(FileGuideDataSource(dir))
    }

    /** A forage row of the test's own for Grape `(O)398` in [area], spawning in [seasons]. */
    private fun grapeRow(area: String, vararg seasons: String): String =
        """{"id": "forage:$area:grape", "kind": "forage", "locationId": null, "itemId": "(O)398", "text": null, """ +
            """"area": "$area", "x": 0.5, "y": 0.5, "seasons": [${seasons.joinToString { "\"$it\"" }}]}"""

    private fun farm(change: (FarmContext) -> FarmContext = { it }): Long = runBlocking {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, change(FarmContext.NEW_FARM_DEFAULT))
        id
    }

    private fun summer3(): Long = farm { it.copy(season = Season.SUMMER, day = 3) }

    private fun places(guideData: GuideData = bundled, player: ChecklistPlayer = ChecklistPlayer.HOST) =
        MapPlaces(guideData, store, player) { errors += it }

    private fun inputs(places: MapPlaces): MapInputs = runBlocking { places.inputs() }!!

    /** iOS `testThePinsComeFromTheTypedLoader`. */
    @Test
    fun thePinsComeFromTheTypedLoader() {
        farm()
        val bundledInputs = inputs(places())
        assertEquals(32, bundledInputs.pins.pins.count { it.kind == MapPinKind.LOCATION })
        assertTrue(bundledInputs.pins.pins.count { it.kind == MapPinKind.FORAGE } > 0)
        assertEquals(538, bundledInputs.pins.image?.width)
        assertEquals("a new farm's season", Season.SPRING, bundledInputs.season)
        assertFalse(bundledInputs.villagers.isEmpty())
        assertTrue(MapVillager("Abigail", "Abigail") in bundledInputs.villagers)
        // Android only: iOS `mapDeps`'s item names and time words.
        assertEquals("Grape", bundledInputs.itemName("(O)398"))
        assertEquals("1:30 PM", bundledInputs.timeTitle(1330))

        val injected = inputs(places(fixtureGuideData()))
        assertEquals(listOf("forage:beach:grape", "location:trailer"), injected.pins.pins.map { it.id })
        assertEquals("the injected schedules", "trailer", injected.villagerLocation("Abigail", 900))
    }

    /** iOS `testVillagerPlacesComeFromTheScheduleResolverOnTheFarmsDate`. */
    @Test
    fun villagerPlacesComeFromTheScheduleResolverOnTheFarmsDate() {
        val farmId = summer3()
        val farmContext = runBlocking { store.farms().first() }
            .single { it.id == farmId }.context
        val inputs = inputs(places())
        val resolver = ScheduleResolver(runBlocking { VillagerTables(bundled).schedules() })
        val summer3 = ScheduleFilters.default(farmContext).context
        assertEquals(FarmWeekday.WEDNESDAY, summer3.weekday)
        for (time in listOf(900, 1300, 2000)) {
            for (id in listOf("Abigail", "Pierre", "Sandy", "Linus")) {
                assertEquals(
                    "$id at $time",
                    resolver.location(id, time, summer3)?.locationId,
                    inputs.villagerLocation(id, time),
                )
            }
        }
        assertEquals(Season.SUMMER, inputs.season)
    }

    /**
     * iOS `scheduleVariant(on:)` adds `married` for the farm's spouse. On summer 3 (a Wednesday) Abigail is at the
     * museum at 1:00 PM (`abigail-wednesdays-in-spring-summer-winter`); married, she is on the farm
     * (`abigail-married-other-days`).
     */
    @Test
    fun theSpouseIsMarriedOnTheMap() {
        val farmId = summer3()
        val places = places()
        assertEquals("museum", inputs(places).villagerLocation("Abigail", 1300))
        runBlocking { FriendshipProgress(store, farmId) { ProgressScope.HOST }.setSpouse("Abigail") }
        val married = inputs(places)
        assertEquals("farm", married.villagerLocation("Abigail", 1300))
        assertEquals("only the spouse is married", "willow-lane-2", married.villagerLocation("Haley", 900))
        runBlocking { FriendshipProgress(store, farmId) { ProgressScope.HOST }.setSpouse(null) }
        assertEquals("museum", inputs(places).villagerLocation("Abigail", 1300))
    }

    /**
     * DECISIONS A20, the read half: the hearts are the viewed player's at the read. On summer 3 (a Wednesday) Haley
     * goes to the town square at 11:00 AM with 6 hearts with Alex (`haley-wednesdays-in-summer-winter-6-hearts-with-
     * alex`), else to the beach (`haley-summer`). Only the farmhand has those hearts; one [MapPlaces] follows the switch.
     */
    @Test
    fun theViewedPlayersHeartsPlaceTheVillager() {
        val farmId = summer3()
        val coop = CoopTestPlayers(store, preferences, room.scope())
        val places = places(player = coop.farmhandViewed(farmId, FARMHAND))
        runBlocking { FriendshipProgress(store, farmId, FARMHAND) { FARMHAND }.setHearts(6, "Alex") }
        assertNull(runBlocking { FriendshipProgress.readOnly(store, farmId, ProgressScope.HOST).storedHearts("Alex").first() })

        assertEquals("the farmhand's hearts", "town-square", inputs(places).villagerLocation("Haley", 1100))
        coop.view(farmId, PlayerRecord.hostId(farmId))
        assertEquals("the host's: none", "beach", inputs(places).villagerLocation("Haley", 1100))
        coop.view(farmId, FARMHAND)
        assertEquals("town-square", inputs(places).villagerLocation("Haley", 1100))
    }

    /** The focus half of iOS `testShowOnMapIsOfferedOnlyOnTheMapAndOpensItFocused`. */
    @Test
    fun villagerMapFocusIsOnlyForAPlaceOnTheMap() = runBlocking {
        farm()
        val places = places(fixtureGuideData())
        assertNull("off the map: no link", places.villagerMapFocus("Sandy"))
        assertNull("no schedule: no link", places.villagerMapFocus("Nobody"))
        assertEquals(MapFocus("location:trailer", MapLayer.VILLAGERS), places.villagerMapFocus("Abigail"))
        assertEquals("Show on map (9:00 AM)", MapPlaces.VILLAGER_MAP_LINK_TITLE)
    }

    /**
     * Android only (iOS `villagerMapFocus` at `MapTime.defaultTime`): on summer 3 (a Wednesday) Abigail is at the
     * general store at 9:00 AM and at the museum from 10:00 AM (`abigail-wednesdays-in-spring-summer-winter`).
     */
    @Test
    fun villagerMapFocusIsAtNineAm() = runBlocking {
        summer3()
        assertEquals(
            MapFocus("location:pierres-general-store", MapLayer.VILLAGERS),
            places().villagerMapFocus("Abigail"),
        )
    }

    /** The focus half of iOS `testForageItemsWithAPinOpenTheMap`. */
    @Test
    fun forageFocusIsTheFirstInSeasonPin() = runBlocking {
        farm { it.copy(season = Season.SUMMER) }
        val places = places()
        val grape = places.forageMapFocus("(O)398")
        assertNotNull(grape)
        assertEquals(MapLayer.FORAGE, grape!!.layer)
        val pin = MapTables(bundled).mapPins().pins.first { it.id == grape.pinId }
        assertEquals("(O)398", pin.itemId)
        assertTrue(Season.SUMMER in pin.seasons)
        assertNull("Parsnip has no forage pin", places.forageMapFocus("(O)24"))
        assertEquals("the first in-season pin by id", "forage:backwoods:grape", grape.pinId)
    }

    /**
     * Android only (iOS `forageMapFocus`'s rule): with a fall pin first by id, summer opens the summer pin, and winter,
     * where no pin spawns, opens the first pin by id. The rows are added out of id order.
     */
    @Test
    fun forageFocusPrefersTheFarmsSeasonThenTheFirstPin() = runBlocking {
        val farmId = farm { it.copy(season = Season.SUMMER) }
        val guideData = fixtureGuideData(extraPinRows = listOf(grapeRow("zoo", "summer"), grapeRow("aaa", "fall")))
        assertEquals(MapFocus("forage:beach:grape", MapLayer.FORAGE), places(guideData).forageMapFocus("(O)398"))
        store.updateContext(farmId) { it.copy(season = Season.WINTER) }
        assertEquals(MapFocus("forage:aaa:grape", MapLayer.FORAGE), places(guideData).forageMapFocus("(O)398"))
    }

    /** Android only (iOS `villagerMapFocus`'s first guard): a place the table lists as off the map has no link, even with a pin. */
    @Test
    fun aPlaceListedOffTheMapHasNoFocusEvenWithAPin() = runBlocking {
        farm()
        val desertPin = """{"id": "location:calico-desert", "kind": "location", "locationId": "calico-desert", """ +
            """"itemId": null, "text": null, "area": null, "x": 0.9, "y": 0.9, "seasons": []}"""
        val places = places(fixtureGuideData(extraPinRows = listOf(desertPin)))
        assertNotNull(MapTables(fixtureGuideData(extraPinRows = listOf(desertPin))).mapPins().pin("calico-desert"))
        assertNull(places.villagerMapFocus("Sandy"))
        assertEquals(MapFocus("location:trailer", MapLayer.VILLAGERS), places.villagerMapFocus("Abigail"))
    }

    /** Android only (iOS `mapDeps`): the villagers are those of the villagers table with a schedule, in its order. */
    @Test
    fun onlyVillagersWithAScheduleAreOnTheMap() {
        farm()
        assertEquals(
            listOf(MapVillager("Abigail", "Abigail"), MapVillager("Sandy", "Sandy")),
            inputs(places(fixtureGuideData(villagers = true))).villagers,
        )
    }

    /**
     * Android only (iOS `scheduleProgress`'s `eventSeen` and `scheduleVariant(on:)`'s spouse, read for the viewed player,
     * A20): on summer 7 (a Sunday, dry) the farmhand's spouse Alex stays on the farm at 11:00 AM
     * (`alex-married-other-days`), and goes to the saloon once the farmhand has seen heart event 155
     * (`alex-married-sundays-after-alex-s-14-heart-event`). The host, with no spouse and no event seen, finds him at the
     * beach (`alex-summer`).
     */
    @Test
    fun theViewedPlayersHeartEventsPlaceTheVillager() {
        val farmId = farm { it.copy(season = Season.SUMMER, day = 7) }
        val coop = CoopTestPlayers(store, preferences, room.scope())
        val places = places(player = coop.farmhandViewed(farmId, FARMHAND))
        runBlocking { FriendshipProgress(store, farmId, FARMHAND) { FARMHAND }.setSpouse("Alex") }
        assertEquals("the farmhand's spouse", "farm", inputs(places).villagerLocation("Alex", 1100))
        runBlocking { HeartEventProgress(store, farmId, FARMHAND) { FARMHAND }.setSeen(155, true) }
        assertEquals("the farmhand's event", "stardrop-saloon", inputs(places).villagerLocation("Alex", 1100))
        coop.view(farmId, PlayerRecord.hostId(farmId))
        assertEquals("the host's: no spouse, no event", "beach", inputs(places).villagerLocation("Alex", 1100))
    }

    /** Android only: no farm, or no pins table, is no inputs and no focus, never a throw. */
    @Test
    fun noFarmOrNoPinsGivesNothing() = runBlocking {
        val bundledPlaces = places()
        assertNull(bundledPlaces.inputs())
        assertNull(bundledPlaces.villagerMapFocus("Abigail"))
        assertNull(bundledPlaces.forageMapFocus("(O)398"))

        farm { it.copy(season = Season.SUMMER) }
        val noPins = places(fixtureGuideData(pins = false))
        assertNull(noPins.inputs())
        assertNull(noPins.villagerMapFocus("Abigail"))
        assertNull(noPins.forageMapFocus("(O)398"))
        assertNotNull(bundledPlaces.inputs())
    }

    /** Android only: a failed villagers table is no villagers, the places still resolve; the failure is reported. */
    @Test
    fun aFailedVillagersReadKeepsThePlaces() {
        farm()
        val inputs = inputs(places(fixtureGuideData()))
        assertEquals(emptyList<MapVillager>(), inputs.villagers)
        assertEquals("trailer", inputs.villagerLocation("Abigail", 900))
        assertTrue(errors.toString(), errors.any { it.startsWith("villagers: ") })
    }

    private companion object {
        const val FARMHAND = "farmhand-1"
    }
}
