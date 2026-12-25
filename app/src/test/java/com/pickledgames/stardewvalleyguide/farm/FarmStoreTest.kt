package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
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
import org.junit.Assert.assertTrue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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

    /**
     * ASV-532 (BACKLOG 13.1.6): on a roster tombstone the one-way guard keeps the row completed, and the call returns
     * that stored flag, not the flipped one; a plain domain still returns the new flag.
     */
    @Test
    fun toggleCompletedIf_onATombstone_returnsTheFlagAsStored() = runBlocking {
        val farm = newFarm("A")
        store.setText(farm, CoopRoster.DOMAIN, "player-B", "{\"isHost\":false,\"name\":\"Ben\"}")
        store.setCompleted(farm, CoopRoster.DOMAIN, "player-B", true)

        assertEquals(true, store.toggleCompletedIf(farm, CoopRoster.DOMAIN, "player-B") { true })
        assertTrue("the row stays completed", store.slots(farm, CoopRoster.DOMAIN, "player-B").completed)

        assertEquals(true, store.toggleCompletedIf(farm, TrackerDomains.FISH, "(O)128") { true })
        assertEquals(false, store.toggleCompletedIf(farm, TrackerDomains.FISH, "(O)128") { true })
        assertEquals(null, store.toggleCompletedIf(farm, TrackerDomains.FISH, "(O)128") { false })
        assertEquals(false, store.slots(farm, TrackerDomains.FISH, "(O)128").completed)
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
        farmDao.deleteFarm(runBlocking { farmDao.observeFarms().first() }.first { it.id == a })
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
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, b).commit()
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

    /** ASV-685: the key version 6.1.2 wrote, spelled out: a renamed key would lose the player's selected farm. */
    @Test
    fun theSelectedFarmKeyIsTheShippedOne_andAChoiceStoredUnderItSelectsThatFarm() = runBlocking {
        assertEquals("FarmRepository_SELECTED_FARM_ID", FarmStore.SELECTED_FARM_ID)
        newFarm("A")
        val b = newFarm("B")
        preferences.edit().clear().putLong("FarmRepository_SELECTED_FARM_ID", b).commit()
        assertEquals(b, store.currentFarm().first()?.id)
    }

    @Test
    fun noFarmsMeansNoCurrentFarm() = runBlocking {
        assertNull(store.currentFarm().first())
    }

    // ASV-333: the first farm on a farmless database.

    @Test
    fun ensureFirstFarm_onAnEmptyDatabase_makesOneUnnamedFarmAndSelectsIt() = runBlocking {
        store.ensureFirstFarm()

        val rows = runBlocking { farmDao.observeFarms().first() }
        assertEquals(listOf("Unnamed"), rows.map { it.name })
        assertEquals(FarmType.Standard, rows.single().farmType)
        assertEquals(rows.single().id, preferences.getLong(FarmStore.SELECTED_FARM_ID, -1))
        assertEquals(rows.single().id, store.currentFarm().first()?.id)
        // A second call (the next launch) adds nothing.
        store.ensureFirstFarm()
        assertEquals(1, runBlocking { farmDao.observeFarms().first() }.size)
    }

    @Test
    fun ensureFirstFarm_withFarms_changesNothing() = runBlocking {
        val a = newFarm("A")
        val b = newFarm("B")
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, b).commit()

        store.ensureFirstFarm()

        assertEquals(listOf(a to "A", b to "B"), runBlocking { farmDao.observeFarms().first() }.map { it.id to it.name })
        assertEquals(b, preferences.getLong(FarmStore.SELECTED_FARM_ID, -1))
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
            assertEquals(1, runBlocking { racing.getFarmDao().observeFarms().first() }.size)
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
     * "Next day" racing a date edit on two threads (LANES rule 2), each through the store built on a two-thread
     * executor (never one thread, which would queue the second write). Two query-callback gates (as
     * `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`): each farm-row read waits until both writers
     * have read, and the first context write waits until the daily reset has run; each wait gives up after 1 s. The
     * database is a WAL file, so a read outside a transaction is not queued behind the other writer's transaction.
     * Inside the transaction "Next day" reads after the reset and after (or before) the edit's commit, so both changes
     * are kept: day 2 and year 5. With the old read-then-write `advanceDay` (the farm read before the reset, then
     * `updateContext(farmId, read.advancedOneDay())`) it reads day 1 year 1, the edit commits year 5, and the day step
     * writes year 1 back: this test then finds year 1.
     */
    @Test
    fun advanceDayRacingADayEdit_keepsBoth() {
        DailyDomains.register(DAILY)
        val reads = CountDownLatch(2)
        val reset = CountDownLatch(1)
        val firstWrite = AtomicBoolean(true)
        val name = "asv401-advance-day-race.db"
        context.deleteDatabase(name)
        val racing = Room.databaseBuilder(context, StardewDatabase::class.java, name)
                .allowMainThreadQueries()
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .setQueryCallback({ sql, _ ->
                    when {
                        sql.startsWith(FARM_ROW_READ) && reads.count > 0 -> {
                            reads.countDown()
                            reads.await(1, TimeUnit.SECONDS)
                        }
                        sql.startsWith(DAILY_RESET) -> reset.countDown()
                        sql.startsWith(CONTEXT_WRITE) && firstWrite.getAndSet(false) -> reset.await(1, TimeUnit.SECONDS)
                    }
                }, Runnable::run)
                .build()
        val pool = Executors.newFixedThreadPool(2)
        val io = Executors.newFixedThreadPool(2)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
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
            context.deleteDatabase(name)
        }
    }

    private companion object {
        const val DAILY = "farmStoreTestDaily"

        /** [FarmDao.farmById]: the read inside `updateContextAtomically`. */
        const val FARM_ROW_READ = "SELECT * FROM Farm WHERE id = "

        /** `FarmDao.updateContext`, the context write. */
        const val CONTEXT_WRITE = "UPDATE Farm SET day = "

        /** `TrackerProgressDao.resetDaily`'s first statement. */
        const val DAILY_RESET = "DELETE FROM tracker_progress WHERE farmId = ? AND domain = ? AND completed = 1"
    }
}
