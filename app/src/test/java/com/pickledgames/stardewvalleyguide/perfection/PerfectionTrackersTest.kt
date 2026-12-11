package com.pickledgames.stardewvalleyguide.perfection

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.buildings.BuildingsDomains
import com.pickledgames.stardewvalleyguide.buildings.BuildingsSnapshot
import com.pickledgames.stardewvalleyguide.buildings.BuildingsTables
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-317 over a Room in-memory [FarmStore]: ports of iOS `PerfectionCalculatorTests` (stardrop, shipped, domain and
 * Great Friends cases) and `NextBestStepTests`' seven doable-now gate tests
 * (`Packages/PerfectionFeature/Tests/PerfectionFeatureTests/` at `034ccf35`). Museum and fish counts are passed in as
 * plain values, as ASV-309's counts will be.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PerfectionTrackersTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val farmDao = room.db.getFarmDao()
    private val preferences = context.getSharedPreferences("perfection-trackers-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val tables = PerfectionTables(GuideDataTestFiles.guideData())
    private val stardrops = runBlocking { tables.stardrops() }
    private val shipping = runBlocking { tables.shippingCollection() }
    private val festivals = runBlocking { GuideDataTestFiles.guideData().festivals().rows }

    // MARK: domains

    /** iOS `testTheStardropAndShippedDomainRawValues`; both are per-player (`ProgressScope.swift:61, 64`). */
    @Test
    fun domainRawValues() = runBlocking {
        assertEquals("stardrop", PerfectionTrackers.STARDROP)
        assertEquals("shipped", PerfectionTrackers.SHIPPED)
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(PerfectionTrackers.STARDROP))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(PerfectionTrackers.SHIPPED))
        StardropProgress(store, farmA).toggle("mines-floor-100")
        ShippedProgress(store, farmA).toggle("parsnip")
        val rows = trackerDao.allRows(farmA).associateBy { it.domain }
        assertEquals(setOf("stardrop", "shipped"), rows.keys)
        assertEquals("mines-floor-100", rows.getValue("stardrop").entityId)
        assertTrue("a tick is a completion flag", rows.getValue("stardrop").completed)
        assertEquals("parsnip", rows.getValue("shipped").entityId)
        assertTrue(rows.getValue("shipped").completed)
        assertEquals(ProgressScope.HOST, rows.getValue("stardrop").playerId)
    }

    // MARK: stardrops

    /** iOS `testTickingThreeAlwaysDoableStardropsCountsThreeOfSeven` (exit step 5). */
    @Test
    fun tickingThreeStardropsCountsThreeOfSeven() = runBlocking {
        val progress = StardropProgress(store, farmA)
        assertEquals(0, progress.doneCount(stardrops, 0, 95, allFishCaught = false).first())
        for (id in listOf("mines-floor-100", "old-master-cannoli", "museum-collection")) progress.toggle(id)
        assertEquals(3, progress.doneCount(stardrops, 0, 95, allFishCaught = false).first())
        assertEquals(7, stardrops.size)
    }

    /** iOS `testTheMuseumStardropIsComputedOnceEveryDonationIsIn`; plus the bundled 95-donation row. */
    @Test
    fun museumStardropComputed() = runBlocking {
        val museum = stardrop("museum-collection", StardropGate.NONE, museumDonations = 2)
        val progress = StardropProgress(store, farmA)
        assertFalse(StardropProgress.isComputed(museum, 1, 2, allFishCaught = false))
        assertEquals(StardropStatus(false, false), progress.statuses(listOf(museum), 1, 2, false).first()[museum.id])
        val done = progress.statuses(listOf(museum), 2, 2, false).first().getValue(museum.id)
        assertTrue(done.computed)
        assertTrue(done.done)
        assertFalse("computed writes nothing", done.handTicked)
        assertTrue(trackerDao.allRows(farmA).isEmpty())

        val bundled = stardrops.single { it.id == "museum-collection" }
        assertFalse(StardropProgress.isComputed(bundled, 94, 95, false))
        assertTrue(StardropProgress.isComputed(bundled, 95, 95, false))
        assertFalse("the row's 95 must be reached, not only the total", StardropProgress.isComputed(bundled, 90, 90, false))
        assertFalse("an empty museum table proves nothing", StardropProgress.isComputed(bundled, 95, 0, false))
    }

    /** iOS `testKrobusIsNeverComputedFromDonations`: Krobus's 60 donations are a gate, not a completion. */
    @Test
    fun krobusNeverComputed() = runBlocking {
        val krobus = stardrop("krobus", StardropGate.MUSEUM_DONATIONS_60, museumDonations = 60)
        assertFalse(StardropProgress.isComputed(krobus, 95, 95, allFishCaught = true))
        assertFalse(StardropProgress.isComputed(stardrops.single { it.id == "krobus" }, 95, 95, true))
        assertEquals(1, StardropProgress(store, farmA).doneCount(stardrops, 95, 95, false).first())
    }

    /** iOS `testTheMasterAnglerStardropIsComputedOnceEveryFishIsCaught`. */
    @Test
    fun masterAnglerComputed() = runBlocking {
        val angler = stardrop("master-angler", StardropGate.GINGER_ISLAND, achievementId = "master-angler")
        val progress = StardropProgress(store, farmA)
        assertFalse(progress.statuses(listOf(angler), 0, 0, allFishCaught = false).first().getValue(angler.id).done)
        assertTrue(progress.statuses(listOf(angler), 0, 0, allFishCaught = true).first().getValue(angler.id).done)
        assertEquals(1, progress.doneCount(stardrops, 0, 95, allFishCaught = true).first())
    }

    /** iOS `testAManualTickIsDoneAndTogglesBack`. */
    @Test
    fun manualToggle() = runBlocking {
        val cannoli = stardrop("old-master-cannoli", StardropGate.NONE)
        val progress = StardropProgress(store, farmA)
        progress.toggle(cannoli.id)
        val ticked = progress.statuses(listOf(cannoli), 0, 0, false).first().getValue(cannoli.id)
        assertTrue(ticked.handTicked)
        assertTrue(ticked.done)
        assertFalse(ticked.computed)
        assertTrue(store.slots(farmA, PerfectionTrackers.STARDROP, "old-master-cannoli").completed)
        progress.toggle(cannoli.id)
        assertFalse(progress.statuses(listOf(cannoli), 0, 0, false).first().getValue(cannoli.id).done)
        assertEquals(emptySet<String>(), progress.handTickedIds().first())
    }

    // MARK: shipped and per-farm flags

    /** iOS `testStardropAndShippedFlagsArePerFarm`; plus per player, and only table rows count. */
    @Test
    fun flagsArePerFarm() = runBlocking {
        StardropProgress(store, farmA).toggle("mines-floor-100")
        ShippedProgress(store, farmA).toggle("parsnip")
        assertEquals(1, StardropProgress(store, farmA).doneCount(stardrops, 0, 95, false).first())
        assertEquals(1, ShippedProgress(store, farmA).shippedCount(shipping).first())
        assertEquals(154, shipping.size)

        assertEquals(0, StardropProgress(store, farmB).doneCount(stardrops, 0, 95, false).first())
        assertEquals(0, ShippedProgress(store, farmB).shippedCount(shipping).first())
        assertEquals("a farmhand sees their own flags", 0, ShippedProgress(store, farmA, "p2").shippedCount(shipping).first())

        assertTrue(StardropProgress(store, farmA).handTickedIds().first().contains("mines-floor-100"))
        assertTrue(ShippedProgress(store, farmA).isShipped("parsnip").first())
        ShippedProgress(store, farmA).toggle("not-a-row")
        assertEquals("shipped ∩ table rows", 1, ShippedProgress(store, farmA).shippedCount(shipping).first())
    }

    // MARK: Great Friends

    /**
     * iOS `testGreatFriendsCountsAVillagerOnlyAtTheTablesHearts` and `testGreatFriendsReadsTheCurrentFarmsHearts`
     * (`PerfectionFeature.swift:163-169`): stored hearts ≥ the table's hearts; nothing stored = 0.
     */
    @Test
    fun greatFriendsThreshold() = runBlocking {
        val rows = listOf(PerfectionFriendshipRow("Abigail", 8), PerfectionFriendshipRow("Krobus", 10))
        val friendship = FriendshipProgress(store, farmA) { ProgressScope.HOST }
        assertEquals("nothing stored counts as 0", 0, greatFriendsCount(store, farmA, rows).first())
        friendship.setHearts(7, "Abigail")
        assertEquals("one heart short must not count", 0, greatFriendsCount(store, farmA, rows).first())
        friendship.setHearts(8, "Abigail")
        assertEquals(1, greatFriendsCount(store, farmA, rows).first())
        store.setValue(farmA, TrackerDomains.FRIENDSHIP_HEARTS, "Krobus", 10)
        assertEquals(2, greatFriendsCount(store, farmA, rows).first())
        assertEquals("farm A's hearts counted on farm B", 0, greatFriendsCount(store, farmB, rows).first())
        assertEquals("an empty table counts nothing", 0, greatFriendsCount(store, farmA, emptyList()).first())
    }

    // MARK: Obelisks, Gold Clock (the `building` flags, ASV-473)

    /**
     * iOS `testObelisksAndTheGoldClockReadTheBuildingFlags`, both cases of that name. `PerfectionWiringTests.swift:106`:
     * over the bundled Buildings table and the farm's stored `building` flags, `earthObelisk` and `goldClock` ticked
     * read Obelisks 1 / 4 and Golden Clock 1 / 1. `PerfectionCalculatorTests.swift:198`: an id the table lacks is left
     * out of both numbers (1 / 3), nothing built reads 0 / 1, and the four obelisk ids.
     */
    @Test
    fun obelisksAndTheGoldClockReadTheBuildingFlags() = runBlocking {
        withTimeout(TIMEOUT) {
            val tableIds = BuildingsTables.of(GuideDataTestFiles.guideData()).buildings.map { it.id }.toSet()
            val clock = listOf(PerfectionBuildings.GOLD_CLOCK_ID)
            suspend fun isBuilt(farmId: Long) =
                PerfectionBuildings.isBuilt(tableIds, PerfectionBuildings.tickedIds(store, farmId).first())
            assertEquals(0 to 4, PerfectionBuildings.count(PerfectionBuildings.OBELISK_IDS, isBuilt(farmA)))
            assertEquals(0 to 1, PerfectionBuildings.count(clock, isBuilt(farmA)))

            store.setCompleted(farmA, BuildingsDomains.BUILDING, "earthObelisk", true)
            store.setCompleted(farmA, BuildingsDomains.BUILDING, "goldClock", true)
            assertEquals(1 to 4, PerfectionBuildings.count(PerfectionBuildings.OBELISK_IDS, isBuilt(farmA)))
            assertEquals(1 to 1, PerfectionBuildings.count(clock, isBuilt(farmA)))
            assertEquals("farm A's buildings counted on farm B", 0 to 4, PerfectionBuildings.count(PerfectionBuildings.OBELISK_IDS, isBuilt(farmB)))

            // `PerfectionCalculatorTests`: an id missing from the table is left out of both numbers.
            val built = setOf("earthObelisk", "goldClock")
            val withoutIsland = PerfectionBuildings.isBuilt(tableIds - "islandObelisk", built)
            assertNull(withoutIsland("islandObelisk"))
            assertEquals(1 to 3, PerfectionBuildings.count(PerfectionBuildings.OBELISK_IDS, withoutIsland))
            assertEquals(1 to 1, PerfectionBuildings.count(clock, withoutIsland))
            assertEquals(0 to 1, PerfectionBuildings.count(clock, PerfectionBuildings.isBuilt(tableIds, emptySet())))
            assertEquals("a ticked id the table lacks is not counted", 0 to 0, PerfectionBuildings.count(clock, PerfectionBuildings.isBuilt(emptySet(), built)))
            assertEquals(listOf("earthObelisk", "waterObelisk", "desertObelisk", "islandObelisk"), PerfectionBuildings.OBELISK_IDS)
            assertEquals("goldClock", PerfectionBuildings.GOLD_CLOCK_ID)
            assertTrue("the bundled table holds every id", tableIds.containsAll(PerfectionBuildings.OBELISK_IDS + clock))
        }
    }

    /**
     * Sprint 6b README decision 9 (iOS `PerfectionCounts.swift:49-52`): Perfection reads the row's own `building` flag,
     * never Buildings' tier rule. Big Coop ticked shows Coop built on the Buildings list ([BuildingsSnapshot.isBuilt]),
     * and still reads not built here. The rows are named by id (ASV-536, BACKLOG 14.3.5): `bigCoop` upgrades from `coop`
     * in the bundled `Buildings.json`.
     */
    @Test
    fun theBuildingFlagIsRawWithNoTierLogic() = runBlocking {
        withTimeout(TIMEOUT) {
            val buildings = BuildingsTables.of(GuideDataTestFiles.guideData()).buildings
            val bigCoop = "bigCoop"
            val coop = "coop"
            assertEquals("the table holds the pair", coop, buildings.single { it.id == bigCoop }.upgradesFromId)
            assertTrue("the table holds the lower tier", buildings.any { it.id == coop })
            store.setCompleted(farmA, BuildingsDomains.BUILDING, bigCoop, true)
            val ticked = PerfectionBuildings.tickedIds(store, farmA).first()
            assertEquals(setOf(bigCoop), ticked)
            val snapshot = BuildingsSnapshot(buildings, ticked, emptyMap(), emptySet(), emptySet())
            assertTrue("Buildings' tier rule shows the lower tier built", snapshot.isBuilt(coop))
            val isBuilt = PerfectionBuildings.isBuilt(buildings.map { it.id }.toSet(), ticked)
            assertEquals(false, isBuilt(coop))
            assertEquals(true, isBuilt(bigCoop))
            assertEquals(1 to 2, PerfectionBuildings.count(listOf(coop, bigCoop), isBuilt))
        }
    }

    /**
     * ASV-536 (BACKLOG 14.3.5): a stored `building` row that is not completed is not built. `goldClock`'s row exists
     * (its int slot set, its completion flag false) and reads Golden Clock 0 / 1; the obelisks read as before (one
     * built, 1 / 4). Only the completion flag counts ([PerfectionBuildings.tickedIds]), never the row's presence.
     */
    @Test
    fun aBuildingRowNotCompleted_isNotBuilt() = runBlocking {
        withTimeout(TIMEOUT) {
            val tableIds = BuildingsTables.of(GuideDataTestFiles.guideData()).buildings.map { it.id }.toSet()
            val clock = listOf(PerfectionBuildings.GOLD_CLOCK_ID)
            suspend fun isBuilt() = PerfectionBuildings.isBuilt(tableIds, PerfectionBuildings.tickedIds(store, farmA).first())
            store.setCompleted(farmA, BuildingsDomains.BUILDING, "earthObelisk", true)
            val obelisksBefore = PerfectionBuildings.count(PerfectionBuildings.OBELISK_IDS, isBuilt())
            assertEquals(1 to 4, obelisksBefore)

            store.setValue(farmA, BuildingsDomains.BUILDING, PerfectionBuildings.GOLD_CLOCK_ID, 1)
            val row = trackerDao.allRows(farmA)
                .single { it.domain == BuildingsDomains.BUILDING && it.entityId == PerfectionBuildings.GOLD_CLOCK_ID }
            assertFalse("the row exists, not completed", row.completed)

            assertEquals(0 to 1, PerfectionBuildings.count(clock, isBuilt()))
            assertEquals(obelisksBefore, PerfectionBuildings.count(PerfectionBuildings.OBELISK_IDS, isBuilt()))
        }
    }

    /** `building` is a shared domain (A20): a write made as a farmhand lands on, and is read from, the host's rows. */
    @Test
    fun theBuildingFlagsAreTheHostsRowsForEveryPlayer() = runBlocking {
        withTimeout(TIMEOUT) {
            assertEquals(ProgressScope.SHARED, ProgressScope.of(BuildingsDomains.BUILDING))
            store.setCompleted(farmA, BuildingsDomains.BUILDING, "waterObelisk", true, playerId = "farmhand-1")
            assertEquals(setOf("waterObelisk"), PerfectionBuildings.tickedIds(store, farmA).first())
            assertEquals(
                listOf(ProgressScope.HOST),
                trackerDao.allRows(farmA).filter { it.domain == BuildingsDomains.BUILDING }.map { it.playerId },
            )
        }
    }

    // MARK: doable now: iOS NextBestStepTests, one test per row class (R28)

    private fun doable(context: FarmContext, spouse: String? = null, donations: Int = 0) =
        PerfectionDoableNow(context, spouse, donations, festivals)

    private fun date(season: Season, day: Int, year: Int = 1, island: Boolean = false) =
        FarmContext(day = day, season = season, year = year, gingerIslandUnlocked = island)

    /** iOS `testGateNoneIsAlwaysDoable`. */
    @Test
    fun gateNoneIsAlwaysDoable() {
        assertTrue(doable(date(Season.SPRING, 1)).isDoable(stardrop("x", StardropGate.NONE)))
    }

    /** iOS `testTheFairStardropIsDoableFromTheFairsDate`: from the festival row's date (Fall 16) in year 1 on. */
    @Test
    fun fairStardropIsDoableFromTheFairsDate() {
        val fair = stardrop("stardew-valley-fair", StardropGate.FAIR_FALL_16, festivalId = "stardew-valley-fair")
        assertFalse(doable(date(Season.SUMMER, 28)).isDoable(fair))
        assertFalse(doable(date(Season.FALL, 15)).isDoable(fair))
        assertTrue(doable(date(Season.FALL, 16)).isDoable(fair))
        assertTrue(doable(date(Season.SPRING, 1, year = 2)).isDoable(fair))
        val movedFair: List<FestivalRow> = festivals.map { if (it.id == "stardew-valley-fair") it.copy(days = listOf(20)) else it }
        val moved = PerfectionDoableNow(date(Season.FALL, 16), null, 0, movedFair)
        assertFalse("the date must come from the festival row", moved.isDoable(fair))
        val missing = PerfectionDoableNow(date(Season.WINTER, 1), null, 0, emptyList())
        assertFalse(missing.isDoable(fair))
    }

    /** iOS `testTheSpouseStardropNeedsASpouseOrRoommate`. */
    @Test
    fun spouseStardropNeedsASpouseOrRoommate() = runBlocking {
        val spouse = stardrop("spouse-or-roommate", StardropGate.SPOUSE_OR_ROOMMATE)
        val friendship = FriendshipProgress(store, farmA) { ProgressScope.HOST }
        assertFalse(doable(date(Season.SPRING, 1), spouse = friendship.spouseId().first()).isDoable(spouse))
        friendship.setSpouse("Krobus")
        assertTrue(doable(date(Season.SPRING, 1), spouse = friendship.spouseId().first()).isDoable(spouse))
    }

    /** iOS `testKrobusNeedsTheRowsMuseumDonations`: 61 proves the row's number is read, not hard-coded. */
    @Test
    fun krobusNeedsTheRowsMuseumDonations() {
        val krobus = stardrop("krobus", StardropGate.MUSEUM_DONATIONS_60, museumDonations = 61)
        assertFalse(doable(date(Season.SPRING, 1), donations = 60).isDoable(krobus))
        assertTrue(doable(date(Season.SPRING, 1), donations = 61).isDoable(krobus))
    }

    /** iOS `testTheMasterAnglerStardropNeedsGingerIsland`. */
    @Test
    fun masterAnglerStardropNeedsGingerIsland() {
        val angler = stardrop("master-angler", StardropGate.GINGER_ISLAND)
        assertFalse(doable(date(Season.SPRING, 1)).isDoable(angler))
        assertTrue(doable(date(Season.SPRING, 1, island = true)).isDoable(angler))
        assertFalse(doable(date(Season.SPRING, 1)).walnutsDoable)
        assertTrue(doable(date(Season.SPRING, 1, island = true)).walnutsDoable)
    }

    /** iOS `testIslandOnlyShippingNeedsGingerIsland`. */
    @Test
    fun islandOnlyShippingNeedsGingerIsland() {
        val pineapple = shipping.single { it.id == "pineapple" }
        assertTrue(pineapple.islandOnly)
        assertFalse(doable(date(Season.SUMMER, 1)).isDoable(pineapple))
        assertTrue(doable(date(Season.SUMMER, 1, island = true)).isDoable(pineapple))
    }

    /** iOS `testSeasonalShippingFollowsTheFarmsSeason`. */
    @Test
    fun seasonalShippingFollowsTheFarmsSeason() {
        val amaranth = shipping.single { it.id == "amaranth" }
        val anySeason = shipping.first { it.seasons.isEmpty() && !it.islandOnly }
        assertFalse(doable(date(Season.SPRING, 1)).isDoable(amaranth))
        assertTrue(doable(date(Season.FALL, 1)).isDoable(amaranth))
        assertTrue(doable(date(Season.WINTER, 1)).isDoable(anySeason))
    }

    private fun stardrop(
        id: String,
        gate: StardropGate,
        museumDonations: Int? = null,
        achievementId: String? = null,
        festivalId: String? = null,
    ) = StardropRow(
        id = id, name = id, inGameOrder = 1, source = "", gate = gate, festivalId = festivalId,
        achievementId = achievementId, museumDonations = museumDonations,
    )

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
