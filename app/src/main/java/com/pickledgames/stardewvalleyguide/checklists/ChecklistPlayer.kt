package com.pickledgames.stardewvalleyguide.checklists

import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Whose progress rows a sprint-4 checklist reads and writes on a co-op farm (ASV-412; iOS `SDTrackerProgressService`
 * built with `player = .active(...)`, `StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:52-62` at
 * `034ccf35`).
 *
 * - **Reads** key on the viewed player of the farm they show ([viewedOn]), through [keys]: the current farm's id and
 *   that farm's viewed player, each `distinctUntilChanged` (LANES rule 3), so a switch re-keys the source and a day
 *   change or a rename never rebuilds it. With a co-op service the player comes from [CoopPlayers.viewedPlayer] of that
 *   farm: a cold flow over the store and the process-wide roster publishes, never the shell's `StateFlow`, which runs in
 *   one activity's `lifecycleScope` and freezes when that activity is recreated. A screen group's source lives in a
 *   `ViewModel` that outlives the activity (rotation, a dark-mode or font change), so it must not hold that `StateFlow`
 *   (review of #244).
 * - **Writes** never take [viewed]'s value nor the player a screen drew: they ask [forWrite] when they run, which reads
 *   [CoopPlayers.viewedPlayerId] fresh (iOS `update` → `rowPlayer` → `farmhandID()`, `:174-193, 233-250`; the
 *   orchestrator's binding decision for sprint 6a). With no co-op service (a host with no shell) a write lands on the
 *   host, as before sprint 6.
 *
 * A shared domain still stores under the host ([ProgressScope.storedPlayerId]), so a shared screen may pass any player.
 */
class ChecklistPlayer(
    /**
     * The viewed player's progress `playerId` ([ProgressScope.HOST] for the host) as the shell holds it: what reads key
     * on only when there is no [coop] service (a host with no shell). With [coop], [viewedOn] reads the farm's own flow.
     */
    private val viewed: Flow<String>,
    /** The co-op service a write asks at write time; null writes as the host. */
    private val coop: CoopPlayers?,
) {
    /** One read key: the farm and the player whose rows it shows. */
    data class Key(val farmId: Long, val playerId: String)

    /**
     * The current farm of [store] and the viewed player, as one key per change of either (null with no farm). The
     * source built on it re-keys on a player switch; Room flows emit asynchronously, so the redraw lands on the flow's
     * next emission (harmless: a write reads the player fresh).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun keys(store: FarmStore): Flow<Key?> = store.currentFarm().map { it?.id }.distinctUntilChanged()
        .flatMapLatest { farmId -> if (farmId == null) flowOf(null) else viewedOn(farmId).map { Key(farmId, it) } }
        .distinctUntilChanged()

    /**
     * The viewed player of farm [farmId] as a progress `playerId`, distinct: [CoopPlayers.viewedPlayer] of that farm
     * (process-lived: it follows a switch made through any [CoopPlayers], whatever activity built this object), else
     * [viewed]. For reads only; a write asks [forWrite].
     */
    fun viewedOn(farmId: Long): Flow<String> = (coop?.viewedPlayer(farmId) ?: viewed).distinctUntilChanged()

    /** The player a write on farm [farmId] lands on, looked up now ([CoopPlayers.viewedPlayerId]); the host with no co-op. */
    suspend fun forWrite(farmId: Long): String = coop?.viewedPlayerId(farmId) ?: ProgressScope.HOST

    /**
     * The ids of [domain] on farm [farmId] that **any** roster player has completed (iOS `anyPlayerHasCompleted`,
     * `AppShellCoop.swift:182-192`, as a flow: world-state gates such as the Raccoon's Giant Stump). A farm with one
     * player, or a host with no co-op service, reads [playerId]'s rows, as before sprint 6. At most
     * `CoopRoster.ROW_LIMIT + 1` players, as [CoopPlayers.anyPlayerHasCompleted].
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun completedByAnyPlayer(store: FarmStore, farmId: Long, domain: String, playerId: String): Flow<Set<String>> {
        val coop = coop ?: return store.completedIds(farmId, domain, playerId)
        return coop.players(farmId)
            .map { roster -> roster.take(CoopRoster.ROW_LIMIT + 1).map { PlayerRecord.progressPlayerId(it.id, farmId) } }
            .distinctUntilChanged()
            .flatMapLatest { players ->
                if (players.size <= 1) {
                    store.completedIds(farmId, domain, playerId)
                } else {
                    combine(players.map { store.completedIds(farmId, domain, it) }) { sets -> sets.flatMapTo(HashSet()) { it } }
                }
            }
            .distinctUntilChanged()
    }

    companion object {
        /** The host alone: no co-op service, every read and write on the host's rows (single-player hosts, tests). */
        val HOST: ChecklistPlayer = ChecklistPlayer(flowOf(ProgressScope.HOST), null)
    }
}
