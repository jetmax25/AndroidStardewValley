package com.pickledgames.stardewvalleyguide.ui.extras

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
import com.pickledgames.stardewvalleyguide.extras.RaccoonListModel
import com.pickledgames.stardewvalleyguide.extras.RaccoonSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/** The raccoon list's pinned cards' test tags (iOS accessibility identifiers). */
object RaccoonListTags {
    const val STUMP_NOTE: String = "extras.raccoon.stumpNote"
    const val REPEAT: String = "extras.raccoon.repeat"
}

/**
 * The Raccoon Requests hub row's screen (ASV-260): iOS `RaccoonListView`, `RaccoonStumpHeader` and
 * `ExtrasFeatureFactory.makeRaccoon` (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:147-184`,
 * `ExtrasFeature.swift:101-110` at `034ccf35`) over ASV-257's [RaccoonListModel]. The bar "Raccoon Requests" with the
 * farm line, then the tracker ([StardewTrackerList]): the plank "Raccoon Requests, 0 of 5", the pinned cards (the Giant
 * Stump note while that quest is not done; the repeat line always), then requests 1-5. A row's box is the request's
 * done flag (a check-off, only on the rows the model gives a box); the row opens the request's page
 * (`raccoon/{id}`, [RaccoonRequestScreen]).
 *
 * The source is the group's ([rememberRaccoonSource]) and follows the current farm itself; the model is this visit's,
 * so each appearance reads the saved choices again (iOS `viewWillAppear`). The search text lives in the screen's saved
 * state. Writes run as edits a quick Back press cannot cancel ([launchEdit]).
 */
@Composable
fun RaccoonListScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val source = rememberRaccoonSource(deps)
    // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
    val farmName = rememberShellFarmName()
    val coop = rememberCoopChrome(CoopScreen.RACCOON)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                ExtrasScreenStrings.RACCOON,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = coop,
            )
            if (source != null) RaccoonList(source, deps, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun RaccoonList(source: RaccoonSource, deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(source, deps) {
        RaccoonListModel(source, deps.listDisplayOptions, scope).also { model ->
            model.search.value = search
            model.openDetail = { id -> deps.push(ExtrasRoutes.raccoonRequest(id)) }
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = RaccoonListModel.LIST_ID,
        rows = state.rows,
        menu = model.menu,
        placeholder = RaccoonListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        progressTitle = RaccoonListModel.PROGRESS_TITLE,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        onOpen = model::open,
        header = { RaccoonStumpHeader(state.showsStumpNote, state.repeatLine) },
        modifier = modifier,
    )
}

/** The pinned cards (iOS `RaccoonStumpHeader`): the Giant Stump note while that quest is not done, then the repeat. */
@Composable
private fun RaccoonStumpHeader(shows: Boolean, repeatLine: String?) {
    if (!shows && repeatLine == null) return
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier.fillMaxWidth().padding(horizontal = StardewSpace.s),
    ) {
        if (shows) {
            StardewFactCard(listOf(RaccoonListModel.STUMP_NOTE), Modifier.testTag(RaccoonListTags.STUMP_NOTE))
        }
        if (repeatLine != null) {
            StardewFactCard(listOf(repeatLine), Modifier.testTag(RaccoonListTags.REPEAT))
        }
    }
}
