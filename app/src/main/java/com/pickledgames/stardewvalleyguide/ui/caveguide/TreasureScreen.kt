package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.TreasureListModel
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/*
 * ASV-570: the treasure list, iOS `MinesTreasureView` and `CaveGuideListHostingController`
 * (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViews.swift:366-394`, `CaveGuideFeature.swift:217-228,
 * 311-345` at `034ccf35`) over ASV-565's [TreasureListModel].
 */

/** The treasure list's test tags (Android only: iOS's rows carry no identifiers). */
object TreasureTags {
    /** The list under the bar. */
    const val LIST: String = "caveGuide.treasure.list"

    /** A chest's row (its box is the row's own check-off). */
    fun row(floor: Int): String = "caveGuide.treasure.row.$floor"
}

/** The openers the model's constructor takes, set from composition and dropped on dispose (A22). */
private class TreasureOpeners {
    var openItem: ((String) -> Unit)? = null
}

/**
 * The treasure list on [tab]: bar "Treasure" with the farm line (a pushed page carries no co-op chrome), then
 * `Patterns/List`: "Search treasure", "Sort & filter" (in-game / A–Z, and Completed), one row per chest (the item's
 * sprite, its name, "Floor 10" or "Floor 110 · Not reached yet", a box that checks the chest off, a tap that opens the
 * item) or the shared empty-state row. While the tables or the farm's Mines load only the list's header draws (LANES
 * rule 6). Not a `ReportableScreen` (LANES rule 7): no Report button.
 */
@Composable
fun TreasureScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    TreasureScreen(rememberCaveGuideTables(deps), deps, tab, modifier)
}

/** The treasure list over [tables] (null while they load): the route's, or a test's over fixture tables. */
@Composable
internal fun TreasureScreen(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    tab: ShellTab,
    modifier: Modifier = Modifier,
    /** Runs each time a model is built: a test reads it. */
    onModelBuilt: (TreasureListModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(TreasureListModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            Treasure(tables, deps, onModelBuilt, Modifier.weight(1f).fillMaxSize().testTag(TreasureTags.LIST))
        }
    }
}

/**
 * The list. The search text is the screen's saved state (A13), pushed into the model. The model is this visit's, built
 * on a scope keyed as it is ([rememberKeyedScope], A14, A18); a check-off runs on the screen's own scope through
 * [launchEdit] and stays on the page (iOS stays; the write never waits on, or is cancelled by, a model's scope). Each
 * time the screen comes into view it re-reads its saved choices
 * ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload], iOS `viewWillAppear`). The opener is
 * set in a [DisposableEffect] and cleared, by identity, when the screen leaves (A22).
 */
@Composable
private fun Treasure(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    onModelBuilt: (TreasureListModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    val farmId by remember(deps.farmStore) { deps.farmStore.currentFarmId() }.collectAsState(initial = null)
    val id = farmId
    val player = rememberChecklistPlayer()
    if (tables == null || id == null) {
        TreasureHeader(search, { search = it }, modifier)
        return
    }
    val scope = rememberCoroutineScope()
    val modelScope = rememberKeyedScope(tables, id, player, deps.farmStore, deps.listDisplayOptions)
    val openers = remember(id) { TreasureOpeners() }
    val model = remember(tables, id, player, deps.farmStore, deps.listDisplayOptions) {
        TreasureListModel(
            tables = tables,
            store = deps.farmStore,
            farmId = id,
            displayOptions = deps.listDisplayOptions,
            scope = modelScope,
            player = player,
            openItem = { itemId -> openers.openItem?.invoke(itemId) },
        ).also {
            it.search.value = search
            onModelBuilt(it)
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    LifecycleResumeEffect(model) {
        model.menu.reload()
        onPauseOrDispose { }
    }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(model) {
        val openItem: (String) -> Unit = { itemId -> currentDeps.openItem(itemId) }
        openers.openItem = openItem
        onDispose { if (openers.openItem === openItem) openers.openItem = null }
    }
    val state by model.state.collectAsState()
    if (!state.isLoaded) {
        TreasureHeader(search, { search = it }, modifier)
        return
    }
    val options by model.menu.options.collectAsState()
    val layout = remember(model, options) { model.menu.layout() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    StardewListScreen(
        placeholder = TreasureListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        emptyState = state.emptyState,
        onEmptyState = { empty ->
            model.resolve(empty)
            // The no-matches way out clears the model's search: the saved field follows (iOS binds one).
            search = model.search.value
        },
        modifier = modifier,
    ) {
        stardewColumnItems(state.rows, "treasure", key = { "caveGuide.treasure.${it.floor}" }) { row, _ ->
            StardewRow(
                title = row.name,
                subtitle = row.subtitle,
                sprite = ItemSprite.of(tables.items, row.itemId, row.name),
                showsSprite = true,
                // A check-off (iOS counts the box through its wrapper, LANES rule 17): the completion
                // flag is written, nothing else.
                isChecked = row.isCollected,
                onToggle = { scope.launchEdit { model.toggle(row.floor) } },
                onOpen = { model.openItem(row.itemId) },
                modifier = Modifier.stardewRowInset().testTag(TreasureTags.row(row.floor)),
            )
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/** The list's header alone, while the tables or the first read of the farm's Mines load (LANES rule 6). */
@Composable
private fun TreasureHeader(search: String, onSearchChange: (String) -> Unit, modifier: Modifier) {
    StardewListScreen(
        placeholder = TreasureListModel.PLACEHOLDER,
        search = search,
        onSearchChange = onSearchChange,
        changedCount = 0,
        onOpenSheet = {},
        modifier = modifier,
    ) {}
}
