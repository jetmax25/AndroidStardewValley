package com.pickledgames.stardewvalleyguide.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewDetailArt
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
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewMessage
import com.pickledgames.stardewvalleyguide.ui.design.StardewSlider
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
// ASV-128
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackground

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
