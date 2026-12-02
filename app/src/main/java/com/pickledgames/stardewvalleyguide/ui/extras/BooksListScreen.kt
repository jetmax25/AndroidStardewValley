package com.pickledgames.stardewvalleyguide.ui.extras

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
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pickledgames.stardewvalleyguide.extras.BookKind
import com.pickledgames.stardewvalleyguide.extras.BooksListModel
import com.pickledgames.stardewvalleyguide.extras.BooksSource
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import kotlinx.coroutines.flow.filter

/**
 * The Books hub row's screen (ASV-259): iOS `BooksListView` and `ExtrasFeatureFactory.makeBooks`
 * (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:85-110`, `ExtrasFeature.swift:72-92` at `034ccf35`)
 * over ASV-257's [BooksListModel]. The bar "Books" with the farm line, then the tracker ([StardewTrackerList]): the
 * plank "Books, 0 of 26" counting the kind shown, the Kind pill row (All, Power, Skill), the sections "Power books" and
 * "Skill books". A row's box is the read flag (a check-off); the row opens the book's item on the Checklists tab, whose
 * "Books details" opens the book's page (`book/{id}`, [BookDetailScreen]).
 *
 * The source is the group's ([rememberBooksSource]); the model is this visit's, so each appearance reads the saved
 * choices again, as iOS `viewWillAppear` reloads its menu. The search text and the Kind (session state, never saved
 * with the list's options) are held in the screen's saved state, so they last while the screen is on the back stack.
 * Writes run as edits a quick Back press cannot cancel ([launchEdit]).
 */
@Composable
fun BooksListScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val source = rememberBooksSource(deps)
    val farmName by rememberExtrasFarmName(deps)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ExtrasScreenStrings.BOOKS, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (source != null) BooksList(source, deps, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun BooksList(source: BooksSource, deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    var savedKind by rememberSaveable { mutableStateOf<String?>(null) }
    val model = remember(source, deps) {
        BooksListModel(source, deps.listDisplayOptions, scope).also { model ->
            model.search.value = search
            model.setKind(savedKind?.let(BookKind::fromRaw))
            model.openItem = deps.openItem
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    LaunchedEffect(model) { model.state.filter { it.isLoaded }.collect { savedKind = it.kind?.raw } }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = BooksListModel.LIST_ID,
        // The kind shown, not every book: the plank counts it, and a Kind change redraws the pill row.
        rows = state.kindRows,
        menu = model.menu,
        placeholder = BooksListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        progressTitle = BooksListModel.PROGRESS_TITLE,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        pills = BooksListModel.PILL_KEYS,
        onOpen = model::open,
        modifier = modifier,
    )
}

/**
 * The bar's farm line: blank until the store's first emission, as every list's (iOS `setStardewBarTitle`), then the
 * current farm's display name ("" with no farm, which draws the line empty).
 */
@Composable
internal fun rememberExtrasFarmName(deps: ChecklistsDependencies): State<String?> =
    produceState<String?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = farmDisplayName(it?.name.orEmpty()) }
    }
