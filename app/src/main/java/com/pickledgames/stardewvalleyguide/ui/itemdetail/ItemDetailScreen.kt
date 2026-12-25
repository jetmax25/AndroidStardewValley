package com.pickledgames.stardewvalleyguide.ui.itemdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackAlertHost
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailState
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.map.MapFocus
import com.pickledgames.stardewvalleyguide.map.MapPlaces
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.ProvideVillagerArt
import com.pickledgames.stardewvalleyguide.ui.villagers.rememberVillagerArt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The item screen's tags, for tests. */
object ItemDetailTags {
    /** The screen's scrolling column. */
    const val SCREEN: String = "item_detail"

    /** The "Add to to-do" / "Added" button. iOS: `item_add_to_todo`. */
    const val ADD_TO_TODO: String = "item_add_to_todo"

    /** The "Show on map" button (ASV-524). */
    const val SHOW_ON_MAP: String = "item_show_on_map"
}

/**
 * The universal item detail for [itemId] (ASV-131), wired from the shell: the tables and the farm
 * from [LocalShellEnvironment], one [ItemDetailViewModel] per back-stack entry, "Report incorrect
 * info" through the environment's feedback composer. [onOpenItem] pushes another item on the same tab;
 * [onOpenVillager] gets a "Loved by" tile's villager name and pushes that villager on the same tab;
 * [onOpenDomain] gets the domain button's title ("Fishing details") and opens that domain's screen.
 * [domainName], when set, names the domain button over the item's own (iOS `itemOpener(on:domainName:)`'s caller-given
 * detail: Crops' fruit tree, "Crops details", ASV-540) and is part of the view model's key.
 *
 * [onShowOnMap], when set, is the item's "Show on map" (ASV-524): the item's forage pin ([MapPlaces.forageMapFocus]) is
 * read once per item and current farm id (A13), and with one the page draws "Show on map", whose tap gives that focus;
 * with no pin, or while it is read, none. Null: no button (iOS `ItemDetailFeatureDependencies.showOnMap` nil).
 *
 * iOS source (`034ccf35`): `AppShellCoordinator.swift:2426-2465` (`makeItemScreen`; `:2456-2462`, `forageMapFocus`),
 * `:2349-2376` (`itemOpener`, `openFindingDetail`).
 */
@Composable
fun ItemDetailScreen(
    itemId: String,
    onOpenItem: (String) -> Unit,
    onOpenDomain: (String) -> Unit,
    onOpenVillager: (String) -> Unit,
    modifier: Modifier = Modifier,
    domainName: String? = null,
    onShowOnMap: ((MapFocus) -> Unit)? = null,
) {
    val environment = LocalShellEnvironment.current
    val key = if (domainName == null) "item/$itemId" else "item/$itemId/domain/$domainName"
    val viewModel = viewModel(key = key) {
        ItemDetailViewModel(
            itemId, environment.guideData, environment.farmStore, ChecklistPlayer(environment.coop), domainName,
        )
    }
    val mapFocus = rememberForageMapFocus(key, itemId, enabled = onShowOnMap != null)
    ItemDetailScreen(
        viewModel,
        environment.feedback,
        onOpenItem,
        modifier,
        onOpenDomain,
        onOpenVillager,
        mapFocus = mapFocus,
        onShowOnMap = onShowOnMap ?: {},
    )
}

/**
 * Item [itemId]'s forage pin on the current farm (iOS `forageMapFocus(itemID:)`, read when `makeItemScreen` builds the
 * page), held by the page's own back-stack entry ([ForageFocusHolder], DECISIONS A22) under [pageKey]: read once per
 * farm id (A13), so a day or season change keeps it, and so does coming back from the Map or another tab; a farm
 * switch reads it again. Null while it is read, with no pin, or when not [enabled] (no holder is made then).
 */
@Composable
private fun rememberForageMapFocus(pageKey: String, itemId: String, enabled: Boolean): MapFocus? {
    if (!enabled) return null
    val environment = LocalShellEnvironment.current
    val holder = viewModel(key = "$pageKey/mapFocus") {
        val places = MapPlaces(environment.guideData, environment.farmStore, ChecklistPlayer(environment.coop))
        ForageFocusHolder(places, environment.farmStore, itemId)
    }
    val focus by holder.focus.collectAsState()
    return focus
}

/** The item page's forage pin ([rememberForageMapFocus]), read in the holder's `viewModelScope` per current farm id. */
internal class ForageFocusHolder(places: MapPlaces, farmStore: FarmStore, itemId: String) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val focus: StateFlow<MapFocus?> = farmStore.currentFarm().map { it?.id }.distinctUntilChanged()
        .transformLatest {
            emit(null)
            emit(places.forageMapFocus(itemId))
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/**
 * The item screen over [viewModel]. The season and "Your status" follow the farm while the screen is
 * shown (iOS re-reads on every appearance: `ItemDetailFeature.swift:84-122`); a status row's tap
 * toggles it through the view model. The report reads the screen's context when tapped and sends it
 * as a data-issue email through [feedback], whose "Email Not Available" alert this screen hosts.
 * "Loved by" tiles open their villager through [onOpenVillager]; linked "Needed for" rows open their
 * item through [onOpenItem] (ASV-132). "Add to to-do" (ASV-430) writes through [launchEdit], so leaving the
 * page cannot drop the add; every tap reaches the store, which dedupes under its lock. With a [mapFocus], "Show on
 * map" is drawn and its tap gives that focus to [onShowOnMap] (ASV-524, iOS `ItemDetailViewModel.showOnMap`).
 */
@Composable
fun ItemDetailScreen(
    viewModel: ItemDetailViewModel,
    feedback: FeedbackComposer,
    onOpenItem: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDomain: (String) -> Unit = {},
    onOpenVillager: (String) -> Unit = {},
    mapFocus: MapFocus? = null,
    onShowOnMap: (MapFocus) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    ItemDetailContent(
        state = state,
        onShowAllSeasons = viewModel::setShowAllSeasons,
        onOpenItem = onOpenItem,
        onReport = { feedback.present(FeedbackKind.DATA_ISSUE, viewModel.state.value.reportContext) },
        modifier = modifier,
        onOpenDomain = onOpenDomain,
        // ASV-410 (iOS `villagerPortrait`): a pack villager's tile draws its initials avatar. Every name comes from the
        // merged gift tastes, so each is a villager `GuideData.villagers()` lists.
        lovedBy = { ProvideVillagerArt(rememberVillagerArt(state.lovedBy)) { ItemLovedBy(state.lovedBy, onOpenVillager) } },
        neededFor = { ItemNeededFor(state.neededFor, onOpenItem) },
        status = { ItemStatusSection(state.status, viewModel::toggle) },
        onAddToTodo = { scope.launchEdit { viewModel.addToTodo() } },
        onShowOnMap = mapFocus?.let { focus -> { onShowOnMap(focus) } },
    )
    FeedbackAlertHost(feedback)
}

/**
 * The item screen's drawing (iOS `ItemDetailView`), on the Stardew backdrop, scrolling: the framed
 * sprite with the name and the category, the sell prices, "How to get it now", then the [lovedBy],
 * [neededFor] and [status] sections (ASV-132, ASV-133) and the button column: "Add to to-do"
 * ([ItemDetailState.addToTodoTitle], tapped through [onAddToTodo]) beside the domain button
 * ([ItemDetailState.domainDetailTitle], whose title [onOpenDomain] gets) on one line, stacked at the
 * accessibility text sizes, then "Report incorrect info". With [onShowOnMap] set, "Show on map" (ASV-524) sits as
 * iOS's: with a domain button, alone on its own line above that pair; with none, in the domain button's place beside
 * "Add to to-do". An id with no item shows the header with a blank frame and the centred row
 * "This item isn't in the guide.". Nothing but the backdrop until the tables are read.
 *
 * The backdrop fills the whole destination, under the status bar, as iOS's ignores the safe area; the
 * content is inset from the status bar and scrolls over a backdrop that stays put.
 *
 * iOS source (`034ccf35`): `ItemDetailView.swift:25-97`, `:149-203` (`buttons`, `pairedWithTodo`).
 */
@Composable
fun ItemDetailContent(
    state: ItemDetailState,
    onShowAllSeasons: (Boolean) -> Unit,
    onOpenItem: (String) -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDomain: (String) -> Unit = {},
    lovedBy: @Composable ColumnScope.() -> Unit = {},
    neededFor: @Composable ColumnScope.() -> Unit = {},
    status: @Composable ColumnScope.() -> Unit = {},
    onAddToTodo: () -> Unit = {},
    onShowOnMap: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState()).clearOfAskBubble()
                .testTag(ItemDetailTags.SCREEN),
        ) {
            if (!state.loaded) return@Column
            if (state.item == null) {
                StardewDetailHeader(name = state.title, art = StardewDetailArt.Sprite(null))
                ItemDetailRows { StardewCenteredRow(ItemDetailStrings.NOT_IN_GUIDE) }
                return@Column
            }
            StardewDetailHeader(name = state.title, art = StardewDetailArt.Sprite(state.spriteKey), line = state.category)
            ItemDetailRows { SellPrices(state.sellPrices, state.sellPriceMissingMessage) }
            ItemSources(state, onShowAllSeasons, onOpenItem)
            lovedBy()
            neededFor()
            status()
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
                modifier = Modifier.padding(horizontal = ItemDetailMetric.rowInset, vertical = StardewSpace.m),
            ) {
                val showOnMap: (@Composable (Modifier) -> Unit)? = onShowOnMap?.let { onClick ->
                    { modifier ->
                        StardewButton(
                            ItemDetailStrings.SHOW_ON_MAP,
                            onClick = onClick,
                            modifier = modifier.testTag(ItemDetailTags.SHOW_ON_MAP),
                        )
                    }
                }
                val domainTitle = state.domainDetailTitle
                if (domainTitle != null) {
                    showOnMap?.invoke(Modifier.fillMaxWidth())
                    PairedWithTodo(state.addToTodoTitle, onAddToTodo) { modifier ->
                        StardewButton(
                            ItemDetailStrings.domainLabel(domainTitle),
                            onClick = { onOpenDomain(domainTitle) },
                            modifier = modifier,
                        )
                    }
                } else {
                    PairedWithTodo(state.addToTodoTitle, onAddToTodo, showOnMap)
                }
                StardewButton(ItemDetailStrings.REPORT_INCORRECT_INFO, onClick = onReport)
            }
        }
    }
}

/**
 * "Add to to-do" ([todoTitle], when shown) at its own width beside [other] (the domain button or, with none, "Show on
 * map"; when shown), which takes the rest of the line, so the longer domain title keeps one line. Alone, "Add to
 * to-do" sits centred at its own width and [other] fills the line, as before ASV-430. At the accessibility text sizes
 * the two stack, each the column's width. Nothing (no line, no gap) when neither shows. iOS:
 * `ItemDetailView.pairedWithTodo`.
 */
@Composable
private fun PairedWithTodo(
    todoTitle: String?,
    onAddToTodo: () -> Unit,
    other: (@Composable (Modifier) -> Unit)?,
) {
    if (todoTitle == null && other == null) return
    val todo: @Composable (Modifier) -> Unit = { modifier ->
        todoTitle?.let { StardewButton(it, onClick = onAddToTodo, modifier = modifier.testTag(ItemDetailTags.ADD_TO_TODO)) }
    }
    if (isAccessibilityTextSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.m)) {
            todo(Modifier)
            other?.invoke(Modifier)
        }
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.m, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) {
        todo(Modifier.width(IntrinsicSize.Max))
        other?.invoke(Modifier.weight(1f))
    }
}

/** The item screen's metrics. iOS: `ItemDetailMetric`. */
internal object ItemDetailMetric {
    /** Rows sit inset on the art, as a row's glass sits in its list, and Today's rows. iOS: `ItemDetailMetric.rowInset`. */
    val rowInset = StardewSpace.s
}

/** A section's rows, inset on the art. iOS: `ItemDetailView.rows`. */
@Composable
internal fun ItemDetailRows(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .padding(horizontal = ItemDetailMetric.rowInset)
            .padding(bottom = StardewSpace.m),
        content = content,
    )
}
