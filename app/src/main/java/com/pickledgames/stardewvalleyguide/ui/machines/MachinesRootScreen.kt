package com.pickledgames.stardewvalleyguide.ui.machines

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.machines.ArtisanText
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * The Machines root (ASV-463), iOS `ArtisanRootHostingController` / `ArtisanRootView`
 * (`Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanFeature.swift`, `ArtisanViews.swift` at `034ccf35`): the bar
 * "Machines" with the farm line (re-read on each appearance through the shell's farm name), then one row per screen,
 * "Machine list" (pushes `machines/list` on [tab]) and "Chain calculator" (`machines/calculator` on [tab], ASV-464).
 *
 * It holds the group's source ([rememberMachinesSource]) though it draws none of it, so the tables are read while the
 * root is on screen and the list it pushes reads the same holder (A14). Also drawn in place on `machine/{id}` for an
 * id the table does not hold (iOS `openSearchResult` falls back to `makeMachinesScreen`), where the holder is that
 * entry's own. No Report button (LANES rule 7).
 *
 * Co-op (ASV-481, iOS `coopScoped(.machines, …)`, `AppShellCoordinator.swift:745`): on a farm with more than one player
 * the bar carries the player switcher ([CoopScreen.MACHINES]: `machines` is shared, `professionToggles` a player's own),
 * mounted here so the root drawn in place of an unknown machine carries it too. The Machine list, a machine's page and
 * the chain calculator carry no co-op item. The group's holder keys on no player: `machines` is shared.
 */
@Composable
fun MachinesRootScreen(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    rememberMachinesSource(deps, tab)
    MachinesRoot(
        farmName = rememberShellFarmName(),
        coop = rememberCoopChrome(CoopScreen.MACHINES),
        onOpen = { destination -> deps.push(destination.route(tab)) },
        modifier = modifier,
    )
}

/**
 * The root's drawing: the bar (with [coop], its co-op item, when given), then [MachinesRootMetric.rows] `space.s` in from
 * the sides, `space.m` from the top.
 */
@Composable
internal fun MachinesRoot(
    farmName: String?,
    onOpen: (MachinesDestination) -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(MachinesRootMetric.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m)
                    .testTag(MachinesRootMetric.SCREEN_TAG),
            ) {
                MachinesRootMetric.rows.forEach { (title, destination) ->
                    StardewRow(title = title, onOpen = { onOpen(destination) })
                }
            }
        }
    }
}

/** Where a root row goes (iOS `ArtisanFeatureFactory.Destination`). */
enum class MachinesDestination {
    LIST,
    CALCULATOR;

    /** The row's route on [tab]. */
    fun route(tab: ShellTab): String = when (this) {
        LIST -> MachinesRoutes.list(tab)
        CALCULATOR -> MachinesRoutes.calculator(tab)
    }
}

/** The root's words and tags. */
object MachinesRootMetric {
    /** The root's bar title, the Farm hub row's title (iOS `ArtisanFeatureFactory.title`). */
    val TITLE: String get() = tr("Machines")

    /** The second row and the calculator's bar title (iOS `ChainCalculatorViewModel.screenName`). */
    val CALCULATOR_TITLE: String get() = tr("Chain calculator")

    /** The rows' column. */
    const val SCREEN_TAG: String = "artisan.root"

    /** The rows in order: each title and where it opens (iOS `ArtisanFeatureFactory.rootRows`). */
    val rows: List<Pair<String, MachinesDestination>>
        get() = listOf(
            ArtisanText.LIST_SCREEN_NAME to MachinesDestination.LIST,
            CALCULATOR_TITLE to MachinesDestination.CALCULATOR,
        )
}
