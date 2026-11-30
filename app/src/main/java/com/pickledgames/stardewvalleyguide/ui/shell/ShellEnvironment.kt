package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData

/**
 * What the shell's screens share (ASV-131), as iOS's `AppShellCoordinator` hands each feature its
 * dependencies: the game tables ([guideData], the app's one `GuideData`), the farms and their
 * progress ([farmStore]) and the feedback email ([feedback], "Report incorrect info").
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
)

/** The [ShellEnvironment] of the shell being drawn. Reading it with none provided is a wiring bug. */
val LocalShellEnvironment = staticCompositionLocalOf<ShellEnvironment> {
    error("No ShellEnvironment: provide one around StardewShell")
}
