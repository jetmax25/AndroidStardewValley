package com.pickledgames.stardewvalleyguide.ui.secretnotes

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
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Secret Notes' routes (ASV-240; iOS `makeSecretNotesScreen`, `secretNotesDeps` `AppShellCoordinator.swift:854-875`,
 * `openSearchResult`'s secret note case). ASV-255 puts its screens on them: the hub row shows the notes list
 * ([SecretNotesListScreen]), `secretNote/{id}` a note's page ([SecretNoteDetailScreen]), or the list for an unknown id.
 */

/** Secret Notes' routes. Each argument is URL-encoded with [Uri.encode]; Navigation decodes it. */
object SecretNotesRoutes {
    const val ID: String = "id"

    /** The Secret Notes hub row's screen, on the Checklists tab. */
    val hub: String get() = ChecklistsHubRoute.SecretNotes.route

    /** The page of the note [id] (`note-1`), on [tab]. */
    fun note(tab: ShellTab, id: String): String = "${tab.route}/secretNote/${Uri.encode(id)}"

    /** The lost books row's Museum screen (iOS `openMuseum`, `AppShellCoordinator.swift:867-870`), on the Checklists tab. */
    val museum: String get() = MuseumRoutes.hub

    /**
     * The lost books row's Museum screen on [tab] (ASV-330, iOS `AppShellCoordinator.swift:867-870`): the notes list
     * shows on any tab as an unknown note id's fallback and pushes the Museum list on its own tab.
     */
    fun museum(tab: ShellTab): String = MuseumRoutes.list(tab)

    /** The nested graph holding the hub row's screen ([secretNotesTabDestinations]). */
    internal val group: String get() = "${ChecklistsHubRoute.SecretNotes.route}/group"

    internal fun notePattern(tab: ShellTab): String = "${tab.route}/secretNote/{$ID}"
}

/** The words this feature's screens say. English only until the languages ticket (S9, decision D9). */
object SecretNotesStrings {
    /** The hub row's screen and its bar title (iOS `SecretNotesFeatureFactory.title`). */
    val TITLE: String get() = tr("Secret Notes")
}

/**
 * Secret Notes' routes on the Checklists tab only: its hub row, the notes list ([SecretNotesListScreen]), in the nested
 * graph [SecretNotesRoutes.group]. That graph's back-stack entry holds the group's one [SecretNotesSource]
 * ([rememberSecretNotesSource]), which a note's page opened from the list shares; it leaves the back stack, and the
 * source's scope is cancelled, when the list is popped.
 */
fun NavGraphBuilder.secretNotesTabDestinations(deps: ChecklistsDependenciesProvider) {
    navigation(route = SecretNotesRoutes.group, startDestination = SecretNotesRoutes.hub) {
        composable(SecretNotesRoutes.hub) { SecretNotesListScreen(deps(ShellTab.Checklists), ShellTab.Checklists) }
    }
}

/**
 * Secret Notes' routes on every tab: `secretNote/{id}`, the note's page ([SecretNoteDetailScreen]); an id the table
 * lacks shows the notes list on [tab]. Registered once per graph (decision A11: the last registration wins).
 */
fun NavGraphBuilder.secretNotesDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    composable(
        SecretNotesRoutes.notePattern(tab),
        arguments = listOf(navArgument(SecretNotesRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        SecretNoteDetailScreen(deps(tab), tab, entry.arguments?.getString(SecretNotesRoutes.ID).orEmpty())
    }
}

/**
 * Where the notes screens keep their one [SecretNotesSource]: a [ViewModel] whose [viewModelScope] is the source's
 * scope, so the source's shared progress stops when the holder is cleared.
 */
internal class SecretNotesSourceHolder(guideData: GuideData, store: FarmStore, player: ChecklistPlayer) : ViewModel() {
    /**
     * Null until the tables, the item graph and the villagers are read. Re-keys itself on the viewed player and writes
     * for the player viewed at write time ([ChecklistPlayer], ASV-412).
     */
    val source: StateFlow<SecretNotesSource?> =
        flow { emit(SecretNotesSource.load(guideData, store, viewModelScope, player)) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/**
 * The notes screens' one shared [SecretNotesSource] (null while it loads). It lives in the back-stack entry of the
 * nested graph [SecretNotesRoutes.group] while that is on the back stack (the list, and a note's page opened from it),
 * so the list and its pages read and write through the same source, and popping the list clears the holder and
 * cancels the source's scope. Elsewhere (a page opened from search or Today on another tab, a screen hosted alone in a
 * test) it lives in the calling screen's own entry.
 *
 * The holder itself is looked up once per screen and remembered (not the entry): while a screen animates out after the
 * group was popped, a recomposition must not read the popped entry's view-model store again.
 */
@Composable
internal fun rememberSecretNotesSource(deps: ChecklistsDependencies): SecretNotesSource? {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A secret notes screen needs a ViewModelStoreOwner" }
    val player = rememberChecklistPlayer()
    val holder = remember(deps, local, player) {
        val owner = deps.backStackEntry(SecretNotesRoutes.group) ?: local
        val factory = viewModelFactory { initializer { SecretNotesSourceHolder(deps.guideData, deps.farmStore, player) } }
        ViewModelProvider.create(owner, factory)[SOURCE_KEY, SecretNotesSourceHolder::class]
    }
    return holder.source.collectAsState().value
}

/** The source holder's key in its view-model store. */
internal const val SOURCE_KEY = "secretNotes/source"
