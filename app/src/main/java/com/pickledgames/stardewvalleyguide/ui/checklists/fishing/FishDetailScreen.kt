package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishDetail
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishPicture
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishStatRow
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsBlock
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsQuality
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsRow
import com.pickledgames.stardewvalleyguide.ui.design.rememberStardewArtAspect
import com.pickledgames.stardewvalleyguide.ui.design.rememberToggleThenGoBack
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewReport
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.askBubblePadding

/**
 * A fish's own detail (ASV-218), iOS `FishDetailViewController` (`Packages/FishingFeature/Sources/FishingFeature/
 * FishDetailViewController.swift:1-352` at `034ccf35`) over ASV-206's [FishingModel.detail]: under the bar (the fish's
 * name alone, no farm line, as iOS sets only `title`), the Detail header (sprite, name, the seasons in words), the
 * weather it bites in (`Sunny`,
 * `Rainy`, one TalkBack stop "Weather: Sunny, Rainy") beside the stats block (the qualities with a price, energy and
 * health), the catch windows on one centred row (a line each, read "Time: 6:00 AM to 11:00 AM"), the "Locations" plank
 * over a row per place and, for a legendary fish, its map and close-up full width at their own aspect (each one image
 * with its words), the four facts as value rows, the "Description" plank, and the toggle "Mark Caught" / "Mark Not
 * Caught". The bar carries the **Report** button (ASV-352), sending "Fish: <name>" through the shell's composer.
 *
 * - The toggle writes the viewing player's `fish` row ([FishingModel.toggle]) and then goes back, as iOS calls
 *   `onToggle` then `popViewController`, through the shared [rememberToggleThenGoBack] (ASV-216): leaving cannot cancel
 *   the write, and it acts once per visit and only while the page is resumed, so a second tap during the exit fade
 *   changes nothing. TalkBack reads it as a button with the state "Caught, checked" / "Caught, not checked", selected
 *   when caught (iOS `exposeToggleState`).
 * - The catch is read live from the store, keyed on the farm id, so the title is right whenever the screen shows (iOS
 *   `retitleToggle` in `viewWillAppear`).
 * - [id] is a `Fish.json` id or its item id; an id `Fish.json` does not have shows the Fishing list on [tab].
 *
 * With no farm yet there is nowhere to store a catch: the detail shows and its toggle does nothing.
 */
@Composable
fun FishDetailScreen(deps: ChecklistsDependencies, tab: ShellTab, id: String, modifier: Modifier = Modifier) {
    val farm by produceState<DetailFarm?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = DetailFarm(it) }
    }
    val tables by produceState<DetailTables?>(null, deps.guideData) {
        value = DetailTables(deps.guideData.fish().rows, deps.guideData.itemGraph())
    }
    val loaded = tables
    if (loaded == null) {
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    if (loaded.rows.none { it.id == id || it.itemId == id }) {
        FishingScreen(deps, tab, modifier)
        return
    }
    // The detail never reads the season choice, which only the list uses.
    val player = rememberChecklistPlayer()
    val model = remember(loaded, deps.farmStore, deps.listDisplayOptions, player) {
        FishingModel(loaded.rows, deps.farmStore, deps.listDisplayOptions, Season.entries.first(), player)
    }
    val farmId = farm?.farm?.id
    val caught by produceState<Set<String>?>(null, model, farmId) {
        value = null
        if (farmId == null) value = emptySet() else model.caught(farmId).collect { value = it }
    }
    val detail = caught?.let { model.detail(id, it) }
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val scope = rememberCoroutineScope()
    // Once per visit, only while resumed: during the exit fade the popped page still takes taps (ASV-216 review).
    val toggleThenGoBack = rememberToggleThenGoBack(scope) { dispatcher?.onBackPressed() }

    val name = detail?.fish?.name ?: loaded.rows.first { it.id == id || it.itemId == id }.name
    // iOS `ReportableScreen`: "Fish: Albacore", read when tapped (ASV-352).
    val report = stardewReport(deps.feedback) { FishDetailMetric.reportContext(name) }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            // The bar is the fish's name alone, no farm line (iOS sets only `title`, ASV-334), with its Report.
            StardewBarTitle(name, Modifier.padding(vertical = StardewSpace.s), onReport = report)
            if (detail != null && farm != null) {
                FishDetailBody(
                    detail = detail,
                    sprite = FishingListMetric.sprite(detail.fish, loaded.graph),
                    onToggle = {
                        if (farmId != null) {
                            val fishId = detail.fish.id
                            toggleThenGoBack { model.toggle(farmId, fishId) }
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** One emission of the current farm: [farm] null when there is none. */
private class DetailFarm(val farm: StoredFarm?)

/** `Fish.json`'s rows with the item graph the header's sprite is looked up in. */
private class DetailTables(val rows: List<FishRow>, val graph: ItemGraph)

/** The page under the bar, one scrolling column, as iOS's table with its header and footer. */
@Composable
private fun FishDetailBody(detail: FishDetail, sprite: String?, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val isCaught = detail.fish.isCompleted
    LazyColumn(modifier.testTag(FishDetailMetric.SCREEN_TAG), contentPadding = askBubblePadding()) {
        item(key = "header") {
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
                modifier = Modifier.padding(start = StardewSpace.s, end = StardewSpace.s, bottom = StardewSpace.s),
            ) {
                // The bar can clip a long name; the header's wraps (iOS SVG-151).
                StardewDetailHeader(name = detail.fish.name, art = StardewDetailArt.Sprite(sprite), line = detail.line)
                WeatherAndStats(detail)
            }
        }
        item(key = "time") {
            // One stop that reads the windows in words, not the drawn "6:00 AM - 11:00 AM" lines.
            Box(
                Modifier
                    .stardewRowInset()
                    .testTag(FishDetailMetric.TIME_TAG)
                    .clearAndSetSemantics { contentDescription = detail.timeAccessibilityLabel },
            ) {
                StardewCenteredRow(detail.timeLines.joinToString("\n"))
            }
        }
        item(key = "locations") { StardewPlank(StardewPlankForm.Plain(FishingModel.LOCATIONS_TITLE)) }
        // Keyed by index and place, so a place the table repeats never collides (ASV-334).
        itemsIndexed(detail.locations, key = { index, place -> "location.$index.$place" }) { _, place ->
            StardewCenteredRow(place, Modifier.stardewRowInset().testTag(FishDetailMetric.LOCATION_TAG))
        }
        items(detail.pictures, key = { "picture.${it.asset}" }) { picture -> LocationPicture(picture) }
        items(detail.facts, key = { "fact.${it.first}" }) { (title, value) ->
            StardewRow(
                title = title,
                accessory = StardewRowAccessory.Value(value),
                modifier = Modifier.stardewRowInset().testTag(FishDetailMetric.FACT_TAG),
            )
        }
        detail.description?.let { description ->
            item(key = "descriptionPlank") { StardewPlank(StardewPlankForm.Plain(FishingModel.DESCRIPTION_TITLE)) }
            item(key = "description") { StardewCenteredRow(description, Modifier.stardewRowInset()) }
        }
        item(key = "toggle") {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(StardewSpace.l)) {
                StardewButton(
                    title = if (isCaught) FishingStrings.MARK_NOT_CAUGHT else FishingStrings.MARK_CAUGHT,
                    onClick = onToggle,
                    // As wide as its words, centred, as iOS's footer button (leading ≥ l, centred).
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .testTag(FishDetailMetric.TOGGLE_TAG)
                        .semantics {
                            stateDescription = FishingStrings.caughtState(isCaught)
                            selected = isCaught
                        },
                )
            }
        }
    }
}

/**
 * The weathers stacked at their 48 dp art frame beside the stats block (iOS `buildTop`'s `middle`); the block is left
 * out when the record has no complete quality.
 */
@Composable
private fun WeatherAndStats(detail: FishDetail) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.m),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .testTag(FishDetailMetric.WEATHER_TAG)
                .clearAndSetSemantics { contentDescription = FishingStrings.weather(detail.weathers.map { it.first }) },
        ) {
            detail.weathers.forEach { (_, art) -> StardewArtImage(art, Modifier.size(FishDetailMetric.weatherIcon)) }
        }
        if (detail.statRows.isNotEmpty()) {
            StardewStatsBlock(detail.statRows.map(::statsRow), Modifier.weight(1f))
        }
    }
}

/** A legendary fish's picture, the list's width at the art's own aspect, one image named by its words (iOS `:308-352`). */
@Composable
private fun LocationPicture(picture: FishPicture) {
    // iOS adds a picture only when its art exists.
    val aspect = rememberStardewArtAspect(picture.asset) ?: return
    StardewArtImage(
        picture.asset,
        Modifier
            .padding(top = StardewRowMetric.gap)
            .fillMaxWidth()
            .aspectRatio(aspect)
            .testTag(FishDetailMetric.PICTURE_TAG)
            .semantics {
                contentDescription = picture.accessibilityLabel
                role = Role.Image
            },
    )
}

private fun statsRow(row: FishStatRow): StardewStatsRow = StardewStatsRow(
    quality = when (row.quality) {
        FishStatRow.Quality.NORMAL -> StardewStatsQuality.Normal
        FishStatRow.Quality.SILVER -> StardewStatsQuality.Silver
        FishStatRow.Quality.GOLD -> StardewStatsQuality.Gold
        FishStatRow.Quality.IRIDIUM -> StardewStatsQuality.Iridium
    },
    star = row.qualityIcon,
    gold = row.price,
    health = row.health,
    energy = row.energy,
)

/** The detail's fixed values and test tags. */
object FishDetailMetric {
    /**
     * A weather icon's art frame. iOS keeps the literal 48 (SVG-487 allowlist: an art frame, not spacing, with no public
     * named size).
     */
    val weatherIcon = 48.dp

    const val SCREEN_TAG: String = "fish_detail"
    const val WEATHER_TAG: String = "fish_detail_weather"
    const val TIME_TAG: String = "fish_detail_time"
    const val LOCATION_TAG: String = "fish_detail_location"
    const val PICTURE_TAG: String = "fish_detail_picture"
    const val FACT_TAG: String = "fish_detail_fact"
    const val TOGGLE_TAG: String = "fish_detail_toggle"

    /** The bar Report's context, "Fish: Albacore" (iOS `FishDetailViewController.reportContext`). */
    fun reportContext(name: String): String = "Fish: $name"
}
