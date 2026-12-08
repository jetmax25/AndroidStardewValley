package com.pickledgames.stardewvalleyguide.buildings

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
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
 * ASV-470: [UpgradePageModel] over a Room [FarmStore] and [BuildingsFixtures]. Ports iOS
 * `BuildingsListViewModelTests.testTheDetailStatesItsFacts` (`BuildingsFeatureTests/BuildingsListViewModelTests.swift`
 * at `034ccf35`), plus the plan flip's lock (two threads) and the co-op player of a tool tick.
 *
 * `BuildingsProgress.lockFor` and `CoopPlayers.lockFor` are process-wide and held across Room hops, so `@After` waits
 * (bounded) for every lock a test took before the database closes; every `runBlocking` is under [withTimeout].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class UpgradePageModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val bed = BuildingsTestBed(room, "upgrade-page-test")
    private val coopPreferences = context.getSharedPreferences("upgrade-page-test-coop", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** Every (farm, stored player) lock a test may take, waited for in [waitForLocks]. */
    private val locksTaken = mutableListOf<Pair<Long, String>>()

    @After
    fun waitForLocks() {
        // Counted, not timed: Robolectric's clock stands still, so a System.nanoTime deadline would never pass.
        var polls = 0
        fun anyHeld() = locksTaken.any { (farm, player) -> BuildingsProgress.lockFor(farm, player).isLocked } ||
            CoopPlayers.lockFor(bed.farm).isLocked
        while (anyHeld() && polls++ < LOCK_POLLS) Thread.sleep(10)
        assertFalse("a Buildings or roster lock never freed", anyHeld())
    }

    /** The page's facts, by kind. */
    @Test
    fun theDetailStatesItsFacts() {
        val coop = bed.page(BuildingsFixtures.BIG_COOP)!!
        assertEquals("Big Coop", coop.title)
        assertEquals("Built", coop.doneTitle)
        assertEquals("Big Coop summary.\nCost: 10,000g\nBuilt by Robin in 2 days\nFootprint: 6 × 3 tiles\nNeeds: Coop",
            coop.state.awaitState { it.isLoaded && it.farmId != null }.facts)
        assertEquals(listOf("Wood × 400", "Stone × 150"), coop.materials.map { it.title })
        val tool = bed.page(BuildingsFixtures.STEEL_PICKAXE)!!
        assertEquals("Upgraded", tool.doneTitle)
        assertEquals("Cost: 5,000g\nClint keeps the tool for 2 days\nNeeds: Copper Pickaxe",
            tool.state.awaitState { it.isLoaded && it.farmId != null }.facts)
        assertEquals(listOf("Iron Bar × 5"), tool.materials.map { it.title })
        val attic = bed.page(BuildingsFixtures.ADD_ATTIC)!!
        assertEquals("Done", attic.doneTitle)
        assertEquals("An attic.\nCost: 100,000g\nNeeds: Kids Room", attic.state.awaitState { it.isLoaded && it.farmId != null }.facts)
        assertEquals(emptyList<UpgradeMaterialRow>(), attic.materials)
        val obelisk = bed.page(UpgradeRef(UpgradeKind.BUILDING, "islandObelisk"))!!
        val obeliskFacts = obelisk.state.awaitState { it.isLoaded && it.farmId != null }.facts
        assertTrue(obeliskFacts, obeliskFacts.contains("Built by the Wizard overnight\n"))
        assertTrue(obeliskFacts, obeliskFacts.endsWith("Needs: Ginger Island"))
        assertNull(bed.page(UpgradeRef(UpgradeKind.BUILDING, "nope")))
        attic.open(coop.materials.first())
        assertEquals(listOf(BuildingsFixtures.WOOD), bed.opened)

        // A lower tier under a ticked later one: no done row, and the fact names the later tier.
        locksTaken += bed.farm to ProgressScope.HOST
        bed.timed { bed.page(BuildingsFixtures.DELUXE_COOP)!!.toggleDone() }
        val under = coop.state.awaitState { it.isDone }
        assertFalse("a lower tier shown built draws its done row", under.canToggleDone)
        assertTrue(under.facts, under.facts.endsWith("Needs: Coop\nBuilt: upgraded to Deluxe Coop"))
        bed.timed { coop.toggleDone() }
        assertEquals("the hidden done row wrote", setOf("deluxeCoop"),
            room.db.getTrackerProgressDao().allRows(bed.farm).filter { it.completed }.map { it.entityId }.toSet())
    }

    /**
     * Two "In upgrade plan" flips on **two real threads**, from two pages (two tabs), from un-planned: the first plans
     * Big Coop and the second, deciding from the plan read inside [BuildingsProgress.togglePlanned]'s lock after the
     * first's write, un-plans it, so the farm ends where it started. A query callback holds the first plan-row read of
     * each flip until both have read (as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`): without
     * the lock, or with the page deciding from a plan it read itself before the write, both read "not planned" and
     * both plan it. Under the lock the second flip cannot read until the first has written, so the held read is let go
     * at the gate's timeout.
     *
     * Its own database and a two-thread `io` (never `RoomTestDb.io`, one thread, which would queue the second write).
     */
    @Test
    fun twoConcurrentPlanFlipsEndWhereTheyStarted() {
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                if (sql.startsWith(ROW_READ) && BuildingsDomains.BUILDING_PLAN in args && reads.count > 0) {
                    reads.countDown()
                    reads.await(GATE_MILLIS, TimeUnit.MILLISECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        val io = Executors.newFixedThreadPool(2)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            locksTaken += farm to ProgressScope.HOST
            val racingStore = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), bed.preferences, io.asCoroutineDispatcher())
            val reads2 = BuildingsReads(BuildingsFixtures.catalog, racingStore, ChecklistPlayer.HOST)
            val pages = List(2) { UpgradePageModel.of(BuildingsFixtures.BIG_COOP, reads2, scope)!! }
            val start = CountDownLatch(1)
            val flips = pages.map { page ->
                pool.submit<Boolean?> {
                    start.await()
                    runBlocking { withTimeout(RACE_TIMEOUT) { page.togglePlanned() } }
                }
            }
            start.countDown()
            val results = flips.map { it.get(30, TimeUnit.SECONDS) }

            assertEquals("each flip acts on the other's write", setOf(true, false), results.toSet())
            assertNull("two flips left Big Coop planned",
                runBlocking { withTimeout(RACE_TIMEOUT) { racingStore.slots(farm, BuildingsDomains.BUILDING_PLAN, BuildingsFixtures.BIG_COOP.rowId) } }.textValue)
        } finally {
            // A15: the models' collectors stop before their database closes.
            runBlocking { withTimeout(RACE_TIMEOUT) { scope.coroutineContext.job.cancelAndJoin() } }
            pool.shutdownNow()
            io.shutdownNow()
            racing.close()
        }
    }

    /**
     * Co-op (sprint-6a README decision 9): the page is built and read with the host viewed, then Sam is viewed, then a
     * tool level is ticked. The write lands on Sam's `toolUpgrade` row: [BuildingsReads.progress] passes
     * `writePlayer = { player.forWrite(farmId) }`, which asks `CoopPlayers.viewedPlayerId` when the write runs. With
     * `writePlayer = { playerId }` (the player the progress reads) it lands on the host and this fails.
     */
    @Test
    fun aToolTickWritesForThePlayerViewedAtTheTap() {
        val coop = CoopPlayers(bed.store, ActivePlayerPreference(coopPreferences), room.scope())
        bed.timed { coop.addPlayer(bed.farm, PlayerRecord(id = SAM, name = "Sam")) }
        locksTaken += bed.farm to ProgressScope.HOST
        locksTaken += bed.farm to SAM
        val page = bed.page(BuildingsFixtures.COPPER_PICKAXE, ChecklistPlayer(coop))!!
        assertEquals("built for the host", ProgressScope.HOST,
            page.state.awaitState { it.isLoaded && it.farmId == bed.farm }.playerId)

        assertTrue(bed.timed { coop.setViewedPlayer(bed.farm, SAM) })
        bed.timed { page.toggleDone() }

        assertEquals("the tick did not land on the player viewed at the tap", listOf(SAM to 1),
            room.db.getTrackerProgressDao().allRows(bed.farm)
                .filter { it.domain == BuildingsDomains.TOOL_UPGRADE }.map { it.playerId to it.intValue })
        val sam = page.state.awaitState { it.playerId == SAM && it.isDone }
        assertTrue(sam.isDone)
    }

    private companion object {
        const val SAM = "player-SAM"

        /** `TrackerProgressDao.find`: `FarmStore.slots`' read, and the row read inside `writeSlots`. */
        const val ROW_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ?"
        const val GATE_MILLIS = 1_000L
        const val RACE_TIMEOUT = 20_000L
        const val LOCK_POLLS = 500
    }
}
