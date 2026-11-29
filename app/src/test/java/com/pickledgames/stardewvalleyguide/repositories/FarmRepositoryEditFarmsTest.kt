package com.pickledgames.stardewvalleyguide.repositories

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Edit Farms screen's calls on the old `FarmRepository` (ASV-102): deleting keeps a farm that exists selected, in
 * the repository, in [FarmRepository.SELECTED_FARM_ID] and on the new UI; an edit or delete of a farm listed with
 * id 0 (unsaved) lands on the real farm at that position.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmRepositoryEditFarmsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("farm-repository-edit-farms-test", Context.MODE_PRIVATE)
    private val map = V4IdMap.fromAssets(context)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)

    /** A new repository and adapter: what the app has after a restart. */
    private fun repository() = FarmRepository(farmDao, preferences, LegacyChecklistAdapter(trackerDao, { map }))

    /** Seeded through the DAO so the repository's own first-launch farm (ASV-103) plays no part. */
    private fun seed(vararg names: String): List<Long> = names.map { farmDao.insertFarm(Farm(it, FarmType.Standard)) }

    private fun storedSelection() = preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1)

    @Before
    fun clearPreferences() {
        preferences.edit().clear().commit()
    }

    @After
    fun close() = db.close()

    @Test
    fun deletingTheSelectedFarmSelectsTheFirstRemainingOne() = runBlocking {
        val (a, b, _) = seed("A", "B", "C")
        val repo = repository()
        val farms = repo.getFarms().blockingGet().toList()
        assertEquals(b, repo.toggleSelectedFarm(FarmRepository.RIGHT).blockingGet().id)
        val changes = repo.getSelectedFarmChanges().test()

        repo.deleteFarm(farms[1], 1).blockingAwait()

        assertEquals(a, storedSelection())
        assertEquals(a, repo.getSelectedFarm().blockingGet()?.id)
        assertEquals(a, store.currentFarm().first()?.id)
        changes.assertValueCount(1)
        assertEquals(a, changes.values().single().id)
    }

    @Test
    fun deletingAFarmAboveTheSelectionKeepsTheSelection() {
        val (a, _, c, _) = seed("A", "B", "C", "D")
        val repo = repository()
        val farms = repo.getFarms().blockingGet().toList()
        repo.toggleSelectedFarm(FarmRepository.RIGHT).blockingGet()
        assertEquals(c, repo.toggleSelectedFarm(FarmRepository.RIGHT).blockingGet().id)

        repo.deleteFarm(farms.first { it.id == a }, 0).blockingAwait()

        assertEquals(c, repo.getSelectedFarm().blockingGet()?.id)
        assertEquals(c, storedSelection())
    }

    @Test
    fun aStaleRestoredChoiceIsNotUsedAfterTheSelectionMoved() {
        val (a, _, c) = seed("A", "B", "C")
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, a).commit()
        val repo = repository()
        val farms = repo.getFarms().blockingGet().toList()
        repo.toggleSelectedFarm(FarmRepository.RIGHT).blockingGet()
        assertEquals(c, repo.toggleSelectedFarm(FarmRepository.RIGHT).blockingGet().id)

        repo.deleteFarm(farms.first { it.id == a }, 0).blockingAwait()

        assertEquals(c, repo.getSelectedFarm().blockingGet()?.id)
        assertEquals(c, storedSelection())
    }

    @Test
    fun anEditOfAFarmListedWithIdZeroIsSavedOnTheRealFarm() {
        seed("First")
        val repo = repository()
        repo.getFarms().blockingGet()
        val added = repo.addFarm(Farm("Unnamed", FarmType.Standard)).blockingGet()

        // The Edit Farms screen listed the unsaved farm (id 0); its dialog copies that id into the edit.
        repo.updateFarm(Farm("Renamed", FarmType.Forest, fishes = mutableSetOf("Pufferfish")), 1).blockingGet()
        val selected = repo.getSelectedFarm().blockingGet()!!
        selected.fishes += "Anchovy"
        repo.updateSelectedFarm(selected).blockingGet()

        val restarted = repository().getFarms().blockingGet()
        val farm = restarted.single { it.id == added.id }
        assertEquals(restarted[1], farm)
        assertEquals("Renamed", farm.name)
        assertEquals(FarmType.Forest, farm.farmType)
        assertEquals(setOf("Pufferfish", "Anchovy"), farm.fishes)
        assertTrue(trackerDao.allRows(0).isEmpty())
        assertTrue(trackerDao.legacyRows(0).isEmpty())
    }

    @Test
    fun deletingAFarmListedWithIdZeroDeletesTheRealFarm() {
        seed("First")
        val repo = repository()
        repo.getFarms().blockingGet()
        repo.addFarm(Farm("Unnamed", FarmType.Standard)).blockingGet()

        repo.deleteFarm(Farm("Unnamed", FarmType.Standard), 1).blockingAwait()

        assertEquals(1, repository().getFarms().blockingGet().size)
    }
}
