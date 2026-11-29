package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.ChecklistIdMigration
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.migration.V4IdTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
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

/** The old screens' `FarmRepository` on DB v5: their checklists read and write `tracker_progress` (ASV-006). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class LegacyChecklistAdapterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("legacy-adapter-test", Context.MODE_PRIVATE)
    private val map = V4IdMap.fromAssets(context)
    private val store = FarmStore(db.getFarmDao(), trackerDao, preferences, Dispatchers.Unconfined)

    /** A new repository and adapter: what the app has after a restart. */
    private fun repository() = FarmRepository(db.getFarmDao(), preferences, LegacyChecklistAdapter(trackerDao, { map }))

    private fun Farm.set(column: String): MutableSet<String> = when (column) {
        V4IdMap.COMMUNITY_CENTER -> communityCenterItems
        V4IdMap.MUSEUM -> museumItems
        else -> fishes
    }

    /** What an old screen shows for a saved id: a pre-3->4 spelling reads back as its renamed id. */
    private fun shown(column: String, id: String): String {
        val renamed = ChecklistIdMigration.migrateId(id)
        return if (renamed != id && map.key(column, renamed) != null && map.key(column, renamed) == map.key(column, id)) renamed else id
    }

    @After
    fun close() = db.close()

    @Test
    fun everyV4IdAndUnmappableIdsAreReadAndWrittenThroughTheOldRepository() {
        val unknown = mapOf(
                V4IdMap.COMMUNITY_CENTER to listOf("Parsnip", "2,500g", "An id no map has"),
                V4IdMap.MUSEUM to listOf("Unknown bookLost Books"),
                V4IdMap.FISHES to listOf("Not a fish"),
        )
        val unmappable = V4IdTestFiles.unmappable.groupBy({ it.getValue("column") }, { it.getValue("v4Id") })
        val repo = repository()
        val farm = repo.getFarms().blockingGet().first()
        var checked = 0
        for (column in V4IdMap.COLUMNS) {
            val ids = V4IdTestFiles.allIds.getValue(column) + unknown.getValue(column) + unmappable[column].orEmpty()
            for (id in ids) {
                // Check one id, as an old screen does, and read it back after a restart.
                farm.set(column) += id
                repo.updateSelectedFarm(farm).blockingGet()
                val reloaded = repository().getFarms().blockingGet().single()
                assertTrue("$column: $id", shown(column, id) in reloaded.set(column))
                // Uncheck it: nothing of it is left.
                farm.set(column).remove(id)
                farm.set(column).removeAll(map.key(column, id)?.let { map.displayIds(column, it) }.orEmpty())
                repo.updateSelectedFarm(farm).blockingGet()
                assertEquals("$column: $id", emptyList<Any>(), trackerDao.allRows(farm.id))
                assertEquals("$column: $id", emptyList<Any>(), trackerDao.legacyRows(farm.id))
                checked++
            }
        }
        assertEquals(V4IdTestFiles.allIds.values.sumOf { it.size } + 5 + unmappable.values.sumOf { it.size }, checked)

        // All at once, then a restart: every id is still shown.
        for (column in V4IdMap.COLUMNS) farm.set(column) += V4IdTestFiles.allIds.getValue(column) + unknown.getValue(column)
        repo.updateSelectedFarm(farm).blockingGet()
        val reloaded = repository().getFarms().blockingGet().single()
        for (column in V4IdMap.COLUMNS) {
            for (id in V4IdTestFiles.allIds.getValue(column) + unknown.getValue(column)) {
                assertTrue("$column: $id", shown(column, id) in reloaded.set(column))
            }
        }
        assertEquals(5, trackerDao.legacyRows(farm.id).size)
    }

    @Test
    fun checkingAnItemInAnOldScreenIsSeenByFarmStoreAndBack() = runBlocking {
        val repo = repository()
        val farm = repo.getFarms().blockingGet().first()
        farm.communityCenterItems += "ParsnipSpring Crops Bundle"
        farm.fishes += "Pufferfish"
        repo.updateSelectedFarm(farm).blockingGet()
        val parsnip = map.key(V4IdMap.COMMUNITY_CENTER, "ParsnipSpring Crops Bundle")!!
        val pufferfish = map.key(V4IdMap.FISHES, "Pufferfish")!!
        assertEquals(setOf(parsnip.entityId), store.completedIds(farm.id, parsnip.domain).first())
        assertEquals(setOf(pufferfish.entityId), store.completedIds(farm.id, pufferfish.domain).first())

        // The new UI checks a museum item and unchecks the fish; the old screens see it on their next load.
        val quartz = map.key(V4IdMap.MUSEUM, "QuartzMinerals")!!
        store.setCompleted(farm.id, quartz.domain, quartz.entityId, true)
        store.setCompleted(farm.id, pufferfish.domain, pufferfish.entityId, false)
        val reloaded = repository().getFarms().blockingGet().single()
        assertEquals(setOf("QuartzMinerals"), reloaded.museumItems)
        assertEquals(emptySet<String>(), reloaded.fishes)
        assertTrue("ParsnipSpring Crops Bundle" in reloaded.communityCenterItems)

        // An old screen that loaded before a new-UI write does not undo it when it writes something else.
        val stale = repository()
        val staleFarm = stale.getFarms().blockingGet().single()
        val anchovy = map.key(V4IdMap.FISHES, "Anchovy")!!
        store.setCompleted(farm.id, anchovy.domain, anchovy.entityId, true)
        staleFarm.communityCenterItems += "WoodConstruction Bundle"
        stale.updateSelectedFarm(staleFarm).blockingGet()
        assertEquals(setOf(anchovy.entityId), store.completedIds(farm.id, anchovy.domain).first())
    }

    @Test
    fun mergedRemixCopiesShareOneCheckState() {
        val repo = repository()
        val farm = repo.getFarms().blockingGet().first()
        val standard = "PeachArtisan Bundle"
        val remix = "PeachRemix: Artisan Bundle"
        assertEquals(map.key(V4IdMap.COMMUNITY_CENTER, standard), map.key(V4IdMap.COMMUNITY_CENTER, remix))

        farm.communityCenterItems += remix
        repo.updateSelectedFarm(farm).blockingGet()
        assertEquals("checking one copy shows both", setOf(standard, remix), farm.communityCenterItems)
        assertEquals(1, trackerDao.allRows(farm.id).size)
        assertEquals(setOf(standard, remix), repository().getFarms().blockingGet().single().communityCenterItems)

        // Accepted behaviour (ticket): unchecking one copy clears both.
        farm.communityCenterItems -= standard
        repo.updateSelectedFarm(farm).blockingGet()
        assertEquals(emptySet<String>(), farm.communityCenterItems)
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm.id))
    }

    @Test
    fun renamingADeletingAndAddingFarmsKeepProgressOnItsFarm() {
        val repo = repository()
        val first = repo.getFarms().blockingGet().first()
        val second = repo.addFarm(Farm("Second", first.farmType)).blockingGet()
        first.fishes += "Pufferfish"
        repo.updateFarm(first, 0).blockingGet()
        second.fishes += "Anchovy"
        repo.updateFarm(second, 1).blockingGet()
        // The edit dialog's copy: same sets, new name.
        repo.updateFarm(Farm("Renamed", first.farmType, first.communityCenterItems, first.fishes, first.museumItems, first.id), 0)
                .blockingGet()

        val reloaded = repository().getFarms().blockingGet()
        assertEquals(listOf("Renamed", "Second"), reloaded.map { it.name })
        assertEquals(setOf("Pufferfish"), reloaded[0].fishes)
        assertEquals(setOf("Anchovy"), reloaded[1].fishes)

        repo.deleteFarm(second, 1).blockingAwait()
        assertEquals(emptyList<Any>(), trackerDao.allRows(second.id))
        assertEquals(1, trackerDao.allRows(first.id).size)
    }
}
