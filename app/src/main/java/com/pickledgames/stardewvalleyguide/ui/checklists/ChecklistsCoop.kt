package com.pickledgames.stardewvalleyguide.ui.checklists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment

/**
 * The [ChecklistPlayer] over the shell's co-op service (ASV-412, ASV-496): reads come from that service's per-farm flow
 * (`CoopPlayers.viewedPlayer(farmId)`, [ChecklistPlayer.viewedOn]), never the shell's own viewed-player flow; writes
 * call `CoopPlayers.viewedPlayerId(farmId)` at write time ([ChecklistPlayer.forWrite]). Remembered per environment; a
 * source built on an earlier one keeps following the switch, since the per-farm flow is process-lived.
 */
@Composable
fun rememberChecklistPlayer(): ChecklistPlayer {
    val environment = LocalShellEnvironment.current
    return remember(environment) { ChecklistPlayer(environment.coop) }
}
