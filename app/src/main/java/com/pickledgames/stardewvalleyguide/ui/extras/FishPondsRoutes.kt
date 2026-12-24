package com.pickledgames.stardewvalleyguide.ui.extras

import android.net.Uri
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
import com.pickledgames.stardewvalleyguide.extras.FishPondSource
import com.pickledgames.stardewvalleyguide.extras.PondDestination
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Fish Ponds' routes (ASV-240; iOS the Farm hub's "Fish Ponds" row `AppShellCoordinator.swift:264`, `extrasDeps`
 * `962-979`, `ExtrasFeatureFactory.makeFishPonds` / `make(_:)` / `makeFishPondDetail` `ExtrasFeature.swift:118-156`).
 * Registered on every tab's graph (so the Farm tab has them without a shell edit), once per graph. ASV-261 puts the
 * screens on them: the root ([FishPondsRootScreen]), the two lists ([PondListScreen]) and a fish's pond page
 * ([FishPondScreen]), all in one nested graph per tab whose entry holds the group's one [FishPondSource].
 */

/** Fish Ponds' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object FishPondsRoutes {
    const val ID: String = "id"
    const val KIND: String = "kind"

    /** The `{kind}` of the "My ponds" list. Part of a route: never change it. */
    const val MY_PONDS_KIND: String = "myPonds"

    /** The `{kind}` of the "Fish" list. Part of a route: never change it. */
    const val FISH_KIND: String = "fish"

    /** The Fish Ponds screen, on [tab]: the Farm hub's "Fish Ponds" row opens it on the Farm tab. */
    fun hub(tab: ShellTab): String = "${tab.route}/fishPonds"

    /** One list of the Fish Ponds screen ([kind] names it), on [tab]. */
    fun list(tab: ShellTab, kind: String): String = "${hub(tab)}/list/${Uri.encode(kind)}"

    /** The list of [destination] on [tab]. */
    fun list(tab: ShellTab, destination: PondDestination): String = list(tab, kind(destination))

    /** The pond of the fish [id] (a `FishPonds.json` id: `goby`), on [tab]. */
    fun pond(tab: ShellTab, id: String): String = "${hub(tab)}/pond/${Uri.encode(id)}"

    /** [destination]'s `{kind}`. */
    fun kind(destination: PondDestination): String = when (destination) {
        PondDestination.MY_PONDS -> MY_PONDS_KIND
        PondDestination.FISH -> FISH_KIND
    }

    /** The list a `{kind}` names; null for any other text. */
    fun destination(kind: String): PondDestination? = when (kind) {
        MY_PONDS_KIND -> PondDestination.MY_PONDS
        FISH_KIND -> PondDestination.FISH
        else -> null
    }

    /**
     * The nested graph holding [tab]'s Fish Ponds screens; its entry holds their one source ([rememberFishPondSource]).
     * `fishPondsGroup`, a sibling of `fishPonds`, never a child of it: no `fishPonds/list/{kind}` or
     * `fishPonds/pond/{id}` pattern can match it.
     */
    internal fun group(tab: ShellTab): String = "${hub(tab)}Group"

    internal fun listPattern(tab: ShellTab): String = "${hub(tab)}/list/{$KIND}"
    internal fun pondPattern(tab: ShellTab): String = "${hub(tab)}/pond/{$ID}"
}

/** The words the Fish Ponds screens say beyond their models'. English only until the languages ticket (S9, D9). */
object FishPondsStrings {
    /** The Farm hub row's title and the root's bar title (iOS `ExtrasFeatureFactory.fishPondsTitle`). */
    val TITLE: String get() = tr("Fish Ponds")
}

/**
 * Fish Ponds' routes on every tab, in the nested graph [FishPondsRoutes.group]: `fishPonds` (the root), then
 * `fishPonds/list/{kind}` and `fishPonds/pond/{id}`. Each screen reads the group's one [FishPondSource].
 */
fun NavGraphBuilder.fishPondsDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    navigation(route = FishPondsRoutes.group(tab), startDestination = FishPondsRoutes.hub(tab)) {
        composable(FishPondsRoutes.hub(tab)) { FishPondsRootScreen(deps(tab), tab) }
        composable(
            FishPondsRoutes.listPattern(tab),
            arguments = listOf(navArgument(FishPondsRoutes.KIND) { type = NavType.StringType }),
        ) { entry ->
            PondListScreen(deps(tab), tab, entry.arguments?.getString(FishPondsRoutes.KIND).orEmpty())
        }
        composable(
            FishPondsRoutes.pondPattern(tab),
            arguments = listOf(navArgument(FishPondsRoutes.ID) { type = NavType.StringType }),
        ) { entry ->
            FishPondScreen(deps(tab), tab, entry.arguments?.getString(FishPondsRoutes.ID).orEmpty())
        }
    }
}

/**
 * Where a Fish Ponds screen group keeps its one [FishPondSource]: a [ViewModel] whose [viewModelScope] is the source's
 * scope, so the source's shared progress stops when the holder is cleared.
 */
internal class FishPondSourceHolder(guideData: GuideData, store: FarmStore) : ViewModel() {
    /** Null until the table and the item graph are read. */
    val source: StateFlow<FishPondSource?> =
        flow { emit(FishPondSource.load(guideData, store, viewModelScope)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "extras/fishPonds/source"
    }
}

/**
 * The Fish Ponds screen group's one shared [FishPondSource] (null while it loads), as [rememberBooksSource]. The holder
 * lives in the back-stack entry of [tab]'s nested graph [FishPondsRoutes.group], so the root, the lists and a pond page
 * read and write through the same source (one progress instance; its writes take the farm's process-wide lock,
 * `FishPondSource.lockFor`, shared with any other source of the farm, ASV-535), Back reuses it, and popping the group
 * clears the holder and cancels the source's scope. A screen hosted alone (a test) keeps it in its own entry. The
 * source follows the current farm itself: a farm switch re-reads its ponds.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberFishPondSource(deps: ChecklistsDependencies, tab: ShellTab): FishPondSource? {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Fish Ponds screen needs a ViewModelStoreOwner" }
    val holder = remember(deps, tab, local) {
        val owner = deps.backStackEntry(FishPondsRoutes.group(tab)) ?: local
        val factory = viewModelFactory { initializer { FishPondSourceHolder(deps.guideData, deps.farmStore) } }
        ViewModelProvider.create(owner, factory)[FishPondSourceHolder.KEY, FishPondSourceHolder::class]
    }
    return holder.source.collectAsState().value
}
