package com.pickledgames.stardewvalleyguide.ui.animals

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterModel
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterRow
import com.pickledgames.stardewvalleyguide.animals.AnimalRosterState
import com.pickledgames.stardewvalleyguide.animals.AnimalsText
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileMenu
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileMenuAction
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.noteDrags
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * My animals, `animals/roster` on any tab (ASV-467): iOS `AnimalRosterHostingController` / `AnimalRosterView` /
 * `AnimalRosterRows` (`Packages/AnimalsFeature/Sources/AnimalsFeature/AnimalsFeature.swift:108-121`,
 * `AnimalsViews.swift:86-135` at `034ccf35`) over ASV-466's [AnimalRosterModel]. The bar "My animals" with the farm
 * line, then the list (saved list `animals.roster`, "Search animals", Sort only in the sheet: nothing here is
 * completed), in iOS's order (`AnimalsViews.swift:113-134`): "Add animal" always first, during a search too (it pushes
 * `animals/edit/new` on [tab]); the message row "No animals yet…" when the farm has none; then one plank per building
 * (Pets last) over its entries. A search with no match draws the empty state in place of all of them, as iOS
 * `StardewListScreen` does.
 *
 * - A row pushes its entry's page `animals/entry/{id}` on [tab]. "Remove animal" is the row's long-press menu item and
 *   a TalkBack custom action: [AnimalRosterModel.remove] on the farm current when the write runs, with no
 *   confirmation, as iOS; an edit a quick Back press cannot cancel ([launchEdit], A13).
 * - The model is the group's ([rememberAnimalsSource], A14), built once in the holder with its scope, so the chores
 *   beneath read the same store. Its openers ([AnimalRosterModel.openEntry], [AnimalRosterModel.openEditor]) are set
 *   while this screen is drawn and dropped once it leaves (covered by a page, or popped).
 * - Until the tables are loaded and the roster read once, only the bar and the list's header draw (LANES rule 6); so
 *   too on an entry opened again, until the shared model's state carries this entry's (empty) search.
 *
 * No Report button (LANES rule 7). No co-op item: iOS mounts the player switcher on roots only (`coopScoped(.animals, …)`
 * on the Animals root, [AnimalChoresScreen]), and My animals is a pushed page (LANES rule 15); the roster is shared besides
 * (A20).
 */
@Composable
fun AnimalRosterScreen(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberAnimalsSource(deps, tab)
    val source by holder.source.collectAsState()
    val model = source?.roster
    if (model != null) {
        LifecycleResumeEffect(model) {
            model.menu.reload()
            onPauseOrDispose { }
        }
        val currentDeps by rememberUpdatedState(deps)
        val openEntry: (String) -> Unit = remember(model, tab) { { id -> currentDeps.push(AnimalsRoutes.entry(tab, id)) } }
        val openEditor: () -> Unit = remember(model, tab) { { currentDeps.push(AnimalsRoutes.edit(tab)) } }
        // The model outlives this screen (it is the group's): the openers are this screen's only while it is drawn.
        // They are dropped by identity, so a roster fading out never drops the openers of one opened after it.
        DisposableEffect(model, openEntry, openEditor) {
            model.openEntry = openEntry
            model.openEditor = openEditor
            onDispose {
                if (model.openEntry === openEntry) model.openEntry = null
                if (model.openEditor === openEditor) model.openEditor = null
            }
        }
    }
    val state = model?.state?.collectAsState()?.value
    val scope = rememberCoroutineScope()
    AnimalRoster(
        state = state,
        menu = model?.menu,
        farmName = rememberShellFarmName(),
        onSearch = { text -> model?.search?.value = text },
        onAdd = { model?.openAdd() },
        onOpen = { id -> model?.open(id) },
        onRemove = { id -> if (model != null) scope.launchEdit { model.remove(id) } },
        modifier = modifier,
    )
}

/**
 * The bar and the list under it: [state] null or not loaded draws the header alone (LANES rule 6), [menu] null until the
 * model is built. The search text is held here (saved) and handed to the model through [onSearch]; the empty row
 * clears it here.
 */
@Composable
internal fun AnimalRoster(
    state: AnimalRosterState?,
    menu: ListDisplayOptionsMenu?,
    farmName: String?,
    onSearch: (String) -> Unit,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val currentOnSearch by rememberUpdatedState(onSearch)
    LaunchedEffect(menu, search) { currentOnSearch(search) }
    val shown = rememberCaughtUp(state?.takeIf { it.isLoaded }, search) { it.search }
    val layout = menu?.let { rememberAnimalsLayout(it) }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(AnimalsText.ROSTER_SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            StardewListScreen(
                placeholder = AnimalsText.ROSTER_PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout?.changedCount ?: 0,
                onOpenSheet = { if (menu != null) sheetOpen = true },
                emptyState = shown?.emptyState,
                // The roster's only empty state is a search with no match: its way out clears the field.
                onEmptyState = { search = "" },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (shown == null) return@StardewListScreen
                item(key = AnimalRosterMetric.ADD_TAG) {
                    StardewRow(
                        title = AnimalsText.ADD_ANIMAL,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = onAdd,
                        modifier = Modifier.testTag(AnimalRosterMetric.ADD_TAG).stardewRowInset(),
                    )
                }
                if (shown.hasNone) {
                    item(key = AnimalRosterMetric.NONE_TAG) {
                        StardewCenteredRow(
                            AnimalsText.ROSTER_NONE_YET,
                            Modifier.testTag(AnimalRosterMetric.NONE_TAG).stardewRowInset(),
                        )
                    }
                }
                shown.sections.forEach { section ->
                    item(key = "animals.roster.section.${section.id}") {
                        StardewPlank(StardewPlankForm.Plain(section.title), Modifier.stardewRowInset())
                    }
                    stardewColumnItems(section.rows, "animals.roster.${section.id}", key = { AnimalRosterMetric.entryTag(it.id) }) { row, _ ->
                        AnimalRosterEntryRow(row, onOpen = { onOpen(row.id) }, onRemove = { onRemove(row.id) })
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
 * One entry (iOS `AnimalsViews.swift:122-129`): a glass row, one TalkBack stop, whose tap opens the entry; a long press
 * opens a one-item menu, "Remove animal" (iOS `.contextMenu`; drawn with [StardewTileMenu], the app's long-press
 * menu), which is also the row's custom action. The row's own tap is not handed to [StardewRow]: its plain tap would
 * take the press before the long press is seen, so the tap and the long press are one gesture here.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnimalRosterEntryRow(row: AnimalRosterRow, onOpen: () -> Unit, onRemove: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    // The row's tap is here, not the row's own, so its drag flag is too (BACKLOG 15.28).
    val dragged = remember { BooleanArray(1) }
    Box(Modifier.stardewRowInset()) {
        StardewRow(
            title = row.title,
            subtitle = row.subtitle,
            accessory = StardewRowAccessory.Opens,
            actions = listOf(CustomAccessibilityAction(AnimalsText.REMOVE_ANIMAL) { onRemove(); true }),
            modifier = Modifier
                .testTag(AnimalRosterMetric.entryTag(row.id))
                .noteDrags(dragged)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onLongClick = { menuOpen = true },
                    onClick = { if (!dragged[0]) onOpen() },
                ),
        )
        if (menuOpen) {
            StardewTileMenu(
                listOf(StardewTileMenuAction(AnimalsText.REMOVE_ANIMAL, onClick = onRemove)),
                onDismiss = { menuOpen = false },
            )
        }
    }
}

/** The roster's tags (iOS's accessibility identifiers). */
object AnimalRosterMetric {
    /** The "Add animal" row (iOS `animals.add`). */
    const val ADD_TAG: String = "animals.add"

    /** The message row of a farm with no animal. */
    const val NONE_TAG: String = "animals.roster.noneYet"

    /** Every entry row's tag prefix. */
    const val ENTRY_PREFIX: String = "animals.entry."

    /** The row of entry [id] (iOS `animals.entry.<id>`). */
    fun entryTag(id: String): String = "$ENTRY_PREFIX$id"
}
