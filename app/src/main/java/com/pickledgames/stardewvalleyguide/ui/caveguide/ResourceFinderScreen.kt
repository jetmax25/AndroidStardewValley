package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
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
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.MinesResourceIndex
import com.pickledgames.stardewvalleyguide.caveguide.ResourceFinderModel
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScrollState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSearchField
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
 * ASV-571: the resource finder, iOS `MinesResourceFinderView`, `CaveGuideSearchField`, `MinesFinderChip`,
 * `CaveGuideChipWidth` and `MinesResourceFinderHostingController` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/
 * MinesFinderViews.swift:9-135,227-258`, `CaveGuideFeature.swift:348-372` at `034ccf35`) over ASV-567's
 * [ResourceFinderModel].
 */

/**
 * The resource finder's test tags. iOS has the identifiers `caveGuide.finder.search`, `.chip.<item id>`, `.header` and
 * `.floors.<kind>`; the others are Android's own.
 */
object ResourceFinderTags {
    /** The list under the bar. */
    const val LIST: String = "caveGuide.finder.list"
    const val SEARCH: String = "caveGuide.finder.search"
    const val HEADER: String = "caveGuide.finder.header"
    const val NO_RESULTS: String = "caveGuide.finder.noResults"

    /** A quick chip (iOS `caveGuide.finder.chip.<item id>`). */
    fun chip(itemId: String): String = "caveGuide.finder.chip.$itemId"

    /** A result row, while the field holds text and no item is picked. */
    fun result(itemId: String): String = "caveGuide.finder.result.$itemId"

    /** The picked item's "Best floors" line of [kind] (iOS `caveGuide.finder.floors.<kind raw>`). */
    fun floors(kind: MinesResourceIndex.Kind): String = "caveGuide.finder.floors.${kind.raw}"

    /** A "Monster drops" line. */
    fun drop(monsterId: String): String = "caveGuide.finder.drop.$monsterId"
}

/** The words the finder says beyond its model's (iOS string catalog keys). */
object ResourceFinderStrings {
    val BEST_FLOORS: String get() = tr("Best floors")
    val MONSTER_DROPS: String get() = tr("Monster drops")
    val NO_FLOOR: String get() = tr("No floor holds it: only monsters drop it")
}

/** The openers the model's constructor takes, set from composition and dropped on dispose (A22). */
private class FinderOpeners {
    var openItem: ((String) -> Unit)? = null
    var showMonster: ((String) -> Unit)? = null
}

/**
 * The resource finder on [tab]: bar "Resource finder" with the farm line (its reachability is the farm's; a pushed page
 * carries no co-op chrome), then the "I need…" field, the quick chips while it is empty, the matching items while it
 * holds text and no item is picked, and, for the item picked, its header (opens the item), "Best floors" and, when a
 * monster drops it, "Monster drops". While the tables or the farm's Mines load only the field draws (LANES rule 6).
 * Not a `ReportableScreen` (LANES rule 7, iOS `AppShellCoordinator.swift:2823`: no Cave Guide screen conforms): no
 * Report button.
 */
@Composable
fun ResourceFinderScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    ResourceFinderScreen(rememberCaveGuideTables(deps), deps, tab, modifier)
}

/** The finder over [tables] (null while they load): the route's, or a test's over fixture tables. */
@Composable
internal fun ResourceFinderScreen(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    tab: ShellTab,
    modifier: Modifier = Modifier,
    /** Runs each time a model is built: a test reads it. */
    onModelBuilt: (ResourceFinderModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ResourceFinderModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            ResourceFinder(tables, deps, tab, onModelBuilt, Modifier.weight(1f).fillMaxWidth().testTag(ResourceFinderTags.LIST))
        }
    }
}

/**
 * The finder. The field's text and the picked item are the screen's saved state (A13), handed to the model when it is
 * built; the field is the screen's own and goes to [ResourceFinderModel.setSearch] as it changes, the pick follows the
 * model back (typing clears it there). The model is this visit's, built on a scope keyed as it is
 * ([rememberKeyedScope], A14, A18). The finder keeps no list choices to reload; its Dangerous mode is read through the
 * progress flow, so a switch made on the Mines home shows with no re-read (iOS `viewWillAppear` calls `reload()`). The
 * openers are set in a [DisposableEffect] and cleared, by identity, when the screen leaves (A22). Back keeps the scroll
 * ([rememberFinderScroll]).
 */
@Composable
private fun ResourceFinder(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    tab: ShellTab,
    onModelBuilt: (ResourceFinderModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val farmId by remember(deps.farmStore) { deps.farmStore.currentFarmId() }.collectAsState(initial = null)
    val id = farmId
    val player = rememberChecklistPlayer()
    // One [FinderList] for the field alone and the page under it: a second call would be a second list, and the field
    // the player is typing in would lose its focus as the farm is read. So the model is null until it can be built.
    val model = if (tables != null && id != null) {
        val modelScope = rememberKeyedScope(tables, id, player, deps.farmStore)
        val openers = remember(id) { FinderOpeners() }
        val model = remember(tables, id, player, deps.farmStore) {
            ResourceFinderModel(
                tables = tables,
                store = deps.farmStore,
                farmId = id,
                scope = modelScope,
                player = player,
                openItem = { itemId -> openers.openItem?.invoke(itemId) },
                showMonster = { monsterId -> openers.showMonster?.invoke(monsterId) },
                initialSearch = search,
                initialSelection = picked,
            ).also(onModelBuilt)
        }
        LaunchedEffect(model) { model.state.collect { picked = it.selectedItemId } }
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
    val loaded = state?.takeIf { it.isLoaded }
    // Before the farm's rows are read, the saved field and pick say which of the two is on screen.
    val scroll = if (model != null && state != null) {
        rememberFinderScroll(
            showsResults = loaded?.showsResults ?: (StardewListSearch(search).isActive && picked == null),
            picked = state.selectedItemId,
        )
    } else {
        // Only the field draws here: nothing to scroll, and the saved positions wait for the rows.
        remember { StardewListScrollState() }
    }
    FinderList(scroll, search, { text -> search = text; model?.setSearch(text) }, modifier) {
        if (tables == null || model == null || loaded == null) return@FinderList
        if (loaded.showsResults) {
            loaded.noResultsMessage?.let { message ->
                item(key = "caveGuide.finder.noResults") {
                    StardewCenteredRow(message, Modifier.stardewRowInset().testTag(ResourceFinderTags.NO_RESULTS))
                }
            }
            items(loaded.results, key = { "caveGuide.finder.result.${it.id}" }) { item ->
                StardewRow(
                    title = item.name,
                    sprite = ItemSprite.of(tables.items, item.id, item.name),
                    showsSprite = true,
                    onOpen = { model.select(item.id) },
                    modifier = Modifier.stardewRowInset().testTag(ResourceFinderTags.result(item.id)),
                )
            }
        } else {
            if (loaded.chips.isNotEmpty()) {
                item(key = "caveGuide.finder.chips") { FinderChipFlow(loaded.chips, onSelect = model::select) }
            }
            loaded.selection?.let { selection -> detail(selection, tables, model) }
        }
    }
}

/**
 * The scroll position of what the finder shows: the result list and the picked item's page (with the chips) each have
 * their own, so a pick from far down the results opens its page at the top, and a new pick starts its page there. Both
 * are kept for Back and a rotation: the rows arrive after the first measure (header only), which a plain list state
 * would clamp. Typing a new search needs no reset: the focused field is brought into view.
 */
@Composable
private fun rememberFinderScroll(showsResults: Boolean, picked: String?): StardewListScrollState {
    val results = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
    val page = rememberSaveable(picked, saver = StardewListScrollState.Saver) { StardewListScrollState() }
    LaunchedEffect(results) { results.restoreWhenRowsArrive() }
    LaunchedEffect(page) { page.restoreWhenRowsArrive() }
    return if (showsResults) results else page
}

/** The field above [content]: iOS `CaveGuideSearchField`, CoreUI's list field with no "Sort & filter". */
@Composable
private fun FinderList(
    scroll: StardewListScrollState,
    search: String,
    onSearchChange: (String) -> Unit,
    modifier: Modifier,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = modifier.closesKeyboardOnDrag(scroll.list.interactionSource),
        state = scroll.list,
        contentPadding = askBubblePadding(),
    ) {
        item(key = "caveGuide.finder.field") {
            // The list header's padding (`StardewListHeader`).
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = StardewSpace.m, end = StardewSpace.m, top = StardewSpace.xxs, bottom = StardewSpace.s),
            ) {
                StardewSearchField(
                    value = search,
                    onValueChange = onSearchChange,
                    placeholder = ResourceFinderModel.PLACEHOLDER,
                    modifier = Modifier.testTag(ResourceFinderTags.SEARCH),
                )
            }
        }
        content()
    }
}

/** The picked item: its header (opens it), "Best floors", and "Monster drops" when a monster drops it. */
private fun LazyListScope.detail(selection: ResourceFinderModel.Selection, tables: CaveGuideTables, model: ResourceFinderModel) {
    item(key = "caveGuide.finder.header") {
        Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
            StardewRow(
                title = selection.name,
                sprite = ItemSprite.of(tables.items, selection.itemId, selection.name),
                showsSprite = true,
                onOpen = { model.openItem(selection.itemId) },
                modifier = Modifier.testTag(ResourceFinderTags.HEADER),
            )
        }
    }
    item(key = "caveGuide.finder.plank.floors") { StardewPlank(StardewPlankForm.Plain(ResourceFinderStrings.BEST_FLOORS)) }
    item(key = "caveGuide.finder.floors") {
        Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
            if (selection.floors.isEmpty()) StardewCenteredRow(ResourceFinderStrings.NO_FLOOR)
            selection.floors.forEach { line ->
                StardewRow(
                    title = line.title,
                    subtitle = line.subtitle,
                    accessory = StardewRowAccessory.None,
                    modifier = Modifier.testTag(ResourceFinderTags.floors(line.kind)),
                )
            }
        }
    }
    if (selection.showsMonsterDrops) {
        item(key = "caveGuide.finder.plank.drops") { StardewPlank(StardewPlankForm.Plain(ResourceFinderStrings.MONSTER_DROPS)) }
        item(key = "caveGuide.finder.drops") {
            Column(Modifier.stardewRowInset()) {
                selection.drops.forEach { drop ->
                    StardewRow(
                        title = drop.monsterName,
                        subtitle = drop.subtitle,
                        accessory = if (drop.opens) StardewRowAccessory.Opens else StardewRowAccessory.None,
                        onOpen = if (drop.opens) ({ model.showMonster(drop.monsterId) }) else null,
                        modifier = Modifier.testTag(ResourceFinderTags.drop(drop.monsterId)),
                    )
                }
            }
        }
    }
}

/**
 * The quick chips (iOS `CaveGuideFlow`, spacing `xs`, inset `m` each side and below), wrapping onto more lines as the
 * width runs out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FinderChipFlow(
    chips: List<ResourceFinderModel.Chip>,
    onSelect: (itemId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier.fillMaxWidth().padding(start = StardewSpace.m, end = StardewSpace.m, bottom = StardewSpace.m),
    ) {
        chips.forEach { chip -> FinderChip(chip.name, { onSelect(chip.itemId) }, Modifier.testTag(ResourceFinderTags.chip(chip.itemId))) }
    }
}

/**
 * A quick chip: the item's name on the plain Stardew button, at its own width but never wider than its line (iOS
 * `CaveGuideChipWidth`: past that the name wraps instead of running off the screen, SVG-498), at least 44 dp tall (the
 * button's own minimum). `width(IntrinsicSize.Max)` is the name on one line, held inside the width offered.
 */
@Composable
internal fun FinderChip(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    StardewButton(title = name, onClick = onClick, modifier = modifier.width(IntrinsicSize.Max))
}
