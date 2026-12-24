package com.pickledgames.stardewvalleyguide.ui.crops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.FruitTreeRow
import com.pickledgames.stardewvalleyguide.crops.fruitTrees
import com.pickledgames.stardewvalleyguide.crops.known
import com.pickledgames.stardewvalleyguide.crops.knownSeasons
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * A fruit tree's page (ASV-421), iOS `FruitTreeDetailViewController` / `FruitTreeDetailView` (`Packages/CropsFeature/
 * Sources/CropsFeature/FruitTreeDetail.swift` at `034ccf35`): under the bar (the tree's name), the Detail header (the
 * fruit's sprite and the tree's name), the facts on one card ("Fruits in Fall" / "Fruits in no season", "28 days to
 * mature", "Sapling: 4000g" when a shop sells it; one TalkBack stop), then the chips "Open <fruit>" and "Open
 * <sapling>", each opening its item on [tab] ([FarmDependencies.openItem]).
 *
 * - [id] is a `FruitTrees.json` id (the fruit's item id); the "Crops details" button of the fruit's item page
 *   ([CropsRoutes.fruitItem], which a Crops list tree row opens) pushes it. A tree with a season name this build does
 *   not know is an unknown id here ([com.pickledgames.stardewvalleyguide.crops.known]; iOS's loader drops it).
 * - No Report button: iOS's fruit tree detail is not a `ReportableScreen` (LANES rule 7). No calculator: FarmCalc plans
 *   crops only (iOS SVG-225 G3).
 * - While the table loads the backdrop is drawn alone, so the bar's first title is the tree's (BACKLOG 11.1.4); for an
 *   id the table does not hold, the bar reads "Crops" over the backdrop alone.
 * - The name is in `screenTitle`, not iOS's `.displayTitle` (`FruitTreeDetail.swift`): beside the frame the 48 sp display
 *   face would break "Pomegranate Tree" mid-word (ticket Decisions).
 */
@Composable
fun FruitTreePageScreen(deps: FarmDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val tables by produceState<FruitTreeTables?>(null, deps.guideData) {
        value = FruitTreeTables(deps.guideData.fruitTrees().rows, deps.guideData.itemGraph())
    }
    val loaded = tables
    if (loaded == null) {
        // The table resolves off the main thread in a frame or two: the page's background meanwhile.
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val configuration = LocalConfiguration.current
    val facts = remember(loaded, id, configuration) {
        // A tree with an unknown season name is an unknown id: iOS's loader drops it (`FruitTreeRow.dto` nil).
        loaded.trees.known(id)?.let { FruitTreeFacts.of(it, loaded.graph) }
    }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(facts?.tree?.name ?: CropsText.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s))
            if (facts != null) {
                FruitTreePage(
                    facts = facts,
                    sprite = ItemSprite.of(loaded.graph, facts.tree.fruitItemId, facts.tree.name),
                    onOpen = { itemId -> deps.openItem(itemId) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** `FruitTrees.json`'s rows with the item graph the names and the sprite come from. */
private class FruitTreeTables(val trees: List<FruitTreeRow>, val graph: ItemGraph)

/** The page under the bar (iOS's `VStack`, `space.m` apart, `space.l` at the sides). */
@Composable
internal fun FruitTreePage(facts: FruitTreeFacts, sprite: String?, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(FruitTreePageMetric.SCREEN_TAG)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.s, bottom = StardewSpace.l),
    ) {
        StardewDetailHeader(name = facts.tree.name, art = StardewDetailArt.Sprite(sprite))
        StardewFactCard(facts.lines, Modifier.fillMaxWidth().testTag(FruitTreePageMetric.FACTS_TAG))
        // iOS `CropChipsView`: the chips one under the next, leading, `space.xs` apart, each as wide as its words.
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xs)) {
            facts.chips.forEach { chip ->
                StardewButton(
                    title = chip.title,
                    onClick = { onOpen(chip.itemId) },
                    modifier = Modifier.width(IntrinsicSize.Max).testTag(FruitTreePageMetric.CHIP_TAG),
                )
            }
        }
    }
}

/**
 * A fruit tree's facts, iOS `FruitTreeFacts`: what the list row says, as lines, and the chips for the fruit and the
 * sapling. [fruitName] and [saplingName] are the items' names, else the tree's name and "<tree> sapling" (iOS's
 * fallbacks).
 */
data class FruitTreeFacts(val tree: FruitTreeRow, val fruitName: String, val saplingName: String) {
    /** One chip: its words ("Open Apple") and the item it opens. */
    data class Chip(val title: String, val itemId: String)

    /** "Fruits in Fall, Winter", or "Fruits in no season". */
    val seasonsText: String
        get() {
            val seasons = tree.knownSeasons
            return if (seasons.isEmpty()) FruitTreePageMetric.NO_SEASON else FruitTreePageMetric.fruitsIn(CropsText.seasons(seasons))
        }

    /** The seasons, the days to mature, and the sapling's price when a shop sells it. */
    val lines: List<String>
        get() = listOfNotNull(
            seasonsText,
            FruitTreePageMetric.daysToMature(tree.daysToMature),
            tree.saplingPrice?.let(FruitTreePageMetric::saplingPrice),
        )

    /** The fruit, then the sapling (none when the table names no sapling item). */
    val chips: List<Chip>
        get() = listOfNotNull(
            Chip(CropsText.open(fruitName), tree.fruitItemId),
            tree.saplingItemId?.let { Chip(CropsText.open(saplingName), it) },
        )

    companion object {
        /** [tree]'s facts with its fruit's and sapling's names from [graph]. */
        fun of(tree: FruitTreeRow, graph: ItemGraph?): FruitTreeFacts = FruitTreeFacts(
            tree = tree,
            fruitName = graph?.item(tree.fruitItemId)?.name ?: tree.name,
            saplingName = tree.saplingItemId?.let { graph?.item(it)?.name } ?: FruitTreePageMetric.saplingName(tree.name),
        )
    }
}

/** The fruit tree page's words and test tags. */
object FruitTreePageMetric {
    const val SCREEN_TAG: String = "fruit_tree_page"
    const val FACTS_TAG: String = "fruit_tree_page_facts"

    /** Each "Open …" chip's test tag. */
    const val CHIP_TAG: String = "fruit_tree_page_chip"

    val NO_SEASON: String get() = tr("Fruits in no season")

    fun fruitsIn(seasons: String): String = tr("Fruits in %@", seasons)

    fun daysToMature(days: Int): String = tr("%@ days to mature", days)

    fun saplingPrice(price: Int): String = tr("Sapling: %@g", price)

    /** iOS's sapling name when the catalog has none: "Apple Tree sapling". */
    fun saplingName(treeName: String): String = "$treeName sapling"
}
