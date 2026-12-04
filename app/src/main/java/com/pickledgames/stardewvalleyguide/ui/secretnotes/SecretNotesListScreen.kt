package com.pickledgames.stardewvalleyguide.ui.secretnotes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesListModel
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/** The notes checklist's test tags (iOS accessibility identifiers). */
object SecretNotesListMetric {
    /** The Lost Books plank: `secretNotes.lostBooks`. */
    const val LOST_BOOKS_TAG: String = "secretNotes.lostBooks"

    /** The "Museum" row: `secretNotes.museum`. */
    const val MUSEUM_TAG: String = "secretNotes.museum"
}

/**
 * The Secret Notes hub row's screen (ASV-255): iOS `SecretNotesListView`, `SecretNotesLostBooksHeader` and
 * `SecretNotesListHostingController` (`Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesViews.swift:34-71`,
 * `SecretNotesFeature.swift:118-150` at `034ccf35`) over ASV-254's [SecretNotesListModel]. The bar "Secret Notes" with
 * the farm line, then the notes tracker ([StardewTrackerList], plank "Found, 3 of 27") with, pinned over its rows, the
 * Museum's Lost Books plank ("Lost Books, 4 of 21") and the "Museum" row that pushes the Museum list (where Lost Books
 * are ticked). A row opens its page `secretNote/{id}` on [tab]; its box is the note's found flag. The filter sheet
 * carries the "Solutions" section (the model's menu).
 *
 * The source is the screen group's ([rememberSecretNotesSource]); the model is this visit's, so each appearance reads
 * the saved choices again, as iOS `viewWillAppear` reloads its menu. The search text is held in the screen's saved
 * state. Writes run as edits a quick Back press cannot cancel ([launchEdit]).
 */
@Composable
fun SecretNotesListScreen(deps: ChecklistsDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val source = rememberSecretNotesSource(deps)
    // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412); the switcher on a co-op farm.
    val farmName = rememberShellFarmName()
    val coop = rememberCoopChrome(CoopScreen.SECRET_NOTES)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                SecretNotesStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = coop,
            )
            if (source != null) SecretNotesList(source, deps, tab)
        }
    }
}

@Composable
private fun SecretNotesList(source: SecretNotesSource, deps: ChecklistsDependencies, tab: ShellTab) {
    val scope = rememberCoroutineScope()
    val model = remember(source, deps) { SecretNotesListModel(source, deps.listDisplayOptions, scope) }
    var search by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = SecretNotesListModel.LIST_ID,
        rows = state.rows,
        menu = model.menu,
        placeholder = SecretNotesListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        progressTitle = SecretNotesListModel.PROGRESS_TITLE,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        onOpen = { id -> deps.push(SecretNotesRoutes.note(tab, id)) },
        header = {
            SecretNotesLostBooksHeader(
                plank = state.lostBooksPlank,
                openMuseum = { deps.push(SecretNotesRoutes.museum(tab)) },
            )
        },
    )
}

/**
 * Pinned over the notes (iOS `SecretNotesLostBooksHeader`): the Museum's Lost Books count as a progress plank, then the
 * opening "Museum" row that takes the player there to tick them.
 */
@Composable
private fun SecretNotesLostBooksHeader(plank: StardewPlankForm.Progress, openMuseum: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier.fillMaxWidth().padding(StardewSpace.s),
    ) {
        StardewPlank(plank, Modifier.testTag(SecretNotesListMetric.LOST_BOOKS_TAG))
        StardewRow(
            title = SecretNotesListModel.MUSEUM_ROW_TITLE,
            subtitle = SecretNotesListModel.MUSEUM_ROW_SUBTITLE,
            accessory = StardewRowAccessory.Opens,
            onOpen = openMuseum,
            modifier = Modifier.testTag(SecretNotesListMetric.MUSEUM_TAG),
        )
    }
}
