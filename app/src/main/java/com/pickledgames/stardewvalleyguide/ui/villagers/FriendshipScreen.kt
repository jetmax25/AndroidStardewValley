package com.pickledgames.stardewvalleyguide.ui.villagers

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
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowStat
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellProgressKey
import com.pickledgames.stardewvalleyguide.villagers.FriendshipListModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipListState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRow
import com.pickledgames.stardewvalleyguide.villagers.FriendshipSnapshot
import com.pickledgames.stardewvalleyguide.villagers.FriendshipTag
import com.pickledgames.stardewvalleyguide.villagers.FriendshipText
import kotlinx.coroutines.flow.flowOf

/**
 * The Friendship tracker (ASV-176), iOS `FriendshipListView` / `FriendshipHostingController`
 * (`Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViews.swift` at `034ccf35`) over ASV-175's
 * [FriendshipListModel] for the current farm: under the bar ("Friendship" over the farm line), one lazy list of
 * `Patterns/List`'s header ("Search villagers", "Sort & filter") and a glass row per villager. iOS hands its list no
 * pill rows, so Sort, Completed, Relevant now and Needs attention are all in the sheet; the choices are list
 * `friendship`'s, extras included, so they outlive the screen.
 *
 * A row is the villager's face and name, then its tags (the meter's heart and "6/10", the week's gifts, "Gifted today",
 * the birthday badge, "Loses points tonight"), with the talked-to box in front: a check-off (each tap a [launchEdit] of
 * [FriendshipListModel.toggleTalked], whose read and write are one Room transaction). A villager who is away shows why
 * ("Away until Year 2", "Needs Ginger Island") and no box. The row opens the villager's page through [onOpenVillager]
 * (by `Villagers.json` name).
 *
 * With no farm the list shows its header and no rows, as Heart Events and Cooking do: there is nowhere to tick a box.
 *
 * Co-op (ASV-411): the rows are the viewed player's, the source re-keyed on a switch; a box tick lands on the player
 * viewed when it is written. A farm with more than one player draws the player switcher in the bar
 * (`CoopScreen.FRIENDSHIP`).
 */
@Composable
fun FriendshipScreen(deps: VillagersDependencies, onOpenVillager: (name: String) -> Unit, modifier: Modifier = Modifier) {
    // ASV-411: keyed on (farm id, viewed player), so a co-op switch reads the new player's rows (iOS
    // `reloadForPlayerSwitch`); the farm line is the shell's, drawn in the first frame (BACKLOG 10.1.8).
    val key = rememberVillagersProgressKey(deps)
    var search by rememberSaveable { mutableStateOf("") }
    // A new screen (back from a villager's page) reads the store again, so it shows what the page wrote (iOS
    // `viewWillAppear`'s `menu.reload()` and `reload()`). With no farm (or none read yet) the model is over nothing:
    // it still has the menu, and its state comes at once, so the screen never waits on a farm that is not there.
    val model = remember(deps, key) {
        friendshipModel(deps, key).also { it.search.value = search }
    }
    // Reset on every new model, so a row of another farm is never drawn under this one's box.
    val state by produceState<FriendshipListState?>(null, model) {
        value = null
        model.state.collect { value = it }
    }
    val scope = rememberCoroutineScope()
    FriendshipList(
        state = state,
        menu = model.menu,
        farmName = rememberVillagersFarmLine(deps),
        coop = rememberVillagersCoopChrome(deps, CoopScreen.FRIENDSHIP),
        search = search,
        onSearchChange = {
            search = it
            model.search.value = it
        },
        onToggle = { id -> scope.launchEdit { model.toggleTalked(id) } },
        onOpen = { row -> onOpenVillager(row.name) },
        onEmptyState = { empty ->
            model.resolve(empty)
            search = model.search.value
        },
        modifier = modifier,
    )
}

/**
 * The tracker's model for [key]'s farm as its viewed player sees it, a tick landing on the player viewed when it is
 * written ([VillagersDependencies.writePlayer]); with no farm, a model over no villagers that answers at once.
 */
private fun friendshipModel(deps: VillagersDependencies, key: ShellProgressKey?): FriendshipListModel {
    val farmId = key?.farmId
    return if (farmId != null) {
        FriendshipListModel.forFarm(
            deps.guideData, deps.farmStore, farmId, deps.listDisplayOptions,
            playerId = key.playerId,
            writePlayer = { deps.writePlayer(farmId) },
        )
    } else {
        FriendshipListModel(
            villagers = flowOf(emptyList()),
            marriages = flowOf(emptyList()),
            context = flowOf(FarmContext()),
            friendship = flowOf(FriendshipSnapshot()),
            displayOptions = deps.listDisplayOptions,
            flipTalked = { },
        )
    }
}

/**
 * The list over [state] (null while it loads: the bar and header only). Split from [FriendshipScreen] so tests and
 * goldens hand over a state. [menu] is the model's ([FriendshipListModel.menu]); [onToggle] gets a villager id.
 */
@Composable
internal fun FriendshipList(
    state: FriendshipListState?,
    menu: ListDisplayOptionsMenu,
    farmName: String?,
    search: String,
    onSearchChange: (String) -> Unit,
    onToggle: (id: String) -> Unit,
    onOpen: (FriendshipRow) -> Unit,
    onEmptyState: (ListEmptyState) -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    val options by menu.options.collectAsState()
    val layout = remember(menu, options) { menu.layout(FriendshipMetric.PILL_SECTIONS) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(FriendshipStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            StardewListScreen(
                placeholder = FriendshipListModel.PLACEHOLDER,
                search = search,
                onSearchChange = onSearchChange,
                changedCount = layout.changedCount,
                onOpenSheet = { sheetOpen = true },
                pills = layout.pillSections(),
                onSelectPill = { section, choice -> layout.select(section, choice) },
                emptyState = state?.emptyState,
                onEmptyState = onEmptyState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                stardewColumnItems(state?.rows.orEmpty(), "friendship", key = { FriendshipMetric.rowTag(it.id) }) { row, _ ->
                    FriendshipRowItem(row, onToggle = { onToggle(row.id) }, onOpen = { onOpen(row) })
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = FriendshipMetric.PILL_SECTIONS)
    }
}

/**
 * One villager's row (iOS `FriendshipRowView`): the box while the villager is around, the face, the name, then the
 * tags. One TalkBack stop read "Abigail, 6 of 10 hearts, 1 of 2 gifts this week, …", "Done" or "Not done", with "Mark
 * done" / "Mark not done" for the box; activating it opens the villager's page.
 */
@Composable
private fun FriendshipRowItem(row: FriendshipRow, onToggle: () -> Unit, onOpen: () -> Unit) {
    val isChecked = row.isChecked
    StardewRow(
        title = row.name,
        sprite = row.name,
        showsSprite = true,
        isChecked = isChecked,
        accessory = StardewRowAccessory.Opens,
        onToggle = if (isChecked != null) onToggle else null,
        onOpen = onOpen,
        tags = FriendshipText.tags(row).map { tag -> FriendshipMetric.stat(tag) },
        modifier = Modifier.testTag(FriendshipMetric.rowTag(row.id)).stardewRowInset(),
    )
}

/** The tracker's fixed values. */
object FriendshipMetric {
    /** iOS hands `StardewListScreen` no `pills`: every section is in the sheet. */
    val PILL_SECTIONS: List<String> = emptyList()

    /** A row's test tag (iOS `friendship.row.<id>`); its content description starts with the villager's name. */
    fun rowTag(id: String): String = "friendship.row.$id"

    /** The art a tag draws, by iOS asset name (iOS `FriendshipArt`). */
    fun art(icon: FriendshipTag.Icon): String = when (icon) {
        FriendshipTag.Icon.HEART -> "Friendship_Icon"
        FriendshipTag.Icon.GIFT -> "Gift_Icon"
        FriendshipTag.Icon.BIRTHDAY -> "CakeIcon"
    }

    /** [tag] as the row's `tags` variant draws and reads it. */
    fun stat(tag: FriendshipTag): StardewRowStat = StardewRowStat(
        icon = tag.icon?.let(::art),
        text = tag.text,
        spokenLabel = tag.spoken.takeIf { it != tag.text },
    )
}

/** The words the Friendship screens say. English only until the languages ticket (S9, decision D9). */
object FriendshipStrings {
    /** The bar title, the hub row's own words (iOS `FriendshipFeatureFactory.title`). */
    val TITLE: String get() = tr("Friendship")
}
