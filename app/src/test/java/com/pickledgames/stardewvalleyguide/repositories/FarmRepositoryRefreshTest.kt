package com.pickledgames.stardewvalleyguide.repositories

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.tableChanges
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.LegacyChecklistAdapter
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.models.Farm
import io.reactivex.Single
import io.reactivex.disposables.Disposable
import io.reactivex.plugins.RxJavaPlugins
import io.reactivex.schedulers.Schedulers
import io.reactivex.subjects.PublishSubject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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

    /**
     * Stands for the main thread (ASV-550). [main] runs each task on whichever thread scheduled it (a refresh's io
     * thread), so each task holds this lock. The rule for the test's reads: every iteration of the cache list
     * ([cachedFarms]) and every [eventually] condition and [assertEventually] message runs under it ([onMain]); any other
     * read of the repository's state comes only after [settle] or after an apply the test observed. Without it the test
     * thread's `.map { }` over the live cache list met a refresh's append (`ConcurrentModificationException`, CI on
     * #324, #325).
     */
    private val mainLock = Any()

    private val main = Schedulers.from(Executor { task ->
        synchronized(mainLock) {
            beforeNextMainTask.getAndSet(null)?.invoke()
            task.run()
            afterEachMainTask.get()?.invoke()
            mainRuns.incrementAndGet()
        }
    })

    /** Runs [read] as the main thread would: never during a main-scheduler task. */
    private fun <T> onMain(read: () -> T): T = synchronized(mainLock, read)

    /** A copy of the repository's cached farms, taken between main-scheduler tasks. */
    private fun FarmRepository.cachedFarms(): List<Farm> = onMain { getFarms().blockingGet().toList() }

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

    /** Polls (idling the main looper) until [condition], read [onMain], holds or [millis] pass; returns whether it held. */
    private fun eventually(millis: Long = 5_000, condition: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            if (onMain(condition)) return true
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
        return onMain(condition)
    }

    /** Fails with [message], built [onMain] after the wait (the state that failed), unless [condition] comes to hold. */
    private fun assertEventually(message: () -> String, condition: () -> Boolean) {
        if (!eventually(condition = condition)) fail(onMain(message))
    }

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

        assertEventually({ "museum items: ${farm.museumItems}" }) { farm.museumItems == setOf("QuartzMinerals") }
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

        assertEventually({ "selected farm type" }) { repo.getSelectedFarm().blockingGet()!!.farmType == FarmType.Forest }
        assertEquals(listOf(FarmType.Forest), repo.cachedFarms().map { it.farmType })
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
        assertEventually({ "both shown: ${farm.fishes} ${farm.museumItems}" }) {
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
        val farms = repo.cachedFarms()
        assertEquals("First", repo.getSelectedFarm().blockingGet()!!.name)
        settle()
        repo.recordSelectedFarmChanges()

        runBlocking { store.setCompleted(farms[1].id, quartz.domain, quartz.entityId, true) }

        assertEventually({ "second farm shows it" }) {
            "QuartzMinerals" in repo.cachedFarms()[1].museumItems
        }
        assertEquals(emptySet<String>(), repo.cachedFarms()[0].museumItems)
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
        assertEventually({ "first emission" }) { emitted.size == 1 }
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

        assertEventually({ "both shown: ${farm.fishes} ${farm.museumItems}" }) {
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
        assertEventually({ "both shown: ${farm.fishes} ${farm.museumItems}" }) {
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

        assertEventually({ "Quartz shown: ${farm.museumItems}" }) { "QuartzMinerals" in farm.museumItems }
        assertEquals(emptySet<String>(), farm.fishes)
        runBlocking {
            assertEquals(emptySet<String>(), store.completedIds(farm.id, anchovy.domain).first())
            assertEquals(setOf(quartz.entityId), store.completedIds(farm.id, quartz.domain).first())
        }
    }

    /**
     * P4 (ASV-107, PR #68 review): an old screen stages Quartz; the new UI checks Quartz and Anchovy in one
     * transaction, and the refresh skips the farm. The tick's persist then finds Quartz already completed and changes
     * no row, so Room reports nothing; Anchovy still shows.
     */
    @Test
    fun aNewUiWriteSkippedWhileATickWasPendingShowsWhenThePersistChangesNoRow() {
        val repo = repository()
        val farm = repo.getSelectedFarm().blockingGet()!!
        settle()
        farm.museumItems += "QuartzMinerals"
        val tick = repo.updateSelectedFarm(farm)
        val runsBefore = mainRuns.get()
        inOneTransaction {
            store.setCompleted(farm.id, quartz.domain, quartz.entityId, true)
            store.setCompleted(farm.id, anchovy.domain, anchovy.entityId, true)
        }
        assertTrue("a refresh ran", eventually { mainRuns.get() > runsBefore })
        settle()
        assertEquals("skipped while pending", emptySet<String>(), farm.fishes)

        tick.blockingGet()

        assertEventually({ "Anchovy shown: ${farm.fishes}" }) { "Anchovy" in farm.fishes }
        assertEquals(setOf("QuartzMinerals"), farm.museumItems)
        runBlocking {
            assertEquals(setOf(anchovy.entityId), store.completedIds(farm.id, anchovy.domain).first())
            assertEquals(setOf(quartz.entityId), store.completedIds(farm.id, quartz.domain).first())
        }
    }

    /**
     * ASV-532 (BACKLOG 13.1.1): a farm the new UI creates shows in the old screens' farms without a restart, with its
     * checklists tracked, so an old-screen tick on it is saved.
     */
    @Test
    fun aFarmCreatedThroughFarmStore_appearsInTheOldScreensFarms() {
        val repo = repository()
        val first = repo.getSelectedFarm().blockingGet()!!
        settle()
        repo.recordSelectedFarmChanges()

        val created = runBlocking { store.createFarm("Second", FarmType.Forest) }

        assertEventually({ "farms: ${repo.cachedFarms().map { it.id }}" }) {
            repo.cachedFarms().map { it.id } == listOf(first.id, created)
        }
        val farm = repo.cachedFarms()[1]
        assertEquals("Second", farm.name)
        assertEquals(FarmType.Forest, farm.farmType)
        assertSame("the selection stays", first, repo.getSelectedFarm().blockingGet())
        farm.fishes += "Pufferfish"
        repo.updateSelectedFarm(farm).blockingGet()
        runBlocking { assertEquals(setOf(pufferfish.entityId), store.completedIds(created, pufferfish.domain).first()) }
        settle()
        assertEquals(listOf(first.id, created), repo.cachedFarms().map { it.id })
        assertEquals(emptyList<Farm>(), emitted.toList())
    }

    /**
     * ASV-532 (BACKLOG 13.1.1): the selected farm deleted through the new UI leaves the old screens' farms; the
     * selection follows `SELECTED_FARM_ID` as `FarmStore.deleteFarm` left it (the first by name, "Alpha", not the
     * cache's first farm), emitted once; a later old-screen tick on the removed farm writes nothing.
     */
    @Test
    fun aFarmDeletedThroughFarmStore_leavesTheOldScreens_andTheSelectionFollows() {
        val primary = farmDao.insertFarm(Farm("Zed", FarmType.Standard))
        val selected = farmDao.insertFarm(Farm("Mid", FarmType.Standard))
        val alpha = farmDao.insertFarm(Farm("Alpha", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, selected).commit()
        val repo = repository()
        val removed = repo.getSelectedFarm().blockingGet()!!
        assertEquals(selected, removed.id)
        settle()
        repo.recordSelectedFarmChanges()

        assertTrue(runBlocking { store.deleteFarm(selected) })

        assertEventually({ "farms: ${repo.cachedFarms().map { it.id }}, emitted: ${emitted.map { it.id }}" }) {
            repo.cachedFarms().map { it.id } == listOf(primary, alpha) && emitted.isNotEmpty()
        }
        settle()
        assertEquals(alpha, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
        assertEquals("emitted once", listOf(alpha), emitted.map { it.id })
        assertEquals(alpha, repo.getSelectedFarm().blockingGet()!!.id)

        removed.fishes += "Pufferfish"
        assertEquals(0, repo.updateSelectedFarm(removed).blockingGet())
        settle()
        assertEquals(emptyList<Any>(), trackerDao.allRows(selected))
        assertEquals(listOf(primary, alpha), repo.cachedFarms().map { it.id })
    }

    /**
     * ASV-532: an old screen's `addFarm` that lands between a refresh's read and its apply is not taken for a farm the
     * new UI deleted: it is never missing from the cache after it was added, and it stays the selected farm.
     */
    @Test
    fun anOldScreenAddDuringARefreshsReadIsNeverRemoved() {
        val repo = repository()
        val farm = repo.getSelectedFarm().blockingGet()!!
        settle()
        val added = AtomicReference<Farm?>(null)
        val missing = AtomicInteger()
        beforeNextMainTask.set {
            added.set(repo.addFarm(Farm("Late", FarmType.Standard)).blockingGet())
            afterEachMainTask.set { if (repo.cachedFarms().none { it === added.get() }) missing.incrementAndGet() }
        }

        runBlocking { store.setCompleted(farm.id, quartz.domain, quartz.entityId, true) }

        assertEventually({ "added during the read, then refreshed" }) {
            added.get() != null && "QuartzMinerals" in farm.museumItems
        }
        settle()
        assertEquals("applies that dropped the added farm", 0, missing.get())
        assertEquals(listOf(farm.id, added.get()!!.id), repo.cachedFarms().map { it.id })
        assertSame(added.get(), repo.getSelectedFarm().blockingGet())
    }

    /**
     * ASV-532: a refresh that reads an old screen's new farm row before `addFarm` tracks it appends the farm; `addFarm`
     * then puts its own farm in that place, so the farm is listed once and selected.
     */
    @Test
    fun aRefreshThatAppendsAnOldScreensNewFarmFirst_leavesItListedOnce() {
        farmDao.insertFarm(Farm("First", FarmType.Standard))
        // Read before the insert: a refresh that applies before the hold below begins still counts.
        var before = 0
        val dao = delegatingDao(afterInsert = { id ->
            // The row is in, not yet tracked: hold the insert until a refresh has applied and appended it (the cache
            // is read only after an apply finished, while no other main task can run).
            val end = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < end && !(mainRuns.get() > before && cached(id))) Thread.sleep(10)
        })
        repoUnderTest = FarmRepository(dao, preferences, LegacyChecklistAdapter(trackerDao, { map }), db.tableChanges(), main)
        val repo = repoUnderTest!!
        repo.cachedFarms()
        settle()
        before = mainRuns.get()

        val added = repo.addFarm(Farm("Late", FarmType.Standard)).subscribeOn(Schedulers.io()).blockingGet()

        assertTrue("a refresh appended it before addFarm finished", appendedFirst)
        assertEquals(listOf("First", "Late"), repo.cachedFarms().map { it.name })
        assertSame(added, repo.getSelectedFarm().blockingGet())
        settle()
        assertEquals(listOf("First", "Late"), repo.cachedFarms().map { it.name })
    }

    private var repoUnderTest: FarmRepository? = null
    private var appendedFirst = false

    /** Whether the repository under test lists farm [id] now (read on the test's io thread, after an apply ran). */
    private fun cached(id: Long): Boolean {
        val listed = repoUnderTest?.cachedFarms()?.any { it.id == id } == true
        if (listed) appendedFirst = true
        return listed
    }

    /**
     * ASV-532: an old screen's delete whose row is gone before its cache update, while a refresh already removed the
     * farm, removes that farm only (by id), never the farm now at its old position.
     */
    @Test
    fun anOldScreenDeleteAfterARefreshRemovedTheFarm_removesOnlyThatFarm() {
        farmDao.insertFarm(Farm("A", FarmType.Standard))
        val b = farmDao.insertFarm(Farm("B", FarmType.Standard))
        farmDao.insertFarm(Farm("C", FarmType.Standard))
        // Read before the delete: a refresh that applies before the hold below begins still counts.
        var before = 0
        val dao = delegatingDao(afterDelete = { id ->
            // The row is gone, the cache not yet updated: hold the delete until a refresh has removed the farm.
            val end = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < end && !(mainRuns.get() > before && removedFirst(id))) Thread.sleep(10)
        })
        repoUnderTest = FarmRepository(dao, preferences, LegacyChecklistAdapter(trackerDao, { map }), db.tableChanges(), main)
        val repo = repoUnderTest!!
        val farms = repo.cachedFarms()
        settle()
        before = mainRuns.get()

        repo.deleteFarm(farms[1], 1).subscribeOn(Schedulers.io()).blockingAwait()

        assertTrue("a refresh removed B before the delete's cache update", refreshRemovedFirst)
        assertEquals(listOf("A", "C"), repo.cachedFarms().map { it.name })
        assertEquals("A", repo.getSelectedFarm().blockingGet()!!.name)
        settle()
        assertEquals(listOf("A", "C"), repo.cachedFarms().map { it.name })
        assertTrue(farmDao.getAllFarms().blockingGet().none { it.id == b })
    }

    private var refreshRemovedFirst = false

    /**
     * ASV-532 review B1: the Edit Farms screen keeps a copy of the farm list. After the new UI deletes B and a refresh
     * removes it, saving C at its stale position 2 neither crashes nor writes elsewhere, and saving the deleted B
     * writes nothing (no row under B's id, C kept); an unsaved copy at a position the cache no longer has writes nothing.
     */
    @Test
    fun anEditFarmsSaveFromAStaleList_neverCrashesNorLosesAFarm() {
        farmDao.insertFarm(Farm("A", FarmType.Standard))
        farmDao.insertFarm(Farm("B", FarmType.Standard))
        farmDao.insertFarm(Farm("C", FarmType.Standard))
        val repo = repository()
        val copied = repo.cachedFarms().map { it.copy() }
        settle()

        assertTrue(runBlocking { store.deleteFarm(copied[1].id) })
        assertEventually({ "B removed: ${repo.cachedFarms().map { it.name }}" }) {
            repo.cachedFarms().map { it.name } == listOf("A", "C")
        }

        repo.updateFarm(copied[2].copy(name = "C2"), 2).blockingGet()
        assertEquals(listOf("A", "C2"), repo.cachedFarms().map { it.name })

        val deleted = copied[1].copy(name = "B2", fishes = mutableSetOf("Pufferfish"))
        assertEquals(0, repo.updateFarm(deleted, 1).blockingGet())
        assertEquals(0, repo.updateFarm(Farm("Unsaved", FarmType.Standard), 5).blockingGet())
        repo.deleteFarm(Farm("Unsaved", FarmType.Standard), 5).blockingAwait()
        assertEquals(listOf("A", "C2"), repo.cachedFarms().map { it.name })
        assertEquals(listOf("A", "C2"), farmDao.getAllFarms().blockingGet().map { it.name })
        settle()
        assertEquals(listOf("A", "C2"), repo.cachedFarms().map { it.name })
        assertEquals(emptyList<Any>(), trackerDao.allRows(copied[1].id))
        assertEquals(listOf("A", "C2"), farmDao.getAllFarms().blockingGet().map { it.name })
    }

    /** ASV-532 review: a new-UI delete of a farm above the selection keeps the same farm selected (re-indexed). */
    @Test
    fun aNewUiDeleteAboveTheSelection_keepsTheSameFarmSelected() {
        val p = farmDao.insertFarm(Farm("P", FarmType.Standard))
        val b = farmDao.insertFarm(Farm("B", FarmType.Standard))
        val s = farmDao.insertFarm(Farm("S", FarmType.Standard))
        val t = farmDao.insertFarm(Farm("T", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, s).commit()
        val repo = repository()
        assertEquals(s, repo.getSelectedFarm().blockingGet()!!.id)
        settle()
        repo.recordSelectedFarmChanges()

        assertTrue(runBlocking { store.deleteFarm(b) })

        assertEventually({ "farms: ${repo.cachedFarms().map { it.id }}" }) {
            repo.cachedFarms().map { it.id } == listOf(p, s, t)
        }
        assertEquals(s, repo.getSelectedFarm().blockingGet()!!.id)
        settle()
        assertEquals(s, repo.getSelectedFarm().blockingGet()!!.id)
        assertEquals(emptyList<Farm>(), emitted.toList())
    }

    /**
     * ASV-532 review: a farm an old screen added, which the new UI deletes before any refresh ran, is removed by the
     * next refresh (its id is in that refresh's snapshot of the old screens' inserts).
     */
    @Test
    fun anOldScreenAddTheNewUiDeletesBeforeARefresh_isRemovedByThatRefresh() {
        farmDao.insertFarm(Farm("A", FarmType.Standard))
        val changes = PublishSubject.create<Unit>()
        val repo = FarmRepository(farmDao, preferences, LegacyChecklistAdapter(trackerDao, { map }), changes, main)
        repo.cachedFarms()
        val late = repo.addFarm(Farm("Late", FarmType.Standard)).blockingGet()
        assertEquals(listOf("A", "Late"), repo.cachedFarms().map { it.name })
        assertTrue(runBlocking { store.deleteFarm(late.id) })

        changes.onNext(Unit)

        assertEventually({ "Late removed: ${repo.cachedFarms().map { it.name }}" }) {
            repo.cachedFarms().map { it.name } == listOf("A")
        }
    }

    /**
     * ASV-532 review: an old screen's add that lands after a refresh's farm read and before that refresh would take its
     * snapshot of the old screens' inserts is kept (the snapshot is taken before the read).
     */
    @Test
    fun anOldScreenAddDuringARefreshsFarmRead_isKept() {
        farmDao.insertFarm(Farm("A", FarmType.Standard))
        val changes = PublishSubject.create<Unit>()
        val armed = AtomicBoolean(false)
        val added = AtomicReference<Farm?>(null)
        lateinit var repo: FarmRepository
        val dao = delegatingDao(afterGetAll = {
            if (armed.getAndSet(false)) added.set(repo.addFarm(Farm("Late", FarmType.Standard)).blockingGet())
        })
        repo = FarmRepository(dao, preferences, LegacyChecklistAdapter(trackerDao, { map }), changes, main)
        repo.cachedFarms()
        armed.set(true)
        val runsBefore = mainRuns.get()

        changes.onNext(Unit)

        // The add's own cache update is one main task, the refresh's apply the next.
        assertEventually({ "the refresh applied after the add" }) { added.get() != null && mainRuns.get() >= runsBefore + 2 }
        assertEquals(listOf("A", "Late"), repo.cachedFarms().map { it.name })
        assertSame(added.get(), repo.getSelectedFarm().blockingGet())
    }

    /**
     * ASV-532 review N2: an old-screen delete of the farm the new UI chose meanwhile (`SELECTED_FARM_ID` names it, the
     * old screens' selection is another farm) writes the old screens' selection back, so both UIs agree.
     */
    @Test
    fun anOldScreenDeleteOfTheNewUisChoice_writesTheOldScreensSelectionBack() {
        farmDao.insertFarm(Farm("A", FarmType.Standard))
        val b = farmDao.insertFarm(Farm("B", FarmType.Standard))
        val c = farmDao.insertFarm(Farm("C", FarmType.Standard))
        val repo = FarmRepository(farmDao, preferences, LegacyChecklistAdapter(trackerDao, { map }))
        val farms = repo.cachedFarms()
        assertEquals(b, repo.toggleSelectedFarm(FarmRepository.RIGHT).blockingGet().id)
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, c).commit()

        repo.deleteFarm(farms[2], 2).blockingAwait()

        assertEquals("the old screens' selection, not the first farm", b, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
        assertEquals(b, repo.getSelectedFarm().blockingGet()!!.id)
    }

    /** ASV-532 review N2, negative: an old-screen delete of a farm `SELECTED_FARM_ID` does not name writes no selection. */
    @Test
    fun anOldScreenDeleteOfAnotherFarm_leavesTheNewUisChoice() {
        farmDao.insertFarm(Farm("A", FarmType.Standard))
        val b = farmDao.insertFarm(Farm("B", FarmType.Standard))
        val c = farmDao.insertFarm(Farm("C", FarmType.Standard))
        val repo = FarmRepository(farmDao, preferences, LegacyChecklistAdapter(trackerDao, { map }))
        val farms = repo.cachedFarms()
        assertEquals(b, repo.toggleSelectedFarm(FarmRepository.RIGHT).blockingGet().id)
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, c).commit()

        repo.deleteFarm(farms[0], 0).blockingAwait()

        assertEquals(c, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
        assertEquals(b, repo.getSelectedFarm().blockingGet()!!.id)
    }

    /**
     * ASV-532 review: a refresh whose read fails after it loaded a farm the new UI made leaves no trace in the adapter,
     * so the next refresh loads and appends that farm (it is never tracked but uncached until a restart).
     */
    @Test
    fun aRefreshThatFailsAfterLoadingANewFarm_letsTheNextRefreshAppendIt() {
        farmDao.insertFarm(Farm("A", FarmType.Standard))
        val changes = PublishSubject.create<Unit>()
        val failNextRead = AtomicBoolean(false)
        val failedReads = AtomicInteger()
        val dao = object : FarmDao() {
            override fun getAllFarms(): Single<List<Farm>> = Single.fromCallable {
                val rows = farmDao.getAllFarms().blockingGet()
                if (!failNextRead.getAndSet(false)) return@fromCallable rows
                // The new farm first, then a row whose read throws: the refresh loads the new farm, then fails.
                val newFarm = rows.single { it.name == "New" }
                object : AbstractList<Farm>() {
                    override val size = 2
                    override fun get(index: Int): Farm {
                        if (index == 0) return newFarm
                        failedReads.incrementAndGet()
                        throw IllegalStateException("read failed")
                    }
                }
            }
            override fun observeFarms(): Flow<List<Farm>> = farmDao.observeFarms()
            override fun insertFarm(farm: Farm): Long = farmDao.insertFarm(farm)
            override fun deleteFarm(farm: Farm) = farmDao.deleteFarm(farm)
            override fun updateFarm(farm: Farm): Int = farmDao.updateFarm(farm)
            override fun updateNameAndType(id: Long, name: String, farmType: String): Int =
                    farmDao.updateNameAndType(id, name, farmType)
            override fun updateContext(id: Long, day: Int, season: String, year: Int, farmType: String, route: String,
                    remixedBundles: Boolean, gingerIslandUnlocked: Boolean, playerCount: Int,
                    enabledPacks: String): Int = farmDao.updateContext(id, day, season, year, farmType, route,
                    remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks)
            override suspend fun countFarms(): Int = error("unused")
            override suspend fun insertRowSuspending(farm: Farm): Long = error("unused")
            override fun farmById(id: Long): Farm? = farmDao.farmById(id)
            override fun primaryFarmId(): Long? = farmDao.primaryFarmId()
            override fun insertRow(farm: Farm): Long = error("unused")
            override fun deleteRow(farm: Farm) = error("unused")
            override fun deleteTrackerRows(farmId: Long) = error("unused")
            override fun deleteLegacyRows(farmId: Long) = error("unused")
        }
        val repo = FarmRepository(dao, preferences, LegacyChecklistAdapter(trackerDao, { map }), changes, main)
        repo.cachedFarms()
        val created = runBlocking { store.createFarm("New", FarmType.Standard) }
        failNextRead.set(true)

        changes.onNext(Unit)
        changes.onNext(Unit)

        assertEventually({ "New appended after the failed read: ${repo.cachedFarms().map { it.name }}" }) {
            failedReads.get() == 1 && repo.cachedFarms().map { it.id }.contains(created)
        }
        assertEquals(listOf("A", "New"), repo.cachedFarms().map { it.name })
    }

    /** Whether the repository under test no longer lists farm [id] (read on the test's io thread, after an apply ran). */
    private fun removedFirst(id: Long): Boolean {
        val gone = repoUnderTest?.cachedFarms()?.none { it.id == id } == true
        if (gone) refreshRemovedFirst = true
        return gone
    }

    /** [farmDao] with [afterInsert] / [afterDelete] run after each `insertFarm` / `deleteFarm`, before it returns. */
    private fun delegatingDao(
            afterInsert: (Long) -> Unit = {}, afterDelete: (Long) -> Unit = {}, afterGetAll: () -> Unit = {}
    ) = object : FarmDao() {
        override fun getAllFarms(): Single<List<Farm>> =
                Single.fromCallable { farmDao.getAllFarms().blockingGet().also { afterGetAll() } }
        override fun observeFarms(): Flow<List<Farm>> = farmDao.observeFarms()
        override fun insertFarm(farm: Farm): Long = farmDao.insertFarm(farm).also(afterInsert)
        override fun deleteFarm(farm: Farm) = farmDao.deleteFarm(farm).also { afterDelete(farm.id) }
        override fun updateFarm(farm: Farm): Int = farmDao.updateFarm(farm)
        override fun updateNameAndType(id: Long, name: String, farmType: String): Int =
                farmDao.updateNameAndType(id, name, farmType)
        override fun updateContext(id: Long, day: Int, season: String, year: Int, farmType: String, route: String,
                remixedBundles: Boolean, gingerIslandUnlocked: Boolean, playerCount: Int,
                enabledPacks: String): Int = farmDao.updateContext(id, day, season, year, farmType, route,
                remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks)
        override suspend fun countFarms(): Int = error("unused")
        override suspend fun insertRowSuspending(farm: Farm): Long = error("unused")
        override fun farmById(id: Long): Farm? = farmDao.farmById(id)
        override fun primaryFarmId(): Long? = farmDao.primaryFarmId()
        override fun insertRow(farm: Farm): Long = error("unused")
        override fun deleteRow(farm: Farm) = error("unused")
        override fun deleteTrackerRows(farmId: Long) = error("unused")
        override fun deleteLegacyRows(farmId: Long) = error("unused")
    }

    /**
     * ASV-107 (D10): `addFarm` subscribed on io, with the production main scheduler. The caller disposes after the row
     * is inserted and before the main looper runs: the farm still reaches the cache, the subscriber gets nothing, and
     * nothing reaches `RxJavaPlugins`.
     */
    @Test
    fun anAddedFarmReachesTheCacheEvenWhenTheCallerDisposed() {
        // A saved farm, so the first load finds it and inserts no first farm. That insert is no longer the blocking
        // `insertFarm` held below but `FarmDao.insertFirstFarmIfEmpty` (ASV-333, 11.1.6), whose count and suspend insert
        // this fake leaves unused (they throw): the seed keeps the first load off that path, so the only `insertFarm`
        // call the fake holds is `addFarm`'s, and the cache starts at one farm.
        farmDao.insertFarm(Farm("First", FarmType.Standard))
        val inserted = CountDownLatch(1)
        val release = CountDownLatch(1)
        val dao = object : FarmDao() {
            override fun getAllFarms(): Single<List<Farm>> = farmDao.getAllFarms()
            override fun observeFarms(): Flow<List<Farm>> = farmDao.observeFarms()
            override fun insertFarm(farm: Farm): Long {
                val id = farmDao.insertFarm(farm)
                inserted.countDown()
                // An uninterruptible wait, like Room's blocking writes: the dispose interrupts this thread.
                var interrupted = false
                while (true) {
                    try {
                        release.await(5, TimeUnit.SECONDS)
                        break
                    } catch (e: InterruptedException) {
                        interrupted = true
                    }
                }
                if (interrupted) Thread.currentThread().interrupt()
                return id
            }
            override fun deleteFarm(farm: Farm) = farmDao.deleteFarm(farm)
            override fun updateFarm(farm: Farm): Int = farmDao.updateFarm(farm)
            override fun updateNameAndType(id: Long, name: String, farmType: String): Int =
                    farmDao.updateNameAndType(id, name, farmType)
            override fun updateContext(id: Long, day: Int, season: String, year: Int, farmType: String, route: String,
                    remixedBundles: Boolean, gingerIslandUnlocked: Boolean, playerCount: Int,
                    enabledPacks: String): Int = farmDao.updateContext(id, day, season, year, farmType, route,
                    remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks)
            override suspend fun countFarms(): Int = error("unused")
            override suspend fun insertRowSuspending(farm: Farm): Long = error("unused")
            override fun farmById(id: Long): Farm? = error("unused")
            override fun primaryFarmId(): Long? = error("unused")
            override fun insertRow(farm: Farm): Long = error("unused")
            override fun deleteRow(farm: Farm) = error("unused")
            override fun deleteTrackerRows(farmId: Long) = error("unused")
            override fun deleteLegacyRows(farmId: Long) = error("unused")
        }
        val repo = FarmRepository(dao, preferences, LegacyChecklistAdapter(trackerDao, { map }))
        assertEquals(1, repo.cachedFarms().size)
        val received = CopyOnWriteArrayList<Any>()
        val subscription = repo.addFarm(Farm("New", FarmType.Standard))
                .subscribeOn(Schedulers.io())
                .subscribe({ received += it }, { received += it })
        assertTrue(inserted.await(5, TimeUnit.SECONDS))

        subscription.dispose()
        release.countDown()

        assertEventually({ "cache has the new farm" }) { repo.cachedFarms().any { it.name == "New" } }
        assertEquals(2, repo.cachedFarms().size)
        assertEquals(2, farmDao.getAllFarms().blockingGet().size)
        assertEquals(emptyList<Any>(), received.toList())
    }

    /**
     * ASV-550: the harness itself. A read under [onMain] never overlaps a main-scheduler task: a refresh that becomes
     * ready mid-read applies only after it. Fails (no wait, or a `ConcurrentModificationException`) if [main]'s tasks
     * stop holding [mainLock].
     */
    @Test
    fun aReadOnMain_neverOverlapsARefreshsApply() {
        farmDao.insertFarm(Farm("A", FarmType.Standard))
        farmDao.insertFarm(Farm("B", FarmType.Standard))
        val repo = repository()
        repo.cachedFarms()
        settle()
        val applied = CountDownLatch(1)
        afterEachMainTask.set { applied.countDown() }

        val appliedDuringTheRead = onMain {
            val farms = repo.getFarms().blockingGet().iterator()
            farms.next()
            runBlocking { store.createFarm("New", FarmType.Standard) }
            val during = applied.await(200, TimeUnit.MILLISECONDS)
            farms.next()
            during
        }

        assertFalse("an apply ran during the read", appliedDuringTheRead)
        assertEventually({ "farms: ${repo.cachedFarms().map { it.name }}" }) {
            repo.cachedFarms().map { it.name } == listOf("A", "B", "New")
        }
    }
}
