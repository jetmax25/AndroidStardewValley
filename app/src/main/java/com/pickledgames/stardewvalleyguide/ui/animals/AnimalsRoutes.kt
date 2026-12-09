package com.pickledgames.stardewvalleyguide.ui.animals

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.animals.AnimalChoresModel
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterModel
import com.pickledgames.stardewvalleyguide.animals.AnimalsBook
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmPlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Animals' routes (ASV-400; iOS the Farm hub's "Animals" row and `openSearchResult`'s `.animal`,
 * `AppShellCoordinator.swift:2174-2179`: the animal type, or the Animals root when the id is gone). Registered on every
 * tab's graph by `farmDestinations`. ASV-467 puts today's chores ([AnimalChoresScreen]) on `animals`, the start of a
 * nested graph whose entry holds the group's one source (A14), and My animals ([AnimalRosterScreen]) on
 * `animals/roster` inside it. The animal page, the entry page and the editor stay Coming soon until ASV-468.
 */

/** Animals' routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object AnimalsRoutes {
    const val TYPE_ID: String = "typeId"
    const val UUID: String = "uuid"

    /** The editor's `{uuid}` for a new animal. Part of a route: never change it. */
    const val NEW: String = "new"

    /** The Animals root (chores), on [tab]. */
    fun animals(tab: ShellTab): String = "${tab.route}/animals"

    /** My animals, on [tab]. */
    fun roster(tab: ShellTab): String = "${animals(tab)}/roster"

    /** The animal type [typeId] (an `Animals.json` id, a search result's id without `animal:`), on [tab]. */
    fun animal(tab: ShellTab, typeId: String): String = "${tab.route}/animal/${Uri.encode(typeId)}"

    /** The roster entry [uuid], on [tab]. */
    fun entry(tab: ShellTab, uuid: String): String = "${animals(tab)}/entry/${Uri.encode(uuid)}"

    /** The roster entry editor for [uuid] on [tab]; null ([NEW]) adds an animal. */
    fun edit(tab: ShellTab, uuid: String? = null): String = "${animals(tab)}/edit/${Uri.encode(uuid ?: NEW)}"

    internal fun animalPattern(tab: ShellTab): String = "${tab.route}/animal/{$TYPE_ID}"
    internal fun entryPattern(tab: ShellTab): String = "${animals(tab)}/entry/{$UUID}"
    internal fun editPattern(tab: ShellTab): String = "${animals(tab)}/edit/{$UUID}"

    /**
     * The nested graph holding today's chores (its start) and My animals on [tab]; its entry holds their one source
     * ([rememberAnimalsSource]). `animalsGroup`, a sibling of `animals`, never a child of it, so no `animals/...` or
     * `animal/{typeId}` pattern matches it.
     */
    internal fun group(tab: ShellTab): String = "${tab.route}/animalsGroup"
}

/**
 * `animals` and `animals/roster` in the nested graph [AnimalsRoutes.group] (the chores are its start), then
 * `animal/{typeId}`, `animals/entry/{uuid}` and `animals/edit/{uuid}` on [tab] (Coming soon until ASV-468), each
 * registered once.
 */
fun NavGraphBuilder.animalsDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    val uuid = listOf(navArgument(AnimalsRoutes.UUID) { type = NavType.StringType })
    navigation(route = AnimalsRoutes.group(tab), startDestination = AnimalsRoutes.animals(tab)) {
        composable(AnimalsRoutes.animals(tab)) { AnimalChoresScreen(deps(tab), tab) }
        composable(AnimalsRoutes.roster(tab)) { AnimalRosterScreen(deps(tab), tab) }
    }
    farmPlaceholder(
        AnimalsRoutes.animalPattern(tab),
        FarmHubRoute.Animals,
        listOf(navArgument(AnimalsRoutes.TYPE_ID) { type = NavType.StringType }),
    )
    farmPlaceholder(AnimalsRoutes.entryPattern(tab), FarmHubRoute.Animals, uuid)
    farmPlaceholder(AnimalsRoutes.editPattern(tab), FarmHubRoute.Animals, uuid)
}

/**
 * What the Animals group reads once loaded: the tables as the screens read them ([AnimalsBook.load], a suspend call)
 * and the group's two models, today's chores and My animals, each built once.
 */
internal class AnimalsSource(val book: AnimalsBook, val chores: AnimalChoresModel, val roster: AnimalRosterModel)

/**
 * Where the Animals group keeps its one [AnimalsSource]: a [ViewModel] whose [viewModelScope] is both models' scope, so
 * their flows stop when the holder is cleared. Each model reads its domains per
 * `currentFarm().map { it?.id }.distinctUntilChanged()` itself and writes on the farm current when the write runs (A14,
 * LANES rule 3), so a farm switch, a day change or a rename never rebuilds the source. `animalRoster`, `animalChores`
 * and `animals` are shared domains, so nothing here keys on a player (A20: no viewed player is read or captured).
 */
internal class AnimalsSourceHolder(
    guideData: GuideData,
    store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
) : ViewModel() {
    /** Null while the tables load (each list draws its header alone, LANES rule 6). */
    val source: StateFlow<AnimalsSource?> = flow {
        val book = AnimalsBook.load(guideData)
        emit(
            AnimalsSource(
                book,
                AnimalChoresModel(store, book, displayOptions, viewModelScope),
                AnimalRosterModel(store, book, displayOptions, viewModelScope),
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "animals/source"
    }
}

/**
 * The Animals group's one [AnimalsSourceHolder] (A14, as `rememberMachinesSource`): it lives in the back-stack entry of
 * the nested graph [AnimalsRoutes.group] on [tab], so the chores and My animals pushed over them share it, Back reuses
 * it (each list's model keeps its options), and popping the group clears it. A screen with no group entry on that
 * tab's stack (a test hosting a screen alone) keeps it in its own entry (A18). The **holder itself** is remembered,
 * once per screen: the entry is looked up on first composition only, so a screen recomposing while it fades out after
 * its group was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberAnimalsSource(deps: FarmDependencies, tab: ShellTab): AnimalsSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "An Animals screen needs a ViewModelStoreOwner" }
    return remember(deps, tab, local) {
        val owner: ViewModelStoreOwner = deps.backStackEntry(AnimalsRoutes.group(tab)) ?: local
        val factory = viewModelFactory {
            initializer { AnimalsSourceHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions) }
        }
        ViewModelProvider.create(owner, factory)[AnimalsSourceHolder.KEY, AnimalsSourceHolder::class]
    }
}
