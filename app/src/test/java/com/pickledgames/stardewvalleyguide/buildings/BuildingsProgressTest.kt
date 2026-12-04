package com.pickledgames.stardewvalleyguide.buildings

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.asCoroutineDispatcher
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * [BuildingsProgress] over a Room in-memory [FarmStore] (ASV-469): a port of iOS `BuildingsProgressTests`
 * (`BuildingsFeatureTests/BuildingsProgressTests.swift` at `034ccf35`) at the progress layer (the list and page models
 * are ASV-470's), case by case; plus the row-id parser, the co-op player of a write and the tool-level lock.
 *
 * iOS's ad hook counts check-offs; Android has none, so "a check-off" is asserted as the slot written: a completion
 * flag for a building or renovation box, an int for a tool level, text for a plan target.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BuildingsProgressTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("buildings-progress-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), trackerDao, preferences, room.io)
    private val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
    private val tables = runBlocking { BuildingsTables.of(GuideDataTestFiles.guideData()) }

    private fun progress(
        farmId: Long = farmA,
        playerId: String = ProgressScope.HOST,
        writePlayer: suspend () -> String = { ProgressScope.HOST },
    ) = BuildingsProgress(store, farmId, tables.buildings, tables.toolUpgrades, playerId, writePlayer)

    private fun tool(id: String) = tables.toolUpgrades.single { it.id == id }

    @Test
    fun theDomainsAndThePlanValueArePinned() {
        assertEquals("building", BuildingsDomains.BUILDING)
        assertEquals("toolUpgrade", BuildingsDomains.TOOL_UPGRADE)
        assertEquals("renovation", BuildingsDomains.RENOVATION)
        assertEquals("buildingPlan", BuildingsDomains.BUILDING_PLAN)
        assertEquals("on", BuildingsProgress.PLANNED_VALUE)
        assertEquals(ProgressScope.SHARED, ProgressScope.of(BuildingsDomains.BUILDING))
        assertEquals(ProgressScope.SHARED, ProgressScope.of(BuildingsDomains.BUILDING_PLAN))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(BuildingsDomains.TOOL_UPGRADE))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(BuildingsDomains.RENOVATION))
        BuildingsDomains.all.forEach { assertTrue(it, ProgressScope.isClassified(it)) }
        assertEquals("toolUpgrade:pickaxe.gold", GOLD_PICKAXE.rowId)
        assertEquals(GOLD_PICKAXE, UpgradeRef.parse("toolUpgrade:pickaxe.gold"))
        assertEquals(COOP, UpgradeRef.parse("building:coop"))
        assertNull(UpgradeRef.parse("quest:coop"))
        assertNull(UpgradeRef.parse("building:"))
    }

    @Test
    fun aRowIdRoundTrips() {
        for (ref in listOf(COOP, GOLD_PICKAXE, ADD_ATTIC)) assertEquals(ref, UpgradeRef.parse(ref.rowId))
        assertEquals("building:coop", COOP.rowId)
        assertEquals("renovation:addAttic", ADD_ATTIC.rowId)
        assertEquals(listOf("building", "toolUpgrade", "renovation"), UpgradeKind.entries.map { it.raw })
        assertNull(UpgradeRef.parse("toolupgrade:pickaxe.gold"))
        assertNull(UpgradeRef.parse("renovation:"))
        assertNull(UpgradeRef.parse("coop"))
        assertNull(UpgradeRef.parse(""))
        assertNull(UpgradeRef.parse(":coop"))
        assertEquals(UpgradeRef(UpgradeKind.RENOVATION, "a:b"), UpgradeRef.parse("renovation:a:b"))
    }

    /** AC: marking Pickaxe gold also reports copper and steel done; un-marking gold leaves copper and steel done. */
    @Test
    fun markingGoldReportsCopperAndSteelDoneAndUnmarkingGoldKeepsThem() = runBlocking {
        val progress = progress()
        assertEquals(3, progress.toggleTool(tool("pickaxe.gold")))
        assertEquals("the tool's value is the highest level done", 3, store.slots(farmA, "toolUpgrade", "pickaxe").intValue)
        var snapshot = progress.snapshot().first()
        assertTrue(snapshot.isDone(tool("pickaxe.copper")))
        assertTrue(snapshot.isDone(tool("pickaxe.steel")))
        assertTrue(snapshot.isDone(tool("pickaxe.gold")))
        assertFalse(snapshot.isDone(tool("pickaxe.iridium")))

        assertEquals(2, progress.toggleTool(tool("pickaxe.gold")))
        assertEquals("un-marking gold sets steel", 2, store.slots(farmA, "toolUpgrade", "pickaxe").intValue)
        snapshot = progress.snapshot().first()
        assertTrue("un-marking gold dropped copper", snapshot.isDone(tool("pickaxe.copper")))
        assertTrue("un-marking gold dropped steel", snapshot.isDone(tool("pickaxe.steel")))
        assertFalse(snapshot.isDone(tool("pickaxe.gold")))

        progress.toggleTool(tool("pickaxe.steel"))
        progress.toggleTool(tool("pickaxe.copper"))
        assertNull("un-marking copper leaves the basic tool: no value", store.slots(farmA, "toolUpgrade", "pickaxe").intValue)
        assertEquals(0, progress.toolLevel("pickaxe").first())
        assertEquals("a tool level is a value, an edit", emptyList<Any>(), trackerDao.allRows(farmA))
        assertEquals(tool("pickaxe.copper"), progress.lowerLevel(tool("pickaxe.steel")))
        assertNull(progress.lowerLevel(tool("pickaxe.copper")))
    }

    /** A lower tier shows built when a later tier is ticked: computed, never written. */
    @Test
    fun aLaterTierShowsTheLowerTiersBuiltWithoutWritingThem() = runBlocking {
        val progress = progress()
        assertEquals(listOf("bigCoop", "deluxeCoop"), BuildingsProgress.laterTiers(tables.buildings, "coop"))
        progress.toggleBuilding("deluxeCoop")
        assertEquals("the lower tiers were written", setOf("deluxeCoop"), store.completedIds(farmA, "building").first())
        val snapshot = progress.snapshot().first()
        for (id in listOf("coop", "bigCoop")) {
            assertTrue(id, snapshot.isBuilt(id))
            assertFalse(id, snapshot.isTicked(id))
            assertTrue(id, snapshot.isBuiltByLaterTier(id))
            assertEquals(id, "deluxeCoop", snapshot.tickedLaterTier(id))
        }
        assertFalse(snapshot.isBuiltByLaterTier("deluxeCoop"))
        assertNull(snapshot.tickedLaterTier("deluxeCoop"))
        assertEquals(setOf("coop", "bigCoop", "deluxeCoop"), progress.builtIds().first())
        assertTrue(progress.isBuilt("coop").first())

        progress.toggleBuilding("deluxeCoop")
        assertFalse("un-ticking the later tier left the computed one", progress.isBuilt("coop").first())
        assertNull(progress.tickedLaterTier("coop").first())
        assertEquals(emptyList<Any>(), trackerDao.allRows(farmA))
    }

    /** AC: completion ticked on farm A is not shown on farm B; A is intact after. */
    @Test
    fun farmAIsNotShownOnFarmB() = runBlocking {
        val a = progress(farmA)
        a.toggleBuilding("coop")
        a.toggleRenovation("addAttic")
        a.toggleTool(tool("pickaxe.steel"))
        a.setPlanned(BIG_COOP, true)

        val b = progress(farmB).snapshot().first()
        assertFalse("farm A's Coop shows on farm B", b.isBuilt("coop"))
        assertFalse(b.isRenovated("addAttic"))
        assertFalse(b.isDone(tool("pickaxe.copper")))
        assertFalse("farm A's plan shows on farm B", b.isPlanned(BIG_COOP))
        assertEquals(emptyList<Any>(), trackerDao.allRows(farmB))

        val after = a.snapshot().first()
        assertTrue("farm A lost its Coop", after.isBuilt("coop"))
        assertTrue(after.isRenovated("addAttic"))
        assertTrue(after.isDone(tool("pickaxe.steel")))
        assertTrue(after.isPlanned(BIG_COOP))
    }

    /** A building's and a renovation's own box is a check-off (a completion flag); a tool level and the plan are edits. */
    @Test
    fun onlyABuildingOrRenovationBoxIsACheckOff() = runBlocking {
        val progress = progress()
        progress.toggleBuilding("coop")
        assertTrue(store.slots(farmA, "building", "coop").completed)
        progress.toggleBuilding("coop")
        assertFalse(store.slots(farmA, "building", "coop").completed)
        progress.toggleRenovation("addAttic")
        assertTrue(progress.isRenovated("addAttic").first())

        progress.setPlanned(BIG_COOP, true)
        assertEquals("on", store.slots(farmA, "buildingPlan", "building:bigCoop").textValue)
        assertTrue(progress.isPlanned(BIG_COOP).first())
        progress.setPlanned(BIG_COOP, false)
        assertNull(store.slots(farmA, "buildingPlan", "building:bigCoop").textValue)
        assertTrue(progress.togglePlanned(BIG_COOP))
        assertEquals("on", store.slots(farmA, "buildingPlan", "building:bigCoop").textValue)
        assertFalse(progress.togglePlanned(BIG_COOP))
        assertNull(store.slots(farmA, "buildingPlan", "building:bigCoop").textValue)
        progress.setPlanned(UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.iridium"), true)
        progress.toggleTool(tool("pickaxe.iridium"))
        progress.toggleTool(tool("axe.copper"))

        val rows = trackerDao.allRows(farmA).associateBy { "${it.domain}/${it.entityId}" }
        assertEquals(setOf("renovation/addAttic", "buildingPlan/toolUpgrade:pickaxe.iridium", "toolUpgrade/pickaxe", "toolUpgrade/axe"), rows.keys)
        assertEquals("only a box is a completion flag", listOf("renovation/addAttic"), rows.filterValues { it.completed }.keys.toList())
        assertEquals(4, rows.getValue("toolUpgrade/pickaxe").intValue)
        assertEquals(1, rows.getValue("toolUpgrade/axe").intValue)
        assertEquals("on", rows.getValue("buildingPlan/toolUpgrade:pickaxe.iridium").textValue)
    }

    /**
     * Co-op: `toolUpgrade` and `renovation` are the player's, `building` and `buildingPlan` the farm's; a write lands on
     * the player [BuildingsProgress]'s `writePlayer` names when it runs, not the one it was built for.
     */
    @Test
    fun aWriteLandsOnThePlayerViewedWhenItRuns() = runBlocking {
        var viewed = ProgressScope.HOST
        val page = progress(playerId = ProgressScope.HOST, writePlayer = { viewed })
        viewed = FARMHAND
        page.toggleTool(tool("pickaxe.copper"))
        page.toggleRenovation("addAttic")
        page.toggleBuilding("coop")
        page.setPlanned(BIG_COOP, true)

        val rows = trackerDao.allRows(farmA).associate { "${it.domain}/${it.entityId}" to it.playerId }
        assertEquals(FARMHAND, rows["toolUpgrade/pickaxe"])
        assertEquals(FARMHAND, rows["renovation/addAttic"])
        assertEquals(ProgressScope.HOST, rows["building/coop"])
        assertEquals(ProgressScope.HOST, rows["buildingPlan/building:bigCoop"])

        val host = page.snapshot().first()
        assertEquals(0, host.toolLevel("pickaxe"))
        assertFalse(host.isRenovated("addAttic"))
        assertTrue("the farm's building is every player's", host.isBuilt("coop"))
        val farmhand = page.snapshot(FARMHAND).first()
        assertEquals(1, farmhand.toolLevel("pickaxe"))
        assertTrue(farmhand.isRenovated("addAttic"))
        assertTrue(farmhand.isBuilt("coop"))
        assertTrue(farmhand.isPlanned(BIG_COOP))
    }

    /**
     * [BuildingsProgress.toggleTool] decides from the write player's level, not the reader's: the host at gold (3), the
     * farmhand at the basic tool; a page reading the host's rows toggles gold for the farmhand and stores 3 for the
     * farmhand (un-marking from the host's 3 would store 2), leaving the host at 3.
     */
    @Test
    fun toggleToolReadsTheWritePlayersLevel() = runBlocking {
        store.setValue(farmA, BuildingsDomains.TOOL_UPGRADE, "pickaxe", 3, ProgressScope.HOST)
        val page = progress(playerId = ProgressScope.HOST, writePlayer = { FARMHAND })
        assertEquals(3, page.toggleTool(tool("pickaxe.gold")))
        assertEquals(3, store.slots(farmA, BuildingsDomains.TOOL_UPGRADE, "pickaxe", FARMHAND).intValue)
        assertEquals(3, store.slots(farmA, BuildingsDomains.TOOL_UPGRADE, "pickaxe", ProgressScope.HOST).intValue)
        assertEquals(
            setOf(ProgressScope.HOST to 3, FARMHAND to 3),
            trackerDao.allRows(farmA).map { it.playerId to it.intValue }.toSet(),
        )
    }

    /**
     * Two `toggleTool(pickaxe.gold)` on two real threads, from the basic tool: the first marks gold (3) and the second,
     * reading inside the lock after the first's write, un-marks it (gold − 1 = 2, iOS `toggleTool`). A query callback
     * holds the first level read of each call until both have read (as `HeartEventsModelRoomTest`
     * `twoTogglesOnTwoThreadsEndWhereTheyBegan`): without [BuildingsProgress.lockFor], or with the level read before
     * it, both read 0 and both write 3. Under the lock the second call cannot read until the first has written, so the
     * held read is let go at the gate's timeout.
     *
     * Its own database and a two-thread `io` (never `RoomTestDb.io`, one thread, which would queue the second write).
     */
    @Test
    fun twoConcurrentToolTogglesActOnEachOthersWrite() {
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                if (sql.startsWith(ROW_READ) && BuildingsDomains.TOOL_UPGRADE in args && reads.count > 0) {
                    reads.countDown()
                    reads.await(GATE_MILLIS, TimeUnit.MILLISECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        val io = Executors.newFixedThreadPool(2)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val racingStore = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, io.asCoroutineDispatcher())
            // Two pages (two tabs), each its own instance: the lock is the process's, not the instance's.
            val pages = List(2) { BuildingsProgress(racingStore, farm, tables.buildings, tables.toolUpgrades, ProgressScope.HOST) { ProgressScope.HOST } }
            val start = CountDownLatch(1)
            val calls = pages.map { page ->
                pool.submit<Int> {
                    start.await()
                    runBlocking { withTimeout(RACE_TIMEOUT) { page.toggleTool(tool("pickaxe.gold")) } }
                }
            }
            start.countDown()
            val results = calls.map { it.get(30, TimeUnit.SECONDS) }

            assertEquals("each toggle acts on the other's write", setOf(3, 2), results.toSet())
            assertEquals(2, racing.getTrackerProgressDao().allRows(farm).single().intValue)
        } finally {
            pool.shutdownNow()
            io.shutdownNow()
            racing.close()
        }
    }

    private companion object {
        val COOP = UpgradeRef(UpgradeKind.BUILDING, "coop")
        val BIG_COOP = UpgradeRef(UpgradeKind.BUILDING, "bigCoop")
        val GOLD_PICKAXE = UpgradeRef(UpgradeKind.TOOL_UPGRADE, "pickaxe.gold")
        val ADD_ATTIC = UpgradeRef(UpgradeKind.RENOVATION, "addAttic")
        const val FARMHAND = "player-F1"

        /** `TrackerProgressDao.find`: `FarmStore.slots`' read, and the row read inside `writeSlots`. */
        const val ROW_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ?"
        const val GATE_MILLIS = 1_000L
        const val RACE_TIMEOUT = 20_000L
    }
}
