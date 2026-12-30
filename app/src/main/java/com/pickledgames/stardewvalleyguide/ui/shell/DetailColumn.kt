package com.pickledgames.stardewvalleyguide.ui.shell

import com.pickledgames.stardewvalleyguide.ui.design.LocalBackdropRaise
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.CompositionLocalProvider
import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pickledgames.stardewvalleyguide.ads.DetailDwellTracker
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.openPro
import com.pickledgames.stardewvalleyguide.usage.RecordScreen

/** Makes the dwell tracker of one detail column, over its controller and the content column's top screen. */
typealias DetailDwellFactory = (controller: NavController, under: () -> NavBackStackEntry?) -> DetailDwellTracker

/** `ShellServices` provides it where the app has ads; null draws columns with no dwell timing. */
val LocalShellDwell = staticCompositionLocalOf<DetailDwellFactory?> { null }

/** The detail column's tags. */
object DetailColumnMetric {
    const val TAG = "shell_detail_column"
    const val CONTENT_TAG = "shell_content_column"
    const val CLOSE_TAG = "shell_detail_close"
}

/**
 * The five sections' detail columns (ASV-671; iOS `ShellDetailColumns` and the coordinator's detail-column methods,
 * `AppShellCoordinator.swift:2884-3050` at `034ccf35`): one [NavHostController] per section, each started on an empty
 * screen, so "no detail" is that screen on top. A detail opened from the content column ([show]) stands beside the list
 * that opened it while the window has room ([DetailRouter]), and over the content column when it has not: the same
 * controller either way, so its pages keep their scroll and fields.
 *
 * A section's detail closes when the content screen that opened it leaves the stack ([contentChanged]), and on the
 * callers' own reasons ([close], [closeAll]). It holds no Activity past the composition that made it.
 */
@Stable
class DetailColumns internal constructor(
    internal val content: NavHostController,
    private val controllers: List<NavHostController>,
    private val openers: HashMap<String, String>,
    /** The deep links taken, which [com.pickledgames.stardewvalleyguide.ui.design.closedByDeepLink] reads (ASV-687). */
    internal val deepLinks: MutableIntState,
) {
    /** Whether the shell is split and wide enough for a column; the shell sets it each composition. */
    internal var layout: ShellLayout = ShellLayout.TABS
    internal var columnAvailable = false

    private val trackers = arrayOfNulls<DetailDwellTracker>(ShellTab.entries.size)
    private var lastTop: NavBackStackEntry? = null

    /** The content column's own tracker, where the app has ads; `ShellServices` sets it. */
    internal var contentTracker: DetailDwellTracker? = null

    /** Closes the chat and drops its conversation, while it is open (ASV-682); the chat sets it. */
    internal var dismissChat: (() -> Unit)? = null

    /** What takes the content column's page off next is not the player leaving it (ASV-682: a link in the chat). */
    fun forgetContent() {
        contentTracker?.forget()
    }

    internal fun controller(tab: ShellTab): NavHostController = controllers[tab.ordinal]

    internal fun setTracker(tab: ShellTab, tracker: DetailDwellTracker?) {
        trackers[tab.ordinal] = tracker
    }

    private val covering: Boolean get() = !(layout == ShellLayout.SPLIT && columnAvailable)

    fun isOpen(tab: ShellTab): Boolean {
        val route = controller(tab).currentBackStackEntry?.destination?.route
        return route != null && route != EMPTY
    }

    /** The route on top of [tab]'s column, its arguments filled in, or null with no detail. For tests. */
    internal fun currentRoute(tab: ShellTab): String? =
        if (isOpen(tab)) ShellNavigator(controller(tab)).currentRoute() else null

    /**
     * Shows [route], opened from the content column, in the section's detail column when [DetailRouter] says so, in
     * place of what it held. False (nothing done) where the caller is to push it instead.
     */
    fun show(route: String): Boolean {
        val top = content.currentBackStackEntry ?: return false
        val section = sectionOf(top) ?: return false
        if (DetailRouter.tabOf(route) != section) return false
        val where = DetailRouter.route(DetailRouter.kind(route), layout, ShellDetailOrigin.CONTENT, columnAvailable)
        if (where == ShellDetailRoute.PUSH) return false
        val column = controller(section)
        // Leaving what the column held is the player's own act, as a Back and a tap would be (iOS `showInDetailColumn`).
        column.popBackStack(EMPTY, inclusive = false)
        column.navigate(route)
        openers[section.key] = top.id
        return true
    }

    /**
     * The paywall ([com.pickledgames.stardewvalleyguide.ui.pro.openPro]) on the content column, uncovered: where
     * Explore's detail covers it, that detail closes, or the tap would change nothing on screen.
     */
    fun openPro() {
        content.openPro()
        if (covering) close(ShellTab.Explore, userLeft = false)
    }

    /** Empties [tab]'s column. [userLeft] false (a link, a farm or player switch) reports no dwell. */
    fun close(tab: ShellTab, userLeft: Boolean) {
        if (!isOpen(tab)) return
        if (!userLeft) trackers[tab.ordinal]?.forget()
        controller(tab).popBackStack(EMPTY, inclusive = false)
        openers.remove(tab.key)
    }

    /** A farm or player switch: every section's detail showed the old one. */
    fun closeAll() = ShellTab.entries.forEach { close(it, userLeft = false) }

    /**
     * Follows the content column's back stack, for [contentChanged]. The stack is restricted API, read as
     * `DetailDwellTracker` reads it: no public one says which screens have left.
     */
    @SuppressLint("RestrictedApi")
    internal suspend fun followContent(): Nothing = content.currentBackStack.collect(::contentChanged)

    /**
     * The content column's [stack] changed. The selected section's detail closes when the screen that opened it has left
     * (iOS `closeDetailIfItsOpenerLeft`); a Pro page newly on top closes a detail that would cover it (iOS's folded stack
     * pops to the hub under it).
     */
    private fun contentChanged(stack: List<NavBackStackEntry>) {
        val top = stack.lastOrNull() ?: return
        val section = sectionOf(top) ?: return
        val last = lastTop
        lastTop = top
        if (!isOpen(section)) return
        val opener = openers[section.key]
        val opened = last != null && last.id != top.id && ShellTab.entries.any { top.destination.route == ProRoutes.pro(it) }
        if (stack.none { it.id == opener }) {
            // Coming from another section, the opener left before now: nothing the player did here.
            close(section, userLeft = last != null && sectionOf(last) == section)
        } else if (opened && covering) {
            close(section, userLeft = false)
        }
    }

    /** The section is shown again: its detail has appeared anew (iOS `stackDidAppear`). */
    internal fun shown(tab: ShellTab) {
        trackers[tab.ordinal]?.restart()
    }

    private fun sectionOf(entry: NavBackStackEntry): ShellTab? = entry.destination.hierarchy
        .firstNotNullOfOrNull { destination -> ShellTab.entries.firstOrNull { it.route == destination.route } }

    companion object {
        /** The start screen of every column's graph: no detail. */
        const val EMPTY = "detail/empty"
    }
}

/** The detail columns of the shell [content] drives, saved and restored with it. */
@Composable
fun rememberDetailColumns(content: NavHostController): DetailColumns {
    val controllers = ShellTab.entries.map { rememberNavController() }
    val openers = rememberSaveable { HashMap<String, String>() }
    val deepLinks = rememberSaveable { mutableIntStateOf(0) }
    return remember(content, openers) { DetailColumns(content, controllers, openers, deepLinks) }
}

/**
 * The content column and the selected section's detail column, at fixed places in the composition: only their sizes
 * differ between side by side, covering and closed, so no screen loses its state on a fold or a rotation. The column is
 * placed after the content, and each is its own traversal group, so focus and TalkBack read the list, then the detail.
 */
@Composable
internal fun DetailArea(
    open: Boolean,
    sideBySide: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
    column: @Composable () -> Unit,
) {
    val covered = open && !sideBySide
    Layout(
        modifier = modifier,
        content = {
            Box(
                Modifier
                    .testTag(DetailColumnMetric.CONTENT_TAG)
                    .then(
                        if (covered) {
                            // Under the detail: not read, not focused.
                            Modifier.clearAndSetSemantics {}
                        } else {
                            Modifier.semantics { isTraversalGroup = true }
                        },
                    )
                    .focusProperties { onEnter = { if (covered) cancelFocusChange() } }
                    .focusGroup(),
                propagateMinConstraints = true,
            ) { content() }
            Box(
                Modifier
                    .testTag(DetailColumnMetric.TAG)
                    .semantics {
                        isTraversalGroup = true
                        // TalkBack says a pane opened.
                        if (open) paneTitle = tr("Details")
                    }
                    .focusGroup()
                    .then(
                        if (open) {
                            // Takes the touches that miss the page's own controls, or they would reach the list under it.
                            Modifier
                                .stardewBackground()
                                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                        } else {
                            Modifier
                        },
                    ),
                propagateMinConstraints = true,
            ) { column() }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val columnWidth = if (sideBySide) {
            minOf(
                DetailRouter.PREFERRED_DETAIL_WIDTH_DP.dp.roundToPx(),
                maxOf(width - DetailRouter.MINIMUM_COLUMN_WIDTH_DP.dp.roundToPx(), width / 2),
            )
        } else {
            width
        }
        val contentWidth = if (open && sideBySide) width - columnWidth else width
        val list = measurables[0].measure(Constraints.fixed(contentWidth, height))
        val detail = measurables[1].measure(Constraints.fixed(columnWidth, height))
        layout(width, height) {
            list.placeRelative(0, 0)
            detail.placeRelative(width - columnWidth, 0)
        }
    }
}

/**
 * [tab]'s detail column: its `NavHost` over [graph], under a leading "Close" while the first detail page is on top (iOS
 * `installDetailClose`, `AppShellCoordinator.swift:3007-3016`). [holder] keeps the pages' saved state while another
 * section is shown.
 */
@Composable
internal fun DetailColumnHost(columns: DetailColumns, tab: ShellTab, graph: NavGraph, holder: SaveableStateHolder) {
    holder.SaveableStateProvider("detail/${tab.key}") {
        val controller = columns.controller(tab)
        val entry by controller.currentBackStackEntryAsState()
        RecordScreen("detail/${tab.key}", entry)
        val atRoot = entry != null && entry?.destination?.route != DetailColumns.EMPTY &&
            controller.previousBackStackEntry?.destination?.route == DetailColumns.EMPTY
        var closeRow by remember { mutableIntStateOf(0) }
        Column(Modifier.fillMaxSize()) {
            if (atRoot) {
                // Measured outside the status bar's padding: everything above the page.
                Box(Modifier.onSizeChanged { closeRow = it.height }.windowInsetsPadding(WindowInsets.statusBars).fillMaxWidth()) {
                    CloseButton(Modifier.align(Alignment.CenterStart)) { columns.close(tab, userLeft = true) }
                }
            }
            // The page under "Close" goes on with the column's backdrop.
            CompositionLocalProvider(LocalBackdropRaise provides if (atRoot) closeRow else 0) {
                NavHost(
                    navController = controller,
                    graph = graph,
                    // The Close row already stands under the status bar.
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .then(if (atRoot) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier),
                )
            }
        }
    }
}

@Composable
private fun CloseButton(modifier: Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .testTag(DetailColumnMetric.CLOSE_TAG)
            .defaultMinSize(minWidth = StardewNamedSize.Button.minimumHeight, minHeight = StardewNamedSize.Button.minimumHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = StardewSpace.m),
    ) {
        Text(
            tr("Close"),
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.tint),
        )
    }
}
