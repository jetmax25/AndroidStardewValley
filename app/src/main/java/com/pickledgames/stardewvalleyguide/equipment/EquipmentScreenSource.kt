package com.pickledgames.stardewvalleyguide.equipment

import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.checklists.currentWhileActive
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * What the Equipment models read (ASV-313): the [catalog], the current farm's [EquipmentProgress] (owned flags and the
 * `combat` mastery flag) and its [FarmContext] (Ginger Island). iOS has each model build its own `EquipmentCatalog`
 * and re-read on `farmContextDidChange` (`EquipmentFeature.swift:137-151`); here one source per screen group (DECISIONS
 * A14: the root, the five lists and the pages pushed over them) and its flows follow a farm switch or a context edit.
 *
 * Named `EquipmentScreenSource`, not `EquipmentSource`: that name is a row's "where to find" line (`EquipmentRows.kt`).
 *
 * Every write goes through [toggle]: under the farm's and player's process-wide lock ([lockFor], sprint-6a LANES rule
 * 2, BACKLOG 12.1's equipment part), it reads the player's flags fresh and decides there, so a fast double tap on an
 * owned row the farm can no longer have unticks it once and never ticks it back (the second tap reads the untick and
 * finds no box), even from two sources on two tabs.
 *
 * Co-op (ASV-413): the reads show [playerId], the player viewed when the group's holder built the source (the holder
 * builds a new one when the viewed player changes). A write never takes that player: [toggle] asks [playerAt] at write
 * time which player is viewed now (`CoopPlayers.viewedPlayerId`; iOS resolves `farmhandID()` in each
 * `SDTrackerProgressService.update`) and writes, and guards on, that player's rows.
 *
 * Lifecycle: [scope] belongs to the screen group, not to one screen; cancel it when the group closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EquipmentScreenSource(
    val catalog: EquipmentCatalog,
    /** The current farm's id (null with no farm). */
    farmId: Flow<Long?>,
    /** Farm [Long]'s progress as player [String] sees it: once per farm id for the reads, and once per write. */
    private val progressFor: (farmId: Long, playerId: String) -> EquipmentProgress,
    private val context: Flow<FarmContext>,
    private val scope: CoroutineScope,
    /** Whose rows the reads show: the viewed player when the source was built. */
    private val playerId: String = ProgressScope.HOST,
    /** The viewed player of a farm, asked at write time (`CoopPlayers.viewedPlayerId`); the host with no co-op. */
    private val playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
) {
    private val farm: SharedFlow<Pair<Long, EquipmentProgress>?> =
        farmId.distinctUntilChanged()
            .map { id -> id?.let { it to progressFor(it, playerId) } }
            .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The current farm's progress (null with no farm) as [playerId] sees it: one instance per farm id. */
    val progress: Flow<EquipmentProgress?> = farm.map { it?.second }

    private val readers = MutableStateFlow(0)

    /**
     * For tests only: how many collectors read [states] now (ASV-537, BACKLOG 13.4.1). A root builds one model per source
     * on a keyed scope, so after a co-op player switch the old source has none and the new one has the root's one
     * (`CoopRootModelsTest`). Nothing in the app reads it.
     */
    @VisibleForTesting
    internal val collectors: StateFlow<Int> = readers.asStateFlow()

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
            .onStart { readers.update { it + 1 } }.onCompletion { readers.update { it - 1 } }

    /**
     * A box (a check-off, the only write): flips [rowId]'s owned flag when the farm can have the row now or already
     * owns it (iOS `EquipmentViewModels.swift:105-109, 324-329`). Nothing for an id no table holds, a row outside
     * [collection] (when given), a row the farm cannot have, or no farm. The player is the one viewed now ([playerAt]);
     * under that farm's and player's [lockFor], the flags are read fresh and the decision is made there.
     *
     * The farm comes from [farm] through [currentWhileActive] (ASV-537, BACKLOG 13.4.2): its replay, or its first
     * emission waited for only while the source's [scope] is active. A source whose scope was cancelled before its
     * first emission (a player switch or a pop just after the tap) never replays, and waiting for it hung the write
     * for ever; now the write does nothing there, as with no farm.
     * [context] is not a shared flow (a fresh read of the store's current farm), so its `first()` never waits on this
     * source's scope.
     */
    suspend fun toggle(rowId: String, collection: EquipmentCollection? = null) {
        val entry = catalog.entry(rowId) ?: return
        if (collection != null && entry.collection != collection) return
        val id = farm.currentWhileActive(scope)?.first ?: return
        val player = playerAt(id)
        val writer = progressFor(id, player)
        lockFor(id, player).withLock {
            val state = EquipmentFarmState(
                owned = writer.ownedIds().first(),
                hasCombatMastery = writer.hasCombatMastery().first(),
                gingerIslandUnlocked = context.first().gingerIslandUnlocked,
            )
            if (!catalog.isToggleable(entry, state)) return
            writer.toggle(rowId)
        }
    }

    companion object {
        /** One lock per farm and player, kept for as long as the process runs (as `SkillsProgress.lockFor`). */
        private val locks = ConcurrentHashMap<Pair<Long, String>, Mutex>()

        /**
         * The lock every [EquipmentScreenSource] toggles farm [farmId]'s rows of [playerId] under: process-wide, so two
         * sources (two screen groups, two tabs) share it.
         */
        internal fun lockFor(farmId: Long, playerId: String): Mutex = locks.computeIfAbsent(farmId to playerId) { Mutex() }

        /**
         * Over [store]'s current farm as [playerId] sees it: a farm switch re-reads its flags and context. Writes go to
         * the player [playerAt] names at write time.
         */
        fun forCurrentFarm(
            catalog: EquipmentCatalog,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): EquipmentScreenSource {
            val farm = store.currentFarm()
            return EquipmentScreenSource(
                catalog = catalog,
                farmId = farm.map { it?.id },
                progressFor = { id, player -> EquipmentProgress(store, id, player) },
                context = farm.map { it?.context ?: FarmContext.NEW_FARM_DEFAULT }.distinctUntilChanged(),
                scope = scope,
                playerId = playerId,
                playerAt = playerAt,
            )
        }

        /** [forCurrentFarm] with the bundled tables. Throws when any of them fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): EquipmentScreenSource = forCurrentFarm(EquipmentCatalog.load(guideData), store, scope, playerId, playerAt)
    }
}
