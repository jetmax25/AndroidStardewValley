package com.pickledgames.stardewvalleyguide.testing

import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import org.junit.rules.ExternalResource
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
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
 * 2. every scope from [scope] is cancelled;
 * 3. Room's thread is drained, idling the main looper between passes, until nothing new was handed to it
 *    (at most [MAX_DRAIN_PASSES] passes, so a test that keeps feeding Room fails instead of hanging);
 * 4. the database closes and the thread stops, even when a step above failed.
 *
 * Use it as `@get:Rule(order = RoomTestDb.ORDER) val room = RoomTestDb()`, then `room.db`. Pass [io] to a `FarmStore`
 * whose writes should be waited for too, and build model scopes with [scope].
 *
 * ASV-531: the test and every inner rule run under [watchdog] ([TestWatchdog], on the test's own thread), so a hung
 * database test fails with every thread's stack instead of hanging the build; the teardown above runs after it.
 */
class RoomTestDb(private val watchdog: TestWatchdog = TestWatchdog()) : TestRule {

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
    override fun apply(base: Statement, description: Description): Statement =
        resource.apply(watchdog.apply(base, description), description)

    private fun after() {
        try {
            scopes.forEach { it.cancel() }
            drain()
        } finally {
            try {
                db.close()
            } finally {
                roomThread.shutdown()
            }
        }
    }

    private fun drain() {
        var passes = 0
        do {
            check(++passes <= MAX_DRAIN_PASSES) { "Room was still being handed work after $MAX_DRAIN_PASSES drains" }
            val before = handed.get()
            roomThread.submit {}.get(DRAIN_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            shadowOf(Looper.getMainLooper()).idle()
        } while (handed.get() != before)
    }

    companion object {
        /** Outermost rule order, so the Compose rule (default order) disposes the screen before the database closes. */
        const val ORDER = Int.MIN_VALUE
        const val MAX_DRAIN_PASSES = 50
        private const val DRAIN_TIMEOUT_SECONDS = 30L
    }
}
