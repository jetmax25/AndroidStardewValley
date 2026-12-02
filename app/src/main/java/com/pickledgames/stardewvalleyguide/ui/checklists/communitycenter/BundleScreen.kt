package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcBundle
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcItem
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterListModel
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeaderFooter
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowStat
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.villagers.displayName

/**
 * The bundle screen (ASV-212), iOS `ItemInfoDetailViewController` (`Packages/CommunityCenterFeature/Sources/
 * CommunityCenterFeature/ItemInfoDetailViewController.swift` at `034ccf35`) opened by name as
 * `CommunityCenterFeatureFactory.makeBundleDetail(name:)` (`CommunityCenterFeature.swift:83-93`): the bundle named
 * [name] in the current farm's rooms (ASV-201), Standard or Remixed as the farm shows them.
 *
 * - The bar is the bundle's name with the farm line.
 * - `Patterns/List`'s header ("Search bundle items", "Sort & filter", the Season and Missing | All pills), saved under
 *   the list's own id ([CommunityCenterListModel.LIST_ID]): a choice made here shows on the list and back.
 * - The bundle's progress plank, then its rows (box, sprite, `displayLabel`, a season icon per season in season order
 *   then the Traveling Cart), each with a "Details" button opening its item on [tab] (none for a money row; a quality
 *   row opens its base item). The row's tap and its box both check the item off in place.
 * - "The game uses N of these" under a Remixed bundle that lists more items than the game draws.
 *
 * Progress is read through Flows, so a check-off made on the item screen shows on return. A name not in the farm's
 * rooms shows the Community Center screen in its place, on [tab] (iOS `AppShellCoordinator.swift:2236-2244`). With no
 * farm yet the screen shows the bar and the header with no rows: there is nowhere to store a check-off.
 */
@Composable
fun BundleScreen(deps: ChecklistsDependencies, tab: ShellTab, name: String, modifier: Modifier = Modifier) {
    val cc = remember(deps.farmStore, deps.guideData) { CommunityCenterRooms(deps.farmStore, deps.guideData) }
    val farm by produceState<BundleFarm?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = BundleFarm(it) }
    }
    val current = farm?.farm
    val remixed = current?.context?.remixedBundles == true
    // Keyed on the farm's id and its Remixed setting ([CommunityCenterRooms] snapshots it), as the list: a day or season
    // change on the same farm keeps the screen. The rows and the graph their sprites come from arrive together.
    val loaded by produceState<BundleLoaded?>(null, cc, current?.id, remixed) {
        value = null
        val shown = current ?: return@produceState
        val graph = deps.guideData.itemGraph()
        cc.rooms(shown).collect { rooms -> value = BundleLoaded(rooms, graph) }
    }
    val shown = loaded
    val bundle = remember(shown, name) { shown?.rooms?.flatMap { it.bundles }?.firstOrNull { it.name == name } }
    if (shown != null && bundle == null) {
        CommunityCenterScreen(deps, tab, modifier)
        return
    }
    val scope = rememberCoroutineScope()
    BundleContent(
        name = name,
        bundle = bundle,
        store = deps.listDisplayOptions,
        farmName = farm?.let { farmDisplayName(it.farm?.name.orEmpty()) },
        sprite = { item -> CommunityCenterListMetric.sprite(item, shown?.graph) },
        // A check-off stays on the page; an edit leaving it cannot cancel ([launchEdit]).
        onToggle = { item -> current?.let { f -> scope.launchEdit { cc.toggle(f, item) } } },
        onDetails = { itemId -> deps.openItem(itemId) },
        modifier = modifier,
    )
}

/** One emission of the current farm: [farm] null when there is none. */
private class BundleFarm(val farm: StoredFarm?)

/** One read of the farm's rooms, with the item graph the rows' sprites are looked up in. */
private class BundleLoaded(val rooms: List<CcRoom>, val graph: ItemGraph)

/**
 * The bundle screen's drawing over [bundle] (null while it loads, or with no farm: the header without rows), under the
 * bar title [name] with [farmName] under it (null draws no farm line). Split from [BundleScreen] so its rules can be
 * driven without a shell.
 *
 * The search text and the sheet's state are held in the screen's saved state; the Season and Completed choices are
 * the list's saved options. The search keeps the rows whose name matches; when it alone leaves none, one centred row
 * says "No results for “…”" and offers no way out (clearing the field is the way out, iOS SVG-184). When the filters
 * leave none, the empty state's row shows what the menu would change (iOS `perform`). The plank and the pick-note
 * footer stay in every state, as iOS's section header and footer do.
 */
@Composable
internal fun BundleContent(
    name: String,
    bundle: CcBundle?,
    store: ListDisplayOptionsStore,
    farmName: String?,
    sprite: (CcItem) -> String?,
    onToggle: (CcItem) -> Unit,
    onDetails: (itemId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember { CommunityCenterListModel() }
    // A new screen reads the store again, so it shows what the list saved.
    val menu = remember(model, store) { model.menu(store) }
    val options by menu.options.collectAsState()
    val layout = remember(menu, options) { menu.layout(CommunityCenterListModel.PILL_SECTIONS) }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val rows = remember(bundle, options, search) {
        model.apply(options)
        bundle?.let { model.bundleRows(it, search) }.orEmpty()
    }
    val emptyState = remember(bundle, options) {
        model.apply(options)
        bundle?.let { model.bundleEmptyState(it) }
    }
    val query = StardewListSearch(search)
    val showsNoResults = bundle != null && rows.isEmpty() && emptyState == null && query.isActive

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(name, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            StardewListScreen(
                placeholder = CommunityCenterStrings.SEARCH_PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout.changedCount,
                onOpenSheet = { sheetOpen = true },
                pills = layout.pillSections(),
                onSelectPill = { section, choice -> layout.select(section, choice) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (bundle == null) return@StardewListScreen
                stickyHeader(key = "cc.bundle.plank") { StardewPlank(model.plank(bundle)) }
                when {
                    // iOS `didSelectRowAt`: the empty state's row changes the filter, never a check-off (R21).
                    emptyState != null -> item(key = "stardew.list.empty") {
                        StardewListEmptyState(emptyState, onClick = { model.perform(emptyState, menu) })
                    }
                    showsNoResults -> item(key = "cc.bundle.noResults") {
                        StardewCenteredRow(
                            query.noResultsMessage,
                            Modifier.stardewRowInset().testTag(BundleScreenMetric.NO_RESULTS_TAG),
                        )
                    }
                    else -> items(rows, key = { "cc.bundle.row.${it.key.domain}.${it.key.entityId}" }) { item ->
                        BundleRow(item, sprite(item), onToggle = { onToggle(item) }, onDetails = onDetails)
                    }
                }
                val picks = bundle.itemPickCount
                if (picks != null) {
                    item(key = "cc.bundle.footer") {
                        StardewHeaderFooter(CommunityCenterStrings.pickNote(picks), inset = false)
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
 * One bundle item: the check-off row (box, [sprite], `displayLabel`, its tags) whose tap and box both toggle it, and,
 * for a row with an item, the "Details" button beside it (TalkBack "Details for <name>", and the row's own custom
 * action "Details", iOS `detailsButton(for:open:)`).
 */
@Composable
private fun BundleRow(item: CcItem, sprite: String?, onToggle: () -> Unit, onDetails: (itemId: String) -> Unit) {
    val itemId = item.itemId?.takeUnless { CommunityCenterListMetric.isMoney(item) }
    val openDetails: (() -> Unit)? = itemId?.let { id -> { onDetails(id) } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = Modifier.stardewRowInset(),
    ) {
        StardewRow(
            title = item.displayLabel,
            sprite = sprite,
            showsSprite = true,
            isChecked = item.isCompleted,
            accessory = StardewRowAccessory.InPlace,
            onToggle = onToggle,
            onOpen = onToggle,
            tags = BundleScreenMetric.tags(item),
            actions = openDetails?.let { open ->
                listOf(CustomAccessibilityAction(CommunityCenterStrings.DETAILS) { open(); true })
            }.orEmpty(),
            modifier = Modifier.weight(1f).testTag(BundleScreenMetric.ROW_TAG),
        )
        if (openDetails != null) {
            val spoken = CommunityCenterStrings.detailsFor(item.name)
            StardewButton(
                title = CommunityCenterStrings.DETAILS,
                onClick = openDetails,
                // As wide as its word, in the row's height band.
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .padding(vertical = StardewRowMetric.gap / 2)
                    .testTag(BundleScreenMetric.DETAILS_TAG)
                    .semantics { contentDescription = spoken },
            )
        }
    }
}

/** The bundle screen's fixed values. */
object BundleScreenMetric {
    /** Every item row's test tag; its content description starts with the row's `displayLabel`. */
    const val ROW_TAG: String = "cc_bundle_row"

    /** Every "Details" button's test tag; its content description is "Details for <name>". */
    const val DETAILS_TAG: String = "cc_bundle_details"

    /** The "No results for …" row's test tag. */
    const val NO_RESULTS_TAG: String = "cc_bundle_no_results"

    /** The Traveling Merchant's cart. iOS `ItemInfoDetailViewController.travelingCartAsset`. */
    const val TRAVELING_CART_ART: String = "Traveling_Cart"

    /**
     * A row's tags (iOS `tags(for:)`): the art of each season the item is in, in season order ("Spring", "Summer",
     * "Fall", "Winter", iOS `StardewArt.spring`…, named for TalkBack as iOS `rawValue.capitalized`), then the cart for
     * an item the Traveling Merchant sells. Icons only, no figures. A season this build does not know draws nothing.
     */
    fun tags(item: CcItem): List<StardewRowStat> {
        val seasons = Season.entries.filter { it.raw in item.seasons }.map { season ->
            StardewRowStat(icon = season.displayName, text = "", spokenLabel = season.displayName)
        }
        val cart = if (item.travelingMerchant) {
            listOf(StardewRowStat(TRAVELING_CART_ART, "", CommunityCenterStrings.TRAVELING_MERCHANT))
        } else {
            emptyList()
        }
        return seasons + cart
    }
}
