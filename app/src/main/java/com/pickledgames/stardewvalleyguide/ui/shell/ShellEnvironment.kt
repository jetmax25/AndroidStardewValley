package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What the shell's screens share (ASV-131), as iOS's `AppShellCoordinator` hands each feature its
 * dependencies: the game tables ([guideData], the app's one `GuideData`), the farms and their
 * progress ([farmStore]) and the feedback email ([feedback], "Report incorrect info").
 *
 * [farmName] is the shell's own farm line (ASV-346): the current farm's display name as the shell holds it, read
 * before the shell's first frame. A pushed screen reads it with [rememberShellFarmName], so its bar's farm line
 * draws in its first frame instead of one frame late (iOS sets the bar's two-line title before the screen appears).
 * It defaults to a flow holding null, for hosts that have no shell (tests).
 *
 * The activity provides it through [LocalShellEnvironment]; a screen that needs it reads it there.
 * Navigation is not in here: each tab's screens get their `openItem` / `openVillager` callbacks
 * from [StardewShell], so a result pushes on the tab it was opened from.
 */
@Immutable
class ShellEnvironment(
    val guideData: GuideData,
    val farmStore: FarmStore,
    val feedback: FeedbackComposer,
    val farmName: StateFlow<String?> = MutableStateFlow(null),
    /** The co-op players service (ASV-405); null in hosts that have no shell (tests). */
    val coop: CoopPlayers? = null,
    /**
     * The current farm's viewed player as a progress `playerId` (ASV-405, [CoopPlayers.viewedPlayer]): the host is
     * [ProgressScope.HOST]. Only the bar's switcher ([rememberCoopChrome]) reads it (the tab-pop watch in [StardewShell]
     * reads `CoopPlayers.viewedPlayer(farmId)`, ASV-547): it runs in the activity's scope and freezes when the activity is recreated. A screen's reads come from
     * `CoopPlayers.viewedPlayer(farmId)` and its writes call `CoopPlayers.viewedPlayerId(farmId)` at write time, both
     * through the one helper `ChecklistPlayer` (ASV-496); never this flow's value. Defaults to the host.
     */
    val viewedPlayer: StateFlow<String> = MutableStateFlow(ProgressScope.HOST),
)

/** The [ShellEnvironment] of the shell being drawn. Reading it with none provided is a wiring bug. */
val LocalShellEnvironment = staticCompositionLocalOf<ShellEnvironment> {
    error("No ShellEnvironment: provide one around StardewShell")
}
