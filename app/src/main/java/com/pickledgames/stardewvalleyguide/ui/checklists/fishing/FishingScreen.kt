package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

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
import androidx.compose.runtime.SideEffect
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
import com.pickledgames.stardewvalleyguide.checklists.fishing.Fish
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishFilterChoices
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Fishing list (ASV-217), iOS `FishingListViewController` (`Packages/FishingFeature/Sources/FishingFeature/
 * FishingListViewController.swift:1-260` at `034ccf35`) over ASV-206's [FishingModel]: the bar "Fishing" with the farm
 * line, `Patterns/List`'s header ("Search fish", "Sort & filter", the pill rows Season then Missing | All), then one row
 * per shown fish (box, sprite, name; no seasons line). The sheet holds Sort, Location, Weather (with the Sunny and
 * Rainy art) and Time of day, each with its default marked.
 *
 * - The box checks the fish off in place ([FishingModel.toggle] on the current farm, the `fish` row of the player viewed
 *   when it runs). On a co-op farm the bar carries the player switcher (ASV-412); the rows re-key on a switch.
 * - The row opens the item screen ([ChecklistsDependencies.openItem], whose "Fishing details" button leads to the fish
 *   detail) when the item graph has the fish's item, else the fish detail `fish/{id}` on [tab].
 * - The season starts at the farm's and follows it ([FishingModel.followFarmSeason] on every season the farm emits).
 *   The season choice is held in this screen's saved state, so it lasts while the screen stays on the back stack (Back
 *   from a fish, a tab switch); a list opened fresh starts at the farm's season again. Location, Weather and Time of
 *   day are saved with the list's options (`fishing`).
 * - "Nothing matches" clears the search first, then, with the field empty, every filter, to All seasons
 *   ([FishingModel.clearFilters]).
 *
 * With no farm yet the screen shows its bar and no list: there is nowhere to store a catch.
 */
@Composable
fun FishingScreen(deps: ChecklistsDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    // The farm the rows are read from and the box writes to.
    val farm by produceState<FarmState?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = FarmState(it) }
    }
    val current = farm?.farm
    // The rows and the graph their sprites come from arrive together, so a row never redraws its art.
    val tables by produceState<Tables?>(null, deps.guideData) {
        value = Tables(deps.guideData.fish().rows, deps.guideData.itemGraph())
    }
    // The season choice: "all" for All seasons, a season's raw value, or null before the first model. The farm season
    // the model last followed is kept with it, so a farm season that changed while this screen was hidden still moves
    // the choice when it comes back (iOS `viewWillAppear` → `followFarmSeason`).
    var savedSeason by rememberSaveable { mutableStateOf<String?>(null) }
    var savedFarmSeason by rememberSaveable { mutableStateOf<String?>(null) }
    val loadedTables = tables
    val hasFarm = current != null
    val player = rememberChecklistPlayer()
    val model = remember(loadedTables, hasFarm, deps.farmStore, deps.listDisplayOptions, player) {
        val rows = loadedTables?.rows
        val farmSeason = current?.context?.season
        if (rows == null || farmSeason == null) {
            null
        } else {
            FishingModel(
                rows = rows,
                store = deps.farmStore,
                displayOptions = deps.listDisplayOptions,
                farmSeason = savedFarmSeason?.let(Season::fromRaw) ?: farmSeason,
                player = player,
            ).also { model -> savedSeason?.let { model.chooseSeason(FishingListMetric.season(it)) } }
        }
    }
    val farmSeason = current?.context?.season
    LaunchedEffect(model, farmSeason) {
        if (model != null && farmSeason != null) model.followFarmSeason(farmSeason)
    }
    // The bar's farm line from the shell, in the first frame (BACKLOG 10.1.8, ASV-412).
    val farmName = rememberShellFarmName()
    val coop = rememberCoopChrome(CoopScreen.FISHING)

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(FishingStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            if (model != null && current != null && loadedTables != null) {
                FishingList(
                    model = model,
                    farmId = current.id,
                    graph = loadedTables.graph,
                    onSeasonChoice = { season, followed ->
                        savedSeason = FishingListMetric.seasonRaw(season)
                        savedFarmSeason = followed.raw
                    },
                    onOpen = { fish ->
                        if (loadedTables.graph.item(fish.itemId) != null) {
                            deps.openItem(fish.itemId)
                        } else {
                            deps.push(FishingRoutes.fish(tab, fish.id))
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** One emission of the current farm: [farm] null when there is none. */
private class FarmState(val farm: StoredFarm?)

/** `Fish.json`'s rows with the item graph their sprites and items are looked up in. */
private class Tables(val rows: List<FishRow>, val graph: ItemGraph)

/**
 * The list under the bar, over [model] on farm [farmId]. The catches reload only when the farm's id changes, so a day
 * or season change on the same farm keeps the rows. [onSeasonChoice] hears every season choice with the farm season the
 * model last followed, for the screen's saved state.
 */
@Composable
private fun FishingList(
    model: FishingModel,
    farmId: Long,
    graph: ItemGraph,
    onSeasonChoice: (season: Season?, followed: Season) -> Unit,
    onOpen: (Fish) -> Unit,
    modifier: Modifier = Modifier,
) {
    val caught by produceState<Set<String>?>(null, model, farmId) {
        value = null
        model.caught(farmId).collect { value = it }
    }
    val menu = model.menu
    val options by menu.options.collectAsState()
    val season by model.seasonFilter.collectAsState()
    val followed by model.farmSeason.collectAsState()
    SideEffect { onSeasonChoice(season, followed) }
    val layout = remember(options, season, followed) { menu.layout(FishingModel.PILL_SECTIONS) }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val state = remember(caught, options, season, search) {
        caught?.let { FishingModel.state(model.allFish(it), options, FishFilterChoices.of(options, season), search) }
    }
    val scope = rememberCoroutineScope()

    StardewListScreen(
        placeholder = FishingStrings.SEARCH_PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        pills = layout.pillSections(),
        onSelectPill = { section, choice -> layout.select(section, choice) },
        emptyState = state?.emptyState,
        onEmptyState = { empty ->
            // iOS `perform(_:)`: show completed; or clear the search, then, with it empty, the filters.
            when {
                empty == ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
                search.isNotEmpty() -> search = ""
                else -> model.clearFilters()
            }
        },
        modifier = modifier,
    ) {
        stardewColumnItems(state?.fish.orEmpty(), "fishing", key = { "fishing.row.${it.id}" }) { fish, _ ->
            StardewRow(
                title = fish.name,
                sprite = FishingListMetric.sprite(fish, graph),
                showsSprite = true,
                isChecked = fish.isCompleted,
                // An edit leaving the page cannot cancel ([launchEdit]).
                onToggle = { scope.launchEdit { model.toggle(farmId, fish.id) } },
                onOpen = { onOpen(fish) },
                modifier = Modifier.testTag(FishingListMetric.ROW_TAG).stardewRowInset(),
            )
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = FishingModel.PILL_SECTIONS)
    }
}

/** The list's fixed values. */
object FishingListMetric {
    /** Every fish row's test tag; its content description is the fish's name. */
    const val ROW_TAG: String = "fishing_list_row"

    /** The saved-state word for "All seasons". */
    private const val ALL_SEASONS = "all"

    /**
     * A row's sprite (iOS `deps.sprite(fish.itemID, fish.name)`): the item's `Items.json` `spriteKey` through [graph]
     * when the graph has the item (null, the blank frame, when that item has none), else the fish's name.
     */
    fun sprite(fish: Fish, graph: ItemGraph): String? {
        val item = graph.item(fish.itemId) ?: return fish.name
        return item.spriteKey
    }

    internal fun seasonRaw(season: Season?): String = season?.raw ?: ALL_SEASONS

    internal fun season(raw: String): Season? = if (raw == ALL_SEASONS) null else Season.fromRaw(raw)
}
