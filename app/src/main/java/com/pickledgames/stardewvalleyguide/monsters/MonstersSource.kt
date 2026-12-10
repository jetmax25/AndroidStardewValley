package com.pickledgames.stardewvalleyguide.monsters

import com.pickledgames.stardewvalleyguide.checklists.currentWhileActive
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/** A farm that is not stored reaches nothing modelled (as [MonsterReach.observe] for an unknown farm). */
internal val NO_FARM_REACH = MonsterReach(deepestFloor = 0, gingerIslandUnlocked = false)

/** One read of the farm's eradication progress and reach: what every Monsters model draws from. */
data class MonstersSnapshot(
    /** Kill counts by goal id; a goal with none stored is absent (= 0). */
    val kills: Map<String, Int> = emptyMap(),
    /** The goal ids whose reward is claimed. */
    val claimedGoalIds: Set<String> = emptySet(),
    val reach: MonsterReach = NO_FARM_REACH,
) {
    fun kills(goalId: String): Int = kills[goalId] ?: 0

    fun isClaimed(goalId: String): Boolean = goalId in claimedGoalIds
}

/**
 * What the Monsters screens read and write (ASV-302): the two tables, the item names, and the current farm's
 * [EradicationProgress] and [MonsterReach]. The iOS screens each build their own `EradicationProgress` over the one
 * tracker store and `reload()` on a farm-change notification (`MonstersViewModels.swift:20-32` at `034ccf35`); here
 * one source per screen group (DECISIONS A14) follows the current farm instead.
 *
 * [progress] holds **one** [EradicationProgress] per farm id for the reads: a new one only when the farm id changes, never
 * on another emission of the current farm (a day change, a context edit) (ASV-301 review of #158). Writes are serialized
 * by the farm's and player's process-wide lock ([EradicationProgress.lockFor], ASV-445), which every instance shares.
 *
 * Co-op (ASV-413): the source reads as [playerId], the player viewed when the group's holder built it (the holder
 * builds a new source when the viewed player changes). A write never takes that player: [write] asks [playerAt] at
 * write time which player is viewed now (`CoopPlayers.viewedPlayerId`, iOS `farmhandID()` in
 * `SDTrackerProgressService.update`), and writes that player's rows.
 *
 * A farm's progress and its reach switch together (ASV-304, amendment (a) of the #168 / #178 reviews): [snapshots]
 * reads kills, claims **and** reach inside one switch on the farm, so a farm switch never draws one farm's goal line
 * beside the other farm's "Not reached yet". Until the new farm's three reads have all answered, nothing is emitted.
 *
 * Lifecycle: [scope] belongs to the screen group (the Monsters root, its two lists and the monster pages pushed over
 * them); cancel it when the group closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MonstersSource internal constructor(
    /** In-game order. */
    val monsters: List<MonsterRow>,
    /** In-game order. */
    val goals: List<EradicationGoalRow>,
    /** The current farm's id (null with no farm). */
    farmId: Flow<Long?>,
    /** Farm [Long]'s progress as player [String] sees it: called once per farm id for the reads, and once per write. */
    private val progressFor: (Long, String) -> EradicationProgress,
    /** Farm [Long]'s reach as it changes. */
    reachFor: (Long) -> Flow<MonsterReach>,
    private val scope: CoroutineScope,
    /** An item's display name from the item graph; null falls back to its id. */
    private val itemNames: (String) -> String? = { null },
    /** Whose rows the reads show: the viewed player when the source was built. */
    private val playerId: String = ProgressScope.HOST,
    /** The viewed player of a farm, asked at write time (`CoopPlayers.viewedPlayerId`); the host with no co-op. */
    private val playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
) {
    /** One farm's progress and reach, built together on a farm id change. */
    private class Farm(val id: Long, val progress: EradicationProgress, val reach: Flow<MonsterReach>)

    private val farm: SharedFlow<Farm?> =
        farmId.distinctUntilChanged()
            .map { id -> id?.let { Farm(it, progressFor(it, playerId), reachFor(it)) } }
            .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The current farm's progress (null with no farm): one instance per farm id, shared by reads and writes. */
    val progress: Flow<EradicationProgress?> = farm.map { it?.progress }

    /** Monster display names by id (iOS `names`, the first of a duplicated id wins). */
    private val monsterNames: Map<String, String> = buildMap { monsters.forEach { putIfAbsent(it.id, it.name) } }

    fun monster(id: String): MonsterRow? = monsters.firstOrNull { it.id == id }

    fun goal(id: String): EradicationGoalRow? = goals.firstOrNull { it.id == id }

    /** A member monster's name, else its raw id (iOS `names[$0] ?? $0`). */
    fun monsterName(id: String): String = monsterNames[id] ?: id

    /** The item graph's name, else the raw id: no invented name (iOS `MonstersFeatureDependencies.name(of:)`). */
    fun itemName(itemId: String): String = itemNames(itemId) ?: itemId

    /**
     * The farm's kills, claims and reach as they change; with no farm, nothing counted and nothing modelled reached.
     * All three switch farms in one [flatMapLatest]: one farm's kills never pair with another's claims or reach.
     */
    fun snapshots(): Flow<MonstersSnapshot> = farm.flatMapLatest { current ->
        current?.let {
            combine(it.progress.kills(), it.progress.claimedGoalIds(), it.reach) { kills, claimed, reach ->
                MonstersSnapshot(kills, claimed, reach)
            }
        } ?: flowOf(MonstersSnapshot())
    }.distinctUntilChanged()

    /**
     * One write on the current farm, through the [EradicationProgress] of the player viewed **now** ([playerAt], asked
     * at write time, never [playerId]); its farm's and player's lock serializes it. Nothing with no farm.
     *
     * The farm comes from [farm] through [currentWhileActive] (ASV-537, BACKLOG 13.4.2): its replay, or its first
     * emission waited for only while the source's [scope] is active. A source whose scope was cancelled before its
     * first emission (a player switch or a pop just after the tap) never replays, and waiting for it hung the write
     * for ever; now the write does nothing there, as with no farm.
     */
    suspend fun write(action: suspend (EradicationProgress) -> Unit) {
        val id = farm.currentWhileActive(scope)?.id ?: return
        action(progressFor(id, playerAt(id)))
    }

    companion object {
        /**
         * Over [store]'s current farm as [playerId] sees it: a farm switch reads the other farm's progress and reach.
         * Writes go to the player [playerAt] names at write time.
         */
        fun forCurrentFarm(
            monsters: List<MonsterRow>,
            goals: List<EradicationGoalRow>,
            store: FarmStore,
            scope: CoroutineScope,
            itemNames: (String) -> String? = { null },
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): MonstersSource {
            return MonstersSource(
                monsters = monsters,
                goals = goals,
                farmId = store.currentFarm().map { it?.id },
                progressFor = { id, player -> EradicationProgress(store, id, player) },
                reachFor = { id -> MonsterReach.observe(store, id) },
                scope = scope,
                itemNames = itemNames,
                playerId = playerId,
                playerAt = playerAt,
            )
        }

        /** [forCurrentFarm] with the bundled tables and item graph. Throws when any of them fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
            playerAt: suspend (farmId: Long) -> String = { ProgressScope.HOST },
        ): MonstersSource {
            val tables = MonstersTables(guideData)
            val items = guideData.itemGraph()
            return forCurrentFarm(
                tables.monsters(), tables.eradicationGoals(), store, scope, { id -> items.item(id)?.name }, playerId,
                playerAt,
            )
        }
    }
}
