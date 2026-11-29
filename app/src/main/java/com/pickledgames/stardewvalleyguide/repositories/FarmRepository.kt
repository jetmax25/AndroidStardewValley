package com.pickledgames.stardewvalleyguide.repositories

import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.database.FarmDao
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.LegacyChecklistAdapter
import com.pickledgames.stardewvalleyguide.models.Farm
import io.reactivex.Completable
import io.reactivex.Observable
import io.reactivex.Single
import io.reactivex.subjects.PublishSubject

/**
 * The old screens' farms (RxJava). Since DB v5 (ASV-006) each farm's checklist sets are read from and written to
 * `tracker_progress` (and `legacy_unmapped`) through [checklists]. A checklist tick ([updateSelectedFarm]) writes only
 * those tables; only the Edit Farms dialog ([updateFarm]) writes the farm row, and only its name and type (ASV-101).
 * The new UI uses `farm.FarmStore`. [SELECTED_FARM_ID] stays the current-farm source for both.
 */
class FarmRepository(
        private val farmDao: FarmDao,
        private val sharedPreferences: SharedPreferences,
        private val checklists: LegacyChecklistAdapter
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
    }

    companion object {
        const val LEFT = 0
        const val RIGHT = 1
        val SELECTED_FARM_ID = "${FarmRepository::class.java.simpleName}_SELECTED_FARM_ID"
    }
}
