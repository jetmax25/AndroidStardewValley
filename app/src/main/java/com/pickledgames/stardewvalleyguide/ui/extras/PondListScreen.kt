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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.extras.FishPondSource
import com.pickledgames.stardewvalleyguide.extras.FishPondsRootModel
import com.pickledgames.stardewvalleyguide.extras.PondDestination
import com.pickledgames.stardewvalleyguide.extras.PondListModel
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/** The pond lists' test tags (iOS accessibility identifiers). */
object PondListTags {
    /** The pinned card on an empty "My ponds". */
    const val EMPTY_NOTE: String = "extras.ponds.empty"
}

/**
 * One of the Fish Ponds root's lists, `fishPonds/list/{kind}` (ASV-261): iOS `PondListView`, `PondsEmptyHeader` and
 * `ExtrasFeatureFactory.make(_:)` (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:252-296`,
 * `ExtrasFeature.swift:138-150` at `034ccf35`) over ASV-258's [PondListModel]. [kind] is
 * [FishPondsRoutes.MY_PONDS_KIND] or [FishPondsRoutes.FISH_KIND]; any other shows the bar "Fish Ponds" alone.
 *
 * The bar is the list's title ("My ponds", "Fish") with the farm line, then the tracker ([StardewTrackerList]) with no
 * progress plank and no boxes (a reference list): "Fish" lists every fish with its quests, "My ponds" the farm's ponds
 * with their capacity and open quest, pinning the "No ponds yet" card while there is none. A row opens the fish's pond
 * page (`fishPonds/pond/{id}`, [FishPondScreen]) on [tab].
 *
 * The source is the group's ([rememberFishPondSource]); the model is this visit's, so each appearance reads the saved
 * choices again (iOS `viewWillAppear`). The search text lives in the screen's saved state.
 */
@Composable
fun PondListScreen(deps: ChecklistsDependencies, tab: ShellTab, kind: String, modifier: Modifier = Modifier) {
    val source = rememberFishPondSource(deps, tab)
    // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
    val farmName = rememberShellFarmName()
    val destination = FishPondsRoutes.destination(kind)
    val title = when (destination) {
        PondDestination.MY_PONDS -> FishPondsRootModel.MY_PONDS_TITLE
        PondDestination.FISH -> FishPondsRootModel.FISH_TITLE
        null -> FishPondsStrings.TITLE
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (source != null && destination != null) {
                PondList(destination, source, deps, tab, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PondList(
    destination: PondDestination,
    source: FishPondSource,
    deps: ChecklistsDependencies,
    tab: ShellTab,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(destination, source, deps, tab) {
        PondListModel(destination, source, deps.listDisplayOptions, scope).also { model ->
            model.search.value = search
            model.openDetail = { id -> deps.push(FishPondsRoutes.pond(tab, id)) }
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = model.listId,
        rows = if (destination == PondDestination.FISH) state.fishRows else state.pondRows,
        menu = model.menu,
        placeholder = model.placeholder,
        search = search,
        onSearchChange = { search = it },
        progressTitle = null,
        onToggle = null,
        onOpen = model::open,
        header = { PondsEmptyHeader(state.showsNoPondsNote) },
        modifier = modifier,
    )
}

/** The pinned card on an empty "My ponds" (iOS `PondsEmptyHeader`). */
@Composable
private fun PondsEmptyHeader(shows: Boolean) {
    if (!shows) return
    StardewFactCard(
        listOf(PondListModel.NO_PONDS_NOTE),
        Modifier.fillMaxWidth().padding(horizontal = StardewSpace.s).testTag(PondListTags.EMPTY_NOTE),
    )
}
