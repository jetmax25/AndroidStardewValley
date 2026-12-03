package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * ASV-401: the farm context's one write path, `FarmStore.updateContext(farmId) { ctx -> … }` over the Room transaction
 * `FarmDao.updateContextAtomically` (README decision 18, LANES rules 2 and 13).
 *
 * Each test races two writers on two real threads (a two-thread executor as the store's `io`, never `RoomTestDb.io`,
 * which is one thread and would queue the second write). Its own database's query callback holds each farm-row read
 * ([com.pickledgames.stardewvalleyguide.database.FarmDao.farmById]) until both writers have read, or 1 s (as
 * `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`). In the transaction the second read cannot start
 * before the first write commits, so each writer decides from the other's result. Applied to a context read outside
 * the transaction, both writers read the same row and the second write loses the first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmContextWriteTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("farm-context-write-test", Context.MODE_PRIVATE)
    private val reads = CountDownLatch(2)
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                if (sql.startsWith(FARM_ROW_READ) && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
    private val pool = Executors.newFixedThreadPool(2)
    private val io = Executors.newFixedThreadPool(2)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, io.asCoroutineDispatcher())
    private val farm = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))

    @After
    fun close() {
        pool.shutdownNow()
        io.shutdownNow()
        db.close()
        preferences.edit().clear().commit()
    }

    @Test
    fun twoDayStepsOnTwoThreads_landTwoDaysLater() {
        race(
                { store.updateContext(farm) { it.copy(day = it.day + 1) } },
                { store.updateContext(farm) { it.copy(day = it.day + 1) } }
        )
        assertEquals(FarmContext.NEW_FARM_DEFAULT.copy(day = 3), stored())
    }

    @Test
    fun aDayStepRacingAPlayerCountWrite_keepsBoth() {
        race(
                { store.updateContext(farm) { it.copy(day = it.day + 1) } },
                { store.updateContext(farm) { it.copy(playerCount = 3) } }
        )
        assertEquals(FarmContext.NEW_FARM_DEFAULT.copy(day = 2, playerCount = 3), stored())
    }

    /** Starts [a] and [b] together on the two pool threads and waits for both. */
    private fun race(a: suspend () -> Unit, b: suspend () -> Unit) {
        val start = CountDownLatch(1)
        val calls = listOf(a, b).map { write -> pool.submit { start.await(); runBlocking { write() } } }
        start.countDown()
        calls.forEach { it.get(10, TimeUnit.SECONDS) }
    }

    private fun stored(): FarmContext = FarmContext.of(db.getFarmDao().farmById(farm)!!)

    private companion object {
        /** `FarmDao.farmById`, the read inside `updateContextAtomically`. */
        const val FARM_ROW_READ = "SELECT * FROM Farm WHERE id = "
    }
}
