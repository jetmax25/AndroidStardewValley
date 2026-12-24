package com.pickledgames.stardewvalleyguide.ui.equipment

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCatalog
import com.pickledgames.stardewvalleyguide.equipment.EquipmentPageModel
import com.pickledgames.stardewvalleyguide.equipment.EquipmentPageState
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsRoutes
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

/** The equipment page's test tags (iOS accessibility identifiers, `EquipmentViews.swift:225-255`). */
object EquipmentPageTags {
    /** The page's scrolling column. */
    const val SCREEN: String = "equipment.detail"
    const val OWNED: String = "equipment.detail.owned"
    const val WAIT: String = "equipment.detail.wait"
    const val STATS: String = "equipment.detail.stats"
    const val SOURCES: String = "equipment.detail.sources"

    /** A "Reward for" row: `equipment.reward.<achievementId>`. */
    fun reward(achievementId: String): String = "equipment.reward.$achievementId"
}

/** Which row a page shows: a row id (`equipment/row/<rowId>`) or an item id (`equipment/item/<itemId>`). */
sealed interface EquipmentPageTarget {
    val id: String

    data class Row(override val id: String) : EquipmentPageTarget

    data class Item(override val id: String) : EquipmentPageTarget
}

/**
 * An equipment row's page (ASV-315): iOS `EquipmentDetailView` / `EquipmentDetailContent` and
 * `EquipmentFeatureFactory.makeDetail` (`Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViews.swift:213-256`,
 * `EquipmentFeature.swift:121-124, 242-264` at `034ccf35`) over ASV-313's [EquipmentPageModel]. Shown at
 * `equipment/row/<rowId>` (a list row with no item, Checklists tab) and `equipment/item/<itemId>` (an item screen's
 * "Equipment details", every tab). The bar is the row's name with the farm line; then the page title; the "Owned" row (a
 * box; the row's tap toggles too) or, while the farm cannot have the row, the card saying why ("Trinkets drop once the
 * Combat Mastery perk is claimed."); for a hat the "Achievement" plank with one "Reward for: X" row per achievement
 * naming it, each pushing `achievement/<id>` on this page's own [tab] (an every-tab route, so the page never pushes a
 * Checklists-only one) for an id the achievements table holds, and nothing otherwise ([openReward]); "Stats" (none for
 * hats); "Where to find".
 *
 * Owned stays on the page, as iOS (it reloads in place, no go-back): the write is an edit a quick Back press cannot
 * cancel ([launchEdit]). The source is the group's when the page is opened above the Equipment screens, else this
 * page's own ([rememberEquipmentSource]); the model is this page's. An id no table holds shows the bar "Equipment" over
 * the backdrop alone, as iOS's `makeDetail` returning nil leaves nothing to push.
 */
@Composable
fun EquipmentPageScreen(
    deps: ChecklistsDependencies,
    tab: ShellTab,
    target: EquipmentPageTarget,
    modifier: Modifier = Modifier,
) {
    val source = rememberEquipmentSource(deps)
    val farmName = rememberShellFarmName()
    val scope = rememberCoroutineScope()
    val model = remember(source, target, deps, tab) {
        source?.let {
            val model = when (target) {
                is EquipmentPageTarget.Row -> EquipmentPageModel.of(target.id, it, scope)
                is EquipmentPageTarget.Item -> EquipmentPageModel.ofItem(target.id, it, scope)
            }
            model?.openAchievement = { id -> openReward(id, tab, it.catalog, deps.push) }
            model
        }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                model?.title ?: EquipmentScreenStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            if (model != null) {
                val state by model.state.collectAsState()
                if (state.isLoaded) {
                    EquipmentPageContent(
                        model = model,
                        state = state,
                        onToggle = { scope.launchEdit { model.toggle() } },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * A "Reward for" row's tap (ASV-447): pushes the page of [achievementId] on [tab] only when [catalog]'s achievements
 * table holds it, and nothing otherwise, as iOS (`AppShellCoordinator.swift:1003-1010`: the push happens only when
 * `makeDetail` returns a page) and as the Achievements list's row ([AchievementsRoutes.page]). The page has no
 * achievements source, so the id is checked against the catalog's rows, read once through the shared decoder
 * (`AchievementsTables`), not through a source-free `page` overload.
 */
internal fun openReward(achievementId: String, tab: ShellTab, catalog: EquipmentCatalog, push: (String) -> Unit) {
    if (catalog.hasAchievement(achievementId)) push(AchievementsRoutes.achievement(tab, achievementId))
}

/** The page's column (iOS `EquipmentDetailContent`): `space.l` at the sides, `space.m` on top and apart. */
@Composable
private fun EquipmentPageContent(
    model: EquipmentPageModel,
    state: EquipmentPageState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(EquipmentPageTags.SCREEN)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        Text(
            model.title,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle),
            modifier = Modifier.semantics { heading() },
        )
        val waitNote = state.waitNote
        if (state.isToggleable) {
            StardewRow(
                title = EquipmentPageModel.OWNED_TITLE,
                isChecked = state.isOwned,
                accessory = StardewRowAccessory.InPlace,
                onToggle = onToggle,
                onOpen = onToggle,
                modifier = Modifier.testTag(EquipmentPageTags.OWNED),
            )
        } else if (waitNote != null) {
            StardewFactCard(listOf(waitNote), Modifier.testTag(EquipmentPageTags.WAIT))
        }
        if (model.rewards.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(EquipmentPageModel.REWARDS_TITLE))
            Column {
                model.rewards.forEach { reward ->
                    StardewRow(
                        title = reward.title,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = { model.open(reward) },
                        modifier = Modifier.testTag(EquipmentPageTags.reward(reward.achievementId)),
                    )
                }
            }
        }
        if (model.facts.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(EquipmentPageModel.STATS_TITLE))
            // iOS draws the facts as one text joined by line breaks, one VoiceOver stop.
            StardewFactCard(
                model.facts,
                Modifier.testTag(EquipmentPageTags.STATS),
                spokenLabel = model.facts.joinToString("\n"),
            )
        }
        if (model.sources.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(EquipmentPageModel.SOURCES_TITLE))
            StardewFactCard(
                model.sources,
                Modifier.testTag(EquipmentPageTags.SOURCES),
                spokenLabel = model.sources.joinToString("\n"),
            )
        }
    }
}
