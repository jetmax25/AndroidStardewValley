package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * The "Sort & filter" sheet (`chrome.sheet`): every section of [menu] the list header does not show as a pill row,
 * each a heading over its choices as [StardewPill]s that wrap onto further lines. A pill calls the same
 * [ListDisplayOptionsMenu.Choice.select] the inline pills call, so the sheet saves the same entry (a saved menu) or
 * changes only this session's options (a [ListDisplayOptionsMenu.isSessionOnly] menu, which writes nothing).
 *
 * As iOS: no switch (a two-way section is two pills), no title, no Done or close button and no drag handle; it is
 * closed by a swipe down, a tap on the scrim, or Back, each of which calls [onDismiss]. It opens at half the screen
 * height and stays there (iOS's one `.medium` detent), its sections scrolling inside. A pill shows the menu's words
 * ("Hide completed"), not the pill row's shorter word ("Missing").
 *
 * [pills] are the section keys the list header shows inline (as given to [ListDisplayOptionsMenu.layout]); none puts
 * every section here.
 *
 * A screen opens it from the header's "Sort & filter" button:
 * ```
 * var sheetOpen by rememberSaveable { mutableStateOf(false) }
 * StardewListScreen(…, changedCount = layout.changedCount, onOpenSheet = { sheetOpen = true })
 * if (sheetOpen) StardewFilterSheet(menu, pills, onDismiss = { sheetOpen = false })
 * ```
 * or draws the button and the sheet together with the `StardewSortAndFilterButton(menu, pills)` overload.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewFilterSheet.swift` (`present`, lines 5-24, 64-81)
 * and `StardewChrome.sheet` at `034ccf35`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StardewFilterSheet(
    menu: ListDisplayOptionsMenu,
    onDismiss: () -> Unit,
    pills: List<String> = emptyList(),
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val height = with(LocalDensity.current) {
        (LocalWindowInfo.current.containerSize.height * StardewFilterSheetMetric.DETENT_FRACTION).toDp()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = StardewFilterSheetMetric.shape,
        containerColor = StardewFilterSheetMetric.containerColor(),
        dragHandle = null,
    ) {
        StardewFilterSheetContent(
            menu = menu,
            pills = pills,
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .verticalScroll(rememberScrollState()),
        )
    }
}

/**
 * The sheet's sections without the sheet around them (iOS `StardewFilterSheetContent`): each section's title in the
 * body role as a heading, `space.s` above its pills; `space.xl` between sections; `space.l` around. Redrawn whenever
 * [menu]'s options change or the feature calls [ListDisplayOptionsMenu.refresh] (a session filter changed). Tagged
 * [StardewFilterSheetMetric.TEST_TAG] (iOS `list_display_options_sheet`).
 */
@Composable
fun StardewFilterSheetContent(
    menu: ListDisplayOptionsMenu,
    modifier: Modifier = Modifier,
    pills: List<String> = emptyList(),
) {
    // Read so a choice, or the feature's `menu.refresh()` after a session filter changes, redraws the sections; the
    // layout reads the menu's current state.
    menu.options.collectAsState().value
    menu.revision.collectAsState().value
    val sections = menu.layout(pills).sheet
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xl),
        modifier = modifier
            .testTag(StardewFilterSheetMetric.TEST_TAG)
            .padding(StardewSpace.l),
    ) {
        sections.forEach { section ->
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    section.title,
                    style = StardewTheme.textStyle(StardewTextRole.Body),
                    modifier = Modifier.semantics { heading() },
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    section.choices.forEach { choice ->
                        StardewPill(StardewPillChoice(choice.title, choice.isOn, choice.icon), onSelect = choice.select)
                    }
                }
            }
        }
    }
}

/**
 * "Sort & filter · n" for [menu], opening the [StardewFilterSheet] when tapped: the existing
 * [StardewSortAndFilterButton] with its count set to the sheet sections off their default
 * ([ListDisplayOptionsMenu.Layout.changedCount]). [pills] are the section keys the header shows inline. Draws nothing
 * while the sheet would be empty (iOS hides the button then).
 */
@Composable
fun StardewSortAndFilterButton(
    menu: ListDisplayOptionsMenu,
    modifier: Modifier = Modifier,
    pills: List<String> = emptyList(),
) {
    menu.options.collectAsState().value
    menu.revision.collectAsState().value
    val layout = menu.layout(pills)
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    if (layout.showsSheetButton) {
        StardewSortAndFilterButton(layout.changedCount, onClick = { sheetOpen = true }, modifier = modifier)
    }
    if (sheetOpen) StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = pills)
}

/** The sheet's chrome (`chrome.sheet`, iOS 18–25 fallback column). */
object StardewFilterSheetMetric {
    /** The sheet's content tag. iOS: `StardewFilterSheet.accessibilityIdentifier`. */
    const val TEST_TAG: String = "list_display_options_sheet"

    /** The sheet's height as a share of the screen's: iOS `chrome.sheet` opens at `.medium` only. */
    const val DETENT_FRACTION: Float = 0.5f

    /**
     * The sheet's top corners: [StardewRadius.plate] (10), as the iOS 18–25 system sheet's, not Material's 28. The
     * bottom sits on the screen's edge.
     */
    val shape: Shape = RoundedCornerShape(topStart = StardewRadius.plate, topEnd = StardewRadius.plate)

    /**
     * What the sheet draws: [StardewColors.surfaceCard] (translucent) over the system sheet's own opaque material,
     * which Android has none of, so the iOS system sheet's background stands in for it: white in light, the elevated
     * system background `#1C1C1E` in dark. Opaque, so the list never shows through the sheet.
     */
    @Composable
    @ReadOnlyComposable
    fun containerColor(): Color =
        StardewTheme.colors.surfaceCard.compositeOver(if (StardewTheme.isDark) SYSTEM_SHEET_DARK else SYSTEM_SHEET_LIGHT)

    /** iOS `systemBackground`, light. */
    private val SYSTEM_SHEET_LIGHT = Color.White

    /** iOS `systemBackground` at the elevated level (a sheet), dark. */
    private val SYSTEM_SHEET_DARK = Color(0xFF1C1C1E)
}
