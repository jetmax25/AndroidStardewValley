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
    private var selectedFarmIndex: Int = 0
    private var selectedFarmId: Long = sharedPreferences.getLong(SELECTED_FARM_ID, -1)

    fun toggleSelectedFarm(direction: Int): Single<Farm> {
        return getFarms()
                .map { f ->
                    if (direction == LEFT) {
                        selectedFarmIndex = if (selectedFarmIndex - 1 < 0) f.size - 1 else selectedFarmIndex - 1
                    } else if (direction == RIGHT) {
                        selectedFarmIndex = if (selectedFarmIndex + 1 == f.size) 0 else selectedFarmIndex + 1
                    }

                    val farm = f[selectedFarmIndex]
                    selectedFarmSubject.onNext(farm)
                    sharedPreferences.edit().putLong(SELECTED_FARM_ID, farm.id).apply()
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

    fun updateFarm(farm: Farm, position: Int): Single<Int> {
        checklists.stage(farm)
        return Single.create<Int> { emitter ->
            val updated = farmDao.updateFarm(farm)
            checklists.persist(farm.id)
            farms[position] = farm
            emitter.onSuccess(updated)
        }
    }

    fun deleteFarm(farm: Farm, position: Int): Completable {
        return Completable.create { emitter ->
            farmDao.deleteFarm(farm)
            checklists.forget(farm.id)
            farms.removeAt(position)
            if (selectedFarmId == farm.id || selectedFarmIndex == position) {
                selectedFarmIndex = 0
                selectedFarmId = farms[selectedFarmIndex].id
                sharedPreferences.edit().putLong(SELECTED_FARM_ID, farm.id).apply()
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
            selectedFarmIndex = farms.size - 1
            selectedFarmId = id
            emitter.onSuccess(farmWithId)
        }
    }

    fun getFarms(): Single<List<Farm>> {
        if (farms.isNotEmpty()) return Single.just(farms)
        return farmDao.getAllFarms()
                .flatMap { f ->
                    f.forEach(checklists::load)
                    farms.addAll(f)

                    if (farms.isEmpty()) {
                        return@flatMap addFarm(Farm("Unnamed", FarmType.Standard))
                                .map { farmWithId ->
                                    return@map farms + listOf(farmWithId)
                                }
                    }

                    return@flatMap Single.just(farms)
                }
                .doOnSuccess { f ->
                    for (i in f.indices) {
                        val farm: Farm? = f[i]
                        if (farm?.id == selectedFarmId) {
                            selectedFarmIndex = i
                            break
                        }
                    }
                }
    }

    companion object {
        const val LEFT = 0
        const val RIGHT = 1
        val SELECTED_FARM_ID = "${FarmRepository::class.java.simpleName}_SELECTED_FARM_ID"
    }
}
