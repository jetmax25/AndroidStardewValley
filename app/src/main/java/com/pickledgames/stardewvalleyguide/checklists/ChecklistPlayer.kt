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
 * Whose progress rows a screen reads and writes on a co-op farm: the app's one viewed-player helper (ASV-412,
 * generalised by ASV-496; iOS `SDTrackerProgressService` built with `player = .active(...)`,
 * `StardewValleyGuide/SwiftData/SDTrackerProgressService.swift:52-62` at `034ccf35`, and the viewed player stored per
 * farm, `Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift:375-408`). Every co-op screen (checklists, the
 * sprint-5 groups through `CoopViewer`, Villagers, Today, the harvest calculator) goes through it (DECISIONS, co-op
 * viewed player).
 *
 * - **Reads** come from the farm's own flow, [CoopPlayers.viewedPlayer]`(farmId)`, `distinctUntilChanged` (LANES
 *   rule 3): [viewedOn] for one farm, [keys] and [viewed] for the current farm. That flow is cold, over the store and
 *   the process-wide roster publishes, so it follows a switch made through any [CoopPlayers] of the process, whatever
 *   activity built this object. Never the shell's `ShellEnvironment.viewedPlayer`: it runs in one activity's
 *   `lifecycleScope` and freezes when that activity is recreated, while a source built on this lives in a `ViewModel`
 *   that outlives it (review of #244).
 * - **Writes** never take a read's value nor the player a screen drew: they ask [forWrite] when they run, which reads
 *   [CoopPlayers.viewedPlayerId]`(farmId)` fresh (iOS `update` → `rowPlayer` → `farmhandID()`, `:174-193, 233-250`;
 *   sprint-6a README decision 9). Never a player captured when the source was built.
 * - With no co-op service (a host with no shell) every read and write is the host's, as before sprint 6.
 *
 * A shared domain still stores under the host ([ProgressScope.storedPlayerId]), so a shared screen may pass any player.
 */
class ChecklistPlayer(
    /** The co-op service reads follow and writes ask at write time; null reads and writes as the host. */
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
     * [ProgressScope.HOST]. For reads only; a write asks [forWrite].
     */
    fun viewedOn(farmId: Long): Flow<String> =
        (coop?.viewedPlayer(farmId) ?: flowOf(ProgressScope.HOST)).distinctUntilChanged()

    /**
     * The current farm's viewed player ([viewedOn] of the farm [keys] names), distinct; [ProgressScope.HOST] with no
     * farm. For a source keyed on the player alone (it follows the current farm itself). For reads only.
     */
    fun viewed(store: FarmStore): Flow<String> =
        keys(store).map { it?.playerId ?: ProgressScope.HOST }.distinctUntilChanged()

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
        val HOST: ChecklistPlayer = ChecklistPlayer(null)
    }
}
