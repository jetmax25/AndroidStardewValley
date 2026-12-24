package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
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
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingState
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowStat
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Cooking list (ASV-219), iOS `CookingListViewController` (`Packages/CookingFeature/Sources/CookingFeature/
 * CookingListViewController.swift:1-208` at `034ccf35`) over ASV-207's [CookingModel]: the bar "Cooking" with the farm
 * line, `Patterns/List`'s header ("Search dishes", "Sort & filter", the pill row Missing | All; Sort and Order in the
 * sheet), then one row per dish: box, sprite, name and the tags line gold / health / energy.
 *
 * The box cooks the dish in place ([CookingModel.toggle] on the current farm, `eventIds` / `legacyKey`). The row opens
 * the dish's item screen ([ChecklistsDependencies.openItem] with [Dish.itemId]), whose "Cooking details" leads to the
 * dish detail; every `Recipes.json` dish has an item, so iOS's no-item branch never runs here.
 *
 * With no farm yet the list shows its header and no rows: there is nowhere to store a dish.
 */
@Composable
fun CookingScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    // A new screen (back from a detail, another tab) reads the store again, so it shows what another copy saved.
    val player = rememberChecklistPlayer()
    val model = remember(deps.farmStore, deps.guideData, deps.listDisplayOptions, player) {
        CookingModel(deps.farmStore, deps.guideData, deps.listDisplayOptions, player)
    }
    // The farm the rows are read from and the box writes to.
    val farm by produceState<FarmState?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = FarmState(it) }
    }
    val current = farm?.farm
    // The rows and the graph their sprites come from arrive together, so a row never redraws its art.
    val loaded by produceState<Loaded?>(null, model, current) {
        value = null
        if (current != null) {
            val graph = deps.guideData.itemGraph()
            model.state(current).collect { state -> value = Loaded(state, graph) }
        }
    }
    val scope = rememberCoroutineScope()
    CookingList(
        state = loaded?.state,
        menu = model.menu,
        // The bar's farm line from the shell, in the first frame (BACKLOG 10.1.8, ASV-412).
        farmName = rememberShellFarmName(),
        coop = rememberCoopChrome(CoopScreen.COOKING),
        sprite = { dish -> CookingListMetric.sprite(dish, loaded?.graph) },
        // An edit leaving the page cannot cancel ([launchEdit]).
        onToggle = { dish -> current?.let { farm -> scope.launchEdit { model.toggle(farm, dish) } } },
        onOpen = { dish -> deps.openItem(dish.itemId) },
        modifier = modifier,
    )
}

/** One emission of the current farm: [farm] null when there is none. */
private class FarmState(val farm: StoredFarm?)

/** One read of the farm's cooked dishes and the menu's choices, with the item graph the rows' sprites come from. */
private class Loaded(val state: CookingState, val graph: ItemGraph)

/**
 * The list over [state] (null while it loads, or with no farm: the header without rows), under the bar title
 * "Cooking" with [farmName] under it (null draws no farm line) and the co-op player switcher [coop] (null on a
 * single-player farm, ASV-412). Split from [CookingScreen] so the list's rules can be
 * driven without a shell.
 *
 * The search text is held here and applied to [state]'s filtered, sorted dishes (iOS `applySearch`), so typing never
 * waits on the store. The menu's choices reach [state] through [CookingModel.state]; they are collected here too, so
 * the pills and the sheet's Order section redraw at once.
 */
@Composable
internal fun CookingList(
    state: CookingState?,
    menu: ListDisplayOptionsMenu,
    farmName: String?,
    sprite: (Dish) -> String?,
    onToggle: (Dish) -> Unit,
    onOpen: (Dish) -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    val options by menu.options.collectAsState()
    val layout = remember(menu, options) { menu.layout(CookingModel.PILL_SECTIONS) }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val rows = remember(state, search) { state?.recipes(search).orEmpty() }
    val emptyState = remember(state, search) { state?.emptyState(search) }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(CookingStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            StardewListScreen(
                placeholder = CookingStrings.SEARCH_PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout.changedCount,
                onOpenSheet = { sheetOpen = true },
                pills = layout.pillSections(),
                onSelectPill = { section, choice -> layout.select(section, choice) },
                emptyState = emptyState,
                onEmptyState = { empty ->
                    // iOS `didSelectRowAt` on the message: all done shows completed again; no matches clears the search.
                    when (empty) {
                        ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
                        ListEmptyState.NoMatches -> search = ""
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                stardewColumnItems(rows, "cooking", key = { "cooking.row.${it.id}" }) { dish, _ ->
                    StardewRow(
                        title = dish.name,
                        sprite = sprite(dish),
                        showsSprite = true,
                        isChecked = dish.isCompleted,
                        onToggle = { onToggle(dish) },
                        onOpen = { onOpen(dish) },
                        tags = CookingListMetric.figures(dish),
                        modifier = Modifier.testTag(CookingListMetric.ROW_TAG).stardewRowInset(),
                    )
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = CookingModel.PILL_SECTIONS)
    }
}

/** The list's fixed values. */
object CookingListMetric {
    /** Every dish row's test tag; its content description starts with the dish's name. */
    const val ROW_TAG: String = "cooking_list_row"

    /** The coin beside the price. iOS host's `StardewArt.gold` (`UIImage(named: "Gold")`). */
    const val GOLD_ART: String = "Gold"

    /** The red cross beside the health. iOS host's `StardewArt.health` (`UIImage(named: "Health")`). */
    const val HEALTH_ART: String = "Health"

    /** The green cross beside the energy. iOS host's `StardewArt.energy` (`UIImage(named: "Energy")`). */
    const val ENERGY_ART: String = "Energy"

    /**
     * Gold, health and energy, in the order the dish detail's stats show them, each named for TalkBack:
     * "35 gold, 22 health, 50 energy". iOS `CookingListViewController.figures(of:)`.
     */
    fun figures(dish: Dish): List<StardewRowStat> = listOf(
        StardewRowStat(GOLD_ART, dish.price.toString(), CookingStrings.gold(dish.price)),
        StardewRowStat(HEALTH_ART, dish.health.toString(), CookingStrings.health(dish.health)),
        StardewRowStat(ENERGY_ART, dish.energy.toString(), CookingStrings.energy(dish.energy)),
    )

    /**
     * A row's sprite (iOS host's `deps.sprite(itemID, name)`, `ItemSpriteLookup` in `AppShellDependencies.swift`): its
     * item's `Items.json` `spriteKey`; null (a blank, as iOS draws nothing) when the item has none or the graph is not
     * read. The name is a sprite key only for a row with no item id, which no dish is.
     */
    fun sprite(dish: Dish, graph: ItemGraph?): String? = itemSprite(dish.itemId, dish.name, graph)

    /**
     * [ItemSprite.of] (iOS `ItemSpriteLookup.sprite(id:name:)`), kept for the dish detail's callers and the list's own
     * [sprite] (`sprite(dish, graph)`), which calls it.
     */
    fun itemSprite(itemId: String?, name: String, graph: ItemGraph?): String? = ItemSprite.of(graph, itemId, name)
}
