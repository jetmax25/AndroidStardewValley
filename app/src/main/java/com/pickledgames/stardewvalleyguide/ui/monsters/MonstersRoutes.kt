package com.pickledgames.stardewvalleyguide.ui.monsters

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
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.monsters.MonstersSource
import com.pickledgames.stardewvalleyguide.ui.caveguide.CaveGuideRoutes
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
 * Monsters' routes (ASV-300; iOS the Checklists hub's "Monsters" row `AppShellCoordinator.swift:230`, its builders
 * `546-569`, `openSearchResult`'s monster case `2155-2160`). ASV-303 puts the root ([MonstersRootScreen]) and the Kill
 * goals ([KillGoalsScreen]) on `monsters` and `monsters/goals`, in one nested graph whose entry holds the group's one
 * [MonstersSource]; ASV-304 puts the monster list ([MonsterListScreen]) on `monsters/list`, in that graph, and the
 * monster page ([MonsterDetailScreen]) on `monster/{id}` on every tab.
 */

/** Monsters' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object MonstersRoutes {
    const val ID: String = "id"

    /** The Monsters hub row's screen (the root), on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.Monsters.route

    /** The Kill goals list (the Adventurer's Guild eradication goals), on the Checklists tab. */
    val goals: String get() = "${ChecklistsHubRoute.Monsters.route}/goals"

    /** The monster list, on the Checklists tab. */
    val list: String get() = "${ChecklistsHubRoute.Monsters.route}/list"

    /**
     * The page of the monster [id] (a `Monsters.json` id: `green-slime`), on [tab]. An id the table does not hold
     * shows the page's own empty state (the bar "Monsters" over the backdrop), never the root: iOS falls back to
     * `makeMonstersScreen`, but the root and its pages are Checklists-only routes (ASV-304).
     */
    fun monster(tab: ShellTab, id: String): String = "${tab.route}/monster/${Uri.encode(id)}"

    internal fun monsterPattern(tab: ShellTab): String = "${tab.route}/monster/{$ID}"

    /**
     * The nested graph holding the root and its two lists; its entry holds their one source ([rememberMonstersSource]).
     * `monstersGroup`, a sibling of `monsters`, never a child of it, and no `monster/{id}` pattern can match it.
     */
    internal val group: String get() = "${ChecklistsHubRoute.Monsters.route}Group"
}

/**
 * Monsters' routes on the Checklists tab only, in the nested graph [MonstersRoutes.group]: its hub row's root
 * ([MonstersRootScreen]), the Kill goals ([KillGoalsScreen]) and the monster list ([MonsterListScreen], ASV-304). Each
 * screen reads the group's one [MonstersSource].
 */
fun NavGraphBuilder.monstersTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = MonstersRoutes.group, startDestination = MonstersRoutes.hub) {
        composable(MonstersRoutes.hub) { MonstersRootScreen(deps(ShellTab.Checklists)) }
        composable(MonstersRoutes.goals) { KillGoalsScreen(deps(ShellTab.Checklists)) }
        composable(MonstersRoutes.list) { MonsterListScreen(deps(ShellTab.Checklists)) }
    }
}

/**
 * Monsters' routes on every tab: `monster/{id}`, the monster's page ([MonsterDetailScreen], ASV-304). Registered once
 * per graph. Above the monster list it reads the Monsters group's source; on any other tab (search) its own.
 */
fun NavGraphBuilder.monstersDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        MonstersRoutes.monsterPattern(tab),
        arguments = listOf(navArgument(MonstersRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        val dependencies = deps(tab)
        MonsterDetailScreen(
            dependencies,
            entry.arguments?.getString(MonstersRoutes.ID).orEmpty(),
            // iOS `monstersDeps.showCaveFloor`: a Mines row pushes the Cave Guide's floor on this tab's stack; any other
            // area has no floor, `floorFor` is null, and nothing is pushed.
            showCaveFloor = { area, floor -> CaveGuideRoutes.floorFor(tab, area, floor)?.let(dependencies.push) },
        )
    }
}

/** The words the Monsters screens say beyond their models', read through the catalog. */
object MonstersStrings {
    /** The hub row's title and the root's bar title (iOS `MonstersFeatureFactory.title`). */
    val TITLE: String get() = tr("Monsters")

    /** The Set kills dialog's field label (iOS "Kills"). */
    val KILLS: String get() = tr("Kills")

    /** The Set kills dialog's confirm button (iOS "Set"). */
    val SET: String get() = tr("Set")

    /** The Set kills dialog's cancel button (iOS "Cancel"). */
    val CANCEL: String get() = tr("Cancel")

    /** The item reward's lead-in before its chip (iOS "Reward:"). */
    val REWARD: String get() = tr("Reward:")

    /** The row drawn under the root's bar when the Monsters tables failed to load (Android only; ASV-537, 13.4.3). */
    val LOAD_FAILED: String get() = tr("Monsters could not be loaded.")
}

/**
 * Where a Monsters screen group keeps its one [MonstersSource]: a [ViewModel] whose [viewModelScope] holds the source's
 * scope, so the source's shared progress stops when the holder is cleared.
 *
 * Co-op (ASV-413): the source is keyed on the farm id (inside it) and on the viewed player ([viewer], one source per
 * player, [sourcePerPlayer]); its writes ask [CoopViewer.playerAt] at write time.
 *
 * The holder keeps the [CoopViewer] it was built with across an activity recreation: its reads are the farm's own
 * `CoopPlayers.viewedPlayer(farmId)` ([rememberCoopViewer], ASV-496), never the shell's flow.
 *
 * A load that throws (an unreadable table) is caught and logged, and [loadFailed] turns true, so the root draws its
 * failure row instead of crashing through [viewModelScope] (ASV-537, BACKLOG 13.4.3; Perfection's shape, ASV-448).
 */
internal class MonstersSourceHolder(guideData: GuideData, store: FarmStore, viewer: CoopViewer) : ViewModel() {
    private val failed = MutableStateFlow(false)

    /** True once the tables failed to load; the group then never gets a source. */
    val loadFailed: StateFlow<Boolean> = failed.asStateFlow()

    /** Null until the tables and the item graph are read. */
    val source: StateFlow<MonstersSource?> =
        viewer.sourcePerPlayer(
            viewModelScope,
            onFailure = { error ->
                Log.e(TAG, "Monsters tables failed to load", error)
                failed.value = true
            },
        ) { scope, player ->
            MonstersSource.load(guideData, store, scope, player, viewer.playerAt)
        }

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "monsters/source"

        private const val TAG = "MonstersSource"
    }
}

/**
 * The Monsters screen group's one shared [MonstersSource] (null while it loads), as `rememberQuestsSource`
 * (DECISIONS A14). The holder lives in the back-stack
 * entry of the nested graph [MonstersRoutes.group], so the root and its lists read and write through the same source
 * (one lock, one progress instance per farm), Back reuses it, and popping the group clears the holder and cancels the
 * source's scope. A screen outside the group (a test hosting it alone) keeps it in its own entry. The source follows the
 * current farm itself.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberMonstersSource(deps: ChecklistsDependencies): MonstersSource? =
    rememberMonstersHolder(deps).source.collectAsState().value

/**
 * The group's [MonstersSourceHolder] behind [rememberMonstersSource], remembered as that says: the root reads
 * its source and its [MonstersSourceHolder.loadFailed].
 */
@Composable
internal fun rememberMonstersHolder(deps: ChecklistsDependencies): MonstersSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Monsters screen needs a ViewModelStoreOwner" }
    val viewer = rememberCoopViewer()
    return remember(deps, local) {
        val owner = deps.backStackEntry(MonstersRoutes.group) ?: local
        val factory = viewModelFactory { initializer { MonstersSourceHolder(deps.guideData, deps.farmStore, viewer) } }
        ViewModelProvider.create(owner, factory)[MonstersSourceHolder.KEY, MonstersSourceHolder::class]
    }
}
