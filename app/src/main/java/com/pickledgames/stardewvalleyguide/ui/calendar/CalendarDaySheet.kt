package com.pickledgames.stardewvalleyguide.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.calendar.CalendarDaySheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset

/*
 * ASV-507: a day's sheet, iOS `CalendarDaySheetView` (`Packages/CalendarFeature/Sources/CalendarFeature/
 * CalendarViews.swift:355-401` at `034ccf35`), presented over the Calendar while `CalendarModel.daySheet` is non-null
 * (iOS `.sheet(item: $viewModel.daySheet)` with the `[.medium, .large]` detents, `:29-32`). Its content rules are
 * ASV-505's [CalendarDaySheet].
 */

/** The sheet's words and tags. */
object CalendarDaySheetMetric {
    /** iOS `CalendarDaySheetView.doneTitle`. */
    const val DONE_TITLE: String = "Done"

    const val SHEET_TAG: String = "calendar.daySheet"
    const val FACTS_TAG: String = "calendar.daySheet.facts"

    /** A row's tag, by its place in the sheet (two rows can share a title). */
    fun rowTag(index: Int): String = "calendar.daySheet.row.$index"
}

/**
 * [sheet] as a bottom sheet that opens at half the screen and drags up to full height (iOS's `.medium` and `.large`
 * detents; the drag handle shows, as iOS's automatic grabber does on a resizable sheet). A row tap calls [onPerform]
 * alone (`CalendarModel.perform` closes the sheet itself, then pushes: nothing goes back); "Done", a swipe down, a tap
 * on the scrim and Back call [onClose].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarDaySheetView(sheet: CalendarDaySheet, onPerform: (CalendarDaySheet.Row) -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(),
        shape = StardewFilterSheetMetric.shape,
        containerColor = StardewFilterSheetMetric.containerColor(),
        // Drawn inside the backdrop, so the art reaches the sheet's top edge (iOS's grabber sits on the content).
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().stardewBackground(), horizontalAlignment = Alignment.CenterHorizontally) {
            BottomSheetDefaults.DragHandle()
            CalendarDaySheetContent(sheet, onPerform, onClose, Modifier.verticalScroll(rememberScrollState()))
        }
    }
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
