package com.pickledgames.stardewvalleyguide.monsters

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
 * [progress] holds **one** [EradicationProgress] per farm id: a new one only when the farm id changes, never on another
 * emission of the current farm (a day change, a context edit), so the instance's lock keeps serializing every write
 * made on that farm (ASV-301 review of #158).
 *
 * Lifecycle: [scope] belongs to the screen group (the Monsters root, its two lists and the monster pages pushed over
 * them); cancel it when the group closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MonstersSource(
    /** In-game order. */
    val monsters: List<MonsterRow>,
    /** In-game order. */
    val goals: List<EradicationGoalRow>,
    progress: Flow<EradicationProgress?>,
    reach: Flow<MonsterReach>,
    scope: CoroutineScope,
    /** An item's display name from the item graph; null falls back to its id. */
    private val itemNames: (String) -> String? = { null },
) {
    /** The current farm's progress (null with no farm): one instance per farm id, shared by reads and writes. */
    val progress: SharedFlow<EradicationProgress?> = progress.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    private val reach: SharedFlow<MonsterReach> = reach.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** Monster display names by id (iOS `names`, the first of a duplicated id wins). */
    private val monsterNames: Map<String, String> = buildMap { monsters.forEach { putIfAbsent(it.id, it.name) } }

    fun monster(id: String): MonsterRow? = monsters.firstOrNull { it.id == id }

    fun goal(id: String): EradicationGoalRow? = goals.firstOrNull { it.id == id }

    /** A member monster's name, else its raw id (iOS `names[$0] ?? $0`). */
    fun monsterName(id: String): String = monsterNames[id] ?: id

    /** The item graph's name, else the raw id: no invented name (iOS `MonstersFeatureDependencies.name(of:)`). */
    fun itemName(itemId: String): String = itemNames(itemId) ?: itemId

    /** The farm's kills, claims and reach as they change; with no farm, nothing counted and nothing modelled reached. */
    fun snapshots(): Flow<MonstersSnapshot> = combine(
        // Kills and claims switch farms together: one farm's kills never pair with another's claims.
        progress.flatMapLatest { farm ->
            farm?.let { combine(it.kills(), it.claimedGoalIds()) { kills, claimed -> kills to claimed } }
                ?: flowOf(emptyMap<String, Int>() to emptySet())
        },
        reach,
    ) { (kills, claimed), farmReach -> MonstersSnapshot(kills, claimed, farmReach) }.distinctUntilChanged()

    /** One write on the current farm's [EradicationProgress] (its lock serializes them); nothing with no farm. */
    suspend fun write(action: suspend (EradicationProgress) -> Unit) {
        val current = progress.first() ?: return
        action(current)
    }

    companion object {
        /** Over [store]'s current farm as [playerId] sees it: a farm switch reads the other farm's progress and reach. */
        fun forCurrentFarm(
            monsters: List<MonsterRow>,
            goals: List<EradicationGoalRow>,
            store: FarmStore,
            scope: CoroutineScope,
            itemNames: (String) -> String? = { null },
            playerId: String = ProgressScope.HOST,
        ): MonstersSource {
            val farmId = store.currentFarm().map { it?.id }.distinctUntilChanged()
            return MonstersSource(
                monsters = monsters,
                goals = goals,
                progress = farmId.map { id -> id?.let { EradicationProgress(store, it, playerId) } },
                reach = farmId.flatMapLatest { id ->
                    id?.let { MonsterReach.observe(store, it) } ?: flowOf(NO_FARM_REACH)
                },
                scope = scope,
                itemNames = itemNames,
            )
        }

        /** [forCurrentFarm] with the bundled tables and item graph. Throws when any of them fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
        ): MonstersSource {
            val tables = MonstersTables(guideData)
            val items = guideData.itemGraph()
            return forCurrentFarm(
                tables.monsters(), tables.eradicationGoals(), store, scope, { id -> items.item(id)?.name }, playerId,
            )
        }
    }
}
