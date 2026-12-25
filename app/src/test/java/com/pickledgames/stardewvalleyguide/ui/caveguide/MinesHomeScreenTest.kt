package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains
import com.pickledgames.stardewvalleyguide.caveguide.MinesFixtures
import com.pickledgames.stardewvalleyguide.caveguide.MinesHomeModel
import com.pickledgames.stardewvalleyguide.caveguide.MinesProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadgeMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-569: the Cave Guide root and the Mines home as drawn. Ports iOS `MinesScreenTests` (`Packages/CaveGuideFeature/
 * Tests/CaveGuideFeatureTests/MinesScreenTests.swift` at `034ccf35`): the rendered half of `:293`
 * `testANextFloorRowIsOneElementWithACustomActionPerIconAndMonster`, `:321` `testAnItemIconIsA44PointTarget` and `:359`
 * `testAMonsterNameButtonIsA44PointTarget`. iOS's "one VoiceOver stop" tests become Compose semantics tests (a merged
 * node, custom actions); `accessibilityUserInputLabels` (Voice Control) has no Android equivalent and is not ported. The
 * stepper, the elevator menu, the switch, the Shared badge and the write player are Android's rendered halves of the
 * model's `MinesHomeModelTest`; the closed banner, the loading state and the Report button's absence are LANES rules
 * 6 and 7.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class MinesHomeScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("mines-home-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private val coop by lazy { CoopPlayers(store, ActivePlayerPreference(preferences), room.scope()) }
    private var farm = 0L
    private lateinit var nav: NavHostController

    private val opened = mutableListOf<String>()
    private val shown = mutableListOf<String>()

    @Before
    fun setUp() {
        farm = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, farm).commit()
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    // Helpers

    private fun waitFor(message: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition() }
        } catch (e: Throwable) {
            fail("$message (${e::class.simpleName}: ${e.message?.take(300)})")
        }
    }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun exists(tag: String, unmerged: Boolean = false): Boolean =
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()

    private fun shows(text: String): Boolean =
        compose.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
            exists(hasContentDescription(text))

    private fun showShell(withCoop: Boolean = false) {
        val environment = liveShellEnvironment(
            guideData, store, FeedbackComposer(NoMail), room.scope(), if (withCoop) coop else null,
        )
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { StardewShell(farmName = null, navController = nav) }
            }
        }
        compose.waitForIdle()
    }

    private fun push(route: String) = compose.runOnUiThread { ShellNavigator(nav).push(route) }

    private fun openMines() {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        push(CaveGuideRoutes.mines(ShellTab.Explore))
        waitFor("the Mines home did not load") { exists(MinesHomeTags.NEXT_ELEVATOR) }
    }

    private fun storedFloor(playerId: String = ""): Int? = runBlocking {
        withTimeout(TIMEOUT) {
            room.db.getTrackerProgressDao().find(farm, CaveGuideDomains.MINES, MinesProgress.DEEPEST_FLOOR_ID, playerId)?.intValue
        }
    }

    private fun textOf(tag: String): String? = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().singleOrNull()
        ?.config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()

    /** The stepper card's value: its text "Deepest floor reached: N" is the card's own, so TalkBack reads the name and this state. */
    private fun stepperValue(): String? = compose.onAllNodes(hasTestTag(MinesHomeTags.DEEPEST_FLOOR)).fetchSemanticsNodes()
        .singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun dp(px: Int): Float = px / context.resources.displayMetrics.density

    // Rendered rows (fixture tables)

    /** A model over [MinesFixtures] at [deepest], and the first next-floors row it builds. */
    private fun fixtureModel(deepest: Int): MinesHomeModel {
        val model = MinesHomeModel(
            tables = MinesFixtures.tables(),
            store = store,
            farmId = farm,
            scope = room.scope(Dispatchers.Default),
            openItem = { opened += it },
            showMonster = { shown += it },
        )
        runBlocking {
            withTimeout(TIMEOUT) {
                model.setDeepestFloor(deepest)
                model.state.first { it.isLoaded && it.deepestFloor == deepest }
            }
        }
        return model
    }

    /**
     * The rendered half of iOS `testANextFloorRowIsOneElementWithACustomActionPerIconAndMonster`: the row is one
     * node whose description is the row's label (nothing inside it is a node of its own); its custom actions are "Open
     * Copper Ore" and "Show Normal Earth"; running "Open Copper Ore" opens `(O)378`.
     */
    @Test
    fun aNextFloorRowIsOneElementWithAnActionPerIconAndMonster() {
        val model = fixtureModel(deepest = 9)
        val row = model.state.value.upcoming.first()
        assertEquals(6, row.floor)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                MinesFloorRowView(row, sprite = { _, _ -> null }, perform = model::perform)
            }
        }
        val node = compose.onNodeWithTag(MinesFloorRowTags.floor(6))
        assertEquals("the row is one stop", 0, node.onChildren().fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodes(hasContentDescription(row.accessibilityLabel)).fetchSemanticsNodes().size)
        val config = node.fetchSemanticsNode().config
        assertEquals(row.accessibilityLabel, config.getOrNull(SemanticsProperties.ContentDescription)?.single())
        val actions = config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(listOf("Open Copper Ore", "Show Normal Earth"), actions.map { it.label }.sorted())
        compose.runOnIdle { actions.first { it.label == "Open Copper Ore" }.action() }
        assertEquals("the custom action did not open the item", listOf(MinesFixtures.COPPER), opened.toList())
        compose.runOnIdle { actions.first { it.label == "Show Normal Earth" }.action() }
        assertEquals(listOf("normal-earth"), shown.toList())
    }

    /** iOS `testAnItemIconIsA44PointTarget`: an item icon's rendered target is at least 44 × 44 dp, and a tap runs it. */
    @Test
    fun anItemIconIsA44dpTarget() {
        var taps = 0
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                MinesItemIconButton("Copper Ore", sprite = null, onClick = { taps++ }, modifier = Modifier.testTag("icon"))
            }
        }
        val size = compose.onNodeWithTag("icon").fetchSemanticsNode().size
        assertTrue("width ${dp(size.width)} dp", dp(size.width) >= 44f)
        assertTrue("height ${dp(size.height)} dp", dp(size.height) >= 44f)
        compose.onNodeWithTag("icon").performClick()
        assertEquals(1, taps)
        assertTrue(compose.onNodeWithTag("icon").fetchSemanticsNode().config.contains(SemanticsProperties.ContentDescription))
    }

    /**
     * ASV-690: an item button with no art (no sprite name, or one the export lacks) fills its square with the card
     * background, as iOS's `MinesItemIconButton`; one with art draws no square behind it.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun anItemButtonWithNoArtDrawsTheCardBackgroundSquare() {
        var card = Color.Unspecified
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                card = StardewTheme.colors.surfaceCard
                Column(Modifier.background(Color.Red)) {
                    listOf("none" to null, "unknown" to "No Such Art", "art" to "Gold").forEach { (tag, sprite) ->
                        MinesItemIconButton(tag, sprite, onClick = {}, modifier = Modifier.testTag(tag))
                    }
                }
            }
        }
        val square = card.compositeOver(Color.Red)
        // Near the corner and in the middle: the whole square is filled.
        for (tag in listOf("none", "unknown")) {
            val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            assertColor(tag, square, pixels[1, 1])
            assertColor(tag, square, pixels[pixels.width / 2, pixels.height / 2])
        }
        assertColor("art", Color.Red, compose.onNodeWithTag("art").captureToImage().toPixelMap()[1, 1])
    }

    private fun assertColor(what: String, expected: Color, actual: Color) {
        assertEquals("$what red", expected.red, actual.red, 0.01f)
        assertEquals("$what green", expected.green, actual.green, 0.01f)
        assertEquals("$what blue", expected.blue, actual.blue, 0.01f)
    }

    /**
     * iOS `testAMonsterNameButtonIsA44PointTarget`: a monster-name button alone in a floor's row is a 44 dp target of
     * its own, and its click shows the monster once.
     */
    @Test
    fun aMonsterNameButtonIsA44dpTarget() {
        val model = fixtureModel(deepest = 1)
        val monster = model.state.value.upcoming.first().monsters.first()
        var clicks = 0
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                MinesMonsterNameButton(
                    monster.name,
                    onClick = { clicks++; model.showMonster(monster.id) },
                    modifier = Modifier.testTag("monster"),
                )
            }
        }
        val size = compose.onNodeWithTag("monster").fetchSemanticsNode().size
        assertTrue("height ${dp(size.height)} dp", dp(size.height) >= 44f)
        assertTrue("width ${dp(size.width)} dp", dp(size.width) >= 44f)
        compose.onNodeWithTag("monster").performClick()
        assertEquals(1, clicks)
        assertEquals("the click shows the monster once", listOf(monster.id), shown.toList())
    }

    // The screens, through the shell over the bundled tables

    /**
     * With co-op on and the farmhand Sam viewed, the root's bar shows the Shared badge, not the switcher (every Cave
     * Guide domain is shared); the Mines home's "+" stores deepest floor 1 on `playerId ""`, the farm's own row, never
     * on Sam's.
     */
    @Test
    fun theRootCarriesTheSharedBadgeAndAWriteAfterASwitchLandsOnTheFarm() {
        val sam = runBlocking { withTimeout(TIMEOUT) { PlayerRecord.progressPlayerId(coop.addPlayer(farm, "Sam").id, farm) } }
        runBlocking {
            withTimeout(TIMEOUT) {
                val record = coop.players(farm).first().single { PlayerRecord.progressPlayerId(it.id, farm) == sam }
                coop.setViewedPlayer(farm, record.id)
                coop.viewedPlayer(farm).first { it == sam }
            }
        }
        showShell(withCoop = true)
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        push(CaveGuideRoutes.caveGuide(ShellTab.Explore))
        waitFor("no Shared badge on the root") { exists(StardewSharedBadgeMetric.TEST_TAG, unmerged = true) }
        assertTrue("the root drew the switcher", !exists(StardewPlayerSwitcherMetric.TEST_TAG, unmerged = true))
        assertTrue("the root drew a Report button", !exists(StardewReportButtonMetric.TEST_TAG, unmerged = true))

        push(CaveGuideRoutes.mines(ShellTab.Explore))
        waitFor("the Mines home did not load") { exists(MinesHomeTags.NEXT_ELEVATOR) }
        compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true).performClick()
        waitFor("the write did not land on the farm's row") { storedFloor() == 1 }
        assertNull("a write landed on the viewed player's row", storedFloor(sam))
    }

    /**
     * "+" twice from 35 (picked in "Jump to elevator") shows "Deepest floor reached: 37", "37 / 120" and "Next
     * elevator: floor 40 — 3 floors to go"; the Dangerous mode switch stores `"true"`; the bar reads "The Mines" with the
     * farm's name and carries no Report button (not a `ReportableScreen`).
     */
    @Test
    fun theStepperTheElevatorMenuAndTheSwitchWrite() {
        showShell()
        openMines()
        waitFor("no farm line") { exists(hasContentDescription("The Mines, Home Farm") and isHeading()) }
        assertTrue("a Report button", !exists(StardewReportButtonMetric.TEST_TAG))
        assertEquals("0", stepperValue())
        compose.onNode(hasContentDescription("Jump to elevator") and hasClickAction()).performClick()
        compose.onNode(hasText("Floor 35") and hasClickAction()).performClick()
        waitFor("the picker did not write 35") { storedFloor() == 35 }
        compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true).performClick()
        waitFor("the first step did not write 36") { storedFloor() == 36 }
        compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true).performClick()
        waitFor("the second step did not write 37") { storedFloor() == 37 }
        waitFor("the stepper did not follow") { stepperValue() == "37" }
        waitFor("the progress text did not follow") { shows("37 / 120") }
        waitFor("the next elevator did not follow") { shows("Next elevator: floor 40 — 3 floors to go") }
        waitFor("the new-area warning did not show") { shows("New area ahead: Frozen from floor 40") }

        compose.onNodeWithTag(MinesHomeTags.DANGEROUS_MODE).performClick()
        val dangerous = {
            runBlocking { withTimeout(TIMEOUT) { store.slots(farm, CaveGuideDomains.MINES, MinesProgress.DANGEROUS_MODE_ID).textValue } }
        }
        waitFor("the switch did not store \"true\"") { dangerous() == "true" }
        assertEquals(37, storedFloor())
    }

    /** The closed banner shows while the farm's date is before the open date (Spring 5, Year 1), as iOS's `closedBanner`. */
    @Test
    fun theClosedBannerShowsBeforeTheOpenDateAndNotAfter() {
        showShell()
        openMines()
        waitFor("no closed banner on a new farm (Spring 1, Year 1)") { exists(MinesHomeTags.CLOSED_BANNER) }
        assertEquals("The Mines open on Spring 5, Year 1", textOf(MinesHomeTags.CLOSED_BANNER))
        runBlocking { withTimeout(TIMEOUT) { store.updateContext(farm) { it.copy(day = 5) } } }
        waitFor("the banner stayed on the open date") { !exists(MinesHomeTags.CLOSED_BANNER) }
    }

    /** Tables that cannot be read draw the bar alone (LANES rule 6): no card, no rows, and nothing crashes. */
    @Test
    fun aMinesHomeWhoseTablesCannotLoadDrawsItsBarAlone() {
        val broken = GuideData(GuideDataSource { path -> throw IOException("unreadable: $path") })
        val environment = shellTestEnvironment(guideData, store)
        val deps = ExploreDependencies(
            guideData = broken,
            farmStore = store,
            push = {},
            openItem = {},
            openVillager = {},
            listDisplayOptions = ListDisplayOptionsStore(listPreferences),
            sprite = { 0 },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { MinesHomeScreen(deps, ShellTab.Explore) }
            }
        }
        waitFor("no bar") { exists(hasContentDescription("The Mines, Home Farm") and isHeading()) }
        compose.waitForIdle()
        assertTrue("a card was drawn", !exists(MinesHomeTags.NEXT_ELEVATOR) && !exists(MinesHomeTags.DEEPEST_FLOOR))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
