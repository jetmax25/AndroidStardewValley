package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [HeartEventProgress] over a Room in-memory [FarmStore] (ASV-162): the exact `tracker_progress` rows a tick writes,
 * per player, and [HeartEventsModel.forFarm] reading them back with the farm's spouse, hearts and Ginger Island.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class HeartEventProgressTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("heart-event-progress-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))

    @After
    fun close() = db.close()

    @Test
    fun theDomainIsPinnedAndPerPlayer() {
        assertEquals("villagerEventIds", TrackerDomains.VILLAGER_EVENT_IDS)
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(TrackerDomains.VILLAGER_EVENT_IDS))
        assertEquals("133", HeartEventProgress.entityId(133))
    }

    /**
     * ASV-534 (DECISIONS A20): the read-only form refuses [HeartEventProgress.setSeen], [HeartEventProgress.toggle] and
     * [HeartEventProgress.toggleIf] with [IllegalStateException], writing no row, and reads the seen events as the full
     * one does.
     */
    @Test
    fun aReadOnlyProgress_refusesAWrite() = runBlocking {
        val readOnly = HeartEventProgress.readOnly(store, farm, "p2")

        assertThrows(IllegalStateException::class.java) { runBlocking { readOnly.setSeen(133, true) } }
        assertThrows(IllegalStateException::class.java) { runBlocking { readOnly.toggle(133) } }
        assertThrows(IllegalStateException::class.java) { runBlocking { readOnly.toggleIf(133) { _, _ -> true } } }
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))

        val full = HeartEventProgress(store, farm, "p2") { "p2" }
        full.setSeen(133, true)
        assertEquals(full.seenIds().first(), readOnly.seenIds().first())
        assertTrue(readOnly.isSeen(133).first())
    }

    @Test
    fun tickingEvent133AsTheHostWritesOneCompletedRowAndUntickingClearsIt() = runBlocking {
        val events = HeartEventProgress(store, farm, ProgressScope.HOST) { ProgressScope.HOST }
        events.setSeen(133, true)
        val row = trackerDao.allRows(farm).single()
        assertEquals(farm, row.farmId)
        assertEquals("villagerEventIds", row.domain)
        assertEquals("133", row.entityId)
        assertTrue(row.completed)
        assertEquals(ProgressScope.HOST, row.playerId)
        assertNull(row.intValue)
        assertNull(row.textValue)
        assertTrue(events.isSeen(133).first())
        assertEquals(setOf(133), events.seenIds().first())

        events.setSeen(133, false)
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))
        assertFalse(events.isSeen(133).first())
    }

    @Test
    fun aFarmhandsTickIsStoredUnderTheirPlayerIdAndTheHostDoesNotSeeIt() = runBlocking {
        val farmhand = HeartEventProgress(store, farm, "p2") { "p2" }
        val host = HeartEventProgress.readOnly(store, farm, ProgressScope.HOST)
        farmhand.setSeen(133, true)
        val row = trackerDao.allRows(farm).single()
        assertEquals("villagerEventIds", row.domain)
        assertEquals("133", row.entityId)
        assertTrue(row.completed)
        assertEquals("p2", row.playerId)
        assertTrue(farmhand.isSeen(133).first())
        assertFalse(host.isSeen(133).first())

        farmhand.setSeen(133, false)
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))
    }

    @Test
    fun toggleFlipsAndReturnsTheNewState() = runBlocking {
        val events = HeartEventProgress(store, farm, "p2") { "p2" }
        assertTrue(events.toggle(133))
        assertEquals("p2", trackerDao.allRows(farm).single().playerId)
        assertFalse(events.toggle(133))
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))
    }

    @Test
    fun aTickOnFarmAIsAbsentOnFarmB() = runBlocking {
        val other = farmDao.insertFarm(Farm("B", FarmType.Standard))
        HeartEventProgress(store, farm, ProgressScope.HOST) { ProgressScope.HOST }.setSeen(133, true)
        assertEquals(emptySet<Int>(), HeartEventProgress.readOnly(store, other, ProgressScope.HOST).seenIds().first())
    }

    @Test
    fun forFarmReadsSeenSpouseHeartsAndIslandFromTheStore() = runBlocking {
        val model = HeartEventsModel.forFarm(GuideDataTestFiles.guideData(), store, farm, writePlayer = { ProgressScope.HOST })
        val friendship = FriendshipProgress(store, farm) { ProgressScope.HOST }

        var state = model.state.first()
        assertFalse(state.islandUnlocked)
        assertFalse(state.events.any { it.villagerId == "Leo" })
        assertFalse(state.events.any { it.id == 154 })

        friendship.setSpouse("Abigail")
        friendship.setHearts(4, "Abigail")
        state = model.state.first()
        assertEquals(mapOf("Abigail" to 4), state.storedHearts)
        assertEquals(listOf(133, 134), state.events.filter { it.villagerId == "Abigail" }.map { it.id })

        val event135 = state.villagers.flatMap { it.events }.first { it.id == 135 }
        assertTrue(model.toggle(event135))
        val row = trackerDao.allRows(farm).single { it.domain == TrackerDomains.VILLAGER_EVENT_IDS }
        assertEquals("135", row.entityId)
        assertTrue(model.state.first().events.any { it.id == 135 })
    }

    @Test
    fun forFarmFollowsTheFarmsGingerIslandSetting() = runBlocking {
        unlockIsland()
        val state = HeartEventsModel.forFarm(GuideDataTestFiles.guideData(), store, farm, writePlayer = { ProgressScope.HOST }).state.first()
        assertTrue(state.islandUnlocked)
        assertEquals(listOf(167, 168, 169, 170), state.events.filter { it.villagerId == "Leo" }.map { it.id })
    }

    /** Unlocks Ginger Island on the farm through [FarmStore.updateContext], as the farm settings do. */
    private suspend fun unlockIsland() {
        val current = store.farms().first().single { it.id == farm }
        store.updateContext(farm, current.context.copy(gingerIslandUnlocked = true))
    }
}
