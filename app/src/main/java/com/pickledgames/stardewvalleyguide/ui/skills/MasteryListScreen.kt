package com.pickledgames.stardewvalleyguide.ui.skills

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
import com.pickledgames.stardewvalleyguide.skills.MasteryListModel
import com.pickledgames.stardewvalleyguide.skills.SkillsSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Mastery checklist, `skills/mastery` on the Checklists tab (ASV-308): iOS `MasteryListView` and
 * `SkillsFeatureFactory.makeMastery` (`Packages/SkillsFeature/Sources/SkillsFeature/MasteryListView.swift:1-22`,
 * `SkillsFeature.swift:79-82`, `156-186` at `034ccf35`) over ASV-306's [MasteryListModel]. The bar "Mastery" with the
 * farm line, then the tracker ([StardewTrackerList]) with no header: the plank "Claimed, N of 5", the search "Search
 * mastery perks", one row per perk with its effect (and "Gives the Iridium Scythe." where it gives a tool) under its
 * name. A row has a box only once the Mastery Cave is open (every skill at the required level) or once it is claimed;
 * no row opens anything. The saved choices (sort, show-completed, "Relevant now", on by default) live under
 * [MasteryListModel.LIST_ID].
 *
 * A tick is a check-off that stays on the list ([launchEdit], so a quick Back press cannot cancel it). The source is
 * the Skills group's ([rememberSkillsSource]), so a claim shows on the root's Mastery row after Back; the model is this
 * screen's, built in its own scope, so each visit reads the saved choices again as iOS `viewWillAppear` does. The search
 * text is held in the screen's saved state, so it lasts while the list is on the back stack.
 */
@Composable
fun MasteryListScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val source = rememberSkillsSource(deps, ShellTab.Checklists)
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(MasteryListModel.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (source != null) MasteryList(source, deps, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun MasteryList(source: SkillsSource, deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(source, deps) {
        MasteryListModel(source, deps.listDisplayOptions, scope).also { it.search.value = search }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = MasteryListModel.LIST_ID,
        rows = state.rows,
        menu = model.menu,
        placeholder = MasteryListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        progressTitle = MasteryListModel.PROGRESS_TITLE,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        modifier = modifier,
    )
}
