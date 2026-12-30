package com.pickledgames.stardewvalleyguide.ui.shell

import com.pickledgames.stardewvalleyguide.ui.design.StardewTypography
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.l10n.tr
import android.net.Uri
import android.view.KeyEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavGraph
import androidx.navigation.createGraph
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import com.pickledgames.stardewvalleyguide.ui.design.LocalPageBack
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import com.pickledgames.stardewvalleyguide.usage.RecordAction
import com.pickledgames.stardewvalleyguide.usage.RecordScreen
import com.pickledgames.stardewvalleyguide.usage.UsageFeature
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.search.SearchState
import com.pickledgames.stardewvalleyguide.search.SearchViewModel
import com.pickledgames.stardewvalleyguide.search.providers.SearchProviders
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.checklistDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.checklistsTabDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.explore.exploreDestinations
import com.pickledgames.stardewvalleyguide.ui.explore.rememberExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.farm.farmDestinations
import com.pickledgames.stardewvalleyguide.ui.farm.rememberFarmDependencies
import com.pickledgames.stardewvalleyguide.ui.design.HubRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewHubRowAction
import com.pickledgames.stardewvalleyguide.ui.design.StardewHubScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.search.GlobalSearchField
import com.pickledgames.stardewvalleyguide.ui.search.SearchResults
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.today.rememberTodaySprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewTab
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStrip
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailScreen
import com.pickledgames.stardewvalleyguide.ui.map.MapRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.openPro
import com.pickledgames.stardewvalleyguide.ui.today.TodayRoute
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.villagers.rememberVillagersDependencies
import com.pickledgames.stardewvalleyguide.ui.villagers.villagerDestinations
import com.pickledgames.stardewvalleyguide.ui.villagers.villagersTabDestinations
import com.pickledgames.stardewvalleyguide.ui.assistant.AskBubble
import com.pickledgames.stardewvalleyguide.ui.assistant.AskBubbleMetric
import com.pickledgames.stardewvalleyguide.ui.assistant.AssistantChat
import com.pickledgames.stardewvalleyguide.ui.design.BubbleClearance
import com.pickledgames.stardewvalleyguide.ui.design.LocalDeepLinkCount
import com.pickledgames.stardewvalleyguide.ui.design.LocalBubbleClearance
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

/**
 * What sits between the screens and the tab strip: the ad banner (ASV-605, `ads/AdHost.kt`), which `ShellServices`
 * provides. The screens end at its top. Null (a shell drawn without services) draws nothing.
 */
val LocalShellBanner = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/** The words the shell says itself, translated when read (ASV-661, decision D9). */
object ShellStrings {
    /** The placeholder's second line, naming the feature. */
    fun comingSoon(feature: String): String = tr("Coming soon: %@ is not in the new app yet.", feature)

    /** The villager route's placeholder title, until S3 renders the villager detail there. */
    val VILLAGERS: String get() = tr("Villagers")

    /** The hub bar's way out of the search, while it is up. iOS: `StardewHubViewController.showCancelSearch` "Cancel". */
    val CANCEL_SEARCH: String get() = tr("Cancel")
}

/**
 * The new app's root (ASV-671: [detailColumns] hold a page beside the list in a wide window, [DetailColumns];
 * ASV-007, iOS `AppShellCoordinator.makeRootTabBarController`): the five
 * tabs' screens over the wooden tab strip, or, in a wide and tall enough window (ASV-670, [ShellLayoutChooser]),
 * beside a sidebar of the same five ([StardewSidebar]) with no strip. The `NavHost` stands at the same composition
 * path in both layouts, so a rotation or a fold keeps every screen's saved state: never move it into an `if`. A tap on
 * a sidebar row is the strip's tap. In the split layout Ctrl+1…5 select the sections and Ctrl+F goes to the section's
 * hub search ([SplitKeys]). Each tab is its own back stack, as each iOS tab is its
 * own navigation stack: switching tabs keeps each tab's place, and tapping the chosen tab again
 * returns it to its first screen (`UITabBarController`'s behaviour).
 *
 * The four hubs draw every iOS row ([ShellHubs]); each row opens a "Coming soon" screen naming its
 * feature until that feature is built, except the Villagers hub's, which open the Villagers tab's own
 * routes ([villagersTabDestinations], ASV-167), the Checklists hub's, which open the Checklists
 * tab's own routes ([checklistsTabDestinations], ASV-200), the Farm hub's, which open the Farm features' routes on
 * the Farm tab ([ShellTab.hubRowRoute], ASV-400; the planners' routes are ASV-612's), and the Explore
 * hub's, which open the Explore features' routes on the Explore tab (ASV-500; Pro's row the Pro page, ASV-602). Today's root
 * is [todayRoot]: the Today screen
 * ([TodayRoute], ASV-136), its rows pushing on the Today tab. [farmName] is the current farm's
 * display name (`FarmStore.currentFarm`), shown under Farm Settings, as iOS shows it; null when
 * there is no farm.
 *
 * Every tab's graph also holds the shared destinations ([sharedTabDestinations]: the item detail and
 * the named Coming soon), the villager pages ([villagerDestinations], ASV-167) and the Checklists
 * detail pages ([checklistDestinations], ASV-200), the Farm features' routes ([farmDestinations], ASV-400; the
 * Farm hub's rows open them on the Farm tab) and the Explore features' routes ([exploreDestinations], ASV-500; the
 * Explore hub's rows open them on the Explore tab), which need a [LocalShellEnvironment] around the shell once they are
 * opened.
 *
 * Each hub draws the backdrop and its own global search (ASV-143, [ShellTabRoot]); its results push on its tab.
 * The search reads the [LocalShellEnvironment] only once its field first takes focus.
 *
 * A farm switch (ASV-402, iOS `farmDidSwitch` → `popOtherTabsToRoot`): when the current farm's **id** changes
 * (`FarmStore.currentFarmId()`, never on a day change or a rename), every tab but the selected one goes back to its root,
 * so no tab shows a screen of the old farm (Schedule keys only on the villager). A tab not shown is not composed, so
 * the pop is done when the tab is next selected: its saved screens are restored and popped to its root at once, before
 * a frame draws them; the selected tab's stack is untouched. The watch starts with the first destination that reads
 * the environment ([ProgressKeyWatch]).
 *
 * A player switch (ASV-407, iOS `reloadForPlayerSwitch` → `popOtherTabsToRoot`) does the same: the watch follows the
 * pair (current farm id, that farm's own viewed player, `CoopPlayers.viewedPlayer(farmId)`, DECISIONS A20; the host
 * with no co-op service), keyed on the farm id with `flatMapLatest` and the pair `distinctUntilChanged` ([progressKeys],
 * ASV-547), so a farm or player switch emits one pair and marks the other tabs, and the visible stack stays and
 * re-reads through its flows (README decision 9). Today's root (the default [todayRoot], [TodayRoute]) starts the
 * watch too, as iOS always shows the switcher there: a switch made from Today right after the activity is re-created
 * still pops the other tabs. The first pair the watch reads is the stored farm and player already shown, never the
 * shell's [ShellEnvironment.viewedPlayer] seed, so a shell whose seed was missed (or a rotation) never pops anything.
 *
 * [todayRoot] null (the default) is Today's own screen, [TodayRoute]; a host passes another (the shell goldens' settled
 * Today), which does not start the watch, so it may draw with no [LocalShellEnvironment].
 */
@Composable
fun StardewShell(
    farmName: String?,
    modifier: Modifier = Modifier,
    startTab: ShellTab = ShellTab.Today,
    navController: NavHostController = rememberNavController(),
    todayRoot: (@Composable (ShellNavigator) -> Unit)? = null,
    detailColumns: DetailColumns = rememberDetailColumns(navController),
) {
    val navigator = remember(navController, detailColumns) { ShellNavigator(navController, detailColumns) }
    // Read only inside a villager destination once it is opened, so a shell drawn without a
    // ShellEnvironment (the hub screenshots) never builds one.
    // ASV-402: each provider also hands the farm-switch watch the environment (the first one opened starts it); ASV-407:
    // so does Today's own root.
    val farmSwitch = remember { ProgressKeyWatch() }
    val providers = rememberTabProviders(navigator, farmSwitch)
    val entry by navController.currentBackStackEntryAsState()
    RecordScreen("content", entry)
    val selected = entry?.destination?.hierarchy
        ?.firstNotNullOfOrNull { destination -> ShellTab.entries.firstOrNull { it.route == destination.route } }
        ?: startTab
    // ASV-402 (iOS `popOtherTabsToRoot`, BACKLOG 11.1.2): the tabs a farm switch (ASV-407: or a player switch) left on
    // the old farm's or player's screens, by key.
    var staleTabs by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val selectedNow by rememberUpdatedState(selected)
    farmSwitch.source?.let { source ->
        LaunchedEffect(source) {
            // The first pair is the farm and player already shown; each later one is a farm or player switch (never a
            // day change or a rename).
            progressKeys(source.store, source.coop).drop(1).collect {
                staleTabs = (staleTabs + ShellTab.entries.filter { it != selectedNow }.map { it.key }).distinct()
                // ASV-671: a detail beside any list, the shown one's too, showed the old farm or player.
                detailColumns.closeAll()
            }
        }
    }
    // ASV-602: a tab reached without the strip (`ShellNavigator.openPro()`, a deep link) loses its mark once a screen
    // over its root is shown, or the next return by the strip would pop that screen. So whatever opens such a screen
    // selects the tab as the strip does, with `restoreState = true`, pops it to its root and pushes, as `openPro()` does:
    // that drops the screens a switch left there; without `restoreState` they stay held and can come back. A root reached
    // without the strip keeps its mark, as the tab's saved screens may still be held.
    // ASV-625: the start tab (Today) differs: Back reaches its root while Navigation still holds the screens saved on
    // leaving it. Those are dropped there and then: held, they would come back over a switch made on that root, and in
    // place of a page opened from it since.
    // Whether another tab has been shown since the start tab's root was, so its screens may be held.
    var startTabLeft by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(entry?.id) {
        val shown = entry?.destination?.route ?: return@LaunchedEffect
        if (selected != startTab) startTabLeft = true
        if (shown == startTab.rootRoute && startTabLeft) {
            startTabLeft = false
            staleTabs = staleTabs - startTab.key
            // Takes the held screens back and pops them. (`clearBackStack` crashes here: the NavHost composes an entry
            // it has already dropped.)
            navController.navigate(startTab.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            navController.popBackStack(startTab.rootRoute, inclusive = false)
        } else if (shown != selected.rootRoute && selected.key in staleTabs) {
            staleTabs = staleTabs - selected.key
        }
    }
    // The window's size, not the screen's (split screen, a freeform window), in the current density.
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density
    val widthDp = (window.width / density).roundToInt()
    val layout = ShellLayoutChooser.layout(widthDp, (window.height / density).roundToInt())
    val split = layout == ShellLayout.SPLIT
    if (split) LightStatusBarIcons()
    // ASV-671: the detail columns, one per section.
    val sideBySide = split && DetailRouter.columnAvailable(widthDp)
    detailColumns.layout = layout
    detailColumns.columnAvailable = sideBySide
    val graphs = rememberColumnGraphs(detailColumns, farmSwitch)
    val detailEntry by detailColumns.controller(selected).currentBackStackEntryAsState()
    val detailOpen = detailEntry != null && detailEntry?.destination?.route != DetailColumns.EMPTY
    val dwell = LocalShellDwell.current
    ShellTab.entries.forEach { tab ->
        DisposableEffect(detailColumns, dwell) {
            val tracker = dwell?.invoke(detailColumns.controller(tab)) { navController.currentBackStackEntry }
            tracker?.attach()
            detailColumns.setTracker(tab, tracker)
            onDispose {
                tracker?.detach()
                detailColumns.setTracker(tab, null)
            }
        }
    }
    LaunchedEffect(selected) { detailColumns.shown(selected) }
    LaunchedEffect(detailColumns) { detailColumns.followContent() }
    val columnState = rememberSaveableStateHolder()
    // ASV-682: the Ask bubble, the one door to the chat, is hidden only on the Pro page.
    val onPro = isProRoute(entry?.destination?.route) || isProRoute(detailEntry?.destination?.route)
    // Derived, so that the shell recomposes when the keyboard comes or goes, not on every frame of its animation.
    val ime = WindowInsets.ime
    val imeDensity = LocalDensity.current
    val keyboardShown by remember(ime, imeDensity) { derivedStateOf { ime.getBottom(imeDensity) > 0 } }
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    // Outlives the sheet: a link closes it and then navigates.
    val linkScope = rememberCoroutineScope()
    // Kept while the Pro page hides the bubble, or a list scrolled to its end would shift. Beside an open detail the
    // bubble floats over the detail column alone.
    val bubbleClearance = BubbleClearance.of(LocalDensity.current.fontScale, AskBubbleMetric.MAXIMUM_FONT_SCALE)
    val contentClearance = if (detailOpen && sideBySide) 0.dp else bubbleClearance
    // The tab whose hub search Ctrl+F asked for, until that hub has focused it.
    var searchRequest by remember { mutableStateOf<ShellTab?>(null) }
    var bannerHeight by remember { mutableIntStateOf(0) }
    val tabs = ShellTab.entries.map { StardewTab(trc("AppShell", it.title), it.key) }

    // Shows [tab] as its strip button does, from another tab.
    // Values, not local functions: a reference to a local function equals the one of the composition before, so the strip
    // or the sidebar could keep a tap that still saw the old [selected].
    val show: (ShellTab) -> Unit = show@{ tab ->
        if (tab == selected) return@show
        searchRequest = null
        // A reselect keeps the mark: on a root reached without the strip, popping to the root leaves the saved
        // screens held, so only the next return from another tab can drop them.
        val stale = tab.key in staleTabs
        if (stale) staleTabs = staleTabs - tab.key
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        // A tab a farm switch left behind comes back at its root: its saved screens showed the old farm.
        if (stale) navController.popBackStack(tab.rootRoute, inclusive = false)
    }

    // A tap on a strip button or a sidebar row: the chosen one returns to its root.
    val tap: (Int) -> Unit = { index ->
        val tab = ShellTab.entries[index]
        if (tab == selected) {
            navController.popBackStack(tab.rootRoute, inclusive = false)
            // ASV-671: the chosen section's detail goes too, one opened on the hub included.
            detailColumns.close(tab, userLeft = true)
        } else {
            show(tab)
        }
    }

    if (split) {
        SplitKeys(
            onSection = { index -> show(ShellTab.entries[index]) },
            onSearch = {
                // Today has no hub search.
                if (selected != ShellTab.Today) {
                    navController.popBackStack(selected.rootRoute, inclusive = false)
                    // A detail covering the hub would hide the search it asks for.
                    if (!sideBySide) detailColumns.close(selected, userLeft = true)
                    searchRequest = selected
                }
            },
        )
    }

    Row(
        modifier
            .fillMaxSize()
            .background(StardewTheme.colors.surfaceScreen),
    ) {
        if (split) {
            StardewSidebar(
                tabs = tabs,
                selectedIndex = selected.ordinal,
                onSelect = tap,
                width = ShellLayoutChooser.sidebarWidthDp(widthDp).dp,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .then(
                    if (split) {
                        // The sidebar stands in the start inset; the strip's place at the bottom is the content's.
                        Modifier
                            .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                            .windowInsetsPadding(
                                WindowInsets.systemBars.union(WindowInsets.displayCutout)
                                    .only(WindowInsetsSides.End + WindowInsetsSides.Bottom),
                            )
                    } else {
                        Modifier
                    },
                ),
        ) {
            // The bubble stands over the screens, so it is above the banner and the strip and never over the sidebar.
            Box(Modifier.weight(1f).fillMaxWidth()) {
                // ASV-687: the alerts on the screens and in the detail columns close on a deep link.
                CompositionLocalProvider(
                    LocalBubbleClearance provides contentClearance,
                    LocalDeepLinkCount provides detailColumns.deepLinks,
                ) {
                    DetailArea(
                        open = detailOpen,
                        sideBySide = sideBySide,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (split) {
                                    // The screens end at the keyboard's top; the banner stays under it, never riding on it.
                                    Modifier.windowInsetsPadding(
                                        WindowInsets.ime.exclude(WindowInsets(bottom = bannerHeight))
                                            .only(WindowInsetsSides.Bottom),
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        content = {
                            // ASV-671: while a detail is open, Back is the detail's alone (column first, then content), so
                            // every handler under the content column stands down, and a content page's own "go back" pops
                            // the content stack rather than asking the activity, which would answer with the detail.
                            val back = rememberNavigationEventDispatcherOwner(enabled = !detailOpen)
                            val pageBack: (() -> Unit)? = remember(detailOpen) {
                                if (detailOpen) ({ navController.popBackStack(); Unit }) else null
                            }
                            CompositionLocalProvider(
                                LocalNavigationEventDispatcherOwner provides back,
                                LocalPageBack provides pageBack,
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = startTab.route,
                                    // No status-bar padding here: each destination insets its own content, so a backdrop
                                    // (the item screen's) can draw under the status bar, as iOS's ignores the safe area.
                                ) {
                                    ShellTab.entries.forEach { tab ->
                                        navigation(route = tab.route, startDestination = tab.rootRoute) {
                                            tabDestinations(tab, navigator, providers) {
                                                if (tab == ShellTab.Today) {
                                                    if (todayRoot != null) {
                                                        todayRoot(navigator)
                                                    } else {
                                                        farmSwitch.Attach()
                                                        TodayRoute(navigator)
                                                    }
                                                } else {
                                                    ShellTabRoot(
                                                        tab,
                                                        farmName,
                                                        navigator,
                                                        focusSearch = searchRequest == tab,
                                                        onSearchFocused = { searchRequest = null },
                                                    ) { row -> navController.navigate(tab.hubRowRoute(row)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        column = {
                            CompositionLocalProvider(LocalBubbleClearance provides bubbleClearance) {
                                key(selected) {
                                    DetailColumnHost(detailColumns, selected, graphs[selected.ordinal], columnState)
                                }
                            }
                        },
                    )
                }
                if (!onPro && !keyboardShown) {
                    AskBubble(
                        onClick = { chatOpen = true },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            // From the safe area: a landscape phone's side bar or cutout.
                            .windowInsetsPadding(
                                WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.End),
                            )
                            .padding(end = AskBubbleMetric.trailing, bottom = AskBubbleMetric.bottom),
                    )
                }
            }
            Box(Modifier.onSizeChanged { bannerHeight = it.height }) { LocalShellBanner.current?.invoke() }
            if (!split) {
                StardewWoodTabStrip(tabs = tabs, selectedIndex = selected.ordinal, onSelect = tap)
            }
        }
    }
    if (chatOpen) {
        // Read only here: a shell drawn with no ShellEnvironment (the hub screenshots) never builds one.
        val environment = LocalShellEnvironment.current
        AssistantChat(
            onClose = { chatOpen = false },
            onDismisser = { detailColumns.dismissChat = it },
            onOpenLink = { link ->
                linkScope.launch {
                    val target = shellTargetOf(shellLinkOf(link.destination), environment.guideData)
                    navController.openShellLink(target, detailColumns, navigator)
                }
            },
        )
    }
}

private fun isProRoute(route: String?): Boolean = ShellTab.entries.any { route == ProRoutes.pro(it) }

/** How each feature's screens get their dependencies, pushing through one navigator. */
private class TabProviders(
    val villagers: VillagersDependenciesProvider,
    val checklists: ChecklistsDependenciesProvider,
    val farm: FarmDependenciesProvider,
    val explore: ExploreDependenciesProvider,
)

private fun tabProviders(navigator: ShellNavigator, farmSwitch: ProgressKeyWatch) = TabProviders(
    { tab -> farmSwitch.Attach(); rememberVillagersDependencies(tab, navigator) },
    { tab -> farmSwitch.Attach(); rememberChecklistsDependencies(tab, navigator) },
    { tab -> farmSwitch.Attach(); rememberFarmDependencies(tab, navigator) },
    { tab -> farmSwitch.Attach(); rememberExploreDependencies(tab, navigator) },
)

@Composable
private fun rememberTabProviders(navigator: ShellNavigator, farmSwitch: ProgressKeyWatch): TabProviders =
    remember(navigator) { tabProviders(navigator, farmSwitch) }

/**
 * Each section's column graph, set on its controller at once: a column that is not shown is not composed, and a
 * controller with no graph would drop its saved screens at the next save.
 */
@Composable
private fun rememberColumnGraphs(columns: DetailColumns, farmSwitch: ProgressKeyWatch): List<NavGraph> {
    val store = checkNotNull(LocalViewModelStoreOwner.current).viewModelStore
    val lifecycle = LocalLifecycleOwner.current
    return remember(columns, store, lifecycle) {
        ShellTab.entries.map { tab ->
            val controller = columns.controller(tab)
            val navigator = ShellNavigator(controller, columns, tab)
            val providers = tabProviders(navigator, farmSwitch)
            val graph = controller.createGraph(startDestination = DetailColumns.EMPTY) {
                composable(DetailColumns.EMPTY) {}
                navigation(route = tab.route, startDestination = tab.rootRoute) {
                    // A hub is never opened in a column.
                    tabDestinations(tab, navigator, providers) {}
                }
            }
            controller.setLifecycleOwner(lifecycle)
            controller.setViewModelStore(store)
            controller.graph = graph
            graph
        }
    }
}

/** What [tab]'s graph holds, in the content column and in its detail column alike; [root] is the tab's first screen. */
private fun NavGraphBuilder.tabDestinations(
    tab: ShellTab,
    navigator: ShellNavigator,
    providers: TabProviders,
    root: @Composable () -> Unit,
) {
    composable(tab.rootRoute) { root() }
    composable(
        tab.comingSoonPattern,
        arguments = listOf(navArgument(ShellTab.ROW_ARGUMENT) { type = NavType.IntType }),
    ) { backStackEntry ->
        val row = backStackEntry.arguments?.getInt(ShellTab.ROW_ARGUMENT) ?: 0
        ComingSoonScreen(feature = tab.hubRows.getOrNull(row)?.title ?: tab.title)
    }
    if (tab == ShellTab.Villagers) villagersTabDestinations(navigator, providers.villagers)
    villagerDestinations(tab, navigator, providers.villagers)
    if (tab == ShellTab.Checklists) checklistsTabDestinations(providers.checklists)
    checklistDestinations(tab, providers.checklists)
    farmDestinations(tab, providers.farm)
    exploreDestinations(tab, providers.explore)
    sharedTabDestinations(tab, navigator)
}

/**
 * The split layout's keyboard shortcuts (ASV-670, iOS `ShellHostViewController.keyCommands` at `034ccf35`, Ctrl for
 * Command): Ctrl+1…5 [onSection], Ctrl+F [onSearch]. They arrive as keys no view handled, so a focused text field keeps
 * its own, and they work with nothing focused, on every page, the Pro page included (it is pushed, not presented, on
 * both platforms). A dialog, a sheet or a menu is a window of its own, so keys typed there never reach this one; anything
 * modal a screen draws has to be one (a `Dialog`), or these keys act behind it.
 */
@Composable
private fun SplitKeys(onSection: (Int) -> Unit, onSearch: () -> Unit) {
    val view = LocalView.current
    val section by rememberUpdatedState(onSection)
    val search by rememberUpdatedState(onSearch)
    DisposableEffect(view) {
        val listener = ViewCompat.OnUnhandledKeyEventListenerCompat { _: View, event: KeyEvent ->
            val index = event.keyCode - KeyEvent.KEYCODE_1
            val isShortcut = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
                event.hasModifiers(KeyEvent.META_CTRL_ON) &&
                (index in ShellTab.entries.indices || event.keyCode == KeyEvent.KEYCODE_F)
            if (!isShortcut) {
                false
            } else {
                if (event.keyCode == KeyEvent.KEYCODE_F) search() else section(index)
                true
            }
        }
        ViewCompat.addOnUnhandledKeyEventListener(view, listener)
        onDispose { ViewCompat.removeOnUnhandledKeyEventListener(view, listener) }
    }
}

/**
 * The shell's view of the current farm and viewed player for the switch pop (ASV-402, ASV-407): [source] is the
 * [LocalShellEnvironment]'s [FarmStore] and co-op service ([ShellEnvironment.coop], whose per-farm `viewedPlayer(farmId)`
 * the watch reads, ASV-547; never the shell's [ShellEnvironment.viewedPlayer] flow), set by the first destination that reads
 * the environment through a dependencies provider, or by Today's own root ([Attach]), so a shell drawn without an
 * environment (the hub goldens) never reads one. Every screen that can switch farms (Farms, Farm Settings, a save
 * import) is such a destination, and Today's root is the first screen shown, so the watch is running before any
 * switch: a player switch from Today right after a re-creation too.
 */
@Stable
private class ProgressKeyWatch {
    /** What the watch follows: the store's current farm id and, through [coop], that farm's viewed player. */
    class Source(val store: FarmStore, val coop: CoopPlayers?)

    var source: Source? by mutableStateOf(null)
        private set

    @Composable
    fun Attach() {
        val environment = LocalShellEnvironment.current
        SideEffect {
            val now = source
            if (now == null || now.store !== environment.farmStore || now.coop !== environment.coop) {
                source = Source(environment.farmStore, environment.coop)
            }
        }
    }
}

/**
 * What a switch pop follows (ASV-407, ASV-547): the current farm id and **that farm's own** viewed player
 * (`coop.viewedPlayer(farmId)`, DECISIONS A20; [ProgressScope.HOST] with no farm or no co-op service), the pair
 * distinct, so a day change, a rename or a roster edit that keeps the viewed player emits nothing. Keyed on the farm id
 * (`flatMapLatest`), so a farm switch emits one pair, the new farm's with its stored player, never a mix of the old and
 * new; and the first pair is the stored player, never the shell's seed. Each pair read is handed to
 * [ShellProgressKeys.onRead] first (tests).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun progressKeys(store: FarmStore, coop: CoopPlayers?): Flow<ShellProgressKey> =
    store.currentFarmId()
        .flatMapLatest { id ->
            if (id == null || coop == null) {
                flowOf(ShellProgressKey(id, ProgressScope.HOST))
            } else {
                coop.viewedPlayer(id).map { ShellProgressKey(id, it) }
            }
        }
        .distinctUntilChanged()
        .onEach { key -> ShellProgressKeys.onRead?.invoke(key) }

/** One pair the switch pop follows: the current farm's id (null with no farm) and its viewed player's `playerId`. */
data class ShellProgressKey(val farmId: Long?, val playerId: String)

/** Seam for tests: sees every pair the shell's switch watch reads, the first one (what is already shown) included. */
@VisibleForTesting
internal object ShellProgressKeys {
    @Volatile
    var onRead: ((ShellProgressKey) -> Unit)? = null
}

/**
 * A hub tab's first screen: its hub over the Stardew backdrop (ASV-128), with the global search in its search
 * slot (ASV-143, iOS `AppShellCoordinator.makeHubTab`: every hub has its own search on its own stack). Today's
 * root is the shell's `todayRoot`, which has no search, as on iOS.
 *
 * The search is up from the field's first focus until "Cancel" (or back): meanwhile the results stand in for
 * the hub's list and "Cancel" sits at the bar's trailing edge (iOS `onActiveChanged` → `showCancelSearch`). A
 * result pushes on this tab ([SearchRouting]); back returns to the results, as iOS's search stays up under a
 * pushed result. The query and whether the search is up are saved with this hub's back stack entry, and its
 * [SearchViewModel] lives in that entry, so each hub keeps its own search while another tab is shown.
 */
@Composable
private fun ShellTabRoot(
    tab: ShellTab,
    farmName: String?,
    navigator: ShellNavigator,
    focusSearch: Boolean,
    onSearchFocused: () -> Unit,
    onOpenRow: (Int) -> Unit,
) {
    val rows = tab.hubRows.mapIndexed { index, row ->
        HubRow(
            title = trc("AppShell", row.title),
            icon = row.icon,
            group = trc("AppShell", row.group),
            action = StardewHubRowAction.Push,
            subtitle = if (row.showsCurrentFarm) farmName else null,
            onClick = { onOpenRow(index) },
        )
    }
    var active by rememberSaveable { mutableStateOf(false) }
    RecordAction(UsageFeature.SEARCH, active)
    var query by rememberSaveable { mutableStateOf("") }
    // Made at the first focus, so a hub never searched (and a shell drawn without a ShellEnvironment, as the
    // hub goldens are) reads nothing. Once made, it stays in this entry for the next search.
    val search = if (active) rememberHubSearch(tab) else null
    val focusManager = LocalFocusManager.current
    val inputModes = LocalInputModeManager.current
    val cancel: () -> Unit = {
        focusManager.clearFocus()
        active = false
        query = ""
        search?.model?.update("")
    }
    BackHandler(enabled = active, onBack = cancel)
    val searchFocus = remember { FocusRequester() }
    if (focusSearch) {
        // Ctrl+F (iOS `focusHubSearch`): the search comes up with its field focused. A hub just popped back to is
        // placed a frame later, so the request waits for one.
        LaunchedEffect(Unit) {
            active = true
            withFrameNanos {}
            searchFocus.requestFocus()
            onSearchFocused()
        }
    }
    if (search != null) {
        // The first focus made the model after the field's onFocused ran: prepare it now. A model made again
        // (the activity re-created) gets the saved query back.
        LaunchedEffect(search.model) {
            search.model.prepare()
            if (query.isNotBlank() && search.model.state.value == SearchState.Prompt) search.model.update(query)
        }
    }
    StardewHubScreen(
        title = trc("AppShell", tab.title),
        rows = rows,
        modifier = Modifier
            .stardewBackground()
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag(hubTestTag(tab)),
        search = {
            GlobalSearchField(
                query = query,
                onQueryChange = { text ->
                    query = text
                    if (text.isNotEmpty()) active = true
                    search?.model?.update(text)
                },
                onFocused = {
                    // Focus in touch mode (a tap, TalkBack's double tap) puts the search up. Focus the system
                    // gives the first field by itself without touch (a hardware keyboard) does not: a tap on the
                    // field or the first key then does.
                    if (inputModes.inputMode == InputMode.Touch) active = true
                    search?.model?.prepare()
                },
                // A tap on a field that already has focus sends no focus change: the press itself puts the search up.
                modifier = Modifier.focusRequester(searchFocus).pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        active = true
                    }
                },
            )
        },
        barTrailing = if (active) {
            { CancelSearchButton(onClick = cancel) }
        } else {
            null
        },
        replacement = search?.let { hubSearch ->
            {
                val state by hubSearch.model.state.collectAsState()
                SearchResults(
                    state = state,
                    onOpen = { entity -> SearchRouting.open(entity, tab, navigator) },
                    sprite = hubSearch.sprite,
                    modifier = Modifier.testTag(searchResultsTestTag(tab)),
                )
            }
        },
    )
}

/** A hub's search: its view model, in the hub's back stack entry, and the rows' sprite lookup. */
private class HubSearch(val model: SearchViewModel, val sprite: (itemId: String?, title: String) -> String?)

@Composable
private fun rememberHubSearch(tab: ShellTab): HubSearch {
    val environment = LocalShellEnvironment.current
    val model = viewModel(key = "search/${tab.key}") { SearchProviders.viewModel(environment.guideData) }
    // iOS `villagerAwareSprite`: an item's spriteKey by its id, otherwise the title (a villager's portrait).
    val sprite = rememberTodaySprite(environment.guideData)
    return remember(model, sprite) { HubSearch(model, sprite) }
}

/**
 * iOS `showCancelSearch`'s "Cancel" bar button, drawn as the bar's Report ([StardewReportButton]): `callout` capped as a
 * bar button's title, in the tint, the word dimmed while pressed, 44 to hit, no Material ripple (D3) (BACKLOG 11.8.3).
 */
@Composable
private fun CancelSearchButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = StardewNamedSize.Button.minimumHeight, minHeight = StardewNamedSize.Button.minimumHeight)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = StardewSpace.s),
    ) {
        Text(
            ShellStrings.CANCEL_SEARCH,
            style = StardewTheme.textStyle(StardewTextStyle.Callout, StardewTypography.BAR_BUTTON_MAXIMUM)
                .copy(color = StardewTheme.colors.tint),
            modifier = Modifier.alpha(if (pressed) StardewReportButtonMetric.PRESSED_ALPHA else 1f),
        )
    }
}

/** The tag of [tab]'s hub screen. */
fun hubTestTag(tab: ShellTab): String = "shell_hub_${tab.key}"

/** The tag of [tab]'s search results, while its search is up. */
fun searchResultsTestTag(tab: ShellTab): String = "shell_search_results_${tab.key}"

/**
 * The shared placeholder for a feature not built yet: the bar title naming [feature] (with
 * [farmName] under it, when given: the current farm, or the villager a villager route names) and a
 * line saying it is coming.
 */
@Composable
fun ComingSoonScreen(feature: String, modifier: Modifier = Modifier, farmName: String? = null) {
    Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).testTag(COMING_SOON_TAG)) {
        // [feature] is the English a route carries (a hub row's or a domain's title): translated only here.
        val shown = trc("AppShell", feature)
        StardewBarTitle(shown, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
        Text(
            ShellStrings.comingSoon(shown),
            style = StardewTheme.textStyle(StardewTextRole.Body),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StardewSpace.l, vertical = StardewSpace.m),
        )
    }
}

/** The tag of [ComingSoonScreen]. */
const val COMING_SOON_TAG: String = "shell_coming_soon"

/**
 * The destinations every tab's graph holds besides its own (ASV-131), each under the tab's route so
 * a result pushes on the tab it was opened from and back returns to the screen under it, as iOS
 * pushes on the opener's navigation stack (`AppShellCoordinator.openItem(_:on:)`,
 * `pushVillagerDetail(name:on:)`):
 *
 * - `tab/<key>/item/{id}`: the universal item detail; its links open further items on the same tab.
 * - `tab/<key>/soon/named/{feature}`: Coming soon naming the feature, for a destination no sprint
 *   has built yet (never for villagers).
 *
 * The villager routes (`tab/<key>/villager/{name}`, its schedule and events, `event/{id}`,
 * `children`) moved to [villagerDestinations] (ASV-167), which every tab's graph also calls. Never
 * register them here as well: a route is registered once per graph, because when two destinations
 * share a route, Navigation (2.10.2) keeps the **last** one registered, silently replacing the other.
 */
fun NavGraphBuilder.sharedTabDestinations(tab: ShellTab, navigator: ShellNavigator) {
    composable(
        ShellRoutes.itemPattern(tab),
        arguments = listOf(navArgument(ShellRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        val itemId = entry.arguments?.getString(ShellRoutes.ID).orEmpty()
        ItemDetailScreen(
            itemId = itemId,
            onOpenItem = { id -> navigator.openItem(tab, id) },
            // Fishing, Cooking, Museum, Books and Equipment open their Checklists route (ASV-200, ASV-300), Crops
            // its crop page (ASV-400); any other domain opens Coming soon naming it, until its sprint binds it.
            onOpenDomain = { title ->
                ChecklistsRoutes.domainRoute(tab, title, itemId)?.let(navigator::push)
                    ?: navigator.openComingSoon(tab, title)
            },
            onOpenVillager = { name -> navigator.openVillager(tab, name) },
            onShowOnMap = { focus -> navigator.push(MapRoutes.mapFocus(tab, focus.pinId, focus.layer.raw)) },
        )
    }
    composable(
        ShellRoutes.comingSoonPattern(tab),
        arguments = listOf(navArgument(ShellRoutes.FEATURE) { type = NavType.StringType }),
    ) { entry ->
        ComingSoonScreen(feature = entry.arguments?.getString(ShellRoutes.FEATURE).orEmpty())
    }
}

/**
 * The routes of the shell's destinations: [sharedTabDestinations], [villagerDestinations] (every
 * tab) and [villagersTabDestinations] (the Villagers tab only: its five hub rows and the friendship
 * editor). Each argument is URL-encoded with [Uri.encode] (a villager name can hold spaces, dots and
 * apostrophes, an item id parentheses); Navigation decodes it back.
 */
object ShellRoutes {
    const val ID: String = "id"
    const val NAME: String = "name"
    const val FEATURE: String = "feature"

    fun item(tab: ShellTab, id: String): String = "${tab.route}/item/${Uri.encode(id)}"
    fun villager(tab: ShellTab, name: String): String = "${tab.route}/villager/${Uri.encode(name)}"
    fun villagerSchedule(tab: ShellTab, name: String): String = "${villager(tab, name)}/schedule"
    fun comingSoon(tab: ShellTab, feature: String): String = "${tab.route}/soon/named/${Uri.encode(feature)}"

    // ASV-167: the villager pages, on every tab.
    fun villagerEvents(tab: ShellTab, name: String): String = "${villager(tab, name)}/events"
    fun event(tab: ShellTab, id: String): String = "${tab.route}/event/${Uri.encode(id)}"
    fun children(tab: ShellTab): String = "${tab.route}/children"

    // ASV-167: the Villagers tab's hub rows (iOS order) and the friendship editor, on that tab only.
    fun villagerList(tab: ShellTab): String = "${tab.route}/villagers"
    fun gifts(tab: ShellTab): String = "${tab.route}/gifts"
    fun birthdays(tab: ShellTab): String = "${tab.route}/birthdays"
    fun events(tab: ShellTab): String = "${tab.route}/events"
    fun friendshipList(tab: ShellTab): String = "${tab.route}/friendship"
    fun friendship(tab: ShellTab, name: String): String = "${friendshipList(tab)}/${Uri.encode(name)}"

    internal fun itemPattern(tab: ShellTab): String = "${tab.route}/item/{$ID}"
    internal fun villagerPattern(tab: ShellTab): String = "${tab.route}/villager/{$NAME}"
    internal fun villagerSchedulePattern(tab: ShellTab): String = "${villagerPattern(tab)}/schedule"
    internal fun villagerEventsPattern(tab: ShellTab): String = "${villagerPattern(tab)}/events"
    internal fun eventPattern(tab: ShellTab): String = "${tab.route}/event/{$ID}"
    internal fun friendshipPattern(tab: ShellTab): String = "${friendshipList(tab)}/{$NAME}"
    internal fun comingSoonPattern(tab: ShellTab): String = "${tab.route}/soon/named/{$FEATURE}"
}

/**
 * Opens the shared destinations (ASV-671: a villager, item or bundle page opened from the content column of a wide
 * window stands beside it) on a tab's back stack (iOS `AppShellCoordinator.openItem(_:on:)`
 * and friends). Screens get these as callbacks bound to their own tab; nothing here picks a tab.
 */
@Stable
class ShellNavigator(
    private val navController: NavHostController,
    /** The shell's detail columns; null only in a host that only pushes (tests). */
    private val columns: DetailColumns? = null,
    /** The section whose detail column [navController] drives; null for the content column. */
    private val column: ShellTab? = null,
) {
    /**
     * ASV-671: the one place a screen goes. From the content column a detail may stand beside it ([DetailColumns.show]);
     * from a detail column everything stays in it, but for a route of another tab's graph, which only the content holds.
     */
    private fun open(route: String) {
        val detail = columns
        when {
            detail == null -> navController.navigate(route)
            column == null -> if (!detail.show(route)) navController.navigate(route)
            DetailRouter.tabOf(route) == column -> navController.navigate(route)
            else -> detail.content.navigate(route)
        }
    }

    /** The universal item detail for [id], pushed on [tab]. */
    fun openItem(tab: ShellTab, id: String) = open(ShellRoutes.item(tab, id))

    /** The villager detail for the `Villagers.json` row [name], pushed on [tab]. */
    fun openVillager(tab: ShellTab, name: String) = open(ShellRoutes.villager(tab, name))

    /** [name]'s schedule, pushed on [tab]. */
    fun openVillagerSchedule(tab: ShellTab, name: String) = open(ShellRoutes.villagerSchedule(tab, name))

    /** [name]'s heart events, pushed on [tab] (ASV-167). */
    fun openVillagerEvents(tab: ShellTab, name: String) = open(ShellRoutes.villagerEvents(tab, name))

    /** The heart event [id] (`Events.json`), pushed on [tab] (ASV-167). */
    fun openEvent(tab: ShellTab, id: String) = open(ShellRoutes.event(tab, id))

    /** The children page (`Children.json`), pushed on [tab] (ASV-167). */
    fun openChildren(tab: ShellTab) = open(ShellRoutes.children(tab))

    /**
     * [name]'s friendship editor, pushed on the Villagers tab, the only graph that holds it: it is
     * opened from the Friendship list, a Villagers hub row (ASV-167).
     */
    fun openFriendship(name: String) = open(ShellRoutes.friendship(ShellTab.Villagers, name))

    /**
     * Any [route] built by a feature's route file (ASV-200: `ChecklistsRoutes`, the Checklists route
     * files), so a feature adds destinations without another method here. The route names its tab.
     */
    fun push(route: String) = open(route)

    /**
     * The entry of [route] on the back stack (a destination or a nested graph, ASV-252), or null when it is not on
     * it: a feature keeps state shared by a group of screens in its graph's entry, which is cleared when the group's
     * last screen leaves.
     */
    fun backStackEntry(route: String): NavBackStackEntry? =
        runCatching { navController.getBackStackEntry(route) }.getOrNull()

    /** Coming soon naming [feature], pushed on [tab]. */
    fun openComingSoon(tab: ShellTab, feature: String) = open(ShellRoutes.comingSoon(tab, feature))

    /**
     * The one paywall opener for the whole app: every locked feature, ad upsell and widget tap that sells Pro calls
     * this and nothing else (ASV-602). From any screen on any tab it selects the Explore tab, pops Explore to its hub
     * and pushes the Pro page, so Back returns to the Explore hub and there is never a second copy of the page. When the
     * page is already Explore's top screen it is only shown, not rebuilt, so an alert it holds is kept. The tab left
     * keeps its screens for a return by the tab strip; but Back from the Explore hub goes to Today's root, and the shell
     * then drops the screens that were pushed on Today ([StardewShell]). Call it on the main thread, once the shell's graph is set. It opens the page whether or not the
     * player has Pro (the page then says so). A farm or player switch's mark on Explore is cleared, so the page stays
     * when the player leaves by the tab strip and comes back ([StardewShell]).
     *
     * Another cross-tab opener (a deep link, [openDeepLink]) does the same: it selects the tab as the strip does, with
     * `restoreState = true`, pops it to its root, then pushes. Without `restoreState` the screens held for that tab stay
     * held, and after a farm switch the old farm's screen can come back. Today needs no mark of its own: the shell drops
     * its held screens whenever its root is shown ([StardewShell]).
     */
    fun openPro() {
        if (columns != null) columns.openPro() else navController.openPro()
    }

    /**
     * For tests: the screen on top, as its route pattern with each argument filled in, decoded
     * (`tab/Explore/item/(O)128`, `tab/Villagers/villager/Abigail`, a Long `tab/Farm/farms/edit/-1`); an optional query
     * argument that is null drops its `?key={arg}` segment (`tab/Farm/machines/calculator`, ASV-400). Null before the
     * graph is set.
     */
    @VisibleForTesting
    internal fun currentRoute(): String? {
        val entry = navController.currentBackStackEntry ?: return null
        val arguments = entry.arguments
        val pattern = entry.destination.route ?: return null
        val values = entry.destination.arguments.mapValues { (name, argument) -> arguments?.let { argument.type[it, name] } }
        // ASV-547 (BACKLOG 13.1.8): the pattern is normalised before any value is filled in, so a value holding `&` or
        // `?` reads back as is. Each null optional segment is dropped; a dropped first query segment leaves the next one
        // starting with `&`, which becomes the `?`.
        var route = pattern
        for ((name, value) in values) {
            if (value == null) route = route.replace(Regex("[?&][^?&=/]+=\\{${Regex.escape(name)}\\}"), "")
        }
        if ('?' !in route) route = route.replaceFirst('&', '?')
        // Then every argument at once, so a filled value is never searched again.
        return PLACEHOLDER.replace(route) { match -> values[match.groupValues[1]]?.toString() ?: match.value }
    }

    private companion object {
        val PLACEHOLDER = Regex("\\{([^{}]+)\\}")
    }
}

/**
 * ASV-705: beside the sidebar the status bar lies over the sidebar and the sky, both dark in either theme, and Android
 * has one icon style for the window: light icons read over both. The light theme's dark icons are put back when the
 * window goes to tabs, where they stay as they were.
 */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    val window = LocalActivity.current?.window
    DisposableEffect(view, window) {
        if (window == null) return@DisposableEffect onDispose {}
        val bars = WindowCompat.getInsetsController(window, view)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = false
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}
