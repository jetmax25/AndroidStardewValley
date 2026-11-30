package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.villagers.ChildStageRow
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables

/**
 * The Children screen (ASV-170), iOS `ChildrenView` / `ChildrenHostingController` (`VillagerRelationshipViews.swift` at
 * `034ccf35`, pushed by `VillagersFeatureFactory.makeChildren`): under the bar ("Children" over the farm line, as every
 * pushed villager screen's), the wait after saying yes, then stages 1–4 from `Children.json`, each a plank naming the
 * step over one card of words ([ChildrenText]). Read-only: the stages hold no per-farm state, so there is no list id,
 * search or box (iOS orchestrator decision, 2026-11-14). On route `children` of every tab ([villagerDestinations]).
 */
@Composable
fun ChildrenScreen(deps: VillagersDependencies, modifier: Modifier = Modifier) {
    val content by produceState<ChildrenContent?>(null, deps.guideData) { value = ChildrenContent.load(deps.guideData) }
    // The bar's farm line, blank until the store's first emission (iOS `installBarTitle`).
    val farmLine by produceState<String?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = it?.displayName ?: farmDisplayName("") }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(VillagerRelationshipStrings.CHILDREN, Modifier.padding(vertical = StardewSpace.s), farm = farmLine)
            val loaded = content ?: return@Column
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                contentPadding = PaddingValues(
                    start = StardewSpace.m, end = StardewSpace.m, top = StardewSpace.s, bottom = StardewSpace.xl,
                ),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(loaded.stages, key = { it.id }) { stage ->
                    val words = ChildrenText.text(stage, loaded.buildingNames::get)
                    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                        StardewPlank(StardewPlankForm.Plain(stage.name))
                        StardewCard(
                            Modifier
                                .testTag(VillagerRelationshipTags.childStage(stage.id))
                                .clearAndSetSemantics { contentDescription = words },
                        ) {
                            Text(
                                words,
                                style = StardewTheme.textStyle(StardewTextRole.Body),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The stages by `order` (iOS `childStages()`) and `Buildings.json`'s names, read once. */
@Immutable
internal class ChildrenContent(val stages: List<ChildStageRow>, val buildingNames: Map<String, String>) {
    companion object {
        suspend fun load(guideData: GuideData): ChildrenContent = ChildrenContent(
            VillagerTables(guideData).childStages(),
            VillagerRelationshipContent.buildingNames(guideData),
        )
    }
}
