package com.pickledgames.stardewvalleyguide.reminders

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The process's screen refreshes skip the ones a newer request has overtaken ([LatestOnly]). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReminderRefreshesTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    /** Counts the refreshes that reach the settings: each reads them once, in its turn. */
    private class Counting(base: Context) : ContextWrapper(base) {
        val reads = AtomicInteger()

        override fun getApplicationContext(): Context = this

        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val real = super.getSharedPreferences(name, mode)
            return object : SharedPreferences by real {
                override fun getAll(): MutableMap<String, *> {
                    reads.incrementAndGet()
                    return real.all
                }
            }
        }
    }

    @Test
    fun refreshesAskedForWhileOneWaitsAreSkippedButForTheNewest() = runBlocking {
        val context = Counting(ApplicationProvider.getApplicationContext())
        val preferences = context.getSharedPreferences("refreshes", Context.MODE_PRIVATE)
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)

        ReminderRefresher.lock.lock()
        val jobs = try {
            List(5) { ReminderRefreshes.run(context, store) }
        } finally {
            ReminderRefresher.lock.unlock()
        }
        withTimeout(10_000) { jobs.joinAll() }

        // The newest always runs; one more may have taken its turn before the next request came.
        assertTrue("${context.reads.get()} refreshes ran", context.reads.get() in 1..2)
    }
}
