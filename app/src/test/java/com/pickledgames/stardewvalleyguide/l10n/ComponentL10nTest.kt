package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetContent
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartMeter
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartsStepper
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherChip
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewProGate
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadge
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsBlock
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsQuality
import com.pickledgames.stardewvalleyguide.ui.design.StardewStatsRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitcherPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTile
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileItem
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The design kit's own words and the farm line, in pseudo and German (ASV-660; group `component`). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class ComponentL10nTest {

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    /** "Bar" is the test's own bar title, "S" the avatar's initial, "Goal Planner" the gated feature's name. */
    private val sweep by lazy {
        L10nSweep(compose, "component", seeded = listOf("Bar", "Sunny", "Robin", "S", "R", "Goal Planner"))
    }

    @Composable
    private fun Page(content: @Composable () -> Unit) {
        StardewTheme(darkTheme = false) {
            Column(Modifier.width(411.dp).verticalScroll(rememberScrollState())) { content() }
        }
    }

    @Test
    fun rowsPlanksAndEmptyStates() = sweep.screen {
        Page {
            StardewBarTitle("Bar", farm = farmDisplayName("Sunny"), onReport = {})
            StardewBarTitle("Bar", farm = farmDisplayName(""))
            StardewRow("Parsnip", isChecked = false, onToggle = {}, onOpen = {}, hearts = 3)
            StardewRow("Parsnip", isChecked = true, onToggle = {}, accessory = StardewRowAccessory.LeavesApp, onOpen = {})
            StardewPlank(StardewPlankForm.Progress("Parsnip", icon = null, numerator = 1, denominator = 2))
            StardewListEmptyState(ListEmptyState.AllDone, onClick = {})
            StardewListEmptyState(ListEmptyState.NoMatches, onClick = {})
            Text(StardewListSearch("Sunny").noResultsMessage)
            Text(StardewTrackerListMetric.openItem("Parsnip"))
            StardewReportButton(onClick = {})
        }
    }

    @Test
    fun listHeaderAndFilterSheet() = sweep.screen {
        val menu = remember {
            ListDisplayOptionsMenu.sessionOnly(
                fallback = ListDisplayOptions(),
                extraSections = {
                    listOf(
                        TrackerListState.relevantNowSection(it),
                        ListDisplayOptionsMenu.Section.highLow(isHighFirst = false) {},
                    )
                },
            )
        }
        val pills = listOf(ListDisplayOptionsMenu.COMPLETED_SECTION_KEY)
        Page {
            StardewListHeader(
                placeholder = StardewComponentStrings.HUB_SEARCH_PLACEHOLDER,
                search = "",
                onSearchChange = {},
                changedCount = 2,
                onOpenSheet = {},
                pills = menu.layout(pills).pillSections(),
            )
            StardewFilterSheetContent(menu)
            StardewFilterSheetContent(
                remember { ListDisplayOptionsMenu.sessionOnly(inGameSort = ListDisplayOptionsMenu.InGameSort.HEARTS) },
            )
        }
    }

    @Test
    fun heartsStatsCardsAndTiles() = sweep.screen {
        Page {
            StardewHeartMeter(null, 10)
            StardewHeartMeter(3, 10)
            StardewHeartsStepper(null, 10, spokenName = StardewHeartsStepper.name("Robin"), onChange = {})
            StardewHeartsStepper(3, 10, spokenName = StardewHeartsStepper.name("Robin"), onChange = {})
            StardewStatsBlock(StardewStatsQuality.entries.map { StardewStatsRow(it, gold = 1, health = 2, energy = 3) })
            StardewStatsBlock(listOf(StardewStatsRow(StardewStatsQuality.Gold, gold = null, health = null, energy = null)))
            StardewStepperCard("6", name = "Sunny", value = "6", canDecrement = true, canIncrement = true, onStep = {})
            StardewTile(StardewTileItem(StardewTileForm.Ingredient("Parsnip", sprite = null, count = 3)))
            StardewSharedBadge()
            StardewProGate(isPro = false, featureName = "Goal Planner", onShowPaywall = {}) {}
        }
    }

    @Test
    fun thePlayerSwitcherAndItsMenu() = sweep.screen(
        open = { compose.onNode(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true).performClick() },
    ) {
        Page {
            StardewPlayerSwitcherChip(
                players = listOf(StardewSwitcherPlayer("a", "Sunny"), StardewSwitcherPlayer("b", "Robin")),
                currentId = "a",
                onSelect = {},
            )
        }
    }

    @Test
    fun germanWords() {
        L10nTestAssets.use("de")
        assertEquals("Sunny-Farm", farmDisplayName("Sunny"))
        assertEquals("Unbenannte Farm", farmDisplayName("Unnamed"))
        assertEquals("Hilltop farm", farmDisplayName("Hilltop farm"))
        assertEquals("Fertig", StardewComponentStrings.DONE)
        assertEquals("Sortieren & filtern · 2", StardewComponentStrings.sortAndFilter(2))
        assertEquals("Parsnip, 1 von 2", StardewComponentStrings.progress("Parsnip", 1, 2))
        assertEquals("Erhöhen", StardewStepperCard.INCREASE)
        assertEquals(
            "Gold-Qualität: 1 Gold, 3 Energie, 2 Gesundheit",
            StardewStatsRow(StardewStatsQuality.Gold, gold = 1, health = 2, energy = 3).accessibilityText,
        )
        assertEquals("Erledigte zeigen", ListDisplayOptionsMenu.SHOW_COMPLETED_TITLE)
        assertTrue(L10n.misses.isEmpty())
    }
}
