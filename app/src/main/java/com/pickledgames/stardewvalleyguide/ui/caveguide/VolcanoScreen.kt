package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.caveguide.CaveAreaAction
import com.pickledgames.stardewvalleyguide.caveguide.CaveAreasText
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoFeature
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoFloorRow
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoModel
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoState
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewColumnsLazyColumn
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScrollState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/*
 * ASV-578: the Volcano Dungeon, iOS `VolcanoView`, `VolcanoRows`, `VolcanoFloorRowView` and `VolcanoFloorChips`
 * (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViews.swift:9-164`, `CaveGuideFeature.swift:157-171` at
 * `034ccf35`) over ASV-576's [VolcanoModel], drawing the shared [CaveAreaRow].
 */

/** The Volcano screen's test tags (iOS accessibility identifiers, `caveGuide.volcano.*`). */
object VolcanoTags {
    /** The list under the bar. */
    const val LIST: String = "caveGuide.volcano.list"
    const val LOCKED_BANNER: String = "caveGuide.volcano.lockedBanner"
    const val FORGE_STATE: String = "caveGuide.volcano.forgeState"

    /** A floor's row (iOS `caveGuide.volcano.floor.<n>`). */
    fun floor(floor: Int): String = "caveGuide.volcano.floor.$floor"

    /** A dwarf-shop row (iOS `caveGuide.volcano.shop.<id>`). */
    fun shop(id: String): String = "caveGuide.volcano.shop.$id"

    /** A floor's feature chip ("Forge", "Dwarf shop"): Android's tags, iOS's chips carry none. */
    fun chip(floor: Int, feature: VolcanoFeature): String = "${floor(floor)}.chip.${feature.name}"

    /** A floor's resource icon. */
    fun icon(floor: Int, itemId: String): String = "${floor(floor)}.icon.$itemId"

    /** A floor's monster name button. */
    fun monster(floor: Int, monsterId: String): String = "${floor(floor)}.monster.$monsterId"

    /** A floor's monsters text, drawn while the monster names are not buttons. */
    fun monstersText(floor: Int): String = "${floor(floor)}.monsters"
}

/** The openers the model's constructor takes, set from composition and dropped on dispose (A22). */
private class VolcanoOpeners {
    var openItem: ((String) -> Unit)? = null
    var showMonster: ((String) -> Unit)? = null
}

/**
 * The Volcano Dungeon on [tab]: bar "Volcano Dungeon" with the farm line (a pushed page carries no co-op chrome), then
 * `Patterns/List`: "Search floors", "Sort & filter" (Completed only), the Ginger Island banner while the farm has not
 * unlocked it, the Forge line, a "Floors" plank over one row per floor (or the shared empty-state row), then the "Dwarf
 * shop" plank over a row per item, which "Show Dwarf shop" scrolls to. While the tables or the farm's rows load only the
 * list's header draws (LANES rule 6). Not a `ReportableScreen` (LANES rule 7, iOS `AppShellCoordinator.swift:2823`: no
 * Cave Guide screen conforms): no Report button.
 */
@Composable
fun VolcanoScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    VolcanoScreen(rememberCaveGuideTables(deps), deps, tab, modifier)
}

/** The Volcano Dungeon over [tables] (null while they load): the route's, or a test's over fixture tables. */
@Composable
internal fun VolcanoScreen(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    tab: ShellTab,
    modifier: Modifier = Modifier,
    /** Runs each time a model is built: a test reads it. */
    onModelBuilt: (VolcanoModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(VolcanoModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            Volcano(tables, deps, tab, onModelBuilt, Modifier.weight(1f).fillMaxWidth().testTag(VolcanoTags.LIST))
        }
    }
}

/**
 * The list. The search text and the open "Sort & filter" sheet are the screen's saved state (A13), as is the list's
 * scroll ([StardewListScrollState.Saver]: Back keeps the page as iOS does). The model is this visit's, built on a scope
 * keyed as it is ([rememberKeyedScope], A14, A18): a farm switch builds a new model on a new scope (a co-op player
 * switch does not: the floors are the host's, and the player is asked at write time). Each
 * time the screen comes into view it re-reads its saved choices ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload],
 * iOS `viewWillAppear`); the reached floors and the farm's Ginger Island flag are a flow, so a write made anywhere shows
 * with nothing to re-read. The openers and `openForge` are set in a [DisposableEffect] and cleared, by identity, when the
 * screen leaves (A22). Writes run on the screen's own scope through [launchEdit] (A13), the model looking the player up
 * at write time (A20).
 *
 * The list is drawn by hand ([VolcanoList], `StardewListScreen`'s own layout) because the scroll to the "Dwarf shop"
 * plank needs the list's state, which `StardewListScreen` keeps to itself; the floor browser does the same. It is
 * composed once whatever has loaded, so its saved scroll keeps one place from the header-only first frame to the rows.
 */
@Composable
private fun Volcano(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    tab: ShellTab,
    onModelBuilt: (VolcanoModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberSaveable(saver = StardewListScrollState.Saver) { StardewListScrollState() }
    LaunchedEffect(scroll) { scroll.restoreWhenRowsArrive() }
    val farmId by remember(deps.farmStore) { deps.farmStore.currentFarmId() }.collectAsState(initial = null)
    val id = farmId
    val player = rememberChecklistPlayer()
    val editScope = rememberCoroutineScope()
    val model: VolcanoModel? = if (tables != null && id != null) {
        val modelScope = rememberKeyedScope(tables, id, player, deps.farmStore, deps.listDisplayOptions)
        val openers = remember(id) { VolcanoOpeners() }
        val built = remember(tables, id, player, deps.farmStore, deps.listDisplayOptions) {
            VolcanoModel(
                tables = tables,
                store = deps.farmStore,
                farmId = id,
                displayOptions = deps.listDisplayOptions,
                scope = modelScope,
                player = player,
                openItem = { itemId -> openers.openItem?.invoke(itemId) },
                showMonster = { monsterId -> openers.showMonster?.invoke(monsterId) },
            ).also { model ->
                model.search.value = search
                onModelBuilt(model)
            }
        }
        LaunchedEffect(built, search) { built.search.value = search }
        LifecycleResumeEffect(built) {
            built.menu.reload()
            onPauseOrDispose { }
        }
        val currentDeps by rememberUpdatedState(deps)
        DisposableEffect(built, tab, tables) {
            val openItem: (String) -> Unit = { itemId -> currentDeps.openItem(itemId) }
            val showMonster: (String) -> Unit = { monsterId ->
                pushMonster(tables, tab, monsterId) { route -> currentDeps.push(route) }
            }
            // "Open Forge" pushes the Forge on the same stack (iOS `makeVolcano`'s `openForge`).
            val openForge: () -> Unit = { currentDeps.push(CaveGuideRoutes.forge(tab)) }
            openers.openItem = openItem
            openers.showMonster = showMonster
            built.openForge = openForge
            onDispose {
                if (openers.openItem === openItem) openers.openItem = null
                if (openers.showMonster === showMonster) openers.showMonster = null
                if (built.openForge === openForge) built.openForge = null
            }
        }
        built
    } else {
        null
    }
    val state: VolcanoState? = if (model != null) model.state.collectAsState().value else null
    val loaded = model != null && state != null && state.isLoaded
    // iOS `onChange(of: scrollTarget)`: scroll the shop's plank to the top, then clear the target. Nothing to scroll to
    // (the shop is empty) clears it too, as iOS's `scrollTo` finds nothing. The target is the model's, never saved, so a
    // rebuilt screen (Back, rotation) does not scroll a second time.
    val target = state?.scrollTarget
    LaunchedEffect(model, target, loaded) {
        if (model != null && state != null && target != null && loaded) {
            if (target == VolcanoModel.DWARF_SHOP_ANCHOR) {
                // In columns the plank's place is known once the list's content has run with these rows.
                if (scroll.columns.regular) withFrameNanos {}
                shopPlankIndex(state)?.let { scroll.list.scrollToItem(scroll.columns.lazyIndexOf(it)) }
            }
            model.clearScrollTarget()
        }
    }
    val changedCount = if (model != null) {
        val options by model.menu.options.collectAsState()
        remember(model, options) { model.menu.layout().changedCount }
    } else {
        0
    }
    VolcanoList(
        scroll = scroll,
        search = search,
        onSearchChange = { search = it },
        changedCount = changedCount,
        onOpenSheet = { sheetOpen = true },
        modifier = modifier,
    ) {
        // LANES rule 6: the header alone until the farm's rows are read.
        if (loaded && model != null && state != null && tables != null) {
            volcanoRows(
                state = state,
                tables = tables,
                // A check-off (LANES rule 17: iOS counts the box through its check-off wrapper; a test
                // asserts the completion flag written); no go-back (iOS reloads in place).
                onToggle = { floor -> editScope.launchEdit { model.toggle(floor) } },
                perform = model::perform,
                onOpenItem = model::openItem,
                onEmptyState = { empty ->
                    model.resolve(empty)
                    // The no-matches way out clears the model's search: the saved field follows (iOS binds one).
                    search = model.search.value
                },
            )
        }
    }
    if (sheetOpen && model != null) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/** `Patterns/List`'s layout over [scroll]: the header, then [rows]. The screen holds the scroll to go to the shop. */
@Composable
private fun VolcanoList(
    scroll: StardewListScrollState,
    search: String,
    onSearchChange: (String) -> Unit,
    changedCount: Int,
    onOpenSheet: () -> Unit,
    modifier: Modifier,
    rows: LazyListScope.() -> Unit,
) {
    StardewColumnsLazyColumn(scroll, modifier) {
        item(key = "stardew.list.header") {
            StardewListHeader(
                placeholder = VolcanoModel.PLACEHOLDER,
                search = search,
                onSearchChange = onSearchChange,
                changedCount = changedCount,
                onOpenSheet = onOpenSheet,
            )
        }
        rows()
    }
}

/**
 * The list item index of the "Dwarf shop" plank: the header, the banner and Forge lines (one item, drawn while either
 * shows), the "Floors" plank and the floors (or the one empty-state row). Null when the shop has no rows.
 */
internal fun shopPlankIndex(state: VolcanoState): Int? {
    if (state.shopRows.isEmpty()) return null
    var index = 1
    if (state.lockedBanner != null || state.forgeText != null) index += 1
    index += 1
    index += if (state.emptyState != null) 1 else state.rows.size
    return index
}

/** The rows under the header (iOS `VolcanoRows`). */
private fun LazyListScope.volcanoRows(
    state: VolcanoState,
    tables: CaveGuideTables,
    onToggle: (floor: Int) -> Unit,
    perform: (CaveAreaAction) -> Unit,
    onOpenItem: (String) -> Unit,
    onEmptyState: (ListEmptyState) -> Unit,
) {
    if (state.lockedBanner != null || state.forgeText != null) {
        item(key = "caveGuide.volcano.lines") {
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                modifier = Modifier.stardewRowInset().padding(bottom = StardewSpace.m),
            ) {
                state.lockedBanner?.let { StardewCenteredRow(it, Modifier.testTag(VolcanoTags.LOCKED_BANNER)) }
                state.forgeText?.let { StardewCenteredRow(it, Modifier.testTag(VolcanoTags.FORGE_STATE)) }
            }
        }
    }
    item(key = "caveGuide.volcano.plank.floors") { StardewPlank(StardewPlankForm.Plain(VolcanoModel.FLOORS_TITLE)) }
    val empty = state.emptyState
    if (empty != null) {
        item(key = "caveGuide.volcano.empty") {
            Box(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
                StardewListEmptyState(empty, onClick = { onEmptyState(empty) })
            }
        }
    } else {
        stardewColumnItems(state.rows, "volcano.floors", key = { "caveGuide.volcano.floor.${it.floor}" }) { row, inLastLine ->
            val bottom = if (inLastLine) StardewSpace.m else 0.dp
            Box(Modifier.stardewRowInset().padding(bottom = bottom)) {
                VolcanoFloorRowView(
                    row = row,
                    sprite = { itemId, name -> ItemSprite.of(tables.items, itemId, name) },
                    toggle = { onToggle(row.floor) },
                    perform = perform,
                )
            }
        }
    }
    if (state.shopRows.isNotEmpty()) {
        item(key = VolcanoModel.DWARF_SHOP_ANCHOR) { StardewPlank(StardewPlankForm.Plain(VolcanoModel.DWARF_SHOP_TITLE)) }
        stardewColumnItems(state.shopRows, "volcano.shop", key = { "caveGuide.volcano.shop.${it.id}" }) { row, _ ->
            Box(Modifier.stardewRowInset()) {
                // iOS passes `image:` with the row's title as the name (a recipe's "… recipe" too) and no `value:`.
                StardewRow(
                    title = row.title,
                    subtitle = row.subtitle,
                    sprite = ItemSprite.of(tables.items, row.itemId, row.title),
                    showsSprite = true,
                    onOpen = { onOpenItem(row.itemId) },
                    modifier = Modifier.testTag(VolcanoTags.shop(row.id)),
                )
            }
        }
    }
}

/**
 * One Volcano floor: the box, the title, the other features in words, then the feature chips, the resource icons (44 dp
 * each) and the monsters (buttons once `showMonster` is wired, else text). One TalkBack stop (R2): its click checks the
 * box; every other tap is a named custom action (iOS `VolcanoFloorRowView`).
 */
@Composable
internal fun VolcanoFloorRowView(
    row: VolcanoFloorRow,
    sprite: (itemId: String, name: String) -> String?,
    toggle: () -> Unit,
    perform: (CaveAreaAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tag = VolcanoTags.floor(row.floor)
    CaveAreaRow(
        title = row.title,
        lines = listOfNotNull(row.subtitle),
        label = row.accessibilityLabel,
        actions = row.actions,
        perform = perform,
        modifier = modifier.testTag(tag),
        isChecked = row.isReached,
        stateText = row.stateText,
        onToggle = toggle,
        boxTag = CaveAreaTags.box(tag),
    ) {
        VolcanoFloorChips(row, sprite, perform)
    }
}

/**
 * A Volcano floor's taps, drawn for touch (iOS `VolcanoFloorChips`): the feature chips, the resource icons (44 dp each)
 * and the monsters (buttons once `showMonster` is wired, else one line of text). Its own composable so a test can host it
 * apart from the row, whose one stop hides them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VolcanoFloorChips(
    row: VolcanoFloorRow,
    sprite: (itemId: String, name: String) -> String?,
    perform: (CaveAreaAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs), modifier = modifier) {
        if (row.chipFeatures.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
            ) {
                row.chipFeatures.forEach { feature ->
                    FinderChip(
                        name = CaveAreasText.featureName(feature),
                        onClick = { perform(VolcanoFloorRow.action(feature)) },
                        modifier = Modifier.testTag(VolcanoTags.chip(row.floor, feature)),
                    )
                }
            }
        }
        if (row.resources.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            ) {
                row.resources.forEach { item ->
                    MinesItemIconButton(
                        name = item.name,
                        sprite = sprite(item.itemId, item.name),
                        onClick = { perform(CaveAreaAction(tr("Open %@", item.name), CaveAreaAction.Target.Item(item.itemId))) },
                        modifier = Modifier.testTag(VolcanoTags.icon(row.floor, item.itemId)),
                    )
                }
            }
        }
        if (row.monsters.isNotEmpty()) {
            if (row.monstersOpen) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                ) {
                    row.monsters.forEach { monster ->
                        MinesMonsterNameButton(
                            name = monster.name,
                            onClick = { perform(CaveAreaAction(trc("CaveGuideFeature", "Show %@", monster.name), CaveAreaAction.Target.Monster(monster.id))) },
                            modifier = Modifier.testTag(VolcanoTags.monster(row.floor, monster.id)),
                        )
                    }
                }
            } else {
                row.monstersText?.let {
                    Text(
                        it,
                        style = StardewTheme.textStyle(StardewTextRole.Body),
                        modifier = Modifier.fillMaxWidth().testTag(VolcanoTags.monstersText(row.floor)),
                    )
                }
            }
        }
    }
}
