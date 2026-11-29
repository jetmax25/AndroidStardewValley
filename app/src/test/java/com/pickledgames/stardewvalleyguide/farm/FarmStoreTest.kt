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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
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
}
