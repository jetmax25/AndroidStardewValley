package com.pickledgames.stardewvalleyguide.monsters

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ImportHooks
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * [EradicationProgress] over a Room in-memory [FarmStore] (ASV-301): ports of iOS `EradicationViewModelTests`
 * (`Packages/MonstersFeature/Tests/MonstersFeatureTests/EradicationViewModelTests.swift` at `034ccf35`) at the progress
 * level, plus the lock. The store writes on Room's one thread ([RoomTestDb.io]), so a read and a write are real
 * suspensions where another step can run between them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class EradicationProgressTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val farmDao = room.db.getFarmDao()
    private val preferences = context.getSharedPreferences("eradication-progress-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))

    /** iOS `testTheDomainAndIDsAreThePersistedOnes`. */
    @Test
    fun theDomainAndIdsAreThePersistedOnes() = runBlocking {
        assertEquals("eradication", EradicationProgress.DOMAIN)
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(EradicationProgress.DOMAIN))
        assertTrue(ProgressScope.isClassified(EradicationProgress.DOMAIN))
        assertEquals(ProgressScope.SHARED, ProgressScope.of(MonsterReach.MINES_DOMAIN))
        val progress = EradicationProgress(store, farmA)
        progress.setKills("slimes", 12)
        progress.toggleClaimed("slimes")
        val rows = trackerDao.allRows(farmA).associateBy { it.entityId }
        assertEquals(setOf("slimes", "claimed.slimes"), rows.keys)
        val kills = rows.getValue("slimes")
        assertEquals("eradication", kills.domain)
        assertEquals(12, kills.intValue)
        assertFalse("kills are an edit, never a check-off", kills.completed)
        val claimed = rows.getValue("claimed.slimes")
        assertEquals("eradication", claimed.domain)
        assertTrue(claimed.completed)
        assertNull(claimed.intValue)
        assertEquals(mapOf("slimes" to 12), progress.kills().first())
        assertEquals(setOf("slimes"), progress.claimedGoalIds().first())
    }

    @Test
    fun aFarmhandsKillsAreStoredUnderTheirPlayerIdAndTheHostDoesNotSeeThem() = runBlocking {
        EradicationProgress(store, farmA, "p2").setKills("slimes", 3)
        assertEquals("p2", trackerDao.allRows(farmA).single().playerId)
        assertEquals(0, EradicationProgress(store, farmA).kills("slimes").first())
    }

    /** iOS `testTheKillCountPersistsPerFarm`. */
    @Test
    fun theKillCountPersistsPerFarm() = runBlocking {
        val a = EradicationProgress(store, farmA)
        a.step("slimes", 10)
        a.step("slimes", 1)
        assertEquals(11, a.kills("slimes").first())
        assertEquals(11, trackerDao.allRows(farmA).single().intValue)

        val b = EradicationProgress(store, farmB)
        assertEquals("farm A's count shows on farm B", 0, b.kills("slimes").first())
        b.step("slimes", 10)
        assertEquals(10, b.kills("slimes").first())

        assertEquals(11, a.kills("slimes").first())
        assertEquals("a fresh source (a relaunch) reads the same", 11, EradicationProgress(store, farmA).currentKills("slimes"))
    }

    /** iOS `testTheKillCountClampsAtZero` (the text parsing is the goals model's, ASV-302). */
    @Test
    fun theKillCountClampsAtZeroAndSaturatesAtTheTop() = runBlocking {
        val progress = EradicationProgress(store, farmA)
        progress.step("bats", -1)
        assertEquals(0, progress.kills("bats").first())
        assertEquals("iOS stores 0, not nothing", 0, trackerDao.allRows(farmA).single().intValue)
        progress.step("bats", 5)
        progress.step("bats", -10)
        assertEquals("5 − 10 went below 0", 0, progress.currentKills("bats"))
        progress.setKills("bats", -3)
        assertEquals("a negative number set below 0", 0, progress.currentKills("bats"))
        progress.setKills("bats", 42)
        assertEquals(42, progress.kills("bats").first())
        store.setValue(farmA, EradicationProgress.DOMAIN, "bats", Int.MAX_VALUE)
        progress.step("bats", 10)
        assertEquals("adding past Int.MAX_VALUE wrapped", Int.MAX_VALUE, progress.currentKills("bats"))
        store.setValue(farmA, EradicationProgress.DOMAIN, "bats", -7)
        assertEquals("a negative stored count reads as 0", 0, progress.kills("bats").first())
    }

    /**
     * A stored count below 0 counts as 0 before a step adds to it (iOS `MonstersProgress.swift:30` clamps the read):
     * −5 then `+1` stores 1, not −4 clamped to 0 (ASV-549 review N1, the `maxOf(0, old ?: 0)` in `step`).
     */
    @Test
    fun aStepFromANegativeStoredCountStartsAtZero() = runBlocking {
        val progress = EradicationProgress(store, farmA)
        store.setValue(farmA, EradicationProgress.DOMAIN, "bats", -5)
        progress.step("bats", 1)
        assertEquals(1, progress.currentKills("bats"))
        assertEquals(1, trackerDao.allRows(farmA).single().intValue)
    }

    /** iOS `testClaimedIsPerFarm`. */
    @Test
    fun claimedIsPerFarm() = runBlocking {
        val a = EradicationProgress(store, farmA)
        a.toggleClaimed("bats")
        assertTrue(a.isClaimed("bats").first())
        assertFalse("farm A's claim shows on farm B", EradicationProgress(store, farmB).isClaimed("bats").first())
        assertTrue(a.isClaimed("bats").first())
        a.toggleClaimed("bats")
        assertFalse(a.isClaimed("bats").first())
    }

    /**
     * DECISIONS A14: two `+1` steps started together give 2. Without the lock both read 0 before either writes (each
     * read and write is a hop to Room's thread), so the count ends at 1: checked by removing `lock.withLock` from
     * [EradicationProgress.step] (this test then fails with "expected:<2> but was:<1>").
     */
    @Test
    fun twoConcurrentStepsBothCount() = runBlocking {
        val progress = EradicationProgress(store, farmA)
        listOf(launch { progress.step("slimes", 1) }, launch { progress.step("slimes", 1) }).joinAll()
        assertEquals(2, progress.currentKills("slimes"))
    }

    /**
     * ASV-301 review (a): "Set kills" takes the same lock as a step. A `+1` starts first and reads 0; a "Set kills 100"
     * started with it must not land between that read and the step's write. With the lock the set waits, and the count
     * ends at 100 (or 101 had the set gone first). Without it the set writes 100 between the step's read and write, and
     * the step writes 0 + 1 over it: checked by replacing `lock.withLock { write(goalId, kills) }` in
     * [EradicationProgress.setKills] with `write(goalId, kills)` (this test then fails with "was:<1>").
     */
    @Test
    fun setKillsWaitsForAStepInFlight() = runBlocking {
        val progress = EradicationProgress(store, farmA)
        listOf(launch { progress.step("slimes", 1) }, launch { progress.setKills("slimes", 100) }).joinAll()
        val kills = progress.currentKills("slimes")
        assertTrue("the set landed inside the step: was:<$kills>", kills == 100 || kills == 101)
    }

    /**
     * ASV-445 (sprint-6a LANES rule 2): the lock is the farm and player's, not the instance's. A monster page on another
     * tab holds its own source (DECISIONS A18), so two instances of one farm and player step at once. Here two instances
     * each add one kill a hundred times on two real threads ([Dispatchers.IO], over a database this test opens itself,
     * never [RoomTestDb.io], whose one thread would queue the second writer behind the first). A query callback holds
     * the first two row reads until both writers have read (or a second has passed: with the shared lock the second
     * writer waits on the lock and never reads), as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`,
     * so without a shared lock both read the same count and at least one kill is lost. Run with the per-instance lock
     * (`private val lock = Mutex()`, before ASV-445) it failed with "expected:<200> but was:<116>".
     */
    @Test
    fun twoInstancesSteppingOnTwoThreads_neverLoseAKill() {
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                if (sql.startsWith(ROW_READ) && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            val racingStore = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            val first = EradicationProgress(racingStore, farm)
            val second = EradicationProgress(racingStore, farm)
            runBlocking {
                listOf(first, second).map { progress ->
                    async(Dispatchers.IO) { repeat(STEPS) { progress.step("slimes", 1) } }
                }.awaitAll()
            }
            val stored = racing.getTrackerProgressDao().allRows(farm).single { it.entityId == "slimes" }.intValue
            assertEquals("kills lost between two instances' steps", 2 * STEPS, stored)
        } finally {
            racing.close()
        }
    }

    /**
     * ASV-549 (BACKLOG 14.1.3): a step racing a save import keeps the imported count. A save import writes kills inside
     * its own Room transaction without [EradicationProgress]'s lock ([FarmStore.applyImport]), so only Room's
     * transaction can order a step against it.
     *
     * The goal holds 10. The import (a store on [Dispatchers.IO], never [RoomTestDb.io]) sets it to 50 and is held at
     * its checkpoint, its transaction open. A `+1` step is started on a second real thread (its own store's `step-io`
     * pool); once the step has sent its first statement (the query callback, on its thread) and is still running after
     * [WAIT_MS], the gate is released. The database is a WAL file, so a read outside a transaction is not queued behind
     * the import's. Inside one transaction ([FarmStore.updateValue]) the step waits for the import's commit, reads 50
     * and stores 51. With the old two-call step (`currentKills` then `write`) it reads 10 from the last commit, waits
     * for the import only at its write, and stores 11 over the imported 50.
     */
    @Test
    fun aStepRacingAnImport_keepsTheImportedCount() {
        val stepBegun = CountDownLatch(1)
        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        val name = "asv549-step-import-race.db"
        context.deleteDatabase(name)
        val racing = Room.databaseBuilder(context, StardewDatabase::class.java, name)
            .allowMainThreadQueries()
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .setQueryCallback({ _, _ ->
                if (held.count == 0L && Thread.currentThread().name.startsWith(STEP_THREAD)) stepBegun.countDown()
            }, Runnable::run)
            .build()
        val stepIo = Executors.newFixedThreadPool(2) { task -> Thread(task, STEP_THREAD).apply { isDaemon = true } }
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            val importStore = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            val stepStore = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, stepIo.asCoroutineDispatcher())
            val progress = EradicationProgress(stepStore, farm)
            importStore.importHooks = object : ImportHooks {
                override fun checkpoint(point: String) {
                    if (point != KILLS_WRITTEN) return
                    held.countDown()
                    release.await(GATE_SECONDS, TimeUnit.SECONDS)
                }
            }
            runBlocking {
                withTimeout(TimeUnit.SECONDS.toMillis(4 * GATE_SECONDS)) {
                    progress.setKills("slimes", 10)
                    val import = async(Dispatchers.IO) {
                        importStore.applyImport(farm) {
                            setValue(EradicationProgress.DOMAIN, "slimes", 50)
                            checkpoint(KILLS_WRITTEN)
                        }
                    }
                    if (!held.await(GATE_SECONDS, TimeUnit.SECONDS)) fail("the import never reached its checkpoint")
                    val step = async(Dispatchers.IO) { progress.step("slimes", 1) }
                    if (!stepBegun.await(GATE_SECONDS, TimeUnit.SECONDS)) fail("the step never began")
                    assertTrue(
                        "the step finished while the import's transaction was open",
                        withTimeoutOrNull(WAIT_MS) { step.await() } == null,
                    )
                    release.countDown()
                    import.await()
                    step.await()
                }
            }
            val stored = racing.getTrackerProgressDao().allRows(farm).single { it.entityId == "slimes" }.intValue
            assertEquals("the step wrote over the imported count", 51, stored)
        } finally {
            release.countDown()
            stepIo.shutdownNow()
            racing.close()
            context.deleteDatabase(name)
        }
    }

    private companion object {
        const val STEPS = 100

        /** The racing step's store's threads (`aStepRacingAnImport_keepsTheImportedCount`). */
        const val STEP_THREAD = "step-io"

        /** The import's checkpoint after it wrote the goal's kills. */
        const val KILLS_WRITTEN = "kills written"

        /** Every gate gives up after this long, so a broken build fails instead of hanging. */
        const val GATE_SECONDS = 5L

        /** How long the step must still be running, held behind the import, before the gate opens. */
        const val WAIT_MS = 500L

        /** `TrackerProgressDao.find`'s query: a step's read of the stored count, and the write's read in its transaction. */
        const val ROW_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ?"
    }
}
