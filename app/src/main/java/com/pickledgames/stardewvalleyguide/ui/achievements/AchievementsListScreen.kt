package com.pickledgames.stardewvalleyguide.ui.achievements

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
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.achievements.AchievementsListModel
import com.pickledgames.stardewvalleyguide.achievements.AchievementsSource
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Achievements hub row's screen (ASV-311): iOS `AchievementsListView` and `AchievementsFeatureFactory.make`
 * (`Packages/AchievementsFeature/Sources/AchievementsFeature/AchievementsViews.swift:33-39`,
 * `AchievementsFeature.swift:57-66, 105-130` at `034ccf35`) over ASV-310's [AchievementsListModel]. The bar
 * "Achievements" with the farm line, then the tracker ([StardewTrackerList]): the plank "Achievements, N of 39", the
 * search "Search achievements", one row per achievement in the in-game order with its count ("24 / 30") and
 * "Computed" once the count reached the threshold. A row's box is the hand flag (a check-off) and the list stays; the
 * row opens the achievement's page on the same [tab] (`achievement/{id}`, [AchievementDetailScreen]).
 *
 * Also drawn by `achievement/{id}` on any tab for an id the table does not hold (search's fallback), so it pushes only
 * every-tab routes. The source is the group's ([rememberAchievementsSource]); the model is this visit's, so each
 * appearance reads the saved choices again, as iOS `viewWillAppear` reloads its menu. The source's reads are live, so a
 * fish ticked in Fishing or a farm switch shows on return. The search text is held in the screen's saved state. Writes
 * run as edits a quick Back press cannot cancel ([launchEdit]) on the screen's own scope; the model collects on a scope
 * of its own source ([rememberKeyedScope]: a co-op player switch stops the old player's model, ASV-537). A table that
 * fails to load draws the failure row under the bar ([AchievementsScreenStrings.LOAD_FAILED]).
 */
@Composable
fun AchievementsListScreen(deps: ChecklistsDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    // One holder read (A14): the source and the failed flag both come from it.
    val holder = rememberAchievementsHolder(deps)
    val source = holder.source.collectAsState().value
    val loadFailed = holder.loadFailed.collectAsState().value
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                AchievementsScreenStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = rememberCoopChrome(CoopScreen.ACHIEVEMENTS),
            )
            if (loadFailed) {
                StardewCenteredRow(
                    AchievementsScreenStrings.LOAD_FAILED,
                    Modifier
                        .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m)
                        .testTag(AchievementsListTags.LOAD_FAILED),
                )
            }
            if (source != null) AchievementsList(source, deps, tab, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun AchievementsList(
    source: AchievementsSource,
    deps: ChecklistsDependencies,
    tab: ShellTab,
    modifier: Modifier = Modifier,
) {
    // Writes run on the screen's scope (A13: a player switch never cancels one); the model collects on its own.
    val scope = rememberCoroutineScope()
    val modelScope = rememberKeyedScope(source, deps, tab)
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(source, deps, tab) {
        AchievementsListModel(source, deps.listDisplayOptions, modelScope).also { model ->
            model.search.value = search
            model.openAchievement = { id -> AchievementsRoutes.page(tab, id, source)?.let(deps.push) }
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = AchievementsListModel.LIST_ID,
        rows = state.rows,
        menu = model.menu,
        placeholder = AchievementsListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        progressTitle = AchievementsListModel.PROGRESS_TITLE,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        onOpen = model::open,
        modifier = modifier,
    )
}
