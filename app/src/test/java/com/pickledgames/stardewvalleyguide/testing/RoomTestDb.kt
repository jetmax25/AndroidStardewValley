package com.pickledgames.stardewvalleyguide.testing

import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterStore
import com.pickledgames.stardewvalleyguide.buildings.BuildingsProgress
import com.pickledgames.stardewvalleyguide.caveguide.MinesPrepChecklist
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernProgress
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.equipment.EquipmentScreenSource
import com.pickledgames.stardewvalleyguide.extras.FishPondSource
import com.pickledgames.stardewvalleyguide.extras.RaccoonSource
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsModel
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.goals.GoalStore
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.notes.NotesStore
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListModels
import com.pickledgames.stardewvalleyguide.quests.QuestsSource
import com.pickledgames.stardewvalleyguide.reminders.ReminderRefresher
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesSource
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.ui.villagers.FriendshipEditorEdits
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.widgets.WidgetRefresher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.TestDispatcher
import org.junit.rules.ExternalResource
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf
import java.lang.reflect.Modifier
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

/**
 * ASV-263: a Room in-memory [StardewDatabase] for a Robolectric test, closed only after Room's thread has no work left.
 *
 * The rule owns the database, Room's thread and the scopes from [scope], and stops all three; the screen is the
 * Compose rule's, which disposes it first. A view model built
 * directly (not through a `ViewModelStore`) keeps its `viewModelScope`, so its collectors are still alive at teardown;
 * the drain is what makes that safe: every query they handed Room has run before the database closes, and a query
 * handed after the thread stops is dropped instead of reaching a closed database (ASV-266).
 *
 * Closing the database in `@After` while a collector still ran (a Compose screen, or a model's `stateIn` / `shareIn`
 * scope) failed a later test with "connection pool has been closed", "Database is closed" (from
 * `TrackerProgressDao.observeDomain`) or `UncaughtExceptionsBeforeTest`. So Room's queries and transactions run on one
 * thread this rule owns (the villager tests drained their own by hand until ASV-336 moved them here), and teardown is:
 *
 * 1. the Compose rule disposes the screen (this rule is the outermost one, [ORDER], so it closes after that);
 * 2. every scope from [scope] is cancelled, then waited for (at most [JOIN_TIMEOUT_MILLIS]): a coroutine on another
 *    thread that was past its last cancellation check when it was cancelled must finish while the database is still open,
 *    or it throws "Database is closed", which a later test reports as `UncaughtExceptionsBeforeTest` (ASV-631);
 * 3. Room's thread is drained, idling the main looper between passes, until nothing new was handed to it
 *    (at most [MAX_DRAIN_PASSES] passes, so a test that keeps feeding Room fails instead of hanging);
 * 4. the process-wide lock check (ASV-525, below);
 * 5. the database closes and the thread stops.
 *
 * Each step runs even when an earlier one failed.
 *
 * Use it as `@get:Rule(order = RoomTestDb.ORDER) val room = RoomTestDb()`, then `room.db`. Pass [io] to a `FarmStore`
 * whose writes should be waited for too, and build model scopes with [scope].
 *
 * ASV-531: the test and every inner rule run under [watchdog] ([TestWatchdog], on the test's own thread), so a hung
 * database test fails with every thread's stack instead of hanging the build; the teardown above runs after it.
 *
 * ASV-525, the lock check: every process-wide store lock ([processLocks]) keyed by what this database holds (the farm
 * ids, the player ids) must be free at teardown. It waits up to [lockWaitMillis] for them, idling the main looper and
 * Room's thread between polls, then fails the test naming each lock still held ("`CoopPlayers.lockFor(3)` still held at
 * teardown"), unless [knownHeldLocks] lists that test, lock and key (one stderr line with its BACKLOG row). Either way it
 * then releases every lock still held: a map lock is removed from its map, so the next test's `lockFor` makes a fresh
 * one; a global lock is `unlock()`ed (`withLock` locks with a null owner). The maps are JVM-wide and farm ids restart
 * at 1 in every database, so a lock left held would deadlock the next test on that key. A map lock's holder, if it ever
 * resumes, unlocks its own (still locked, now unmapped) lock and does not throw. Risk, for the global locks only:
 * their holder, if it ever resumes, unlocks a lock the check already unlocked and throws `IllegalStateException` in its
 * own scope; the scopes are cancelled before the check, so it normally never resumes, and a throw there is that test's
 * defect, already reported.
 *
 * The keys are read on a daemon thread bounded by [lockWaitMillis] (at least 2 s): a transaction left open (after a drain timeout)
 * holds the in-memory database's only connection, and the pool's wait ignores interrupts. When the read times out or
 * fails, the check names that and checks every locked entry of every lock map instead ([lockedMapEntries]).
 */
class RoomTestDb(
    private val watchdog: TestWatchdog = TestWatchdog(),
    private val knownHeldLocks: List<KnownHeldLock> = KNOWN_HELD_LOCKS,
    private val lockWaitMillis: Long = LOCK_WAIT_MILLIS,
    private val drainTimeoutMillis: Long = DRAIN_TIMEOUT_MILLIS,
    private val joinTimeoutMillis: Long = JOIN_TIMEOUT_MILLIS,
    private val extraLocks: () -> List<ProcessLock> = { emptyList() },
) : TestRule {

    private val roomThread: ExecutorService = Executors.newSingleThreadExecutor { task ->
        Thread(task, "room-test-db").apply { isDaemon = true }
    }
    private val handed = AtomicInteger(0)
    private val executor = Executor { task ->
        handed.incrementAndGet()
        try {
            roomThread.execute(task)
        } catch (_: RejectedExecutionException) {
            // Handed after teardown: the database is closed, nothing may run against it.
        }
    }
    private val scopes = CopyOnWriteArrayList<CoroutineScope>()
    private var test: Description? = null

    val db: StardewDatabase =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(executor)
            .setTransactionExecutor(executor)
            .build()

    /** Room's thread as a dispatcher, for a `FarmStore`'s writes, so teardown waits for them too. */
    val io: CoroutineDispatcher = executor.asCoroutineDispatcher()

    /** A scope for a model under test; cancelled before the database closes. */
    fun scope(context: CoroutineContext = Dispatchers.Unconfined): CoroutineScope =
        CoroutineScope(SupervisorJob() + context).also { scopes += it }

    /** The teardown, as the `ExternalResource` this rule was until ASV-531 (its error handling included). */
    private val resource = object : ExternalResource() {
        override fun after() = this@RoomTestDb.after()
    }

    /** The test (and every inner rule) under [watchdog]; then the teardown, outside it. */
    override fun apply(base: Statement, description: Description): Statement {
        test = description
        return resource.apply(watchdog.apply(base, description), description)
    }

    private fun after() {
        var failure: Throwable? = null
        // Each step in its own try: a step that throws never skips the ones after it, and the first failure is thrown.
        fun step(block: () -> Unit) {
            try {
                block()
            } catch (t: Throwable) {
                failure?.addSuppressed(t) ?: run { failure = t }
            }
        }
        step { scopes.forEach { it.cancel() } }
        step { awaitScopes() }
        step { drain() }
        // Even after a failed drain: a lock left held would deadlock the next test on its key.
        step { checkProcessLocks() }
        step { db.close() }
        step { roomThread.shutdown() }
        failure?.let { throw it }
    }

    /**
     * ASV-631: waits for the cancelled [scopes] to finish, idling the main looper and running a test dispatcher's due
     * work. Gives up without failing after [joinTimeoutMillis], with one stderr line: a coroutine nobody resumes never
     * completes.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun awaitScopes() {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(joinTimeoutMillis)
        fun running() = scopes.filter { it.coroutineContext[Job]?.isCompleted == false }
        var left = running()
        while (left.isNotEmpty() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            left.forEach { (it.coroutineContext[ContinuationInterceptor] as? TestDispatcher)?.scheduler?.runCurrent() }
            Thread.sleep(LOCK_POLL_MILLIS)
            left = running()
        }
        if (left.isNotEmpty()) {
            System.err.println("RoomTestDb: gave up after $joinTimeoutMillis ms on ${left.size} cancelled scope(s) still running in ${test?.displayName}")
        }
    }

    private fun drain() {
        var passes = 0
        do {
            check(++passes <= MAX_DRAIN_PASSES) { "Room was still being handed work after $MAX_DRAIN_PASSES drains" }
            val before = handed.get()
            try {
                roomThread.submit {}.get(drainTimeoutMillis, TimeUnit.MILLISECONDS)
            } catch (e: TimeoutException) {
                throw TimeoutException("Room's thread still busy after $drainTimeoutMillis ms").apply { initCause(e) }
            }
            shadowOf(Looper.getMainLooper()).idle()
        } while (handed.get() != before)
    }

    /** ASV-525: waits for, reports and then releases every process-wide lock this database's keys name. */
    private fun checkProcessLocks() {
        val problems = mutableListOf<String>()
        var held = emptyList<ProcessLock>()
        try {
            val (keys, unread) = readKeys()
            val locks = extraLocks() + if (keys != null) {
                processLocks(keys.first, keys.second)
            } else {
                problems += "the lock check could not read the farm and player ids: $unread; every locked map entry is checked instead"
                processLocks(emptySet(), emptySet()) + lockedMapEntries()
            }
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(lockWaitMillis)
            held = locks.filter { it.mutex.isLocked }
            while (held.isNotEmpty() && System.nanoTime() < deadline) {
                Thread.sleep(LOCK_POLL_MILLIS)
                settle()
                held = held.filter { it.mutex.isLocked }
            }

            val entries = knownHeldLocks.filter { it.names(test) }
            for (lock in held) {
                val entry = entries.firstOrNull { it.matches(lock) }
                if (entry == null) {
                    problems += "`${lock.label}` still held at teardown"
                } else {
                    System.err.println("RoomTestDb: `${lock.label}` still held at teardown, allow-listed for ${entry.test} (BACKLOG ${entry.backlogRow})")
                }
            }
            entries.filter { entry -> held.none { entry.matches(it) } }.forEach { entry ->
                System.err.println("RoomTestDb: stale allow-list entry for ${entry.test}: `${entry.label}` was free at teardown; remove it (BACKLOG ${entry.backlogRow})")
            }
        } finally {
            // Released after reporting (or after the wait threw), listed or not, so the next test on the same key never
            // inherits it.
            for (lock in held) {
                runCatching { lock.release() }.onFailure { problems += "`${lock.label}` could not be released: $it" }
            }
        }
        if (problems.isNotEmpty()) {
            throw AssertionError(problems.joinToString("\n", prefix = "RoomTestDb: a process-wide lock check failed (ASV-525):\n"))
        }
    }

    /** One poll's settling: Room's queued work runs and the main looper idles, so a write that releases there can finish. */
    private fun settle() {
        try {
            roomThread.submit {}.get(LOCK_POLL_MILLIS, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            // Still busy (or stopped): the next poll tries again; the wait's deadline bounds it.
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    /**
     * The farm and player ids, read on a daemon thread within [lockWaitMillis] (at least [MIN_KEY_READ_MILLIS]), and
     * null; or null and why they could not be read. On a timeout (Room's only connection held by an open transaction)
     * the reader stays blocked until `db.close()` wakes it, and then exits.
     */
    private fun readKeys(): Pair<Pair<Set<Long>, Set<String>>?, String?> {
        val reader = Executors.newSingleThreadExecutor { task -> Thread(task, "room-test-db-lock-keys").apply { isDaemon = true } }
        return try {
            reader.submit<Pair<Set<Long>, Set<String>>> { farmIds() to playerIds() }
                .get(maxOf(lockWaitMillis, MIN_KEY_READ_MILLIS), TimeUnit.MILLISECONDS) to null
        } catch (_: TimeoutException) {
            null to "Room's connection is held (a transaction left open?)"
        } catch (e: ExecutionException) {
            null to "${e.cause}"
        } catch (e: Exception) {
            null to "$e"
        } finally {
            reader.shutdown()
        }
    }

    /**
     * Every farm the test ever inserted: `1..seq` from `sqlite_sequence` (deleted farms included), the `Farm` ids, and
     * every `farmId` of `tracker_progress` (rows written for a farm with no `Farm` row). A database the test never opened
     * holds none.
     */
    private fun farmIds(): Set<Long> {
        if (!db.isOpen) return emptySet()
        val sqlite = db.openHelper.readableDatabase
        val seq = sqlite.query("SELECT seq FROM sqlite_sequence WHERE name = 'Farm'").use { if (it.moveToFirst()) it.getLong(0) else null }
        val sql = "SELECT id FROM Farm UNION SELECT DISTINCT farmId FROM tracker_progress"
        val rows = sqlite.query(sql).use { cursor -> buildSet { while (cursor.moveToNext()) add(cursor.getLong(0)) } }
        return if (seq != null && seq <= MAX_SEQUENCE_FARMS) (1..seq).toSet() + rows else rows
    }

    /** The host, every `playerId` of `tracker_progress` and every roster entity id. */
    private fun playerIds(): Set<String> {
        if (!db.isOpen) return setOf(ProgressScope.HOST)
        val sqlite = db.openHelper.readableDatabase
        val sql = "SELECT DISTINCT playerId FROM tracker_progress UNION SELECT DISTINCT entityId FROM tracker_progress WHERE domain = ?"
        return sqlite.query(sql, arrayOf<Any?>(CoopRoster.DOMAIN)).use { cursor ->
            buildSet {
                add(ProgressScope.HOST)
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
        }
    }

    /** One process-wide lock: [name] and [key] as a failure and an allow-list entry name them. */
    class ProcessLock internal constructor(
        val name: String,
        val key: String,
        val mutex: Mutex,
        private val owner: Class<*>?,
        private val mapKey: Any?,
    ) {
        val label: String get() = if (owner == null) name else "$name($key)"

        /** A map lock leaves its map (the next `lockFor` makes a fresh one); a global lock is unlocked (null owner). */
        internal fun release() {
            if (owner == null) {
                if (mutex.isLocked) mutex.unlock()
                return
            }
            val removed = lockMaps(owner).any { it.remove(mapKey, mutex) }
            check(removed) { "not found in ${owner.simpleName}'s lock map" }
        }

        internal val mapOwner: Class<*>? get() = owner
    }

    /**
     * A test known to leave [lockName] under [key] held at teardown (a recorded defect, [backlogRow] in
     * `docs/sprints/BACKLOG.md`). It matches on the lock's name **and** key, never the name alone; [testClass] is the
     * simple or full class name. The ticket that fixes the test removes its entry.
     */
    data class KnownHeldLock(
        val testClass: String,
        val testMethod: String,
        val lockName: String,
        val key: String,
        val backlogRow: String,
    ) {
        internal val test: String get() = "$testClass.$testMethod"
        internal val label: String get() = if (key.isEmpty()) lockName else "$lockName($key)"

        internal fun names(description: Description?): Boolean = description != null &&
            description.methodName == testMethod &&
            (description.className == testClass || description.className.substringAfterLast('.') == testClass)

        internal fun matches(lock: ProcessLock): Boolean = lock.name == lockName && lock.key == key
    }

    companion object {
        /** Outermost rule order, so the Compose rule (default order) disposes the screen before the database closes. */
        const val ORDER = Int.MIN_VALUE
        const val MAX_DRAIN_PASSES = 50
        /** How long one drain pass waits for Room's thread. */
        const val DRAIN_TIMEOUT_MILLIS = 30_000L

        /** How long teardown waits for the cancelled scopes to finish (ASV-631). */
        const val JOIN_TIMEOUT_MILLIS = 5_000L

        /** How long teardown waits for every process-wide lock to be free (ASV-525). */
        const val LOCK_WAIT_MILLIS = 5_000L
        private const val LOCK_POLL_MILLIS = 20L

        /** The key read's floor, so a short [lockWaitMillis] (the leak cases' 300 ms) never times out a healthy read. */
        private const val MIN_KEY_READ_MILLIS = 2_000L

        /** Past this `sqlite_sequence` value only the farms still stored are checked (a test that set a huge id). */
        private const val MAX_SEQUENCE_FARMS = 1_000L

        /**
         * ASV-525's declared allow-list: tests known to leave a process-wide lock held at teardown, one BACKLOG row
         * each (section 15). Grown only from ASV-525's full-suite runs; the ticket that fixes a test drops its entry.
         */
        val KNOWN_HELD_LOCKS: List<KnownHeldLock> = listOf()

        /**
         * Every process-wide lock the check reads, for farms [farmIds] and players [playerIds], through each store's
         * own `lockFor` (a key never used gets a fresh, unheld lock, which passes). One line per lock: ASV-535 added the
         * Quests, Raccoon, Fish Ponds and Secret Notes sources'; ASV-534 the friendship locks; S7b-ASV-590 the Cave
         * Guide's three (Mines progress, Mines prep, Skull Cavern). The villager page's editor map is keyed by farm and
         * villager, and no villager list is read, so for it the check walks the map's own entries and takes those of
         * [farmIds].
         */
        internal fun processLocks(farmIds: Collection<Long>, playerIds: Collection<String>): List<ProcessLock> = buildList {
            for (farm in farmIds) {
                add(mapLock("TodoStore.lockFor", TodoStore::class.java, farm to TodoStore.DOMAIN, TodoStore.lockFor(farm, TodoStore.DOMAIN)))
                add(mapLock("TodoStore.lockFor", TodoStore::class.java, farm to NotesStore.DOMAIN, TodoStore.lockFor(farm, NotesStore.DOMAIN)))
                add(mapLock("CoopPlayers.lockFor", CoopPlayers::class.java, farm, CoopPlayers.lockFor(farm)))
                add(mapLock("GoalStore.lockFor", GoalStore::class.java, farm, GoalStore.lockFor(farm)))
                add(mapLock("FarmSettingsModel.addLockFor", FarmSettingsModel::class.java, farm, FarmSettingsModel.addLockFor(farm)))
                add(mapLock("PlantingsStore.lockFor", PlantingsStore::class.java, farm, PlantingsStore.lockFor(farm)))
                add(mapLock("AnimalRosterStore.lockFor", AnimalRosterStore::class.java, farm, AnimalRosterStore.lockFor(farm)))
                add(mapLock("QuestsSource.lockFor", QuestsSource::class.java, farm, QuestsSource.lockFor(farm)))
                add(mapLock("RaccoonSource.lockFor", RaccoonSource::class.java, farm, RaccoonSource.lockFor(farm)))
                add(mapLock("FishPondSource.lockFor", FishPondSource::class.java, farm, FishPondSource.lockFor(farm)))
                add(mapLock("MinesProgress.lockFor", MinesProgress::class.java, farm, MinesProgress.lockFor(farm)))
                add(mapLock("MinesPrepChecklist.lockFor", MinesPrepChecklist::class.java, farm, MinesPrepChecklist.lockFor(farm)))
                add(mapLock("SkullCavernProgress.lockFor", SkullCavernProgress::class.java, farm, SkullCavernProgress.lockFor(farm)))
                for ((key, lock) in FriendshipEditorEdits.editLocks) {
                    if (key.first == farm) add(mapLock(EDITOR_LOCK, FriendshipEditorEdits::class.java, key, lock))
                }
                for (player in playerIds) {
                    val key = farm to player
                    add(mapLock("SkillsProgress.lockFor", SkillsProgress::class.java, key, SkillsProgress.lockFor(farm, player)))
                    add(mapLock("EquipmentScreenSource.lockFor", EquipmentScreenSource::class.java, key, EquipmentScreenSource.lockFor(farm, player)))
                    add(mapLock("EradicationProgress.lockFor", EradicationProgress::class.java, key, EradicationProgress.lockFor(farm, player)))
                    add(mapLock("BuildingsProgress.lockFor", BuildingsProgress::class.java, key, BuildingsProgress.lockFor(farm, player)))
                    add(mapLock("SecretNotesSource.lockFor", SecretNotesSource::class.java, key, SecretNotesSource.lockFor(farm, player)))
                    add(mapLock("FriendshipProgress.lockFor", FriendshipProgress::class.java, key, FriendshipProgress.lockFor(farm, player)))
                }
            }
            add(ProcessLock("ReminderRefresher.lock", "", ReminderRefresher.lock, owner = null, mapKey = null))
            add(ProcessLock("CraftingProgress.lock", "", CraftingProgress.lock, owner = null, mapKey = null))
            add(ProcessLock("PerfectionListModels.toggleLock", "", PerfectionListModels.toggleLock, owner = null, mapKey = null))
            add(ProcessLock("FriendshipProgress.giftLock", "", FriendshipProgress.giftLock, owner = null, mapKey = null))
            add(ProcessLock("WidgetRefresher.lock", "", WidgetRefresher.lock, owner = null, mapKey = null))
        }

        /** The villager page's editor lock map's name in a failure (`FriendshipEditorEdits.editLockFor(1, "Abigail")`). */
        private const val EDITOR_LOCK = "FriendshipEditorEdits.editLockFor"

        /**
         * [owner]'s static lock maps (a companion's `private val locks` compiles to a static field of the class),
         * declared as a `ConcurrentHashMap` or as any map type over one.
         */
        private fun lockMaps(owner: Class<*>): List<MutableMap<Any, Mutex>> = owner.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && Map::class.java.isAssignableFrom(it.type) }
            .mapNotNull { field ->
                field.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                field.get(null) as? MutableMap<Any, Mutex>
            }

        /**
         * The fallback when the keys cannot be read: every locked entry, under any key, of every map [processLocks]
         * names (found through a probe farm 0, whose fresh locks are unheld).
         */
        internal fun lockedMapEntries(): List<ProcessLock> =
            processLocks(listOf(0L), listOf(ProgressScope.HOST))
                .mapNotNull { lock -> lock.mapOwner?.let { lock.name to it } }
                .plus(EDITOR_LOCK to FriendshipEditorEdits::class.java)
                .distinct()
                .flatMap { (name, owner) ->
                    lockMaps(owner).flatMap { map ->
                        map.entries.filter { (it.value as? Mutex)?.isLocked == true }.map { mapLock(name, owner, it.key, it.value) }
                    }
                }

        /** A lock of [owner]'s static lock map under [mapKey]; its key reads as the `lockFor` arguments (`1, "todo"`). */
        internal fun mapLock(name: String, owner: Class<*>, mapKey: Any, mutex: Mutex): ProcessLock {
            val key = when (mapKey) {
                is Pair<*, *> -> "${mapKey.first}, \"${mapKey.second}\""
                else -> mapKey.toString()
            }
            return ProcessLock(name, key, mutex, owner, mapKey)
        }
    }
}
