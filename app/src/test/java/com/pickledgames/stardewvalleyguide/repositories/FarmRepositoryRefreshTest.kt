package com.pickledgames.stardewvalleyguide.repositories

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.tableChanges
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.LegacyChecklistAdapter
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.models.Farm
import io.reactivex.disposables.Disposable
import io.reactivex.plugins.RxJavaPlugins
import io.reactivex.schedulers.Schedulers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * The old screens' `FarmRepository` shows the new UI's (`FarmStore`) writes without a restart (ASV-104), without ever
 * dropping an old-screen tick, and shows a new-UI write skipped while an old-screen tick was pending (ASV-107).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmRepositoryRefreshTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("refresh-test", Context.MODE_PRIVATE)
    private val map = V4IdMap.fromAssets(context)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)

    /**
     * How many tasks ran on the repository's main scheduler: one per refresh that reached its apply step, plus one per
     * writer called off the main thread (its cache update).
     */
    private val mainRuns = AtomicInteger()

    /** Runs once, just before the next main-scheduler task: an interleaving between a refresh's read and its apply. */
    private val beforeNextMainTask = AtomicReference<(() -> Unit)?>(null)

    /** Runs after every main-scheduler task once set: a check of the state each apply leaves. */
    private val afterEachMainTask = AtomicReference<(() -> Unit)?>(null)

    private val main = Schedulers.from(Executor { task ->
        beforeNextMainTask.getAndSet(null)?.invoke()
        task.run()
        afterEachMainTask.get()?.invoke()
        mainRuns.incrementAndGet()
    })

    private val emitted = CopyOnWriteArrayList<Farm>()
    private val subscriptions = mutableListOf<Disposable>()
    private val rxErrors = CopyOnWriteArrayList<Throwable>()

    private val pufferfish = map.key(V4IdMap.FISHES, "Pufferfish")!!
    private val anchovy = map.key(V4IdMap.FISHES, "Anchovy")!!
    private val quartz = map.key(V4IdMap.MUSEUM, "QuartzMinerals")!!

    private fun repository() = FarmRepository(
            farmDao, preferences, LegacyChecklistAdapter(trackerDao, { map }), db.tableChanges(), main
    )

    private fun FarmRepository.recordSelectedFarmChanges() {
        subscriptions += getSelectedFarmChanges().subscribe { emitted += it }
    }

    @Before
    fun setUp() {
        preferences.edit().clear().commit()
        RxJavaPlugins.setErrorHandler { rxErrors += it }
    }

    @After
    fun close() {
        subscriptions.forEach(Disposable::dispose)
        db.close()
        // A refresh still reading when the database closed must not reach RxJavaPlugins.
        Thread.sleep(200)
        RxJavaPlugins.reset()
        preferences.edit().clear().commit()
        assertEquals(emptyList<Throwable>(), rxErrors)
    }

    /** Polls (idling the main looper) until [condition] holds or [millis] pass; returns whether it held. */
    private fun eventually(millis: Long = 5_000, condition: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return true
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
        return condition()
    }

    private fun assertEventually(message: String, condition: () -> Boolean) = assertTrue(message, eventually(condition = condition))

    /** Waits until no refresh has reached the main scheduler for 300 ms (setup writes have been refreshed). */
    private fun settle() {
        var last = -1
        while (last != mainRuns.get()) {
            last = mainRuns.get()
            Thread.sleep(300)
        }
    }

    /** Runs [writes] as one database transaction, so Room reports them as one change. */
    private fun inOneTransaction(writes: suspend () -> Unit) = db.runInTransaction { runBlocking { writes() } }

    /** Repository with farm 1 selected and "Pufferfish" checked by an old screen; returns the selected farm. */
    private fun loadedWithPufferfish(repo: FarmRepository): Farm {
        val farm = repo.getSelectedFarm().blockingGet()!!
        farm.fishes += "Pufferfish"
        repo.updateSelectedFarm(farm).blockingGet()
        settle()
        repo.recordSelectedFarmChanges()
        return farm
    }

    @Test
    fun aNewUiTickAndUntickShowInTheSameOldRepository() {
        val repo = repository()
        val farm = loadedWithPufferfish(repo)

        inOneTransaction {
            store.setCompleted(farm.id, quartz.domain, quartz.entityId, true)
            store.setCompleted(farm.id, pufferfish.domain, pufferfish.entityId, false)
        }

        assertEventually("museum items: ${farm.museumItems}") { farm.museumItems == setOf("QuartzMinerals") }
        assertEquals(emptySet<String>(), farm.fishes)
        assertSame(farm, repo.getSelectedFarm().blockingGet())
        settle()
        assertEquals(listOf(farm), emitted.toList())
    }

    @Test
    fun aNewUiFarmTypeChangeShowsInTheOldScreens() {
        val repo = repository()
        val before = repo.getSelectedFarm().blockingGet()!!
        settle()
        val row = farmDao.getAllFarms().blockingGet().single { it.id == before.id }

        runBlocking { store.updateContext(before.id, FarmContext.of(row).copy(farmType = FarmType.Forest)) }

        assertEventually("selected farm type") { repo.getSelectedFarm().blockingGet()!!.farmType == FarmType.Forest }
        assertEquals(listOf(FarmType.Forest), repo.getFarms().blockingGet().map { it.farmType })
        val after = repo.getSelectedFarm().blockingGet()!!
        assertEquals(before.name, after.name)
        assertSame(before.communityCenterItems, after.communityCenterItems)
        assertSame(before.museumItems, after.museumItems)
        assertSame(before.fishes, after.fishes)
    }

    @Test
    fun aStagedOldScreenTickIsNotClobbered() {
        val repo = repository()
        val farm = repo.getSelectedFarm().blockingGet()!!
        settle()

        // An old screen ticks Anchovy; its write is staged but not yet run.
        farm.fishes += "Anchovy"
        val pending = repo.updateSelectedFarm(farm)
        val runsBefore = mainRuns.get()
        runBlocking { store.setCompleted(farm.id, quartz.domain, quartz.entityId, true) }

        assertTrue("a refresh ran", eventually { mainRuns.get() > runsBefore })
        settle()
        assertTrue("Anchovy kept: ${farm.fishes}", "Anchovy" in farm.fishes)

        pending.blockingGet()
        assertEventually("both shown: ${farm.fishes} ${farm.museumItems}") {
            "Anchovy" in farm.fishes && "QuartzMinerals" in farm.museumItems
        }
        runBlocking {
            assertEquals(setOf(anchovy.entityId), store.completedIds(farm.id, anchovy.domain).first())
            assertEquals(setOf(quartz.entityId), store.completedIds(farm.id, quartz.domain).first())
        }
    }

    @Test
    fun aChangeOnAnotherFarmRefreshesItWithoutTouchingTheSelection() {
        farmDao.insertFarm(Farm("First", FarmType.Standard))
        farmDao.insertFarm(Farm("Second", FarmType.Standard))
        val repo = repository()
        val farms = repo.getFarms().blockingGet()
        assertEquals("First", repo.getSelectedFarm().blockingGet()!!.name)
        settle()
        repo.recordSelectedFarmChanges()

        runBlocking { store.setCompleted(farms[1].id, quartz.domain, quartz.entityId, true) }

        assertEventually("second farm shows it") {
            "QuartzMinerals" in repo.getFarms().blockingGet()[1].museumItems
        }
        assertEquals(emptySet<String>(), repo.getFarms().blockingGet()[0].museumItems)
        settle()
        assertEquals(emptyList<Farm>(), emitted.toList())
    }

    @Test
    fun oldScreenWritesCauseNoRefreshEmission() {
        val repo = repository()
        val farm = loadedWithPufferfish(repo)
        inOneTransaction {
            store.setCompleted(farm.id, quartz.domain, quartz.entityId, true)
            store.setCompleted(farm.id, pufferfish.domain, pufferfish.entityId, false)
        }
        assertEventually("first emission") { emitted.size == 1 }
        settle()

        val runsBefore = mainRuns.get()
        farm.fishes += "Anchovy"
        repo.updateSelectedFarm(farm).blockingGet()

        assertTrue("the old screen's write was refreshed", eventually { mainRuns.get() > runsBefore })
        eventually(1_000) { false }
        assertEquals(1, emitted.size)
        assertTrue("Anchovy" in farm.fishes)
    }

    /**
     * P1 (ASV-107): an old-screen tick staged and persisted between a refresh's read and its apply is never dropped,
     * not even for one apply, and both writes end up in `tracker_progress`. Guards the version check in
     * `LegacyChecklistAdapter.apply`.
     */
    @Test
    fun aTickPersistedDuringTheReadIsNeverDropped() {
        val repo = repository()
        val farm = repo.getSelectedFarm().blockingGet()!!
        settle()
        val dropped = AtomicInteger()
        beforeNextMainTask.set {
            farm.fishes += "Anchovy"
            repo.updateSelectedFarm(farm).blockingGet()
            afterEachMainTask.set { if ("Anchovy" !in farm.fishes) dropped.incrementAndGet() }
        }

        runBlocking { store.setCompleted(farm.id, quartz.domain, quartz.entityId, true) }

        assertEventually("both shown: ${farm.fishes} ${farm.museumItems}") {
            "Anchovy" in farm.fishes && "QuartzMinerals" in farm.museumItems
        }
        settle()
        assertEquals("applies that dropped Anchovy", 0, dropped.get())
        assertTrue("Anchovy" in farm.fishes && "QuartzMinerals" in farm.museumItems)
        runBlocking {
            assertEquals(setOf(anchovy.entityId), store.completedIds(farm.id, anchovy.domain).first())
            assertEquals(setOf(quartz.entityId), store.completedIds(farm.id, quartz.domain).first())
        }
    }

    /**
     * P2 (ASV-107): a tick in the farm's sets not yet staged when a refresh applies is kept, then saved and shown with
     * the new-UI write. Guards the unstaged-sets check in `LegacyChecklistAdapter.apply`.
     */
    @Test
    fun aTickNotYetStagedAtTheApplyIsKept() {
        val repo = repository()
        val farm = repo.getSelectedFarm().blockingGet()!!
        settle()
        val dropped = AtomicInteger()
        beforeNextMainTask.set {
            farm.fishes += "Anchovy"
            afterEachMainTask.set { if ("Anchovy" !in farm.fishes) dropped.incrementAndGet() }
        }

        runBlocking { store.setCompleted(farm.id, quartz.domain, quartz.entityId, true) }

        assertTrue("a refresh ran", eventually { mainRuns.get() > 0 && beforeNextMainTask.get() == null })
        settle()
        assertEquals("applies that dropped Anchovy", 0, dropped.get())
        repo.updateSelectedFarm(farm).blockingGet()
        assertEventually("both shown: ${farm.fishes} ${farm.museumItems}") {
            "Anchovy" in farm.fishes && "QuartzMinerals" in farm.museumItems
        }
        runBlocking {
            assertEquals(setOf(anchovy.entityId), store.completedIds(farm.id, anchovy.domain).first())
            assertEquals(setOf(quartz.entityId), store.completedIds(farm.id, quartz.domain).first())
        }
    }

    /**
     * P3 (ASV-107, PR #60 finding 1): an old screen ticks and unticks Anchovy before either persist runs, while a
     * refresh for a new-UI write skipped the farm. Neither persist writes, so no table change comes; the new-UI write
     * still shows.
     */
    @Test
    fun aNewUiWriteSkippedWhileATickWasPendingShowsWhenThePersistWritesNothing() {
        val repo = repository()
        val farm = repo.getSelectedFarm().blockingGet()!!
        settle()
        farm.fishes += "Anchovy"
        val tick = repo.updateSelectedFarm(farm)
        val runsBefore = mainRuns.get()
        runBlocking { store.setCompleted(farm.id, quartz.domain, quartz.entityId, true) }
        assertTrue("a refresh ran", eventually { mainRuns.get() > runsBefore })
        settle()
        assertEquals("skipped while pending", emptySet<String>(), farm.museumItems)

        farm.fishes -= "Anchovy"
        val untick = repo.updateSelectedFarm(farm)
        tick.blockingGet()
        untick.blockingGet()

        assertEventually("Quartz shown: ${farm.museumItems}") { "QuartzMinerals" in farm.museumItems }
        assertEquals(emptySet<String>(), farm.fishes)
        runBlocking {
            assertEquals(emptySet<String>(), store.completedIds(farm.id, anchovy.domain).first())
            assertEquals(setOf(quartz.entityId), store.completedIds(farm.id, quartz.domain).first())
        }
    }
}
