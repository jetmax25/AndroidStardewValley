package com.pickledgames.stardewvalleyguide.repositories

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.LegacyChecklistAdapter
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** An old-screen checklist tick writes only checklist progress, never the farm row (ASV-101). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmRepositoryTickTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("farm-repository-tick-test", Context.MODE_PRIVATE)
    private val map = V4IdMap.fromAssets(context)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)

    /** Seeded through the DAO so the repository's own first-launch farm (ASV-103) plays no part. */
    private val farmId: Long = farmDao.insertFarm(Farm("Unnamed", FarmType.Standard))

    private fun repository() = FarmRepository(farmDao, preferences, LegacyChecklistAdapter(trackerDao, { map }))

    private fun storedFarm() = runBlocking { store.farms().first().single { it.id == farmId } }

    @After
    fun close() = db.close()

    @Test
    fun aTickAfterANewUiFarmTypeEditKeepsTheNewType() = runBlocking {
        val repo = repository()
        val farm = repo.getFarms().blockingGet().single()

        store.updateContext(farmId, FarmContext.NEW_FARM_DEFAULT.copy(farmType = FarmType.Forest, year = 3))
        farm.fishes += "Pufferfish"
        repo.updateSelectedFarm(farm).blockingGet()

        val stored = storedFarm()
        assertEquals(FarmType.Forest, stored.context.farmType)
        assertEquals(3, stored.context.year)
        val pufferfish = map.key(V4IdMap.FISHES, "Pufferfish")!!
        assertTrue(pufferfish.entityId in store.completedIds(farmId, pufferfish.domain).first())
    }

    @Test
    fun aTickKeepsANameWrittenElsewhere() {
        val repo = repository()
        val farm = repo.getFarms().blockingGet().single()

        farmDao.updateNameAndType(farmId, "Elsewhere", FarmType.Standard.type)
        farm.fishes += "Pufferfish"
        repo.updateSelectedFarm(farm).blockingGet()

        assertEquals("Elsewhere", storedFarm().name)
    }

    @Test
    fun anEditFarmsRenameStillWritesNameAndType() {
        val repo = repository()
        val farm = repo.getFarms().blockingGet().single()

        repo.updateFarm(farm.copy(name = "Renamed", farmType = FarmType.Beach), 0).blockingGet()

        val stored = storedFarm()
        assertEquals("Renamed", stored.name)
        assertEquals(FarmType.Beach, stored.context.farmType)
    }
}
