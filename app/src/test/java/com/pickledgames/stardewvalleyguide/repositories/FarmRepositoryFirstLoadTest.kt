package com.pickledgames.stardewvalleyguide.repositories

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.LegacyChecklistAdapter
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.models.Farm
import io.reactivex.Single
import io.reactivex.plugins.RxJavaPlugins
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** The old screens' first `FarmRepository.getFarms()` on a fresh install (ASV-103). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmRepositoryFirstLoadTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("first-load-test", Context.MODE_PRIVATE)
    private val map = V4IdMap.fromAssets(context)

    private fun repository(dao: FarmDao = farmDao) =
            FarmRepository(dao, preferences, LegacyChecklistAdapter(trackerDao, { map }))

    @After
    fun close() {
        RxJavaPlugins.reset()
        preferences.edit().clear().commit()
        db.close()
    }

    /** A [FarmDao] that delegates to the Room DAO except for [getAll]. */
    private fun delegatingDao(getAll: () -> Single<List<Farm>>) = object : FarmDao() {
        override fun getAllFarms(): Single<List<Farm>> = getAll()
        override fun observeFarms(): Flow<List<Farm>> = farmDao.observeFarms()
        override fun insertFarm(farm: Farm): Long = farmDao.insertFarm(farm)
        override suspend fun insertFirstFarmIfEmpty(farm: Farm): Long? = farmDao.insertFirstFarmIfEmpty(farm)
        override fun deleteFarm(farm: Farm) = farmDao.deleteFarm(farm)
        override fun updateFarm(farm: Farm): Int = farmDao.updateFarm(farm)
        override fun updateNameAndType(id: Long, name: String, farmType: String): Int =
                farmDao.updateNameAndType(id, name, farmType)

        override fun updateContext(
                id: Long, day: Int, season: String, year: Int, farmType: String, route: String,
                remixedBundles: Boolean, gingerIslandUnlocked: Boolean, playerCount: Int, enabledPacks: String
        ): Int = farmDao.updateContext(
                id, day, season, year, farmType, route, remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks
        )

        override fun farmById(id: Long): Farm? = farmDao.farmById(id)
        override fun primaryFarmId(): Long? = farmDao.primaryFarmId()

        override suspend fun countFarms(): Int = error("unused: insertFirstFarmIfEmpty delegates")
        override suspend fun insertRowSuspending(farm: Farm): Long = error("unused: insertFirstFarmIfEmpty delegates")
        override fun insertRow(farm: Farm): Long = error("unused: insertFarm delegates")
        override fun deleteRow(farm: Farm) = error("unused: deleteFarm delegates")
        override fun deleteTrackerRows(farmId: Long) = error("unused: deleteFarm delegates")
        override fun deleteLegacyRows(farmId: Long) = error("unused: deleteFarm delegates")
    }

    @Test
    fun aFreshInstallListsOneUnnamedFarm() {
        val farms = repository().getFarms().blockingGet()

        assertEquals(listOf("Unnamed"), farms.map { it.name })
        val rows = farmDao.getAllFarms().blockingGet()
        assertEquals(1, rows.size)
        assertEquals(farms[0].id, rows[0].id)
    }

    @Test
    fun concurrentFirstLoadsInsertOneFarm() {
        val arrived = CountDownLatch(2)
        // Each reader waits up to 1 s for a second reader, so before the fix both threads see an empty table.
        val waitingDao = delegatingDao {
            Single.defer {
                arrived.countDown()
                arrived.await(1, TimeUnit.SECONDS)
                farmDao.getAllFarms()
            }
        }
        val repository = repository(waitingDao)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val loads = List(2) {
                pool.submit<List<Farm>> {
                    start.await()
                    repository.getFarms().blockingGet().toList()
                }
            }
            start.countDown()
            val first = loads[0].get(10, TimeUnit.SECONDS)
            val second = loads[1].get(10, TimeUnit.SECONDS)

            assertEquals(1, first.size)
            assertEquals(first.map { it.id }, second.map { it.id })
            assertEquals(1, farmDao.getAllFarms().blockingGet().size)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun aFailedFirstLoadIsRetriedByTheNextCaller() {
        val calls = AtomicInteger()
        val dao = delegatingDao {
            if (calls.getAndIncrement() == 0) Single.error(IllegalStateException("read failed")) else farmDao.getAllFarms()
        }
        val repository = repository(dao)

        assertTrue(runCatching { repository.getFarms().blockingGet() }.isFailure)
        assertEquals(listOf("Unnamed"), repository.getFarms().blockingGet().map { it.name })
        assertEquals(1, farmDao.getAllFarms().blockingGet().size)
        assertEquals(2, calls.get())
    }

    @Test
    fun disposingMidLoadRaisesNoUndeliverableErrorAndARetryListsOneFarm() {
        val undeliverable = CopyOnWriteArrayList<Throwable>()
        RxJavaPlugins.setErrorHandler { undeliverable.add(it) }
        val entered = CountDownLatch(1)
        val dao = delegatingDao { Single.defer { entered.countDown(); farmDao.getAllFarms().delay(2, TimeUnit.SECONDS) } }
        val repository = repository(dao)

        // A fragment's disposable cleared mid-load: subscribeOn interrupts the io thread blocked in the load.
        val disposable = repository.getFarms().subscribeOn(Schedulers.io()).subscribe({}, {})
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        Thread.sleep(200)
        disposable.dispose()
        Thread.sleep(800)

        assertEquals(emptyList<Throwable>(), undeliverable.toList())
        assertEquals(listOf("Unnamed"), repository.getFarms().blockingGet().map { it.name })
        assertEquals(1, farmDao.getAllFarms().blockingGet().size)
    }

    /**
     * ASV-333: the first load reads no farm, then another writer (the new shell's `FarmStore.ensureFirstFarm`) makes
     * one before the load's insert-if-empty, which then returns null: the load lists the stored farm, never nothing.
     */
    @Test
    fun aFarmMadeAfterTheFirstReadIsListed() {
        val stored = farmDao.insertFarm(Farm("Unnamed", FarmType.Standard))
        val calls = AtomicInteger()
        val dao = delegatingDao { if (calls.getAndIncrement() == 0) Single.just(emptyList()) else farmDao.getAllFarms() }

        val farms = repository(dao).getFarms().blockingGet()

        assertEquals(listOf(stored), farms.map { it.id })
        assertEquals(1, farmDao.getAllFarms().blockingGet().size)
    }
}
