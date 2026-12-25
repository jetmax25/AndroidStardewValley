package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * The bar title (`chrome.barTitle`): the screen's name in `sectionHeader`, and the farm's display
 * name under it in `tile`, [StardewColors.textSecondary], both capped at the bar's 28 dp
 * ([StardewTypography.BAR_TITLE_MAXIMUM]), centred, wrapping. One heading, "Fishing, Sunny Farm". A
 * hub's bar is the name alone ([farm] null).
 *
 * With [onReport] (a page that names what is on it, iOS `ReportableScreen`), the bar also carries the **Report**
 * button ([StardewReportButton]) at its trailing edge, as iOS's right bar button: the title stays centred in the width
 * left between two button-wide margins (so it never runs under the button), and TalkBack reads the title, then the
 * button. [onReport] runs on each tap, so the caller reads its context then (iOS `ReportContextProvider`) and sends it
 * as a data-issue email: `feedback.present(FeedbackKind.DATA_ISSUE, context)` with the shell's composer, whose
 * `FeedbackAlertHost` the page also places. Null (the default) draws the bar as before, with no button.
 *
 * With [coop] (ASV-407, iOS `installCoopChrome`), the bar also carries the co-op item ([CoopChromeItem]: the player
 * switcher or the Shared badge) at its trailing edge, placed before the Report button in iOS's `rightBarButtonItems`
 * order (`items.insert(coopItem, at: 0)`), which puts it outermost: Report, then the co-op item, then the edge. The
 * title keeps the same centring between two margins as wide as the trailing items. The shell builds it
 * (`rememberCoopChrome`) only on a farm with more than one player; null (the default) draws exactly the bar without it.
 *
 * With [clipsTitle], [screen] stays on one line and ends in an ellipsis, as a plain iOS navigation title does (the
 * museum detail and bundle pages, BACKLOG 11.8.6).
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewBarTitle.swift` (`StardewBarTitle`); the button:
 * `Packages/MoreFeature/Sources/MoreFeature/FeedbackComposer.swift` (`installReportIncorrectInfoButton`); the co-op
 * item: `Packages/AppShell/Sources/AppShell/AppShellCoop.swift` (`installCoopChrome`).
 */
@Composable
fun StardewBarTitle(
    screen: String,
    modifier: Modifier = Modifier,
    farm: String? = null,
    onReport: (() -> Unit)? = null,
    coop: CoopChrome? = null,
    clipsTitle: Boolean = false,
) {
    if (onReport == null && coop == null) {
        BarTitleText(screen, farm, modifier, clipsTitle)
        return
    }
    Layout(
        content = {
            BarTitleText(screen, farm, Modifier, clipsTitle)
            if (coop == null) {
                StardewReportButton(checkNotNull(onReport), Modifier.padding(end = StardewSpace.s))
            } else {
                Row(Modifier.padding(end = StardewSpace.s), verticalAlignment = Alignment.CenterVertically) {
                    if (onReport != null) StardewReportButton(onReport)
                    CoopChromeItem(coop)
                }
            }
        },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val button = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        // The same margin on both sides keeps the title centred on the bar, as iOS centres it between bar items.
        val margin = button.width
        val titleWidth = (width - 2 * margin).coerceAtLeast(0)
        val title = measurables[0].measure(constraints.copy(minWidth = titleWidth, maxWidth = titleWidth, minHeight = 0))
        // The bar keeps the title's height, as iOS's navigation bar does not grow for its button (ASV-352: a one-line
        // title with no farm line is shorter than the 44 dp hit box, which then reaches into the bar's padding).
        val height = maxOf(title.height, constraints.minHeight)
        layout(width, height) {
            title.place(margin, (height - title.height) / 2)
            button.place(width - button.width, (height - button.height) / 2)
        }
    }
}

@Composable
private fun BarTitleText(screen: String, farm: String?, modifier: Modifier, clipsTitle: Boolean) {
    val maximum = StardewTypography.BAR_TITLE_MAXIMUM
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(screen, farm).joinToString(", ")
                heading()
            },
    ) {
        val style = StardewTheme.textStyle(StardewTextRole.SectionHeader, maximum).copy(textAlign = TextAlign.Center)
        if (clipsTitle) {
            Text(screen, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            // A long word ("Gemeinschaftszentrum") is drawn smaller, not broken (ASV-673).
            StardewWholeWordsText(screen, style)
        }
        if (farm != null) {
            Text(
                farm,
                style = StardewTheme.textStyle(StardewTextRole.Tile, maximum).copy(color = StardewTheme.colors.textSecondary),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * What tapping a hub row does; the row derives its accessory from it, never from the caller.
 * Push and sheet both open something in the app. iOS: `StardewHubRowContent.Action`, `HubRow.Action`.
 */
enum class StardewHubRowAction(val accessory: StardewRowAccessory) {
    Push(StardewRowAccessory.Opens),
    Sheet(StardewRowAccessory.Opens),
    LeavesApp(StardewRowAccessory.LeavesApp),
    InPlace(StardewRowAccessory.InPlace),
}

/**
 * A destination on a hub: a required sprite icon ([StardewArtTokens.HubIcon], 48 dp growing to 72,
 * aspect-fit, nearest-neighbour), a title, an optional subtitle, and the accessory its [action] sets.
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Components/StardewHubRow.swift` (`StardewHubRow`).
 */
@Composable
fun StardewHubRow(
    title: String,
    icon: String,
    action: StardewHubRowAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    StardewRow(
        title = title,
        subtitle = subtitle,
        sprite = icon,
        showsSprite = true,
        accessory = action.accessory,
        onOpen = onClick,
        modifier = modifier,
    )
}

/**
 * One destination as a hub registers it (iOS `HubRow(title:icon:group:subtitle:action:)`): the
 * icon (an iOS asset name) and the group are required, so no row ships without a sprite or outside
 * a group. [subtitle] is read each time the hub composes.
 */
@Immutable
data class HubRow(
    val title: String,
    val icon: String,
    val group: String,
    val action: StardewHubRowAction,
    val subtitle: String? = null,
    val onClick: () -> Unit,
)

/** [rows] in the order a hub draws them: groups in order of their first row, each group's rows in order. iOS: `StardewHubViewController.init`. */
fun hubSections(rows: List<HubRow>): List<Pair<String, List<HubRow>>> =
    rows.map { it.group }.distinct().map { group -> group to rows.filter { it.group == group } }

/**
 * `Patterns/Hub` (iOS GUIDELINES "Hub"): a tab's first screen. Top to bottom: the bar (the hub's
 * name, bare) and the global search slot under it ([search], the host's), both pinned; then, in the
 * scrolling list, a group plank per group only when there are two or more groups (sticking to the
 * top while its rows scroll, as a plain table's section header), and the hub rows.
 *
 * While the host's search is up, [barTrailing] sits at the bar's trailing edge (iOS `showCancelSearch`: the
 * titled "Cancel" as the right bar button) and [replacement] takes the list's place (the results, which iOS
 * presents over the hub's list in the search controller).
 *
 * iOS source: `Packages/CoreUI/Sources/CoreUI/Patterns/Hub/StardewHubViewController.swift`.
 */
@Composable
fun StardewHubScreen(
    title: String,
    rows: List<HubRow>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    search: (@Composable () -> Unit)? = null,
    barTrailing: (@Composable () -> Unit)? = null,
    replacement: (@Composable () -> Unit)? = null,
) {
    val sections = hubSections(rows)
    // Outside the list, so the hub keeps its place while the search's results stand in for it.
    val listState = rememberLazyListState()
    Column(modifier) {
        // Pinned, as iOS's navigation bar and its search (`hidesSearchBarWhenScrolling = false`).
        Box(contentAlignment = Alignment.CenterEnd) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s))
            if (barTrailing != null) Box(Modifier.padding(end = StardewSpace.s)) { barTrailing() }
        }
        if (search != null) {
            Column(Modifier.padding(start = StardewSpace.m, end = StardewSpace.m, bottom = StardewSpace.s)) { search() }
        }
        if (replacement != null) {
            Box(Modifier.weight(1f)) { replacement() }
        } else {
            HubList(sections, listState, contentPadding, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HubList(
    sections: List<Pair<String, List<HubRow>>>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier,
) {
    LazyColumn(modifier = modifier, state = listState, contentPadding = contentPadding.clearOfAskBubble()) {
        sections.forEachIndexed { groupIndex, (group, groupRows) ->
            if (sections.size > 1) {
                // A plain table's section header: it sticks to the top while its rows scroll.
                stickyHeader(key = "stardew.hub.plank.$groupIndex") { StardewPlank(StardewPlankForm.Plain(group)) }
            }
            groupRows.forEachIndexed { rowIndex, row ->
                item(key = "stardew.hub.row.$groupIndex.$rowIndex") {
                    StardewHubRow(
                        title = row.title,
                        icon = row.icon,
                        action = row.action,
                        onClick = row.onClick,
                        subtitle = row.subtitle,
                        modifier = Modifier.stardewRowInset(),
                    )
                }
            }
        }
    }
}
