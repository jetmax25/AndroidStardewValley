package com.pickledgames.stardewvalleyguide.ui.skills

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.skills.SkillsRootModel
import com.pickledgames.stardewvalleyguide.skills.SkillsSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The Skills root's test tags (iOS accessibility identifiers). */
object SkillsRootTags {
    const val FARMER_LEVEL: String = "skills.farmerLevel"
    const val MASTERY: String = "skills.mastery"

    /** The failure row under the bar ([SkillsRootStrings.LOAD_FAILED]). */
    const val LOAD_FAILED: String = "skills.loadFailed"

    /** A skill's row: `skills.row.<skill id>`. */
    fun row(skillId: String): String = "skills.row.$skillId"
}

/** The Skills root's own words beyond its model's, read through the catalog. */
object SkillsRootStrings {
    /** The row drawn under the bar when the Skills tables failed to load (Android only; ASV-537, BACKLOG 13.4.3). */
    val LOAD_FAILED: String get() = tr("Skills could not be loaded.")
}

/**
 * The Skills root, the Checklists hub row's screen (ASV-307): iOS `SkillsRootView` / `SkillsRootContent` and
 * `SkillsFeatureFactory.makeSkillsScreen` (`Packages/SkillsFeature/Sources/SkillsFeature/SkillsViews.swift:31-66`,
 * `SkillsFeature.swift:61-68` at `034ccf35`) over ASV-306's [SkillsRootModel]. The bar "Skills" with the farm line;
 * the card "Farmer level N"; the plank "Skills" over one row per skill ("Level 10 · Tiller, Artisan"), each pushing
 * the skill's page `skill/{id}` on the Checklists tab; then the Mastery row ("1 of 5 claimed"), pushing `skills/mastery`
 * (a Checklists-only route: the root is only ever on that tab).
 *
 * The source is the group's ([rememberSkillsSource]) and follows the current farm itself, so an edit on a pushed page
 * shows here on Back; the model is this screen's, one per source ([rememberKeyedScope]: a co-op player switch stops the
 * old player's model, ASV-537). Tables that fail to load draw the failure row under the bar
 * ([SkillsRootStrings.LOAD_FAILED]).
 */
@Composable
fun SkillsRootScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    // One holder read (A14): the source and the failed flag both come from it.
    val holder = rememberSkillsHolder(deps, ShellTab.Checklists)
    val source = holder.source.collectAsState().value
    val loadFailed = holder.loadFailed.collectAsState().value
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                SkillsRootModel.SKILLS_TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = rememberCoopChrome(CoopScreen.SKILLS),
            )
            if (loadFailed) {
                StardewCenteredRow(
                    SkillsRootStrings.LOAD_FAILED,
                    Modifier
                        .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m)
                        .testTag(SkillsRootTags.LOAD_FAILED),
                )
            }
            if (source != null) SkillsRootContent(source, deps, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** iOS `SkillsRootContent`: `space.l` at the sides, `space.m` on top and between the blocks. */
@Composable
private fun SkillsRootContent(source: SkillsSource, deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    // The model's collectors end with its source (ASV-537); the model writes nothing, so no write runs on this scope.
    val scope = rememberKeyedScope(source, deps)
    val model = remember(source, deps) {
        SkillsRootModel(source, scope).also { model ->
            model.openSkill = { id -> deps.push(SkillsRoutes.skill(ShellTab.Checklists, id)) }
            model.openMastery = { deps.push(SkillsRoutes.mastery) }
        }
    }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        StardewFactCard(listOf(state.farmerLevelText), Modifier.testTag(SkillsRootTags.FARMER_LEVEL))
        StardewPlank(StardewPlankForm.Plain(SkillsRootModel.SKILLS_TITLE))
        Column {
            state.rows.forEach { row ->
                StardewRow(
                    title = row.title,
                    subtitle = row.subtitle,
                    accessory = StardewRowAccessory.Opens,
                    onOpen = { model.open(row.id) },
                    modifier = Modifier.testTag(SkillsRootTags.row(row.id)),
                )
            }
        }
        StardewRow(
            title = SkillsRootModel.MASTERY_ROW_TITLE,
            subtitle = state.masterySubtitle,
            accessory = StardewRowAccessory.Opens,
            onOpen = model::openMasteryList,
            modifier = Modifier.testTag(SkillsRootTags.MASTERY),
        )
    }
}
