package com.pickledgames.stardewvalleyguide.ui.quests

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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.quests.ActiveOrderCard
import com.pickledgames.stardewvalleyguide.quests.QuestItemRow
import com.pickledgames.stardewvalleyguide.quests.QuestsBoardRow
import com.pickledgames.stardewvalleyguide.quests.QuestsListModel
import com.pickledgames.stardewvalleyguide.quests.QuestsSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The Quests hub row's screen (ASV-252): iOS `QuestsListView`, `QuestsListHeader` and `QuestsListHostingController`
 * (`Packages/QuestsFeature/Sources/QuestsFeature/QuestsViews.swift:108-150`, `QuestsFeature.swift:113-147` at
 * `034ccf35`) over ASV-250's [QuestsListModel]. The bar "Quests" with the farm line, then the story-quest tracker
 * ([StardewTrackerList], plank "Story quests, 3 of 54") with, pinned over its rows, the orders under way on both
 * boards ([ActiveOrdersSection]) and one row per board ("Town special orders", "2 of 18 done") opening its list
 * `quests/orders/{town|qi}`. A row opens its page `quest/{id}` on [tab]; its box is a check-off.
 *
 * The source is the group's ([rememberQuestsSource]); the model is this visit's, so each appearance reads the saved
 * choices again, as iOS `viewWillAppear` reloads its menu. The search text is held in the screen's saved state.
 * Writes run as edits a quick Back press cannot cancel ([launchEdit]).
 */
@Composable
fun QuestsListScreen(deps: ChecklistsDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val source = rememberQuestsSource(deps)
    val farmName by rememberFarmName(deps)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(QuestsScreenStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (source != null) QuestsList(source, deps, tab)
        }
    }
}

@Composable
private fun QuestsList(source: QuestsSource, deps: ChecklistsDependencies, tab: ShellTab) {
    val scope = rememberCoroutineScope()
    val model = remember(source, deps) { QuestsListModel(source, deps.listDisplayOptions, scope) }
    var search by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    val sprite = rememberQuestItemSprite(source)
    StardewTrackerList(
        listId = QuestsListModel.LIST_ID,
        rows = state.rows,
        menu = model.menu,
        placeholder = QuestsListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        progressTitle = QuestsListModel.PROGRESS_TITLE,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        onOpen = { id -> deps.push(QuestsRoutes.quest(tab, id)) },
        header = {
            QuestsListHeader(
                cards = state.activeCards,
                boards = state.boards,
                sprite = sprite,
                complete = { id -> scope.launchEdit { model.complete(id) } },
                remove = { id -> scope.launchEdit { model.remove(id) } },
                openItem = { row -> row.itemId?.let(deps.openItem) },
                openBoard = { board -> deps.push(QuestsRoutes.orders(tab, board.board.raw)) },
            )
        },
    )
}

/**
 * Pinned over the story quests (iOS `QuestsListHeader`): the orders under way, then one opening row per board (an
 * entry to a sub-screen is a row, never a bar button).
 */
@Composable
private fun QuestsListHeader(
    cards: List<ActiveOrderCard>,
    boards: List<QuestsBoardRow>,
    sprite: (QuestItemRow) -> String?,
    complete: (String) -> Unit,
    remove: (String) -> Unit,
    openItem: (QuestItemRow) -> Unit,
    openBoard: (QuestsBoardRow) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier.fillMaxWidth().padding(StardewSpace.s),
    ) {
        ActiveOrdersSection(cards, sprite, complete, remove, openItem)
        Column(Modifier.fillMaxWidth()) {
            boards.forEach { board ->
                StardewRow(
                    title = board.title,
                    subtitle = board.subtitle,
                    accessory = StardewRowAccessory.Opens,
                    onOpen = { openBoard(board) },
                    modifier = Modifier.testTag(QuestsListMetric.boardTag(board)),
                )
            }
        }
    }
}

/** The story list's test tags (iOS accessibility identifiers). */
object QuestsListMetric {
    /** A board's row: `quests.board.<town|qi>`. */
    fun boardTag(board: QuestsBoardRow): String = "quests.board.${board.board.raw}"
}

/**
 * The bar's farm line: blank until the store's first emission, as every list's (iOS `setStardewBarTitle`), then the
 * current farm's display name ("" with no farm, which draws the line empty).
 */
@Composable
internal fun rememberFarmName(deps: ChecklistsDependencies) =
    produceState<String?>(null, deps.farmStore) {
        farmNames(deps.farmStore.currentFarm()).collect { value = it }
    }

private fun farmNames(farms: Flow<StoredFarm?>): Flow<String> = farms.map { farmDisplayName(it?.name.orEmpty()) }

/**
 * A requirement row's art: the item's `spriteKey`, else its name (iOS `deps.sprite(id, name)`), looked up in the
 * source's item graph.
 */
@Composable
internal fun rememberQuestItemSprite(source: QuestsSource): (QuestItemRow) -> String? =
    remember(source) {
        { row -> row.itemId?.let { source.items?.item(it)?.spriteKey } ?: row.name }
    }
