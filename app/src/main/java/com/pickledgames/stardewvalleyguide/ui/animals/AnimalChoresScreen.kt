package com.pickledgames.stardewvalleyguide.ui.animals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.animals.AnimalChoresModel
import com.pickledgames.stardewvalleyguide.animals.AnimalChoresState
import com.pickledgames.stardewvalleyguide.animals.AnimalChoresText
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * Today's chores, the Animals root, `animals` on any tab (ASV-467): iOS `AnimalChoresHostingController` /
 * `AnimalChoresView` / `AnimalChoresRows` (`Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalsFeature.swift:95-106`,
 * `AnimalsViews.swift:20-83` at `034ccf35`) over ASV-465's [AnimalChoresModel]. The bar "Animals" with the farm line,
 * then the list (saved list `animals.chores`, "Search chores", Sort and Completed in the sheet), in iOS's order: the
 * "My animals" row (the animal count under it; it pushes `animals/roster` on [tab]); with no animal the message row
 * "No animals yet…"; else the card (the day's count, "Mark all petted"), the "Animals kept inside" switch, then one
 * plank per building (Pets last) over its chores. An empty state (every chore done and hidden, or a search with no
 * match) takes the place of all of them, as iOS `StardewListScreen` draws it.
 *
 * - A chore's box and its row both tick it ([AnimalChoresModel.toggle]; a null answer, a chore no longer today's, is
 *   nothing to do); "Mark all petted" is [AnimalChoresModel.markAllPetted]; the switch hands its new value to
 *   [AnimalChoresModel.setKeptInside] (an absolute write). Each is an edit a quick Back press cannot cancel
 *   ([launchEdit], A13). Next day clears the chores in the store (ASV-465); this screen only reads and ticks.
 * - The model is the group's ([rememberAnimalsSource], A14), built once in the holder with its scope: Back from My
 *   animals keeps the options, the search and the scroll. Each time the screen comes into view it re-reads its saved
 *   options (iOS `viewWillAppear`).
 * - The model's way to My animals ([AnimalChoresModel.openRoster]) is set while this screen is drawn and dropped once
 *   it leaves (covered or popped), so the holder keeps no navigator of a screen not drawn.
 * - Until the tables are loaded and the farm read once, only the bar and the list's header draw (LANES rule 6): no
 *   count, no "0 animals".
 *
 * No Report button (LANES rule 7). Co-op (ASV-481, iOS `coopScoped(.animals, …)`, `AppShellCoordinator.swift:768`): on a
 * farm with more than one player the bar carries the player switcher ([CoopScreen.ANIMALS]: the three animal domains are
 * shared, A20, but `professionToggles` is a player's own), never the Shared badge; drawn in place of a missing page
 * ([AnimalsRootInPlace]) it carries it too. My animals, the pages and the editor carry no co-op item. The group's holder
 * keys on no player.
 */
@Composable
fun AnimalChoresScreen(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberAnimalsSource(deps, tab)
    val source by holder.source.collectAsState()
    val model = source?.chores
    if (model != null) {
        LifecycleResumeEffect(model) {
            model.menu.reload()
            onPauseOrDispose { }
        }
        val currentDeps by rememberUpdatedState(deps)
        val openRoster: () -> Unit = remember(model, tab) { { currentDeps.push(AnimalsRoutes.roster(tab)) } }
        // The model outlives this screen (it is the group's): the opener is this screen's only while it is drawn. It
        // is dropped by identity, so a screen fading out never drops the opener of the one drawn after it.
        DisposableEffect(model, openRoster) {
            model.openRoster = openRoster
            onDispose { if (model.openRoster === openRoster) model.openRoster = null }
        }
    }
    val state = model?.state?.collectAsState()?.value
    val scope = rememberCoroutineScope()
    AnimalChores(
        state = state,
        menu = model?.menu,
        farmName = rememberShellFarmName(),
        coop = rememberCoopChrome(CoopScreen.ANIMALS),
        onSearch = { text -> model?.search?.value = text },
        onResolve = { empty -> model?.resolve(empty) },
        onOpenRoster = { model?.openMyAnimals() },
        onToggle = { id -> if (model != null) scope.launchEdit { model.toggle(id) } },
        onMarkAllPetted = { if (model != null) scope.launchEdit { model.markAllPetted() } },
        onKeptInside = { on -> if (model != null) scope.launchEdit { model.setKeptInside(on) } },
        modifier = modifier,
    )
}

/**
 * The bar and the list under it: [state] null or not loaded draws the header alone (LANES rule 6), [menu] null until the
 * model is built. The search text is held here (saved) and handed to the model through [onSearch]; the empty row's
 * "clear the search" clears it here, its "show completed" goes to the model ([onResolve]). [coop] is the bar's co-op
 * item (the switcher on a co-op farm, else null).
 */
@Composable
internal fun AnimalChores(
    state: AnimalChoresState?,
    menu: ListDisplayOptionsMenu?,
    farmName: String?,
    coop: CoopChrome?,
    onSearch: (String) -> Unit,
    onResolve: (ListEmptyState) -> Unit,
    onOpenRoster: () -> Unit,
    onToggle: (String) -> Unit,
    onMarkAllPetted: () -> Unit,
    onKeptInside: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    // The field goes to the model only when it changes (or the model arrives): a popped list still composed through
    // the NavHost crossfade never writes its own text again over a new entry's.
    val currentOnSearch by rememberUpdatedState(onSearch)
    LaunchedEffect(menu, search) { currentOnSearch(search) }
    val shown = rememberCaughtUp(state?.takeIf { it.isLoaded }, search) { it.search }
    val layout = menu?.let { rememberAnimalsLayout(it) }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(AnimalChoresMetric.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            StardewListScreen(
                placeholder = AnimalChoresText.PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout?.changedCount ?: 0,
                onOpenSheet = { if (menu != null) sheetOpen = true },
                emptyState = shown?.emptyState,
                onEmptyState = { empty ->
                    if (empty == ListEmptyState.NoMatches) search = "" else onResolve(empty)
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (shown == null) return@StardewListScreen
                item(key = AnimalChoresMetric.ROSTER_TAG) {
                    StardewRow(
                        title = AnimalChoresText.ROSTER_TITLE,
                        subtitle = shown.rosterSubtitle,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = onOpenRoster,
                        modifier = Modifier.testTag(AnimalChoresMetric.ROSTER_TAG).stardewRowInset(),
                    )
                }
                if (shown.hasNone) {
                    item(key = AnimalChoresMetric.NONE_TAG) {
                        StardewCenteredRow(
                            AnimalChoresText.NONE_YET,
                            Modifier.testTag(AnimalChoresMetric.NONE_TAG).stardewRowInset(),
                        )
                    }
                    return@StardewListScreen
                }
                item(key = AnimalChoresMetric.LEFT_TAG) {
                    StardewCard(Modifier.stardewRowInset().padding(vertical = StardewSpace.s)) {
                        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                            Text(
                                shown.leftText,
                                style = StardewTheme.textStyle(StardewTextRole.Body),
                                modifier = Modifier.testTag(AnimalChoresMetric.LEFT_TAG),
                            )
                            StardewButton(
                                title = AnimalChoresText.MARK_ALL_PETTED,
                                onClick = onMarkAllPetted,
                                modifier = Modifier.fillMaxWidth().testTag(AnimalChoresMetric.MARK_ALL_TAG),
                            )
                        }
                    }
                }
                item(key = AnimalChoresMetric.KEPT_INSIDE_TAG) {
                    StardewSwitch(
                        title = AnimalChoresText.KEPT_INSIDE,
                        checked = shown.keptInside,
                        onCheckedChange = onKeptInside,
                        modifier = Modifier.testTag(AnimalChoresMetric.KEPT_INSIDE_TAG).stardewRowInset(),
                    )
                }
                shown.sections.forEach { section ->
                    item(key = "animals.chores.section.${section.id}") {
                        StardewPlank(StardewPlankForm.Plain(section.title), Modifier.stardewRowInset())
                    }
                    stardewColumnItems(section.rows, "animals.chores.${section.id}", key = { AnimalChoresMetric.choreTag(it.id) }) { row, _ ->
                        StardewRow(
                            title = row.title,
                            subtitle = row.subtitle,
                            isChecked = row.isChecked,
                            accessory = StardewRowAccessory.InPlace,
                            onToggle = { onToggle(row.id) },
                            onOpen = { onToggle(row.id) },
                            modifier = Modifier.testTag(AnimalChoresMetric.choreTag(row.id)).stardewRowInset(),
                        )
                    }
                }
            }
        }
    }
    if (sheetOpen && menu != null) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false })
    }
}

/**
 * [state] once it may be drawn, else null (the header alone). A group's model outlives a list entry, so a list opened
 * again can find it still holding an earlier entry's search: until the state carries this screen's [search] once,
 * nothing of it draws, so an entry never draws another visit's results. Then it latches, so typing never blanks the
 * list between a keystroke and the model's answer (as `MachineList`).
 */
@Composable
internal fun <S : Any> rememberCaughtUp(state: S?, search: String, searchOf: (S) -> String): S? {
    var caughtUp by remember { mutableStateOf(false) }
    val shown = state?.takeIf { caughtUp || searchOf(it) == search }
    if (shown != null && !caughtUp) SideEffect { caughtUp = true }
    return shown
}

/** [menu]'s sheet split (no pills), redrawn on a saved choice. */
@Composable
internal fun rememberAnimalsLayout(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Layout {
    val options by menu.options.collectAsState()
    val revision by menu.revision.collectAsState()
    return remember(menu, options, revision, LocalConfiguration.current) { menu.layout() }
}

/** The chores' words and tags (the tags are iOS's accessibility identifiers). */
object AnimalChoresMetric {
    /** The root's bar title, the Farm hub row's title (iOS `AnimalsFeatureFactory.title`). */
    val TITLE: String get() = tr("Animals")

    /** The "My animals" row (iOS `animals.myAnimals`). */
    const val ROSTER_TAG: String = "animals.myAnimals"

    /** The day's count in the card (iOS `animals.choresLeft`). */
    const val LEFT_TAG: String = "animals.choresLeft"

    /** "Mark all petted". */
    const val MARK_ALL_TAG: String = "animals.markAllPetted"

    /** "Animals kept inside". */
    const val KEPT_INSIDE_TAG: String = "animals.keptInside"

    /** The message row of a farm with no animal. */
    const val NONE_TAG: String = "animals.noneYet"

    /** Every chore row's tag prefix. */
    const val CHORE_PREFIX: String = "animals.chore."

    /** The row of chore [id] (iOS `animals.chore.<id>`). */
    fun choreTag(id: String): String = "$CHORE_PREFIX$id"
}
