package com.pickledgames.stardewvalleyguide.ui.calendar

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.calendar.CalendarCell
import com.pickledgames.stardewvalleyguide.calendar.CalendarModel
import com.pickledgames.stardewvalleyguide.calendar.CalendarModelState
import com.pickledgames.stardewvalleyguide.calendar.CalendarText
import com.pickledgames.stardewvalleyguide.calendar.CalendarUpcomingDay
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSortAndFilterButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.scaledSize
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/*
 * ASV-506: the Calendar, iOS `CalendarScreen` and its parts (`Packages/CalendarFeature/Sources/CalendarFeature/
 * CalendarViews.swift:12-353` at `034ccf35`) over ASV-504/505's [CalendarModel], top to bottom: the controls row ("Sort &
 * filter" only, no search), the "Festivals" row, "Upcoming 7 days", the season header and its paging buttons, the
 * weekday heads and the 28 cells. A cell or an Upcoming row opens its day ([CalendarModel.select], [CalendarModel.open]);
 * the day sheet is [CalendarDaySheetView] (ASV-507). The route (`CalendarRoutes.kt`) builds the model and sets its
 * openers.
 */

/** The screen's sizes and tags (iOS `CalendarMetric` and the views' accessibility identifiers). */
object CalendarScreenMetric {
    /** A control's hit target, at least 44 dp (iOS `CalendarMetric.target`). */
    val target = StardewRowMetric.minimumSide

    /** A cell's least height: one and a half targets (iOS `CalendarMetric.target * 1.5`). */
    val cellMinimumHeight = target * 1.5f

    /** A kind icon's side before the text size grows it (iOS `@ScaledMetric iconSide = 14`). */
    val iconSide = 14.dp

    /**
     * A pressed cell's opacity, background and outline with it. iOS's cell is a `.buttonStyle(.plain)` button
     * (`CalendarViews.swift:290`), whose pressed dimming the system draws: no iOS source states the amount.
     */
    const val PRESSED_ALPHA: Float = 0.75f

    /** The most kind icons a cell draws; past it, "+n" (iOS `CalendarMetric.iconsPerCell`). */
    const val ICONS_PER_CELL: Int = 3

    /** How far a weekday head, a day number or "+n" shrinks before it would overflow (iOS `minimumScaleFactor(0.5)`). */
    const val MINIMUM_TEXT_SCALE: Float = 0.5f

    const val ROOT_TAG: String = "calendar.root"
    const val CONTROLS_TAG: String = "calendar.controls"
    const val FESTIVALS_TAG: String = "calendar.festivals"
    const val UPCOMING_EMPTY_TAG: String = "calendar.upcoming.empty"
    const val HEADER_TAG: String = "calendar.header"
    const val GRID_TAG: String = "calendar.grid"

    fun upcomingTag(day: CalendarUpcomingDay): String = "calendar.upcoming.${day.id}"

    fun dayTag(day: Int): String = "calendar.day.$day"

    fun buttonTag(title: String): String = "calendar.button.$title"
}

/**
 * The iOS asset names of the sprites a cell draws, in order. For tests: the cell's children stay in the unmerged tree
 * under `clearAndSetSemantics`, but drawn art has no tag or description to find it by, so the cell's one node records
 * what it drew, as iOS's bed records the images asked for.
 */
val CalendarCellSprites = SemanticsPropertyKey<List<String>>("CalendarCellSprites")
private var SemanticsPropertyReceiver.cellSprites by CalendarCellSprites

/**
 * The Calendar under its bar "Calendar" with the farm line ([farmName]) and the co-op item ([coop]: on a farm with more
 * than one player the Shared badge, since the screen's one domain, `festivalBring`, is shared). While [model] is null
 * (the tables load) or has not read the farm yet, only the bar draws (LANES rule 6). No Report button: not a
 * `ReportableScreen` on iOS.
 */
@Composable
fun CalendarScreen(model: CalendarModel?, farmName: String?, coop: CoopChrome?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(CalendarModel.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            val state = model?.state?.collectAsState()?.value
            if (model != null && state != null && state.isLoaded) {
                CalendarContent(
                    model,
                    state,
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag(CalendarScreenMetric.ROOT_TAG)
                        .verticalScroll(rememberScrollState()).clearOfAskBubble(),
                )
                // ASV-507: the open day, the model its only source (iOS `.sheet(item: $viewModel.daySheet)`). Kept by
                // the holder, so it is drawn again when the Calendar is shown again after a tab switch or Back.
                val daySheet = model.daySheet.collectAsState().value
                if (daySheet != null) {
                    CalendarDaySheetView(daySheet, onPerform = model::perform, onClose = model::closeSheet)
                }
            }
        }
    }
}

/** Everything under the bar (iOS `CalendarScreen.content`). Not lazy: the 28 cells are all in the tree, as iOS's. */
@Composable
internal fun CalendarContent(model: CalendarModel, state: CalendarModelState, modifier: Modifier = Modifier) {
    Column(modifier) {
        CalendarControlsRow(model.menu)
        // iOS SVG-222: the festival list is an opening row, never a bar button.
        StardewRow(
            title = CalendarModel.FESTIVALS_TITLE,
            subtitle = state.festivalsSubtitle,
            accessory = StardewRowAccessory.Opens,
            onOpen = model::showFestivals,
            modifier = Modifier
                .testTag(CalendarScreenMetric.FESTIVALS_TAG)
                .stardewRowInset()
                .padding(bottom = StardewSpace.m),
        )
        CalendarUpcomingSection(state.upcoming, onOpen = model::open)
        CalendarMonthHeader(
            state,
            onPrevious = model::showPreviousSeason,
            onNext = model::showNextSeason,
            onToday = model::showToday,
        )
        CalendarMonthGrid(state.cells, onSelect = model::select, Modifier.stardewRowInset())
        Spacer(Modifier.height(StardewSpace.l))
    }
}

/** iOS `CalendarControlsRow`: "Sort & filter" alone at the trailing edge (no list search), opening the filter sheet. */
@Composable
private fun CalendarControlsRow(menu: ListDisplayOptionsMenu) {
    Row(
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(CalendarScreenMetric.CONTROLS_TAG)
            .padding(start = StardewSpace.m, end = StardewSpace.m, top = StardewSpace.xxs, bottom = StardewSpace.s),
    ) {
        StardewSortAndFilterButton(menu)
    }
}

/** iOS `CalendarUpcomingSection`: the plank, then a row per day with something on, or "Nothing in the next 7 days". */
@Composable
private fun CalendarUpcomingSection(upcoming: List<CalendarUpcomingDay>, onOpen: (CalendarUpcomingDay) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        StardewPlank(StardewPlankForm.Plain(CalendarModel.UPCOMING_TITLE))
        Column(Modifier.fillMaxWidth().stardewRowInset().padding(bottom = StardewSpace.m)) {
            if (upcoming.isEmpty()) {
                StardewCard(Modifier.testTag(CalendarScreenMetric.UPCOMING_EMPTY_TAG)) {
                    Text(CalendarModel.UPCOMING_EMPTY, style = StardewTheme.textStyle(StardewTextRole.Body))
                }
            }
            // Keyed by the date, never by the words (two days can read alike).
            upcoming.forEach { day ->
                key(day.id) {
                    StardewRow(
                        title = day.title,
                        subtitle = day.subtitle,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = { onOpen(day) },
                        modifier = Modifier.testTag(CalendarScreenMetric.upcomingTag(day)),
                    )
                }
            }
        }
    }
}

/**
 * iOS `CalendarMonthHeader`: the season's plank ("Spring · Year 1"), then "Previous season" (not on Spring of year 1),
 * "Next season" and, while paged away, "Back to today", wrapping onto further lines rather than running off the screen
 * (iOS `CalendarButtonFlow`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarMonthHeader(
    state: CalendarModelState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier.fillMaxWidth().testTag(CalendarScreenMetric.HEADER_TAG).padding(bottom = StardewSpace.s),
    ) {
        StardewPlank(StardewPlankForm.Plain(state.monthTitle))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
            verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier.fillMaxWidth().stardewRowInset(),
        ) {
            if (state.canGoBack) CalendarButton(CalendarModel.PREVIOUS_TITLE, onPrevious)
            CalendarButton(CalendarModel.NEXT_TITLE, onNext)
            if (state.isPagedAway) CalendarButton(CalendarModel.TODAY_TITLE, onToday)
        }
    }
}

/** iOS `CalendarButton`: a Stardew button as wide as its words (never wider than the line), at least 44 dp each way. */
@Composable
internal fun CalendarButton(title: String, onClick: () -> Unit) {
    StardewButton(
        title = title,
        onClick = onClick,
        modifier = Modifier
            .testTag(CalendarScreenMetric.buttonTag(title))
            .widthIn(min = CalendarScreenMetric.target)
            .width(IntrinsicSize.Max),
    )
}

/** iOS `CalendarMonthGrid`: the weekday heads (hidden from TalkBack: every cell names its weekday), then 4 × 7 cells. */
@Composable
private fun CalendarMonthGrid(cells: List<CalendarCell>, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val week = FarmWeekday.entries.size
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        modifier = modifier.fillMaxWidth().testTag(CalendarScreenMetric.GRID_TAG),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        ) {
            FarmWeekday.entries.forEach { weekday ->
                CalendarFittingText(
                    CalendarText.shortWeekday(weekday),
                    StardewTheme.textStyle(StardewTextRole.Body).copy(textAlign = TextAlign.Center),
                    Modifier.weight(1f),
                )
            }
        }
        cells.chunked(week).forEach { days ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) {
                days.forEach { cell ->
                    key(cell.id) { CalendarDayCell(cell, onOpen = { onSelect(cell.day) }, Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * iOS `CalendarDayCell`: the day's number, up to three kind sprites then "+n", the farm's day outlined. One TalkBack
 * stop named by [CalendarCell.label] (a button, selected on the farm's day), at least 44 dp each way; a tap opens it.
 * While pressed the whole cell is at [CalendarScreenMetric.PRESSED_ALPHA] (no ripple, D3).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarDayCell(cell: CalendarCell, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = StardewTheme.colors
    val shape = RoundedCornerShape(StardewRadius.field)
    val iconSide = scaledSize(CalendarScreenMetric.iconSide, StardewTextStyle.Body)
    val sprites = cell.kinds.take(CalendarScreenMetric.ICONS_PER_CELL).map(CalendarKindIcon::assetName)
    val more = cell.kinds.size - CalendarScreenMetric.ICONS_PER_CELL
    val textStyle = StardewTheme.textStyle(StardewTextRole.Body)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(StardewSpace.hairline),
        modifier = modifier
            .defaultMinSize(minWidth = CalendarScreenMetric.target, minHeight = CalendarScreenMetric.cellMinimumHeight)
            // Before the background: the whole cell dims, as iOS dims the button's whole label.
            .graphicsLayer { alpha = if (pressed) CalendarScreenMetric.PRESSED_ALPHA else 1f }
            .background(colors.surfaceRow, shape)
            .then(if (cell.isToday) Modifier.border(StardewSpace.xxs, colors.progressFill, shape) else Modifier)
            // The tap and TalkBack's activation (the clickable's own action, kept by the semantics below).
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen)
            .testTag(CalendarScreenMetric.dayTag(cell.day))
            .clearAndSetSemantics {
                contentDescription = cell.label
                role = Role.Button
                if (cell.isToday) selected = true
                cellSprites = sprites
            }
            .padding(StardewSpace.xxs),
    ) {
        CalendarFittingText("${cell.day}", textStyle)
        // iOS `CalendarIconFlow`: the icons as one block, centred in the cell by the column, its wrapped lines
        // starting at the block's leading edge, not centred line by line (BACKLOG 15.15).
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(StardewSpace.hairline),
            verticalArrangement = Arrangement.spacedBy(StardewSpace.hairline),
        ) {
            // A missing sprite is a blank frame, never a stand-in (StardewArtImage).
            sprites.forEach { name -> StardewArtImage(name, Modifier.size(iconSide)) }
            if (more > 0) CalendarFittingText("+$more", textStyle)
        }
    }
}

/**
 * One line of [text] that shrinks to half its size before it would overflow its place (iOS `.lineLimit(1)
 * .minimumScaleFactor(0.5)`, `CalendarViews.swift:227,262,271`), as the tab strip's titles do.
 */
@Composable
private fun CalendarFittingText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(
            minFontSize = style.fontSize * CalendarScreenMetric.MINIMUM_TEXT_SCALE,
            maxFontSize = style.fontSize,
        ),
    )
}
