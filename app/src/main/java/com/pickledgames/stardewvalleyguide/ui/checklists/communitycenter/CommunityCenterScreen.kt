package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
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
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcBundle
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcChangeOption
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcItem
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterJoja
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterListModel
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.JojaSnapshot
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewColumnsLazyColumn
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeaderFooter
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberLateRowsScrollState
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Community Center list (ASV-211), iOS `CommunityCenterListViewController` (`Packages/CommunityCenterFeature/
 * Sources/CommunityCenterFeature/CommunityCenterListViewController.swift:1-431` at `034ccf35`) over ASV-201's
 * [CommunityCenterRooms] and ASV-202's [CommunityCenterListModel]: the bar "Community Center" with the farm line, the
 * row "What can I fill this season" over `Patterns/List`'s header ("Search bundle items", "Sort & filter", the pill
 * rows Season then Missing | All; Sort in the sheet), then on a Remixed farm the line "Remixed bundles — change in Farm
 * Settings", then one section per bundle: its progress plank (name, `n / needed`), on a Remixed slot with options a
 * "Change" button under it, its rows (box, sprite, `displayLabel`), and under a bundle that lists more items than the
 * game draws the footer "The game uses N of these".
 *
 * - The box checks the item off in place ([CommunityCenterRooms.toggle] on the current farm).
 * - The row opens its bundle, `bundle/{name}` on [tab] (iOS SVG-174).
 * - "Change" saves the slot's new bundle ([CommunityCenterRooms.choose]); no check-off changes.
 * - Progress is read through Flows, so a check-off made on another screen shows on return.
 *
 * With the farm on the Joja route ([CommunityCenterJoja.isActive], set in Farm Settings) the screen is the Joja
 * checklist instead ([JojaChecklist], ASV-213; iOS SVG-207: this screen in another state). The route is read through
 * the farm's Flow, so switching it redraws the other state; neither side's check-offs change.
 *
 * Until the farm store first answers, the screen draws only its bar (the route decides which header follows). With no
 * farm yet the screen shows its header and no rows: there is nowhere to store a check-off. The shopping row opens
 * [ShoppingListScreen] (ASV-214) on [tab] (ASV-443).
 */
@Composable
fun CommunityCenterScreen(deps: ChecklistsDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val cc = remember(deps.farmStore, deps.guideData) { CommunityCenterRooms(deps.farmStore, deps.guideData) }
    val joja = remember(deps.farmStore, deps.guideData) { CommunityCenterJoja(deps.farmStore, deps.guideData) }
    // The farm the rooms are read from; the bar's farm line is the shell's (BACKLOG 10.1.8, ASV-412).
    val farm by produceState<FarmState?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = FarmState(it) }
    }
    val current = farm?.farm
    val remixed = current?.context?.remixedBundles == true
    val showsJoja = current?.let { joja.isActive(it) } == true
    // Keyed on the farm's id, its Remixed setting ([CommunityCenterRooms] snapshots that setting) and its route (a
    // Joja-route farm loads no rooms): a day or season change on the same farm keeps the list. The rows, their slots'
    // menus and the graph their sprites come from arrive together, so a row never redraws its art.
    val loaded by produceState<Loaded?>(null, cc, current?.id, remixed, showsJoja) {
        value = null
        val shown = current?.takeUnless { showsJoja } ?: return@produceState
        val graph = deps.guideData.itemGraph()
        // Remixed needs the setting and a non-empty slot table: with no slots the rooms are the standard set (iOS
        // `CommunityCenterViewModel.swift:46-51`, `isRemixed`; ASV-334).
        val remixedShown = shown.context.remixedBundles && deps.guideData.bundleSlots().rows.isNotEmpty()
        cc.rooms(shown).collect { rooms ->
            val changes = rooms.flatMap { it.bundles }.mapNotNull { bundle ->
                bundle.slotId?.let { slot -> slot to cc.changeOptions(shown, slot) }
            }.toMap()
            value = Loaded(rooms, changes, graph, remixedShown)
        }
    }
    // The Joja rows, keyed as the rooms are: on the farm's id and its route.
    val jojaSnapshot by produceState<JojaSnapshot?>(null, joja, current?.id, showsJoja) {
        value = null
        val shown = current?.takeIf { showsJoja } ?: return@produceState
        joja.snapshot(shown).collect { value = it }
    }
    val scope = rememberCoroutineScope()
    val farmName = rememberShellFarmName()
    // The Shared badge on a co-op farm (the bundles and the Joja projects are the farm's, ASV-412).
    val coop = rememberCoopChrome(CoopScreen.COMMUNITY_CENTER)
    if (farm == null) {
        // The store has not answered yet, so the route is unknown: the bar alone, so neither the bundle header nor the
        // Joja one draws before the other.
        CommunityCenterBarOnly(farmName, coop, modifier)
        return
    }
    if (showsJoja) {
        JojaChecklist(
            snapshot = jojaSnapshot,
            store = deps.listDisplayOptions,
            farmName = farmName,
            // An edit leaving the page cannot cancel ([launchEdit]).
            onToggle = { project -> scope.launchEdit { joja.toggle(current, project) } },
            modifier = modifier,
            coop = coop,
        )
        return
    }
    CommunityCenterList(
        rooms = loaded?.rooms,
        isRemixed = loaded?.isRemixed == true,
        changeOptions = { bundle -> bundle.slotId?.let { loaded?.changes?.get(it) }.orEmpty() },
        store = deps.listDisplayOptions,
        farmName = farmName,
        sprite = { item -> CommunityCenterListMetric.sprite(item, loaded?.graph) },
        // An edit leaving the page cannot cancel ([launchEdit]).
        onToggle = { item -> current?.let { shown -> scope.launchEdit { cc.toggle(shown, item) } } },
        onChoose = { bundle, bundleId ->
            val slot = bundle.slotId
            if (current != null && slot != null) scope.launchEdit { cc.choose(current, slot, bundleId) }
        },
        onOpen = { bundle -> deps.push(CommunityCenterRoutes.bundle(tab, bundle.name)) },
        onOpenShopping = { deps.push(CommunityCenterRoutes.shopping(tab)) },
        modifier = modifier,
        coop = coop,
    )
}

/**
 * The screen before the farm store's first emission: the bar "Community Center" alone, with the shell's farm line
 * [farmName] (ASV-412: in the first frame) and the co-op item [coop].
 */
@Composable
private fun CommunityCenterBarOnly(farmName: String?, coop: CoopChrome?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                CommunityCenterStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = coop,
            )
        }
    }
}

/** One emission of the current farm: [farm] null when there is none. */
private class FarmState(val farm: StoredFarm?)

/**
 * One read of the farm's rooms, with each slot's "Change" menu by slot id, the item graph the rows' sprites are looked
 * up in, and whether the rooms were built as the Remixed set (the setting on and a non-empty slot table).
 */
private class Loaded(
    val rooms: List<CcRoom>,
    val changes: Map<String, List<CcChangeOption>>,
    val graph: ItemGraph,
    val isRemixed: Boolean,
)

/**
 * The list over [rooms] (null while it loads, or with no farm: the header without rows), under the bar title
 * "Community Center" with [farmName] under it (null draws no farm line) and the co-op item [coop] (the Shared badge;
 * null on a single-player farm). Split from [CommunityCenterScreen] so the
 * list's rules can be driven without a shell.
 *
 * The search text and the sheet's state are held in the screen's saved state; the Season and Completed choices are
 * the list's saved options ([CommunityCenterListModel.LIST_ID], shared with the bundle screen).
 *
 * [StardewListHeader] is composed here, not through `StardewListScreen`, because the shopping row sits over its
 * controls row (iOS `StardewListHeader.topView`) and the Remixed line stays above the empty state's row (iOS draws it
 * as a leading section in every state); the order is otherwise `StardewListScreen`'s.
 */
@Composable
internal fun CommunityCenterList(
    rooms: List<CcRoom>?,
    isRemixed: Boolean,
    changeOptions: (CcBundle) -> List<CcChangeOption>,
    store: ListDisplayOptionsStore,
    farmName: String?,
    sprite: (CcItem) -> String?,
    onToggle: (CcItem) -> Unit,
    onChoose: (bundle: CcBundle, bundleId: String) -> Unit,
    onOpen: (CcBundle) -> Unit,
    onOpenShopping: () -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    val model = remember { CommunityCenterListModel() }
    // A new screen (back from a bundle, another tab) reads the store again, so it shows what the bundle screen saved.
    val menu = remember(model, store) { model.menu(store) }
    val options by menu.options.collectAsState()
    val layout = remember(menu, options) { menu.layout(CommunityCenterListModel.PILL_SECTIONS) }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val sections = remember(rooms, options, search) {
        model.apply(options)
        rooms?.let { model.sections(it, search) }.orEmpty()
    }
    val emptyState = remember(rooms, options, search) {
        model.apply(options)
        rooms?.let { model.emptyState(it.flatMap { room -> room.bundles }, search) }
    }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                CommunityCenterStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = coop,
            )
            val scroll = rememberLateRowsScrollState(ready = rooms != null)
            StardewColumnsLazyColumn(scroll, Modifier.weight(1f).fillMaxWidth()) {
                item(key = "stardew.list.header") {
                    Column {
                        StardewRow(
                            title = CommunityCenterStrings.SHOPPING_ROW,
                            accessory = StardewRowAccessory.Opens,
                            onOpen = onOpenShopping,
                            // Aligned with the controls row under it (the header's own `space.m` sides).
                            modifier = Modifier
                                .testTag(CommunityCenterListMetric.SHOPPING_TAG)
                                .padding(horizontal = StardewSpace.m),
                        )
                        StardewListHeader(
                            placeholder = CommunityCenterStrings.SEARCH_PLACEHOLDER,
                            search = search,
                            onSearchChange = { search = it },
                            changedCount = layout.changedCount,
                            onOpenSheet = { sheetOpen = true },
                            pills = layout.pillSections(),
                            onSelectPill = { section, choice -> layout.select(section, choice) },
                        )
                    }
                }
                if (isRemixed && rooms != null) {
                    item(key = "cc.remixed") {
                        StardewHeaderFooter(
                            CommunityCenterStrings.REMIXED_LINE,
                            style = StardewTextStyle.Subheadline,
                            inset = false,
                            modifier = Modifier.testTag(CommunityCenterListMetric.REMIXED_TAG),
                        )
                    }
                }
                if (emptyState != null) {
                    item(key = "stardew.list.empty") {
                        StardewListEmptyState(emptyState, onClick = {
                            // iOS `didSelectRowAt`: no matches clears the search first, then, with the field empty,
                            // the season; all done shows completed again. Never a check-off (iOS R21).
                            if (emptyState == ListEmptyState.NoMatches && StardewListSearch(search).isActive) {
                                search = ""
                            } else {
                                model.perform(emptyState, menu)
                            }
                        })
                    }
                } else {
                    sections.forEach { section ->
                        val bundle = section.bundle
                        stickyHeader(key = "cc.plank.${bundle.id}") {
                            SlotHeader(bundle, model, changeOptions(bundle), onChoose = { onChoose(bundle, it) })
                        }
                        stardewColumnItems(section.rows, "cc.${bundle.id}", key = { "cc.row.${bundle.id}.${it.key.domain}.${it.key.entityId}" }) { item, _ ->
                            StardewRow(
                                title = item.displayLabel,
                                sprite = sprite(item),
                                showsSprite = true,
                                isChecked = item.isCompleted,
                                onToggle = { onToggle(item) },
                                onOpen = { onOpen(bundle) },
                                modifier = Modifier.testTag(CommunityCenterListMetric.ROW_TAG).stardewRowInset(),
                            )
                        }
                        val picks = bundle.itemPickCount
                        if (picks != null) {
                            item(key = "cc.footer.${bundle.id}") {
                                StardewHeaderFooter(CommunityCenterStrings.pickNote(picks), inset = false)
                            }
                        }
                    }
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = CommunityCenterListModel.PILL_SECTIONS)
    }
}

/**
 * A bundle's section header: its plank, and on a Remixed slot with options a "Change" button under it whose drop-down
 * lists [options], the shown bundle marked (iOS `CommunityCenterSlotHeader`).
 */
@Composable
private fun SlotHeader(
    bundle: CcBundle,
    model: CommunityCenterListModel,
    options: List<CcChangeOption>,
    onChoose: (bundleId: String) -> Unit,
) {
    Column {
        StardewPlank(model.plank(bundle))
        val slot = bundle.slotId
        if (slot != null && options.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = StardewSpace.l, vertical = StardewSpace.s)) {
                StardewMenuButton(
                    title = CommunityCenterStrings.CHANGE,
                    options = options.map { StardewMenuOption(it.bundleId, it.name, it.isChosen) },
                    value = bundle.name,
                    onChoose = onChoose,
                    modifier = Modifier.testTag(CommunityCenterListMetric.changeTag(slot)),
                )
            }
        }
    }
}

/** The list's fixed values. */
object CommunityCenterListMetric {
    /** Every bundle item row's test tag; its content description is the row's `displayLabel`. */
    const val ROW_TAG: String = "cc_list_row"

    /** The "What can I fill this season" row's test tag. */
    const val SHOPPING_TAG: String = "cc_list_shopping"

    /** The Remixed line's test tag. */
    const val REMIXED_TAG: String = "cc_list_remixed"

    /** The coin a money row draws. iOS `StardewTheme.current.art.gold` (`UIImage(named: "Gold")`). */
    const val GOLD_ART: String = "Gold"

    private val MONEY = Regex("^[0-9][0-9,]*g$")

    /** The "Change" button's test tag on slot [slotId]. */
    fun changeTag(slotId: String): String = "cc_list_change.$slotId"

    /** A money slot ("2,500g"): legacy's rows drew the gold coin for it. iOS `BundleItem.isMoney`. */
    fun isMoney(item: CcItem): Boolean = isMoneyName(item.name)

    /**
     * A money name ("2,500g"): the one pattern the bundle rows and the shopping list both test, as iOS's shopping
     * line asks a `BundleItem` built from it (`CommunityCenterShoppingListViewController.swift:160`).
     */
    fun isMoneyName(name: String): Boolean = MONEY.matches(name)

    /**
     * A row's sprite (iOS `BundleItem.sprite(_:)` through the host's `deps.sprite(id, name)` and
     * `bundleItemIDForName`): a money slot draws [GOLD_ART]; otherwise the row's [CcItem.itemId], its base item's for a
     * quality row ("Ancient Fruit (Gold Quality)" draws Ancient Fruit; resolved once by `BundleItemNames.itemId`, ASV-264).
     * With an id, [ItemSprite.of]: the item's `Items.json` `spriteKey` through [graph], null (the blank frame) when the
     * graph has no such item or it has no `spriteKey`, or while [graph] is loading; with none, the row's name (null while
     * [graph] is loading).
     */
    fun sprite(item: CcItem, graph: ItemGraph?): String? {
        if (isMoney(item)) return GOLD_ART
        val itemId = item.itemId ?: return if (graph == null) null else item.name
        return ItemSprite.of(graph, itemId, item.name)
    }
}
