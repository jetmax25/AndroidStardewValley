package com.pickledgames.stardewvalleyguide.ui.skills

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
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.skills.SkillsSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.CoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopViewer
import com.pickledgames.stardewvalleyguide.ui.shell.sourcePerPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/*
 * Skills' routes (ASV-300; iOS the Checklists hub's "Skills" row `AppShellCoordinator.swift:237`, its builders
 * `917-938`, `openSearchResult`'s skill case `2204-2210`). ASV-307 puts the root ([SkillsRootScreen]) on the hub row
 * and a skill's page ([SkillPageScreen]) on `skill/{id}`; ASV-308 puts the Mastery list ([MasteryListScreen]) on
 * `skills/mastery`.
 */

/** Skills' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object SkillsRoutes {
    const val ID: String = "id"

    /** The Skills hub row's screen (the root), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Skills.route

    /** The Mastery list, on the Checklists tab. */
    val mastery: String get() = "${ChecklistsHubRoute.Skills.route}/mastery"

    /**
     * The page of the skill [id], on [tab]: a skill id (`farming`) or a search result's profession, `profession.<id>`
     * (`profession.tiller`), which the page resolves to its skill (iOS opens the profession's skill page,
     * `AppShellCoordinator.swift:2204-2210`). An id the tables do not hold shows the page's own empty state,
     * never the root: iOS falls back to `makeSkillsScreen`, but the root is a Checklists-only route.
     */
    fun skill(tab: ShellTab, id: String): String = "${tab.route}/skill/${Uri.encode(id)}"

    /**
     * The nested graph holding the root and the Mastery list on the Checklists tab; its entry holds the group's one
     * [SkillsSource] ([rememberSkillsSource]). `skillsGroup`, a sibling of `skills`: no `skill/{id}` or `skills/…`
     * pattern can match it.
     */
    internal val group: String get() = "${ChecklistsHubRoute.Skills.route}Group"

    internal fun skillPattern(tab: ShellTab): String = "${tab.route}/skill/{$ID}"
}

/**
 * Skills' routes on the Checklists tab only, in the nested graph [SkillsRoutes.group]: the hub row's root
 * ([SkillsRootScreen]) and the Mastery list ([MasteryListScreen]), which share the group's one source (A14), so a claim
 * on the list shows on the root's Mastery row after Back. A skill's page pushed from the root (`skill/{id}`,
 * registered by [skillsDestinations]) reads the same group's source.
 */
fun NavGraphBuilder.skillsTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = SkillsRoutes.group, startDestination = SkillsRoutes.hub) {
        composable(SkillsRoutes.hub) { SkillsRootScreen(deps(ShellTab.Checklists)) }
        composable(SkillsRoutes.mastery) { MasteryListScreen(deps(ShellTab.Checklists)) }
    }
}

/** Skills' routes on every tab: `skill/{id}`, the skill's page ([SkillPageScreen]). Registered once per graph. */
fun NavGraphBuilder.skillsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        SkillsRoutes.skillPattern(tab),
        arguments = listOf(navArgument(SkillsRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        SkillPageScreen(deps(tab), tab, entry.arguments?.getString(SkillsRoutes.ID).orEmpty())
    }
}

/**
 * Where a Skills screen group keeps its one [SkillsSource]: a [ViewModel] whose [viewModelScope] holds the source's
 * scope, so the source's shared progress (one `SkillsProgress` per farm id) stops when the holder is cleared.
 *
 * Co-op (ASV-413): the source is keyed on the farm id (inside it) and on the viewed player ([viewer], one source per
 * player, [sourcePerPlayer]); its writes ask [CoopViewer.playerAt] at write time.
 *
 * A load that throws (an unreadable table) is caught and logged, and [loadFailed] turns true, so the root draws its
 * failure row instead of crashing through [viewModelScope] (ASV-537, BACKLOG 13.4.3; Perfection's shape, ASV-448).
 *
 * The holder keeps the [CoopViewer] it was built with across an activity recreation: its reads are the farm's own
 * `CoopPlayers.viewedPlayer(farmId)` ([rememberCoopViewer], ASV-496), never the shell's flow.
 */
internal class SkillsSourceHolder(guideData: GuideData, store: FarmStore, viewer: CoopViewer) : ViewModel() {
    private val failed = MutableStateFlow(false)

    /** True once the tables failed to load; the group then never gets a source. */
    val loadFailed: StateFlow<Boolean> = failed.asStateFlow()

    /** Null until the tables are read, and for good when they fail to ([loadFailed]). */
    val source: StateFlow<SkillsSource?> =
        viewer.sourcePerPlayer(
            viewModelScope,
            onFailure = { error ->
                Log.e(TAG, "Skills tables failed to load", error)
                failed.value = true
            },
        ) { scope, player ->
            SkillsSource.load(guideData, store, scope, player, viewer.playerAt)
        }

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "skills/source"

        private const val TAG = "SkillsSource"
    }
}

/**
 * The Skills screen group's one shared [SkillsSource] (null while it loads), as `rememberBooksSource` (DECISIONS A14).
 * On the Checklists tab the holder lives in the entry of the nested graph [SkillsRoutes.group], so the root and a
 * skill's page pushed above it read and write through the same source (one profession lock, one progress instance per
 * farm id), Back reuses it, and popping the root clears the holder. A skill's page on another [tab] (a search result),
 * or a screen hosted alone in a test, keeps its own source in its own entry. The source follows the current farm
 * itself: a farm switch re-reads the new farm's levels and choices.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberSkillsSource(deps: ChecklistsDependencies, tab: ShellTab): SkillsSource? =
    rememberSkillsHolder(deps, tab).source.collectAsState().value

/**
 * The group's [SkillsSourceHolder] behind [rememberSkillsSource], remembered as that says: the root reads its source and
 * its [SkillsSourceHolder.loadFailed].
 */
@Composable
internal fun rememberSkillsHolder(deps: ChecklistsDependencies, tab: ShellTab): SkillsSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Skills screen needs a ViewModelStoreOwner" }
    val viewer = rememberCoopViewer()
    return remember(deps, tab, local) {
        val group = if (tab == ShellTab.Checklists) deps.backStackEntry(SkillsRoutes.group) else null
        val factory = viewModelFactory { initializer { SkillsSourceHolder(deps.guideData, deps.farmStore, viewer) } }
        ViewModelProvider.create(group ?: local, factory)[SkillsSourceHolder.KEY, SkillsSourceHolder::class]
    }
}
