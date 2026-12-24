package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleShoppingList
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleShoppingListBuilder
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingLine
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingList
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingSection
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingSectionKind
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeaderFooter
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * "What can I fill this season" (ASV-214), iOS `CommunityCenterShoppingListViewController` (`Packages/
 * CommunityCenterFeature/Sources/CommunityCenterFeature/CommunityCenterShoppingListViewController.swift:1-163` at
 * `034ccf35`), pushed from the Community Center list's shopping row with the list's farm line
 * (`CommunityCenterListViewController.swift:152-159`). ASV-204's [BundleShoppingList] over the current farm's rooms
 * (ASV-201's [CommunityCenterRooms]) as of the farm's season.
 *
 * - `Patterns/List`'s header ("Search items", "Sort & filter" with Sort alone, no pills).
 * - A `Plain` plank per in-season group (Forage, Crops, Fish, Other), then "Out of season", whose first row shows or
 *   hides its lines; collapsed on a new screen.
 * - A line: the item's sprite, "Name ×N", and its details under it. It opens its item on this tab
 *   ([ChecklistsDependencies.openItem]); a quality line opens its base item; a line with no item (money) has no tap.
 * - With nothing to fill in season, the note header ("Nothing left to fill this season", or "Every open bundle is
 *   filled").
 *
 * Progress is read through Flows, and the season from the current farm, so a check-off made on the bundle or item
 * screen or a season changed in Farm Settings shows on return (iOS re-reads in `viewWillAppear`). The rooms load keyed
 * on the farm's id and its Remixed setting (the Community Center list also keys on the farm's route, as a Joja farm
 * loads no rooms there; this screen has no Joja branch). With no farm yet the screen shows its header only.
 */
@Composable
fun ShoppingListScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val cc = remember(deps.farmStore, deps.guideData) { CommunityCenterRooms(deps.farmStore, deps.guideData) }
    val farm by produceState<ShoppingFarm?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = ShoppingFarm(it) }
    }
    val current = farm?.farm
    val remixed = current?.context?.remixedBundles == true
    // The rooms, the builder and the graph the sprites come from arrive together, keyed on the farm's id and its
    // Remixed setting (the rooms differ with it); a day or season change on the same farm keeps them (the season is
    // applied below).
    val loaded by produceState<ShoppingLoaded?>(null, cc, current?.id, remixed) {
        value = null
        val shown = current ?: return@produceState
        val graph = deps.guideData.itemGraph()
        val builder = BundleShoppingListBuilder.of(deps.guideData)
        cc.rooms(shown).collect { rooms -> value = ShoppingLoaded(rooms, builder, graph) }
    }
    val season = current?.context?.season ?: Season.SPRING
    val shown = loaded
    val list = remember(shown, season) { shown?.let { it.builder.build(it.rooms, season) } }
    ShoppingListContent(
        list = list,
        store = deps.listDisplayOptions,
        // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
        farmName = rememberShellFarmName(),
        sprite = { line -> ShoppingListMetric.sprite(line, shown?.graph) },
        onOpen = { itemId -> deps.openItem(itemId) },
        modifier = modifier,
    )
}

/** One emission of the current farm: [farm] null when there is none. */
private class ShoppingFarm(val farm: StoredFarm?)

/** One read of the farm's rooms, with the shopping list's builder and the item graph the sprites are looked up in. */
private class ShoppingLoaded(val rooms: List<CcRoom>, val builder: BundleShoppingListBuilder, val graph: ItemGraph)

/**
 * The shopping list's drawing over [list] (null while it loads, or with no farm: the header without rows), under the
 * bar title "What can I fill this season" with [farmName] under it (null draws no farm line). Split from
 * [ShoppingListScreen] so its rules can be driven without a shell.
 *
 * The search text, the sheet's state and whether "Out of season" is open are held in the screen's saved state; the
 * Sort choice is the list's saved option ([BundleShoppingList.LIST_ID]). A search that matches nothing shows the
 * "No matches" row, whose tap clears the search (iOS `showsNoResults`, `didSelectRowAt`).
 */
@Composable
internal fun ShoppingListContent(
    list: ShoppingList?,
    store: ListDisplayOptionsStore,
    farmName: String?,
    sprite: (ShoppingLine) -> String?,
    onOpen: (itemId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember { BundleShoppingList() }
    val menu = remember(model, store) { model.menu(store) }
    val options by menu.options.collectAsState()
    val layout = remember(menu, options) { menu.layout() }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var showsOutOfSeason by rememberSaveable { mutableStateOf(false) }
    val sections = remember(list, options, search, showsOutOfSeason) {
        model.apply(options)
        list?.let { model.sections(it, search, showsOutOfSeason = showsOutOfSeason) }.orEmpty()
    }
    val noMatches = list != null && sections.isEmpty() && StardewListSearch(search).isActive

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                CommunityCenterStrings.SHOPPING_TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            StardewListScreen(
                placeholder = CommunityCenterStrings.SHOPPING_SEARCH_PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout.changedCount,
                onOpenSheet = { sheetOpen = true },
                emptyState = if (noMatches) ListEmptyState.NoMatches else null,
                onEmptyState = { search = "" },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                sections.forEach { section ->
                    shoppingSection(section, model, sprite, onOpen, showsOutOfSeason) {
                        showsOutOfSeason = !showsOutOfSeason
                    }
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false })
    }
}

/** One section: its plank (or the note header), the out-of-season toggle row, then its lines. */
private fun LazyListScope.shoppingSection(
    section: ShoppingSection,
    model: BundleShoppingList,
    sprite: (ShoppingLine) -> String?,
    onOpen: (itemId: String) -> Unit,
    showsOutOfSeason: Boolean,
    onToggleOutOfSeason: () -> Unit,
) {
    val key = when (val kind = section.kind) {
        is ShoppingSectionKind.Group -> "group.${kind.group.name}"
        is ShoppingSectionKind.OutOfSeason -> "outOfSeason"
        ShoppingSectionKind.Note -> "note"
    }
    when (val kind = section.kind) {
        ShoppingSectionKind.Note -> {
            item(key = "cc.shopping.$key") {
                StardewHeaderFooter(
                    section.title,
                    style = StardewTextStyle.Subheadline,
                    inset = false,
                    modifier = Modifier.testTag(ShoppingListMetric.NOTE_TAG),
                )
            }
            return
        }
        is ShoppingSectionKind.OutOfSeason -> {
            stickyHeader(key = "cc.shopping.plank.$key") { StardewPlank(StardewPlankForm.Plain(section.title)) }
            item(key = "cc.shopping.toggle") {
                // iOS: a centred row with the in-place accessory; its tap shows or hides the lines.
                StardewCenteredRow(
                    model.outOfSeasonToggleTitle(kind.count, showsOutOfSeason),
                    Modifier
                        .stardewRowInset()
                        .testTag(ShoppingListMetric.TOGGLE_TAG)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onToggleOutOfSeason,
                        ),
                )
            }
        }
        is ShoppingSectionKind.Group -> {
            stickyHeader(key = "cc.shopping.plank.$key") { StardewPlank(StardewPlankForm.Plain(section.title)) }
        }
    }
    stardewColumnItems(section.lines, "cc.shopping.$key", key = { "cc.shopping.line.$key.${it.id}" }) { line, _ ->
        val itemId = line.itemId
        StardewRow(
            title = model.title(line),
            subtitle = model.details(line),
            sprite = sprite(line),
            showsSprite = true,
            accessory = if (itemId != null) StardewRowAccessory.Opens else StardewRowAccessory.None,
            onOpen = itemId?.let { id -> { onOpen(id) } },
            modifier = Modifier.testTag(ShoppingListMetric.LINE_TAG).stardewRowInset(),
        )
    }
}

/** The shopping list's fixed values. */
object ShoppingListMetric {
    /** Every line's test tag; its content description is "<title>, <details>". */
    const val LINE_TAG: String = "cc_shopping_line"

    /** The out-of-season toggle row's test tag. */
    const val TOGGLE_TAG: String = "cc_shopping_toggle"

    /** The note header's test tag. */
    const val NOTE_TAG: String = "cc_shopping_note"

    /**
     * A line's sprite (iOS `ShoppingLine.sprite(_:)`, as the bundle rows draw it): a money line ("2,500g") draws the
     * gold coin; any other line goes through [ItemSprite.of]: an item its `Items.json` `spriteKey` through [graph], null
     * (the blank frame) when the item has none or while [graph] is loading; with no item, the line's name. One guard
     * stays beside [ItemSprite.of], which would answer the name: a line with no item id draws null while [graph] loads.
     */
    fun sprite(line: ShoppingLine, graph: ItemGraph?): String? {
        if (CommunityCenterListMetric.isMoneyName(line.name)) return CommunityCenterListMetric.GOLD_ART
        if (line.itemId == null && graph == null) return null
        return ItemSprite.of(graph, line.itemId, line.name)
    }
}
