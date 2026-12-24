package com.pickledgames.stardewvalleyguide.ui.planner

import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.performTouchInput
import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crops.CropsDomains
import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.planner.HeldDispatcher
import com.pickledgames.stardewvalleyguide.planner.PlanText
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanRow
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanState
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmDestinations
import com.pickledgames.stardewvalleyguide.ui.farm.farmHubRowRoute
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-616: iOS `CropPlannerScreenTests.swift` at `034ccf35` (the root and the Season Plan), over a real farm, plus the
 * wiring through the planner routes. The screens are hosted through `farmDestinations` on a farm on Spring 1, Year 1.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp")
class SeasonPlanScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("season-plan-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmId = room.db.getFarmDao().insertFarm(Farm("Hazel", FarmType.Standard))
    private val isPro = MutableStateFlow(true)
    private var paywalls = 0
    private lateinit var nav: NavHostController

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    // Root

    @Test
    fun hubRowOpensCropPlanner() {
        val row = farmHubRowRoute(FarmHubRoute.CropPlanner.ordinal)
        assertEquals("tab/Farm/cropPlanner", row)
        show(start = row!!)
        waitFor(hasTestTag(CropPlannerTags.SEASON_PLAN))
        assertTrue(exists(hasContentDescription("Crop Planner", substring = true)))
        assertTrue(exists(hasContentDescription("Hazel", substring = true)))
    }

    @Test
    fun theRootShowsTwoOpeningRowsAndTheyPushTheirScreens() {
        isPro.value = false
        show()
        waitFor(hasTestTag(CropPlannerTags.SEASON_PLAN))
        // Free, as iOS: no lock on the root.
        assertTrue(!exists(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true)))
        compose.onNodeWithTag(CropPlannerTags.SEASON_PLAN).assert(
            hasContentDescription("Season Plan, Plantings, harvests and profit for one season"),
        )
        compose.onNodeWithTag(CropPlannerTags.LAYOUT).assert(
            hasContentDescription("Farm Layout, Sprinklers and scarecrows on a tile grid"),
        )
        compose.onNodeWithTag(CropPlannerTags.SEASON_PLAN).performClick()
        waitForRoute(PlannerRoutes.seasonPlan(ShellTab.Farm))
        compose.runOnUiThread { nav.popBackStack() }
        waitFor(hasTestTag(CropPlannerTags.LAYOUT))
        compose.onNodeWithTag(CropPlannerTags.LAYOUT).performClick()
        waitForRoute(PlannerRoutes.layout(ShellTab.Farm))
    }

    // Lock

    @Test
    fun aFreePlayerGetsTheLockedSeasonPlanAndUnlockProCallsThePaywall() {
        isPro.value = false
        show(start = SEASON_PLAN)
        waitFor(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true))
        assertTrue(exists(hasText(PlanText.FEATURE_NAME)))
        compose.onNodeWithTag(SeasonPlanTags.SEASON).assertDoesNotExist()
        compose.onNodeWithTag(SeasonPlanTags.COMMIT).assertDoesNotExist()
        compose.onNodeWithContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true).performClick()
        assertEquals(1, paywalls)

        isPro.value = true
        waitFor(hasTestTag(SeasonPlanTags.COMMIT))
        assertTrue(!exists(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true)))
    }

    @Test
    fun aProPlayerNeverSeesTheLockWhileTheTablesLoad() {
        val held = HeldDispatcher()
        show(
            start = SEASON_PLAN,
            guideData = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), ioDispatcher = held),
        )
        compose.waitUntil(TIMEOUT) { held.size > 0 }
        waitFor(hasContentDescription("Season Plan", substring = true))
        assertTrue(!exists(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true)))
        compose.onNodeWithTag(SeasonPlanTags.SEASON).assertDoesNotExist()
        compose.waitUntil(TIMEOUT) {
            compose.runOnUiThread { held.runAll() }
            exists(hasTestTag(SeasonPlanTags.SEASON))
        }
    }

    /** The kept model holds no opener while its screen is not composed (A22), and keeps its plan. */
    @Test
    fun theKeptModelLetsGoOfThePaywallOpenerAndKeepsThePlanWhileAPageIsOverIt() {
        show(start = SEASON_PLAN)
        addPlanting()
        val holder = compose.runOnUiThread {
            ViewModelProvider.create(nav.getBackStackEntry(SEASON_PLAN))["seasonPlan/model", SeasonPlanModelHolder::class]
        }
        assertNotNull(holder.onShowPaywall)
        compose.runOnUiThread { nav.navigate(PlannerRoutes.layout(ShellTab.Farm)) }
        compose.waitUntil(TIMEOUT) { holder.onShowPaywall == null }
        compose.runOnUiThread { nav.popBackStack() }
        waitFor(hasTestTag(SeasonPlanTags.line(0)))
        assertNotNull(holder.onShowPaywall)
    }

    // Season Plan

    @Test
    fun theSeasonPlanDrawsEveryPartAndEachLineIsOneStop() {
        show(start = SEASON_PLAN)
        waitFor(hasTestTag(SeasonPlanTags.EMPTY))
        for (tag in listOf(
            SeasonPlanTags.SEASON, SeasonPlanTags.QUALITY, SeasonPlanTags.ADD_PLANTING,
            SeasonPlanTags.TOTAL, SeasonPlanTags.COMMIT,
        )) {
            compose.onNodeWithTag(tag).assertExists()
        }
        menu(SeasonPlanTags.SEASON).assert(hasContentDescription("Season: Spring, Year 1"))
        compose.onNodeWithTag(SeasonPlanTags.CROP).assertDoesNotExist()
        assertTrue(isDisabled(SeasonPlanTags.COMMIT))

        addPlanting(count = 10)
        addPlanting()
        compose.onNodeWithTag(SeasonPlanTags.EMPTY).assertDoesNotExist()
        val line = "10 Parsnip · Planted Spring 1 · 1 harvest: Spring 5 · seed 200g · profit 150g"
        val node = compose.onNodeWithTag(SeasonPlanTags.line(0)).performScrollTo().fetchSemanticsNode()
        assertEquals(listOf(line), node.config[SemanticsProperties.ContentDescription])
        assertEquals(0, node.children.size)
        assertEquals(listOf(PlanText.REMOVE_TITLE), node.config[SemanticsActions.CustomActions].map { it.label })
        assertTrue(compose.onNodeWithTag(SeasonPlanTags.line(0)).getUnclippedBoundsInRoot().height >= 44.dp)
        // TalkBack says "Double-tap to <label>".
        assertEquals("ask to remove this planting", node.config[SemanticsActions.OnClick].label)
        compose.onNodeWithTag(SeasonPlanTags.line(1)).assertExists()
        assertTrue(!isDisabled(SeasonPlanTags.COMMIT))
        compose.onNodeWithTag(SeasonPlanTags.TOTAL).assert(hasContentDescription("Season total: ", substring = true))
        compose.onNodeWithTag(SeasonPlanTags.LATER_SEASONS).assertDoesNotExist()
        compose.onNodeWithTag(SeasonPlanTags.COMMITTED).assertDoesNotExist()
    }

    /** A menu's title says its value, so it has no state for TalkBack to say again. */
    @Test
    fun eachMenuSaysItsValueOnce() {
        show(start = SEASON_PLAN)
        waitFor(hasTestTag(SeasonPlanTags.SEASON))
        fun assertNoState(tag: String) =
            menu(tag).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        assertNoState(SeasonPlanTags.SEASON)
        assertNoState(SeasonPlanTags.QUALITY)
        openEditor()
        assertNoState(SeasonPlanTags.CROP)
        assertNoState(SeasonPlanTags.FERTILIZER)
        assertNoState(SeasonPlanTags.REPLANT)
    }

    /** No shipped season is without crops, and no screen state reaches the row, so the plan is drawn from a state. */
    @Test
    fun aSeasonWithNoCropsSaysSoInPlaceOfAddPlanting() {
        compose.setContent {
            StardewTheme(language = "en") {
                SeasonPlanContent(
                    SeasonPlanState(isLoaded = true, season = Season.WINTER),
                    SeasonPlanActions({}, {}, {}, {}, {}, {}),
                    onAddPlanting = {},
                    onAskRemove = {},
                )
            }
        }
        compose.onNodeWithTag(SeasonPlanTags.NO_CROPS).assert(hasContentDescription(PlanText.NO_CROPS_TEXT))
        compose.onNodeWithTag(SeasonPlanTags.ADD_PLANTING).assertDoesNotExist()
    }

    @Test
    fun aLineHarvestedAfterTheSeasonDrawsTheLaterSeasonNote() {
        show(start = SEASON_PLAN)
        waitFor(hasTestTag(SeasonPlanTags.SEASON))
        choose(SeasonPlanTags.SEASON, "Summer")
        openEditor()
        choose(SeasonPlanTags.CROP, "Corn")
        compose.onNodeWithTag(SeasonPlanTags.ADD).performScrollTo().performClick()
        waitFor(hasTestTag(SeasonPlanTags.LATER_SEASONS))
        compose.onNodeWithTag(SeasonPlanTags.LATER_SEASONS)
            .assert(hasContentDescription("Corn", substring = true))
            .assert(hasContentDescription("Fall", substring = true))
    }

    /**
     * Process death with "Remove …?" open: the question is saved, the plan is not. The plan here is a plain value, so
     * each restore composes what it holds then.
     */
    @Test
    fun aQuestionRestoredOverAnEmptyPlanIsNotAskedOfTheNextLine() {
        val oneLine = SeasonPlanState(isLoaded = true, rows = listOf(SeasonPlanRow(0, "1 Parsnip", "", 0, 0, 0)))
        var plan = oneLine
        val restore = StateRestorationTester(compose)
        restore.setContent {
            StardewTheme(language = "en") {
                SeasonPlanBody(plan, emptyList(), SeasonPlanActions({}, {}, {}, {}, {}, {}))
            }
        }
        compose.onNodeWithTag(SeasonPlanTags.line(0)).performClick()
        compose.onNodeWithTag(SeasonPlanTags.REMOVE_PROMPT).assertExists()
        // While its line is there, the question comes back with the restore.
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag(SeasonPlanTags.REMOVE_PROMPT).assertExists()
        plan = SeasonPlanState(isLoaded = true)
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag(SeasonPlanTags.EMPTY).assertExists()
        // The next line added takes the place of the one asked about.
        plan = oneLine
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag(SeasonPlanTags.line(0)).assertExists()
        compose.onNodeWithTag(SeasonPlanTags.REMOVE_PROMPT).assertDoesNotExist()
    }

    @Test
    fun theEditorDrawsEveryControlAndAddsTheLine() {
        show(start = SEASON_PLAN)
        openEditor()
        for (tag in listOf(
            SeasonPlanTags.CROP, SeasonPlanTags.COUNT, SeasonPlanTags.DAY, SeasonPlanTags.FERTILIZER,
            SeasonPlanTags.REPLANT, SeasonPlanTags.REPLANT_NOTE, SeasonPlanTags.ADD, SeasonPlanTags.CANCEL,
        )) {
            compose.onNodeWithTag(tag).assertExists()
        }
        menu(SeasonPlanTags.CROP).assert(hasContentDescription("Crop: Parsnip"))
        menu(SeasonPlanTags.FERTILIZER).assert(hasContentDescription("Fertilizer: None"))
        menu(SeasonPlanTags.REPLANT).assert(hasContentDescription("Re-plant: No"))
        assertEquals("1", state(SeasonPlanTags.COUNT))
        assertEquals("Spring 1", state(SeasonPlanTags.DAY))
        step(SeasonPlanTags.COUNT, "Increase")
        step(SeasonPlanTags.DAY, "Increase")
        assertEquals("2", state(SeasonPlanTags.COUNT))
        assertEquals("Spring 2", state(SeasonPlanTags.DAY))
        choose(SeasonPlanTags.CROP, "Potato")
        choose(SeasonPlanTags.REPLANT, PlanText.REPLANT_AFTER_HARVEST)

        // Cancel closes and adds nothing.
        compose.onNodeWithTag(SeasonPlanTags.CANCEL).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { !exists(hasTestTag(SeasonPlanTags.CROP)) }
        compose.onNodeWithTag(SeasonPlanTags.EMPTY).assertExists()

        // The draft is kept; "Add to plan" adds it and closes.
        openEditor()
        assertEquals("2", state(SeasonPlanTags.COUNT))
        choose(SeasonPlanTags.FERTILIZER, "Speed-Gro")
        compose.onNodeWithTag(SeasonPlanTags.ADD).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { !exists(hasTestTag(SeasonPlanTags.CROP)) }
        compose.onNodeWithTag(SeasonPlanTags.line(0))
            .assert(hasContentDescription("2 Potato · Planted Spring 2", substring = true))
        compose.onNodeWithTag(SeasonPlanTags.line(0)).assert(hasContentDescription("re-planted", substring = true))
    }

    /** ASV-693 18.1.11: holding "+" steps again and again, as iOS's stepper does; a tap steps once. */
    @Test
    fun holdingPlusRepeatsAndATapStepsOnce() {
        show(start = SEASON_PLAN)
        openEditor()
        val plus = compose.onNode(
            hasTestTag(StardewStepperCard.PLUS_TAG) and hasAnyAncestor(hasTestTag(SeasonPlanTags.COUNT)),
            useUnmergedTree = true,
        )
        plus.performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("2", state(SeasonPlanTags.COUNT))

        compose.mainClock.autoAdvance = false
        plus.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(2_000)
        plus.performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        // The line-up is computed off the main thread, so the value is waited for.
        compose.waitUntil(TIMEOUT) { state(SeasonPlanTags.COUNT).toInt() > 3 }
    }

    /** Two taps before a redraw both count, and neither passes the ends. */
    @Test
    fun quickTapsOnAStepperEachStepFromTheLatestValue() {
        show(start = SEASON_PLAN)
        openEditor()
        val up = stepAction(SeasonPlanTags.COUNT, "Increase")
        compose.runOnUiThread {
            up()
            up()
        }
        compose.waitForIdle()
        assertEquals("3", state(SeasonPlanTags.COUNT))
        val down = stepAction(SeasonPlanTags.COUNT, "Decrease")
        compose.runOnUiThread { repeat(5) { down() } }
        compose.waitForIdle()
        assertEquals("1", state(SeasonPlanTags.COUNT))
        val day = stepAction(SeasonPlanTags.DAY, "Increase")
        compose.runOnUiThread { repeat(40) { day() } }
        compose.waitForIdle()
        assertEquals("Spring 28", state(SeasonPlanTags.DAY))
    }

    @Test
    fun theSeasonAndSellQualityMenusActOnThePlan() {
        show(start = SEASON_PLAN)
        addPlanting()
        val base = description(SeasonPlanTags.TOTAL)
        choose(SeasonPlanTags.QUALITY, "Iridium")
        assertNotEquals(base, description(SeasonPlanTags.TOTAL))
        choose(SeasonPlanTags.SEASON, "Summer")
        menu(SeasonPlanTags.SEASON).assert(hasContentDescription("Season: Summer, Year 1"))
        compose.onNodeWithTag(SeasonPlanTags.EMPTY).assertExists()
        choose(SeasonPlanTags.SEASON, "Spring")
        menu(SeasonPlanTags.SEASON).assert(hasContentDescription("Season: Spring, Year 1"))
    }

    @Test
    fun aTapAsksBeforeRemovingAndTheRemoveActionDoesNot() {
        show(start = SEASON_PLAN)
        addPlanting()
        compose.onNodeWithTag(SeasonPlanTags.line(0)).performScrollTo().performClick()
        compose.onNodeWithText("Remove 1 Parsnip?").assertExists()
        compose.onNodeWithText(PlanText.CANCEL_TITLE).performClick()
        compose.onNodeWithTag(SeasonPlanTags.REMOVE_PROMPT).assertDoesNotExist()
        compose.onNodeWithTag(SeasonPlanTags.line(0)).assertExists()

        compose.onNodeWithTag(SeasonPlanTags.line(0)).performClick()
        compose.onNodeWithText(PlanText.REMOVE_TITLE).performClick()
        compose.onNodeWithTag(SeasonPlanTags.line(0)).assertDoesNotExist()
        compose.onNodeWithTag(SeasonPlanTags.EMPTY).assertExists()

        addPlanting()
        val remove = config(SeasonPlanTags.line(0))[SemanticsActions.CustomActions].single()
        compose.runOnUiThread { remove.action() }
        compose.waitUntil(TIMEOUT) { !exists(hasTestTag(SeasonPlanTags.line(0))) }
        compose.onNodeWithTag(SeasonPlanTags.REMOVE_PROMPT).assertDoesNotExist()
    }

    // Commit

    @Test
    fun commitFromTheScreenWritesPlantingsAndNeverChecksOff() {
        show(start = SEASON_PLAN)
        addPlanting(count = 3)
        compose.onNodeWithTag(SeasonPlanTags.COMMIT).performScrollTo().performClick()
        waitFor(hasTestTag(SeasonPlanTags.COMMITTED))
        compose.onNodeWithTag(SeasonPlanTags.COMMITTED)
            .assert(hasContentDescription("Added 1 planting to My plantings."))
        val planting = stored().single()
        assertEquals("(O)24" to 3, planting.cropItemId to planting.quantity)
        assertTrue(runBlocking { store.completedIds(farmId, CropsDomains.PLANTINGS).first() }.isEmpty())
        assertTrue(isDisabled(SeasonPlanTags.COMMIT))
        settle()
    }

    /** A13: Back while the write is held still writes every planting of the line. */
    @Test
    fun backDuringAHeldCommitStillWritesEverything() {
        show()
        waitFor(hasTestTag(CropPlannerTags.SEASON_PLAN))
        compose.onNodeWithTag(CropPlannerTags.SEASON_PLAN).performClick()
        addPlanting(replant = true)
        compose.onNodeWithTag(SeasonPlanTags.COMMIT).performScrollTo()
        compose.waitForIdle()
        val release = CountDownLatch(1)
        room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
        try {
            compose.onNodeWithTag(SeasonPlanTags.COMMIT).performClick()
            compose.runOnUiThread { nav.popBackStack() }
            compose.waitUntil(TIMEOUT) { !exists(hasTestTag(SeasonPlanTags.COMMIT)) }
        } finally {
            release.countDown()
        }
        // Parsnips replanted from Spring 1: six plantings.
        compose.waitUntil(TIMEOUT) { stored().size == 6 }
        settle()
        assertEquals(6, stored().size)
    }

    // Farm switch and restoration

    @Test
    fun anotherFarmClosesTheOpenEditor() = farmSwitchCloses(SeasonPlanTags.CROP) { openEditor() }

    @Test
    fun anotherFarmClosesTheRemoveQuestion() {
        farmSwitchCloses(SeasonPlanTags.REMOVE_PROMPT) {
            addPlanting()
            compose.onNodeWithTag(SeasonPlanTags.line(0)).performScrollTo().performClick()
        }
        // A new line in the same place is not asked about: the question was dropped, not just hidden.
        addPlanting()
        compose.onNodeWithTag(SeasonPlanTags.line(0)).assertExists()
        compose.onNodeWithTag(SeasonPlanTags.REMOVE_PROMPT).assertDoesNotExist()
    }

    private fun farmSwitchCloses(tag: String, open: () -> Unit) {
        val other = runBlocking { store.createFarm("Second", FarmType.Standard) }
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmId).commit()
        show(start = SEASON_PLAN)
        waitFor(hasTestTag(SeasonPlanTags.COMMIT))
        open()
        compose.onNodeWithTag(tag).assertExists()
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, other).commit()
        compose.waitUntil(TIMEOUT) { !exists(hasTestTag(tag)) }
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmId).commit()
        compose.waitForIdle()
        waitFor(hasTestTag(SeasonPlanTags.COMMIT))
        compose.onNodeWithTag(tag).assertDoesNotExist()
    }

    @Test
    fun theOpenDraftSurvivesRestoration() {
        val restore = StateRestorationTester(compose)
        show(start = SEASON_PLAN, setContent = restore::setContent)
        openEditor()
        step(SeasonPlanTags.COUNT, "Increase")
        restore.emulateSavedInstanceStateRestore()
        waitFor(hasTestTag(SeasonPlanTags.COUNT))
        assertEquals("2", state(SeasonPlanTags.COUNT))
    }

    // Helpers

    private fun openEditor() {
        waitFor(hasTestTag(SeasonPlanTags.ADD_PLANTING))
        compose.onNodeWithTag(SeasonPlanTags.ADD_PLANTING).performScrollTo().performClick()
        waitFor(hasTestTag(SeasonPlanTags.CROP))
    }

    private fun addPlanting(count: Int = 1, replant: Boolean = false) {
        openEditor()
        var current = state(SeasonPlanTags.COUNT).toInt()
        while (current != count) {
            step(SeasonPlanTags.COUNT, if (current < count) "Increase" else "Decrease")
            current += if (current < count) 1 else -1
        }
        if (replant) choose(SeasonPlanTags.REPLANT, PlanText.REPLANT_AFTER_HARVEST)
        compose.onNodeWithTag(SeasonPlanTags.ADD).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { !exists(hasTestTag(SeasonPlanTags.ADD)) }
    }

    private fun choose(tag: String, option: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        waitFor(hasText(option))
        compose.onNodeWithText(option).performClick()
        compose.waitForIdle()
    }

    private fun stepAction(tag: String, label: String): () -> Boolean =
        config(tag)[SemanticsActions.CustomActions].single { it.label == label }.action

    private fun step(tag: String, label: String) {
        val action = stepAction(tag, label)
        compose.runOnUiThread { action() }
        compose.waitForIdle()
    }

    private fun config(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().config

    private fun state(tag: String): String = config(tag)[SemanticsProperties.StateDescription]

    private fun description(tag: String) = config(tag)[SemanticsProperties.ContentDescription]

    private fun isDisabled(tag: String) = config(tag).contains(SemanticsProperties.Disabled)

    /** A menu button's one stop: the tag is on the box around it. */
    private fun menu(tag: String) = compose.onNode(hasParent(hasTestTag(tag)))

    private fun stored(): List<Planting> =
        runBlocking { withTimeout(TIMEOUT) { PlantingsStore(store).plantings(farmId).first() } }

    /** Lets a commit that outlived its screen finish and let go of its lock (RoomTestDb's lock check). */
    private fun settle() = repeat(SETTLE_PASSES) {
        val drained = CountDownLatch(1)
        room.db.queryExecutor.execute { drained.countDown() }
        assertTrue(drained.await(20, TimeUnit.SECONDS))
        compose.waitForIdle()
    }

    private fun show(
        start: String = PlannerRoutes.cropPlanner(ShellTab.Farm),
        guideData: GuideData = GuideDataTestFiles.guideData(),
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent,
    ) {
        val environment: ShellEnvironment =
            liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope())
        setContent {
            StardewTheme(language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    nav = rememberNavController()
                    val deps = FarmDependencies(
                        guideData = guideData,
                        farmStore = store,
                        push = { nav.navigate(it) },
                        openItem = {},
                        listDisplayOptions = ListDisplayOptionsStore(preferences),
                        sprite = { SpriteResolver.resolve(context, it) },
                        isPro = isPro,
                        onShowPaywall = { paywalls++ },
                    )
                    NavHost(nav, startDestination = start) {
                        farmDestinations(ShellTab.Farm) { deps }
                    }
                }
            }
        }
    }

    private fun exists(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) { exists(matcher) }

    private fun waitForRoute(route: String) =
        compose.waitUntil(TIMEOUT) { nav.currentBackStackEntry?.destination?.route == route }

    private companion object {
        const val TIMEOUT = 20_000L
        const val SETTLE_PASSES = 10
        val SEASON_PLAN = PlannerRoutes.seasonPlan(ShellTab.Farm)
    }
}
