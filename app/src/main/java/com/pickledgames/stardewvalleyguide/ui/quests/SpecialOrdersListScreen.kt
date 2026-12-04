package com.pickledgames.stardewvalleyguide.ui.quests

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import com.pickledgames.stardewvalleyguide.quests.QuestsSource
import com.pickledgames.stardewvalleyguide.quests.QuestsStrings
import com.pickledgames.stardewvalleyguide.quests.SpecialOrderBoard
import com.pickledgames.stardewvalleyguide.quests.SpecialOrdersListModel
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * A special orders board's list (ASV-252), `quests/orders/{town|qi}`: iOS `SpecialOrdersListView`,
 * `SpecialOrdersHeader` and `SpecialOrdersListHostingController` (`QuestsViews.swift:154-185`,
 * `QuestsFeature.swift:149-175` at `034ccf35`) over ASV-250's [SpecialOrdersListModel]. The bar "Town special orders"
 * with the farm line, then [board]'s tracker (plank "Town special orders, 3 of 18") with that board's orders under way
 * pinned over its rows ([ActiveOrdersSection]). A row opens its page `quest/{id}` on [tab]; its box is a check-off.
 *
 * Shares the group's source with the story list ([rememberQuestsSource]), so a card completed here is gone there too.
 */
@Composable
fun SpecialOrdersListScreen(
    deps: ChecklistsDependencies,
    tab: ShellTab,
    board: SpecialOrderBoard,
    modifier: Modifier = Modifier,
) {
    val source = rememberQuestsSource(deps)
    // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                QuestsStrings.boardList(board),
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            if (source != null) SpecialOrdersList(source, deps, tab, board)
        }
    }
}

@Composable
private fun SpecialOrdersList(
    source: QuestsSource,
    deps: ChecklistsDependencies,
    tab: ShellTab,
    board: SpecialOrderBoard,
) {
    val scope = rememberCoroutineScope()
    val model = remember(source, deps, board) {
        SpecialOrdersListModel(board, source, deps.listDisplayOptions, scope)
    }
    var search by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    val sprite = rememberQuestItemSprite(source)
    StardewTrackerList(
        listId = SpecialOrdersListModel.listId(board),
        rows = state.rows,
        menu = model.menu,
        placeholder = model.placeholder,
        search = search,
        onSearchChange = { search = it },
        progressTitle = model.screenName,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        onOpen = { id -> deps.push(QuestsRoutes.quest(tab, id)) },
        header = if (state.activeCards.isEmpty()) {
            null
        } else {
            {
                ActiveOrdersSection(
                    cards = state.activeCards,
                    sprite = sprite,
                    complete = { id -> scope.launchEdit { model.complete(id) } },
                    remove = { id -> scope.launchEdit { model.remove(id) } },
                    openItem = { row -> row.itemId?.let(deps.openItem) },
                    modifier = Modifier.padding(StardewSpace.s),
                )
            }
        },
    )
}
