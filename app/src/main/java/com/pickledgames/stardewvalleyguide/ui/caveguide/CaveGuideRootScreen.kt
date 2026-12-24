package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.caveguide.ForgeModel
import com.pickledgames.stardewvalleyguide.caveguide.MinesHomeModel
import com.pickledgames.stardewvalleyguide.caveguide.SecretAreasModel
import com.pickledgames.stardewvalleyguide.caveguide.SkullCavernModel
import com.pickledgames.stardewvalleyguide.caveguide.VolcanoModel
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/*
 * ASV-569: the Cave Guide's root, iOS `CaveGuideFeatureFactory.rootRows` and `CaveGuideRootView`
 * (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveGuideFeature.swift:113-135, 237-266` and `MinesViews.swift:10-39`
 * at `034ccf35`).
 */

/** The root's rows and where each opens (iOS `CaveGuideFeatureFactory.Destination` and `rootRows`). */
object CaveGuideRoot {
    /** The bar title, equal to the Explore hub row's (iOS `CaveGuideFeatureFactory.title`). */
    val TITLE: String get() = tr("Cave Guide")

    /** The root's destinations. */
    enum class Destination { MINES, SKULL_CAVERN, VOLCANO, FORGE, SECRET_AREAS }

    /** A root row: its title (its screen's bar title) and where it opens. */
    data class Row(val title: String, val destination: Destination)

    /** The root's rows, in order (iOS `rootRows`). */
    val rows: List<Row> get() = listOf(
        Row(MinesHomeModel.SCREEN_NAME, Destination.MINES),
        Row(SkullCavernModel.SCREEN_NAME, Destination.SKULL_CAVERN),
        Row(VolcanoModel.SCREEN_NAME, Destination.VOLCANO),
        Row(ForgeModel.SCREEN_NAME, Destination.FORGE),
        Row(SecretAreasModel.SCREEN_NAME, Destination.SECRET_AREAS),
    )

    /** Where a root row opens on [tab] (iOS `CaveGuideRootHostingController.open`). */
    fun route(tab: ShellTab, destination: Destination): String = when (destination) {
        Destination.MINES -> CaveGuideRoutes.mines(tab)
        Destination.SKULL_CAVERN -> CaveGuideRoutes.skull(tab)
        Destination.VOLCANO -> CaveGuideRoutes.volcano(tab)
        Destination.FORGE -> CaveGuideRoutes.forge(tab)
        Destination.SECRET_AREAS -> CaveGuideRoutes.secretAreas(tab)
    }
}

/** The root's test tags (Android only: iOS's rows carry none). */
object CaveGuideRootTags {
    /** A root row's tag. */
    fun row(destination: CaveGuideRoot.Destination): String = "caveGuide.root.${destination.name}"
}

/**
 * The Cave Guide's root: the bar "Cave Guide" and one row per cave, each pushing its screen on [tab] (iOS pushes on the
 * root's own stack). Every cave domain is shared, so the bar carries the Shared badge, never the switcher
 * (`coopScoped(.caveGuide, …)`, `CoopScreen.CAVE_GUIDE`). iOS sets no farm line on the root, and the root is not a
 * `ReportableScreen` (LANES rule 7), so there is no Report button. Nothing loads here, so there is no loading state.
 */
@Composable
fun CaveGuideRootScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                CaveGuideRoot.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                coop = rememberCoopChrome(CoopScreen.CAVE_GUIDE),
            )
            Column(Modifier.verticalScroll(rememberScrollState()).clearOfAskBubble().padding(vertical = StardewSpace.m)) {
                CaveGuideRoot.rows.forEach { row ->
                    StardewRow(
                        title = row.title,
                        onOpen = { deps.push(CaveGuideRoot.route(tab, row.destination)) },
                        modifier = Modifier.stardewRowInset().testTag(CaveGuideRootTags.row(row.destination)),
                    )
                }
            }
        }
    }
}
