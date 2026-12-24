package com.pickledgames.stardewvalleyguide.testing

import java.util.concurrent.ConcurrentHashMap
import android.app.Application
import android.os.Handler
import android.os.Looper
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterStore
import com.pickledgames.stardewvalleyguide.buildings.BuildingsProgress
import com.pickledgames.stardewvalleyguide.caveguide.MinesPrepChecklist
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernProgress
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.equipment.EquipmentScreenSource
import com.pickledgames.stardewvalleyguide.extras.FishPondSource
import com.pickledgames.stardewvalleyguide.extras.RaccoonSource
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsModel
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.notes.NotesStore
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListModels
import com.pickledgames.stardewvalleyguide.quests.QuestsSource
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesSource
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb.KnownHeldLock
import com.pickledgames.stardewvalleyguide.ui.villagers.FriendshipEditorEdits
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalForInheritanceCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.internal.runners.statements.FailOnTimeout
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.junit.runners.model.TestTimedOutException
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * ASV-531: [RoomTestDb]'s [TestWatchdog]. A hung database test fails at the bound with every thread's stack, the test
 * keeps Robolectric's main thread, and a shorter JUnit `@Test(timeout)` inside the watchdog still fails first with
 * JUnit's own exception.
 *
 * ASV-525: the teardown lock check. A statement run through a fresh rule (its own database) that leaves a process-wide
 * lock held fails naming it, unless an allow-list entry names that test, lock and key; either way the lock is released
 * for the next test. Every case that holds a lock on purpose also releases it in a `finally`, so the suite never relies
 * on the check's release to stay unblocked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RoomTestDbTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    /**
     * A statement blocked in `runBlocking { CompletableDeferred<Unit>().await() }` under a 2 s watchdog fails within 5 s;
     * the failure names the bound and stderr holds the `room-test-db` thread's stack.
     */
    @Test
    fun aHungTestFailsWithEveryThreadsStack() {
        val hung = RoomTestDb(TestWatchdog(boundMillis = 2_000))
        val hang = object : Statement() {
            override fun evaluate() {
                // Room's thread exists once it has been handed work.
                runBlocking { withContext(hung.io) {} }
                runBlocking { CompletableDeferred<Unit>().await() }
            }
        }
        val stderr = ByteArrayOutputStream()
        val originalErr = System.err
        val started = System.nanoTime()
        val failure = try {
            System.setErr(PrintStream(stderr, true))
            hung.apply(hang, Description.createTestDescription(RoomTestDbTest::class.java, "hang")).evaluate()
            null
        } catch (t: Throwable) {
            t
        } finally {
            System.setErr(originalErr)
        }
        val elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)

        if (failure == null) fail("the hung statement passed")
        assertTrue("failed within 5 s, took $elapsedMillis ms", elapsedMillis < 5_000)
        assertTrue("the failure names the bound: ${failure!!.message}", failure.message!!.contains("bound of 2000 ms"))
        val dump = stderr.toString()
        val roomThread = dump.substringAfter("\"room-test-db\"", missingDelimiterValue = "")
        assertTrue("stderr holds the room-test-db thread: $dump", roomThread.isNotEmpty())
        assertTrue("with its stack", roomThread.substringBefore("\n\n").contains("ThreadPoolExecutor"))
        assertFalse("the interrupt does not outlive the test", Thread.currentThread().isInterrupted)
    }

    /**
     * A test that ends on the watchdog's interrupt without throwing (it spins until interrupted, then returns) still
     * fails naming the bound, and the interrupt never reaches the next rule's teardown or the next test.
     */
    @Test
    fun anInterruptNeverOutlivesTheWatchdog() {
        val spins = object : Statement() {
            override fun evaluate() {
                while (!Thread.currentThread().isInterrupted) Thread.onSpinWait()
            }
        }
        val failure = try {
            TestWatchdog(boundMillis = 500)
                .apply(spins, Description.createTestDescription(RoomTestDbTest::class.java, "spins")).evaluate()
            null
        } catch (t: Throwable) {
            t
        }

        assertTrue("the failure names the bound: ${failure?.message}", failure?.message.orEmpty().contains("bound of 500 ms"))
        assertFalse("the interrupt does not outlive the test", Thread.interrupted())
    }

    /** A Robolectric test under the rule runs on Robolectric's main thread (JUnit's `Timeout` would move it). */
    @Test
    fun theWatchdogKeepsRobolectricsThread() {
        assertTrue(Looper.getMainLooper().isCurrentThread)
    }

    /**
     * A plain JVM statement with a 1 s JUnit timeout under a 10 s watchdog fails with JUnit's [TestTimedOutException],
     * not the watchdog's message.
     */
    @Test
    fun aJUnitTimeoutInsideTheWatchdog_failsWithJUnitsMessage() {
        val sleeps = object : Statement() {
            override fun evaluate() = Thread.sleep(60_000)
        }
        val junitTimeout = FailOnTimeout.builder().withTimeout(1, TimeUnit.SECONDS).build(sleeps)
        val started = System.nanoTime()
        val failure = try {
            TestWatchdog(boundMillis = 10_000)
                .apply(junitTimeout, Description.createTestDescription(RoomTestDbTest::class.java, "junit")).evaluate()
            null
        } catch (t: Throwable) {
            t
        }
        val elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)

        assertEquals(TestTimedOutException::class.java, failure?.javaClass)
        assertFalse("not the watchdog's message: ${failure!!.message}", failure.message!!.contains("watchdog"))
        assertTrue("JUnit's 1 s bound, not the watchdog's 10 s: $elapsedMillis ms", elapsedMillis < 10_000)
    }

    /**
     * A statement that takes `CoopPlayers.lockFor(farmId)` of a farm it inserted and never releases it fails at teardown
     * naming that lock, and the database is closed anyway.
     */
    @Test
    fun aLockLeftHeld_failsTheTestThatLeftIt() {
        val rule = RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)
        var held: Mutex? = null
        try {
            val failure = runRule(rule) { db ->
                held = CoopPlayers.lockFor(db.insertFarm()).also { it.lockNow() }
            }

            assertTrue("fails naming the lock: ${failure?.message}", failure?.message.orEmpty().contains("`CoopPlayers.lockFor(1)` still held at teardown"))
            assertFalse("the database is closed anyway", rule.db.isOpen)
        } finally {
            held?.releaseIfHeld()
        }
    }

    /** A lock released 1 s after the statement ends (inside the 5 s wait) passes. */
    @Test
    fun aLockReleasedWithinTheWait_passes() {
        val rule = RoomTestDb(knownHeldLocks = emptyList())
        var held: Mutex? = null
        var releaser: Thread? = null
        try {
            val failure = runRule(rule) { db ->
                val lock = CoopPlayers.lockFor(db.insertFarm()).also { it.lockNow() }
                held = lock
                releaser = Thread {
                    Thread.sleep(1_000)
                    lock.unlock()
                }.apply { start() }
            }

            assertEquals(null, failure)
            assertFalse("released by its holder, not by the check", held!!.isLocked)
        } finally {
            releaser?.join()
            held?.releaseIfHeld()
        }
    }

    /**
     * A held `CraftingProgress` lock and a held `PerfectionListModels.toggleLock` each fail. Every map in Scope is
     * checked: each lock taken through its own store's `lockFor` (not through the check's list) for a stored farm, a
     * deleted farm, the host, a roster player and a `tracker_progress` player is named at teardown, and each map lock
     * is then out of its map.
     */
    @Test
    fun everyProcessLockIsChecked() {
        val globals = listOf("CraftingProgress.lock" to CraftingProgress.lock, "PerfectionListModels.toggleLock" to PerfectionListModels.toggleLock)
        for ((name, lock) in globals) {
            try {
                val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { lock.lockNow() }

                assertTrue("$name fails: ${failure?.message}", failure?.message.orEmpty().contains("`$name` still held at teardown"))
                assertFalse("$name is unlocked for the next test", lock.isLocked)
            } finally {
                lock.releaseIfHeld()
            }
        }

        val farms = listOf(1L, 2L)
        val players = listOf("", "P2", "P3")
        val held = buildMap {
            for (farm in farms) {
                put("TodoStore.lockFor($farm, \"todo\")", TodoStore.lockFor(farm, TodoStore.DOMAIN))
                put("TodoStore.lockFor($farm, \"note\")", TodoStore.lockFor(farm, NotesStore.DOMAIN))
                put("CoopPlayers.lockFor($farm)", CoopPlayers.lockFor(farm))
                put("FarmSettingsModel.addLockFor($farm)", FarmSettingsModel.addLockFor(farm))
                put("PlantingsStore.lockFor($farm)", PlantingsStore.lockFor(farm))
                put("AnimalRosterStore.lockFor($farm)", AnimalRosterStore.lockFor(farm))
                for (player in players) {
                    put("SkillsProgress.lockFor($farm, \"$player\")", SkillsProgress.lockFor(farm, player))
                    put("EquipmentScreenSource.lockFor($farm, \"$player\")", EquipmentScreenSource.lockFor(farm, player))
                    put("EradicationProgress.lockFor($farm, \"$player\")", EradicationProgress.lockFor(farm, player))
                    put("BuildingsProgress.lockFor($farm, \"$player\")", BuildingsProgress.lockFor(farm, player))
                }
            }
        }
        try {
            val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
                val first = db.insertFarm("A")
                val second = db.insertFarm("B")
                db.db.getFarmDao().deleteFarm(Farm("B", FarmType.Standard, id = second))
                val sql = db.db.openHelper.writableDatabase
                sql.execSQL("INSERT INTO tracker_progress (farmId, domain, entityId, completed, textValue, playerId, uuid) VALUES ($first, '${CoopRoster.DOMAIN}', 'P2', 0, '{}', '', 'u1')")
                sql.execSQL("INSERT INTO tracker_progress (farmId, domain, entityId, completed, playerId, uuid) VALUES ($first, 'skills', 'farming', 1, 'P3', 'u2')")
                held.values.forEach { it.lockNow() }
            }

            val message = failure?.message.orEmpty()
            assertEquals("the case names ${held.size} locks", 36, held.size)
            held.keys.forEach { label -> assertTrue("$label is named: $message", message.contains("`$label` still held at teardown")) }
            assertTrue("each map lock left its map", CoopPlayers.lockFor(2) !== held.getValue("CoopPlayers.lockFor(2)"))
            assertTrue("each map lock left its map", BuildingsProgress.lockFor(1, "P3") !== held.getValue("BuildingsProgress.lockFor(1, \"P3\")"))
        } finally {
            held.values.forEach { it.releaseIfHeld() }
        }
    }

    /**
     * A statement named by a test-only entry passes with its named lock and key held and prints the entry's BACKLOG row;
     * it still fails when a second, unlisted lock is held too, or the same lock under another key (and then reports the
     * entry as stale). An entry for another test never applies.
     */
    @Test
    fun anAllowListedLock_passesAndOnlyThatLock() {
        val entry = KnownHeldLock("RoomTestDbTest", "leaks", "CoopPlayers.lockFor", "1", "15.99")
        fun rule() = RoomTestDb(knownHeldLocks = listOf(entry), lockWaitMillis = SHORT_WAIT)
        val held = mutableListOf<Mutex>()
        try {
            var failure: Throwable? = null
            val listedErr = captureErr {
                failure = runRule(rule()) { db -> held += CoopPlayers.lockFor(db.insertFarm()).also { it.lockNow() } }
            }
            assertEquals(null, failure)
            assertTrue("prints the entry's row: $listedErr", listedErr.contains("`CoopPlayers.lockFor(1)` still held at teardown, allow-listed for RoomTestDbTest.leaks (BACKLOG 15.99)"))
            assertFalse("a held listed lock is not stale: $listedErr", listedErr.contains("stale"))

            captureErr {
                failure = runRule(rule()) { db ->
                    val farm = db.insertFarm()
                    held += CoopPlayers.lockFor(farm).also { it.lockNow() }
                    held += PlantingsStore.lockFor(farm).also { it.lockNow() }
                }
            }
            val message = failure?.message.orEmpty()
            assertTrue("the unlisted lock fails: $message", message.contains("`PlantingsStore.lockFor(1)` still held at teardown"))
            assertFalse("the listed one does not: $message", message.contains("CoopPlayers"))

            val staleErr = captureErr {
                failure = runRule(rule()) { db ->
                    db.insertFarm("A")
                    held += CoopPlayers.lockFor(db.insertFarm("B")).also { it.lockNow() }
                }
            }
            assertTrue("another key fails: ${failure?.message}", failure?.message.orEmpty().contains("`CoopPlayers.lockFor(2)` still held at teardown"))
            assertTrue("the free entry is stale: $staleErr", staleErr.contains("stale allow-list entry for RoomTestDbTest.leaks: `CoopPlayers.lockFor(1)`"))

            failure = runRule(rule(), name = "anotherTest") { db -> held += CoopPlayers.lockFor(db.insertFarm()).also { it.lockNow() } }
            assertTrue("another test is not listed: ${failure?.message}", failure?.message.orEmpty().contains("`CoopPlayers.lockFor(1)` still held at teardown"))
        } finally {
            held.forEach { it.releaseIfHeld() }
        }
    }

    /**
     * Two rules in sequence: the first leaves `CoopPlayers.lockFor(1)` held (allow-listed: it passes; unlisted: it
     * fails), and the second still takes `CoopPlayers.lockFor(1)` within 1 s and passes.
     */
    @Test
    fun aHeldLockIsReleasedForTheNextTest() {
        val entry = KnownHeldLock(RoomTestDbTest::class.java.name, "leaks", "CoopPlayers.lockFor", "1", "15.99")
        for (listed in listOf(true, false)) {
            var held: Mutex? = null
            try {
                var first: Throwable? = null
                captureErr {
                    first = runRule(RoomTestDb(knownHeldLocks = if (listed) listOf(entry) else emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
                        held = CoopPlayers.lockFor(db.insertFarm()).also { it.lockNow() }
                    }
                }
                if (listed) assertEquals(null, first) else assertTrue("unlisted fails: ${first?.message}", first != null)

                val second = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
                    val lock = CoopPlayers.lockFor(db.insertFarm())
                    runBlocking { withTimeout(1_000) { lock.lock() } }
                    lock.unlock()
                }
                assertEquals("listed = $listed: the next test takes the lock", null, second)
            } finally {
                held?.releaseIfHeld()
            }
        }
    }

    /**
     * Every [RoomTestDb.KNOWN_HELD_LOCKS] entry has a `backlogRow` like `15.4` that is a row of
     * `docs/sprints/BACKLOG.md`; the rule's own check rejects a blank row, a malformed one and one BACKLOG lacks.
     */
    @Test
    fun everyAllowListEntryNamesABacklogRow() {
        val backlog = listOf(File("../docs/sprints/BACKLOG.md"), File("docs/sprints/BACKLOG.md")).first { it.isFile }.readText()

        assertEquals(emptyList<String>(), backlogRowProblems(RoomTestDb.KNOWN_HELD_LOCKS, backlog))
        fun entry(row: String) = KnownHeldLock("T", "m", "CoopPlayers.lockFor", "1", row)
        val madeUp = "| # | Item |\n|---|---|\n| 42.7 | a held lock |\n"
        assertEquals(emptyList<String>(), backlogRowProblems(listOf(entry("42.7")), madeUp))
        assertEquals(3, backlogRowProblems(listOf(entry(" "), entry("42"), entry("42.8")), madeUp).size)
    }

    /**
     * Teardown is bounded when a transaction is left open on Room's thread: the drain times out, the key read times out
     * on Room's held connection (named in the failure), every locked map entry is still checked and released, and the
     * rule ends within the drain bound + the key read's 2 s floor + the wait + a margin.
     */
    @Test
    fun aTransactionLeftOpen_teardownStillEndsAndChecksTheMaps() {
        val latch = CountDownLatch(1)
        val rule = RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT, drainTimeoutMillis = 500)
        var held: Mutex? = null
        var skills: Mutex? = null
        try {
            var teardownStarted = 0L
            val failure = runRule(rule) { db ->
                held = CoopPlayers.lockFor(db.insertFarm()).also { it.lockNow() }
                skills = SkillsProgress.lockFor(1, "").also { it.lockNow() }
                CraftingProgress.lock.lockNow()
                // runCatching: the transaction's end throws once teardown has closed the database under it.
                db.io.asExecutor().execute { runCatching { db.db.runInTransaction(Runnable { latch.await(60, TimeUnit.SECONDS) }) } }
                Thread.sleep(100) // the transaction has begun on Room's thread
                teardownStarted = System.nanoTime()
            }
            val teardownMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - teardownStarted)

            assertTrue("teardown ends within 500 + 2,000 + 300 ms + a 1.7 s margin: $teardownMillis ms", teardownMillis < 4_500)
            val messages = failure.allMessages()
            assertTrue("the drain timed out: $messages", failure is TimeoutException)
            assertTrue("names the busy thread: $messages", messages.contains("Room's thread still busy after 500 ms"))
            assertTrue("names the held connection: $messages", messages.contains("Room's connection is held"))
            assertTrue("checks the maps anyway: $messages", messages.contains("`CoopPlayers.lockFor(1)` still held at teardown"))
            assertTrue("a pair-keyed map too: $messages", messages.contains("`SkillsProgress.lockFor(1, \"\")` still held at teardown"))
            assertTrue("and the global locks: $messages", messages.contains("`CraftingProgress.lock` still held at teardown"))
            assertTrue("and releases the lock", CoopPlayers.lockFor(1) !== held)
            assertTrue("and the pair-keyed one", SkillsProgress.lockFor(1, "") !== skills)
            assertFalse("and the global one", CraftingProgress.lock.isLocked)
        } finally {
            latch.countDown()
            held?.releaseIfHeld()
            skills?.releaseIfHeld()
            CraftingProgress.lock.releaseIfHeld()
        }
    }

    /** A lock held by a coroutine in the rule's own scope is freed by the scope's cancellation, before the check. */
    @Test
    fun aLockHeldInTheRulesScope_isFreedByTheCancel() {
        val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
            val lock = CoopPlayers.lockFor(db.insertFarm())
            db.scope().launch { lock.withLock { awaitCancellation() } }
            assertTrue("the coroutine holds it", lock.isLocked)
        }

        assertEquals(null, failure)
    }

    /** The host's player id is always checked: `SkillsProgress.lockFor(1, "")` held with no tracker rows fails. */
    @Test
    fun theHostsLock_isCheckedWithNoTrackerRows() {
        var held: Mutex? = null
        try {
            val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
                held = SkillsProgress.lockFor(db.insertFarm(), "").also { it.lockNow() }
            }

            assertTrue("names the host's lock: ${failure?.message}", failure?.message.orEmpty().contains("`SkillsProgress.lockFor(1, \"\")` still held at teardown"))
        } finally {
            held?.releaseIfHeld()
        }
    }

    /**
     * ASV-535: the checklist sources' process-wide locks are checked. A test body that leaves `QuestsSource.lockFor(farm)`
     * held fails at teardown naming it, and so do the Raccoon, Fish Ponds and Secret Notes sources' locks of that farm
     * (the notes' for the host); each is then out of its map.
     */
    @Test
    fun aHeldChecklistSourceLock_failsTheTest() {
        val held = mutableMapOf<String, Mutex>()
        var farm = 0L
        try {
            val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
                farm = db.insertFarm()
                held["QuestsSource.lockFor($farm)"] = QuestsSource.lockFor(farm)
                held["RaccoonSource.lockFor($farm)"] = RaccoonSource.lockFor(farm)
                held["FishPondSource.lockFor($farm)"] = FishPondSource.lockFor(farm)
                held["SecretNotesSource.lockFor($farm, \"\")"] = SecretNotesSource.lockFor(farm, "")
                held.values.forEach { it.lockNow() }
            }

            val message = failure?.message.orEmpty()
            held.keys.forEach { label -> assertTrue("$label is named: $message", message.contains("`$label` still held at teardown")) }
            val now = mapOf(
                "QuestsSource.lockFor($farm)" to QuestsSource.lockFor(farm),
                "RaccoonSource.lockFor($farm)" to RaccoonSource.lockFor(farm),
                "FishPondSource.lockFor($farm)" to FishPondSource.lockFor(farm),
                "SecretNotesSource.lockFor($farm, \"\")" to SecretNotesSource.lockFor(farm, ""),
            )
            held.forEach { (label, lock) -> assertTrue("$label left its map", now.getValue(label) !== lock) }
        } finally {
            held.values.forEach { it.releaseIfHeld() }
        }
    }

    /** A lock map declared by its interface, as a store may. */
    private class InterfaceTypedLocks {
        companion object {
            @JvmStatic
            val locks: MutableMap<Long, Mutex> = ConcurrentHashMap()
        }
    }

    /** ASV-693 18.2.1: a held lock of a `MutableMap`-typed lock map is named and leaves its map. */
    @Test
    fun aHeldLockInAMutableMapTypedLockMap_isReportedAndReleased() {
        val lock = Mutex()
        lock.lockNow()
        InterfaceTypedLocks.locks[7L] = lock
        try {
            val rule = RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT, extraLocks = {
                listOf(RoomTestDb.mapLock("InterfaceTypedLocks.lockFor", InterfaceTypedLocks::class.java, 7L, lock))
            })
            val message = runRule(rule) {}?.message.orEmpty()

            assertTrue(message, message.contains("`InterfaceTypedLocks.lockFor(7)` still held at teardown"))
            assertFalse(message, message.contains("could not be released"))
            assertTrue("$message", InterfaceTypedLocks.locks.isEmpty())
        } finally {
            InterfaceTypedLocks.locks.clear()
        }
    }

    /** S7b-ASV-590: a test body that leaves `MinesProgress.lockFor(farm)` held fails at teardown naming it. */
    @Test
    fun aHeldMinesProgressLock_failsTheTest() = assertHeldCaveLockFails("MinesProgress.lockFor") { MinesProgress.lockFor(it) }

    /** S7b-ASV-590: the same for `MinesPrepChecklist.lockFor(farm)`. */
    @Test
    fun aHeldMinesPrepLock_failsTheTest() = assertHeldCaveLockFails("MinesPrepChecklist.lockFor") { MinesPrepChecklist.lockFor(it) }

    /** S7b-ASV-590: the same for `SkullCavernProgress.lockFor(farm)`. */
    @Test
    fun aHeldSkullCavernLock_failsTheTest() = assertHeldCaveLockFails("SkullCavernProgress.lockFor") { SkullCavernProgress.lockFor(it) }

    /**
     * A statement that takes [lockFor] of a farm it inserted and never releases it fails at teardown naming
     * `name(farm)`, the database is closed anyway, and the lock has left its map (the next `lockFor` is a fresh one).
     * The lock is released in a `finally` (ASV-525).
     */
    private fun assertHeldCaveLockFails(name: String, lockFor: (Long) -> Mutex) {
        val rule = RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)
        var held: Mutex? = null
        var farm = 0L
        try {
            val failure = runRule(rule) { db ->
                farm = db.insertFarm()
                held = lockFor(farm).also { it.lockNow() }
            }

            val label = "$name($farm)"
            assertTrue("fails naming $label: ${failure?.message}", failure?.message.orEmpty().contains("`$label` still held at teardown"))
            assertFalse("the database is closed anyway", rule.db.isOpen)
            assertTrue("$label left its map", lockFor(farm) !== held)
        } finally {
            held?.releaseIfHeld()
        }
    }

    /**
     * ASV-534: a test body that leaves `FriendshipProgress.giftLock` (the one global friendship lock) held fails at
     * teardown naming it, and the lock is unlocked for the next test.
     */
    @Test
    fun aHeldGiftLock_failsTheTest() {
        try {
            val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
                db.insertFarm()
                FriendshipProgress.giftLock.lockNow()
            }

            assertTrue("names the gift lock: ${failure?.message}", failure?.message.orEmpty().contains("`FriendshipProgress.giftLock` still held at teardown"))
            assertFalse("unlocked for the next test", FriendshipProgress.giftLock.isLocked)
        } finally {
            FriendshipProgress.giftLock.releaseIfHeld()
        }
    }

    /**
     * ASV-534: a test body that leaves `FriendshipProgress.lockFor(farm, player)` held fails at teardown naming it, for
     * the host and a farmhand, and so does the villager page's `FriendshipEditorEdits.editLockFor(farm, villager)` (its
     * map walked by farm, no villager list); each is then out of its map.
     */
    @Test
    fun aHeldFriendshipLock_failsTheTest() {
        val held = mutableMapOf<String, Mutex>()
        var farm = 0L
        try {
            val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
                farm = db.insertFarm()
                db.db.openHelper.writableDatabase.execSQL("INSERT INTO tracker_progress (farmId, domain, entityId, completed, playerId, uuid) VALUES ($farm, 'friendshipHearts', 'Abigail', 0, 'P2', 'u1')")
                held["FriendshipProgress.lockFor($farm, \"\")"] = FriendshipProgress.lockFor(farm, "")
                held["FriendshipProgress.lockFor($farm, \"P2\")"] = FriendshipProgress.lockFor(farm, "P2")
                held["FriendshipEditorEdits.editLockFor($farm, \"Abigail\")"] = FriendshipEditorEdits.editLockFor(farm, "Abigail")
                held.values.forEach { it.lockNow() }
            }

            val message = failure?.message.orEmpty()
            held.keys.forEach { label -> assertTrue("$label is named: $message", message.contains("`$label` still held at teardown")) }
            val now = mapOf(
                "FriendshipProgress.lockFor($farm, \"\")" to FriendshipProgress.lockFor(farm, ""),
                "FriendshipProgress.lockFor($farm, \"P2\")" to FriendshipProgress.lockFor(farm, "P2"),
                "FriendshipEditorEdits.editLockFor($farm, \"Abigail\")" to FriendshipEditorEdits.editLockFor(farm, "Abigail"),
            )
            held.forEach { (label, lock) -> assertTrue("$label left its map", now.getValue(label) !== lock) }
        } finally {
            held.values.forEach { it.releaseIfHeld() }
        }
    }

    /**
     * ASV-534: when the key read fails (a transaction left open), the fallback still names a held villager-page editor
     * lock of a farm other than the probe farm 0, and takes it out of its map.
     */
    @Test
    fun aKeyReadFailure_stillNamesAHeldEditorLock() {
        val latch = CountDownLatch(1)
        val rule = RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT, drainTimeoutMillis = 500)
        var held: Mutex? = null
        try {
            val failure = runRule(rule) { db ->
                held = FriendshipEditorEdits.editLockFor(7, "Abigail").also { it.lockNow() }
                // runCatching: the transaction's end throws once teardown has closed the database under it.
                db.io.asExecutor().execute { runCatching { db.db.runInTransaction(Runnable { latch.await(60, TimeUnit.SECONDS) }) } }
                Thread.sleep(100) // the transaction has begun on Room's thread
            }

            val messages = failure.allMessages()
            assertTrue("the key read failed: $messages", messages.contains("could not read the farm and player ids"))
            assertTrue("names the editor lock: $messages", messages.contains("`FriendshipEditorEdits.editLockFor(7, \"Abigail\")` still held at teardown"))
            assertTrue("and takes it out of its map", FriendshipEditorEdits.editLockFor(7, "Abigail") !== held)
        } finally {
            latch.countDown()
            held?.releaseIfHeld()
        }
    }

    /** A farm id only `tracker_progress` records (no `Farm` row) is checked too. */
    @Test
    fun aFarmOnlyTrackerRowsRecord_isChecked() {
        var held: Mutex? = null
        try {
            val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT)) { db ->
                db.db.openHelper.writableDatabase.execSQL("INSERT INTO tracker_progress (farmId, domain, entityId, completed, playerId, uuid) VALUES (9, 'skills', 'farming', 1, '', 'u9')")
                held = CoopPlayers.lockFor(9).also { it.lockNow() }
            }

            assertTrue("names farm 9's lock: ${failure?.message}", failure?.message.orEmpty().contains("`CoopPlayers.lockFor(9)` still held at teardown"))
        } finally {
            held?.releaseIfHeld()
        }
    }

    /** A lock released by a main-thread post 200 ms after the test ends passes: the wait idles the main looper. */
    @Test
    fun aLockReleasedOnTheMainThread_passes() {
        var held: Mutex? = null
        var poster: Thread? = null
        try {
            val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = 1_500)) { db ->
                val lock = CoopPlayers.lockFor(db.insertFarm()).also { it.lockNow() }
                held = lock
                poster = Thread {
                    Thread.sleep(200)
                    Handler(Looper.getMainLooper()).post { lock.unlock() }
                }.apply { start() }
            }

            assertEquals(null, failure)
            assertFalse("released by the post, not by the check", held!!.isLocked)
        } finally {
            poster?.join()
            held?.releaseIfHeld()
        }
    }

    /** A failed drain with a lock held reports both, and the lock is still released. */
    @Test
    fun aFailedDrainWithALockHeld_reportsBothAndReleases() {
        val latch = CountDownLatch(1)
        var held: Mutex? = null
        try {
            val failure = runRule(RoomTestDb(knownHeldLocks = emptyList(), lockWaitMillis = SHORT_WAIT, drainTimeoutMillis = 300)) { db ->
                held = CoopPlayers.lockFor(db.insertFarm()).also { it.lockNow() }
                db.io.asExecutor().execute { latch.await(60, TimeUnit.SECONDS) }
            }

            val messages = failure.allMessages()
            assertTrue("the drain's failure: $messages", failure is TimeoutException)
            assertTrue("and the lock's: $messages", messages.contains("`CoopPlayers.lockFor(1)` still held at teardown"))
            assertTrue("the lock is released", CoopPlayers.lockFor(1) !== held)
        } finally {
            latch.countDown()
            held?.releaseIfHeld()
        }
    }

    /** A cancelled scope that never finishes is given up on after the bound, with one stderr line; the test passes. */
    @Test
    fun aScopeThatNeverFinishes_isGivenUpOnWithOneLine() {
        val never = CompletableDeferred<Unit>()
        try {
            var failure: Throwable? = null
            val err = captureErr {
                failure = runRule(RoomTestDb(joinTimeoutMillis = SHORT_WAIT)) { db ->
                    db.scope().launch { withContext(NonCancellable) { never.await() } }
                }
            }

            assertEquals(null, failure)
            assertTrue("says it gave up: $err", err.contains("RoomTestDb: gave up after 300 ms on 1 cancelled scope(s)"))
        } finally {
            never.complete(Unit)
        }
    }

    /** A scope on a test dispatcher nobody else runs finishes its cancellation at teardown, without the give-up. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aTestDispatchersScope_isRunSoItsCancellationFinishes() {
        val dispatcher = StandardTestDispatcher()
        var finished = false
        var failure: Throwable? = null
        val err = captureErr {
            failure = runRule(RoomTestDb(joinTimeoutMillis = SHORT_WAIT)) { db ->
                db.scope(dispatcher).launch {
                    try {
                        awaitCancellation()
                    } finally {
                        finished = true
                    }
                }
                dispatcher.scheduler.runCurrent()
            }
        }

        assertEquals(null, failure)
        assertTrue("the cancelled coroutine ran to its end", finished)
        assertFalse("nothing was given up on: $err", err.contains("gave up"))
    }

    /** A teardown step that throws (here the wait, on a job that cannot be read) does not skip the drain after it. */
    @OptIn(InternalForInheritanceCoroutinesApi::class)
    @Test
    fun aFailedStep_doesNotSkipTheNext() {
        // The delegated context operations would hand out the real job: each answers with this one.
        val unreadable = object : Job by Job() {
            override val isCompleted: Boolean get() = error(UNREADABLE)

            @Suppress("UNCHECKED_CAST")
            override fun <E : CoroutineContext.Element> get(key: CoroutineContext.Key<E>): E? =
                if (key == Job) this as E else null

            override fun <R> fold(initial: R, operation: (R, CoroutineContext.Element) -> R): R = operation(initial, this)

            override fun minusKey(key: CoroutineContext.Key<*>): CoroutineContext =
                if (key == Job) EmptyCoroutineContext else this
        }
        var openWhenItRan = false
        val failure = runRule(RoomTestDb(joinTimeoutMillis = SHORT_WAIT)) { db ->
            db.db.openHelper.writableDatabase
            db.scope(unreadable)
            // Work the drain waits for: skipped, the database is closed before it looks.
            db.io.asExecutor().execute {
                Thread.sleep(500)
                openWhenItRan = db.db.isOpen
            }
        }

        assertEquals("the wait's failure is reported", UNREADABLE, failure?.message)
        assertTrue("the drain still waited for Room's work", openWhenItRan)
    }

    /** [this] and its suppressed throwables' messages, one per line. */
    private fun Throwable?.allMessages(): String =
        if (this == null) "" else (listOf(this) + suppressed).joinToString("\n") { "${it.javaClass.simpleName}: ${it.message}" }

    private fun backlogRowProblems(entries: List<KnownHeldLock>, backlog: String): List<String> = entries.mapNotNull { entry ->
        val row = entry.backlogRow
        when {
            !Regex("""^\d+(\.\d+)+$""").matches(row) -> "${entry.test}: backlogRow `$row` is not a row id"
            backlog.lines().none { it.startsWith("| $row |") } -> "${entry.test}: BACKLOG has no row $row"
            else -> null
        }
    }

    /** Runs [body] as test [name] of this class under [rule] (its own database); returns what it threw. */
    private fun runRule(rule: RoomTestDb, name: String = "leaks", body: (RoomTestDb) -> Unit): Throwable? = try {
        rule.apply(
            object : Statement() {
                override fun evaluate() = body(rule)
            },
            Description.createTestDescription(RoomTestDbTest::class.java, name),
        ).evaluate()
        null
    } catch (t: Throwable) {
        t
    }

    private fun captureErr(block: () -> Unit): String {
        val stderr = ByteArrayOutputStream()
        val originalErr = System.err
        try {
            System.setErr(PrintStream(stderr, true))
            block()
        } finally {
            System.setErr(originalErr)
        }
        return stderr.toString()
    }

    private fun RoomTestDb.insertFarm(name: String = "A"): Long = db.getFarmDao().insertFarm(Farm(name, FarmType.Standard))

    private fun Mutex.lockNow() = check(tryLock()) { "the lock was already held" }

    private fun Mutex.releaseIfHeld() {
        if (isLocked) unlock()
    }

    private companion object {
        /** The leak cases' wait: short, so each costs a fraction of a second; the 1 s release case keeps the 5 s default. */
        const val SHORT_WAIT = 300L

        const val UNREADABLE = "the job cannot be read"
    }
}
