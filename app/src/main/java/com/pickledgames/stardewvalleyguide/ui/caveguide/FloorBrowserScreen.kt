package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.FloorBrowserModel
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScrollState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.askBubblePadding
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/*
 * ASV-570: the floor browser, iOS `MinesFloorBrowserView` and `CaveGuideListHostingController`
 * (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViews.swift:310-364`, `CaveGuideFeature.swift:199-228,
 * 311-345` at `034ccf35`) over ASV-565's [FloorBrowserModel].
 */

/** The floor browser's test tags (Android only: iOS's rows carry no identifiers). */
object FloorBrowserTags {
    /** The list under the bar. */
    const val LIST: String = "caveGuide.floorBrowser.list"

    /** A floor's own row (the one that opens and closes it); the open floor under it is [MinesFloorRowTags.floor]. */
    fun row(floor: Int): String = "caveGuide.floorBrowser.row.$floor"
}

/** The words the floor browser says beyond its model's (iOS string catalog keys). */
object FloorBrowserStrings {
    /** A floor row's spoken value while it is open (iOS "Expanded"). */
    val EXPANDED: String get() = tr("Expanded")

    /** A floor row's spoken value while it is closed (iOS "Collapsed"). */
    val COLLAPSED: String get() = tr("Collapsed")
}

/**
 * The floor browser on [tab], opened on [focusFloor] when a monster's spawn row sent the player here (iOS `makeFloor`:
 * the floor's row open and scrolled to, shown even while hide completed is on): bar "Floor browser" with the farm line
 * (a pushed page carries no co-op chrome), then `Patterns/List`: "Search floors", "Sort & filter" (Completed only),
 * a plank per band with one row per floor, a row opening under itself to the floor's items and monsters, or the shared
 * empty-state row. While the tables or the farm's Mines load only the list's header draws (LANES rule 6). Not a
 * `ReportableScreen` (LANES rule 7, iOS `AppShellCoordinator.swift:2823` has the one conformance check; no Cave Guide
 * screen conforms): no Report button.
 */
@Composable
fun FloorBrowserScreen(deps: ExploreDependencies, tab: ShellTab, focusFloor: Int? = null, modifier: Modifier = Modifier) {
    FloorBrowserScreen(rememberCaveGuideTables(deps), deps, tab, focusFloor, modifier)
}

/** The floor browser over [tables] (null while they load): the route's, or a test's over fixture tables. */
@Composable
internal fun FloorBrowserScreen(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    tab: ShellTab,
    focusFloor: Int? = null,
    modifier: Modifier = Modifier,
    /** Runs each time a model is built: a test reads it. */
    onModelBuilt: (FloorBrowserModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(FloorBrowserModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            FloorBrowser(tables, deps, tab, focusFloor, onModelBuilt, Modifier.weight(1f).fillMaxSize().testTag(FloorBrowserTags.LIST))
        }
    }
}

/** The openers the model's constructor takes, set from composition and dropped on dispose (A22). */
private class FloorBrowserOpeners {
    var openItem: ((String) -> Unit)? = null
    var showMonster: ((String) -> Unit)? = null
}

/**
 * The list. The search text is the screen's saved state (A13), pushed into the model. The model is this visit's, built
 * on a scope keyed as it is ([rememberKeyedScope], A14, A18); a farm switch builds a new model on a new scope. Each time
 * the screen comes into view it re-reads its saved choices ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload],
 * iOS `viewWillAppear`); the Mines rows are a flow, so a write made on the Mines home shows on Back by construction.
 * The openers are set in a [DisposableEffect] and cleared, by identity, when the screen leaves (A22).
 *
 * Back keeps the page as iOS does (its controller stays alive): the scroll position is saved
 * ([StardewListScrollState.Saver]), as are the floors left open ([openFloors]) and whether the focus has already been
 * scrolled to ([focusScrolled]), so a model rebuilt on Back does not scroll to the focused floor a second time.
 */
@Composable
private fun FloorBrowser(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    tab: ShellTab,
    focusFloor: Int?,
    onModelBuilt: (FloorBrowserModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    val scroll = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
    LaunchedEffect(scroll) { scroll.restoreWhenRowsArrive() }
    var focusScrolled by rememberSaveable { mutableStateOf(false) }
    var openFloors by rememberSaveable { mutableStateOf(ArrayList<Int>()) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val farmId by remember(deps.farmStore) { deps.farmStore.currentFarmId() }.collectAsState(initial = null)
    val id = farmId
    val player = rememberChecklistPlayer()
    // One [FloorList] for the loading header and the rows: a second call would be a second list, and the field the
    // player is typing in would lose its focus as the rows arrive. So the model is null until it can be built.
    val model = if (tables != null && id != null) {
        val modelScope = rememberKeyedScope(tables, id, player, deps.farmStore, deps.listDisplayOptions)
        val openers = remember(id) { FloorBrowserOpeners() }
        val model = remember(tables, id, player, deps.farmStore, deps.listDisplayOptions) {
            FloorBrowserModel(
                tables = tables,
                store = deps.farmStore,
                farmId = id,
                displayOptions = deps.listDisplayOptions,
                scope = modelScope,
                player = player,
                openItem = { itemId -> openers.openItem?.invoke(itemId) },
                showMonster = { monsterId -> openers.showMonster?.invoke(monsterId) },
            ).also { built ->
                built.search.value = search
                if (focusFloor != null) built.focus(focusFloor)
                if (focusScrolled) {
                    // A rebuilt model (Back, rotation) keeps the page as left: no second scroll, the floors still open.
                    built.scrollTarget.value = null
                    (built.expanded.value - openFloors.toSet()).forEach(built::toggleExpanded)
                    (openFloors.toSet() - built.expanded.value).forEach(built::toggleExpanded)
                } else if (openFloors.isNotEmpty()) {
                    (openFloors.toSet() - built.expanded.value).forEach(built::toggleExpanded)
                }
                onModelBuilt(built)
            }
        }
        LaunchedEffect(model, search) { model.search.value = search }
        LaunchedEffect(model) { model.expanded.collect { openFloors = ArrayList(it) } }
        LifecycleResumeEffect(model) {
            model.menu.reload()
            onPauseOrDispose { }
        }
        val currentDeps by rememberUpdatedState(deps)
        DisposableEffect(model, tab, tables) {
            val openItem: (String) -> Unit = { itemId -> currentDeps.openItem(itemId) }
            val showMonster: (String) -> Unit = { monsterId ->
                pushMonster(tables, tab, monsterId) { route -> currentDeps.push(route) }
            }
            openers.openItem = openItem
            openers.showMonster = showMonster
            onDispose {
                if (openers.openItem === openItem) openers.openItem = null
                if (openers.showMonster === showMonster) openers.showMonster = null
            }
        }
        model
    } else {
        null
    }
    val state = model?.state?.collectAsState()?.value
    val expanded = model?.expanded?.collectAsState()?.value.orEmpty()
    val target = model?.scrollTarget?.collectAsState()?.value
    // iOS `scroll(_:)`: once the rows are drawn, the screen goes to the focused floor's row and clears the target; a
    // floor the search hides has no row to go to, and the target is cleared as iOS's `scrollTo` finds nothing.
    LaunchedEffect(model, target, state) {
        if (model != null && target != null && state != null && state.isLoaded) {
            floorItemIndex(state.sections, target)?.let { scroll.list.scrollToItem(it) }
            model.scrollTarget.value = null
            focusScrolled = true
        }
    }
    val loaded = state?.takeIf { it.isLoaded }
    val layout = if (model != null && loaded != null) {
        val options by model.menu.options.collectAsState()
        remember(model, options) { model.menu.layout() }
    } else {
        null
    }
    FloorList(
        scroll = scroll,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout?.changedCount ?: 0,
        onOpenSheet = { if (loaded != null) sheetOpen = true },
        emptyState = loaded?.emptyState,
        onEmptyState = { empty ->
            if (model != null) {
                model.resolve(empty)
                // The no-matches way out clears the model's search: the saved field follows (iOS binds one).
                search = model.search.value
            }
        },
        modifier = modifier,
    ) {
        if (tables == null || model == null || loaded == null) return@FloorList
        loaded.sections.forEach { section ->
            item(key = "caveGuide.plank.${section.id}") { StardewPlank(StardewPlankForm.Plain(section.title)) }
            items(section.rows, key = { "caveGuide.floor.${it.floor}" }) { row ->
                val open = row.floor in expanded
                Column(Modifier.stardewRowInset()) {
                    // iOS passes `value:`, which only feeds `accessibilityValue` (`StardewRow.swift:902-903, 1110`): the
                    // arrow points down while open and the state is spoken, never drawn as text.
                    val value = if (open) FloorBrowserStrings.EXPANDED else FloorBrowserStrings.COLLAPSED
                    StardewRow(
                        title = row.title,
                        subtitle = row.subtitle,
                        arrowPointsDown = open,
                        onOpen = { model.toggleExpanded(row.floor) },
                        modifier = Modifier.testTag(FloorBrowserTags.row(row.floor)).semantics { stateDescription = value },
                    )
                    if (open) {
                        MinesFloorRowView(
                            row,
                            sprite = { itemId, name -> ItemSprite.of(tables.items, itemId, name) },
                            perform = model::perform,
                        )
                    }
                }
            }
        }
    }
    if (sheetOpen && model != null && loaded != null) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/**
 * `Patterns/List` over a scroll state the screen holds ([StardewListScrollState], as `StardewListScreen` keeps its own):
 * the header, then [rows] or in their place the empty state's row. The screen holds it to scroll to a floor.
 */
@Composable
private fun FloorList(
    scroll: StardewListScrollState,
    search: String,
    onSearchChange: (String) -> Unit,
    changedCount: Int,
    onOpenSheet: () -> Unit,
    emptyState: ListEmptyState?,
    onEmptyState: (ListEmptyState) -> Unit,
    modifier: Modifier,
    rows: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = modifier.closesKeyboardOnDrag(scroll.list.interactionSource),
        state = scroll.list,
        contentPadding = askBubblePadding(),
    ) {
        item(key = "stardew.list.header") {
            StardewListHeader(
                placeholder = FloorBrowserModel.PLACEHOLDER,
                search = search,
                onSearchChange = onSearchChange,
                changedCount = changedCount,
                onOpenSheet = onOpenSheet,
            )
        }
        if (emptyState != null) {
            item(key = "stardew.list.empty") {
                StardewListEmptyState(emptyState, onClick = { onEmptyState(emptyState) })
            }
        } else {
            rows()
        }
    }
}

/**
 * The list item index of floor [floor]'s row: the header, then each band's plank and rows; null when no band shows it.
 */
internal fun floorItemIndex(sections: List<FloorBrowserModel.Section>, floor: Int): Int? {
    var index = 1
    for (section in sections) {
        index += 1
        val inBand = section.rows.indexOfFirst { it.floor == floor }
        if (inBand >= 0) return index + inBand
        index += section.rows.size
    }
    return null
}
