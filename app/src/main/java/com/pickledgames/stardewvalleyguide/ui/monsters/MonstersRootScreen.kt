package com.pickledgames.stardewvalleyguide.ui.monsters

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
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.monsters.KillGoalsModel
import com.pickledgames.stardewvalleyguide.monsters.MonsterListModel
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** One row of the Monsters root: its title (the bar title of the screen it opens) and that screen's route. */
data class MonstersRootRow(val key: String, val title: String, val route: String)

/** The Monsters root's rows and test tags (iOS `MonstersFeatureFactory.rootRows`). */
object MonstersRoot {
    /** In iOS order: "Kill goals", then "Monster list". */
    val rows: List<MonstersRootRow>
        get() = listOf(
            MonstersRootRow("goals", KillGoalsModel.SCREEN_NAME, MonstersRoutes.goals),
            MonstersRootRow("all", MonsterListModel.SCREEN_NAME, MonstersRoutes.list),
        )

    /** A row's test tag: `monsters.root.goals`, `monsters.root.all`. */
    fun tag(row: MonstersRootRow): String = "monsters.root.${row.key}"

    /** The failure row under the bar ([MonstersStrings.LOAD_FAILED]). */
    const val LOAD_FAILED_TAG: String = "monsters.root.loadFailed"
}

/**
 * The Monsters root, `monsters` (ASV-303): iOS `MonstersRootView` and `MonstersRootHostingController`
 * (`Packages/MonstersFeature/Sources/MonstersFeature/MonstersViews.swift:19-38`, `MonstersFeature.swift:68-76,
 * 112-131` at `034ccf35`). The bar "Monsters" alone (iOS's root sets no farm line, `MonstersFeature.swift:78-81`; only
 * the lists do, `:170`; ASV-445), then two rows, "Kill goals" and "Monster list", each pushing its list on the
 * Checklists tab (both are Checklists-only routes, as the root is).
 *
 * The rows need no source, but the root reads the group's holder ([rememberMonstersHolder]) for its failure flag:
 * tables that fail to load draw the failure row under the bar ([MonstersStrings.LOAD_FAILED]) instead of crashing
 * (ASV-537).
 * The holder lives in the group's entry, so reading it here builds the group's source as the root opens.
 */
@Composable
fun MonstersRootScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val loadFailed = rememberMonstersHolder(deps).loadFailed.collectAsState().value
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                MonstersStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                coop = rememberCoopChrome(CoopScreen.MONSTERS),
            )
            if (loadFailed) {
                StardewCenteredRow(
                    MonstersStrings.LOAD_FAILED,
                    Modifier
                        .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m)
                        .testTag(MonstersRoot.LOAD_FAILED_TAG),
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m),
            ) {
                MonstersRoot.rows.forEach { row ->
                    StardewRow(
                        title = row.title,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = { deps.push(row.route) },
                        modifier = Modifier.testTag(MonstersRoot.tag(row)),
                    )
                }
            }
        }
    }
}
