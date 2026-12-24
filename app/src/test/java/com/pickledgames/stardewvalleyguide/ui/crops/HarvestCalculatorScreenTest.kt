package com.pickledgames.stardewvalleyguide.ui.crops

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.assert
import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.HarvestCalculatorInputs
import com.pickledgames.stardewvalleyguide.crops.HarvestCalculatorModel
import com.pickledgames.stardewvalleyguide.crops.HarvestChip
import com.pickledgames.stardewvalleyguide.crops.HarvestProfessions
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.skills.ProfessionToggle
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.buildTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-423: the harvest calculator ([HarvestCalculatorScreen]) over the bundled tables and an in-memory Room
 * ([RoomTestDb]). It ports iOS `CropsPlanningTests.testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow`,
 * `testTheCalculatorScreenComposesEveryPartAndItsControlsAct`, the calculator half of
 * `testTheChipsAndThePlantingRowOpenTheirItems` (ASV-421 ported the fruit tree half) and `CropsBestUseTests.
 * testTheSectionIsDrawnAndSeeAllActs` (`Packages/CropsFeature/Tests/CropsFeatureTests/` at `034ccf35`), with iOS's
 * Cauliflower (`(O)190`, seeds `(O)474`) and Speed-Gro (`(O)465`) and Blueberry (`(O)258`) for Best use. Routes are
 * asserted with [ShellNavigator.currentRoute]. A wait never fetches one node inside `waitUntil` (the plural fetch).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h3000dp")
class HarvestCalculatorScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("harvest-calculator-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    /** Tracker writes through [store] ([FarmStore] reads its clock once per write). */
    private val writes = AtomicInteger(0)
    private val store = FarmStore(
        room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io,
        clock = { writes.incrementAndGet(); System.currentTimeMillis() },
    )
    private val composer = FeedbackComposer(NoMail)

    private lateinit var nav: NavHostController
    private var composed by mutableStateOf(true)
    private val opened = mutableListOf<String>()
    private val pushed = mutableListOf<String>()

    /**
     * Disposes the screen before [RoomTestDb] closes the database under its collectors (A15), then waits until no
     * Artisan / Tiller write still holds its farm's and player's lock ([SkillsProgress.lockFor], held across Room hops).
     */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        compose.waitUntil(TIMEOUT) {
            listOf(ProgressScope.HOST, SAM).none { SkillsProgress.lockFor(FIRST_FARM, it).isLocked }
        }
    }

    /** A farm on Spring 1, year 1 (or [season] [day]): the current farm. */
    private fun farm(day: Int = 1, season: Season = Season.SPRING, year: Int = 1): Long = runBlocking {
        val id = store.createFarm("Pelican", FarmType.Standard)
        store.updateContext(id) { it.copy(day = day, season = season, year = year) }
        id
    }

    private fun deps() = FarmDependencies(
        guideData = guideData,
        farmStore = store,
        feedback = composer,
        push = { pushed += it },
        openItem = { opened += it },
        listDisplayOptions = ListDisplayOptionsStore.create(context),
        sprite = { SpriteResolver.resolve(context, it) },
    )

    /** A shell environment through the one test builder (ASV-531, BACKLOG 15.2): no farm line and no co-op by default. */
    private fun testEnvironment(
        farmName: StateFlow<String?> = MutableStateFlow(null),
        coop: CoopPlayers? = null,
        viewedPlayer: StateFlow<String> = MutableStateFlow(ProgressScope.HOST),
    ): ShellEnvironment = buildTestShellEnvironment(guideData, store, composer, farmName, coop, viewedPlayer)

    /** The calculator of [itemId] alone on [tab], under [environment] (no co-op by default). */
    private fun showCalculator(
        itemId: String = CAULIFLOWER,
        tab: ShellTab = ShellTab.Farm,
        environment: ShellEnvironment = testEnvironment(),
    ) {
        val deps = deps()
        compose.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        HarvestCalculatorScreen(deps, tab, itemId)
                    }
                }
            }
        }
        waitFor(hasTestTag(HarvestCalculatorMetric.SCREEN_TAG))
    }

    private fun showShell() {
        val environment = testEnvironment()
        compose.setContent {
            if (composed) {
                nav = rememberNavController()
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        StardewShell(farmName = null, navController = nav)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    /** What TalkBack reads for each node tagged [tag], top to bottom. */
    private fun spoken(tag: String): List<String> = compose.onAllNodesWithTag(tag)
        .fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.ContentDescription].joinToString() }


    /** Opens the menu tagged [tag] and picks [option]. */
    private fun choose(tag: String, option: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.onNodeWithText(option).performClick()
        compose.waitForIdle()
    }

    private fun chooseSpeedGro() {
        // ASV-693 18.1.5: each menu's name says its value; no state says it again.
        listOf(
            HarvestCalculatorMetric.SEASON_TAG, HarvestCalculatorMetric.FERTILIZER_TAG, HarvestCalculatorMetric.WHERE_TAG,
        ).forEach { compose.onNode(hasParent(hasTestTag(it)) and hasClickAction()).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)) }
        choose(HarvestCalculatorMetric.FERTILIZER_TAG, "Speed-Gro")
        waitFor(hasContentDescription("Fertilizer: Speed-Gro"))
    }

    /** The chips' words, top to bottom (each a [com.pickledgames.stardewvalleyguide.ui.design.StardewButton], read by its text). */
    private fun chips(): List<String> = compose.onAllNodesWithTag(HarvestCalculatorMetric.CHIP_TAG)
        .fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.Text].joinToString() }

    private fun chip(name: String) = hasTestTag(HarvestCalculatorMetric.CHIP_TAG) and hasText(name)

    private fun harvests(): String = spoken(HarvestCalculatorMetric.HARVESTS_TAG).single()

    // iOS CropsPlanningTests

    /**
     * iOS `testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow`: the crop page's "Harvest calculator"
     * row pushes the calculator on the same tab, titled "Harvest calculator", and its "My plantings" row pushes My
     * plantings on that tab. Run on Farm here and on Villagers below (the Farm destinations are on every tab; LANES
     * rule 5).
     */
    @Test
    fun testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow() {
        calculatorRowPushesTheCalculatorAndItsPlantingsRow(ShellTab.Farm)
    }

    /** ASV-539 (BACKLOG 13.5.5): the same on the Villagers tab, so a route hard-coded to the Farm tab fails. */
    @Test
    fun testTheCropDetailsCalculatorRowPushesTheCalculatorAndItsPlantingsRow_onTheVillagersTab() {
        calculatorRowPushesTheCalculatorAndItsPlantingsRow(ShellTab.Villagers)
    }

    private fun calculatorRowPushesTheCalculatorAndItsPlantingsRow(onTab: ShellTab) {
        farm()
        showShell()
        tab(onTab).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(CropsRoutes.crop(onTab, CAULIFLOWER)) }
        waitFor(hasTestTag(CropPageMetric.CALCULATOR_TAG))
        compose.onNodeWithTag(CropPageMetric.CALCULATOR_TAG).performScrollTo().performClick()
        waitFor(hasTestTag(HarvestCalculatorMetric.SCREEN_TAG))
        assertEquals("tab/${onTab.key}/crop/(O)190/calculator", route())
        assertTrue(compose.onAllNodes(hasContentDescription("Harvest calculator") and isHeading()).fetchSemanticsNodes().isNotEmpty())
        compose.onNode(hasText("Cauliflower") and isHeading()).assertExists()
        // No Report: only the crop page is a ReportableScreen (LANES rule 7).
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).assertDoesNotExist()

        compose.onNodeWithTag(HarvestCalculatorMetric.PLANTINGS_TAG).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("tab/${onTab.key}/crops/plantings", route())
    }

    /**
     * iOS `testTheCalculatorScreenComposesEveryPartAndItsControlsAct`: Cauliflower on Spring 1 with Speed-Gro. Every part
     * draws (the chips, the inputs, the Agriculturist switch, the harvests, the profit table, Artisan, Tiller, **Add
     * planting**; no Paddy near water for a crop that is no paddy crop) and its controls act: the Speed-Gro chip opens
     * its item, **Add planting** stores one planting, "My plantings" pushes My plantings.
     */
    @Test
    fun testTheCalculatorScreenComposesEveryPartAndItsControlsAct() {
        val farmId = farm()
        showCalculator()
        chooseSpeedGro()
        assertEquals(listOf("Open Cauliflower", "Open Cauliflower Seeds", "Open Speed-Gro"), chips())
        for (part in listOf("Harvest calculator", "Fertilizer: Speed-Gro", "Season: Spring", "Where: Outdoors",
            "Agriculturist", "Profit per day", "Artisan", "Tiller", "Add planting")) {
            assertTrue("no $part", compose.onAllNodes(hasContentDescription(part) or hasText(part)).fetchSemanticsNodes().isNotEmpty())
        }
        assertTrue(harvests(), harvests().startsWith("10 days to grow") && harvests().contains("Spring 11, year 1"))
        assertTrue(spoken(HarvestCalculatorMetric.PROFIT_ROW_TAG).first().startsWith("Normal quality: raw"))
        compose.onNodeWithTag(HarvestCalculatorMetric.PADDY_TAG).assertDoesNotExist()
        compose.onNode(chip("Open Speed-Gro")).performClick()
        compose.waitForIdle()
        assertEquals(listOf("(O)465"), opened)
        compose.onNodeWithTag(HarvestCalculatorMetric.ADD_TAG).performScrollTo().performClick()
        waitFor(hasTestTag(HarvestCalculatorMetric.CONFIRMATION_TAG))
        assertEquals(1, runBlocking { PlantingsStore(store).plantings(farmId).first() }.size)
        compose.onNodeWithTag(HarvestCalculatorMetric.PLANTINGS_TAG).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("tab/Farm/crops/plantings"), pushed)
    }

    /**
     * The calculator half of iOS `testTheChipsAndThePlantingRowOpenTheirItems` (ASV-421 ported the fruit tree half; the
     * planting row's half is My plantings', ASV-424): with Speed-Gro the chips are the item, the seed and the
     * fertilizer, named "Open Cauliflower", "Open Cauliflower Seeds", "Open Speed-Gro", and each opens its item:
     * `(O)190`, `(O)474`, `(O)465`.
     */
    @Test
    fun testTheChipsAndThePlantingRowOpenTheirItems_theCalculatorsChips() {
        farm()
        showCalculator()
        chooseSpeedGro()
        val names = listOf("Open Cauliflower", "Open Cauliflower Seeds", "Open Speed-Gro")
        assertEquals(names, chips())
        for (name in names) {
            compose.onNode(chip(name)).performClick()
        }
        compose.waitForIdle()
        assertEquals(listOf("(O)190", "(O)474", "(O)465"), opened)
        // The kinds, read from the model the page draws.
        val model = cauliflowerModel()
        val state = model.answers(model.inputs.value.copy(fertilizerId = "(O)465"), HarvestProfessions())
        assertEquals(listOf(HarvestChip.Kind.ITEM, HarvestChip.Kind.SEED, HarvestChip.Kind.FERTILIZER), state.chips.map { it.kind })
    }

    /** Choosing Speed-Gro changes the "Harvest 1" line: Spring 13 with none, Spring 11 with Speed-Gro (12 days, -10%). */
    @Test
    fun choosingSpeedGro_changesTheFirstHarvestLine() {
        farm()
        showCalculator()
        assertTrue(harvests(), harvests().contains("Harvest 1: Spring 13, year 1"))
        assertTrue(harvests(), harvests().startsWith("12 days to grow"))
        chooseSpeedGro()
        waitFor(hasTestTag(HarvestCalculatorMetric.HARVESTS_TAG) and hasContentDescription("Harvest 1: Spring 11, year 1", substring = true))
        assertFalse(harvests().contains("Spring 13"))
    }

    /** The steppers step the inputs: "Planted: Spring 2" moves the first harvest a day; the year never goes under 1. */
    @Test
    fun theSteppersStepTheInputs() {
        farm()
        showCalculator()
        compose.onNodeWithTag(HarvestCalculatorMetric.DAY_TAG).performScrollTo()
        compose.onAllNodesWithTag(com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard.PLUS_TAG, useUnmergedTree = true)[0]
            .performClick()
        waitFor(hasTestTag(HarvestCalculatorMetric.DAY_TAG) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Spring 2"))
        waitFor(hasTestTag(HarvestCalculatorMetric.HARVESTS_TAG) and hasContentDescription("Harvest 1: Spring 14, year 1", substring = true))
        compose.onAllNodesWithTag(com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard.MINUS_TAG, useUnmergedTree = true)[1]
            .performClick()
        compose.waitForIdle()
        compose.onNode(hasTestTag(HarvestCalculatorMetric.YEAR_TAG) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1")).assertExists()
    }

    /**
     * ASV-539 (BACKLOG 13.5.1): two taps on the Planted stepper's + inside one frame (the clock paused, both made before
     * the page redraws) step twice, Spring 1 to Spring 3: each step reads the day the model holds (iOS
     * `Stepper(value: $model.plantDay)`), not the day the stepper drew (which gave Spring 2).
     */
    @Test
    fun twoQuickTapsOnPlantedPlus_stepTwice() {
        farm()
        showCalculator()
        assertStepper(HarvestCalculatorMetric.DAY_TAG, "Spring 1")
        quickTaps(stepperButton(StardewStepperCard.PLUS_TAG, DAY_STEPPER), times = 2)
        assertStepper(HarvestCalculatorMetric.DAY_TAG, "Spring 3")
    }

    /**
     * ASV-539 (review): the ceiling. From Spring 26 (the calculator starts on the farm's day), three taps on + in one
     * frame (all drawn at 26, so + is enabled for each) read Spring 28: the second step reads the model's 27 (a drawn
     * step reads 27), and the third stays at 28, the range's top, kept inside the update.
     */
    @Test
    fun threeQuickTapsOnPlantedPlus_stopAtTheLastDay() {
        farm(day = 26)
        showCalculator()
        assertStepper(HarvestCalculatorMetric.DAY_TAG, "Spring 26")
        quickTaps(stepperButton(StardewStepperCard.PLUS_TAG, DAY_STEPPER), times = 3)
        assertStepper(HarvestCalculatorMetric.DAY_TAG, "Spring 28")
    }

    /** ASV-539 (review): the same for Year: from 97, three quick taps on + read 99 (a drawn step reads 98). */
    @Test
    fun threeQuickTapsOnYearPlus_stopAtTheLastYear() {
        farm(year = 97)
        showCalculator()
        assertStepper(HarvestCalculatorMetric.YEAR_TAG, "97")
        quickTaps(stepperButton(StardewStepperCard.PLUS_TAG, YEAR_STEPPER), times = 3)
        assertStepper(HarvestCalculatorMetric.YEAR_TAG, "99")
    }

    /**
     * ASV-539: from 3, two quick taps on How many's minus read 1 (never 2). Then from 3 again, three taps in one frame
     * (all drawn at 3, so minus is enabled for each): the third stays at 1, the range's floor, kept inside the model's
     * update.
     */
    @Test
    fun twoQuickTapsOnHowManyMinus_stepTwice() {
        farm()
        showCalculator()
        compose.onNodeWithTag(HarvestCalculatorMetric.QUANTITY_TAG).performScrollTo()
        repeat(2) { stepperButton(StardewStepperCard.PLUS_TAG, QUANTITY_STEPPER).performClick() }
        assertStepper(HarvestCalculatorMetric.QUANTITY_TAG, "3")
        quickTaps(stepperButton(StardewStepperCard.MINUS_TAG, QUANTITY_STEPPER), times = 2)
        assertStepper(HarvestCalculatorMetric.QUANTITY_TAG, "1")

        repeat(2) { stepperButton(StardewStepperCard.PLUS_TAG, QUANTITY_STEPPER).performClick() }
        assertStepper(HarvestCalculatorMetric.QUANTITY_TAG, "3")
        quickTaps(stepperButton(StardewStepperCard.MINUS_TAG, QUANTITY_STEPPER), times = 3)
        assertStepper(HarvestCalculatorMetric.QUANTITY_TAG, "1")
    }

    /**
     * ASV-539: two quick taps on Agriculturist (no frame between) end where they began, off: each flips what the model
     * holds (iOS `Toggle(isOn: $model.agriculturist)`); setting `!drawn` set on twice. A third tap turns it on (the
     * taps act).
     */
    @Test
    fun twoQuickTapsOnAgriculturist_endWhereTheyBegan() {
        farm()
        showCalculator()
        twoQuickTapsEndWhereTheyBegan(HarvestCalculatorMetric.AGRICULTURIST_TAG)
    }

    /** ASV-539: the same for Paddy near water on a paddy crop (Unmilled Rice, `(O)271`, `isPaddy` in `Crops.json`). */
    @Test
    fun twoQuickTapsOnPaddy_endWhereTheyBegan() {
        farm()
        showCalculator(itemId = UNMILLED_RICE)
        twoQuickTapsEndWhereTheyBegan(HarvestCalculatorMetric.PADDY_TAG)
    }

    /**
     * The switch tagged [tag] starts off; two quick taps leave it off, and one more tap turns it on. The drawn inputs
     * follow the model a hop later (an idle wait does not cover it), so after the taps the Planted stepper's + is
     * tapped too and the check waits until the day it set is drawn: the inputs are one value, so that frame also draws
     * the switch as the taps left it, and the switch is read in that frame.
     */
    private fun twoQuickTapsEndWhereTheyBegan(tag: String) {
        assertSwitch(tag, ToggleableState.Off)
        quickTaps(compose.onNodeWithTag(tag), times = 2)
        stepperButton(StardewStepperCard.PLUS_TAG, DAY_STEPPER).performScrollTo().performClick()
        assertStepper(HarvestCalculatorMetric.DAY_TAG, "Spring 2")
        compose.onNode(hasTestTag(tag) and SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
            .performScrollTo().assertExists()
        quickTaps(compose.onNodeWithTag(tag), times = 1)
        stepperButton(StardewStepperCard.PLUS_TAG, DAY_STEPPER).performScrollTo().performClick()
        assertStepper(HarvestCalculatorMetric.DAY_TAG, "Spring 3")
        compose.onNode(hasTestTag(tag) and SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
            .performScrollTo().assertExists()
    }

    /** The [sign] button ([StardewStepperCard.PLUS_TAG] or MINUS_TAG) of the [index]th stepper (0 Planted, 1 Year, 2 How many). */
    private fun stepperButton(sign: String, index: Int) =
        compose.onAllNodesWithTag(sign, useUnmergedTree = true)[index]

    /**
     * Taps [node] [times] times with the clock paused and no frame between the taps (all run on the UI thread in one
     * block, each through the node's click action, so every tap sees what the last frame drew), then lets frames run.
     */
    private fun quickTaps(node: SemanticsNodeInteraction, times: Int) {
        val click = checkNotNull(node.performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread { repeat(times) { click() } }
            compose.mainClock.advanceTimeByFrame()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
    }

    /**
     * Waits (up to [TIMEOUT]) until the stepper tagged [tag] reads [value], then asserts what it reads, so a failure
     * names the value drawn (e.g. "Spring 2" where "Spring 3" was due).
     */
    private fun assertStepper(tag: String, value: String) {
        val matcher = hasTestTag(tag) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)
        runCatching { waitFor(matcher) }
        assertEquals(value, compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    /** Waits until the switch tagged [tag] reads [state], then asserts it. */
    private fun assertSwitch(tag: String, state: ToggleableState) {
        val matcher = hasTestTag(tag) and SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)
        waitFor(matcher)
        compose.onNode(matcher).assertExists()
    }

    /** Artisan on persists `professionToggles/artisan = on` for the host; Tiller stays off (one write, no branch rule). */
    @Test
    fun artisanOn_persistsForTheHost_andTillerStaysOff() {
        val farmId = farm()
        showCalculator()
        compose.onNodeWithTag(HarvestCalculatorMetric.ARTISAN_TAG).performScrollTo().performClick()
        waitUntil { slots(farmId, "artisan", ProgressScope.HOST) == "on" }
        assertNull(slots(farmId, "tiller", ProgressScope.HOST))
        // The page follows the store: the Artisan switch reads on.
        waitFor(hasTestTag(HarvestCalculatorMetric.ARTISAN_TAG) and SemanticsMatcher.expectValue(
            SemanticsProperties.ToggleableState, androidx.compose.ui.state.ToggleableState.On,
        ))
        assertEquals(0, room.db.getTrackerProgressDao().allRows(farmId).count { it.completed })
    }

    /** **Add planting** shows the confirmation and stores one `plantings` row (plus the index). */
    @Test
    fun addPlanting_showsTheConfirmationAndStoresOnePlanting() {
        val farmId = farm()
        showCalculator()
        compose.onNodeWithTag(HarvestCalculatorMetric.ADD_TAG).performScrollTo().performClick()
        waitFor(hasTestTag(HarvestCalculatorMetric.CONFIRMATION_TAG))
        compose.onNodeWithText("Added 1 Cauliflower, planted Spring 1, year 1").assertExists()
        val plantings = runBlocking { PlantingsStore(store).plantings(farmId).first() }
        assertEquals(1, plantings.size)
        assertEquals("(O)190", plantings.single().cropItemId)
        val rows = room.db.getTrackerProgressDao().allRows(farmId).filter { it.domain == "plantings" }
        assertEquals(listOf("index", plantings.single().id).sorted(), rows.map { it.entityId }.sorted())
    }

    /** iOS `CropsBestUseTests.testTheSectionIsDrawnAndSeeAllActs`: Blueberry's Best use, each row read as its words. */
    @Test
    fun testTheSectionIsDrawnAndSeeAllActs() {
        farm(day = 1, season = Season.SUMMER)
        showCalculator(itemId = BLUEBERRY)
        compose.onNode(hasContentDescription(CropsText.BEST_USE_TITLE) and isHeading()).performScrollTo().assertExists()
        val model = runBlocking {
            val crop = guideData.crops().rows.single { it.itemId == BLUEBERRY }
            HarvestCalculatorModel(crop, FarmCalcCatalog.load(guideData), store, 1, FarmDate(1, Season.SUMMER, 1))
        }
        val rows = model.bestUse(model.inputs.value.bestUseQuality, HarvestProfessions())
        assertEquals(3, rows.size)
        assertEquals(rows.map { it.spoken }, spoken(HarvestCalculatorMetric.BEST_USE_ROW_TAG))
        compose.onNodeWithTag(HarvestCalculatorMetric.SEE_ALL_TAG).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("tab/Farm/machines/calculator?input=(O)258"), pushed)
    }

    /** "See all" in the shell lands on `tab/Farm/machines/calculator?input=(O)258`. */
    @Test
    fun seeAll_landsOnTheMachinesCalculatorOnTheSameTab() {
        seeAllLandsOnTheMachinesCalculator(ShellTab.Farm)
    }

    /** ASV-539 (BACKLOG 13.5.5): on the Villagers tab, "See all" lands on `tab/Villagers/machines/calculator?input=(O)258`. */
    @Test
    fun seeAll_landsOnTheMachinesCalculatorOnTheSameTab_onTheVillagersTab() {
        seeAllLandsOnTheMachinesCalculator(ShellTab.Villagers)
    }

    private fun seeAllLandsOnTheMachinesCalculator(onTab: ShellTab) {
        farm(day = 1, season = Season.SUMMER)
        showShell()
        tab(onTab).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(CropsRoutes.calculator(onTab, BLUEBERRY)) }
        waitFor(hasTestTag(HarvestCalculatorMetric.SEE_ALL_TAG))
        compose.onNodeWithTag(HarvestCalculatorMetric.SEE_ALL_TAG).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("tab/${onTab.key}/machines/calculator?input=(O)258", route())
    }

    /**
     * Review note 7 (BACKLOG 11.1.4), with ASV-413's held-clock pattern (`SprintFiveFirstFrameTest`): only the page's
     * **first composed frame** is drawn when it is read, and that frame's bar is already "Harvest calculator" with the
     * farm line (no "Crops" group title, no empty bar); then the crop's name draws below it.
     */
    @Test
    fun theFirstFrame_hasThePagesOwnTitle() {
        farm()
        val deps = deps()
        val environment = testEnvironment(farmName = MutableStateFlow("Pelican Farm"))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        HarvestCalculatorScreen(deps, ShellTab.Farm, CAULIFLOWER)
                    }
                }
            }
        }
        compose.onNode(hasContentDescription(CropsText.HARVEST_CALCULATOR_TITLE, substring = true) and isHeading())
            .assertExists()
        compose.onNode(hasContentDescription("Pelican Farm", substring = true) and isHeading()).assertExists()
        compose.onNode(hasContentDescription(CropsText.SCREEN_TITLE) and isHeading()).assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        waitFor(hasTestTag(HarvestCalculatorMetric.SCREEN_TAG))
        compose.onNode(hasText("Cauliflower") and isHeading()).assertExists()
    }

    /** An id `Crops.json` does not hold: the bar alone, no page. */
    @Test
    fun anUnknownId_showsTheBarAlone() {
        farm()
        val deps = deps()
        compose.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides testEnvironment()) {
                        HarvestCalculatorScreen(deps, ShellTab.Farm, "(O)99999")
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(HarvestCalculatorMetric.SCREEN_TAG).assertDoesNotExist()
        assertTrue(compose.onAllNodes(hasContentDescription(CropsText.HARVEST_CALCULATOR_TITLE, substring = true) and isHeading())
            .fetchSemanticsNodes().isNotEmpty())
    }

    /**
     * Co-op: the page re-keys on the farm's viewed player, and Artisan lands on the player viewed **when the write runs**
     * (`CoopPlayers.viewedPlayerId`): with Sam viewed, Artisan is Sam's and the host's stays off; the inputs carry over.
     */
    @Test
    fun coop_artisanLandsOnThePlayerViewedAtWriteTime() {
        val farmId = farm()
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        runBlocking { coop.addPlayer(farmId, PlayerRecord(id = SAM, name = "Sam")) }
        showCalculator(environment = testEnvironment(coop = coop, viewedPlayer = coop.viewedPlayer()))
        chooseSpeedGro()
        assertTrue(runBlocking { withTimeout(TIMEOUT) { coop.setViewedPlayer(farmId, SAM) } })
        compose.onNodeWithTag(HarvestCalculatorMetric.ARTISAN_TAG).performScrollTo().performClick()
        waitUntil { slots(farmId, "artisan", SAM) == "on" }
        assertNull(slots(farmId, "artisan", ProgressScope.HOST))
        // The page shows Sam's Artisan, and the fertilizer chosen before the switch is still chosen.
        waitFor(hasTestTag(HarvestCalculatorMetric.ARTISAN_TAG) and SemanticsMatcher.expectValue(
            SemanticsProperties.ToggleableState, androidx.compose.ui.state.ToggleableState.On,
        ))
        compose.onNode(hasContentDescription("Fertilizer: Speed-Gro")).assertExists()
    }

    /**
     * ASV-497 (BACKLOG 13.0.2): two quick taps on Artisan, both made before the page redraws (so both switches drew
     * off), end where they began: off → on → off on the stored row. Each tap flips the stored value under the lock
     * ([SkillsProgress.flipToggle]); with the drawn value sent (`on = !drawn`) both taps write on and the second is lost.
     * The check waits until both flips have written (two tracker writes counted) before it reads the row.
     */
    @Test
    fun twoQuickTapsOnArtisan_endWhereTheyBegan() {
        val farmId = farm()
        showCalculator()
        val click = compose.onNodeWithTag(HarvestCalculatorMetric.ARTISAN_TAG).performScrollTo()
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action
        compose.waitForIdle()
        val before = writes.get()
        compose.runOnUiThread {
            click?.invoke()
            click?.invoke()
        }
        waitUntil { writes.get() >= before + 2 }
        compose.waitForIdle()
        assertEquals("not two writes, one per tap", before + 2, writes.get())
        assertNull("the second tap was lost", slots(farmId, "artisan", ProgressScope.HOST))
        waitFor(hasTestTag(HarvestCalculatorMetric.ARTISAN_TAG) and SemanticsMatcher.expectValue(
            SemanticsProperties.ToggleableState, androidx.compose.ui.state.ToggleableState.Off,
        ))
    }

    /**
     * ASV-497: the flip's player is looked up when the write runs. A model built for the host (as the page's model is
     * before a switch reaches it), then Sam viewed: the flip lands on Sam's `professionToggles/artisan` row and the
     * host's stays off. A [SkillsProgress] built once with the model's (build-time) player would write the host's row.
     */
    @Test
    fun aFlip_landsOnThePlayerViewedAtWriteTime_notTheModelsPlayer() {
        val farmId = farm()
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        runBlocking { withTimeout(TIMEOUT) { coop.addPlayer(farmId, PlayerRecord(id = SAM, name = "Sam")) } }
        val source = HarvestCalculatorSource(
            guideData = guideData,
            store = store,
            coop = coop,
            itemId = CAULIFLOWER,
            parent = room.scope(),
            savedInputs = null,
            showMachineChains = {},
            openItem = {},
        )
        try {
            val host = cauliflowerModel(farmId)
            assertEquals(ProgressScope.HOST, host.playerId)
            assertTrue(runBlocking { withTimeout(TIMEOUT) { coop.setViewedPlayer(farmId, SAM) } })
            assertTrue(runBlocking { withTimeout(TIMEOUT) { source.flipProfession(host, ProfessionToggle.ARTISAN) } })
            assertEquals("on", slots(farmId, "artisan", SAM))
            assertNull("the flip wrote the model's (build-time) player", slots(farmId, "artisan", ProgressScope.HOST))
        } finally {
            source.close()
        }
    }

    /** The inputs survive a saved-state round trip ([HarvestCalculatorMetric.inputsSaver], A13). */
    @Test
    fun theInputs_roundTripThroughSavedState() {
        val inputs = HarvestCalculatorInputs.startingOn(FarmDate(3, Season.FALL, 2)).copy(fertilizerId = "(O)465", quantity = 12)
        val saved = with(HarvestCalculatorMetric.inputsSaver) {
            androidx.compose.runtime.saveable.SaverScope { true }.save(inputs)
        }
        assertEquals(inputs, HarvestCalculatorMetric.inputsSaver.restore(checkNotNull(saved)))
    }

    private fun cauliflowerModel(farmId: Long = 1): HarvestCalculatorModel = runBlocking {
        val crop = guideData.crops().rows.single { it.itemId == CAULIFLOWER }
        HarvestCalculatorModel(crop, FarmCalcCatalog.load(guideData), store, farmId, FarmDate(1, Season.SPRING, 1))
    }

    private fun slots(farmId: Long, toggle: String, player: String): String? =
        runBlocking { store.slots(farmId, SkillsDomains.PROFESSION_TOGGLES, toggle, player).textValue }

    private fun waitUntil(condition: () -> Boolean) {
        compose.waitUntil(TIMEOUT) { condition() }
    }

    /** Waits until a node matches [matcher] (the plural fetch: a wait never throws on a missing node). */
    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val CAULIFLOWER = "(O)190"
        const val BLUEBERRY = "(O)258"
        const val UNMILLED_RICE = "(O)271"
        const val DAY_STEPPER = 0
        const val YEAR_STEPPER = 1
        const val QUANTITY_STEPPER = 2
        const val SAM = "player-SAM"

        /** The first farm [farm] makes in a fresh database: the one the lock wait in [closeScreen] checks. */
        const val FIRST_FARM = 1L
    }
}
