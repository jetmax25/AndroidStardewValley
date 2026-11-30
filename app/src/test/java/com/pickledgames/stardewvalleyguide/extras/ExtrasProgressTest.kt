package com.pickledgames.stardewvalleyguide.extras

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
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

/** [ExtrasProgress] over a Room in-memory [FarmStore] (ASV-256): the exact `tracker_progress` rows each write leaves. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ExtrasProgressTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val trackerDao = db.getTrackerProgressDao()
    private val farmDao = db.getFarmDao()
    private val preferences = context.getSharedPreferences("extras-progress-test", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))

    @After
    fun close() = db.close()

    @Test
    fun domainsArePinnedAndScopedAsOnIos() {
        assertEquals("bookRead", ExtrasDomains.BOOK_READ)
        assertEquals("raccoonRequest", ExtrasDomains.RACCOON_REQUEST)
        assertEquals("fishPond", ExtrasDomains.FISH_POND)
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(ExtrasDomains.BOOK_READ))
        assertEquals(ProgressScope.SHARED, ProgressScope.of(ExtrasDomains.RACCOON_REQUEST))
        assertEquals(ProgressScope.SHARED, ProgressScope.of(ExtrasDomains.FISH_POND))
        assertTrue(ProgressScope.isClassified(ExtrasDomains.RACCOON_REQUEST))
        assertTrue(ProgressScope.isClassified(ExtrasDomains.FISH_POND))
    }

    @Test
    fun toggleReadWritesBookReadUnderTheBookIdAndTogglingAgainClearsIt() = runBlocking {
        val progress = ExtrasProgress(store, farm)
        progress.toggleRead("price-catalogue")
        val row = trackerDao.allRows(farm).single()
        assertEquals("bookRead", row.domain)
        assertEquals("price-catalogue", row.entityId)
        assertEquals(ProgressScope.HOST, row.playerId)
        assertTrue(row.completed)
        assertNull(row.intValue)
        assertTrue(progress.isRead("price-catalogue").first())
        progress.toggleRead("price-catalogue")
        assertTrue(trackerDao.allRows(farm).isEmpty())
        assertFalse(progress.isRead("price-catalogue").first())
    }

    @Test
    fun aFarmhandReadsTheirOwnBooksButSharesRequestsAndPonds() = runBlocking {
        val farmhand = ExtrasProgress(store, farm, "p2")
        farmhand.toggleRead("price-catalogue")
        farmhand.toggleRequest("1")
        farmhand.setCapacity("goby", 3)
        val rows = trackerDao.allRows(farm).associateBy { it.domain }
        assertEquals("p2", rows.getValue("bookRead").playerId)
        assertEquals(ProgressScope.HOST, rows.getValue("raccoonRequest").playerId)
        assertEquals(ProgressScope.HOST, rows.getValue("fishPond").playerId)
        val host = ExtrasProgress(store, farm)
        assertFalse(host.isRead("price-catalogue").first())
        assertTrue(host.isRequestDone("1").first())
        assertEquals(3, host.capacity("goby").first())
    }

    @Test
    fun toggleRequestWritesACompletionPerRequestId() = runBlocking {
        val progress = ExtrasProgress(store, farm)
        progress.toggleRequest("1")
        val row = trackerDao.allRows(farm).single()
        assertEquals("raccoonRequest", row.domain)
        assertEquals("1", row.entityId)
        assertTrue(row.completed)
        assertEquals(setOf("1"), progress.doneRequestIds().first())
    }

    @Test
    fun setCapacityWritesOnlyTheIntAndNullClearsIt() = runBlocking {
        val progress = ExtrasProgress(store, farm)
        assertNull(progress.capacity("goby").first())
        progress.setCapacity("goby", 5)
        val row = trackerDao.allRows(farm).single()
        assertEquals("fishPond", row.domain)
        assertEquals("goby", row.entityId)
        assertEquals(5, row.intValue)
        assertFalse(row.completed)
        assertNull(row.textValue)
        assertEquals(5, progress.capacity("goby").first())
        progress.setCapacity("goby", 10)
        assertEquals(10, trackerDao.allRows(farm).single().intValue)
        assertFalse(trackerDao.allRows(farm).single().completed)
        progress.setCapacity("goby", null)
        assertTrue(trackerDao.allRows(farm).isEmpty())
        assertNull(progress.capacity("goby").first())
        assertTrue(progress.capacities().first().isEmpty())
    }
}
