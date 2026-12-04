package com.pickledgames.stardewvalleyguide.equipment

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * ASV-413 (BACKLOG 12.1, the equipment part; sprint-6a LANES rule 2): [EquipmentScreenSource.toggle]'s lock is the
 * farm's and player's process-wide one ([EquipmentScreenSource.lockFor]), never one per source, so two sources (two
 * screen groups on two tabs) serialize their taps, and each decides from a fresh read inside it.
 *
 * An owned Dragontooth Cutlass on a farm whose island is locked: the farm can no longer have it, so its box only
 * unticks. Two taps from two sources on two threads, a query callback holding each read of the owned flags until both
 * have read (as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`). Under the shared lock the second
 * tap reads the untick, finds no box and writes nothing: the cutlass ends unowned. With a lock per source (or none)
 * both read "owned, has a box" and both flip it, so it ends owned again: a row the farm cannot have.
 *
 * Its own database (two threads, a query callback), not `RoomTestDb`: nothing collects from it after the calls return,
 * and it is closed then (A15's no-live-collector case).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class EquipmentToggleRaceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("equipment-toggle-race-test", Context.MODE_PRIVATE)
    private val catalog = runBlocking { EquipmentCatalog.load(GuideDataTestFiles.guideData()) }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    @Test
    fun twoTapsFromTwoSourcesOnTwoThreads_untickTheRowOnce() {
        val reads = CountDownLatch(2)
        val queries = Executors.newFixedThreadPool(4)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(queries)
            .setQueryCallback({ _, args ->
                if (EquipmentProgress.DOMAIN in args && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        val io = Executors.newFixedThreadPool(2)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val store = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, io.asCoroutineDispatcher())
            runBlocking { store.setCompleted(farm, EquipmentProgress.DOMAIN, CUTLASS, true) }
            fun source() = EquipmentScreenSource(
                catalog = catalog,
                farmId = flowOf(farm),
                progressFor = { id, player -> EquipmentProgress(store, id, player) },
                context = flowOf(FarmContext.NEW_FARM_DEFAULT.copy(gingerIslandUnlocked = false)),
                scope = scope,
            )
            val tabs = listOf(source(), source())
            val start = CountDownLatch(1)
            val calls = tabs.map { tab ->
                pool.submit {
                    start.await()
                    runBlocking { tab.toggle(CUTLASS) }
                }
            }
            start.countDown()
            calls.forEach { it.get(10, TimeUnit.SECONDS) }

            val owned = runBlocking { EquipmentProgress(store, farm).ownedIds().first() }
            assertEquals("the second tap ticked back a row the farm cannot have", emptySet<String>(), owned)
        } finally {
            scope.cancel()
            pool.shutdownNow()
            io.shutdownNow()
            racing.close()
            queries.shutdownNow()
        }
    }

    private companion object {
        /** A Ginger Island weapon: no box while the island is locked, unless the farm owns it. */
        const val CUTLASS = "dragontooth-cutlass"
    }
}
