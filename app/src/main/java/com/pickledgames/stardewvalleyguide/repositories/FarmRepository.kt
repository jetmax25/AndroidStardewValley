package com.pickledgames.stardewvalleyguide.repositories

import android.content.SharedPreferences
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
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import io.reactivex.schedulers.Schedulers
import io.reactivex.subjects.PublishSubject

/**
 * The old screens' farms (RxJava). Since DB v5 (ASV-006) each farm's checklist sets are read from and written to
 * `tracker_progress` (and `legacy_unmapped`) through [checklists]. A checklist tick ([updateSelectedFarm]) writes only
 * those tables; only the Edit Farms dialog ([updateFarm]) writes the farm row, and only its name and type (ASV-101).
 * The new UI uses `farm.FarmStore`. [SELECTED_FARM_ID] stays the current-farm source for both.
 *
 * Live refresh (ASV-104): after the first load, each emission of [changes] (Room reporting a write to the farm
 * tables, `database.tableChanges`) re-reads every cached farm's name, type and checklists off the main thread, then on
 * [mainScheduler] shows them in the cached farms: the checklist sets are updated in place (screens hold those set
 * instances) and a farm whose name or type changed is replaced by a copy sharing its sets. A farm with an old-screen
 * change staged and not yet persisted, or staged during the read, is skipped; its persist triggers the next refresh.
 * When the selected farm changed it is emitted once on [getSelectedFarmChanges]. The old screens' own writes read back
 * unchanged and emit nothing.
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
    private var selectedFarmId: Long = sharedPreferences.getLong(SELECTED_FARM_ID, -1)

    /** The live refresh ([refreshes]), started once by the first successful load; lives as long as the repository. */
    private var refreshing: Disposable? = null

    /** Asks for one more refresh: a farm was skipped because the old screens staged during the read (ASV-104). */
    private val retries: PublishSubject<Unit> = PublishSubject.create()

    /** Selects [farm] at [index] and writes its id to [SELECTED_FARM_ID]. */
    private fun select(farm: Farm, index: Int) {
        selectedFarmIndex = index
        selectedFarmId = farm.id
        sharedPreferences.edit().putLong(SELECTED_FARM_ID, farm.id).apply()
    }

    /**
     * The farm the Edit Farms screen means by [farm] at [position]. Id 0 is never a saved farm (Room ids start at 1):
     * it is an unsaved copy the screen listed, so the cached farm at [position] is the real one. A non-zero id is used
     * as given.
     */
    private fun resolve(farm: Farm, position: Int): Farm = if (farm.id == 0L) farms[position] else farm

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
        checklists.stage(farm)
        return Single.create<Int> { emitter ->
            checklists.persist(farm.id)
            farms[selectedFarmIndex] = farm
            emitter.onSuccess(0)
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
     * [position], with that farm's id; a non-zero id is used as given (ASV-102).
     */
    fun updateFarm(farm: Farm, position: Int): Single<Int> {
        val target = if (farm.id == 0L) farm.copy(id = resolve(farm, position).id) else farm
        checklists.stage(target)
        return Single.create<Int> { emitter ->
            val updated = farmDao.updateFarm(target)
            checklists.persist(target.id)
            farms[position] = target
            emitter.onSuccess(updated)
        }
    }

    /**
     * Deletes the farm at [position]. A [farm] with id 0 (an unsaved copy the screen listed) deletes the cached farm
     * at [position]; a non-zero id is used as given. If it was the selected farm, the first remaining farm is selected,
     * written to [SELECTED_FARM_ID] and emitted on [getSelectedFarmChanges]; if it sat above the selection, the same
     * farm stays selected (ASV-102).
     */
    fun deleteFarm(farm: Farm, position: Int): Completable {
        return Completable.create { emitter ->
            val target = resolve(farm, position)
            farmDao.deleteFarm(target)
            checklists.forget(target.id)
            farms.removeAt(position)
            if (target.id == selectedFarmId) {
                if (farms.isNotEmpty()) {
                    select(farms[0], 0)
                    selectedFarmSubject.onNext(farms[0])
                }
            } else if (position < selectedFarmIndex) {
                selectedFarmIndex--
            }
            emitter.onComplete()
        }
    }

    fun addFarm(farm: Farm): Single<Farm> {
        return Single.create<Farm> { emitter ->
            val id = farmDao.insertFarm(farm)
            val farmWithId = Farm(farm.name, farm.farmType, farm.communityCenterItems, farm.fishes, farm.museumItems, id)
            checklists.track(farmWithId)
            farms.add(farmWithId)
            select(farmWithId, farms.size - 1)
            emitter.onSuccess(farmWithId)
        }
    }

    /**
     * The cached farms. The first call loads them once per repository (ASV-103): concurrent first callers (the
     * checklists view pager creates two tabs at once, each loading on `Schedulers.io()`) wait on [loadLock] and share
     * that one load, and the default "Unnamed" farm is inserted only when that load reads no farm. A load that fails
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

    /** Fills [farms] from the database (adding the default farm to an empty one) and syncs the selection. */
    private fun load() {
        val saved = farmDao.getAllFarms().blockingGet()
        saved.forEach(checklists::load)
        farms.addAll(saved)
        // addFarm appends the new farm to the cache itself.
        if (farms.isEmpty()) addFarm(Farm("Unnamed", FarmType.Standard)).blockingGet()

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
     * Runs the refreshes one after another, never overlapping. Changes that arrive while one runs collapse into one
     * more refresh (`LATEST`): each refresh reads the whole state when it starts, so the latest change covers the
     * earlier ones. A failed refresh is dropped (the next change refreshes again); nothing reaches `RxJavaPlugins`.
     */
    private fun refreshes(): Disposable = changes.mergeWith(retries)
            .toFlowable(BackpressureStrategy.LATEST)
            .concatMapMaybe({ refresh() }, 1)
            .subscribe({}, {})

    /** Reads every cached farm on `Schedulers.io()`, then applies the result on [mainScheduler]. */
    private fun refresh(): Maybe<Unit> = Single.create<List<ReadFarm>> { emitter ->
        val read = try {
            // Every tracked farm (the cached ones); [farms] itself is not read here, off the main thread.
            farmDao.getAllFarms().blockingGet().mapNotNull { row ->
                val version = checklists.version(row.id)
                if (version < 0) return@mapNotNull null
                ReadFarm(row.id, version, row.name, row.farmType, checklists.read(row.id))
            }
        } catch (e: Exception) {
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

    /** Shows [read] in the cached farms; emits the selected farm once if it changed. Runs on [mainScheduler]. */
    private fun apply(read: List<ReadFarm>) {
        var selectedChanged: Farm? = null
        var retry = false
        for (r in read) {
            val index = farms.indexOfFirst { it.id == r.id }
            if (index < 0) continue
            var farm = farms[index]
            val result = checklists.apply(farm, r.checklists, r.version)
            if (result == LegacyChecklistAdapter.Refresh.SKIPPED) {
                // Staged or persisted during the read and nothing pending now: ask again rather than wait for a write
                // that may not come. A pending stage needs no retry: its persist invalidates the tables.
                if (checklists.version(r.id) != r.version && !checklists.isPending(r.id)) retry = true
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

    companion object {
        const val LEFT = 0
        const val RIGHT = 1
        val SELECTED_FARM_ID = "${FarmRepository::class.java.simpleName}_SELECTED_FARM_ID"
    }
}
