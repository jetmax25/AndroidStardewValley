package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailBadge
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartMeter
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewMessage
import com.pickledgames.stardewvalleyguide.ui.design.StardewPillChoice
import com.pickledgames.stardewvalleyguide.ui.design.StardewPillSection
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileItem
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileMenuAction
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileSection
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble
import com.pickledgames.stardewvalleyguide.ui.design.closesKeyboardOnDrag
import com.pickledgames.stardewvalleyguide.ui.design.isAccessibilityTextSize
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberLateRowsScrollState
import com.pickledgames.stardewvalleyguide.ui.design.rememberStardewTileColumns
import com.pickledgames.stardewvalleyguide.ui.design.scaledSize
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewReport
import com.pickledgames.stardewvalleyguide.ui.design.stardewTileItems
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules
import com.pickledgames.stardewvalleyguide.villagers.Gift
import com.pickledgames.stardewvalleyguide.villagers.GiftsModel
import com.pickledgames.stardewvalleyguide.villagers.Reaction
import com.pickledgames.stardewvalleyguide.villagers.Villager
import com.pickledgames.stardewvalleyguide.villagers.VillagerRelationshipModel
import com.pickledgames.stardewvalleyguide.villagers.VillagerRelationshipState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * A villager's page (ASV-169), iOS `VillagerDetailViewController` (`Packages/VillagersFeature/Sources/VillagersFeature/
 * VillagerDetailViewController.swift` at `034ccf35`): under the bar ([name] over the farm line), the Detail header
 * (portrait, name, birthday with its season), **Schedule** (legacy's calendar over its word) beside **Events (n)**, then
 * the gifts: the list header ("Search gifts", list `gifts.villager`'s Sort & filter, the reaction pills All … Hates) over
 * the villager's gifts as name tiles under reaction planks ("Loves +80"), in list `gifts.villager`'s order (iOS
 * `GiftGridViewController`, `GiftTiles`).
 *
 * The whole page is one `LazyColumn`: header, buttons and gift header are items, then the planks and tile rows
 * ([stardewTileItems]); a lazy grid inside a scrolling column throws. No paging (ASV-164): the list composes only the
 * rows on screen, which is what iOS's pages bought.
 *
 * A tile opens the item ([VillagersDependencies.openItem]) when the guide has it; its long press has **Gave as gift
 * today**, enabled while the villager is available today ([FriendshipRules.isAvailable]) and
 * [FriendshipProgress.canGiftToday] on the current farm's day; it logs one stamp through [FriendshipProgress.logGift]
 * (iOS `AppShellCoordinator.logGiftTapped`). With no farm there is nowhere to write, so the entry is disabled.
 *
 * Under the Schedule and Events buttons, the villager's "Show on map" row when [VillagersDependencies.showOnMap] gives a
 * link (ASV-524), then (ASV-170, iOS `addRelationship`): the **Friendship** cards (hearts stepper,
 * and for a marriage row the spouse or roommate selector) and, for the 12 candidates and Krobus, the marriage facts
 * with a row per item they name ([VillagersDependencies.openItem]) and the **Children** row ([onOpenChildren]); see
 * `VillagerRelationshipCards.kt`. Every write (hearts, partner, the gift stamp) is an edit run by [launchEdit], so a
 * quick Back press cannot cancel it.
 *
 * [name] is the `Villagers.json` row `name`. A name the table does not have shows the bar and a message (iOS pushes
 * nothing for it).
 */
@Composable
fun VillagerDetailScreen(
    name: String,
    deps: VillagersDependencies,
    onOpenSchedule: () -> Unit,
    onOpenEvents: () -> Unit,
    onOpenChildren: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content by produceState<VillagerDetailContent?>(null, deps.guideData, name) {
        value = VillagerDetailContent.load(deps, name)
    }
    // The farm's date and Ginger Island (the gift entry), read from the store.
    val farm by produceState<FarmState?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = FarmState(it) }
    }
    // iOS `ReportableScreen`: "Villager: Abigail", read when tapped.
    val report = villagerReport(deps) { VillagerDetailStrings.reportContext(name) }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            // The bar's farm line: the shell's, drawn in the first frame (BACKLOG 10.1.8). A pushed page: no co-op chrome.
            StardewBarTitle(name, Modifier.padding(vertical = StardewSpace.s), farm = rememberVillagersFarmLine(deps), onReport = report)
            val loaded = content
            when {
                loaded == null -> Unit
                loaded.row == null -> StardewMessage(VillagerDetailStrings.notFound(name))
                else -> VillagerDetailBody(
                    row = loaded.row,
                    gifts = loaded.gifts,
                    itemIdForName = loaded.itemIdForName,
                    graph = loaded.graph,
                    relationship = loaded.relationship,
                    farm = farm?.farm,
                    deps = deps,
                    onOpenSchedule = onOpenSchedule,
                    onOpenEvents = onOpenEvents,
                    onOpenChildren = onOpenChildren,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * What the page reads once from the tables: the row (null for a name the table lacks), the gifts model, the item graph
 * (ids and the gift tiles' `spriteKey`s), and the villager's marriage row and facts (ASV-170).
 */
private class VillagerDetailContent(
    val row: VillagerRow?,
    val gifts: GiftsModel,
    val itemIdForName: (String) -> String?,
    val graph: ItemGraph,
    val relationship: VillagerRelationshipContent,
) {
    companion object {
        suspend fun load(deps: VillagersDependencies, name: String): VillagerDetailContent {
            val row = deps.guideData.villagers().rows.firstOrNull { it.name == name }
            val graph = deps.guideData.itemGraph()
            val relationship = row?.let { VillagerRelationshipContent.load(deps.guideData, it.id) }
                ?: VillagerRelationshipContent(null, null)
            return VillagerDetailContent(
                row, GiftsModel.load(deps.guideData), { item -> graph.itemNamed(item)?.id }, graph, relationship,
            )
        }
    }
}

/** "Show on map" once asked: [link] null draws no row. */
private class MapAnswer(val link: VillagerMapLink?)

/** The store's current farm once it has emitted: [farm] null is "no farm yet", which still has a bar line. */
private class FarmState(val farm: StoredFarm?)

@Composable
private fun VillagerDetailBody(
    row: VillagerRow,
    gifts: GiftsModel,
    itemIdForName: (String) -> String?,
    graph: ItemGraph,
    relationship: VillagerRelationshipContent,
    farm: StoredFarm?,
    deps: VillagersDependencies,
    onOpenSchedule: () -> Unit,
    onOpenEvents: () -> Unit,
    onOpenChildren: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val villager = remember(row) { Villager.of(row) }
    // ASV-410: the page's row is one `GuideData.villagers()` lists (merged with the farm's packs).
    val villagerArt = rememberVillagerArt(listOf(row.name))
    val scope = rememberCoroutineScope()

    // The farm's friendship facts: the spouse (for the events count) and whether a gift can be logged today.
    // ASV-411: the viewed player's rows, keyed on (farm id, viewed player); "Gave as gift today", the stepper and the
    // spouse selector write on the player viewed when the write runs.
    val key = rememberVillagersProgressKey(deps)
    val progress = remember(deps, key) { key?.farmId?.let { deps.friendshipProgress(it, key.playerId) } }
    val today = farm?.let { FarmDate.of(it.context).absoluteDay }
    val available = farm != null && today != null &&
        FriendshipRules.isAvailable(row.id, today, farm.context.gingerIslandUnlocked)
    val spouseFlow: Flow<String?> = remember(progress) { progress?.spouseId() ?: flowOf(null) }
    val spouse by spouseFlow.collectAsState(null)
    val canGiftFlow: Flow<Boolean> = remember(progress, row, today) {
        if (progress != null && today != null) progress.canGiftToday(row, today) else flowOf(false)
    }
    val canGift by canGiftFlow.collectAsState(false)
    val giftEnabled = available && canGift
    val logGift: () -> Unit = {
        // An edit a quick Back press cannot cancel (ASV-170 moved it onto [launchEdit]).
        if (progress != null && today != null && available) scope.launchEdit { progress.logGift(row, today) }
    }

    // ASV-170: the Friendship and marriage cards, through ASV-175's model. None with no farm and no marriage row
    // (iOS `addRelationship`: a stepper that writes nowhere would be a dead control).
    val relationshipModel = remember(row.id, row.name, relationship.marriage, progress) {
        VillagerRelationshipModel(row.id, row.name, relationship.marriage, progress)
    }
    // Reset on every new model (a farm or player switch), so no card draws the previous source's hearts meanwhile.
    val relationshipState by produceState<VillagerRelationshipState?>(null, relationshipModel) {
        value = null
        relationshipModel.state.collect { value = it }
    }
    // ASV-524 (iOS `VillagerDetailViewController.swift:109-117`): "Show on map", asked once per villager and farm id
    // (A13) once the farm is read; nothing is drawn while it loads, or when the hook or its answer is null.
    val mapAnswer by produceState<MapAnswer?>(null, deps.showOnMap, row.id, key != null, key?.farmId) {
        value = null
        val hook = deps.showOnMap
        if (hook == null || key != null) value = MapAnswer(if (key != null) hook?.invoke(row.id) else null)
    }
    val mapLink = mapAnswer?.link

    // Not before the farm and viewed player are read (key null): a card drawn then would say "not set" for a frame.
    val showsRelationship = key != null && (progress != null || relationship.marriage != null)

    // List `gifts.villager`'s Sort (the sheet's one section); the reaction pills and the search are not saved.
    val menu = remember(deps.listDisplayOptions) { giftsMenu(deps.listDisplayOptions) }
    val options by menu.options.collectAsState()
    val layout = remember(options) { menu.layout() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var reaction by rememberSaveable { mutableStateOf<Reaction?>(null) }
    val listSearch = StardewListSearch(search)

    val grouped = remember(gifts, row.name, options.sort) { gifts.gifts(row.name, options.sort) }
    // The columns are measured over every gift's name, so neither a pill nor the search changes them (iOS
    // `GiftTiles.measure`).
    val measure = remember(grouped) { grouped.values.flatten().map { StardewTileForm.Name(it.itemName, sprite = null) } }
    val runs = remember(grouped, reaction, listSearch) { VillagerDetailGifts.runs(grouped, listSearch, reaction) }
    val sections = runs.map { (shown, rowGifts) ->
        StardewTileSection(
            header = StardewPlankForm.Reaction(shown.plankTitle, shown.heartAsset, shown.heartCount),
            items = rowGifts.map { gift -> giftTile(gift, itemIdForName, graph, deps.openItem, giftEnabled, logGift) },
        )
    }
    val emptyState = if (runs.isEmpty()) {
        ListEmptyState.resolve(hidingCompleted = false, matchesWithCompleted = false, filtersActive = listSearch.isActive)
    } else {
        null
    }

    val isPartner = spouse == row.id
    val events = villager.heartEventCount - if (isPartner) 0 else villager.spouseOnlyEventCount

    // ASV-693: the map row and the relationship cards are inserted above the gifts after the page is drawn, so a restored
    // scroll is applied once they are there.
    val scroll = rememberLateRowsScrollState(
        ready = key != null && mapAnswer != null && (!showsRelationship || relationshipState != null),
    )
    BoxWithConstraints(modifier) {
        val columns = rememberStardewTileColumns(measure, maxWidth)
        LazyColumn(
            Modifier.fillMaxSize().closesKeyboardOnDrag(scroll.list.interactionSource),
            state = scroll.list,
            contentPadding = PaddingValues(bottom = StardewSpace.xl).clearOfAskBubble(),
        ) {
            item(key = "villager.header") {
                // ASV-410: a pack villager (no portrait art) draws its initials avatar in the frame.
                ProvideVillagerArt(villagerArt) {
                    StardewDetailHeader(
                        name = villager.name,
                        art = StardewDetailArt.Portrait(villager.name),
                        line = villager.birthdayDisplay,
                        lineIcon = villager.birthday?.season?.displayName,
                        // iOS `VillagerDetailViewController.swift:86`: the heart after a marriage candidate's name.
                        badge = if (villager.canMarry) {
                            StardewDetailBadge(StardewHeartMeter.HEART_ICON, VillagerDetailStrings.CAN_BE_MARRIED)
                        } else {
                            null
                        },
                    )
                }
            }
            item(key = "villager.links") {
                val inset = Modifier.fillMaxWidth().padding(horizontal = StardewSpace.m, vertical = StardewSpace.s / 2)
                // Side by side, until the words need the width for themselves: at the accessibility text sizes one
                // under the other, each the full width (iOS `links.axis`, BACKLOG 10.5.2).
                if (isAccessibilityTextSize()) {
                    Column(inset, verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                        VillagerScheduleButton(onOpenSchedule, Modifier.fillMaxWidth())
                        StardewButton(VillagerDetailStrings.events(events), onOpenEvents, Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.s), modifier = inset.height(IntrinsicSize.Min)) {
                        VillagerScheduleButton(onOpenSchedule, Modifier.fillMaxHeight())
                        StardewButton(VillagerDetailStrings.events(events), onOpenEvents, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            mapLink?.let { link ->
                // Its own full-width row, as three buttons do not fit beside the calendar (iOS SVG-326); the title is
                // its words and its spoken label.
                item(key = VillagerDetailMetric.SHOW_ON_MAP_TAG) {
                    StardewButton(
                        link.title,
                        link.open,
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s / 2)
                            .testTag(VillagerDetailMetric.SHOW_ON_MAP_TAG),
                    )
                }
            }
            val shownRelationship = relationshipState
            if (showsRelationship && shownRelationship != null) {
                item(key = VillagerDetailMetric.FRIENDSHIP_KEY) {
                    VillagerFriendshipCards(
                        state = shownRelationship,
                        onSetHearts = { hearts ->
                            scope.launchEdit { relationshipModel.setStepper(hearts ?: VillagerRelationshipModel.NOT_SET) }
                        },
                        onTogglePartner = { scope.launchEdit { relationshipModel.togglePartner() } },
                    )
                }
                relationship.facts?.let { facts ->
                    item(key = VillagerDetailMetric.MARRIAGE_KEY) {
                        VillagerMarriageCards(facts, openItem = deps.openItem, onOpenChildren = onOpenChildren)
                    }
                }
            }
            // A villager the gifts table does not know has no gifts section (iOS `deps.gifts` returns nil).
            if (grouped.isNotEmpty()) {
                item(key = "villager.gifts.header") {
                    StardewListHeader(
                        placeholder = VillagerDetailStrings.SEARCH_PLACEHOLDER,
                        search = search,
                        onSearchChange = { search = it },
                        changedCount = layout.changedCount,
                        onOpenSheet = { sheetOpen = true },
                        pills = listOf(reactionPills(reaction)),
                        onSelectPill = { _, choice -> reaction = VillagerDetailGifts.pillReaction(choice.title) },
                        // A lone last pill ("Hates") takes the one before it along (BACKLOG 10.5.2).
                        keepsPillsTogether = true,
                        modifier = Modifier.padding(top = StardewSpace.s),
                    )
                }
                if (emptyState != null) {
                    item(key = "villager.gifts.empty") {
                        // A search that leaves no gift: the row's way out clears the field (iOS SVG-496).
                        StardewListEmptyState(emptyState, onClick = { search = "" })
                    }
                } else {
                    stardewTileItems(sections, columns, stickyHeaders = false, keyPrefix = "villager.gifts")
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false })
    }
}

/** List `gifts.villager`'s menu: Sort alone, in the sheet (iOS `GiftGridViewController.sortMenu`). */
private fun giftsMenu(store: ListDisplayOptionsStore): ListDisplayOptionsMenu =
    ListDisplayOptionsMenu.saved(
        listId = VillagerDetailMetric.GIFTS_LIST_ID,
        store = store,
        showsCompletedSection = false,
    )

/** The one pill row: All, then the reactions in plank order (iOS `pillSections`). */
private fun reactionPills(on: Reaction?): StardewPillSection =
    StardewPillSection(
        VillagerDetailStrings.GIFTS,
        listOf(StardewPillChoice(VillagerDetailStrings.ALL, on == null)) +
            Reaction.entries.map { StardewPillChoice(VillagerDetailGifts.pillTitle(it), on == it) },
    )

/**
 * A gift's name tile (iOS `GiftTiles.tile`): it opens the item when the guide has one by that name, else it is inert;
 * its long press always carries "Gave as gift today", [enabled] as the farm allows. Its art is the item's `spriteKey`
 * from [graph] (the name only with no item), as the Gifts list's and the item detail's (ASV-171 review).
 */
internal fun giftTile(
    gift: Gift,
    itemIdForName: (String) -> String?,
    graph: ItemGraph,
    openItem: (String) -> Unit,
    enabled: Boolean,
    logGift: () -> Unit,
): StardewTileItem {
    val id = itemIdForName(gift.itemName)
    return StardewTileItem(
        form = StardewTileForm.Name(gift.itemName, sprite = GiftsListSections.sprite(graph, id, gift.itemName)),
        onClick = id?.let { { openItem(it) } },
        menuActions = listOf(StardewTileMenuAction(VillagerDetailStrings.GAVE_GIFT_TODAY, enabled, logGift)),
    )
}

/**
 * Legacy's calendar (`calendar1`, 48 dp, growing with the button's words as iOS scales it by `rowTitle`'s style) over
 * "Schedule": [StardewButton]'s icon form (iOS `makeScheduleButton`). As wide as its content: the Events button takes
 * the rest of the row. One TalkBack button.
 */
@Composable
private fun VillagerScheduleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    StardewButton(VillagerDetailStrings.SCHEDULE, onClick, modifier) {
        StardewArtImage(
            VillagerDetailMetric.CALENDAR_ART,
            Modifier.size(scaledSize(VillagerDetailMetric.calendarSide, StardewTextRole.RowTitle.textStyle)),
        )
    }
}

/**
 * The bar's Report action for a villager page (ASV-351): the shared [stardewReport] (ASV-352) over [deps]' composer.
 * Null when [deps] has no composer (a host with no shell), so the bar draws no button. The villager, schedule and heart
 * event pages share it.
 */
@Composable
internal fun villagerReport(deps: VillagersDependencies, context: () -> String): (() -> Unit)? =
    stardewReport(deps.feedback, context)

/** The gift runs the page draws, pure so tests can read them (iOS `GiftTiles.reactionRuns`). */
internal object VillagerDetailGifts {
    /**
     * One run per reaction with a gift matching [search], in plank order (love first); [only] keeps one reaction, null
     * keeps all.
     */
    fun runs(grouped: Map<Reaction, List<Gift>>, search: StardewListSearch, only: Reaction?): List<Pair<Reaction, List<Gift>>> =
        Reaction.entries.mapNotNull { reaction ->
            if (only != null && only != reaction) return@mapNotNull null
            val gifts = grouped[reaction].orEmpty().filter { search.matches(it.itemName) }
            if (gifts.isEmpty()) null else reaction to gifts
        }

    /** A reaction's pill words (iOS `VillagerGiftReaction.pillTitle`). */
    fun pillTitle(reaction: Reaction): String = when (reaction) {
        Reaction.LOVE -> tr("Loves")
        Reaction.LIKE -> tr("Likes")
        Reaction.NEUTRAL -> tr("Neutral")
        Reaction.DISLIKE -> tr("Dislikes")
        Reaction.HATE -> tr("Hates")
    }

    /** The reaction a pill's words stand for; null for "All". */
    fun pillReaction(title: String): Reaction? = Reaction.entries.firstOrNull { pillTitle(it) == title }
}

/** The page's fixed values. */
object VillagerDetailMetric {
    /** The gifts' saved Sort (iOS `GiftDetailViewController.listID`). */
    const val GIFTS_LIST_ID: String = "gifts.villager"

    /** Legacy's calendar on the Schedule button. */
    const val CALENDAR_ART: String = "calendar1"

    /** The calendar's side at the default text size (iOS `calendarSize`). */
    val calendarSide = 48.dp

    /** The lazy list's keys of the Friendship and marriage cards (ASV-170). */
    const val FRIENDSHIP_KEY: String = "villager.friendship"
    const val MARRIAGE_KEY: String = "villager.marriage"

    /** The "Show on map" row's tag and list key (iOS `villager_show_on_map`, ASV-524). */
    const val SHOW_ON_MAP_TAG: String = "villager_show_on_map"
}

/** The words the page says. English only until the languages ticket (S9, decision D9). */
object VillagerDetailStrings {
    val SCHEDULE: String get() = tr("Schedule")

    /** GUIDELINES' placeholder (iOS SVG-496). */
    val SEARCH_PLACEHOLDER: String get() = tr("Search gifts")

    /** The pill row's name (iOS `pillSections`' section title). */
    val GIFTS: String get() = tr("Gifts")

    val ALL: String get() = trc("VillagersFeature", "All")

    /** The header badge's label for a marriage candidate (iOS `VillagerDetailViewController`). */
    val CAN_BE_MARRIED: String get() = tr("Can be married")

    /** The tile menu's entry (iOS `GiftTiles.gaveGiftTitle`). */
    val GAVE_GIFT_TODAY: String get() = tr("Gave as gift today")

    /** "Events (5)". */
    fun events(count: Int): String = tr("Events (%@)", count)

    /** The page of a name `Villagers.json` does not have. */
    fun notFound(name: String): String = tr("No villager named %@", name)

    /** The bar Report's context (iOS `VillagerDetailViewController.reportContext`). */
    fun reportContext(name: String): String = "Villager: $name"
}
