package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Farm [farmId]'s secret-area checklist, domain [CaveGuideDomains.CAVE_AREAS] (iOS `CaveSecretAreasChecklist`,
 * `Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveSecretAreasChecklist.swift:6-67` at `034ccf35`).
 *
 * Display options are plain inputs: the model (ASV-577) maps the device-wide list options onto `showCompleted` /
 * `sortAlphabetically`. This engine persists completion only.
 *
 * Storage shape (persisted; never change it): an opened area is the completion flag whose id is the area row's id
 * (`quarry-mine`, …). `caveAreas` is shared ([ProgressScope]) and not daily; writes still ask [player] at write time
 * ([ChecklistPlayer.forWrite], DECISIONS A20). iOS counts an area's box as a check-off through its wrapper; Android has
 * no check-off hook until S8 (BACKLOG 8.3.6, 10.5.1).
 */
class CaveSecretAreasChecklist(
    areas: List<CaveSecretArea>,
    private val store: FarmStore,
    private val farmId: Long,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
) {
    data class Row(val area: CaveSecretArea, val isCompleted: Boolean) {
        val id: String get() = area.id
    }

    /** Areas in `inGameOrder`, then id. */
    val areas: List<CaveSecretArea> = areas.sortedWith(compareBy<CaveSecretArea> { it.inGameOrder }.thenBy { it.id })

    /** The ids of the opened areas, now and after every change. Reading never writes. */
    fun completedIds(): Flow<Set<String>> =
        store.completedIds(farmId, CaveGuideDomains.CAVE_AREAS, ProgressScope.HOST).distinctUntilChanged()

    /** [rows] over the stored flags, now and after every change. */
    fun rows(showCompleted: Boolean, sortAlphabetically: Boolean): Flow<List<Row>> =
        completedIds().map { rows(it, showCompleted, sortAlphabetically) }

    /**
     * The rows to show: completed ones dropped unless [showCompleted]; in-game order, or A–Z by name (case-insensitive,
     * then id) when [sortAlphabetically].
     */
    fun rows(completedIds: Set<String>, showCompleted: Boolean, sortAlphabetically: Boolean): List<Row> {
        var rows = areas.map { Row(it, it.id in completedIds) }
        if (!showCompleted) rows = rows.filterNot { it.isCompleted }
        if (sortAlphabetically) rows = rows.sortedWith(CaveNameOrder.comparator({ it.area.name }, { it.id }))
        return rows
    }

    /** A check-off (iOS counts the area box through its wrapper): area [area]'s flag. */
    suspend fun setCompleted(area: CaveSecretArea, completed: Boolean) {
        store.setCompleted(farmId, CaveGuideDomains.CAVE_AREAS, area.id, completed, player.forWrite(farmId))
    }

    /**
     * A check-off (iOS counts the area box through its wrapper): flips area [area]'s flag, the read and the write in one
     * transaction ([FarmStore.toggleCompleted]), never from a flag a screen drew.
     */
    suspend fun toggle(area: CaveSecretArea) {
        store.toggleCompleted(farmId, CaveGuideDomains.CAVE_AREAS, area.id, player.forWrite(farmId))
    }
}
