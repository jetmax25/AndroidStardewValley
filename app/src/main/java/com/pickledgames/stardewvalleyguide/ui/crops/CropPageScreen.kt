package com.pickledgames.stardewvalleyguide.ui.crops

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.growthTime
import com.pickledgames.stardewvalleyguide.crops.knownSeasons
import com.pickledgames.stardewvalleyguide.crops.regrowth
import com.pickledgames.stardewvalleyguide.crops.seedAssetName
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.QualityStats
import com.pickledgames.stardewvalleyguide.guidedata.StatRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewNamedSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowStat
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsBlock
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsQuality
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.scaledSize
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewReport
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * A crop's own page (ASV-421), iOS `CropDetailViewController` (`Packages/CropsFeature/Sources/CropsFeature/
 * CropDetailViewController.swift` at `034ccf35`): under the bar (the crop's name alone, no farm line, as iOS sets only
 * `title`), the Detail header (the crop's sprite, its name, its seasons in words with the season's icon for a crop of
 * one season), the stats block (the qualities with a price, energy and health: iOS's `GDStats` drops the iridium row
 * the table gives no energy or health), the figure lines ("3.75 Gold/Day", "Seeds: 20g", a missing figure left out),
 * the "Harvest calculator" row, then the growth strip ([GrowthStrip]: "Planting", "Day: N"…, "Harvest: N Days" and, for
 * a crop that regrows, "Regrowth: N Days").
 *
 * - [itemId] is the crop's item (`Crops.json`'s `itemId`, iOS `crops().first { $0.itemID == id }`); the item page's
 *   "Crops details" and the list's crop rows reach it through the item page.
 * - "Harvest calculator" pushes `crop/{itemId}/calculator` on [tab] (ASV-423 fills it).
 * - The bar carries the **Report** button, "Crop: <name>" (iOS `ReportableScreen`, LANES rule 7), on the first frame
 *   that draws the crop, with the name.
 * - While the table loads the backdrop is drawn alone (as `CookingDetailScreen`), so the bar never shows another title
 *   first (BACKLOG 11.1.4): the first frame with a bar has the crop's name and its Report. For an id the table does not
 *   hold, the bar reads "Crops" over the backdrop alone (as ASV-307's unknown skill), with no Report.
 */
@Composable
fun CropPageScreen(deps: FarmDependencies, tab: ShellTab, itemId: String, modifier: Modifier = Modifier) {
    val tables by produceState<CropPageTables?>(null, deps.guideData) {
        value = CropPageTables(deps.guideData.crops().rows, deps.guideData.itemGraph())
    }
    val loaded = tables
    if (loaded == null) {
        // The table resolves off the main thread in a frame or two: the page's background meanwhile.
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val crop = remember(loaded, itemId) { loaded.crops.firstOrNull { it.itemId == itemId } }
    val report = if (crop != null) stardewReport(deps.feedback) { CropPageMetric.reportContext(crop.name) } else null
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                crop?.name ?: CropsText.SCREEN_TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                onReport = report,
            )
            if (crop != null) {
                CropPage(
                    crop = crop,
                    sprite = ItemSprite.of(loaded.graph, crop.itemId, crop.name),
                    onCalculator = { deps.push(CropsRoutes.calculator(tab, crop.itemId)) },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** `Crops.json`'s rows with the item graph the header's sprite is looked up in. */
private class CropPageTables(val crops: List<CropRow>, val graph: ItemGraph)

/**
 * The page under the bar, one scrolling column (iOS's stack, `StardewSpace.m` apart): the header, the stats block (left
 * out with no complete quality), the figure lines (left out with none), the "Harvest calculator" row and the growth
 * strip. [sprite] is the crop's art in the header's frame.
 */
@Composable
internal fun CropPage(crop: CropRow, sprite: String?, onCalculator: () -> Unit, modifier: Modifier = Modifier) {
    val stats = remember(crop) { CropPageFacts.statRows(crop.stats) }
    val configuration = LocalConfiguration.current
    val figures = remember(crop, configuration) { CropPageFacts.figureLines(crop) }
    val growth = remember(crop, configuration) { CropPageFacts.growth(crop) }
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(CropPageMetric.SCREEN_TAG)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.s, bottom = StardewSpace.l),
    ) {
        // The bar can clip a long name; the header's wraps (iOS SVG-151).
        StardewDetailHeader(
            name = crop.name,
            art = StardewDetailArt.Sprite(sprite),
            line = CropPageFacts.seasonLine(crop),
            lineIcon = CropPageFacts.seasonIcon(crop),
            nameAbove = true,
        )
        if (stats.isNotEmpty()) StardewStatsBlock(stats, Modifier.testTag(CropPageMetric.STATS_TAG))
        if (figures.isNotEmpty()) FigureLines(figures, Modifier.testTag(CropPageMetric.FIGURES_TAG))
        // iOS SVG-226: after the figure lines, above the growth strip.
        StardewRow(
            title = CropPageMetric.HARVEST_CALCULATOR_TITLE,
            onOpen = onCalculator,
            modifier = Modifier.testTag(CropPageMetric.CALCULATOR_TAG),
        )
        GrowthStrip(growth.stages, growth.harvest, growth.regrowth)
    }
}

/**
 * iOS `StardewFigureLines`: each figure beside its icon (32 dp, growing with `body` to twice that), in `rowTitle`,
 * centred, one a line 4 dp apart, on the `surfaceCard` plate (`radius.card`, 12 dp across and 8 dp down inside). Each
 * line is one TalkBack stop read as its spoken label; the icons are hidden. Feature-local: only the crop page draws it.
 */
@Composable
private fun FigureLines(lines: List<StardewRowStat>, modifier: Modifier = Modifier) {
    val side = scaledSize(CropPageMetric.lineIcon, StardewTextStyle.Body, maximum = CropPageMetric.lineIcon * 2)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        modifier = modifier
            .fillMaxWidth()
            .background(StardewTheme.colors.surfaceCard, RoundedCornerShape(StardewRadius.card))
            .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
    ) {
        lines.forEach { line ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
                modifier = Modifier
                    .testTag(CropPageMetric.FIGURE_TAG)
                    .clearAndSetSemantics { contentDescription = line.spokenLabel ?: line.text },
            ) {
                if (line.icon != null) StardewArtImage(line.icon, Modifier.size(side))
                Text(
                    line.text,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = StardewTheme.colors.textPrimary),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The growth strip's phases: planting and each phase by the day it starts, then the harvest and the regrowth. */
data class CropGrowth(val stages: List<GrowthStage>, val harvest: GrowthStage, val regrowth: GrowthStage?)

/** What the crop page shows of a crop, as iOS `CropDetailViewController`'s `statRows`, `figureLines` and stages. */
object CropPageFacts {
    /**
     * The qualities the data has, normal first: iOS `GDStats` keeps a quality only when its price, energy and health
     * all exist, so the iridium row `Crops.json` gives with no energy or health is left out (as `FishingModel.statRows`).
     */
    fun statRows(stats: QualityStats): List<StardewStatsRow> = listOf(
        StardewStatsQuality.Normal to stats.base,
        StardewStatsQuality.Silver to stats.silver,
        StardewStatsQuality.Gold to stats.gold,
        StardewStatsQuality.Iridium to stats.iridium,
    ).mapNotNull { (quality, row: StatRow?) ->
        val price = row?.price ?: return@mapNotNull null
        val energy = row.energy ?: return@mapNotNull null
        val health = row.health ?: return@mapNotNull null
        StardewStatsRow(quality = quality, gold = price, health = health, energy = energy)
    }

    /** The header's line: the seasons in words ("Spring", "Summer, Fall"), or none for a crop of no known season. */
    fun seasonLine(crop: CropRow): String? = crop.knownSeasons.takeIf { it.isNotEmpty() }?.let(CropsText::seasons)

    /** The header's line icon: the season's art ("Spring") for a crop of one season, else none (iOS `seasonIcon`). */
    fun seasonIcon(crop: CropRow): String? = crop.knownSeasons.singleOrNull()?.displayName

    /** "3.75 Gold/Day" beside gold, then "Seeds: 20g" beside the seed's art; a figure the crop has none of is left out. */
    fun figureLines(crop: CropRow): List<StardewRowStat> = listOfNotNull(
        crop.goldPerDay?.let { value ->
            val perDay = CropsText.goldPerDay(value)
            StardewRowStat(CropsListMetric.GOLD_ART, CropPageMetric.goldPerDay(perDay), CropPageMetric.goldPerDayLabel(perDay))
        },
        crop.seedPrice?.let { price ->
            StardewRowStat(crop.seedAssetName, CropPageMetric.seeds(price), CropPageMetric.seedsLabel(price))
        },
    )

    /**
     * Legacy's `phaseStageDays` (iOS `Crop.phaseStageDays`): each phase after planting by its art number (2 up) and the
     * day it starts, stopping at harvest and at a zero-length phase.
     */
    fun phaseStageDays(crop: CropRow): List<Pair<Int, Int>> {
        val growthDays = crop.growthTime
        val stages = ArrayList<Pair<Int, Int>>()
        var count = 0
        for ((index, phaseTime) in crop.stages.withIndex()) {
            count += phaseTime
            if (count >= growthDays || phaseTime == 0) break
            stages += (index + 2) to count
        }
        return stages
    }

    /** The strip: "Planting" (`<Name>_Phase_1`), "Day: N" (`<Name>_Phase_<n>`), "Harvest: N Days", "Regrowth: N Days". */
    fun growth(crop: CropRow): CropGrowth = CropGrowth(
        stages = listOf(GrowthStage(CropPageMetric.PLANTING, phaseAsset(crop, 1))) +
            phaseStageDays(crop).map { (stage, day) -> GrowthStage(CropPageMetric.day(day), phaseAsset(crop, stage)) },
        harvest = GrowthStage(CropPageMetric.harvest(crop.growthTime), "${crop.name}_Harvest"),
        regrowth = crop.regrowth?.let { GrowthStage(CropPageMetric.regrowth(it), "${crop.name}_Regrowth") },
    )

    private fun phaseAsset(crop: CropRow, stage: Int): String = "${crop.name}_Phase_$stage"
}

/** The crop page's words, sizes and test tags. */
object CropPageMetric {
    const val SCREEN_TAG: String = "crop_page"
    const val STATS_TAG: String = "crop_page_stats"
    const val FIGURES_TAG: String = "crop_page_figures"

    /** Every figure line's test tag; its content description is the line's spoken label. */
    const val FIGURE_TAG: String = "crop_page_figure"
    const val CALCULATOR_TAG: String = "crop_page_calculator"

    /** The calculator row's title (iOS `CalculatorEntryRow.title`). */
    val HARVEST_CALCULATOR_TITLE: String get() = tr("Harvest calculator")

    val PLANTING: String get() = tr("Planting")

    /** A figure line's icon (iOS `StatsMetric.lineIcon`). */
    val lineIcon: Dp = StardewNamedSize.Stats.lineIcon

    /** iOS `ReportableScreen.reportContext`: "Crop: Parsnip". */
    fun reportContext(name: String): String = "Crop: $name"

    fun day(day: Int): String = tr("Day: %@", day)

    fun harvest(days: Int): String = tr("Harvest: %@ Days", days)

    fun regrowth(days: Int): String = tr("Regrowth: %@ Days", days)

    fun goldPerDay(perDay: String): String = tr("%@ Gold/Day", perDay)

    fun goldPerDayLabel(perDay: String): String = tr("%@ gold a day", perDay)

    fun seeds(price: Int): String = tr("Seeds: %@g", price)

    fun seedsLabel(price: Int): String = tr("Seeds: %@ gold", price)
}
