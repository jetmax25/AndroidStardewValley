package com.pickledgames.stardewvalleyguide.ui.animals

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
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
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Animals' routes (ASV-400; iOS the Farm hub's "Animals" row and `openSearchResult`'s `.animal`,
 * `AppShellCoordinator.swift:2174-2179`: the animal type, or the Animals root when the id is gone). Registered on every
 * tab's graph by `farmDestinations`. ASV-467 puts today's chores ([AnimalChoresScreen]) on `animals`, the start of a
 * nested graph whose entry holds the group's one source (A14), and My animals ([AnimalRosterScreen]) on
 * `animals/roster` inside it. ASV-468 puts the animal type's page ([AnimalPageScreen]) on `animal/{typeId}`, a roster
 * entry's page ([AnimalEntryPageScreen]) on `animals/entry/{uuid}` and the add or edit form ([AnimalEditorScreen]) on
 * `animals/edit/{uuid}`, each beside the group. ASV-481 puts the co-op player switcher on the chores' bar alone
 * ([AnimalChoresScreen], iOS `coopScoped(.animals, …)`, `AppShellCoordinator.swift:768`); My animals, the pages and the
 * editor carry none, and no holder here keys on a player.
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
 * `animal/{typeId}` (the type's page), `animals/entry/{uuid}` (a roster entry's page) and `animals/edit/{uuid}` (the
 * form; [AnimalsRoutes.NEW] adds) on [tab], each registered once. The three pages sit beside the group, never inside
 * it: a page inside it would open an Animals group under every search result.
 */
fun NavGraphBuilder.animalsDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    val uuid = listOf(navArgument(AnimalsRoutes.UUID) { type = NavType.StringType })
    navigation(route = AnimalsRoutes.group(tab), startDestination = AnimalsRoutes.animals(tab)) {
        composable(AnimalsRoutes.animals(tab)) { AnimalChoresScreen(deps(tab), tab) }
        composable(AnimalsRoutes.roster(tab)) { AnimalRosterScreen(deps(tab), tab) }
    }
    composable(
        AnimalsRoutes.animalPattern(tab),
        arguments = listOf(navArgument(AnimalsRoutes.TYPE_ID) { type = NavType.StringType }),
    ) { entry ->
        AnimalPageScreen(deps(tab), tab, entry.arguments?.getString(AnimalsRoutes.TYPE_ID).orEmpty())
    }
    composable(AnimalsRoutes.entryPattern(tab), arguments = uuid) { entry ->
        AnimalEntryPageScreen(deps(tab), tab, entry.arguments?.getString(AnimalsRoutes.UUID).orEmpty())
    }
    composable(AnimalsRoutes.editPattern(tab), arguments = uuid) { entry ->
        val id = entry.arguments?.getString(AnimalsRoutes.UUID)
        AnimalEditorScreen(deps(tab), tab, entryId = id?.takeUnless { it == AnimalsRoutes.NEW })
    }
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
    private val guideData: GuideData,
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

    /**
     * What an entry's page reads beside the group's book (ASV-468): FarmCalc's catalog and the item graph, loaded the
     * first time a page asks and kept for the group's later pages. Null while they load. The lists never read it, so a
     * group that opens no page never loads the catalog.
     */
    val pageTables: StateFlow<AnimalPageTables?> by lazy {
        flow { emit(AnimalPageTables.load(guideData, source.filterNotNull().first().book)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "animals/source"
    }
}

/**
 * What an animal's page reads (ASV-468): the tables ([book]), FarmCalc's [catalog] (raw and best-use values) and the
 * item [graph] (a product's sprite).
 */
internal class AnimalPageTables(val book: AnimalsBook, val catalog: FarmCalcCatalog, val graph: ItemGraph) {
    companion object {
        /** The bundled tables; [book] when the caller has it loaded already. */
        suspend fun load(guideData: GuideData, book: AnimalsBook? = null): AnimalPageTables =
            AnimalPageTables(book ?: AnimalsBook.load(guideData), FarmCalcCatalog.load(guideData), guideData.itemGraph())
    }
}

/**
 * Where an animal type's page (`animal/{typeId}`) keeps its tables: its own back-stack entry (A18, as
 * `MachinePageHolder`). Search pushes the page on any tab with no Animals group under it, and the page reads no list:
 * this holder loads the tables alone, where [AnimalsSourceHolder] would build the chores and the roster models too.
 * Null while they load.
 */
internal class AnimalPageHolder(guideData: GuideData) : ViewModel() {
    val tables: StateFlow<AnimalPageTables?> = flow { emit(AnimalPageTables.load(guideData)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "animals/page"
    }
}

/** The type page's [AnimalPageHolder], in its own entry ([LocalViewModelStoreOwner]), remembered once per screen. */
@Composable
internal fun rememberAnimalPageHolder(deps: FarmDependencies): AnimalPageHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "An animal page needs a ViewModelStoreOwner" }
    return remember(deps, local) {
        val factory = viewModelFactory { initializer { AnimalPageHolder(deps.guideData) } }
        ViewModelProvider.create(local, factory)[AnimalPageHolder.KEY, AnimalPageHolder::class]
    }
}

/**
 * True under [AnimalsRootInPlace]: [rememberAnimalsSource] then keeps the source in the screen's own entry, whatever
 * group is open beneath. A composition local, not a parameter of [AnimalChoresScreen], so ASV-468 adds the switch in
 * this file alone (Buildings' `shareGroup = false` is the same switch as a parameter).
 */
internal val LocalAnimalsOwnSource = staticCompositionLocalOf { false }

/**
 * The Animals root drawn in place of a page that is not there (ASV-468): an `animal/{typeId}` the tables do not hold
 * (iOS `openSearchResult`: "an id the table no longer holds falls back to Animals",
 * `AppShellCoordinator.swift:2174-2179`) or an `animals/entry/{uuid}` the current farm does not hold. It stays on the
 * page's route, and its rows push on [tab] (LANES rule 5). Its source is its own, in this entry (A18), never the group's
 * beneath: the group's chores model carries the covered root's search and its way to My animals.
 */
@Composable
internal fun AnimalsRootInPlace(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalAnimalsOwnSource provides true) { AnimalChoresScreen(deps, tab, modifier) }
}

/**
 * The Animals group's one [AnimalsSourceHolder] (A14, as `rememberMachinesSource`): it lives in the back-stack entry of
 * the nested graph [AnimalsRoutes.group] on [tab], so the chores and My animals pushed over them share it, Back reuses
 * it (each list's model keeps its options), and popping the group clears it. An entry's page and the form pushed over
 * My animals read the same holder (its book, its [AnimalsSourceHolder.pageTables]). A screen with no group entry on that
 * tab's stack (a test hosting a screen alone), and the root drawn in place of a missing page ([AnimalsRootInPlace],
 * [LocalAnimalsOwnSource]), keeps it in its own entry (A18). The **holder itself** is remembered,
 * once per screen: the entry is looked up on first composition only, so a screen recomposing while it fades out after
 * its group was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberAnimalsSource(deps: FarmDependencies, tab: ShellTab): AnimalsSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "An Animals screen needs a ViewModelStoreOwner" }
    val own = LocalAnimalsOwnSource.current
    return remember(deps, tab, local, own) {
        val owner: ViewModelStoreOwner = (if (own) null else deps.backStackEntry(AnimalsRoutes.group(tab))) ?: local
        val factory = viewModelFactory {
            initializer { AnimalsSourceHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions) }
        }
        ViewModelProvider.create(owner, factory)[AnimalsSourceHolder.KEY, AnimalsSourceHolder::class]
    }
}
