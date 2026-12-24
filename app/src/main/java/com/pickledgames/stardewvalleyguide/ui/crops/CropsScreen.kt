package com.pickledgames.stardewvalleyguide.ui.crops

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.crops.CropFigure
import com.pickledgames.stardewvalleyguide.crops.CropListRow
import com.pickledgames.stardewvalleyguide.crops.CropsListModel
import com.pickledgames.stardewvalleyguide.crops.CropsListState
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.FruitTreeListRow
import com.pickledgames.stardewvalleyguide.crops.fruitTrees
import com.pickledgames.stardewvalleyguide.crops.seedAssetName
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowStat
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/**
 * The Crops list (ASV-420), iOS `CropsListViewController` (`Packages/CropsFeature/Sources/CropsFeature/
 * CropsListViewController.swift` at `034ccf35`) over ASV-419's [CropsListModel]: the bar "Crops" with the farm line,
 * `Patterns/List`'s header ("Search crops", "Sort & filter", the Season pill row; Sort, Order and the crop toggles in
 * the sheet), then the crop rows (sprite, name and the figures line, no box: nothing here is checked off), the "Fruit
 * trees" plank and its rows, and last the "My plantings" row ("N growing", with a farm and not while searching).
 *
 * - A crop row opens the crop's item page on [tab] ([FarmDependencies.openItem]), whose "Crops details" opens the crop
 *   page. A fruit tree row opens the fruit's item page `fruitTree/{id}/item` on [tab] ([CropsRoutes.fruitItem], ASV-540),
 *   whose "Crops details" pushes the tree page `fruitTree/{id}`, as iOS opens the fruit's item with the tree as its
 *   domain detail (`CropsListViewController.swift:348-359`, `domainName: "Crops"`). "My plantings" pushes
 *   `crops/plantings` on [tab].
 * - The model lives in this screen's back-stack entry ([rememberCropsListSource], DECISIONS A18: an every-tab list
 *   holds its own per-entry source); its [CropsListModel.state] is collected once, by the holder.
 * - The season is session state: held in this screen's saved state with the farm season the model last followed, so a
 *   model rebuilt from saved state (process death) starts where it was and still follows a farm season that moved
 *   meanwhile (as `FishingScreen`). Sort and the toggles are saved under `crops`; each time the screen comes back into
 *   view it re-reads them ([ListDisplayOptionsMenu.reload], iOS `viewWillAppear`), as the list can be live on two tabs.
 * - While the tables load the list draws its header alone (LANES rule 6); a loaded list with nothing left draws
 *   "Nothing matches", whose tap clears the search, then, with the field empty, sets All seasons.
 * - Co-op (ASV-481, iOS `coopScoped(.crops, …)`, `AppShellCoordinator.swift:711`): on a farm with more than one player
 *   the bar carries the player switcher ([CoopScreen.CROPS]: `plantings` is shared, `professionToggles` a player's own).
 *   Only this root takes it; the crop page, the harvest calculator and My plantings carry no co-op item. The list's
 *   holder reads only shared plantings, so nothing here keys on a player.
 *
 * No Report button: iOS's Crops list is not a `ReportableScreen` (only the crop page reports, LANES rule 7).
 */
@Composable
fun CropsScreen(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    // The season choice ("all" or a season's raw value) and the farm season the model last followed; null before the
    // first model.
    var savedSeason by rememberSaveable { mutableStateOf<String?>(null) }
    var savedFarmSeason by rememberSaveable { mutableStateOf<String?>(null) }
    val source = rememberCropsListSource(deps, tab, savedSeason, savedFarmSeason)
    val loaded by source.loaded.collectAsState()
    val state by source.state.collectAsState()
    val model = loaded?.model
    if (model != null) {
        // iOS `viewWillAppear`: another tab's live Crops list may have saved newer choices.
        LifecycleResumeEffect(model) {
            model.menu.reload()
            onPauseOrDispose { }
        }
        val season by model.seasonFilter.collectAsState()
        val followed by model.farmSeason.collectAsState()
        SideEffect {
            savedSeason = CropsListMetric.seasonRaw(season)
            savedFarmSeason = followed.raw
        }
    }
    CropsList(
        state = state,
        menu = model?.menu,
        farmName = rememberShellFarmName(),
        coop = rememberCoopChrome(CoopScreen.CROPS),
        graph = loaded?.graph,
        onSearch = { text -> model?.search?.value = text },
        onAllSeasons = { model?.chooseSeason(null) },
        onOpenCrop = { row -> deps.openItem(row.itemId) },
        onOpenTree = { row -> deps.push(CropsRoutes.fruitItem(tab, row.tree.id)) },
        onOpenPlantings = { deps.push(CropsRoutes.plantings(tab)) },
        modifier = modifier,
    )
}

/**
 * The list under the bar: [state] null while it loads (the header alone), [menu] null until the model is built (the
 * header with no pills). The search text is held here and handed to the model through [onSearch]. [coop] is the bar's
 * co-op item (ASV-481: the switcher on a farm with more than one player, else null).
 */
@Composable
internal fun CropsList(
    state: CropsListState?,
    menu: ListDisplayOptionsMenu?,
    farmName: String?,
    graph: ItemGraph?,
    onSearch: (String) -> Unit,
    onAllSeasons: () -> Unit,
    onOpenCrop: (CropListRow) -> Unit,
    onOpenTree: (FruitTreeListRow) -> Unit,
    onOpenPlantings: () -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    SideEffect { onSearch(search) }
    val layout = menu?.let { rememberLayout(it) }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(CropsText.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            StardewListScreen(
                placeholder = CropsText.PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout?.changedCount ?: 0,
                onOpenSheet = { if (menu != null) sheetOpen = true },
                pills = layout?.pillSections().orEmpty(),
                onSelectPill = { section, choice -> layout?.select(section, choice) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (state == null) return@StardewListScreen
                // The empty row is drawn here, not by the list's own empty state, so "My plantings" stays under it as
                // on iOS (section 2 is independent of the empty state).
                val empty = state.emptyState
                if (empty != null) {
                    item(key = "crops.empty") {
                        StardewListEmptyState(
                            empty,
                            onClick = {
                                // iOS `didSelectRowAt` on the empty row: clear the search, else All seasons.
                                if (StardewListSearch(search).isActive) search = "" else onAllSeasons()
                            },
                        )
                    }
                } else {
                    stardewColumnItems(state.crops, "crops", key = { "crops.row.${it.crop.id}" }) { row, _ ->
                        StardewRow(
                            title = row.name,
                            sprite = ItemSprite.of(graph, row.itemId, row.name),
                            showsSprite = true,
                            tags = row.figures.map { CropsListMetric.stat(it, row.crop) },
                            onOpen = { onOpenCrop(row) },
                            modifier = Modifier.testTag(CropsListMetric.ROW_TAG).stardewRowInset(),
                        )
                    }
                    if (state.fruitTrees.isNotEmpty()) {
                        item(key = "crops.plank.fruitTrees") {
                            StardewPlank(
                                StardewPlankForm.Plain(CropsText.FRUIT_TREES_TITLE),
                                Modifier.testTag(CropsListMetric.PLANK_TAG),
                            )
                        }
                        stardewColumnItems(state.fruitTrees, "crops.trees", key = { "crops.tree.${it.tree.id}" }) { row, _ ->
                            StardewRow(
                                title = row.name,
                                sprite = ItemSprite.of(graph, row.tree.fruitItemId, row.name),
                                showsSprite = true,
                                tags = row.figures.map { CropsListMetric.stat(it, crop = null) },
                                onOpen = { onOpenTree(row) },
                                modifier = Modifier.testTag(CropsListMetric.TREE_TAG).stardewRowInset(),
                            )
                        }
                    }
                }
                if (state.showsPlantingsRow) {
                    item(key = "crops.plantings") {
                        StardewRow(
                            title = CropsText.MY_PLANTINGS_TITLE,
                            subtitle = state.growingText,
                            onOpen = onOpenPlantings,
                            modifier = Modifier.testTag(CropsListMetric.PLANTINGS_TAG).stardewRowInset(),
                        )
                    }
                }
            }
        }
    }
    if (sheetOpen && menu != null) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = CropsListModel.PILL_SECTIONS)
    }
}

/** [menu]'s pill and sheet split, redrawn on a saved choice and on the model's season or farm-day change. */
@Composable
private fun rememberLayout(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Layout {
    val options by menu.options.collectAsState()
    val revision by menu.revision.collectAsState()
    return remember(menu, options, revision, LocalConfiguration.current) { menu.layout(CropsListModel.PILL_SECTIONS) }
}

/** The list's fixed values. */
object CropsListMetric {
    /** Every crop row's test tag; its content description is the crop's spoken label ("Parsnip, Seeds 20 gold, …"). */
    const val ROW_TAG: String = "crops_list_row"

    /** Every fruit tree row's test tag. */
    const val TREE_TAG: String = "crops_fruit_tree_row"

    /** The "Fruit trees" plank's test tag. */
    const val PLANK_TAG: String = "crops_fruit_trees_plank"

    /** The "My plantings" row's test tag. */
    const val PLANTINGS_TAG: String = "crops_plantings_row"

    /** Gold beside the sell price, the gold per day and the sapling price (iOS `art.gold`). */
    const val GOLD_ART: String = "Gold"

    /** Legacy's calendar beside the days (iOS `daysIconName`, `Crops.storyboard`). */
    const val DAYS_ART: String = "calandar_icon"

    /** The saved-state word for "All seasons". */
    private const val ALL_SEASONS = "all"

    /**
     * [figure] as the row's tag (iOS `figures(of:)`): the seed's own art beside the seed price ([crop]'s
     * [seedAssetName]), gold beside a price, the calendar beside days, no icon for the seasons and the last safe day.
     */
    fun stat(figure: CropFigure, crop: CropRow?): StardewRowStat = StardewRowStat(
        icon = icon(figure.kind, crop),
        text = figure.text,
        spokenLabel = figure.accessibilityLabel,
    )

    /** The icon beside a figure of [kind]; [crop] is the row's crop (null for a fruit tree). */
    fun icon(kind: CropFigure.Kind, crop: CropRow?): String? = when (kind) {
        CropFigure.Kind.SEED_PRICE -> crop?.seedAssetName
        CropFigure.Kind.SELL_PRICE, CropFigure.Kind.GOLD_PER_DAY, CropFigure.Kind.SAPLING_PRICE -> GOLD_ART
        CropFigure.Kind.DAYS, CropFigure.Kind.DAYS_TO_MATURE -> DAYS_ART
        CropFigure.Kind.LAST_SAFE_DAY, CropFigure.Kind.SEASONS -> null
    }

    internal fun seasonRaw(season: Season?): String = season?.raw ?: ALL_SEASONS

    internal fun season(raw: String): Season? = if (raw == ALL_SEASONS) null else Season.fromRaw(raw)
}

/** The model with the item graph its rows' sprites come from, read together so a row never redraws its art. */
internal class CropsListLoaded(val model: CropsListModel, val graph: ItemGraph)

/**
 * Where a Crops list keeps its one [CropsListModel]: a [ViewModel] in the list's back-stack entry. It builds the model
 * once the tables are read, starting at [savedFarmSeason] (the farm season the screen's saved state last saw) or the
 * current farm's, and [savedSeason]'s choice; then collects [CropsListModel.state] once, for as long as the entry lives.
 * The model follows the current farm itself: its plantings source is keyed on the farm id (LANES rule 3).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class CropsListHolder(
    guideData: GuideData,
    store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
    savedSeason: String?,
    savedFarmSeason: String?,
) : ViewModel() {
    /** Null until the tables and the item graph are read. */
    val loaded: StateFlow<CropsListLoaded?> = flow {
        val farmSeason = savedFarmSeason?.let(Season::fromRaw)
            ?: store.currentFarm().first()?.context?.season
            ?: Season.SPRING
        val model = CropsListModel(
            crops = guideData.crops().rows,
            fruitTrees = guideData.fruitTrees().rows,
            store = store,
            displayOptions = displayOptions,
            farmSeason = farmSeason,
        )
        savedSeason?.let { model.chooseSeason(CropsListMetric.season(it)) }
        emit(CropsListLoaded(model, guideData.itemGraph()))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The model's one collection of [CropsListModel.state]; null while it loads. */
    val state: StateFlow<CropsListState?> = loaded
        .flatMapLatest { it?.model?.state() ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "crops/list"
    }
}

/**
 * The Crops list's [CropsListHolder], in the back-stack entry of [CropsRoutes.crops] on [tab] (the screen's own: DECISIONS
 * A18), or the screen's [LocalViewModelStoreOwner] outside the shell. The **holder itself** is remembered once per
 * screen, so a screen still recomposing while it fades out never reads a popped entry; [savedSeason] and
 * [savedFarmSeason] are read only when the holder is first made (a new entry, or one restored after process death).
 */
@Composable
internal fun rememberCropsListSource(
    deps: FarmDependencies,
    tab: ShellTab,
    savedSeason: String?,
    savedFarmSeason: String?,
): CropsListHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "The Crops list needs a ViewModelStoreOwner" }
    return remember(deps, local) {
        val owner = deps.backStackEntry(CropsRoutes.crops(tab)) ?: local
        val factory = viewModelFactory {
            initializer {
                CropsListHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions, savedSeason, savedFarmSeason)
            }
        }
        ViewModelProvider.create(owner, factory)[CropsListHolder.KEY, CropsListHolder::class]
    }
}
