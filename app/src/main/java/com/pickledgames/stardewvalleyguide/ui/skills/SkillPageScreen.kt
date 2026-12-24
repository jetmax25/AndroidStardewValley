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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.skills.SkillPageModel
import com.pickledgames.stardewvalleyguide.skills.SkillPageState
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.skills.SkillsRootModel
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * The page's own title before its source has read the tables (ASV-413, BACKLOG 11.1.4): a skill id capitalised
 * (`farming` → "Farming"), so the bar draws the skill's name in its first frame instead of the group's "Skills". Every
 * `Skills.json` id is its name so written (`SprintFiveFirstFrameTest` pins each row). A search result's
 * `profession.<id>` names no skill until the professions are read, so it keeps "Skills" until then; once the source
 * has read the tables the row's own name is drawn, and an id the tables lack draws "Skills".
 */
internal fun skillTitleFromId(id: String): String =
    if (id.isEmpty() || '.' in id) SkillsRootModel.SKILLS_TITLE else id.replaceFirstChar(Char::uppercaseChar)

/** The skill page's test tags (iOS accessibility identifiers). */
object SkillPageTags {
    /** The page's scrolling column. */
    const val SCREEN: String = "skills.page"
    const val LEVEL: String = "skills.level"
    const val LEVEL5: String = "skills.tier5"
    const val LEVEL10: String = "skills.tier10"
    const val LOCKED: String = "skills.locked"
    const val RESPEC: String = "skills.respec"
}

/**
 * A skill's page, `skill/{id}` on any tab (ASV-307): iOS `SkillDetailView` / `SkillDetailContent` and
 * `SkillsFeatureFactory.makeSkillDetail` (`Packages/SkillsFeature/Sources/SkillsFeature/SkillsViews.swift:70-139`
 * at `034ccf35`) over ASV-306's [SkillPageModel]. The bar is the skill's name with the farm line; then the level card
 * ([StardewStepperCard] "Farming level 5", 0…10, one TalkBack stop named "Farming level"), the plank "Level 5
 * profession" over its two cards from level 5, the plank "Level 10 profession" over its cards at level 10 (two under the
 * chosen level-5 one, else all four), the locked card for a tier not yet reached, and the plank "Statue of Uncertainty"
 * over its card.
 *
 * Every write stays on the page, as iOS (each reloads in place, no pop): a step and a card's tap are edits a quick Back
 * press cannot cancel ([launchEdit]). A step hands only its direction to [SkillPageModel.step], which reads the level
 * fresh under `SkillsProgress.lockFor` (the farm's and player's process-wide lock, ASV-446), so two quick taps move two
 * levels, even from two pages on two tabs. A card's tap hands its id to [SkillPageModel.toggle], which
 * alone decides choose or un-choose. The source is the Skills group's when the page is pushed from the root, else
 * this page's own ([rememberSkillsSource]); the model is this page's. The route id is a skill id or a search result's
 * `profession.<id>`; an id the tables name neither way shows the bar "Skills" over the backdrop alone.
 */
@Composable
fun SkillPageScreen(deps: ChecklistsDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val source = rememberSkillsSource(deps, tab)
    val farmName = rememberShellFarmName()
    val scope = rememberCoroutineScope()
    val model = remember(source, id) { source?.let { SkillPageModel.of(id, it, scope) } }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                model?.title ?: if (source == null) skillTitleFromId(id) else SkillsRootModel.SKILLS_TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            if (model != null) {
                val state by model.state.collectAsState()
                if (state.isLoaded) {
                    SkillPageContent(
                        model = model,
                        state = state,
                        onStep = { up -> scope.launchEdit { model.step(up) } },
                        onToggle = { professionId -> scope.launchEdit { model.toggle(professionId) } },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** iOS `SkillDetailContent`: `space.l` at the sides, `space.m` on top and between the blocks. */
@Composable
private fun SkillPageContent(
    model: SkillPageModel,
    state: SkillPageState,
    onStep: (up: Boolean) -> Unit,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(SkillPageTags.SCREEN)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        StardewStepperCard(
            text = state.levelText,
            name = model.levelName,
            value = state.level.toString(),
            canDecrement = state.level > 0,
            canIncrement = state.level < SkillsProgress.MAX_LEVEL,
            onStep = onStep,
            modifier = Modifier.testTag(SkillPageTags.LEVEL),
        )
        if (state.tier5.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(SkillPageModel.LEVEL5_TITLE))
            ProfessionPair(state.tier5, onToggle, Modifier.testTag(SkillPageTags.LEVEL5))
        }
        if (state.tier10.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(SkillPageModel.LEVEL10_TITLE))
            ProfessionPair(state.tier10, onToggle, Modifier.testTag(SkillPageTags.LEVEL10))
        }
        state.lockedText?.let { StardewFactCard(listOf(it), Modifier.testTag(SkillPageTags.LOCKED)) }
        model.respecText?.let { respec ->
            StardewPlank(StardewPlankForm.Plain(SkillPageModel.STATUE_TITLE))
            StardewFactCard(listOf(respec), Modifier.testTag(SkillPageTags.RESPEC))
        }
    }
}
