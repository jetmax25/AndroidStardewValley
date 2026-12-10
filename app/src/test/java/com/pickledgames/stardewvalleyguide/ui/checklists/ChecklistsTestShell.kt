package com.pickledgames.stardewvalleyguide.ui.checklists

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A test host's shell for the sprint-4 Checklists screens (ASV-412), which read the shell's farm line
 * ([com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName]), its co-op service and its viewed player from
 * [LocalShellEnvironment]. The farm line follows [store]'s current farm as `ShellActivity` does
 * (`store.currentFarm().map { it?.displayName }`), so a screen draws the line it drew before sprint 6. [coop] (null: a
 * single-player host) also gives the viewed player, through [CoopPlayers.viewedPlayer].
 */
@Composable
fun rememberTestShellEnvironment(
    store: FarmStore,
    guideData: GuideData,
    composer: FeedbackComposer = TestShell.composer,
    coop: CoopPlayers? = null,
): ShellEnvironment {
    val farmName = remember(store) { MutableStateFlow<String?>(null) }
    LaunchedEffect(store, farmName) { store.currentFarm().collect { farmName.value = it?.displayName } }
    return remember(store, guideData, composer, coop, farmName) {
        val viewed: StateFlow<String> = coop?.viewedPlayer() ?: MutableStateFlow(ProgressScope.HOST)
        buildTestShellEnvironment(guideData, store, composer, farmName, coop, viewed)
    }
}

/** [content] under [rememberTestShellEnvironment]'s environment. */
@Composable
fun WithTestShell(
    store: FarmStore,
    guideData: GuideData,
    composer: FeedbackComposer = TestShell.composer,
    coop: CoopPlayers? = null,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalShellEnvironment provides rememberTestShellEnvironment(store, guideData, composer, coop),
        content = content,
    )
}

/** The test shell's fixed parts. */
object TestShell {
    /** A feedback composer that sends nothing. */
    val composer: FeedbackComposer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
}
