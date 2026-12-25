package com.pickledgames.stardewvalleyguide.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.ui.design.HubRow
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailBadge
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeaderFooter
import com.pickledgames.stardewvalleyguide.ui.design.StardewHubRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewHubRowAction
import com.pickledgames.stardewvalleyguide.ui.design.StardewHubScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPillChoice
import com.pickledgames.stardewvalleyguide.ui.design.StardewPillSection
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewProGate
import com.pickledgames.stardewvalleyguide.ui.design.StardewPromoButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSearchField
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTab
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStrip
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
// ASV-127
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewMessage
import com.pickledgames.stardewvalleyguide.ui.design.StardewSlider
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
// ASV-128
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackground
// ASV-166
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartMeter
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartsStepper
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowStat
import com.pickledgames.stardewvalleyguide.ui.design.StardewTile
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileGrid
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileItem
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileMenuAction
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileSection
// ASV-177
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetContent
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSortAndFilterButton
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
// ASV-209
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
// ASV-210
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsBlock
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsQuality
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsRow
// ASV-242
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
// ASV-243
import com.pickledgames.stardewvalleyguide.ui.design.StardewFactCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
// ASV-265
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowControl
// ASV-407
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import androidx.compose.ui.graphics.RectangleShape
import com.pickledgames.stardewvalleyguide.ui.design.StardewInitialsAvatar
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadge
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitcherPlayer

/**
 * One catalog section per ASV-009 component, each with sample content. The screenshot tests
 * (`ComponentScreenshotTest`) capture these same sections, light and dark.
 */
internal val componentSections: List<Pair<String, @Composable () -> Unit>> = listOf(
    "Wood tab strip" to { WoodTabStripSection() },
    "Hub row" to { HubRowSection() },
    "Hub screen" to { HubScreenSection() },
    "List screen" to { ListScreenSection() },
    "Row with sprite lead" to { SpriteRowSection() },
    "Detail header" to { DetailHeaderSection() },
    "Detail header badge" to { DetailHeaderBadgeSection() },
    "Section header" to { SectionHeaderSection() },
    "Check-off row" to { CheckOffRowSection() },
    "Empty state" to { EmptyStateSection() },
    "Pro gate" to { ProGateSection() },
    // ASV-127
    "Button" to { ButtonSection() },
    "Button, disabled" to { DisabledButtonSection() },
    "Centred row" to { CenteredRowSection() },
    "Switch" to { SwitchSection() },
    "Slider" to { SliderSection() },
    "Screen message" to { MessageSection() },
    // ASV-128
    "Backdrop" to { BackdropSection() },
    // ASV-166
    "Tile grid" to { TileGridSection() },
    // ASV-349
    "Tile, villager composite" to { VillagerCompositeTileSection() },
    "Heart meter" to { HeartMeterSection() },
    "Heart meter, partner" to { HeartMeterSection(cap = StardewHeartMeter.PARTNER_CAP) },
    "Hearts stepper" to { HeartsStepperSection() },
    "Row, hearts" to { HeartsRowSection() },
    "Row, tags" to { TagsRowSection() },
    // ASV-177
    "Filter sheet" to { FilterSheetSection() },
    "Filter sheet, session only" to { FilterSheetSection(sessionOnly = true) },
    // ASV-209
    "Menu button" to { MenuButtonSection() },
    // ASV-210
    "Stats block, fish" to { StatsFishSection() },
    "Stats block, dish" to { StatsDishSection() },
    "Stats block, large text" to { StatsFishSection(largeText = true) },
    // ASV-242
    "Tracker list" to { TrackerListSection() },
    // ASV-243
    "Fact card" to { FactCardSection() },
    "Stepper card" to { StepperCardSection() },
    // ASV-265
    "Row, control" to { RowControlSection() },
    "Row, control, large text" to { RowControlSection(largeText = true) },
    // ASV-351
    "Report button" to { ReportButtonSection() },
    // ASV-449
    "Button, icon" to { IconButtonSection() },
    // ASV-407
    "Player switcher" to { PlayerSwitcherSection() },
    "Shared badge" to { SharedBadgeSection() },
    "Initials avatar" to { InitialsAvatarSection() },
)

/** The iOS tab keys, in the shell's order. */
private val tabs = listOf("Today", "Villagers", "Checklists", "Farm", "Explore").map { StardewTab(it) }

@Composable
internal fun WoodTabStripSection() {
    var selected by remember { mutableIntStateOf(0) }
    CatalogSection("Wood tab strip") {
        // No system bar under a catalog section: the inset is the host screen's.
        StardewWoodTabStrip(tabs, selected, onSelect = { selected = it }, windowInsets = WindowInsets(0))
        StardewWoodTabStrip(tabs, 2, onSelect = {}, windowInsets = WindowInsets(0))
    }
}

@Composable
internal fun HubRowSection() {
    CatalogSection("Hub row") {
        Column {
            StardewHubRow("Museum", "Ancient_Doll", StardewHubRowAction.Push, onClick = {})
            StardewHubRow("Farm Settings", "single_farm_icon", StardewHubRowAction.Push, onClick = {}, subtitle = "Sunny Farm")
            StardewHubRow("Wiki", "Map", StardewHubRowAction.LeavesApp, onClick = {})
            StardewHubRow("Pro", "Gold", StardewHubRowAction.InPlace, onClick = {})
        }
    }
}

/** A two-group hub (planks shown), as Checklists is. */
internal val sampleHubRows: List<HubRow> = listOf(
    HubRow("Community Center", "Check_Icon", "Town", StardewHubRowAction.Push, onClick = {}),
    HubRow("Museum", "Ancient_Doll", "Town", StardewHubRowAction.Push, onClick = {}),
    HubRow("Fishing", "Fish_Icon", "Skills", StardewHubRowAction.Push, onClick = {}),
    HubRow("Cooking", "Pumpkin", "Skills", StardewHubRowAction.Push, onClick = {}),
)

@Composable
internal fun HubScreenSection() {
    var search by remember { mutableStateOf("") }
    CatalogSection("Hub screen") {
        Box(Modifier.fillMaxWidth().height(560.dp)) {
            StardewHubScreen(
                title = "Checklists",
                rows = sampleHubRows,
                search = {
                    StardewSearchField(search, { search = it }, StardewComponentStrings.HUB_SEARCH_PLACEHOLDER)
                },
            )
        }
    }
}

private val sampleFish = listOf("Bream" to "Bream", "Salmonberry" to "Salmonberry", "Parsnip" to "Parsnip")

@Composable
internal fun ListScreenSection() {
    var search by remember { mutableStateOf("") }
    var season by remember { mutableStateOf("Spring") }
    var missing by remember { mutableStateOf(true) }
    val pills = listOf(
        StardewPillSection("Season", listOf("Spring", "Summer", "Fall", "Winter").map { StardewPillChoice(it, it == season) }),
        StardewPillSection("Show", listOf(StardewPillChoice("Missing", missing), StardewPillChoice("All", !missing))),
    )
    val query = StardewListSearch(search)
    CatalogSection("List screen") {
        Box(Modifier.fillMaxWidth().height(460.dp)) {
            StardewListScreen(
                placeholder = "Search fish",
                search = search,
                onSearchChange = { search = it },
                changedCount = 2,
                onOpenSheet = {},
                pills = pills,
                onSelectPill = { section, choice ->
                    if (section.title == "Season") season = choice.title else missing = choice.title == "Missing"
                },
            ) {
                sampleFish.filter { query.matches(it.first) }.forEach { (name, sprite) ->
                    item(key = name) {
                        StardewRow(name, sprite = sprite, isChecked = false, onToggle = {}, onOpen = {}, modifier = Modifier.stardewRowInset())
                    }
                }
            }
        }
    }
}

@Composable
internal fun SpriteRowSection() {
    CatalogSection("Row with sprite lead") {
        Column {
            StardewRow("Abigail", sprite = "Abigail", subtitle = "Birthday Fall 13", onOpen = {})
            StardewRow("Parsnip", sprite = "Parsnip", detail = "35g", onOpen = {})
            StardewRow("Sprite missing", sprite = "no_such_sprite", accessory = StardewRowAccessory.Value("4"))
            StardewRow("Stardew Valley Wiki", sprite = "Map", accessory = StardewRowAccessory.LeavesApp, onOpen = {})
        }
    }
}

@Composable
internal fun DetailHeaderSection() {
    CatalogSection("Detail header") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewDetailHeader("Abigail", StardewDetailArt.Portrait("Abigail"), line = "Birthday Fall 13")
            StardewDetailHeader("Bream", StardewDetailArt.Sprite("Bream"), line = "45g", lineIcon = "Gold")
        }
    }
}

/**
 * ASV-345: a marriage candidate's header, the heart after the name (iOS `StardewDetailHeader.Badge`). No line
 * icon: the scaled season sprite rounds one pixel row differently on Linux CI, and the shot is of the badge.
 */
@Composable
internal fun DetailHeaderBadgeSection() {
    CatalogSection("Detail header badge") {
        StardewDetailHeader(
            "Abigail",
            StardewDetailArt.Portrait("Abigail"),
            line = "Fall 13",
            badge = StardewDetailBadge(StardewHeartMeter.HEART_ICON, "Can be married"),
        )
    }
}

@Composable
internal fun SectionHeaderSection() {
    CatalogSection("Section header") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewPlank(StardewPlankForm.Plain("Town"))
            StardewPlank(StardewPlankForm.Progress("Minerals", "Amethyst", 12, 53), role = StardewPlankTextRole.RowTitle)
            StardewPlank(StardewPlankForm.Progress("Crafts Room", null, 6, 6), role = StardewPlankTextRole.RowTitle)
            StardewPlank(StardewPlankForm.Reaction("Loves", "Friendship_Icon", 3), role = StardewPlankTextRole.RowTitle)
            StardewPlank(StardewPlankForm.Columns("Option", "Friendship"), role = StardewPlankTextRole.RowTitle)
            StardewHeaderFooter("Footers sit on night indigo, never on bare art.")
        }
    }
}

@Composable
internal fun CheckOffRowSection() {
    var done by remember { mutableStateOf(setOf("Parsnip")) }
    CatalogSection("Check-off row") {
        Column {
            listOf("Parsnip", "Bream", "Pumpkin").forEach { name ->
                StardewRow(
                    title = name,
                    sprite = name,
                    isChecked = name in done,
                    onToggle = { done = if (name in done) done - name else done + name },
                    onOpen = {},
                )
            }
        }
    }
}

@Composable
internal fun EmptyStateSection() {
    CatalogSection("Empty state") {
        Column {
            StardewListEmptyState(ListEmptyState.AllDone, onClick = {})
            StardewListEmptyState(ListEmptyState.NoMatches, onClick = {})
            StardewRow(StardewListSearch("Joja").noResultsMessage, accessory = StardewRowAccessory.None)
        }
    }
}

@Composable
internal fun ProGateSection() {
    CatalogSection("Pro gate") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.m)) {
            StardewProGate(isPro = false, featureName = "Goal Planner", onShowPaywall = {}) {}
            StardewProGate(isPro = true, featureName = "Goal Planner", onShowPaywall = {}) {
                Text("Pro content shows here.", style = StardewTheme.textStyle(StardewTextRole.Body))
            }
            StardewPromoButton("Purchase", onClick = {}, sparkle = true)
        }
    }
}

// ASV-127: the plain button, centred row, switch, slider and screen message.

@Composable
internal fun ButtonSection() {
    var taps by remember { mutableIntStateOf(0) }
    CatalogSection("Button") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewButton(if (taps == 0) "Add New Farm" else "Tapped $taps", onClick = { taps++ })
            StardewButton("Report incorrect info about this item", onClick = {})
        }
    }
}

@Composable
internal fun DisabledButtonSection() {
    CatalogSection("Button, disabled") {
        StardewButton("Purchase", onClick = {}, enabled = false)
    }
}

/**
 * ASV-449: the button's icon form (ASV-350, iOS `UIButton.stardew` with an image on top, as the villager page's Schedule
 * button), enabled and disabled. The icon is the 48 x 48 `Parsnip` at 48 dp, 96 px at xhdpi: a whole multiple of the
 * art, so the golden compares exactly on macOS and Linux CI (the page's 200 x 200 `calendar1` would scale by 0.48).
 */
@Composable
internal fun IconButtonSection() {
    CatalogSection("Button, icon") {
        Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            listOf(true, false).forEach { enabled ->
                StardewButton("Schedule", onClick = {}, enabled = enabled) {
                    StardewArtImage("Parsnip", Modifier.size(48.dp))
                }
            }
        }
    }
}

@Composable
internal fun CenteredRowSection() {
    CatalogSection("Centred row") {
        Column {
            StardewCenteredRow("Community Center", isHeading = true)
            StardewCenteredRow("No villager loves this gift, but every one of them likes it a little")
        }
    }
}

@Composable
internal fun SwitchSection() {
    var allSeasons by remember { mutableStateOf(false) }
    CatalogSection("Switch") {
        Column {
            StardewSwitch("Show all seasons", allSeasons, onCheckedChange = { allSeasons = it })
            StardewSwitch("Show all seasons", true, onCheckedChange = {})
        }
    }
}

/** A sample slider step's time: 6:00 AM, then one an hour. */
private fun sampleTime(step: Int): String {
    val hour = (6 + step) % 24
    val twelve = if (hour % 12 == 0) 12 else hour % 12
    return "$twelve:00 ${if (hour < 12) "AM" else "PM"}"
}

@Composable
internal fun SliderSection() {
    var step by remember { mutableIntStateOf(3) }
    CatalogSection("Slider") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            Text(sampleTime(step), style = StardewTheme.textStyle(StardewTextRole.Body))
            StardewSlider(step, onValueChange = { step = it }, range = 0..20, label = "Time", valueText = sampleTime(step))
        }
    }
}

@Composable
internal fun MessageSection() {
    CatalogSection("Screen message") {
        Column {
            StardewMessage("Search everything", detail = "Items, villagers, bundles and more.")
            StardewMessage("No results")
        }
    }
}

// ASV-128: the Stardew backdrop.

@Composable
internal fun BackdropSection() {
    CatalogSection("Backdrop") {
        StardewBackground(Modifier.fillMaxWidth().height(360.dp)) {
            StardewMessage("Search everything", detail = "Text on the backdrop, as a screen draws it.")
        }
    }
}

// ASV-166: the tile grid with its long-press menu, the heart meter, the hearts stepper, and the
// row's hearts and tags variants.

/**
 * Sample tiles: a villager with gifts and one without, name tiles, an ingredient; Parsnip has a
 * menu (Gifts' "Gave as gift today").
 *
 * The goldens compare exactly on macOS and Linux CI, so every sprite here has **no
 * nearest-neighbour ties** at the size it is drawn. A sprite drawn `d` px from `s` px samples
 * source x = (i + ½) × s / d; that lands exactly on a pixel edge, where Skia on Linux and on macOS
 * round differently, only when d / s in lowest terms has an even denominator. So both axes of
 * each drawn size over the native size must reduce to an odd denominator.
 * - Row sprite, 96 px: `Abigail` (58 × 65 → 86 × 96) and `Clint`. `Sebastian`, `Kent` (96 / 64 = 3/2) failed (PR #78).
 * - Giftless villager tile, 144 px: `George`. `Leah` (144 / 64 = 9/4) failed (PR #78).
 * - Items 48 × 48 at 48 or 80 px, and the 30 × 30 icons at 48 px, have no ties.
 */
internal fun sampleTileSections(): List<StardewTileSection> = listOf(
    StardewTileSection(
        header = StardewPlankForm.Reaction("Loves", "Friendship_Icon", 3),
        items = listOf(
            StardewTileItem(StardewTileForm.Villager("Abigail", "Abigail", listOf("Amethyst", "Pumpkin")), onClick = {}),
            StardewTileItem(StardewTileForm.Villager("George", "George"), onClick = {}),
        ),
    ),
    StardewTileSection(
        header = StardewPlankForm.Plain("Gifts"),
        items = listOf(
            StardewTileItem(
                StardewTileForm.Name("Parsnip", "Parsnip"),
                onClick = {},
                menuActions = listOf(
                    StardewTileMenuAction("Gave as gift today", onClick = {}),
                    StardewTileMenuAction("Gift limit reached", enabled = false, onClick = {}),
                ),
            ),
            StardewTileItem(StardewTileForm.Name("Bream", "Bream"), onClick = {}),
            StardewTileItem(StardewTileForm.Name("Pumpkin", "Pumpkin"), onClick = {}),
            StardewTileItem(StardewTileForm.Ingredient("Amethyst", "Amethyst", 2)),
        ),
    ),
)

@Composable
internal fun TileGridSection() {
    CatalogSection("Tile grid") {
        StardewTileGrid(sampleTileSections(), Modifier.fillMaxWidth().height(440.dp))
    }
}

/**
 * ASV-349: the villager composite tile (iOS UIKit `.villager` with no gifts, SVG-170), as the Villagers grid
 * draws it: the name over legacy's `Villager_<Name>` quick-info art, unframed. Each `Villager_<Name>` is
 * 300 x 152; a 126 dp tile at xhdpi draws it 252 x 128 px (21/25 and 16/19, both odd denominators: no
 * nearest-neighbour ties, so the golden compares exactly on macOS and Linux CI, see [sampleTileSections]).
 */
@Composable
internal fun VillagerCompositeTileSection() {
    CatalogSection("Tile, villager composite") {
        // A tile fills the height its row gives it, as `StardewTileRow` gives it (the row's intrinsic height).
        Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.s), modifier = Modifier.height(IntrinsicSize.Min)) {
            listOf("Abigail", "George").forEach { name ->
                StardewTile(
                    StardewTileItem(StardewTileForm.VillagerComposite(name, "Villager_$name", 300f / 152f), onClick = {}),
                    Modifier.width(126.dp).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
internal fun HeartMeterSection(cap: Int = StardewHeartMeter.CAP) {
    // The titles are the catalog's keys (`componentSections`), which DesignSystemCatalogActivityTest finds.
    CatalogSection(if (cap == StardewHeartMeter.CAP) "Heart meter" else "Heart meter, partner") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewHeartMeter(hearts = if (cap == StardewHeartMeter.CAP) 6 else 12, cap = cap)
            StardewHeartMeter(hearts = cap, cap = cap)
            StardewHeartMeter(hearts = null, cap = cap)
        }
    }
}

@Composable
internal fun HeartsStepperSection() {
    var abigail by remember { mutableStateOf<Int?>(4) }
    var leah by remember { mutableStateOf<Int?>(null) }
    CatalogSection("Hearts stepper") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewHeartsStepper(abigail, StardewHeartMeter.CAP, StardewHeartsStepper.name("Abigail"), onChange = { abigail = it })
            StardewHeartsStepper(leah, StardewHeartMeter.CAP, StardewHeartsStepper.name("Leah"), onChange = { leah = it })
        }
    }
}

@Composable
internal fun HeartsRowSection() {
    // Faces with no nearest-neighbour ties at the 96 px row sprite (see `sampleTileSections`).
    CatalogSection("Row, hearts") {
        Column {
            StardewRow("Abigail", sprite = "Abigail", isChecked = true, onToggle = {}, onOpen = {}, hearts = 4)
            StardewRow("Clint", sprite = "Clint", isChecked = false, onToggle = {}, onOpen = {}, hearts = 14)
        }
    }
}

@Composable
internal fun TagsRowSection() {
    CatalogSection("Row, tags") {
        Column {
            StardewRow(
                "Abigail",
                sprite = "Abigail",
                isChecked = false,
                onToggle = {},
                onOpen = {},
                tags = listOf(
                    StardewHeartMeter.stat(6, StardewHeartMeter.CAP),
                    StardewRowStat("Gift_Icon", "1/2", "1 of 2 gifts this week"),
                    StardewRowStat(null, "Gifted today"),
                    StardewRowStat("CakeIcon", "×8", "Birthday, gifts count ×8"),
                    StardewRowStat(null, "Loses points tonight"),
                ),
            )
            StardewRow("Kent", sprite = "Kent", onOpen = {}, tags = listOf(StardewRowStat(null, "Away until Year 2")))
        }
    }
}

// ASV-177: the Sort & filter sheet. Its pills draw no sprite, so the tie-free rule above has nothing to check.

/** The catalog's own preferences file, so a catalog choice never lands in a real list's entry. */
private const val CATALOG_OPTIONS_FILE = "catalog_list_display_options"

/** The catalog's saved list id. */
private const val CATALOG_LIST_ID = "catalog.filterSheet"

private const val ROMANCE_EXTRA = "romance"

/**
 * A Villagers-like menu (Sort, Completed, Romance, Relevant now) saved in the catalog's own file, starting each time
 * with "Hide completed" and "Show all" chosen: two sheet sections off their default, "Sort & filter · 2".
 */
internal fun sampleSavedFilterMenu(context: Context): ListDisplayOptionsMenu {
    val preferences = context.getSharedPreferences(CATALOG_OPTIONS_FILE, Context.MODE_PRIVATE)
    preferences.edit().clear().apply()
    val menu = ListDisplayOptionsMenu.saved(
        listId = CATALOG_LIST_ID,
        store = ListDisplayOptionsStore(preferences),
        extraSections = { listOf(sampleRomanceSection(it), TrackerListState.relevantNowSection(it)) },
    )
    menu.update {
        it.copy(showCompleted = false).withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF)
    }
    return menu
}

/** Heart Events' session-only menu ("A–Z | Hearts", fallback A–Z, then Completed), with nothing chosen. */
internal fun sampleSessionFilterMenu(): ListDisplayOptionsMenu = ListDisplayOptionsMenu.sessionOnly(
    inGameSort = ListDisplayOptionsMenu.InGameSort.HEARTS,
    fallback = ListDisplayOptions(sort = ListSort.ALPHABETICAL),
)

private fun sampleRomanceSection(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Section {
    val romanceable = menu.options.value.extras[ROMANCE_EXTRA] == "romanceable"
    return ListDisplayOptionsMenu.Section(
        title = "Romance",
        choices = listOf(
            ListDisplayOptionsMenu.Choice("All", isOn = !romanceable, isDefault = true) {
                menu.update { it.withExtra(ROMANCE_EXTRA, null) }
            },
            ListDisplayOptionsMenu.Choice("Romanceable", isOn = romanceable) {
                menu.update { it.withExtra(ROMANCE_EXTRA, "romanceable") }
            },
        ),
    )
}

/**
 * The "Sort & filter" button, which opens the real sheet, then the sheet's sections as the sheet draws them (on its
 * container colour, with its top corners), so the catalog and its goldens show the sheet without opening a window.
 */
@Composable
internal fun FilterSheetSection(sessionOnly: Boolean = false) {
    val context = LocalContext.current
    val menu = remember(sessionOnly) { if (sessionOnly) sampleSessionFilterMenu() else sampleSavedFilterMenu(context) }
    CatalogSection(if (sessionOnly) "Filter sheet, session only" else "Filter sheet") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewSortAndFilterButton(menu)
            StardewFilterSheetContent(
                menu,
                Modifier
                    .fillMaxWidth()
                    .background(StardewFilterSheetMetric.containerColor(), StardewFilterSheetMetric.shape),
            )
        }
    }
}

// ASV-209: the menu button, "Change" over three bundles, the second chosen (a Remixed slot's picker).

internal val sampleMenuBundles: List<String> = listOf("Spring Crops Bundle", "Spring Foraging Bundle", "Sticky Bundle")

@Composable
internal fun MenuButtonSection() {
    var chosen by remember { mutableStateOf(sampleMenuBundles[1]) }
    CatalogSection("Menu button") {
        StardewMenuButton(
            title = "Change",
            options = sampleMenuBundles.map { StardewMenuOption(id = it, title = it, isChosen = it == chosen) },
            value = chosen,
            onChoose = { chosen = it },
        )
    }
}

// ASV-210: the stats block. A fish's three quality rows (legacy's Common, Silver and Gold; the Catfish's figures in
// `tools/v4_raw/fishes.json`), a dish's one row (Fried Egg), and the fish at twice the text size, an accessibility size,
// where each row's values stack under its star.

internal val sampleFishStats: List<StardewStatsRow> = listOf(
    StardewStatsRow(StardewStatsQuality.Normal, gold = 200, health = 22, energy = 50),
    StardewStatsRow(StardewStatsQuality.Silver, gold = 250, health = 31, energy = 70),
    StardewStatsRow(StardewStatsQuality.Gold, gold = 300, health = 40, energy = 90),
)

internal val sampleDishStats: List<StardewStatsRow> = listOf(
    StardewStatsRow(StardewStatsQuality.Normal, gold = 35, health = 22, energy = 50),
)

/** Body at 34 sp-equivalent: past iOS's first accessibility size (AX1, 28). */
private const val STATS_LARGE_TEXT_SCALE = 2f

@Composable
internal fun StatsFishSection(largeText: Boolean = false) {
    CatalogSection(if (largeText) "Stats block, large text" else "Stats block, fish") {
        if (largeText) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = STATS_LARGE_TEXT_SCALE)) {
                StardewStatsBlock(sampleFishStats)
            }
        } else {
            StardewStatsBlock(sampleFishStats)
        }
    }
}

@Composable
internal fun StatsDishSection() {
    CatalogSection("Stats block, dish") {
        StardewStatsBlock(sampleDishStats)
    }
}

// ASV-242: the tracker list over iOS `TrackerListView`'s `#Preview` rows (`TrackerListView.swift:238-271`): "Buildings,
// 3 of 10" on the plank, then Buildings, Tools, Achievements and Renovations. Nothing chosen on Sort & filter, so
// "Relevant now" is on and hides Deluxe Coop. [TrackerListSection] with a search that matches nothing draws the empty
// state under the plank instead (the `tracker_list_empty_light` golden).

/** A row of the catalog's tracker list: iOS `PreviewTrackerRow`, its in-game order its id. */
internal data class CatalogTrackerRow(
    override val id: String,
    override val title: String,
    override val isCompleted: Boolean = false,
    override val subtitle: String? = null,
    override val sectionTitle: String? = null,
    override val relevantNow: Boolean? = null,
    override val linkedItemId: String? = null,
    override val trailingText: String? = null,
    override val badge: String? = null,
) : TrackerRow {
    override val inGameOrder: Int get() = id.toInt()
}

internal val sampleTrackerRows: List<CatalogTrackerRow> = listOf(
    CatalogTrackerRow("1", "Coop", isCompleted = true, subtitle = "4,000g", sectionTitle = "Buildings"),
    CatalogTrackerRow("2", "Big Coop", subtitle = "10,000g", sectionTitle = "Buildings", relevantNow = true),
    CatalogTrackerRow("3", "Deluxe Coop", sectionTitle = "Buildings", relevantNow = false),
    CatalogTrackerRow("4", "Barn", isCompleted = true, subtitle = "6,000g", sectionTitle = "Buildings"),
    CatalogTrackerRow("5", "Silo", sectionTitle = "Buildings", linkedItemId = "(O)178"),
    CatalogTrackerRow("6", "Copper Axe", sectionTitle = "Tools", linkedItemId = "(T)CopperAxe"),
    CatalogTrackerRow("7", "Steel Axe", sectionTitle = "Tools"),
    CatalogTrackerRow("8", "Ship 15 crops", sectionTitle = "Achievements", trailingText = "24 / 30", badge = "Computed"),
    CatalogTrackerRow("9", "Kitchen", isCompleted = true, sectionTitle = "Renovations"),
    CatalogTrackerRow("10", "Cellar", sectionTitle = "Renovations"),
)

/** The catalog tracker's own preferences file, cleared on each draw, so the sample always starts at the defaults. */
private const val CATALOG_TRACKER_OPTIONS_FILE = "catalog_tracker_list_options"

/** The catalog tracker's list id (iOS preview's `"preview"`). */
internal const val CATALOG_TRACKER_LIST_ID = "preview"

@Composable
internal fun TrackerListSection(search: String = "") {
    val context = LocalContext.current
    val menu = remember {
        val preferences = context.getSharedPreferences(CATALOG_TRACKER_OPTIONS_FILE, Context.MODE_PRIVATE)
        preferences.edit().clear().apply()
        trackerMenu(CATALOG_TRACKER_LIST_ID, ListDisplayOptionsStore(preferences), rows = { sampleTrackerRows })
    }
    var text by remember { mutableStateOf(search) }
    CatalogSection("Tracker list") {
        Box(Modifier.fillMaxWidth().height(if (search.isEmpty()) 860.dp else 240.dp)) {
            StardewTrackerList(
                listId = CATALOG_TRACKER_LIST_ID,
                rows = sampleTrackerRows,
                menu = menu,
                placeholder = "Search buildings",
                search = text,
                onSearchChange = { text = it },
                progressTitle = "Buildings",
                onToggle = {},
                onOpenItem = {},
            )
        }
    }
}

// ASV-243: the fact card (a quest's facts, iOS `QuestsFactCard`) and the stepper card (a fish pond's capacity, iOS
// `PondCapacityCard`), stepping through the capacities 1, 3, 5, 7 and 10 from 5.

internal val sampleFactLines: List<String> = listOf(
    "Requested by Demetrius",
    "Bring 1 Cave Carrot",
    "Reward: 25 gold",
)

internal val samplePondCapacities: List<Int> = listOf(1, 3, 5, 7, 10)

@Composable
internal fun FactCardSection() {
    CatalogSection("Fact card") {
        StardewFactCard(sampleFactLines)
    }
}

@Composable
internal fun StepperCardSection() {
    var index by remember { mutableIntStateOf(samplePondCapacities.indexOf(5)) }
    CatalogSection("Stepper card") {
        StardewStepperCard(
            text = "Capacity: ${samplePondCapacities[index]} fish",
            name = "Pond capacity",
            value = "${samplePondCapacities[index]}",
            canDecrement = index > 0,
            canIncrement = index < samplePondCapacities.lastIndex,
            onStep = { up -> index = (index + if (up) 1 else -1).coerceIn(0, samplePondCapacities.lastIndex) },
        )
    }
}

// ASV-265: a row's control inside its glass (iOS `StardewRowCell.accessory`): the bundle screen's check-off rows with
// the plain "Details" button at their trailing end, then, at an accessibility text size, a title-only row with the
// button on its own line under the title (no art, so the large-text golden compares exactly).

/** Body at 34 sp-equivalent: past iOS's first accessibility size (AX1, 28). */
private const val ROW_CONTROL_LARGE_TEXT_SCALE = 2f

@Composable
internal fun RowControlSection(largeText: Boolean = false) {
    CatalogSection(if (largeText) "Row, control, large text" else "Row, control") {
        if (largeText) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = ROW_CONTROL_LARGE_TEXT_SCALE)) {
                StardewRow(
                    "Parsnip",
                    accessory = StardewRowAccessory.InPlace,
                    onOpen = {},
                    control = StardewRowControl.button("Details") {},
                )
            }
        } else {
            Column {
                StardewRow(
                    "Parsnip",
                    sprite = "Parsnip",
                    isChecked = true,
                    accessory = StardewRowAccessory.InPlace,
                    onToggle = {},
                    onOpen = {},
                    control = StardewRowControl.button("Details") {},
                )
                StardewRow(
                    "Pumpkin",
                    sprite = "Pumpkin",
                    isChecked = false,
                    accessory = StardewRowAccessory.InPlace,
                    onToggle = {},
                    onOpen = {},
                    control = StardewRowControl.button("Details") {},
                )
            }
        }
    }
}

// ASV-351: the bar's Report button (iOS `installReportIncorrectInfoButton`): a villager page's bar with the button at its
// trailing edge, then a bar whose long title wraps inside the button-wide margins instead of running under it.
@Composable
internal fun ReportButtonSection() {
    var taps by remember { mutableIntStateOf(0) }
    CatalogSection("Report button") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewBarTitle(if (taps == 0) "Abigail" else "Reported $taps", farm = "Sunny Farm", onReport = { taps++ })
            StardewBarTitle("Abigail — Schedule, long enough to wrap", farm = "Sunny Farm", onReport = {})
        }
    }
}

// ASV-407: the co-op bar items (iOS `installCoopChrome`): a villager page's bar with Report and the player switcher at its
// trailing edge, Ben viewed (a tap opens "Viewing" and choosing Ana views her), then a tracker's bar with the switcher
// alone; "Shared" alone and on a shared tracker's bar; the initials avatar at the chip's 24 dp and a portrait's 48 dp.
// Text and shapes only: every shot compares exactly.

internal val samplePlayers: List<StardewSwitcherPlayer> = listOf(
    StardewSwitcherPlayer("host-1", "Mike"),
    StardewSwitcherPlayer("player-B", "Ben"),
    StardewSwitcherPlayer("player-A", "Ana Lucía"),
)

@Composable
internal fun PlayerSwitcherSection() {
    var viewed by remember { mutableStateOf("player-B") }
    val switcher = CoopChrome.Switcher(samplePlayers, viewed) { viewed = it }
    CatalogSection("Player switcher") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewBarTitle("Abigail", farm = "Sunny Farm", onReport = {}, coop = switcher)
            StardewBarTitle("Friendship", farm = "Sunny Farm", coop = switcher)
        }
    }
}

@Composable
internal fun SharedBadgeSection() {
    CatalogSection("Shared badge") {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            StardewSharedBadge()
            StardewBarTitle("Community Center", farm = "Sunny Farm", coop = CoopChrome.SharedBadge)
        }
    }
}

@Composable
internal fun InitialsAvatarSection() {
    CatalogSection("Initials avatar") {
        Row(horizontalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
            listOf("Mike", "Ana Lucía", "Mr. Qi", "Pack Fixture", "42").forEach { StardewInitialsAvatar(it, 24.dp) }
            StardewInitialsAvatar("Pack Fixture", 48.dp, shape = RectangleShape)
        }
    }
}
