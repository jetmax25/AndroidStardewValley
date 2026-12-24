package com.pickledgames.stardewvalleyguide.ui.planner

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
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
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * The Crop Planner's root, `cropPlanner` on any tab (ASV-616; iOS `CropPlannerRootView`, `FarmPlannerFeature.swift` at
 * `034ccf35`): two opening rows. Free, as iOS; each page it opens is locked for a player without Pro.
 */
@Composable
fun CropPlannerScreen(onSeasonPlan: () -> Unit, onLayout: () -> Unit, modifier: Modifier = Modifier) {
    CropPlannerContent(rememberShellFarmName(), onSeasonPlan, onLayout, modifier)
}

@Composable
internal fun CropPlannerContent(
    farmName: String?,
    onSeasonPlan: () -> Unit,
    onLayout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlannerPage(trc("AppShell", FarmHubRoute.CropPlanner.title), farmName, modifier) {
        StardewRow(
            title = CropPlannerStrings.SEASON_PLAN,
            subtitle = CropPlannerStrings.SEASON_PLAN_SUBTITLE,
            onOpen = onSeasonPlan,
            modifier = Modifier.stardewRowInset().testTag(CropPlannerTags.SEASON_PLAN),
        )
        StardewRow(
            title = CropPlannerStrings.LAYOUT,
            subtitle = CropPlannerStrings.LAYOUT_SUBTITLE,
            onOpen = onLayout,
            modifier = Modifier.stardewRowInset().testTag(CropPlannerTags.LAYOUT),
        )
    }
}

/** The bar with its farm line, then [content] in a scrolling column. */
@Composable
internal fun PlannerPage(title: String, farmName: String?, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .padding(bottom = StardewSpace.m),
            ) {
                content()
            }
        }
    }
}

/** The root's words (iOS `FarmPlannerFeature.swift`), translated on each read. */
object CropPlannerStrings {
    val SEASON_PLAN: String get() = tr("Season Plan")
    val SEASON_PLAN_SUBTITLE: String get() = tr("Plantings, harvests and profit for one season")
    val LAYOUT: String get() = tr("Farm Layout")
    val LAYOUT_SUBTITLE: String get() = tr("Sprinklers and scarecrows on a tile grid")
}

/** The root's tags, as iOS's accessibility identifiers. */
object CropPlannerTags {
    const val SEASON_PLAN: String = "cropplanner.seasonPlan"
    const val LAYOUT: String = "cropplanner.layout"
}
