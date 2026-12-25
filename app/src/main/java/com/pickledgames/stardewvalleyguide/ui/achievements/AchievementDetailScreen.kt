package com.pickledgames.stardewvalleyguide.ui.achievements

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.achievements.AchievementHatRow
import com.pickledgames.stardewvalleyguide.achievements.AchievementPageModel
import com.pickledgames.stardewvalleyguide.achievements.AchievementPageState
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The achievement page's test tags (iOS accessibility identifiers). */
object AchievementDetailTags {
    /** The page's scrolling column. */
    const val SCREEN: String = "achievements.detail"
    const val DONE: String = "achievements.detail.done"
    const val REQUIREMENT: String = "achievements.detail.requirement"
    const val PROGRESS: String = "achievements.detail.progress"

    /** A reward hat's row (or its text card when the item graph lacks it). */
    fun hat(itemId: String): String = "achievements.hat.$itemId"
}

/**
 * An achievement's page, `achievement/{id}` on any tab (ASV-311): iOS `AchievementDetailView` /
 * `AchievementDetailContent` and `AchievementsFeatureFactory.makeDetail` (`Packages/AchievementsFeature/Sources/
 * AchievementsFeature/AchievementsViews.swift:44-110`, `AchievementsFeature.swift:69-73, 132-148` at `034ccf35`) over
 * ASV-310's [AchievementPageModel]. The bar is the achievement's name with the farm line; then the page title, the Done
 * row (its box and the row both toggle the hand flag; "24 / 30 · Computed" under it), the "Requirement" plank over its
 * card, the progress card when the app counts the goal, and the "Reward" plank over a row per hat (its sprite, opening
 * the item on [tab]) or, for a hat the item graph lacks, its id as text.
 *
 * Done stays on the page, as iOS (no go-back, DECISIONS A12): the write is an edit a quick Back press cannot cancel
 * ([launchEdit]). The source is the achievements group's when the page is opened above the list, else this page's own
 * ([rememberAchievementsSource]); the model is this page's. An id the table does not hold (only search pushes one) shows
 * the Achievements list on [tab] instead, as iOS's search falls back to `makeAchievementsScreen`.
 */
@Composable
fun AchievementDetailScreen(deps: ChecklistsDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val source = rememberAchievementsSource(deps)
    if (source == null) {
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val scope = rememberCoroutineScope()
    val model = remember(source, id) {
        AchievementPageModel.of(id, source, scope)?.also { it.openItem = deps.openItem }
    }
    if (model == null) {
        AchievementsListScreen(deps, tab, modifier)
        return
    }
    val farmName = rememberShellFarmName()
    // The hats' art: each item's `spriteKey` (iOS `deps.sprite(hat.itemID, hat.name)`); the graph is the one the source
    // already read (GuideData keeps it), so this is a lookup, not a second build.
    val graph by produceState<ItemGraph?>(null, deps.guideData) { value = deps.guideData.itemGraph() }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(model.title, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            val state by model.state.collectAsState()
            if (state.isLoaded) {
                AchievementDetailContent(
                    model = model,
                    state = state,
                    sprite = { hat -> graph?.item(hat.itemId)?.spriteKey },
                    onToggle = { scope.launchEdit { model.toggle() } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** The page's column (iOS `AchievementDetailContent`): `space.l` at the sides, `space.m` on top and apart. */
@Composable
private fun AchievementDetailContent(
    model: AchievementPageModel,
    state: AchievementPageState,
    sprite: (AchievementHatRow) -> String?,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(AchievementDetailTags.SCREEN)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        Text(
            model.title,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle),
            modifier = Modifier.semantics { heading() },
        )
        StardewRow(
            title = AchievementPageModel.DONE_TITLE,
            subtitle = state.doneSubtitle,
            isChecked = state.status.isCompleted,
            accessory = StardewRowAccessory.InPlace,
            onToggle = onToggle,
            onOpen = onToggle,
            modifier = Modifier.testTag(AchievementDetailTags.DONE),
        )
        StardewPlank(StardewPlankForm.Plain(AchievementPageModel.REQUIREMENT_TITLE))
        StardewFactCard(listOf(model.requirement), Modifier.testTag(AchievementDetailTags.REQUIREMENT))
        state.progressCardText?.let { text ->
            StardewFactCard(listOf(text), Modifier.testTag(AchievementDetailTags.PROGRESS))
        }
        if (model.hats.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(AchievementPageModel.REWARDS_TITLE))
            Column {
                model.hats.forEach { hat ->
                    if (hat.opens) {
                        StardewRow(
                            title = hat.name,
                            sprite = sprite(hat),
                            showsSprite = true,
                            accessory = StardewRowAccessory.Opens,
                            onOpen = { model.open(hat) },
                            modifier = Modifier.testTag(AchievementDetailTags.hat(hat.itemId)),
                        )
                    } else {
                        StardewFactCard(listOf(hat.name), Modifier.testTag(AchievementDetailTags.hat(hat.itemId)))
                    }
                }
            }
        }
    }
}
