package com.pickledgames.stardewvalleyguide.equipment

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What the Equipment models read (ASV-313): the [catalog], the current farm's [EquipmentProgress] (owned flags and the
 * `combat` mastery flag) and its [FarmContext] (Ginger Island). iOS has each model build its own `EquipmentCatalog`
 * and re-read on `farmContextDidChange` (`EquipmentFeature.swift:137-151`); here one source per screen group (DECISIONS
 * A14: the root, the five lists and the pages pushed over them) and its flows follow a farm switch or a context edit.
 *
 * Named `EquipmentScreenSource`, not `EquipmentSource`: that name is a row's "where to find" line (`EquipmentRows.kt`).
 *
 * Every write goes through [toggle]: one lock and a fresh read of the farm's flags to guard it, so a fast double tap
 * on an owned row the farm can no longer have unticks it once and never ticks it back (the second tap reads the untick
 * and finds no box).
 *
 * Lifecycle: [scope] belongs to the screen group, not to one screen; cancel it when the group closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EquipmentScreenSource(
    val catalog: EquipmentCatalog,
    progress: Flow<EquipmentProgress?>,
    private val context: Flow<FarmContext>,
    scope: CoroutineScope,
) {
    /** The current farm's progress (null with no farm): one instance per farm, shared by reads and writes. */
    val progress: SharedFlow<EquipmentProgress?> = progress.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    private val writes = Mutex()

    /** The farm's owned flags, `combat` mastery and Ginger Island as they change; with no farm nothing is owned. */
    fun states(): Flow<EquipmentFarmState> =
        combine(
            progress.flatMapLatest { current ->
                current?.let { combine(it.ownedIds(), it.hasCombatMastery(), ::Pair) }
                    ?: flowOf(emptySet<String>() to false)
            },
            context.map { it.gingerIslandUnlocked }.distinctUntilChanged(),
        ) { (owned, mastery), island -> EquipmentFarmState(owned, mastery, island) }
            .distinctUntilChanged()

    /**
     * A box (a check-off, the only write): flips [rowId]'s owned flag when the farm can have the row now or already
     * owns it (iOS `EquipmentViewModels.swift:105-109, 324-329`). Nothing for an id no table holds, a row outside
     * [collection] (when given), a row the farm cannot have, or no farm.
     */
    suspend fun toggle(rowId: String, collection: EquipmentCollection? = null) {
        writes.withLock {
            val current = progress.first() ?: return
            val entry = catalog.entry(rowId) ?: return
            if (collection != null && entry.collection != collection) return
            val state = EquipmentFarmState(
                owned = current.ownedIds().first(),
                hasCombatMastery = current.hasCombatMastery().first(),
                gingerIslandUnlocked = context.first().gingerIslandUnlocked,
            )
            if (!catalog.isToggleable(entry, state)) return
            current.toggle(rowId)
        }
    }

    companion object {
        /** Over [store]'s current farm as [playerId] sees it: a farm switch re-reads its flags and context. */
        fun forCurrentFarm(
            catalog: EquipmentCatalog,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
        ): EquipmentScreenSource {
            val farm = store.currentFarm()
            return EquipmentScreenSource(
                catalog = catalog,
                progress = farm.map { it?.id }.distinctUntilChanged()
                    .map { id -> id?.let { EquipmentProgress(store, it, playerId) } },
                context = farm.map { it?.context ?: FarmContext.NEW_FARM_DEFAULT }.distinctUntilChanged(),
                scope = scope,
            )
        }

        /** [forCurrentFarm] with the bundled tables. Throws when any of them fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
        ): EquipmentScreenSource = forCurrentFarm(EquipmentCatalog.load(guideData), store, scope, playerId)
    }
}
