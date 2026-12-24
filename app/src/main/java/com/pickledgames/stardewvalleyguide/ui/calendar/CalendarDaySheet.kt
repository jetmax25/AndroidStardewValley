package com.pickledgames.stardewvalleyguide.ui.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.calendar.CalendarDaySheet
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * ASV-507: a day's sheet, iOS `CalendarDaySheetView` (`Packages/CalendarFeature/Sources/CalendarFeature/
 * CalendarViews.swift:355-401` at `034ccf35`), presented over the Calendar while `CalendarModel.daySheet` is non-null
 * (iOS `.sheet(item: $viewModel.daySheet)` with the `[.medium, .large]` detents, `:29-32`). Its content rules are
 * ASV-505's [CalendarDaySheet].
 */

/** The sheet's words and tags. */
object CalendarDaySheetMetric {
    /** iOS `CalendarDaySheetView.doneTitle`. */
    val DONE_TITLE: String get() = trc("CalendarFeature", "Done")

    /** The handle's TalkBack action labels: Material's own wording (`m3c_bottom_sheet_*`). */
    val DISMISS_ACTION: String get() = tr("Dismiss bottom sheet")
    val EXPAND_ACTION: String get() = tr("Expand bottom sheet")
    val COLLAPSE_ACTION: String get() = tr("Collapse bottom sheet")

    const val SHEET_TAG: String = "calendar.daySheet"
    const val FACTS_TAG: String = "calendar.daySheet.facts"
    const val BACKDROP_TAG: String = "calendar.daySheet.backdrop"
    const val HANDLE_TAG: String = "calendar.daySheet.handle"

    /** A row's tag, by its place in the sheet (two rows can share a title). */
    fun rowTag(index: Int): String = "calendar.daySheet.row.$index"
}

/**
 * [sheet] as a bottom sheet that opens at half the window and drags up to its full height (iOS's `.medium` and
 * `.large` detents): the backdrop fills the sheet's full height, so Material's half-height state exists whatever the
 * content's length. The drag handle shows, as iOS's automatic grabber does on a resizable sheet. A row tap calls
 * [onPerform] alone (`CalendarModel.perform` closes the sheet itself, then pushes: nothing goes back); "Done" and the
 * handle's Dismiss action slide the sheet down, then call [onClose]; a swipe down, a tap on the scrim and Back call
 * [onClose].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarDaySheetView(sheet: CalendarDaySheet, onPerform: (CalendarDaySheet.Row) -> Unit, onClose: () -> Unit) {
    val state = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val currentOnClose by rememberUpdatedState(onClose)
    val hideThenClose: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { currentOnClose() } }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = state,
        shape = StardewFilterSheetMetric.shape,
        containerColor = StardewFilterSheetMetric.containerColor(),
        // Drawn inside the backdrop, so the art reaches the sheet's top edge (iOS's grabber sits on the content).
        dragHandle = null,
        // The backdrop pads itself, so the art runs under the system bars.
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .stardewBackground()
                .windowInsetsPadding(BottomSheetDefaults.windowInsets)
                .testTag(CalendarDaySheetMetric.BACKDROP_TAG),
        ) {
            CalendarDaySheetHandle(state, scope, onDismiss = hideThenClose)
            CalendarDaySheetContent(sheet, onPerform, hideThenClose, Modifier.verticalScroll(rememberScrollState()))
        }
    }
}

/**
 * The drag handle as one TalkBack stop with the handle actions Material's own handle offers (Material's slot is not
 * used, so its semantics are added here), each with Material's own label ("Dismiss bottom sheet", "Expand bottom
 * sheet", "Collapse bottom sheet"): Dismiss ([onDismiss]); Expand at half height, Collapse at full height. A tap
 * cycles half to full and full to half, as iOS's grabber cycles the `.medium` and `.large` detents; it never dismisses
 * (Material 1.4.0's own handle dismisses on a tap at full height).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarDaySheetHandle(state: SheetState, scope: CoroutineScope, onDismiss: () -> Unit) {
    val expandSheet = { scope.launch { state.expand() }; true }
    val collapseSheet = { scope.launch { state.partialExpand() }; true }
    BottomSheetDefaults.DragHandle(
        Modifier
            .testTag(CalendarDaySheetMetric.HANDLE_TAG)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (state.currentValue == SheetValue.Expanded) collapseSheet() else expandSheet()
            }
            .semantics(mergeDescendants = true) {
                dismiss(label = CalendarDaySheetMetric.DISMISS_ACTION) { onDismiss(); true }
                when (state.currentValue) {
                    SheetValue.PartiallyExpanded ->
                        expand(label = CalendarDaySheetMetric.EXPAND_ACTION, action = expandSheet)
                    SheetValue.Expanded ->
                        collapse(label = CalendarDaySheetMetric.COLLAPSE_ACTION, action = collapseSheet)
                    SheetValue.Hidden -> Unit
                }
            },
    )
}

/**
 * The sheet's content (iOS `CalendarDaySheetView.content`): the date's plank ("Spring 7 · Sunday"), a row per
 * [CalendarDaySheet.rows] (one TalkBack stop named by its title, a button that opens), the facts in one
 * [StardewFactCard] (one stop) when there are any, then "Done".
 */
@Composable
fun CalendarDaySheetContent(
    sheet: CalendarDaySheet,
    onPerform: (CalendarDaySheet.Row) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = modifier
            .fillMaxWidth()
            .testTag(CalendarDaySheetMetric.SHEET_TAG)
            .padding(vertical = StardewSpace.m),
    ) {
        StardewPlank(StardewPlankForm.Plain(sheet.title))
        Column(Modifier.fillMaxWidth().stardewRowInset()) {
            // Keyed by place, never by the title: two rows can read alike.
            sheet.rows.forEachIndexed { index, row ->
                key(index) {
                    StardewRow(
                        title = row.title,
                        subtitle = row.subtitle,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = { onPerform(row) },
                        modifier = Modifier.testTag(CalendarDaySheetMetric.rowTag(index)),
                    )
                }
            }
        }
        if (sheet.facts.isNotEmpty()) {
            // One block of facts, one stop (iOS `.accessibilityElement(children: .combine)`).
            StardewFactCard(sheet.facts, Modifier.stardewRowInset().testTag(CalendarDaySheetMetric.FACTS_TAG))
        }
        Box(Modifier.stardewRowInset()) { CalendarButton(CalendarDaySheetMetric.DONE_TITLE, onClose) }
    }
}
