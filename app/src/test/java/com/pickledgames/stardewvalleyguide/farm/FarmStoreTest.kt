package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import io.reactivex.Single
import kotlinx.coroutines.flow.Flow
import org.junit.Assert.assertTrue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("farm-store-test", Context.MODE_PRIVATE)
    private var now = 1_000L
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined) { now }

    @After
    fun close() = db.close()

    private fun newFarm(name: String): Long = farmDao.insertFarm(Farm(name, FarmType.Standard))

    @Test
    fun writingTheSameHostRowTwiceLeavesOneRow() = runBlocking {
        val farm = newFarm("A")
        store.setCompleted(farm, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true)
        val first = trackerDao.allRows(farm).single()
        now = 2_000L
        store.setCompleted(farm, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true)
        store.setValue(farm, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", 3)
        val rows = trackerDao.allRows(farm)
        assertEquals(1, rows.size)
        assertEquals("", rows.single().playerId)
        assertEquals("an update keeps the row's uuid", first.uuid, rows.single().uuid)
        assertEquals(2_000L, rows.single().updatedAt)
        // A per-player write from another domain, for the host, is still the "" row.
        store.setCompleted(farm, TrackerDomains.FISH, "(O)128", true, playerId = ProgressScope.HOST)
        store.setCompleted(farm, TrackerDomains.FISH, "(O)128", true)
        assertEquals(2, trackerDao.allRows(farm).size)
    }

    @Test
    fun intAndTextSlotsRoundTripAndClearIndependently() = runBlocking {
        val farm = newFarm("A")
        store.setValue(farm, "skillLevel", "farming", 7)
        store.setText(farm, "skillLevel", "farming", "note")
        assertEquals(TrackerSlots(false, 7, "note"), store.slots(farm, "skillLevel", "farming"))
        store.setCompleted(farm, "skillLevel", "farming", true)
        store.setValue(farm, "skillLevel", "farming", null)
        assertEquals(TrackerSlots(true, null, "note"), store.slots(farm, "skillLevel", "farming"))
        store.setText(farm, "skillLevel", "farming", null)
        store.setValue(farm, "skillLevel", "farming", 0)
        assertEquals(TrackerSlots(true, 0, null), store.slots(farm, "skillLevel", "farming"))
        assertEquals(mapOf("farming" to TrackerSlots(true, 0, null)), store.progress(farm, "skillLevel").first())
        // All three slots empty: the row is deleted, as on iOS.
        store.setCompleted(farm, "skillLevel", "farming", false)
        store.setValue(farm, "skillLevel", "farming", null)
        assertEquals(TrackerSlots(), store.slots(farm, "skillLevel", "farming"))
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))
    }

    @Test
    fun eachFarmsProgressStaysOnItsOwnFarm() = runBlocking {
        val a = newFarm("A")
        val b = newFarm("B")
        store.setCompleted(a, TrackerDomains.MUSEUM, "mineral:(O)80", true)
        store.setValue(b, "walnuts", "w1", 2)
        store.setCompleted(b, TrackerDomains.MUSEUM, "artifact:(O)96", true)
        assertEquals(setOf("mineral:(O)80"), store.completedIds(a, TrackerDomains.MUSEUM).first())
        assertEquals(setOf("artifact:(O)96"), store.completedIds(b, TrackerDomains.MUSEUM).first())
        assertEquals(emptyMap<String, TrackerSlots>(), store.progress(a, "walnuts").first())
        assertEquals(TrackerSlots(intValue = 2), store.slots(b, "walnuts", "w1"))
        // Deleting a farm deletes its rows only.
        farmDao.deleteFarm(farmDao.getAllFarms().blockingGet().first { it.id == a })
        assertEquals(emptyList<Any>(), trackerDao.allRows(a))
        assertEquals(2, trackerDao.allRows(b).size)
    }

    @Test
    fun perPlayerDomainsKeepEachPlayersRowAndSharedOnesUseTheHosts() = runBlocking {
        val farm = newFarm("A")
        store.setCompleted(farm, TrackerDomains.FISH, "(O)128", true, playerId = "player-1")
        store.setCompleted(farm, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true, playerId = "player-1")
        assertEquals(emptySet<String>(), store.completedIds(farm, TrackerDomains.FISH).first())
        assertEquals(setOf("(O)128"), store.completedIds(farm, TrackerDomains.FISH, "player-1").first())
        assertEquals(setOf("spring-crops-bundle.(O)24"), store.completedIds(farm, TrackerDomains.CC_STANDARD).first())
        assertEquals(listOf("", "player-1"), trackerDao.allRows(farm).map { it.playerId }.sorted())
    }

    @Test
    fun contextUpdatesAndTheCurrentFarmFollowsTheOldScreensChoice() = runBlocking {
        val a = newFarm("A")
        val b = newFarm("B")
        preferences.edit().clear().commit()
        assertEquals("no choice: the first farm", a, store.currentFarm().first()?.id)
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, b).commit()
        assertEquals(b, store.currentFarm().first()?.id)
        assertEquals(FarmContext.NEW_FARM_DEFAULT, store.currentFarm().first()?.context)

        val edited = FarmContext(day = 40, season = Season.FALL, year = 0, farmType = FarmType.Beach,
                route = FarmRoute.JOJA, remixedBundles = true, gingerIslandUnlocked = true, playerCount = 12,
                enabledPacks = listOf("pack,with,commas", "sve"))
        store.updateContext(b, edited)
        val saved = store.farms().first().single { it.id == b }
        assertEquals(edited.copy(day = 28, year = 1, playerCount = 8), saved.context)
        assertEquals("B", saved.name)
        assertEquals(FarmContext.NEW_FARM_DEFAULT, store.farms().first().single { it.id == a }.context)

        // An old screen's rename writes neither the context nor the checklists.
        val oldCopy = Farm("Renamed", FarmType.Forest, id = b)
        farmDao.updateFarm(oldCopy)
        val renamed = store.farms().first().single { it.id == b }
        assertEquals("Renamed", renamed.name)
        assertEquals(edited.copy(day = 28, year = 1, playerCount = 8, farmType = FarmType.Forest), renamed.context)
        assertNotEquals(FarmContext.NEW_FARM_DEFAULT, renamed.context)
    }

    @Test
    fun noFarmsMeansNoCurrentFarm() = runBlocking {
        assertNull(store.currentFarm().first())
    }

    // ASV-333: the first farm on a farmless database.

    @Test
    fun ensureFirstFarm_onAnEmptyDatabase_makesOneUnnamedFarmAndSelectsIt() = runBlocking {
        store.ensureFirstFarm()

        val rows = farmDao.getAllFarms().blockingGet()
        assertEquals(listOf("Unnamed"), rows.map { it.name })
        assertEquals(FarmType.Standard, rows.single().farmType)
        assertEquals(rows.single().id, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
        assertEquals(rows.single().id, store.currentFarm().first()?.id)
        // A second call (the next launch) adds nothing.
        store.ensureFirstFarm()
        assertEquals(1, farmDao.getAllFarms().blockingGet().size)
    }

    @Test
    fun ensureFirstFarm_withFarms_changesNothing() = runBlocking {
        val a = newFarm("A")
        val b = newFarm("B")
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, b).commit()

        store.ensureFirstFarm()

        assertEquals(listOf(a to "A", b to "B"), farmDao.getAllFarms().blockingGet().map { it.id to it.name })
        assertEquals(b, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
    }

    /**
     * The new shell's [FarmStore.ensureFirstFarm] lands between the old screens' first-load read (empty) and its
     * insert (two threads, a latch). The load's insert is the shared insert-if-empty, so it adds nothing and lists the
     * stored farm. With the old read-then-insert restored in `FarmRepository.load`
     * (`insert(Farm("Unnamed", FarmType.Standard))` in place of `insertFirstFarmIfEmpty`), this test finds two farms.
     */
    @Test
    fun ensureFirstFarmAndTheOldFirstLoadAtOnce_leaveOneFarm() {
        val read = CountDownLatch(1)
        val shellDone = CountDownLatch(1)
        // The old load's read: empty, then it waits for the shell's write before going on to its insert.
        val dao = delegatingDao {
            Single.fromCallable {
                val rows = farmDao.getAllFarms().blockingGet()
                read.countDown()
                shellDone.await(5, TimeUnit.SECONDS)
                rows
            }
        }
        val map = V4IdMap.fromAssets(context)
        val repository = FarmRepository(dao, preferences, LegacyChecklistAdapter(trackerDao, { map }))
        val pool = Executors.newSingleThreadExecutor()
        try {
            val load = pool.submit<List<Farm>> { repository.getFarms().blockingGet().toList() }
            assertTrue(read.await(5, TimeUnit.SECONDS))
            runBlocking { store.ensureFirstFarm() }
            shellDone.countDown()
            val listed = load.get(10, TimeUnit.SECONDS)

            val rows = farmDao.getAllFarms().blockingGet()
            assertEquals(listOf("Unnamed"), rows.map { it.name })
            assertEquals(listOf(rows.single().id), listed.map { it.id })
        } finally {
            pool.shutdownNow()
        }
    }

    /**
     * Two first-farm inserts at once: each read waits up to 1 s for the other (a direct query callback on Room's
     * `SELECT COUNT(*) FROM Farm`). In one transaction the second waits for the first to commit, so one farm is
     * made; without `@Transaction` on [FarmDao.insertFirstFarmIfEmpty] both read an empty table and this test finds
     * two farms.
     */
    @Test
    fun twoFirstFarmInsertsAtOnce_makeOneFarm() {
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
                .setQueryCallback({ sql, _ ->
                    if (sql == "SELECT COUNT(*) FROM Farm" && reads.count > 0) {
                        reads.countDown()
                        reads.await(1, TimeUnit.SECONDS)
                    }
                }, Runnable::run)
                .build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val start = CountDownLatch(1)
            val calls = List(2) {
                pool.submit<Long?> {
                    start.await()
                    runBlocking { racing.getFarmDao().insertFirstFarmIfEmpty(Farm("Unnamed", FarmType.Standard)) }
                }
            }
            start.countDown()
            val ids = calls.map { it.get(10, TimeUnit.SECONDS) }

            assertEquals(1, ids.filterNotNull().size)
            assertEquals(1, racing.getFarmDao().getAllFarms().blockingGet().size)
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    // ASV-401: "Next day" on the atomic context write.

    @Test
    fun advanceDay_clearsTheDailyDomainsAndMovesOneDay() = runBlocking {
        DailyDomains.register(DAILY)
        val farm = newFarm("A")
        trackerDao.writeSlots(farm, DAILY, "chore", ProgressScope.HOST, 500L) { it.copy(completed = true) }
        store.updateContext(farm) { it.copy(day = 27, playerCount = 3) }

        store.advanceDay(farm)

        assertNull(trackerDao.find(farm, DAILY, "chore", ProgressScope.HOST))
        val context = store.farms().first().single { it.id == farm }.context
        assertEquals(FarmContext.NEW_FARM_DEFAULT.copy(day = 28, playerCount = 3), context)
    }

    /**
     * "Next day" racing a date edit on two threads (LANES rule 2). A query callback holds each farm-row read until both
     * writers have read (as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`). Inside the transaction
     * the second read waits for the first write, so both changes are kept: day 2 and year 5. With the old
     * read-then-write `advanceDay` (the farm read before the reset, then `updateContext(farmId, read.advancedOneDay())`)
     * both read day 1 year 1 and the day step writes year 1 back over the edit (or the edit writes day 1 back).
     */
    @Test
    fun advanceDayRacingADayEdit_keepsBoth() {
        val reads = CountDownLatch(2)
        val racing = gatedDb(reads)
        val pool = Executors.newFixedThreadPool(2)
        val io = Executors.newFixedThreadPool(2)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            // Built on a two-thread executor, never on one thread, which would queue the second write (LANES rule 2).
            val racingStore = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, io.asCoroutineDispatcher())
            val start = CountDownLatch(1)
            val calls = listOf(
                    pool.submit { start.await(); runBlocking { racingStore.advanceDay(farm) } },
                    pool.submit { start.await(); runBlocking { racingStore.updateContext(farm) { it.copy(year = 5) } } }
            )
            start.countDown()
            calls.forEach { it.get(10, TimeUnit.SECONDS) }

            val stored = FarmContext.of(racing.getFarmDao().farmById(farm)!!)
            assertEquals(2, stored.day)
            assertEquals(5, stored.year)
        } finally {
            pool.shutdownNow()
            io.shutdownNow()
            racing.close()
        }
    }

    /** A database whose farm-row reads ([FarmDao.farmById]) each wait up to 1 s until two have started. */
    private fun gatedDb(reads: CountDownLatch): StardewDatabase =
            Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
                    .allowMainThreadQueries()
                    .setQueryCallback({ sql, _ ->
                        if (sql.startsWith(FARM_ROW_READ) && reads.count > 0) {
                            reads.countDown()
                            reads.await(1, TimeUnit.SECONDS)
                        }
                    }, Runnable::run)
                    .build()

    private companion object {
        const val DAILY = "farmStoreTestDaily"

        /** [FarmDao.farmById]: the read inside `updateContextAtomically`. */
        const val FARM_ROW_READ = "SELECT * FROM Farm WHERE id = "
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
}
