package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.TrackerProgressDao
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Next day" (ASV-121): the daily-domain reset and the date write. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class DayAdvanceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("day-advance-test", Context.MODE_PRIVATE)
    private var now = 1_000L
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined) { now }

    @After
    fun close() = db.close()

    private fun newFarm(name: String): Long = farmDao.insertFarm(Farm(name, FarmType.Standard))

    private fun put(farm: Long, domain: String, entity: String, player: String, slots: TrackerProgressDao.Slots) =
            trackerDao.writeSlots(farm, domain, entity, player, 500L) { slots }

    private suspend fun contextOf(farm: Long): FarmContext =
            store.farms().first().single { it.id == farm }.context

    @Test
    fun registeredDomainClearsEveryPlayersFlagsAndLeavesTheRest() = runBlocking {
        DailyDomains.register(DAILY)
        val farm = newFarm("A")
        val other = newFarm("B")
        put(farm, DAILY, "host-only", ProgressScope.HOST, TrackerProgressDao.Slots(completed = true))
        put(farm, DAILY, "farmhand-only", "farmhand-1", TrackerProgressDao.Slots(completed = true))
        put(farm, DAILY, "with-int", ProgressScope.HOST, TrackerProgressDao.Slots(completed = true, intValue = 4))
        put(farm, DAILY, "with-int", "farmhand-1", TrackerProgressDao.Slots(completed = true, intValue = 2))
        put(farm, TrackerDomains.CC_STANDARD, "bundle.(O)24", ProgressScope.HOST, TrackerProgressDao.Slots(completed = true))
        put(other, DAILY, "host-only", ProgressScope.HOST, TrackerProgressDao.Slots(completed = true))

        now = 9_000L
        store.advanceDay(farm)

        // A row whose only slot was the flag is deleted, for the host and for a farmhand.
        assertNull(trackerDao.find(farm, DAILY, "host-only", ProgressScope.HOST))
        assertNull(trackerDao.find(farm, DAILY, "farmhand-only", "farmhand-1"))
        // A row that also holds an int keeps the int, loses the flag, is stamped, and is not deleted.
        val hostInt = trackerDao.find(farm, DAILY, "with-int", ProgressScope.HOST)!!
        assertFalse(hostInt.completed)
        assertEquals(4, hostInt.intValue)
        assertEquals(9_000L, hostInt.updatedAt)
        val farmhandInt = trackerDao.find(farm, DAILY, "with-int", "farmhand-1")!!
        assertFalse(farmhandInt.completed)
        assertEquals(2, farmhandInt.intValue)
        // An unregistered domain is untouched.
        val cc = trackerDao.find(farm, TrackerDomains.CC_STANDARD, "bundle.(O)24", ProgressScope.HOST)!!
        assertTrue(cc.completed)
        assertEquals(500L, cc.updatedAt)
        // Another farm's rows are untouched.
        val otherRow = trackerDao.find(other, DAILY, "host-only", ProgressScope.HOST)!!
        assertTrue(otherRow.completed)
        assertEquals(500L, otherRow.updatedAt)
    }

    @Test
    fun spring28Year1AdvancesToSummer1AndKeepsTheOtherFields() = runBlocking {
        val farm = newFarm("A")
        val before = FarmContext(
                day = 28, season = Season.SPRING, year = 1, farmType = FarmType.Forest, route = FarmRoute.JOJA,
                remixedBundles = true, gingerIslandUnlocked = true, playerCount = 3, enabledPacks = listOf("pack")
        )
        store.updateContext(farm, before)
        store.advanceDay(farm)
        assertEquals(before.copy(day = 1, season = Season.SUMMER), contextOf(farm))
        store.advanceDay(farm)
        assertEquals(before.copy(day = 2, season = Season.SUMMER), contextOf(farm))
    }

    @Test
    fun winter28Year2AdvancesToSpring1Year3() = runBlocking {
        val farm = newFarm("A")
        store.updateContext(farm, FarmContext(day = 28, season = Season.WINTER, year = 2))
        store.advanceDay(farm)
        assertEquals(FarmContext(day = 1, season = Season.SPRING, year = 3), contextOf(farm))
    }

    @Test
    fun everySeasonRollsOverOnDay28() {
        assertEquals(FarmContext(day = 1, season = Season.FALL), FarmContext(day = 28, season = Season.SUMMER).advancedOneDay())
        assertEquals(FarmContext(day = 1, season = Season.WINTER), FarmContext(day = 28, season = Season.FALL).advancedOneDay())
        assertEquals(FarmContext(day = 15, season = Season.WINTER), FarmContext(day = 14, season = Season.WINTER).advancedOneDay())
    }

    @Test
    fun withNothingRegisteredForTheFarmOnlyTheDateMoves() = runBlocking {
        val farm = newFarm("A")
        put(farm, "notDaily", "x", ProgressScope.HOST, TrackerProgressDao.Slots(completed = true))
        store.advanceDay(farm)
        assertEquals(FarmContext(day = 2), contextOf(farm))
        assertTrue(trackerDao.find(farm, "notDaily", "x", ProgressScope.HOST)!!.completed)
    }

    @Test
    fun theCoopRosterIsNeverReset() = runBlocking {
        DailyDomains.register(TrackerDomains.COOP_PLAYER)
        val farm = newFarm("A")
        put(farm, TrackerDomains.COOP_PLAYER, "farmhand-1", ProgressScope.HOST, TrackerProgressDao.Slots(completed = true))
        store.advanceDay(farm)
        assertTrue(trackerDao.find(farm, TrackerDomains.COOP_PLAYER, "farmhand-1", ProgressScope.HOST)!!.completed)
    }

    @Test
    fun registeringTwiceKeepsOneEntry() {
        DailyDomains.register("twiceDaily")
        DailyDomains.register("twiceDaily")
        assertEquals(1, DailyDomains.all.count { it == "twiceDaily" })
        assertTrue("twiceDaily" in DailyDomains.all)
    }

    private companion object {
        const val DAILY = "testDaily"
    }
}
