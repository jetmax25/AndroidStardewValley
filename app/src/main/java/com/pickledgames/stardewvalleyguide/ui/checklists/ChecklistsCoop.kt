package com.pickledgames.stardewvalleyguide.ui.checklists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment

/**
 * The [ChecklistPlayer] of the shell being drawn (ASV-412): reads key on its viewed player
 * ([com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment.viewedPlayer]); writes ask its co-op service at write
 * time. Remembered per environment, so a screen's source is built once and re-keys through the flow.
 */
@Composable
fun rememberChecklistPlayer(): ChecklistPlayer {
    val environment = LocalShellEnvironment.current
    return remember(environment) { ChecklistPlayer(environment.viewedPlayer, environment.coop) }
}
