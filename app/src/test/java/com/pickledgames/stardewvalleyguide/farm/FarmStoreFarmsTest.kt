package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.LegacyUnmappedEntry
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
 * ASV-401: farm management in [FarmStore] (iOS `SDFarmService` createFarm, updateFarm, canDelete, deleteFarm,
 * switchToFarm; `FarmContextServiceTests.testFarmsKeepIndependentDates`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmStoreFarmsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("farm-store-farms-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun newFarm(name: String): Long = farmDao.insertFarm(Farm(name, FarmType.Standard))

    private fun selected(): Long = preferences.getLong(FarmStore.SELECTED_FARM_ID, -1)

    private fun select(id: Long) = preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, id).commit()

    @Test
    fun createAddsAFarmAndDoesNotSwitch() = runBlocking {
        val first = newFarm("First")
        select(first)

        val id = store.createFarm("Riverside", FarmType.Riverland)
        val blank = store.createFarm("", FarmType.Standard)

        val farms = store.farms().first()
        assertEquals(listOf(first, id, blank), farms.map { it.id })
        val created = farms.single { it.id == id }
        assertEquals("Riverside", created.name)
        assertEquals(FarmContext.NEW_FARM_DEFAULT.copy(farmType = FarmType.Riverland), created.context)
        assertEquals("a blank name is stored as typed", "", farms.single { it.id == blank }.name)
        assertEquals(first, selected())
        assertEquals(first, store.currentFarm().first()?.id)
        assertFalse("a created farm is never the primary one", store.canDelete(first, farms))
    }

    @Test
    fun updateChangesNameAndTypeOnly() = runBlocking {
        val id = newFarm("A")
        store.updateContext(id) { it.copy(day = 12, season = Season.FALL, year = 3, playerCount = 2) }
        store.setCompleted(id, TrackerDomains.FISH, "(O)128", true)

        store.updateFarm(id, "Renamed", FarmType.Beach)

        val farm = store.farms().first().single { it.id == id }
        assertEquals("Renamed", farm.name)
        assertEquals(
                FarmContext.NEW_FARM_DEFAULT.copy(day = 12, season = Season.FALL, year = 3, playerCount = 2, farmType = FarmType.Beach),
                farm.context
        )
        assertEquals("a rename keeps the ticks", setOf("(O)128"), store.completedIds(id, TrackerDomains.FISH).first())
    }

    @Test
    fun thePrimaryFarmCannotBeDeleted() = runBlocking {
        val primary = newFarm("A")
        val other = newFarm("B")
        val farms = store.farms().first()
        assertFalse(store.canDelete(primary, farms))
        assertTrue(store.canDelete(other, farms))
        assertFalse("not a farm", store.canDelete(99, farms))

        assertFalse(store.deleteFarm(primary))
        assertEquals(listOf(primary, other), store.farms().first().map { it.id })
    }

    @Test
    fun deletingAFarmDeletesItsTrackerRows() = runBlocking {
        val primary = newFarm("A")
        val other = newFarm("B")
        store.setCompleted(other, TrackerDomains.FISH, "(O)128", true)
        store.setCompleted(primary, TrackerDomains.FISH, "(O)128", true)
        trackerDao.insertLegacy(LegacyUnmappedEntry(farmId = other, v4Column = "fishes", v4Id = "Old Fish"))

        assertTrue(store.deleteFarm(other))

        assertEquals(listOf(primary), store.farms().first().map { it.id })
        assertEquals(emptyList<Any>(), trackerDao.allRows(other))
        assertEquals(emptyList<Any>(), trackerDao.legacyRows(other))
        assertEquals(1, trackerDao.allRows(primary).size)
        assertFalse("already gone", store.deleteFarm(other))
    }

    @Test
    fun deletingTheCurrentFarmMakesTheFirstCurrent() = runBlocking {
        val primary = newFarm("A")
        newFarm("B")
        val current = newFarm("C")
        select(current)

        assertTrue(store.deleteFarm(current))

        assertEquals(primary, selected())
        assertEquals(primary, store.currentFarm().first()?.id)
    }

    /**
     * ASV-495 housekeeping (iOS `SDFarmService.deleteFarm`: `allSDFarms.first`, sorted by `(name, key)`): the selection
     * goes to the first remaining farm by name, then by id, not to the primary farm. Fails with the primary rule.
     */
    @Test
    fun deletingTheCurrentFarmMakesTheFirstByNameCurrent() = runBlocking {
        newFarm("Zed")
        val doomed = newFarm("Middle")
        val apple = newFarm("Apple")
        val secondApple = newFarm("Apple")
        assertTrue(secondApple > apple)
        select(doomed)

        assertTrue(store.deleteFarm(doomed))

        assertEquals("first by name, then by id", apple, selected())
        assertEquals(apple, store.currentFarm().first()?.id)
    }

    @Test
    fun deletingAnotherFarmKeepsTheCurrent() = runBlocking {
        newFarm("A")
        val other = newFarm("B")
        val current = newFarm("C")
        select(current)

        assertTrue(store.deleteFarm(other))

        assertEquals(current, selected())
        assertEquals(current, store.currentFarm().first()?.id)
    }

    @Test
    fun selectingTheCurrentFarmWritesNothing() = runBlocking {
        val primary = newFarm("A")
        val other = newFarm("B")

        // No choice yet: the first farm is current, and selecting it stores nothing.
        store.selectFarm(primary)
        assertFalse(preferences.contains(FarmStore.SELECTED_FARM_ID))
        store.selectFarm(99)
        assertFalse("not a farm", preferences.contains(FarmStore.SELECTED_FARM_ID))

        store.selectFarm(other)
        assertEquals(other, selected())
        assertEquals(other, store.currentFarm().first()?.id)

        // A choice naming a deleted farm: the first farm is current, so selecting it stores nothing either.
        select(42)
        store.selectFarm(primary)
        assertEquals(42L, selected())
    }

    /** iOS `testFarmsKeepIndependentDates`: each farm keeps its own date across switches. */
    @Test
    fun farmsKeepIndependentDates() = runBlocking {
        val a = newFarm("A")
        val b = store.createFarm("B", FarmType.Standard)
        store.updateContext(a) { it.copy(day = 5, season = Season.SUMMER, year = 2) }
        store.selectFarm(b)
        store.updateContext(b) { it.copy(day = 20, season = Season.WINTER, year = 4) }
        store.advanceDay(b)

        assertEquals(FarmContext(day = 21, season = Season.WINTER, year = 4), store.currentFarm().first()?.context)
        store.selectFarm(a)
        assertEquals(FarmContext(day = 5, season = Season.SUMMER, year = 2), store.currentFarm().first()?.context)
        store.selectFarm(b)
        assertEquals(21, store.currentFarm().first()?.context?.day)
    }

    /**
     * Two deletes of the current farm at once, each on its own thread through a store built on `Dispatchers.IO` (never
     * `RoomTestDb.io`, one thread). A query callback holds each farm-row read until both have read, or 1 s. In the
     * transaction (`FarmDao.deleteFarmUnlessPrimary`) the second read waits for the first delete, finds no farm and
     * reports nothing deleted; the primary farm is current. Without `@Transaction` both read the farm and both report
     * a deletion.
     */
    @Test
    fun twoConcurrentDeletesOfTheCurrentFarmLeaveOneCurrent() {
        val reads = CountDownLatch(2)
        val racing = racingDb { sql, _ ->
            if (sql.startsWith(FARM_ROW_READ) && reads.count > 0) {
                reads.countDown()
                reads.await(1, TimeUnit.SECONDS)
            }
        }
        val pool = Executors.newFixedThreadPool(2)
        try {
            val primary = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val current = racing.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
            select(current)
            val racingStore = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            val start = CountDownLatch(1)
            val calls = List(2) { pool.submit<Boolean> { start.await(); runBlocking { racingStore.deleteFarm(current) } } }
            start.countDown()
            val results = calls.map { it.get(10, TimeUnit.SECONDS) }

            assertEquals(listOf(false, true), results.sorted())
            assertEquals(primary, selected())
            assertEquals(listOf(primary), runBlocking { racing.getFarmDao().observeFarms().first() }.map { it.id })
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    /**
     * Selecting a farm while it is deleted (the process-wide selection lock, LANES rule 2): the select (its own
     * store and thread) finds farm B, then its read of farm A's row is held until the delete (another store and
     * thread, `Dispatchers.IO`) has returned, or 1 s. Under the lock the delete's hand-over waits for the select's write and
     * then moves the selection to the primary farm. Without the lock the delete finds A still selected and leaves it,
     * the select then stores B, a deleted farm's id (which SQLite may give to the next new farm).
     */
    @Test
    fun selectingAFarmWhileItIsDeleted_neverLeavesItSelected() {
        val held = CountDownLatch(1)
        val deleted = CountDownLatch(1)
        // Only the select reads farm A's row (its "is the current choice still a farm?" read, after it found farm B).
        val racing = racingDb { sql, args ->
            if (sql.startsWith(FARM_ROW_READ) && args.singleOrNull()?.toString() == "1" && held.count > 0) {
                held.countDown()
                deleted.await(1, TimeUnit.SECONDS)
            }
        }
        val selector = Executors.newSingleThreadExecutor()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val primary = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val doomed = racing.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
            assertEquals(1L, primary)
            select(primary)
            val selecting = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, selector.asCoroutineDispatcher())
            val deleting = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            val select = pool.submit { runBlocking { selecting.selectFarm(doomed) } }
            val delete = pool.submit<Boolean> {
                // Starts once the select has found farm B and is held at its next read.
                assertTrue(held.await(5, TimeUnit.SECONDS))
                runBlocking { deleting.deleteFarm(doomed) }.also { deleted.countDown() }
            }
            select.get(10, TimeUnit.SECONDS)
            assertTrue(delete.get(10, TimeUnit.SECONDS))

            assertEquals(primary, selected())
        } finally {
            pool.shutdownNow()
            selector.shutdownNow()
            racing.close()
        }
    }

    /** Its own database (closed by the test once its calls returned), with [onQuery] as a direct query callback. */
    private fun racingDb(onQuery: (sql: String, args: List<Any?>) -> Unit): StardewDatabase =
            Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
                    .allowMainThreadQueries()
                    .setQueryCallback({ sql, args -> onQuery(sql, args) }, Runnable::run)
                    .build()

    private companion object {
        /** `FarmDao.farmById`. */
        const val FARM_ROW_READ = "SELECT * FROM Farm WHERE id = "
    }
}
