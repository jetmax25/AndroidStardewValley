package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-495: [FarmStore.applyImport], a save import's one transaction (iOS `SaveImportApplier.apply`: one save,
 * `context.rollback()` on a throw), and its guarded writes.
 *
 * Each test drives a hand-written block, over its own in-memory database (one connection, so a second writer or reader
 * waits for the open transaction) through a store built on `Dispatchers.IO`, never `RoomTestDb.io` (one thread, which
 * would queue the second writer behind the block whatever the code did; sprint-6a LANES rule 2). The block is held at a
 * named point by [FarmStore.importHooks]' checkpoint gate while a second writer or reader is started on
 * `Dispatchers.IO`. Every wait is bounded: each test runs in [withTimeout], the gate releases itself after
 * [GATE_SECONDS], and `@After` waits (bounded) for the co-op roster lock before the database closes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmStoreApplyImportTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("farm-store-apply-import-test", Context.MODE_PRIVATE)
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.IO)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The checkpoint gate: [held] opens when the block reaches it, [release] lets the block go on. */
    private val held = CountDownLatch(1)
    private val release = CountDownLatch(1)

    @After
    fun tearDown() {
        release.countDown()
        // CoopPlayers' roster lock is process-wide (a companion map): let any write still under it finish first.
        // Counted, not timed: Robolectric's clock stands still, so a System.nanoTime deadline would never pass.
        var polls = 0
        while (CoopPlayers.lockFor(farm).isLocked && polls++ < LOCK_POLLS) Thread.sleep(10)
        scope.cancel()
        // Bounded close: a database thread stuck in the block (a broken build) must fail this test, not hang the run.
        val closer = Thread { db.close() }.apply { isDaemon = true; start() }
        closer.join(TimeUnit.SECONDS.toMillis(GATE_SECONDS))
        preferences.edit().clear().commit()
        assertFalse("the co-op roster lock never freed", CoopPlayers.lockFor(farm).isLocked)
        assertFalse("the database never closed: a thread is still stuck in an import", closer.isAlive)
    }

    /**
     * All or nothing: the block writes the context, a fish row and a hearts row, and the seam throws on the last
     * write. Every row and the context read back as they were. With the block run outside `inTransaction` the context
     * and the fish row stay written.
     */
    @Test
    fun aThrowOnTheLastWriteLeavesTheFarmAsItWas() = bounded {
        store.setValue(farm, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail", 2)
        store.setCompleted(farm, TrackerDomains.FISH, "(O)130", true)
        val rowsBefore = rows()
        val contextBefore = storedContext()
        store.importHooks = object : ImportHooks {
            override fun beforeWrite(index: Int) {
                if (index == 2) throw IllegalStateException("seam: the last write fails")
            }
        }

        val thrown = runCatching {
            store.applyImport(farm) {
                updateContext { it.copy(day = 17, season = Season.SUMMER, year = 3) }
                setCompleted(TrackerDomains.FISH, "(O)128", true)
                setValue(TrackerDomains.FRIENDSHIP_HEARTS, "Abigail", 8)
            }
        }.exceptionOrNull()

        assertEquals("seam: the last write fails", thrown?.message)
        assertEquals(contextBefore, storedContext())
        assertEquals(rowsBefore, rows())
    }

    /**
     * Row race: the block catches fish `(O)128`, is held at the gate, then catches `(O)129`. A screen's tick of
     * `(O)129` (`FishingModel.toggle`'s path) started on `Dispatchers.IO` while the gate is held has not finished after
     * 2 s: it waits for the import's commit, then flips the import's write. Outside `inTransaction` the tick finishes
     * while the gate is held, and the import's later write leaves `(O)129` caught.
     */
    @Test
    fun anApplyAndAScreenTickOnTwoThreadsEndInASerialOrder() = bounded {
        gateAt("between fish")
        val apply = scope.async {
            store.applyImport(farm) {
                setCompleted(TrackerDomains.FISH, "(O)128", true)
                checkpoint("between fish")
                setCompleted(TrackerDomains.FISH, "(O)129", true)
            }
        }
        awaitHeld()

        val tick = scope.async { store.toggleCompleted(farm, TrackerDomains.FISH, "(O)129") }
        assertTrue("the tick finished while the import's transaction was open", tick.stillRunningAfter(WAIT_MS))
        release.countDown()
        apply.await()
        tick.await()

        assertEquals(setOf("(O)128"), completedFish())
    }

    /**
     * Context race: the block's `updateContext` reads its `ctx`, is held at the gate, then writes the save's date. A
     * Farm Settings step of a column the import never writes (`gingerIslandUnlocked`) started on `Dispatchers.IO`
     * meanwhile waits for the commit and runs after it, so both land. Written from a read taken before the
     * transaction (the gate between that read and the write), the step lands in the gap and the import puts the island
     * back to locked.
     */
    @Test
    fun aSettingsStepDuringAnImportKeepsBoth() = bounded {
        gateAt("context read")
        val apply = scope.async {
            store.applyImport(farm) {
                updateContext { ctx ->
                    checkpoint("context read")
                    ctx.copy(day = 17, season = Season.SUMMER, year = 3)
                }
            }
        }
        awaitHeld()

        val step = scope.async { store.updateContext(farm) { it.copy(gingerIslandUnlocked = true) } }
        assertTrue("the Settings step finished while the import's transaction was open", step.stillRunningAfter(WAIT_MS))
        release.countDown()
        apply.await()
        step.await()

        assertEquals(
                FarmContext.NEW_FARM_DEFAULT.copy(day = 17, season = Season.SUMMER, year = 3, gingerIslandUnlocked = true),
                storedContext()
        )
    }

    /**
     * Tombstone (ASV-405's guard): a farmhand removed through `CoopPlayers.removePlayer`, then an import that sets
     * their roster row not completed and rewrites its text. The row stays tombstoned and the player stays off the
     * roster. With `ImportWrites` writing through a plain `writeSlots` change the tombstone is cleared.
     */
    @Test
    fun anImportNeverClearsARemovedPlayersTombstone() = bounded {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), scope)
        val sam = coop.addPlayer(farm, "Sam")
        coop.removePlayer(farm, sam.id)
        assertTrue("tombstoned", roster(sam.id)!!.completed)

        store.applyImport(farm) {
            setCompleted(CoopRoster.DOMAIN, sam.id, false)
            setText(CoopRoster.DOMAIN, sam.id, CoopRoster.encode(sam.copy(name = "Sam again")))
        }

        assertTrue("an import never clears a tombstone", roster(sam.id)!!.completed)
        assertFalse(CoopRoster.players(farm, store.rows(farm, CoopRoster.DOMAIN)).any { it.id == sam.id })
    }

    /**
     * The block's blocking read sees its own earlier write (it runs on the transaction's connection, ASV-480's roster
     * read). A second thread reading through `FarmStore` while the gate holds the block open either waits for the
     * commit or sees the old roster; it never sees the uncommitted row. Read through a Flow or another connection, the
     * block's read waits for its own transaction (the bounded test times out) or misses the row.
     */
    @Test
    fun aReadInsideTheBlockSeesItsOwnEarlierWrite() = bounded {
        val farmhand = PlayerRecord(id = "farmhand-1", name = "Penny", uniqueMultiplayerId = "1")
        var seen: Map<String, TrackerSlots>? = null
        gateAt("after read")
        val apply = scope.async {
            store.applyImport(farm) {
                setText(CoopRoster.DOMAIN, farmhand.id, CoopRoster.encode(farmhand))
                seen = rows(CoopRoster.DOMAIN)
                checkpoint("after read")
            }
        }
        awaitHeld()

        val outside = scope.async { store.rows(farm, CoopRoster.DOMAIN) }
        val early = withTimeoutOrNull(WAIT_MS) { outside.await() }
        assertFalse("a read outside the transaction saw an uncommitted row", early?.containsKey(farmhand.id) == true)
        release.countDown()
        apply.await()
        outside.await()

        assertEquals(CoopRoster.encode(farmhand), seen?.get(farmhand.id)?.textValue)
        assertNotNull("committed", store.rows(farm, CoopRoster.DOMAIN)[farmhand.id])
    }

    /** Holds the block at checkpoint [target] until [release] opens, or [GATE_SECONDS]. */
    private fun gateAt(target: String) {
        store.importHooks = object : ImportHooks {
            override fun checkpoint(point: String) {
                if (point != target) return
                held.countDown()
                release.await(GATE_SECONDS, TimeUnit.SECONDS)
            }
        }
    }

    private fun awaitHeld() {
        if (!held.await(GATE_SECONDS, TimeUnit.SECONDS)) fail("the block never reached its checkpoint")
    }

    /** Whether this call is still running after [millis] (it waits that long when it is). */
    private suspend fun Deferred<*>.stillRunningAfter(millis: Long): Boolean = withTimeoutOrNull(millis) { await() } == null

    /** Runs [body] with every wait bounded (sprint-6 race-test rule): a hang fails the test instead. */
    private fun bounded(body: suspend () -> Unit) = runBlocking {
        try {
            withTimeout(TEST_TIMEOUT_MS) { body() }
        } finally {
            release.countDown()
        }
    }

    private fun rows(): List<TrackerProgressEntry> = trackerDao.allRows(farm)

    private fun roster(id: String): TrackerProgressEntry? = trackerDao.find(farm, CoopRoster.DOMAIN, id, ProgressScope.HOST)

    private fun completedFish(): Set<String> =
            trackerDao.allRows(farm).filter { it.domain == TrackerDomains.FISH && it.completed }.map { it.entityId }.toSet()

    private fun storedContext(): FarmContext = FarmContext.of(farmDao.farmById(farm)!!)

    private companion object {
        /** How long a second writer or reader is given while the gate holds the import (the ticket's 2 s). */
        const val WAIT_MS = 2_000L
        const val GATE_SECONDS = 10L
        const val LOCK_POLLS = 1_000
        const val TEST_TIMEOUT_MS = 20_000L
    }
}
