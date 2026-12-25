package com.pickledgames.stardewvalleyguide.ui.farm

import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.safeDrawing
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.farm.FarmsListRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.askBubblePadding

/**
 * The Farms list (ASV-402), iOS `FarmCreationListViewController` (`Packages/FarmCreationFeature/Sources/
 * FarmCreationFeature/FarmCreationListViewController.swift` at `034ccf35`), the Farm hub's "Farms" row, on [tab]:
 *
 * - the bar "Farms"; the plank "Your Farms"; one centred row per farm, in iOS's order (by name), its display name over
 *   its type line ("Standard Farm", "Beach Farm · Current"), the current farm `selected`;
 * - "Add New Farm" under the last row, opening the editor for a new farm;
 * - a tap on the current farm opens its editor; on another farm, a sheet titled with its name: "Switch to This Farm",
 *   "Edit Farm", "Cancel";
 * - a farm that may be deleted (not the primary) offers "Delete" by a swipe toward the leading edge or a long press,
 *   and as a TalkBack action; it deletes at once, with no confirmation (sprint-6a README decision 7).
 *
 * The model is the Farms group's one [FarmsListModel] ([rememberFarmsModel]). A switch (or deleting the current farm)
 * is seen by the shell through the current farm's id, which pops the other tabs; this screen reports nothing itself.
 * While the farms load, the list draws only its plank (LANES rule 6).
 */
@Composable
fun FarmsScreen(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val model = rememberFarmsModel(deps, tab)
    val rows by model.rows.collectAsState()
    FarmsContent(
        rows = rows,
        onAdd = { deps.push(FarmRoutes.editFarm(tab)) },
        onEdit = { id -> deps.push(FarmRoutes.editFarm(tab, id)) },
        onSwitch = { id -> model.switchTo(id) },
        onDelete = { id -> model.delete(id) },
        modifier = modifier,
    )
}

/**
 * The Farms list's drawing over [rows] (null while they load: the plank alone). Split from [FarmsScreen] so the
 * golden draws it without a shell. The open sheet's farm and the row showing its Delete are held in saved state.
 */
@Composable
internal fun FarmsContent(
    rows: List<FarmsListRow>?,
    onAdd: () -> Unit,
    onEdit: (id: Long) -> Unit,
    onSwitch: (id: Long) -> Unit,
    onDelete: (id: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sheetFarmId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteShownId by rememberSaveable { mutableStateOf<Long?>(null) }
    val sheetFarm = sheetFarmId?.let { id -> rows?.firstOrNull { it.id == id } }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(FarmsStrings.TITLE, Modifier.padding(vertical = StardewSpace.s))
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().testTag(FarmsMetric.LIST_TAG),
                contentPadding = askBubblePadding(),
            ) {
                item(key = "farms.plank") { StardewPlank(StardewPlankForm.Plain(FarmsStrings.YOUR_FARMS)) }
                if (rows != null) {
                    items(rows, key = { "farm.${it.id}" }) { row ->
                        FarmRow(
                            row = row,
                            deleteShown = deleteShownId == row.id,
                            onOpen = {
                                deleteShownId = null
                                if (row.isCurrent) onEdit(row.id) else sheetFarmId = row.id
                            },
                            onShowDelete = { shown -> deleteShownId = if (shown) row.id else null },
                            onDelete = {
                                deleteShownId = null
                                onDelete(row.id)
                            },
                        )
                    }
                    item(key = "farms.add") {
                        StardewButton(
                            FarmsStrings.ADD_NEW_FARM,
                            onClick = onAdd,
                            modifier = Modifier
                                .padding(start = StardewSpace.m, end = StardewSpace.m, top = StardewSpace.l, bottom = StardewSpace.s)
                                .testTag(FarmsMetric.ADD_TAG),
                        )
                    }
                }
            }
        }
        if (sheetFarm != null) {
            FarmActionsSheet(
                title = sheetFarm.title,
                onSwitch = {
                    sheetFarmId = null
                    onSwitch(sheetFarm.id)
                },
                onEdit = {
                    sheetFarmId = null
                    onEdit(sheetFarm.id)
                },
                onCancel = { sheetFarmId = null },
            )
        }
    }
}

/**
 * One farm (iOS `StardewRowContent(title:, variant: .centeredLines(typeLine))`): the display name in `rowTitle` over
 * the type line in `body`, both centred, on the row glass. One TalkBack stop, "Home Farm, Standard Farm · Current",
 * `selected` on the current farm, a button. A deletable farm's Delete shows after a swipe toward the leading edge or a
 * long press (iOS's swipe), and is also the row's TalkBack action.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FarmRow(
    row: FarmsListRow,
    deleteShown: Boolean,
    onOpen: () -> Unit,
    onShowDelete: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = StardewTheme.colors
    val swipe = if (row.canDelete) {
        Modifier.pointerInput(row.id) {
            var travel = 0f
            detectHorizontalDragGestures(
                onDragStart = { travel = 0f },
                onDragEnd = {
                    if (travel < -FarmsMetric.swipeDistance.toPx()) onShowDelete(true)
                    if (travel > FarmsMetric.swipeDistance.toPx()) onShowDelete(false)
                },
            ) { _, amount -> travel += amount }
        }
    } else {
        Modifier
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .stardewRowInset()
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .testTag(FarmsMetric.rowTag(row.id)),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StardewRowMetric.lineSpacing, Alignment.CenterVertically),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
                .background(colors.surfaceRow)
                .then(swipe)
                // Outside the clickable, so it replaces the clickable's own semantics (ASV-543): a farm that cannot be
                // deleted offers TalkBack no long-click action, as its long press does nothing. This also drops the
                // clickable's RequestFocus action and Focused state from the row's semantics; keyboard focus (the
                // clickable's focusable) and TalkBack focus are unaffected.
                .clearAndSetSemantics {
                    contentDescription = "${row.title}, ${row.typeLine}"
                    role = Role.Button
                    selected = row.isCurrent
                    onClick { onOpen(); true }
                    if (row.canDelete) {
                        onLongClick { onShowDelete(!deleteShown); true }
                        customActions = listOf(CustomAccessibilityAction(FarmsStrings.DELETE) { onDelete(); true })
                    }
                }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onOpen,
                    // A long press on a farm that cannot be deleted does nothing (it is not a tap).
                    onLongClick = { if (row.canDelete) onShowDelete(!deleteShown) },
                )
                .padding(horizontal = StardewRowMetric.paddingHorizontal, vertical = StardewRowMetric.paddingVertical),
        ) {
            Text(
                row.title,
                style = StardewTheme.textStyle(StardewTextRole.RowTitle),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                row.typeLine,
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (row.canDelete && deleteShown) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(start = StardewSpace.xs)
                    .defaultMinSize(minWidth = StardewRowMetric.minimumSide, minHeight = StardewRowMetric.minimumSide)
                    .background(FarmsMetric.deleteFill, RoundedCornerShape(StardewRadius.card))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onDelete,
                    )
                    .testTag(FarmsMetric.deleteTag(row.id))
                    .padding(horizontal = StardewSpace.m),
            ) {
                Text(
                    FarmsStrings.DELETE,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitleCompact).copy(color = Color.White),
                )
            }
        }
    }
}

/**
 * Another farm's sheet (iOS `presentActions`, a `UIAlertController` action sheet): titled with the farm's display name,
 * then "Switch to This Farm", "Edit Farm" and "Cancel", over a scrim whose tap (or Back) cancels, at the bottom, an
 * opaque `surfaceOnArt` card with the tint's words. A full-window [Dialog], as Kill goals' "Set kills" prompt (ASV-445):
 * the whole app under it is modal while it is open, the strip or sidebar and the shell's keys included (ASV-670).
 */
@Composable
private fun FarmActionsSheet(
    title: String,
    onSwitch: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
) {
    // Back handed to the activity (not the dialog's window) cancels too, never the screen under the sheet.
    BackHandler(onBack = onCancel)
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // The sheet draws its own scrim: the window's dim would darken twice.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        FarmActionsSheetContent(title, onSwitch, onEdit, onCancel, Modifier.fillMaxSize())
    }
}

/** The sheet's scrim and card, filling the dialog's window. */
@Composable
private fun FarmActionsSheetContent(
    title: String,
    onSwitch: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = StardewTheme.colors
    Box(contentAlignment = Alignment.BottomCenter, modifier = modifier) {
        Box(
            Modifier
                .matchParentSize()
                .background(FarmsMetric.scrim)
                .clearAndSetSemantics {}
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onCancel),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                // The dialog's window reaches under the bars and cutouts.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(StardewSpace.m)
                .widthIn(max = FarmsMetric.sheetMaxWidth)
                .fillMaxWidth()
                .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                .pointerInput(Unit) { detectTapGestures {} }
                .semantics { paneTitle = title }
                .testTag(FarmsMetric.SHEET_TAG)
                .padding(vertical = StardewSpace.s),
        ) {
            Text(
                title,
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.textSecondary),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s)
                    .semantics { heading() },
            )
            SheetAction(FarmsStrings.SWITCH_TO_THIS_FARM, onSwitch)
            SheetAction(FarmsStrings.EDIT_FARM, onEdit)
            SheetAction(FarmsStrings.CANCEL, onCancel)
        }
    }
}

@Composable
private fun SheetAction(title: String, onClick: () -> Unit) {
    val colors = StardewTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = StardewRowMetric.minimumSide)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
    ) {
        Text(
            title,
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = colors.tint, shadow = null),
            textAlign = TextAlign.Center,
        )
    }
}

/** The Farms list's metrics and test tags. */
internal object FarmsMetric {
    const val LIST_TAG: String = "farms_list"
    const val ADD_TAG: String = "farms_add"
    const val SHEET_TAG: String = "farms_sheet"

    fun rowTag(id: Long): String = "farms_row_$id"
    fun deleteTag(id: Long): String = "farms_delete_$id"

    /** How far a swipe travels before it shows (or hides) a row's Delete. */
    val swipeDistance = 48.dp

    /** iOS's destructive swipe action: system red. */
    val deleteFill = Color(0xFFFF3B30)

    /** Behind the sheet (Material's scrim: black at 32%, as the Set kills prompt's). */
    val scrim = Color.Black.copy(alpha = 0.32f)

    /** The sheet's widest (a phone's, never the whole tablet). */
    val sheetMaxWidth = 420.dp
}
