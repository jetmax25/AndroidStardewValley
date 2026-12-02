package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

/**
 * The shell's farm name ([ShellEnvironment.farmName], ASV-346), for a screen's bar farm line: the display name
 * ("Sunny Farm"), or null while the shell has none.
 *
 * Read with the `StateFlow` overload of `collectAsState`, whose initial state is the flow's current value (what the
 * ticket's `collectAsState(initial = flow.value)` means; lint forbids reading `.value` in composition), so a screen pushed after the shell loaded the farm has the
 * name in its first composed frame; a screen's own `produceState(null) { farmStore.currentFarm()… }` draws null in that
 * frame and the name one frame later. iOS: the bar's two-line title (`StardewBarTitle.swift`) is set before the screen
 * appears.
 */
@Composable
fun rememberShellFarmName(): String? {
    val name by LocalShellEnvironment.current.farmName.collectAsState()
    return name
}
