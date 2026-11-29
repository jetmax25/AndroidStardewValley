package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import android.provider.Settings
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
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

    @Before
    fun waitForArt() {
        // The art decodes off the main thread (StardewArtCache): pixel checks wait for it.
        compose.registerIdlingResource(object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        })
    }

    private fun pixels(tag: String): IntArray {
        val image = compose.onNodeWithTag(tag).captureToImage()
        val buffer = IntArray(image.width * image.height)
        image.readPixels(buffer)
        return buffer
    }

    /**
     * Changes the content in place with [change], then composes it afresh in the same place (a new
     * `key`), and checks that the in-place result draws exactly as the fresh one, and differently
     * from before the change. The regression this guards: art remembered without its name drew the
     * old picture after a change (review round 2).
     */
    private fun assertRedrawsAsFresh(generation: androidx.compose.runtime.MutableIntState, change: () -> Unit) {
        val before = pixels(TAG)
        change()
        compose.waitForIdle()
        val inPlace = pixels(TAG)
        generation.intValue++
        compose.waitForIdle()
        val fresh = pixels(TAG)
        assertFalse("the change draws nothing new", before.contentEquals(fresh))
        assertTrue("changed in place, it still draws the old art", inPlace.contentEquals(fresh))
    }

    /** Regression (review round 2): a toggled box draws `Check`. */
    @Test
    fun checkbox_redrawsItsArt_whenToggled() {
        var checked by mutableStateOf(false)
        val generation = mutableIntStateOf(0)
        compose.setContent {
            StardewTheme(language = "en") {
                key(generation.intValue) {
                    StardewCheckbox("Parsnip", isChecked = checked, modifier = Modifier.testTag(TAG))
                }
            }
        }
        assertRedrawsAsFresh(generation) { checked = true }
        assertRedrawsAsFresh(generation) { checked = false }
    }

    /** Regression (review round 2): a row's sprite and arrow follow their arguments. */
    @Test
    fun row_redrawsSpriteAndArrow_whenTheyChange() {
        var sprite by mutableStateOf("Bream")
        var down by mutableStateOf(false)
        val generation = mutableIntStateOf(0)
        compose.setContent {
            StardewTheme(language = "en") {
                key(generation.intValue) {
                    StardewRow("Item", sprite = sprite, arrowPointsDown = down, modifier = Modifier.testTag(TAG))
                }
            }
        }
        assertRedrawsAsFresh(generation) { sprite = "Parsnip" }
        assertRedrawsAsFresh(generation) { down = true }
    }

    @Test
    fun art_decodesDownsampled_toTheSizeItIsDrawnAt() {
        // `clock` is 2000 × 2000: drawn at 144 px it decodes at an eighth (250 px), still above 144.
        assertEquals(8, StardewArtCache.sampleSize(IntSize(2000, 2000), IntSize(144, 144)))
        assertEquals(1, StardewArtCache.sampleSize(IntSize(16, 16), IntSize(144, 144)))
        assertEquals(1, StardewArtCache.sampleSize(IntSize(1346, 1022), null))
        // Aspect-fit: the wide `Map` (2.4:1) in a square keeps the width it is drawn at.
        assertEquals(2, StardewArtCache.sampleSize(IntSize(1200, 500), IntSize(400, 400)))
    }

    private companion object {
        const val TAG = "art"
    }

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
    fun hub_keepsBarAndSearchPinned_andTheGroupPlankStuck_whileRowsScroll() {
        val rows = (1..30).map { HubRow("Town row $it", "Parsnip", "Town", StardewHubRowAction.Push, onClick = {}) } +
            HubRow("Fishing", "Bream", "Skills", StardewHubRowAction.Push, onClick = {})
        compose.setContent {
            StardewTheme(language = "en") {
                StardewHubScreen("Checklists", rows, search = { androidx.compose.material3.Text("search slot") })
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(25)
        compose.onNodeWithContentDescription("Checklists").assertIsDisplayed()
        compose.onNodeWithText("search slot").assertIsDisplayed()
        compose.onNodeWithContentDescription("Town").assertIsDisplayed()
        compose.onNodeWithContentDescription("Town row 1").assertDoesNotExist()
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
    fun woodTabStrip_longTitleWidensItsButton_likeIOS() {
        // Fits: equal shares.
        assertEquals(listOf(100f, 100f, 100f), allocateTabWidths(300f, listOf(60f, 80f, 90f)))
        // One title needs more than a share: it keeps its width, the others split the rest.
        assertEquals(listOf(70f, 70f, 160f), allocateTabWidths(300f, listOf(60f, 50f, 160f)))
        // Together too wide: shared in proportion (the titles then shrink).
        assertEquals(listOf(100f, 200f), allocateTabWidths(300f, listOf(200f, 400f)))
    }

    @Test
    fun templateArt_isTheElevenIOSTemplateImagesets() {
        assertEquals(11, StardewArt.TEMPLATE_IMAGES.size)
        val context = ApplicationProvider.getApplicationContext<Application>()
        assertTrue(StardewArt.isTemplate(context, "calandar_icon"))
        assertTrue(StardewArt.isTemplate(context, "Map_Icon"))
        // Any spelling SpriteResolver resolves to a template drawable tints too.
        assertTrue(StardewArt.isTemplate(context, "Clock"))
        assertTrue(StardewArt.isTemplate(context, "map_icon"))
        assertFalse(StardewArt.isTemplate(context, "Friendship_Icon"))
        assertFalse(StardewArt.isTemplate(context, null))
    }

    @Test
    fun artCache_decodesEachDrawableOnce() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        StardewArtCache.preload(context, listOf(StardewArtTokens.PLANK))
        val id = com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver.find(context, StardewArtTokens.PLANK)!!
        val first = StardewArtCache.cached(id)
        StardewArtCache.preload(context, listOf(StardewArtTokens.PLANK))
        assertTrue(first != null && first === StardewArtCache.cached(id))
        assertTrue(StardewArtCache.isIdle)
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

    // ASV-127

    @Test
    fun button_isATalkBackButton_andDoesNotFireWhenDisabled() {
        var taps = 0
        var enabled by mutableStateOf(true)
        compose.setContent {
            StardewTheme(language = "en") {
                StardewButton("Add New Farm", onClick = { taps++ }, enabled = enabled)
            }
        }
        val button = compose.onNodeWithText("Add New Farm")
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        button.assertIsEnabled()
        button.performClick()
        assertEquals(1, taps)

        enabled = false
        compose.waitForIdle()
        button.assertIsNotEnabled()
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        button.performClick()
        assertEquals(1, taps)
    }

    @Test
    fun switch_togglesAndReadsOnOrOff() {
        var checked by mutableStateOf(false)
        compose.setContent {
            StardewTheme(language = "en") {
                StardewSwitch("Show all seasons", checked, onCheckedChange = { checked = it })
            }
        }
        // One TalkBack stop: a switch named by its title.
        val switch = compose.onNode(hasText("Show all seasons") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        switch.assertIsOff()
        switch.performClick()
        assertTrue(checked)
        switch.assertIsOn()
        assertEquals(ToggleableState.On, switch.fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
        switch.performClick()
        assertFalse(checked)
        switch.assertIsOff()
        assertEquals(1, compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)).fetchSemanticsNodes().size)
    }

    @Test
    fun slider_snapsToWholeSteps_andReportsItsValueText() {
        var step by mutableIntStateOf(3)
        val reported = mutableListOf<Int>()
        compose.setContent {
            StardewTheme(language = "en") {
                StardewSlider(
                    value = step,
                    onValueChange = { reported += it; step = it },
                    range = 0..20,
                    label = "Time",
                    valueText = "${6 + step}:00",
                )
            }
        }
        val slider = compose.onNodeWithContentDescription("Time")
        slider.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "9:00"))
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(7.4f) }
        assertEquals(7, step)
        slider.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "13:00"))
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(11.6f) }
        assertEquals(12, step)
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(40f) }
        assertEquals(20, step)
        assertTrue(reported.all { it in 0..20 })
        val range = slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(20f, range.current)
        assertEquals(19, range.steps)
    }

    @Test
    fun sliderStep_roundsToTheNearestWholeStep_andStaysInRange() {
        // The component's own rounding, apart from Material's snapping (review round 1, note 6).
        assertEquals(7, sliderStep(7.4f, 0..20))
        assertEquals(8, sliderStep(7.5f, 0..20))
        assertEquals(12, sliderStep(11.6f, 0..20))
        assertEquals(20, sliderStep(40f, 0..20))
        assertEquals(0, sliderStep(-3f, 0..20))
        assertEquals(5, sliderStep(2f, 5..9))
    }

    @Test
    fun centeredRow_hasNoClickAction_andIsAHeadingWhenAsked() {
        compose.setContent {
            StardewTheme(language = "en") {
                Column {
                    StardewCenteredRow("Community Center", isHeading = true)
                    StardewCenteredRow("Plain line")
                }
            }
        }
        val heading = compose.onNodeWithContentDescription("Community Center")
        heading.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        heading.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        heading.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
        val plain = compose.onNodeWithContentDescription("Plain line")
        plain.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Heading))
        plain.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun message_isOneStopReadingTitleThenDetail() {
        compose.setContent {
            StardewTheme(language = "en") {
                StardewMessage("No results", detail = "Try another word.")
            }
        }
        compose.onNodeWithContentDescription("No results. Try another word.")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }
}
