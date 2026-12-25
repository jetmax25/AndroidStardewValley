package com.pickledgames.stardewvalleyguide.repositories

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import android.content.SharedPreferences
import android.os.Looper
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.LegacyChecklistAdapter
import com.pickledgames.stardewvalleyguide.models.Farm
import io.reactivex.BackpressureStrategy
import io.reactivex.Completable
import io.reactivex.Maybe
import io.reactivex.Observable
import io.reactivex.Scheduler
import io.reactivex.Single
import io.reactivex.SingleEmitter
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import io.reactivex.subjects.PublishSubject
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap

/**
 * The old screens' farms (RxJava). Since DB v5 (ASV-006) each farm's checklist sets are read from and written to
 * `tracker_progress` (and `legacy_unmapped`) through [checklists]. A checklist tick ([updateSelectedFarm]) writes only
 * those tables; only the Edit Farms dialog ([updateFarm]) writes the farm row, and only its name and type (ASV-101).
 * The new UI uses `farm.FarmStore`. [FarmStore.SELECTED_FARM_ID] stays the current-farm source for both.
 *
 * Live refresh (ASV-104): after the first load, each emission of [changes] (Room reporting a write to the farm
 * tables, `database.tableChanges`) re-reads every cached farm's name, type and checklists off the main thread, then on
 * [mainScheduler] shows them in the cached farms: the checklist sets are updated in place (screens hold those set
 * instances) and a farm whose name or type changed is replaced by a copy sharing its sets. A farm with an old-screen
 * change staged and not yet persisted, or staged during the read, is skipped; its persist triggers the next refresh.
 * When the selected farm changed it is emitted once on [getSelectedFarmChanges]. The old screens' own writes read back
 * unchanged and emit nothing. A farm skipped while a change was pending whose persist then writes nothing (a tick and
 * untick before the persist ran) gets one more refresh, since no table change will come (ASV-107).
 *
 * New and deleted farms (ASV-532, BACKLOG 13.1.1): a refresh also reads the farm rows the adapter does not track (a
 * farm the new UI's `FarmStore.createFarm` made), loads their checklists ([LegacyChecklistAdapter.load], as [load]
 * does) and appends them; a cached farm whose row is gone (the new UI's `FarmStore.deleteFarm`) is removed and
 * forgotten by the adapter, so a later old-screen tick on it writes nothing ([updateSelectedFarm]). When the removed
 * farm was selected, the selection follows [FarmStore.SELECTED_FARM_ID] as `FarmStore.deleteFarm` leaves it (emitted once on
 * [getSelectedFarmChanges]). A farm this repository's own [addFarm] inserted after a refresh's read is never removed
 * by that refresh ([ownInserts]).
 *
 * Threads (ASV-107): after the first load, [farms] is written and [selectedFarmSubject] emits only on the main thread.
 * The writers' database work runs on the caller's thread (io); their cache update then runs on [mainScheduler], or at
 * once when the caller is already on the main thread, and the returned `Single` succeeds after it. That cache update
 * runs even if the caller disposed meanwhile, so the cache never misses a saved farm.
 */
class FarmRepository(
        private val farmDao: FarmDao,
        private val sharedPreferences: SharedPreferences,
        private val checklists: LegacyChecklistAdapter,
        private val changes: Observable<Unit> = Observable.never(),
        private val mainScheduler: Scheduler = AndroidSchedulers.mainThread()
) {

    private val farms: MutableList<Farm> = mutableListOf()
    private var selectedFarmSubject: PublishSubject<Farm> = PublishSubject.create()

    /** Guards the first load of [farms] ([getFarms]); [loaded] publishes its result to the lock-free fast path. */
    private val loadLock = Any()
    @Volatile
    private var loaded = false

    /** The selection: [selectedFarmIndex] in [farms] and that farm's id, always changed together (ASV-102). */
    private var selectedFarmIndex: Int = 0
    private var selectedFarmId: Long = sharedPreferences.getLong(FarmStore.SELECTED_FARM_ID, -1)

    /** The live refresh ([refreshes]), started once by the first successful load; lives as long as the repository. */
    private var refreshing: Disposable? = null

    /** Asks for one more refresh: a farm was skipped because the old screens staged during the read (ASV-104). */
    private val retries: PublishSubject<Unit> = PublishSubject.create()

    /**
     * Farms [addFarm] inserted that a refresh's read may have missed (ASV-532): a refresh takes a snapshot of this set
     * before its read (each of those rows was inserted before the snapshot, so the read holds it) and drops those ids
     * after its apply; an id added after the snapshot keeps its farm from being taken for a deleted one.
     */
    private val ownInserts: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    /** Farms a refresh skipped while an old-screen change was pending and no persist has settled since (ASV-107). */
    private val skippedWhilePending: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    /**
     * Runs [block] on the main thread and succeeds this emitter with its result: at once when already on the main
     * thread (a caller blocking there, as tests do, must not wait on a queued task), else on [mainScheduler]. The task
     * runs even if the subscriber disposed; an error goes to the subscriber or is dropped, never to `RxJavaPlugins`.
     */
    private fun <T : Any> SingleEmitter<T>.finishOnMain(block: () -> T) {
        val task = Runnable {
            val value = try {
                block()
            } catch (e: Exception) {
                tryOnError(e)
                return@Runnable
            }
            onSuccess(value)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) task.run() else mainScheduler.scheduleDirect(task)
    }

    /**
     * Runs [block], a writer's database work on the caller's thread. Returns false when it threw; the error then goes
     * to the subscriber or is dropped (a disposed caller), never to `RxJavaPlugins`.
     */
    private inline fun <T : Any> SingleEmitter<T>.io(block: () -> Unit): Boolean = try {
        block()
        true
    } catch (e: Exception) {
        tryOnError(e)
        false
    }

    /**
     * After a persist of farm [farmId]: when a refresh skipped the farm while a change was pending and nothing is
     * pending now, the skip is settled with one more refresh (ASV-107). Always, not only when the persist had nothing
     * to write: a persist can change no row (a tick undone before it ran, or a row the new UI already wrote the same
     * way), and then Room reports no change that would refresh the farm. Main thread.
     */
    private fun settled(farmId: Long) {
        if (farmId !in skippedWhilePending || checklists.isPending(farmId)) return
        skippedWhilePending.remove(farmId)
        retries.onNext(Unit)
    }

    /** Selects [farm] at [index] and writes its id to [FarmStore.SELECTED_FARM_ID]. */
    private fun select(farm: Farm, index: Int) {
        selectedFarmIndex = index
        selectedFarmId = farm.id
        sharedPreferences.edit().putLong(FarmStore.SELECTED_FARM_ID, farm.id).apply()
    }

    /**
     * The farm the Edit Farms screen means by [farm] at [position]. Id 0 is never a saved farm (Room ids start at 1):
     * it is an unsaved copy the screen listed, so the cached farm at [position] is the real one, or null when the
     * cache no longer has that position (a refresh removed a farm the screen's copied list still shows, ASV-532). A
     * non-zero id is used as given.
     */
    private fun resolve(farm: Farm, position: Int): Farm? = if (farm.id == 0L) farms.getOrNull(position) else farm

    fun toggleSelectedFarm(direction: Int): Single<Farm> {
        return getFarms()
                .map { f ->
                    if (direction == LEFT) {
                        selectedFarmIndex = if (selectedFarmIndex - 1 < 0) f.size - 1 else selectedFarmIndex - 1
                    } else if (direction == RIGHT) {
                        selectedFarmIndex = if (selectedFarmIndex + 1 == f.size) 0 else selectedFarmIndex + 1
                    }

                    val farm = f[selectedFarmIndex]
                    select(farm, selectedFarmIndex)
                    selectedFarmSubject.onNext(farm)
                    return@map farm
                }
    }

    /**
     * Saves an old screen's checklist tick on the selected [farm]: its checklist sets go to `tracker_progress` /
     * `legacy_unmapped` only. The farm row is not written, so a name or type saved elsewhere (the new UI's
     * `FarmStore.updateContext`) is never overwritten with this screen's cached copy (ASV-101). Emits 0, the number of
     * farm rows written; no caller reads it.
     */
    fun updateSelectedFarm(farm: Farm): Single<Int> {
        // A farm the adapter no longer tracks was deleted (here or by the new UI, ASV-532): its tick writes nothing.
        if (checklists.version(farm.id) < 0) return Single.just(0)
        checklists.stage(farm)
        return Single.create<Int> { emitter ->
            if (!emitter.io { checklists.persist(farm.id) }) return@create
            emitter.finishOnMain {
                // By id: the selection may have moved to another farm since the tick.
                val index = farms.indexOfFirst { it.id == farm.id }
                if (index >= 0) farms[index] = farm
                settled(farm.id)
                0
            }
        }
    }

    fun getSelectedFarm(): Single<Farm?> {
        return getFarms()
                .map { f ->
                    if (f.isEmpty()) {
                        return@map null
                    }

                    var index = selectedFarmIndex

                    if (index < 0) {
                        index = 0
                    }

                    if (index >= f.size) {
                        index = f.size - 1
                    }

                    f[index]
                }
    }

    fun getSelectedFarmChanges(): Observable<Farm> {
        return selectedFarmSubject
    }

    /**
     * Saves the Edit Farms dialog's edit of the farm at [position]: its name and type on the farm row, its checklists
     * through [checklists]. A [farm] with id 0 (an unsaved copy the screen listed) is saved on the cached farm at
     * [position], with that farm's id; a non-zero id is used as given (ASV-102). A farm the adapter no longer tracks
     * (deleted here or by the new UI, ASV-532) writes nothing and emits 0; the cache is updated by id, never by
     * [position], since the screen's copied list may be stale.
     */
    fun updateFarm(farm: Farm, position: Int): Single<Int> {
        val target = if (farm.id == 0L) {
            farm.copy(id = (resolve(farm, position) ?: return Single.just(0)).id)
        } else {
            farm
        }
        if (checklists.version(target.id) < 0) return Single.just(0)
        checklists.stage(target)
        return Single.create<Int> { emitter ->
            var updated = 0
            if (!emitter.io {
                        updated = farmDao.updateFarm(target)
                        checklists.persist(target.id)
                    }) return@create
            emitter.finishOnMain {
                // By id: a refresh may have removed or moved farms since the screen copied its list (ASV-532).
                val index = farms.indexOfFirst { it.id == target.id }
                if (index >= 0) farms[index] = target
                settled(target.id)
                updated
            }
        }
    }

    /**
     * Deletes the farm at [position]. A [farm] with id 0 (an unsaved copy the screen listed) deletes the cached farm
     * at [position]; a non-zero id is used as given. If it was the selected farm, the first remaining farm is selected,
     * written to [FarmStore.SELECTED_FARM_ID] and emitted on [getSelectedFarmChanges]; if it sat above the selection, the same
     * farm stays selected (ASV-102). The cached farm is resolved when this is called (the screens call it on the main
     * thread), as [updateFarm] does; an unsaved copy at a [position] the cache no longer has (a refresh removed a farm
     * the screen's copied list still shows) deletes nothing and completes (ASV-532). When another farm was selected
     * but [FarmStore.SELECTED_FARM_ID] names the deleted one (the new UI chose it meanwhile), the old screens' selection is
     * written back to [FarmStore.SELECTED_FARM_ID], so both UIs agree (ASV-532).
     */
    fun deleteFarm(farm: Farm, position: Int): Completable {
        val target = resolve(farm, position) ?: return Completable.complete()
        return Single.create<Unit> { emitter ->
            if (!emitter.io {
                        farmDao.deleteFarm(target)
                        checklists.forget(target.id)
                    }) return@create
            emitter.finishOnMain {
                skippedWhilePending.remove(target.id)
                ownInserts.remove(target.id)
                // By id: a refresh may have removed it already, or moved it, since the call (ASV-532).
                val index = farms.indexOfFirst { it.id == target.id }
                if (index >= 0) farms.removeAt(index)
                if (target.id == selectedFarmId) {
                    if (farms.isNotEmpty()) {
                        select(farms[0], 0)
                        selectedFarmSubject.onNext(farms[0])
                    }
                } else {
                    farms.indexOfFirst { it.id == selectedFarmId }.takeIf { it >= 0 }?.let { selectedFarmIndex = it }
                    // The new UI chose the deleted farm meanwhile: both UIs agree on the old screens' selection.
                    if (sharedPreferences.getLong(FarmStore.SELECTED_FARM_ID, -1) == target.id && farms.isNotEmpty()) {
                        val i = selectedFarmIndex.coerceIn(farms.indices)
                        select(farms[i], i)
                    }
                }
            }
        }.ignoreElement()
    }

    fun addFarm(farm: Farm): Single<Farm> {
        return Single.create<Farm> { emitter ->
            var farmWithId: Farm? = null
            if (!emitter.io { farmWithId = insert(farm).also { ownInserts += it.id } }) return@create
            val added = farmWithId!!
            emitter.finishOnMain {
                // A refresh may have appended it already (its read ran before the adapter tracked it, ASV-532).
                val index = farms.indexOfFirst { it.id == added.id }
                if (index >= 0) farms[index] = added else farms.add(added)
                select(added, farms.indexOf(added))
                added
            }
        }
    }

    /** Inserts [farm]'s row and tracks its (empty) checklists; returns it with its id. Blocking. */
    private fun insert(farm: Farm): Farm = tracked(farm, farmDao.insertFarm(farm))

    /** [farm] with its new row [id], its (empty) checklists tracked. */
    private fun tracked(farm: Farm, id: Long): Farm {
        val farmWithId = Farm(farm.name, farm.farmType, farm.communityCenterItems, farm.fishes, farm.museumItems, id)
        checklists.track(farmWithId)
        return farmWithId
    }

    /**
     * The cached farms. The first call loads them once per repository (ASV-103): concurrent first callers (the
     * checklists view pager creates two tabs at once, each loading on `Schedulers.io()`) wait on [loadLock] and share
     * that one load, and the default "Unnamed" farm is inserted only when that load reads no farm (and, in the same
     * transaction as the insert, the table is still empty: ASV-333). A load that fails
     * leaves the cache empty, so the next caller retries; a
     * load whose caller disposed mid-way (an interrupted io thread) is dropped quietly, not reported to `RxJavaPlugins`. Later calls return the cache without touching the database.
     */
    fun getFarms(): Single<List<Farm>> {
        if (loaded && farms.isNotEmpty()) return Single.just(farms)
        return Single.create<List<Farm>> { emitter ->
            val result = try {
                synchronized(loadLock) {
                    if (farms.isEmpty()) load()
                    farms
                }
            } catch (e: Exception) {
                // A caller that disposed mid-load interrupts this thread and blockingGet throws; tryOnError drops the
                // error instead of sending it to RxJavaPlugins, which would crash the app (no global handler).
                emitter.tryOnError(e)
                return@create
            }
            emitter.onSuccess(result)
        }
    }

    /**
     * Fills [farms] from the database (adding the default farm to an empty one) and syncs the selection. Runs under
     * [loadLock] on the first caller's thread: the one write to [farms] off the main thread. Only first-load callers
     * take [loadLock]; the other writers do not, but the screens that call them (Edit Farms, the checklists) have
     * loaded first.
     */
    private fun load() {
        val saved = farmDao.getAllFarms().blockingGet()
        saved.forEach(checklists::load)
        farms.addAll(saved)
        if (farms.isEmpty()) {
            // Not addFarm: its cache update would wait for the main thread, which may be blocked on this load.
            // ASV-333: the read and the insert are one transaction, shared with the new shell's FarmStore.ensureFirstFarm.
            val default = Farm("Unnamed", FarmType.Standard)
            val id = runBlocking { farmDao.insertFirstFarmIfEmpty(default) }
            if (id != null) {
                val farm = tracked(default, id)
                farms.add(farm)
                select(farm, farms.size - 1)
            } else {
                // Another writer (the new shell) made the first farm after our read: use the stored one.
                val stored = farmDao.getAllFarms().blockingGet()
                stored.forEach(checklists::load)
                farms.addAll(stored)
            }
        }

        for (i in farms.indices) {
            if (farms[i].id == selectedFarmId) {
                selectedFarmIndex = i
                break
            }
        }
        // A restored id that names no farm falls back to the farm at the index, so both stay in step.
        farms.getOrNull(selectedFarmIndex)?.let { selectedFarmId = it.id }
        loaded = true
        if (refreshing == null) refreshing = refreshes()
    }

    /** One farm as a refresh read it, with the [LegacyChecklistAdapter.version] taken before the read. */
    private class ReadFarm(val id: Long, val version: Long, val name: String, val farmType: FarmType,
                           val checklists: Map<String, Set<String>>)

    /**
     * One refresh's read (ASV-532): the tracked farms ([tracked]), the farm rows the adapter did not track, loaded
     * ([added]), every farm row's id ([ids]), and the [ownInserts] snapshot taken before the read ([seenInserts]).
     */
    private class Read(val tracked: List<ReadFarm>, val added: List<Farm>, val ids: Set<Long>, val seenInserts: Set<Long>)

    /**
     * Runs the refreshes one after another, never overlapping. Changes that arrive while one runs collapse into at
     * most two more refreshes (one queued plus the `LATEST` slot): each refresh reads the whole state when it starts,
     * so the latest change covers the earlier ones. A failed refresh is dropped (the next change refreshes again);
     * nothing reaches `RxJavaPlugins`.
     */
    private fun refreshes(): Disposable = changes.mergeWith(retries)
            .toFlowable(BackpressureStrategy.LATEST)
            .concatMapMaybe({ refresh() }, 1)
            .subscribe({}, {})

    /** Reads every cached farm on `Schedulers.io()`, then applies the result on [mainScheduler]. */
    private fun refresh(): Maybe<Unit> = Single.create<Read> { emitter ->
        // Farms this read loaded into the adapter, with the version each load left (ASV-532).
        val loaded = HashMap<Long, Long>()
        val read = try {
            val seenInserts = ownInserts.toSet()
            // Every farm row; [farms] itself is not read here, off the main thread.
            val rows = farmDao.getAllFarms().blockingGet()
            val tracked = mutableListOf<ReadFarm>()
            val added = mutableListOf<Farm>()
            for (row in rows) {
                val version = checklists.version(row.id)
                if (version < 0) {
                    // A farm made elsewhere (the new UI, ASV-532): loaded as the first load does, appended by apply.
                    checklists.load(row)
                    loaded[row.id] = checklists.version(row.id)
                    added += row
                } else {
                    tracked += ReadFarm(row.id, version, row.name, row.farmType, checklists.read(row.id))
                }
            }
            Read(tracked, added, rows.mapTo(HashSet()) { it.id }, seenInserts)
        } catch (e: Exception) {
            // No apply will append the farms this read loaded: untrack them (unless something changed them since), so
            // the next refresh loads and appends them instead of taking them for cached farms (ASV-532).
            for ((id, version) in loaded) if (checklists.version(id) == version) checklists.forget(id)
            // A disposed refresh (or a closed database) must not reach RxJavaPlugins: there is no global handler.
            emitter.tryOnError(e)
            return@create
        }
        emitter.onSuccess(read)
    }
            .subscribeOn(Schedulers.io())
            .observeOn(mainScheduler)
            .map { apply(it) }
            .toMaybe()
            .onErrorComplete()

    /**
     * Shows [read] in the cached farms: removes the farms whose row is gone, appends the new ones, then updates the
     * tracked ones; emits the selected farm once if it changed. Runs on [mainScheduler].
     */
    private fun apply(read: Read) {
        var selectedChanged: Farm? = null
        var retry = false
        val selectionRemoved = removeDeleted(read)
        for (farm in read.added) {
            if (farms.none { it.id == farm.id }) farms.add(farm)
        }
        ownInserts.removeAll(read.seenInserts)
        if (selectionRemoved) {
            selectedChanged = followStoredSelection()
        } else {
            farms.indexOfFirst { it.id == selectedFarmId }.takeIf { it >= 0 }?.let { selectedFarmIndex = it }
        }
        for (r in read.tracked) {
            val index = farms.indexOfFirst { it.id == r.id }
            if (index < 0) continue
            var farm = farms[index]
            val result = checklists.apply(farm, r.checklists, r.version)
            if (result == LegacyChecklistAdapter.Refresh.SKIPPED) {
                // Staged or persisted during the read and nothing pending now: ask again rather than wait for a write
                // that may not come. A pending stage needs no retry if its persist writes (that invalidates the
                // tables); remember it, so a persist that writes nothing retries instead ([settled]).
                if (checklists.isPending(r.id)) skippedWhilePending += r.id
                else if (checklists.version(r.id) != r.version) retry = true
                continue
            }
            var changed = result == LegacyChecklistAdapter.Refresh.APPLIED
            if (farm.name != r.name || farm.farmType != r.farmType) {
                // copy() keeps the same set instances, which screens and adapters hold.
                farm = farm.copy(name = r.name, farmType = r.farmType)
                farms[index] = farm
                changed = true
            }
            if (changed && farm.id == selectedFarmId) selectedChanged = farm
        }
        selectedChanged?.let { selectedFarmSubject.onNext(it) }
        if (retry) retries.onNext(Unit)
    }

    /**
     * Removes every cached farm whose row [read] did not find (deleted by the new UI, ASV-532) and forgets it in the
     * adapter; never one [addFarm] inserted after the read began. Returns whether the selected farm was removed.
     */
    private fun removeDeleted(read: Read): Boolean {
        var selectionRemoved = false
        val gone = farms.filter { it.id !in read.ids && (it.id !in ownInserts || it.id in read.seenInserts) }
        for (farm in gone) {
            farms.remove(farm)
            checklists.forget(farm.id)
            skippedWhilePending.remove(farm.id)
            if (farm.id == selectedFarmId) selectionRemoved = true
        }
        return selectionRemoved
    }

    /**
     * After the selected farm was removed: the farm [FarmStore.SELECTED_FARM_ID] names, as `FarmStore.deleteFarm` leaves it.
     * When it still names the removed farm (the refresh ran before that write), the farm `FarmStore.deleteFarm` will
     * write: the first by name, then by id (`FarmsListModel.ORDER`). Does not write [FarmStore.SELECTED_FARM_ID] itself (the new
     * UI owns that write). Returns the newly selected farm, or null when none is left.
     */
    private fun followStoredSelection(): Farm? {
        val stored = sharedPreferences.getLong(FarmStore.SELECTED_FARM_ID, -1)
        val farm = farms.firstOrNull { it.id == stored }
                ?: farms.minWithOrNull(compareBy<Farm> { it.name }.thenBy { it.id })
                ?: return null
        selectedFarmIndex = farms.indexOf(farm)
        selectedFarmId = farm.id
        return farm
    }

    companion object {
        const val LEFT = 0
        const val RIGHT = 1
    }
}
