package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtTokens
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.drawSign
import com.pickledgames.stardewvalleyguide.ui.design.isAccessibilityTextSize
import com.pickledgames.stardewvalleyguide.ui.design.rememberStardewBitmap
import com.pickledgames.stardewvalleyguide.ui.design.scaledSize
import com.pickledgames.stardewvalleyguide.villagers.BirthdayDay
import com.pickledgames.stardewvalleyguide.villagers.BirthdayEntry
import com.pickledgames.stardewvalleyguide.villagers.nextSeason
import com.pickledgames.stardewvalleyguide.villagers.previousSeason

/**
 * Birthdays' calendar (ASV-172), iOS `BirthdaysCalendarView` (`Packages/BirthdaysFeature/Sources/BirthdaysFeature/
 * BirthdaysCalendarView.swift` at `034ccf35`): the season's plank with an arrow each side naming the neighbouring season
 * ([SeasonPlank]), the weekday row, then [days] in four weeks of seven, each day on the row fill (`surfaceRow`) with a
 * villager's face on their birthday. A day with a birthday is a button opening its first villager ([onSelect]); every
 * day is a TalkBack stop reading its date ("Spring 5", "Spring 4, Kent's birthday"). Inset `space.s` on every side, as a
 * glass row's own glass, so the grid lines up with the list under it.
 */
@Composable
internal fun BirthdaysCalendar(
    season: Season,
    days: List<BirthdayDay>,
    onSeasonChange: (Season) -> Unit,
    onSelect: (BirthdayEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(StardewSpace.s)
            .semantics { testTag = BirthdaysMetric.CALENDAR_TAG },
    ) {
        SeasonPlank(season, onSeasonChange)
        Spacer(Modifier.height(StardewSpace.xxs))
        WeekdayRow()
        days.chunked(BirthdaysCalendarMetric.DAYS_IN_WEEK).forEach { week ->
            Spacer(Modifier.height(BirthdaysCalendarMetric.spacing))
            Row(horizontalArrangement = Arrangement.spacedBy(BirthdaysCalendarMetric.spacing)) {
                week.forEach { day ->
                    BirthdayDayCell(day, season, onSelect, Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * The calendar's plank (iOS `SeasonPlankView`): the `sign` art stretched behind the season's name in `sectionHeader`
 * (a heading), and a button each side with the `Left` / `Right` arrow and the season it goes to, wrapping (Winter
 * before Spring). The two buttons share the width left beside the name equally, so the name stays in the middle. At
 * the accessibility text sizes the buttons go under the name, side by side while both fit whole, else one above the
 * other, Previous at the leading edge and Next at the trailing (BACKLOG 10.5.2).
 */
@Composable
internal fun SeasonPlank(season: Season, onSeasonChange: (Season) -> Unit, modifier: Modifier = Modifier) {
    val sign = rememberStardewBitmap(StardewArtTokens.PLANK)
    val stacked = isAccessibilityTextSize()
    val previous = season.previousSeason
    val next = season.nextSeason
    val box = modifier
        .fillMaxWidth()
        .clipToBounds()
        .background(StardewTheme.colors.surfaceScreen)
        .drawBehind { sign?.let { drawSign(it) } }
        .padding(vertical = StardewSpace.xs, horizontal = StardewSpace.s)
    val title: @Composable (Modifier) -> Unit = { titleModifier ->
        Text(
            season.displayName,
            style = StardewTheme.textStyle(StardewTextRole.SectionHeader),
            textAlign = TextAlign.Center,
            modifier = titleModifier.clearAndSetSemantics {
                contentDescription = season.displayName
                heading()
                testTag = BirthdaysMetric.SEASON_TITLE_TAG
            },
        )
    }
    if (stacked) {
        Column(box, verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs)) {
            title(Modifier.fillMaxWidth())
            ArrowPair {
                SeasonArrowButton(previous, isNext = false, onClick = { onSeasonChange(previous) })
                SeasonArrowButton(next, isNext = true, onClick = { onSeasonChange(next) })
            }
        }
    } else {
        Row(box, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs)) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                SeasonArrowButton(previous, isNext = false, onClick = { onSeasonChange(previous) })
            }
            title(Modifier)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                SeasonArrowButton(next, isNext = true, onClick = { onSeasonChange(next) })
            }
        }
    }
}

/**
 * The two season buttons of the stacked plank ([content]: Previous, then Next), at the two ends: on one line while both
 * fit at their own widths, else Next on a line of its own under Previous (iOS `SeasonPlankView`).
 */
@Composable
private fun ArrowPair(content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = StardewSpace.xxs.roundToPx()
        val width = constraints.maxWidth
        val sideBySide = measurables.sumOf { it.maxIntrinsicWidth(constraints.maxHeight) } + gap <= width
        val (previous, next) = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val height = if (sideBySide) maxOf(previous.height, next.height) else previous.height + gap + next.height
        layout(width, height) {
            previous.placeRelative(0, if (sideBySide) (height - previous.height) / 2 else 0)
            next.placeRelative(width - next.width, if (sideBySide) (height - next.height) / 2 else previous.height + gap)
        }
    }
}

/**
 * One of the plank's buttons: the arrow (28 dp grown with `body`, capped at 44) and the [target] season's name in
 * `tile`, the arrow on the outer side. TalkBack: "Previous season" / "Next season", its value the season it goes to.
 */
@Composable
private fun SeasonArrowButton(target: Season, isNext: Boolean, onClick: () -> Unit) {
    val arrowSide = minOf(
        scaledSize(BirthdaysCalendarMetric.arrowHeight, StardewTextStyle.Body),
        BirthdaysCalendarMetric.minimumTarget,
    )
    val label = if (isNext) BirthdaysStrings.NEXT_SEASON else BirthdaysStrings.PREVIOUS_SEASON
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        modifier = Modifier
            .defaultMinSize(minWidth = BirthdaysCalendarMetric.minimumTarget, minHeight = BirthdaysCalendarMetric.minimumTarget)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = target.displayName
                role = Role.Button
                testTag = if (isNext) BirthdaysMetric.NEXT_TAG else BirthdaysMetric.PREVIOUS_TAG
                onClick { onClick(); true }
            }
            .padding(StardewSpace.xxs),
    ) {
        if (!isNext) StardewArtImage(BirthdaysCalendarMetric.LEFT_ART, Modifier.size(arrowSide))
        Text(target.displayName, style = StardewTheme.textStyle(StardewTextRole.Tile))
        if (isNext) StardewArtImage(BirthdaysCalendarMetric.RIGHT_ART, Modifier.size(arrowSide))
    }
}

/** "Mon" … "Sun" over the columns, each on the row fill; one TalkBack stop reading all seven, as it heads them. */
@Composable
private fun WeekdayRow() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(BirthdaysCalendarMetric.spacing),
        modifier = Modifier.clearAndSetSemantics { contentDescription = BirthdaysStrings.WEEKDAYS.joinToString(", ") },
    ) {
        BirthdaysStrings.WEEKDAYS.forEach { name ->
            Text(
                name,
                style = StardewTheme.textStyle(StardewTextRole.Tile, maximumSize = BirthdaysCalendarMetric.MAXIMUM_WEEKDAY_SIZE),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).background(StardewTheme.colors.surfaceRow),
            )
        }
    }
}

/**
 * One day (iOS `BirthdayDayCell`): its number at the top leading corner (`tile`, capped at 24), and under it a square
 * the cell's width less a hairline each side, holding the first villager's face (aspect-fit, nearest-neighbour) on a
 * birthday. Every day is a TalkBack stop; a birthday is a button opening its first villager.
 */
@Composable
private fun BirthdayDayCell(day: BirthdayDay, season: Season, onSelect: (BirthdayEntry) -> Unit, modifier: Modifier = Modifier) {
    val first = day.entries.firstOrNull()
    val tap = if (first != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = { onSelect(first) },
        )
    } else {
        Modifier
    }
    Column(
        modifier
            .background(StardewTheme.colors.surfaceRow)
            .then(tap)
            .clearAndSetSemantics {
                contentDescription = day.accessibilityLabel(season)
                testTag = BirthdaysMetric.dayTag(day.day)
                if (first != null) {
                    role = Role.Button
                    onClick { onSelect(first); true }
                }
            }
            .padding(BirthdaysCalendarMetric.cellInset),
    ) {
        Text(
            "${day.day}",
            style = StardewTheme.textStyle(StardewTextRole.Tile, maximumSize = BirthdaysCalendarMetric.MAXIMUM_NUMBER_SIZE),
            modifier = Modifier.padding(start = BirthdaysCalendarMetric.numberExtraInset),
        )
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            if (first != null) StardewArtImage(first.name, Modifier.matchParentSize())
        }
    }
}

/** The calendar's fixed values (iOS `BirthdaysCalendarView`, `BirthdayDayCell`, `SeasonPlankView`). */
internal object BirthdaysCalendarMetric {
    const val DAYS_IN_WEEK: Int = 7

    /** Between days, weeks and the weekday row: `space.hairline`. */
    val spacing: Dp = StardewSpace.hairline

    /** The number's and the face's inset in a day: `space.hairline`. */
    val cellInset: Dp = StardewSpace.hairline

    /** iOS keeps the number 3 pt from the leading edge: the hairline plus one. */
    val numberExtraInset: Dp = 1.dp

    /** The weekday row does not grow past 18 (iOS `maximumWeekdaySize`). */
    const val MAXIMUM_WEEKDAY_SIZE: Float = 18f

    /** The day's number caps at 24 so the face keeps room (iOS `maximumNumberSize`). */
    const val MAXIMUM_NUMBER_SIZE: Float = 24f

    /** The plank arrows' height before text scaling (iOS `SeasonPlankView.arrowHeight`). */
    val arrowHeight: Dp = 28.dp

    /** The hit target, and the arrows' cap. */
    val minimumTarget: Dp = 44.dp

    /** iOS `art.left` / `art.right` (`AppLaunchCoordinator.swift:367-368`). */
    const val LEFT_ART: String = "Left"
    const val RIGHT_ART: String = "Right"
}
