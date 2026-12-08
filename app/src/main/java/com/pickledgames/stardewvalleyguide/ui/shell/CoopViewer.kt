package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/**
 * What a co-op screen group's source needs (ASV-413): the viewed player its reads show, and the lookup its writes make.
 * Both come from the one viewed-player helper, [ChecklistPlayer] (ASV-496):
 *
 * - [viewedPlayer]: the current farm's viewed player as a progress `playerId` ([ChecklistPlayer.viewed]: the farm's own
 *   `CoopPlayers.viewedPlayer(farmId)`, never the shell's flow). A group's holder builds its source per value of it
 *   ([sourcePerPlayer]), so a switch re-keys the screen on the flow's next emission (iOS `reloadForPlayerSwitch`
 *   rebuilds the visible screen, `AppShellCoop.swift:214-240`). The flow is process-lived, so a holder (a `ViewModel`)
 *   keeps the viewer it was built with across an activity recreation (review of #244).
 * - [playerAt]: the viewed player of a farm, **asked at write time** ([ChecklistPlayer.forWrite],
 *   `CoopPlayers.viewedPlayerId(farmId)`). A write never takes [viewedPlayer]'s value or the player the screen drew:
 *   iOS's store is built with `player = .active(...)` and each `update` resolves the row's player then
 *   (`SDTrackerProgressService.swift:52-62, 174-193, 233-250`).
 *
 * With no co-op service (a host with no shell, [ShellEnvironment.coop] null) both are the host's.
 */
@Immutable
class CoopViewer(
    val viewedPlayer: Flow<String>,
    val playerAt: suspend (farmId: Long) -> String,
) {
    companion object {
        /** The host reads and writes: no co-op service. */
        val HOST: CoopViewer = CoopViewer(flowOf(ProgressScope.HOST)) { ProgressScope.HOST }

        /** The viewer over [player] for [store]'s current farm: its reads ([ChecklistPlayer.viewed]) and writes. */
        fun of(player: ChecklistPlayer, store: FarmStore): CoopViewer = CoopViewer(player.viewed(store), player::forWrite)
    }
}

/** The shell's [CoopViewer] (over [LocalShellEnvironment]'s co-op service and farm store), remembered per environment. */
@Composable
fun rememberCoopViewer(): CoopViewer {
    val environment = LocalShellEnvironment.current
    return remember(environment) { CoopViewer.of(ChecklistPlayer(environment.coop), environment.farmStore) }
}

/**
 * One [build] per viewed player (distinct), each in a scope of its own that the next player's build cancels, held in
 * [scope] (a holder's `viewModelScope`): null until the first build returns. Until the new player's build returns, the
 * previous source stays (its flows stopped), so a switch never blanks the screen; a write in that window still asks
 * [CoopViewer.playerAt] and lands on the player viewed now.
 *
 * A build that throws ends the flow: [onFailure] gets the error (the holder logs it and draws its failure row); with
 * none, the error is thrown in [scope], as a holder's single load did before.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <S : Any> CoopViewer.sourcePerPlayer(
    scope: CoroutineScope,
    onFailure: ((Throwable) -> Unit)? = null,
    build: suspend (sourceScope: CoroutineScope, playerId: String) -> S,
): StateFlow<S?> =
    viewedPlayer.distinctUntilChanged()
        .flatMapLatest { player ->
            channelFlow {
                send(build(this, player))
                awaitClose()
            }
        }
        .catch { error -> onFailure?.invoke(error) ?: throw error }
        .stateIn(scope, SharingStarted.Eagerly, null)
