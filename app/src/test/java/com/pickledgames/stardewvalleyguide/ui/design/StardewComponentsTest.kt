package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.provider.Settings
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** ASV-009's components: what they say to TalkBack, what a tap does, and Reduce Motion. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewComponentsTest {

    @get:Rule
    val compose = createComposeRule()

    private fun setAnimatorScale(scale: Float) {
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
    }

    private fun sparkleRunning() = SemanticsMatcher("sparkle running") {
        it.config.getOrNull(StardewSparkleRunning) == true
    }

    @Test
    fun promoSparkle_drifts_whenMotionIsOn() {
        setAnimatorScale(1f)
        compose.setContent { StardewTheme(language = "en") { StardewPromoButton("Purchase", onClick = {}, sparkle = true) } }
        compose.onNodeWithContentDescription("Purchase").assert(sparkleRunning())
    }

    @Test
    fun promoSparkle_neverStarts_underReduceMotion() {
        setAnimatorScale(0f)
        compose.setContent { StardewTheme(language = "en") { StardewPromoButton("Purchase", onClick = {}, sparkle = true) } }
        compose.onNodeWithContentDescription("Purchase").assert(!sparkleRunning())
    }

    @Test
    fun checkOffRow_isOneStop_withItsStateAndToggleAction() {
        var toggles = 0
        compose.setContent {
            var checked by remember { mutableStateOf(false) }
            StardewTheme(language = "en") {
                StardewRow("Parsnip", sprite = "Parsnip", isChecked = checked, onToggle = { checked = !checked; toggles++ }, onOpen = {})
            }
        }
        val row = compose.onNodeWithContentDescription("Parsnip")
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, StardewComponentStrings.NOT_DONE))
        val actions = row.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actions.map { it.label })
        actions.single().action()
        compose.waitForIdle()
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, StardewComponentStrings.DONE))
        assertEquals(1, toggles)
    }

    @Test
    fun leavesAppRow_saysItsHint() {
        compose.setContent {
            StardewTheme(language = "en") {
                StardewRow("Wiki", accessory = StardewRowAccessory.LeavesApp, onOpen = {})
            }
        }
        compose.onNodeWithContentDescription("Wiki. ${StardewComponentStrings.OPENS_OUTSIDE_APP}").assertExists()
    }

    @Test
    fun hub_drawsPlanks_onlyForTwoOrMoreGroups() {
        val oneGroup = listOf(
            HubRow("Villagers", "Abigail", "Villagers", StardewHubRowAction.Push, onClick = {}),
            HubRow("Gifts", "Parsnip", "Villagers", StardewHubRowAction.Push, onClick = {}),
        )
        compose.setContent { StardewTheme(language = "en") { StardewHubScreen("Villagers", oneGroup) } }
        // The bar names the hub; no plank repeats it.
        assertEquals(1, compose.onAllNodesWithContentDescription("Villagers").fetchSemanticsNodes().count { node ->
            node.config.getOrNull(SemanticsProperties.Heading) != null
        })
    }

    @Test
    fun hubSections_keepRegistrationOrder() {
        val rows = listOf(
            HubRow("Museum", "Museum_Icon", "Town", StardewHubRowAction.Push, onClick = {}),
            HubRow("Fishing", "Fish_Icon", "Skills", StardewHubRowAction.Push, onClick = {}),
            HubRow("Quests", "Check_Icon", "Town", StardewHubRowAction.Push, onClick = {}),
        )
        val sections = hubSections(rows)
        assertEquals(listOf("Town", "Skills"), sections.map { it.first })
        assertEquals(listOf("Museum", "Quests"), sections[0].second.map { it.title })
    }

    @Test
    fun hubRow_accessoryFollowsTheAction() {
        assertEquals(StardewRowAccessory.Opens, StardewHubRowAction.Push.accessory)
        assertEquals(StardewRowAccessory.Opens, StardewHubRowAction.Sheet.accessory)
        assertEquals(StardewRowAccessory.LeavesApp, StardewHubRowAction.LeavesApp.accessory)
        assertEquals(StardewRowAccessory.InPlace, StardewHubRowAction.InPlace.accessory)
    }

    @Test
    fun woodTabStrip_selectsTheTappedTab() {
        compose.setContent {
            var selected by remember { mutableIntStateOf(0) }
            StardewTheme(language = "en") {
                StardewWoodTabStrip(
                    tabs = listOf("Today", "Villagers", "Checklists").map { StardewTab(it) },
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    windowInsets = WindowInsets(0),
                )
            }
        }
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag("Today")).assertIsSelected()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag("Checklists")).performClick()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag("Checklists")).assertIsSelected()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag("Today")).assertIsNotSelected()
    }

    @Test
    fun sortAndFilter_readsTheCountAsItsValue() {
        compose.setContent { StardewTheme(language = "en") { StardewSortAndFilterButton(changedCount = 2, onClick = {}) } }
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "2"))
        assertEquals("Sort & filter · 2", StardewComponentStrings.sortAndFilter(2))
        assertEquals("Sort & filter", StardewComponentStrings.sortAndFilter(0))
    }

    @Test
    fun pill_isSelectedWhenOn_andCallsSelect() {
        var selects = 0
        compose.setContent {
            StardewTheme(language = "en") { StardewPill(StardewPillChoice("Missing", isOn = true), onSelect = { selects++ }) }
        }
        compose.onNodeWithContentDescription("Missing").assertIsSelected()
        compose.onNodeWithContentDescription("Missing").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, selects)
    }

    @Test
    fun emptyState_resolvesAsIOS() {
        assertEquals(ListEmptyState.AllDone, ListEmptyState.resolve(hidingCompleted = true, matchesWithCompleted = true, filtersActive = true))
        assertEquals(ListEmptyState.NoMatches, ListEmptyState.resolve(hidingCompleted = true, matchesWithCompleted = false, filtersActive = true))
        assertNull(ListEmptyState.resolve(hidingCompleted = false, matchesWithCompleted = false, filtersActive = false))
    }

    @Test
    fun listSearch_ignoresCaseDiacriticsAndSpaces() {
        assertTrue(StardewListSearch("  pina ").matches("Piña Colada"))
        assertTrue(StardewListSearch("").matches("anything"))
        assertFalse(StardewListSearch("joja").matches("Parsnip"))
        assertEquals("No results for “joja”", StardewListSearch(" joja ").noResultsMessage)
    }

    @Test
    fun plank_progressSaysItsNumbers_andIsCompleteOnlyOfSomething() {
        assertEquals("Minerals, 12 of 53", StardewPlankForm.Progress("Minerals", null, 12, 53).accessibilityLabel)
        assertTrue(StardewPlankForm.Progress("Crafts Room", null, 6, 6).isComplete)
        assertFalse(StardewPlankForm.Progress("Empty", null, 0, 0).isComplete)
    }

    @Test
    fun proGate_showsContentOnlyWithPro() {
        compose.setContent {
            StardewTheme(language = "en") {
                StardewProGate(isPro = false, featureName = "Goal Planner", onShowPaywall = {}) {}
            }
        }
        compose.onNodeWithContentDescription(
            "${StardewComponentStrings.UNLOCK_PRO}. ${StardewComponentStrings.OPENS_PRO_PAGE}",
        ).assertExists()
    }
}
