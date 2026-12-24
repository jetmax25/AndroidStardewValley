package com.pickledgames.stardewvalleyguide.ui.achievements

import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.achievements.AchievementsSource
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.CoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.sourcePerPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Achievements' routes (ASV-300; iOS the Checklists hub's "Achievements" row `AppShellCoordinator.swift:239`, its
 * builders `1028-1056`, `openSearchResult`'s achievement case `2217-2222`, and Equipment's "Reward for" link
 * `1003-1010`). ASV-311 puts the screens on them: the hub row shows the Achievements list ([AchievementsListScreen]) and
 * `achievement/{id}` an achievement's page ([AchievementDetailScreen]) on every tab.
 */

/** Achievements' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object AchievementsRoutes {
    const val ID: String = "id"

    /** The Achievements hub row's screen (the list), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Achievements.route

    /**
     * The page of the achievement [id] (an `Achievements.json` id: `greenhorn`), on [tab]. An id the table does not
     * hold shows the Achievements list there, on [tab]: only search pushes such an id (iOS `openSearchResult` falls
     * back to `makeAchievementsScreen`, `2217-2222`). The list's row checks the id first and pushes nothing for an
     * unknown one ([page]); Equipment's "Reward for" does the same against the ids its catalog read through the same
     * decoder (`openReward` in `EquipmentPageScreen.kt`, ASV-447).
     */
    fun achievement(tab: ShellTab, id: String): String = "${tab.route}/achievement/${Uri.encode(id)}"

    /**
     * Where the list's row opens [id] on [tab]: its page, or null, pushing nothing, for an id [source]'s table does not
     * hold (iOS `AchievementsFeature.swift:63-66`: `makeDetail` returns nil and nothing is pushed).
     */
    fun page(tab: ShellTab, id: String, source: AchievementsSource): String? =
        source.achievement(id)?.let { achievement(tab, id) }

    /**
     * The nested graph holding the hub row's list ([achievementsTabDestinations]); its entry holds the source. Not
     * matched by any `achievement/{id}` pattern (`tab/Checklists/achievements/group`).
     */
    internal val group: String get() = "${ChecklistsHubRoute.Achievements.route}/group"

    internal fun achievementPattern(tab: ShellTab): String = "${tab.route}/achievement/{$ID}"
}

/** The Achievements list's bar title, equal to the hub row's title (iOS `AchievementsFeatureFactory.title`). */
object AchievementsScreenStrings {
    val TITLE: String get() = tr("Achievements")

    /** The row drawn under the list's bar when the Achievements table failed to load (Android only; ASV-537). */
    val LOAD_FAILED: String get() = tr("Achievements could not be loaded.")
}

/** The Achievements list's test tags. */
object AchievementsListTags {
    /** The failure row under the bar ([AchievementsScreenStrings.LOAD_FAILED]). */
    const val LOAD_FAILED: String = "achievements.loadFailed"
}

/**
 * Achievements' routes on the Checklists tab only: the hub row's list ([AchievementsListScreen]), inside the nested
 * graph [AchievementsRoutes.group], whose back-stack entry holds the group's one [AchievementsSource]
 * ([rememberAchievementsSource]); a page opened above it on this tab reads the same source.
 */
fun NavGraphBuilder.achievementsTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = AchievementsRoutes.group, startDestination = AchievementsRoutes.hub) {
        composable(AchievementsRoutes.hub) { AchievementsListScreen(deps(ShellTab.Checklists), ShellTab.Checklists) }
    }
}

/**
 * Achievements' routes on every tab: `achievement/{id}`, the achievement's page ([AchievementDetailScreen]), or the
 * Achievements list on that tab for an id the table does not hold. Registered once per graph.
 */
fun NavGraphBuilder.achievementsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        AchievementsRoutes.achievementPattern(tab),
        arguments = listOf(navArgument(AchievementsRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        AchievementDetailScreen(deps(tab), tab, entry.arguments?.getString(AchievementsRoutes.ID).orEmpty())
    }
}

/**
 * Where the achievements screen group keeps its one [AchievementsSource]: a [ViewModel] whose [viewModelScope] holds
 * the source's scope, so the source's shared progress stops when the holder is cleared.
 *
 * Co-op (ASV-413): the source is keyed on the farm id (inside it) and on the viewed player ([viewer], one source per
 * player with that player's counts, [sourcePerPlayer]); its writes ask [CoopViewer.playerAt] at write time.
 *
 * The holder keeps the [CoopViewer] it was built with across an activity recreation: its reads are the farm's own
 * `CoopPlayers.viewedPlayer(farmId)` ([rememberCoopViewer], ASV-496), never the shell's flow.
 *
 * A load that throws (an unreadable table) is caught and logged, and [loadFailed] turns true, so the root draws its
 * failure row instead of crashing through [viewModelScope] (ASV-537, BACKLOG 13.4.3; Perfection's shape, ASV-448).
 */
internal class AchievementsSourceHolder(guideData: GuideData, store: FarmStore, viewer: CoopViewer) : ViewModel() {
    private val failed = MutableStateFlow(false)

    /** True once the tables failed to load; the group then never gets a source. */
    val loadFailed: StateFlow<Boolean> = failed.asStateFlow()

    /** Null until the table and the item graph are read. */
    val source: StateFlow<AchievementsSource?> =
        viewer.sourcePerPlayer(
            viewModelScope,
            onFailure = { error ->
                Log.e(TAG, "Achievements table failed to load", error)
                failed.value = true
            },
        ) { scope, player ->
            AchievementsSource.load(guideData, store, scope, player, viewer.playerAt)
        }

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "achievements/source"

        private const val TAG = "AchievementsSource"
    }
}

/**
 * The achievements screen group's one shared [AchievementsSource] (null while it loads), as Books'
 * `rememberBooksSource` (DECISIONS A14). The holder lives in the back-stack entry of the nested graph
 * [AchievementsRoutes.group], so the list and a page opened above it on the Checklists tab read and write through the
 * same source, Back reuses it, and popping the list clears the holder and cancels the source's scope. Outside that
 * graph (a page opened on another tab by search, or a screen hosted alone in a test) it lives in the calling screen's
 * own entry. The source follows the current farm itself: a farm switch re-reads its flags and counts.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberAchievementsSource(deps: ChecklistsDependencies): AchievementsSource? =
    rememberAchievementsHolder(deps).source.collectAsState().value

/**
 * The group's [AchievementsSourceHolder] behind [rememberAchievementsSource], remembered as that says: the root reads
 * its source and its [AchievementsSourceHolder.loadFailed].
 */
@Composable
internal fun rememberAchievementsHolder(deps: ChecklistsDependencies): AchievementsSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "An achievements screen needs a ViewModelStoreOwner" }
    val viewer = rememberCoopViewer()
    return remember(deps, local) {
        val owner = deps.backStackEntry(AchievementsRoutes.group) ?: local
        val factory = viewModelFactory { initializer { AchievementsSourceHolder(deps.guideData, deps.farmStore, viewer) } }
        ViewModelProvider.create(owner, factory)[AchievementsSourceHolder.KEY, AchievementsSourceHolder::class]
    }
}
