package com.pickledgames.stardewvalleyguide.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.calendar.FestivalDetailModel
import com.pickledgames.stardewvalleyguide.calendar.FestivalDetailState
import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCheckbox
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The festival page's test tags (iOS accessibility identifiers). */
object FestivalDetailMetric {
    /** The scrolling content under the bar. */
    const val ROOT_TAG: String = "calendar.festival.detail"
    const val FACTS_TAG: String = "calendar.festival.facts"
    const val TIPS_TAG: String = "calendar.festival.tips"

    /** A control's hit target, at least 44 dp (iOS `CalendarMetric.target`). */
    val target = StardewNamedSize.Button.minimumHeight

    /** A chip's least width: the 44 dp text frame and 20 dp padding each side (iOS: 84 pt). */
    val chipMinimumWidth = target + 40.dp

    /** A chip's least height: the 44 dp text frame and 12 dp padding above and below (iOS: 68 pt). */
    val chipMinimumHeight = target + 24.dp

    /** A "Bring this" row (iOS `calendar.festival.bring.<id>`). */
    fun bringTag(rowId: String): String = "calendar.festival.bring.$rowId"

    /** A shop row (iOS `calendar.festival.stock.<index>`). */
    fun stockTag(index: Int): String = "calendar.festival.stock.$index"

    /** An item chip of a bring row (touch only: the row's custom actions are TalkBack's way to it). */
    fun chipTag(rowId: String, itemId: String): String = "calendar.festival.chip.$rowId.$itemId"
}

/**
 * A festival's page (ASV-508): iOS `FestivalDetailView` / `FestivalDetailContent` (`FestivalViews.swift:48-113` at
 * `034ccf35`) and `FestivalDetailHostingController` (`CalendarFeature.swift:214-238`) over ASV-503's
 * [FestivalDetailModel]. The bar is the festival's name with the farm line and no co-op chrome (a pushed page, LANES
 * rule 15); under it, scrolling, each part only when it has content: the facts in one card, "Bring this" and its rows,
 * the prize shop when the festival has one ([PrizeShopSection], ASV-509), "Shop" and its rows (each opens its item), and
 * "Tips" in one card. [prizeShopHave] is the prize shop's starting "I have N" (0 in the app; a golden starts at 100).
 *
 * Until the model has read the farm and its checks once, only the bar draws (LANES rule 6). A bring row's box is
 * [onToggle] (the route runs it through `launchEdit`, A13) and the page stays where it is (A12: iOS `toggle` reloads in
 * place). The scroll position is saved state (A13). The player's own scroll closes the keyboard of the prize shop's
 * field ([ClearFocusOnDrag]). No Report button: not a `ReportableScreen` on iOS.
 */
@Composable
fun FestivalDetailScreen(
    model: FestivalDetailModel,
    farmName: String?,
    onToggle: (rowId: String) -> Unit,
    modifier: Modifier = Modifier,
    prizeShopHave: Int = 0,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(model.festival.name, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            val state by model.state.collectAsState()
            val scroll = rememberScrollState()
            ClearFocusOnDrag(scroll)
            if (state.isLoaded) {
                FestivalDetailContent(
                    model,
                    state,
                    onToggle,
                    prizeShopHave,
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag(FestivalDetailMetric.ROOT_TAG)
                        .verticalScroll(scroll).clearOfAskBubble(),
                )
            }
        }
    }
}

/**
 * iOS `.scrollDismissesKeyboard(.immediately)` (`FestivalViews.swift:55`): the focus, and with it the keyboard, goes
 * as soon as the player starts to drag [scroll]. Only a finger's drag says so here: a scroll the app makes (the focused
 * field brought into view, a restored position) emits no [DragInteraction] (a nested-scroll connection would not do,
 * as Compose reports those scrolls as user input too), and a sideways drag inside the field is not the page's. What was
 * typed stays in the field.
 */
@Composable
private fun ClearFocusOnDrag(scroll: ScrollState) {
    val focus = LocalFocusManager.current
    LaunchedEffect(scroll, focus) {
        scroll.interactionSource.interactions.collect { if (it is DragInteraction.Start) focus.clearFocus() }
    }
}

/** Facts, "Bring this", the prize shop, the shop, then the tips (iOS `FestivalDetailContent`). */
@Composable
private fun FestivalDetailContent(
    model: FestivalDetailModel,
    state: FestivalDetailState,
    onToggle: (String) -> Unit,
    prizeShopHave: Int,
    modifier: Modifier,
) {
    val inset = StardewSpace.s
    Column(modifier) {
        StardewFactCard(
            state.facts,
            Modifier
                .padding(horizontal = inset, vertical = StardewSpace.m)
                .testTag(FestivalDetailMetric.FACTS_TAG),
        )
        if (state.bringRows.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(FestivalDetailModel.BRING_TITLE))
            Column(Modifier.padding(start = inset, end = inset, bottom = StardewSpace.m)) {
                state.bringRows.forEach { row ->
                    FestivalBringRow(row, onToggle = { onToggle(row.id) }, onOpen = { model.open(it.itemId) })
                }
            }
        }
        // The prize shop, between "Bring this" and "Shop" (iOS `FestivalViews.swift:87-89`); its rows open through
        // `model.openItem`.
        model.prizeShop?.let { shop -> PrizeShopSection(shop, initialHave = prizeShopHave) }
        if (model.stockRows.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(FestivalDetailModel.SHOP_TITLE))
            Column(Modifier.padding(start = inset, end = inset, bottom = StardewSpace.m)) {
                model.stockRows.forEach { row ->
                    StardewRow(
                        title = row.title,
                        subtitle = row.subtitle,
                        onOpen = { model.open(row.itemId) },
                        modifier = Modifier.testTag(FestivalDetailMetric.stockTag(row.id)),
                    )
                }
            }
        }
        if (model.tips.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(FestivalDetailModel.TIPS_TITLE))
            StardewFactCard(
                model.tips,
                Modifier
                    .padding(start = inset, end = inset, bottom = StardewSpace.m)
                    .testTag(FestivalDetailMetric.TIPS_TAG),
            )
        }
    }
}

/**
 * A "Bring this" row on the row's glass (iOS `FestivalBringRowView`): the box, the heading, its lines, then the item
 * chips wrapping in a [FlowRow]. One TalkBack stop named [FestivalDetailModel.BringRow.accessibilityLabel], "Done" /
 * "Not done", a button whose activation is the box; its custom actions "Mark done" / "Mark not done", then "Open <item>"
 * per chip in drawn order. The box and a tap anywhere on the row toggle it; a chip's tap opens its item.
 */
@Composable
internal fun FestivalBringRow(
    row: FestivalDetailModel.BringRow,
    onToggle: () -> Unit,
    onOpen: (FestivalDetailModel.ItemChip) -> Unit,
) {
    val colors = StardewTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = Modifier
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = FestivalDetailMetric.target)
            .background(colors.surfaceRow)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onToggle,
            )
            .testTag(FestivalDetailMetric.bringTag(row.id))
            .clearAndSetSemantics {
                contentDescription = row.accessibilityLabel
                stateDescription = if (row.isChecked) StardewComponentStrings.DONE else StardewComponentStrings.NOT_DONE
                role = Role.Button
                if (row.isChecked) selected = true
                onClick { onToggle(); true }
                val mark = if (row.isChecked) StardewComponentStrings.MARK_NOT_DONE else StardewComponentStrings.MARK_DONE
                customActions = listOf(CustomAccessibilityAction(mark) { onToggle(); true }) +
                    row.chips.map { chip -> CustomAccessibilityAction(chip.actionName) { onOpen(chip); true } }
            }
            .padding(StardewSpace.xs),
    ) {
        StardewCheckbox(label = row.title, isChecked = row.isChecked, onToggle = onToggle)
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            modifier = Modifier.weight(1f),
        ) {
            Text(row.title, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            row.lines.forEach { line ->
                Text(line, style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary))
            }
            if (row.chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                ) {
                    row.chips.forEach { chip ->
                        FestivalChip(chip.name, Modifier.testTag(FestivalDetailMetric.chipTag(row.id, chip.itemId))) {
                            onOpen(chip)
                        }
                    }
                }
            }
        }
    }
}

/**
 * An item chip (iOS `FestivalChip`): a Stardew button as wide as its name (never wider than its line, where the name
 * wraps); a tap opens the item. Its text sits in a frame at least 44 dp each way inside the button's 20 / 12 dp padding,
 * as iOS's `frame(minWidth: 44, minHeight: 44)` inside `.stardew`, so it is at least [FestivalDetailMetric.chipMinimumWidth]
 * by [FestivalDetailMetric.chipMinimumHeight]. Alone it is one TalkBack button named by its name.
 */
@Composable
internal fun FestivalChip(title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    StardewButton(
        title = title,
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minWidth = FestivalDetailMetric.chipMinimumWidth, minHeight = FestivalDetailMetric.chipMinimumHeight)
            .width(IntrinsicSize.Max),
    )
}

/**
 * Festival [festivalId]'s page on [tab] over the entry's [FestivalDetailHolder], or, for an id the tables do not hold,
 * the Festivals list in place (LANES rule 16; iOS falls back to the list for a stale search result,
 * `AppShellCoordinator.swift:2161-2167`). While the tables load nothing but the background draws (the bar names the
 * festival, unknown until then). A box runs [FestivalDetailModel.toggle] through `launchEdit` (A13). The item opener
 * (a chip, a shop row, and a prize row) pushes the item page on [tab]: set in a [DisposableEffect] and dropped,
 * by identity, on dispose (A22).
 */
@Composable
internal fun FestivalDetailDestination(deps: ExploreDependencies, tab: ShellTab, festivalId: String) {
    val player = rememberChecklistPlayer()
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "A festival's page needs a ViewModelStoreOwner" }
    val holder = remember(deps.guideData, deps.farmStore, player, festivalId, owner) {
        val factory = viewModelFactory {
            initializer { FestivalDetailHolder(deps.guideData, deps.farmStore, player, festivalId) }
        }
        ViewModelProvider.create(owner, factory)[FestivalDetailHolder.KEY, FestivalDetailHolder::class]
    }
    val page by holder.page.collectAsState()
    val loaded = page
    if (loaded == null) {
        Box(Modifier.fillMaxSize().stardewBackground())
        return
    }
    val model = loaded.detail
    if (model == null) {
        FestivalsListDestination(deps, tab)
        return
    }
    val openItem by rememberUpdatedState(deps.openItem)
    DisposableEffect(model) {
        val open: (String) -> Unit = { id -> openItem(id) }
        model.openItem = open
        onDispose { if (model.openItem === open) model.openItem = null }
    }
    val scope = rememberCoroutineScope()
    FestivalDetailScreen(
        model = model,
        farmName = rememberShellFarmName(),
        // A check-off: iOS counts it through its check-off wrapper (LANES rule 17).
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
    )
}

/** What a festival's page reads once the tables are loaded: its model, or null for an id the tables do not hold. */
internal class FestivalPage(val detail: FestivalDetailModel?)

/**
 * Where a festival's page keeps its [FestivalDetailModel] (A22): a [ViewModel] in the page's own back-stack entry, its
 * [viewModelScope] the model's scope, so a tab switch or Back from an item keeps the page. The model reads the current
 * farm and keys its checks on the farm id and the viewed player itself (A13, A20); [player] is built on the app's
 * `CoopPlayers`.
 */
internal class FestivalDetailHolder(
    guideData: GuideData,
    store: FarmStore,
    player: ChecklistPlayer,
    festivalId: String,
) : ViewModel() {
    /** Null while the tables load. */
    val page: StateFlow<FestivalPage?> = flow {
        val tables = FestivalTables.load(guideData)
        val graph = guideData.itemGraph()
        val detail = FestivalDetailModel.of(
            festivalId = festivalId,
            tables = tables,
            store = store,
            player = player,
            itemName = { graph.item(it)?.name },
            scope = viewModelScope,
        )
        emit(FestivalPage(detail))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "calendar/festival"
    }
}
