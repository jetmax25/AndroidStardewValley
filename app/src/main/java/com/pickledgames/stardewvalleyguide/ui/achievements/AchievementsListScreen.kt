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
import com.pickledgames.stardewvalleyguide.achievements.AchievementsListModel
import com.pickledgames.stardewvalleyguide.achievements.AchievementsSource
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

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
 * run as edits a quick Back press cannot cancel ([launchEdit]).
 */
@Composable
fun AchievementsListScreen(deps: ChecklistsDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val source = rememberAchievementsSource(deps)
    val farmName by rememberAchievementsFarmName(deps)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(AchievementsScreenStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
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
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(source, deps, tab) {
        AchievementsListModel(source, deps.listDisplayOptions, scope).also { model ->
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

/**
 * The bar's farm line: blank until the store's first emission, as every list's (iOS `setStardewBarTitle`), then the
 * current farm's display name ("" with no farm, which draws the line empty).
 */
@Composable
internal fun rememberAchievementsFarmName(deps: ChecklistsDependencies): State<String?> =
    produceState<String?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = farmDisplayName(it?.name.orEmpty()) }
    }
