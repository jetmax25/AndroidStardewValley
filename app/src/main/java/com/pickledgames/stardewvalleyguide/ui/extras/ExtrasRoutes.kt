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
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.extras.BooksSource
import com.pickledgames.stardewvalleyguide.extras.RaccoonSource
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Books' and Raccoon Requests' routes (ASV-240; iOS `makeBooksScreen`, `makeRaccoonScreen`, `extrasDeps`
 * `AppShellCoordinator.swift:962-979`, `domainDetail`'s Books case `2406-2411`). The Books and Raccoon Requests
 * screen tickets edit only this file to put their screens on these routes: the Books row shows the books checklist
 * and `book/{id}` the book's page (ASV-259); the Raccoon Requests row shows the requests checklist and `raccoon/{id}`
 * a request's page (ASV-260). Fish Ponds, the third Extras feature, has its own file ([FishPondsRoutes]).
 */

/** Books' and Raccoon Requests' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object ExtrasRoutes {
    const val ID: String = "id"

    /** The Books hub row's screen, on the Checklists tab. */
    val books: String get() = ChecklistsHubRoute.Books.route

    /** The Raccoon Requests hub row's screen, on the Checklists tab. */
    val raccoon: String get() = ChecklistsHubRoute.Raccoon.route

    /** The page of the book [id] (a `Books.json` id: `price-catalogue`), on [tab]. */
    fun book(tab: ShellTab, id: String): String = "${tab.route}/book/${Uri.encode(id)}"

    /** The page of the raccoon request [id] (a `RaccoonRequests.json` id), on the Checklists tab. */
    fun raccoonRequest(id: String): String = "${ChecklistsHubRoute.Raccoon.route}/${Uri.encode(id)}"

    /**
     * The `Books.json` id of the book whose `itemId` is [itemId] (iOS `ExtrasFeatureFactory.bookID(forItem:books:)`),
     * or null for an id that is not a book's form. Every book's item id is `(UNSOURCED)` plus its name in
     * UpperCamelCase, and its row id that name in kebab-case (`(UNSOURCED)PriceCatalogue` → `price-catalogue`,
     * `(UNSOURCED)WayOfTheWindPt1` → `way-of-the-wind-pt-1`); `PartBChecklistsRoutesTest` pins this against every
     * shipped `Books.json` row. Derived rather than looked up because the item screen's domain button builds its
     * route synchronously, with no tables, and only an item the tables already put in the Books domain shows it.
     */
    fun bookId(itemId: String): String? {
        val name = itemId.removePrefix(BOOK_ITEM_PREFIX)
        if (name == itemId || name.isEmpty() || !name.first().isUpperCase() || !name.all { it.isLetterOrDigit() }) {
            return null
        }
        return buildString {
            name.forEachIndexed { index, char ->
                val previous = name.getOrNull(index - 1)
                val boundary = previous != null && (char.isUpperCase() || char.isDigit() != previous.isDigit())
                if (boundary) append('-')
                append(char.lowercaseChar())
            }
        }
    }

    /** The nested graph holding the Books row's screen ([extrasTabDestinations]); its entry holds the books source. */
    internal val booksGroup: String get() = "${ChecklistsHubRoute.Books.route}/group"

    /**
     * The nested graph holding the Raccoon Requests list and a request's page ([extrasTabDestinations]); its entry
     * holds the raccoon source. Not `raccoon/group`, which the pattern `raccoon/{id}` would also match.
     */
    internal val raccoonGroup: String get() = "${ChecklistsHubRoute.Raccoon.route}Group"

    internal fun bookPattern(tab: ShellTab): String = "${tab.route}/book/{$ID}"
    internal val raccoonRequestPattern: String get() = "${ChecklistsHubRoute.Raccoon.route}/{$ID}"

    private const val BOOK_ITEM_PREFIX = "(UNSOURCED)"
}

/**
 * The Books and Raccoon Requests screens' bar titles, equal to their hub rows' titles (iOS
 * `ExtrasFeatureFactory.booksTitle`, `raccoonTitle`). Named apart from the models' `extras.ExtrasStrings` (ASV-256), so
 * the two never clash in an import. English only until the languages ticket (S9, decision D9).
 */
object ExtrasScreenStrings {
    val BOOKS: String get() = tr("Books")
    val RACCOON: String get() = tr("Raccoon Requests")
}

/**
 * Books' and Raccoon Requests' routes on the Checklists tab only: their hub rows and a raccoon request's page. The Books
 * row's screen ([BooksListScreen]) sits in the nested graph [ExtrasRoutes.booksGroup], whose back-stack entry holds the
 * group's one [BooksSource] ([rememberBooksSource]); a book's page opened above it (row, item, "Books details") reads
 * the same source. The Raccoon Requests list ([RaccoonListScreen]) and a request's page ([RaccoonRequestScreen], only
 * on this tab) sit in the nested graph [ExtrasRoutes.raccoonGroup], whose entry holds their one [RaccoonSource]
 * ([rememberRaccoonSource]).
 */
fun NavGraphBuilder.extrasTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = ExtrasRoutes.booksGroup, startDestination = ExtrasRoutes.books) {
        composable(ExtrasRoutes.books) { BooksListScreen(deps(ShellTab.Checklists)) }
    }
    navigation(route = ExtrasRoutes.raccoonGroup, startDestination = ExtrasRoutes.raccoon) {
        composable(ExtrasRoutes.raccoon) { RaccoonListScreen(deps(ShellTab.Checklists)) }
        composable(
            ExtrasRoutes.raccoonRequestPattern,
            arguments = listOf(navArgument(ExtrasRoutes.ID) { type = NavType.StringType }),
        ) { entry ->
            RaccoonRequestScreen(deps(ShellTab.Checklists), entry.arguments?.getString(ExtrasRoutes.ID).orEmpty())
        }
    }
}

/** Books' routes on every tab: `book/{id}`, the book's page ([BookDetailScreen]). */
fun NavGraphBuilder.extrasDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        ExtrasRoutes.bookPattern(tab),
        arguments = listOf(navArgument(ExtrasRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        BookDetailScreen(deps(tab), entry.arguments?.getString(ExtrasRoutes.ID).orEmpty())
    }
}

/**
 * Where a books screen group keeps its one [BooksSource]: a [ViewModel] whose [viewModelScope] is the source's scope,
 * so the source's shared progress stops when the holder is cleared.
 */
internal class BooksSourceHolder(guideData: GuideData, store: FarmStore, player: ChecklistPlayer) : ViewModel() {
    /**
     * Null until the tables and the item graph are read. Re-keys itself on the viewed player and writes for the player
     * viewed at write time ([ChecklistPlayer], ASV-412).
     */
    val source: StateFlow<BooksSource?> =
        flow { emit(BooksSource.load(guideData, store, viewModelScope, player)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "extras/books/source"
    }
}

/**
 * The books screen group's one shared [BooksSource] (null while it loads), as Quests' `rememberQuestsSource`. The
 * holder lives in the back-stack entry of the nested graph [ExtrasRoutes.booksGroup], so the list and a book's page
 * opened above it on the Checklists tab read and write through the same source (one progress instance; no lock: a
 * toggle is one transaction, ASV-535), Back reuses it, and popping the list clears the holder and cancels the source's
 * scope. Outside that graph (a book's page opened on another tab, or a screen hosted alone in a test) it lives in the
 * calling screen's own entry. The source follows the current farm itself (a farm switch re-reads its flags and season).
 *
 * The **holder itself** is remembered, once per screen, not the owner it came from (as ASV-253's
 * `rememberQuestsSource`): Navigation throws when a destroyed back-stack entry's ViewModels are read, and a screen
 * still recomposes while it fades out after its group's entry was popped (a tab reselect or switch during the fade).
 * So the entry is looked up and the holder fetched only on first composition; later recompositions read the
 * remembered holder and never touch the entry again.
 */
@Composable
internal fun rememberBooksSource(deps: ChecklistsDependencies): BooksSource? {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A books screen needs a ViewModelStoreOwner" }
    val player = rememberChecklistPlayer()
    val holder = remember(deps, local, player) {
        val owner = deps.backStackEntry(ExtrasRoutes.booksGroup) ?: local
        val factory = viewModelFactory { initializer { BooksSourceHolder(deps.guideData, deps.farmStore, player) } }
        ViewModelProvider.create(owner, factory)[
            BooksSourceHolder.KEY,
            BooksSourceHolder::class,
        ]
    }
    return holder.source.collectAsState().value
}

/**
 * Where the raccoon screen group keeps its one [RaccoonSource]: a [ViewModel] whose [viewModelScope] is the source's
 * scope, so the source's shared progress stops when the holder is cleared.
 */
internal class RaccoonSourceHolder(guideData: GuideData, store: FarmStore, player: ChecklistPlayer) : ViewModel() {
    /** Null until the table and the item graph are read. The stump gate reads every player through [player] (ASV-412). */
    val source: StateFlow<RaccoonSource?> =
        flow { emit(RaccoonSource.load(guideData, store, viewModelScope, player)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "extras/raccoon/source"
    }
}

/**
 * The raccoon screen group's one shared [RaccoonSource] (null while it loads), as [rememberBooksSource]. The holder
 * lives in the back-stack entry of the nested graph [ExtrasRoutes.raccoonGroup], so the list and a request's page read
 * and write through the same source (one progress instance; its writes take the farm's process-wide lock,
 * `RaccoonSource.lockFor`, shared with any other source of the farm, ASV-535), Back reuses it, and popping the group
 * clears the holder and cancels the source's scope. A screen hosted alone (a test) keeps it in its own entry. The
 * source follows the current farm itself: a farm switch re-reads its flags.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberRaccoonSource(deps: ChecklistsDependencies): RaccoonSource? {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A raccoon screen needs a ViewModelStoreOwner" }
    val player = rememberChecklistPlayer()
    val holder = remember(deps, local, player) {
        val owner = deps.backStackEntry(ExtrasRoutes.raccoonGroup) ?: local
        val factory = viewModelFactory { initializer { RaccoonSourceHolder(deps.guideData, deps.farmStore, player) } }
        ViewModelProvider.create(owner, factory)[RaccoonSourceHolder.KEY, RaccoonSourceHolder::class]
    }
    return holder.source.collectAsState().value
}
