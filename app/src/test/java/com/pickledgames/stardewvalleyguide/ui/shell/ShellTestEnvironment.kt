package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking

/**
 * A [ShellEnvironment] for a screen hosted without the shell (ASV-413): the screens read the shell's farm line
 * ([rememberShellFarmName]), the co-op chrome ([rememberCoopChrome]) and the co-op service from [LocalShellEnvironment],
 * as the shell provides them. A screen's viewed player comes from that service's `viewedPlayer(farmId)` through
 * `ChecklistPlayer` (ASV-496); [viewedPlayer] here feeds only the bar's switcher.
 *
 * The farm line is [store]'s current farm's display name **as stored now**, as the shell reads it before its first frame
 * ("" with no farm: the line drawn empty, as the screens' own first read drew it before ASV-413). No co-op service
 * unless [coop] is given: the host reads and writes.
 */
fun shellTestEnvironment(
    guideData: GuideData,
    store: FarmStore,
    coop: CoopPlayers? = null,
    viewedPlayer: StateFlow<String> = MutableStateFlow(ProgressScope.HOST),
): ShellEnvironment {
    val name = runBlocking { farmDisplayName(store.currentFarm().first()?.name.orEmpty()) }
    return buildTestShellEnvironment(guideData, store, FeedbackComposer(NoMail), MutableStateFlow(name), coop, viewedPlayer)
}

/**
 * The shell's farm line as `ShellActivity` builds it: the current farm's display name (null with no farm), read now
 * and then following [store] (a rename, a farm switch) in [scope].
 */
fun shellFarmNames(store: FarmStore, scope: CoroutineScope): StateFlow<String?> =
    store.currentFarm().map { it?.displayName }
        .stateIn(scope, SharingStarted.Eagerly, runBlocking { store.currentFarm().first()?.displayName })

/**
 * A [ShellEnvironment] as the shell builds it for [store] (ASV-413): the live farm line ([shellFarmNames]) and, when
 * given, the co-op service and its viewed player. For hosts of the whole [StardewShell].
 */
fun liveShellEnvironment(
    guideData: GuideData,
    store: FarmStore,
    composer: FeedbackComposer,
    scope: CoroutineScope,
    coop: CoopPlayers? = null,
): ShellEnvironment = buildTestShellEnvironment(
    guideData, store, composer, shellFarmNames(store, scope), coop,
    coop?.viewedPlayer() ?: MutableStateFlow(ProgressScope.HOST),
)

/**
 * ASV-531: the one place a test helper builds a [ShellEnvironment]. [shellTestEnvironment] (farm line read now and
 * fixed), [liveShellEnvironment] (read now, then following the store) and the Checklists helper
 * (`ui/checklists/ChecklistsTestShell.kt`'s `rememberTestShellEnvironment`: null first, then following the store) each
 * pass their own farm line and viewed player; nothing else differs.
 */
fun buildTestShellEnvironment(
    guideData: GuideData,
    store: FarmStore,
    composer: FeedbackComposer,
    farmName: StateFlow<String?>,
    coop: CoopPlayers?,
    viewedPlayer: StateFlow<String>,
): ShellEnvironment = ShellEnvironment(guideData, store, composer, farmName, coop, viewedPlayer)

/** [content] under [environment] ([LocalShellEnvironment]). */
@Composable
fun WithShellEnvironment(environment: ShellEnvironment, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalShellEnvironment provides environment, content = content)
}
