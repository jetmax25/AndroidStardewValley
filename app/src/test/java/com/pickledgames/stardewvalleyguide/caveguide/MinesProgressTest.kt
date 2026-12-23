package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.MonsterReach
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ASV-562: [CaveGuideDomains] and [MinesProgress] over a Room [FarmStore]. Ports iOS (at `034ccf35`)
 * `SkullCavernProgressTests.testDomainRawValuesArePinned`, `MinesPlannerTests.testStorageShapes`, the progress half of
 * `testDeepestFloorClampsAtBothEnds` and `testTreasureCollectionPersistsPerFarm`,
 * `MonstersWiringTests.testNotReachedYetReadsTheCaveGuidesDeepestFloor` and
 * `TrackerProgressStoreTests.testTheAppsDayAdvanceClearsTheCaveGuidesDailyDomains`; the two-thread and co-op cases are
 * Android's (the sprint's lock rule, DECISIONS A20).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MinesProgressTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("mines-progress-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val progress = MinesProgress(store, farm)

    private fun state(on: MinesProgress = progress) = runBlocking { on.observe().first() }

    private fun slots(entityId: String, domain: String = CaveGuideDomains.MINES) =
        runBlocking { store.slots(farm, domain, entityId) }

    @Test
    fun domainRawValuesArePinned() {
        assertEquals("mines", CaveGuideDomains.MINES)
        assertEquals("minesPrep", CaveGuideDomains.MINES_PREP)
        assertEquals("skullCavern", CaveGuideDomains.SKULL_CAVERN)
        assertEquals("skullLuck", CaveGuideDomains.SKULL_LUCK)
        assertEquals("volcano", CaveGuideDomains.VOLCANO)
        assertEquals("caveAreas", CaveGuideDomains.CAVE_AREAS)
        val all = setOf(
            CaveGuideDomains.MINES, CaveGuideDomains.MINES_PREP, CaveGuideDomains.SKULL_CAVERN,
            CaveGuideDomains.SKULL_LUCK, CaveGuideDomains.VOLCANO, CaveGuideDomains.CAVE_AREAS,
        )
        assertEquals("no new domain reuses an existing raw value", 6, all.size)
        assertEquals(all, CaveGuideDomains.ALL.toSet())
        all.forEach { assertEquals("$it is shared", ProgressScope.SHARED, ProgressScope.of(it)) }
    }

    @Test
    fun storageShapes() = runBlocking {
        assertFalse("absent = false", state().dangerousMode)
        progress.setDangerousMode(true)
        assertEquals("true", slots("dangerousMode").textValue)
        progress.setDangerousMode(false)
        assertEquals("false", slots("dangerousMode").textValue)
        progress.setDeepestFloor(64)
        assertEquals(64, slots("deepestFloor").intValue)
        progress.setTreasureCollected(90, true)
        assertEquals(setOf("treasure.90"), store.completedIds(farm, CaveGuideDomains.MINES).first())
        assertEquals("mines", CaveGuideDomains.MINES)
        assertEquals("minesPrep", CaveGuideDomains.MINES_PREP)
    }

    /** The progress half of iOS `testDeepestFloorClampsAtBothEnds`; the planner half is ASV-563's. */
    @Test
    fun deepestFloorClampsAndLowers() = runBlocking {
        assertEquals(120, MinesState(deepestFloor = 121).deepestFloor)
        assertEquals(0, MinesState(deepestFloor = -3).deepestFloor)

        progress.setDeepestFloor(121)
        assertEquals(120, state().deepestFloor)
        assertEquals("clamped on write", 120, slots(MinesProgress.DEEPEST_FLOOR_ID).intValue)
        progress.setDeepestFloor(-3)
        assertEquals(0, state().deepestFloor)
        progress.setDeepestFloor(77)
        progress.setDeepestFloor(12)
        assertEquals("lowering the deepest floor is allowed", 12, state().deepestFloor)

        store.setValue(farm, CaveGuideDomains.MINES, MinesProgress.DEEPEST_FLOOR_ID, 500)
        assertEquals("clamped on read", 120, state().deepestFloor)
        assertEquals("a step clamps the stored floor before it steps", 119, progress.stepDeepestFloor(-1))
        assertEquals(120, progress.stepDeepestFloor(+1))
        assertEquals(120, progress.stepDeepestFloor(+1))
    }

    @Test
    fun treasureCollectionPersistsPerFarm() = runBlocking {
        val farm2 = farmDao.insertFarm(Farm("B", FarmType.Standard))
        val onFarm2 = MinesProgress(store, farm2)
        progress.setTreasureCollected(40, true)
        progress.setDeepestFloor(37)
        progress.setDangerousMode(true)
        assertEquals(setOf(40), state().treasureCollected)
        // iOS `MinesPlannerTests.swift:113` (ASV-563): the collected chest leaves the planner's window.
        assertNull(MinesPlannerTest.planner(floorsFrom = progress).upcomingFloors().lastOrNull()?.treasure)

        assertEquals(emptySet<Int>(), state(onFarm2).treasureCollected)
        assertEquals(0, state(onFarm2).deepestFloor)
        assertFalse(state(onFarm2).dangerousMode)
        onFarm2.setDeepestFloor(37)
        // iOS `MinesPlannerTests.swift:120` (ASV-563): farm 2's chest is still there.
        assertNotNull(MinesPlannerTest.planner(floorsFrom = onFarm2).upcomingFloors().lastOrNull()?.treasure)

        assertEquals(setOf(40), state().treasureCollected)
        assertTrue(state().dangerousMode)
        assertEquals(37, state().deepestFloor)

        progress.setTreasureCollected(40, false)
        assertEquals(emptySet<Int>(), state().treasureCollected)
        progress.toggleTreasure(40)
        assertEquals("the toggle flips the stored flag", setOf(40), state().treasureCollected)
        progress.toggleTreasure(40)
        assertEquals(emptySet<Int>(), state().treasureCollected)
    }

    /**
     * The lock: two [MinesProgress] on one farm step +1 at once from 10 on two real threads. A Room query callback holds
     * each row read of `deepestFloor` until both have read (or 3 s passes), as `PlantingsStoreTest` does with 1 s. Under the per-farm
     * lock the second step reads only after the first wrote 11, so the floor ends at 12. With the lock removed, or the
     * read taken before the lock, both read 10 and both write 11.
     *
     * Its own database (two threads, a query callback) and `io = Dispatchers.IO`, never [RoomTestDb.io] (one thread,
     * which would queue the second writer behind the first).
     */
    @Test
    fun twoStepsOnTwoThreadsBothLand() {
        val reads = CountDownLatch(2)
        val stored = race(
            start = 10,
            onQuery = { sql, args ->
                if (sql.startsWith(ROW_READ) && MinesProgress.DEEPEST_FLOOR_ID in args && reads.count > 0) {
                    reads.countDown()
                    reads.await(3, TimeUnit.SECONDS)
                }
            },
        ) { submit -> List(2) { submit { it.stepDeepestFloor(+1) } } }
        assertEquals("a step was lost: both read 10", 12, stored)
    }

    /**
     * The lock covers the set too: a `stepDeepestFloor(+1)` from 10 starts and reads; the transaction of its write is
     * held before it begins (the query callback runs before each statement, so a held `BEGIN` has not started) until a
     * `setDeepestFloor(50)`, started on the other thread only then, has returned (or 3 s passes). Under the lock the set
     * waits for the step: step-then-set, 50 (set-then-step would be 51). With the set outside the lock it lands between
     * the step's read (10) and its write (11), and the step overwrites it: 11, the set lost.
     */
    @Test
    fun aSetDuringAStepIsNeverLost() {
        val stepWriting = CountDownLatch(1)
        val setDone = CountDownLatch(1)
        val stepRead = AtomicBoolean(false)
        val held = AtomicBoolean(false)
        val stored = race(
            start = 10,
            onQuery = { sql, args ->
                if (sql.startsWith(ROW_READ) && MinesProgress.DEEPEST_FLOOR_ID in args) stepRead.set(true)
                // The step's own transaction: after its read, on a writer's thread (Room's invalidation tracker runs
                // its own transactions on `arch_disk_io_*`), and only the first such one (the set is not started yet).
                if (sql.startsWith(BEGIN) && stepRead.get() && !Thread.currentThread().name.startsWith(ROOM_THREAD) &&
                    held.compareAndSet(false, true)
                ) {
                    stepWriting.countDown()
                    setDone.await(3, TimeUnit.SECONDS)
                }
            },
        ) { submit ->
            val step = submit { it.stepDeepestFloor(+1) }
            assertTrue("the step never wrote", stepWriting.await(5, TimeUnit.SECONDS))
            val set = submit { it.setDeepestFloor(50).also { setDone.countDown() } }
            listOf(step, set)
        }
        assertTrue("the set was lost: $stored", stored == 50 || stored == 51)
    }

    /**
     * Farm "Race" holding [start] in its own database, and returns the floor stored once every call [calls] submitted
     * has finished. A Room query callback hands [onQuery] each statement after the setup write, before it runs, so a
     * test holds a read or a transaction at a gate, as `PlantingsStoreTest`.
     *
     * Its own database (two threads, a query callback) and `io = Dispatchers.IO`, never [RoomTestDb.io] (one thread,
     * which would queue the second writer behind the first). One [MinesProgress] per call, as two screens on two tabs:
     * they share only the process-wide lock.
     */
    private fun race(
        start: Int,
        onQuery: (sql: String, args: List<Any?>) -> Unit,
        calls: (submit: (suspend (MinesProgress) -> Any) -> Future<*>) -> List<Future<*>>,
    ): Int {
        val armed = AtomicBoolean(false)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args -> if (armed.get()) onQuery(sql, args) }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingFarm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            fun racingStore() = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            runBlocking { MinesProgress(racingStore(), racingFarm).setDeepestFloor(start) }
            armed.set(true) // the setup's write is not gated
            val submitted = calls { write ->
                val writer = MinesProgress(racingStore(), racingFarm)
                pool.submit { runBlocking(Dispatchers.IO) { write(writer) } }
            }
            submitted.forEach { it.get(20, TimeUnit.SECONDS) }
            return runBlocking { MinesProgress(racingStore(), racingFarm).observe().first().deepestFloor }
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    /**
     * A20 on a two-player farm: the viewed player is switched to the farmhand Sam, then the floor is written at once.
     * `mines` is shared, so the row lands under the host (`playerId ""`) and the host reads it.
     */
    @Test
    fun aWriteAfterASwitchToAFarmhandLandsOnTheFarm() = runBlocking {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam = coop.addPlayer(farm, "Sam")
        val viewed = MinesProgress(store, farm, ChecklistPlayer(coop))
        assertTrue(coop.setViewedPlayer(farm, sam.id))
        assertEquals("the farmhand is viewed", sam.id, coop.viewedPlayerId(farm))

        viewed.setDeepestFloor(30)

        val rows = room.db.getTrackerProgressDao().allRows(farm).filter { it.domain == CaveGuideDomains.MINES }
        assertEquals(
            listOf(Triple(MinesProgress.DEEPEST_FLOOR_ID, ProgressScope.HOST, 30)),
            rows.map { Triple(it.entityId, it.playerId, it.intValue) },
        )
        assertEquals("the host reads it", 30, state().deepestFloor)
        assertEquals(30, state(viewed).deepestFloor)
    }

    /** "Not reached yet" reads the very slot the Cave Guide writes: set through [MinesProgress], read through Monsters. */
    @Test
    fun notReachedYetReadsTheCaveGuidesDeepestFloor() = runBlocking {
        // Metal Head lives only on Mines floors 81–119.
        val metalHead = MonstersTables(GuideDataTestFiles.guideData()).monsters().single { it.id == "metal-head" }
        suspend fun notReached() = MonsterReach.observe(store, farm).first().isNotReachedYet(metalHead)
        assertTrue(notReached())
        progress.setDeepestFloor(81)
        assertFalse("the Monsters reader and the Cave Guide writer disagree on the slot", notReached())
        progress.setDeepestFloor(80)
        assertTrue(notReached())
    }

    /**
     * The app's day advance clears a Mines prep check and today's Skull Cavern luck flag; a prep text and the Mines'
     * deepest floor stay (a daily reset clears flags, not texts; `mines` is not daily).
     */
    @Test
    fun theAppsDayAdvanceClearsTheCaveGuidesDailyDomains() = runBlocking {
        DailyDomainRegistrations.registerAll()
        store.setCompleted(farm, CaveGuideDomains.MINES_PREP, "bombs.(O)286", true)
        store.setText(farm, CaveGuideDomains.MINES_PREP, "custom.1", "Snacks")
        store.setCompleted(farm, CaveGuideDomains.SKULL_LUCK, "today", true)
        progress.setDeepestFloor(37)

        store.advanceDay(farm)

        assertEquals("a Mines prep check survived the day",
            emptySet<String>(), store.completedIds(farm, CaveGuideDomains.MINES_PREP).first())
        assertEquals("the Skull Cavern luck flag survived the day",
            emptySet<String>(), store.completedIds(farm, CaveGuideDomains.SKULL_LUCK).first())
        assertEquals("a daily reset clears flags, not texts", "Snacks",
            slots("custom.1", CaveGuideDomains.MINES_PREP).textValue)
        assertEquals("mines is not daily", 37, state().deepestFloor)
    }

    private companion object {
        /** `TrackerProgressDao.find`, the fresh read inside [MinesProgress.stepDeepestFloor]. */
        const val ROW_READ =
            "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ? AND playerId = ?"

        /** The start of a Room transaction (`BEGIN IMMEDIATE TRANSACTION`), as the query callback reports it. */
        const val BEGIN = "BEGIN"

        /** The prefix of Room's own executor threads, whose invalidation-tracker transactions the gate lets through. */
        const val ROOM_THREAD = "arch_disk_io"
    }
}
