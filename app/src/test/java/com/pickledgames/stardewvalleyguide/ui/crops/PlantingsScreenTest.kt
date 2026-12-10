package com.pickledgames.stardewvalleyguide.ui.crops

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crops.CropsDomains
import com.pickledgames.stardewvalleyguide.crops.CropsText
import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsModel
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.crops.PlantingsText
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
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
 * ASV-424: My plantings ([PlantingsScreen]) over the bundled tables and an in-memory Room ([RoomTestDb]). It ports iOS
 * `CropsPlanningTests.testTheListsPlantingsRowPushesMyPlantingsWithTheFarmLine` and `testAPlantingRowIsOneElementWith
 * ItsActions` (`Packages/CropsFeature/Tests/CropsFeatureTests/` at `034ccf35`), the planting row's half of
 * `testTheChipsAndThePlantingRowOpenTheirItems`, then the box, Remove (custom action, long press; no swipe, as iOS),
 * the empty rows and the first frame's title. Routes are asserted with [ShellNavigator.currentRoute].
 *
 * A wait never fetches one node inside `waitUntil` (the plural fetch); every write is awaited to its stored end state;
 * every `runBlocking` is under [withTimeout]; [closeScreen] disposes the screen, then waits for the farm's plantings
 * lock to be free, before [RoomTestDb] closes the database. The tall window (as `CropsScreenTest`) composes the Crops
 * list's last row.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h12000dp")
class PlantingsScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("plantings-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listOptions = ListDisplayOptionsStore(
        context.getSharedPreferences("plantings-screen-test-lists", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
    )
    /** Counts the store's writes (each tracker write reads the clock once), so a test can wait for a write it cannot see. */
    private val writes = AtomicInteger(0)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) {
        writes.incrementAndGet().toLong()
    }
    private val plantings = PlantingsStore(store)
    private val composer = FeedbackComposer(NoMail)
    private val environment = ShellEnvironment(guideData, store, composer, MutableStateFlow(FARM_LINE))

    private lateinit var nav: NavHostController
    private var composed by mutableStateOf(true)
    private val farms = mutableListOf<Long>()
    private val opened = mutableListOf<String>()

    /**
     * Disposes the screen, then waits for every farm's plantings lock to be free, before [RoomTestDb] closes the database
     * (A15). The wait polls on the main looper ([lockFree]): a write's coroutine resumes on the main thread to release
     * the lock, so blocking that thread on the lock would never end.
     */
    @After
    fun closeScreen() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        lockFree()
    }

    /** Waits, pumping the main looper, until no farm's plantings lock is held. */
    private fun lockFree() {
        waitUntil { farms.none { PlantingsStore.lockFor(it).isLocked } }
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** A farm on Spring 1, year 1: the current farm. */
    private fun farm(): Long = timed {
        val id = store.createFarm("Pelican", FarmType.Standard)
        store.updateContext(id) { it.copy(day = 1, season = Season.SPRING, year = 1) }
        id
    }.also { farms += it }

    /** iOS `addPlanting()` on Spring 1: one Cauliflower (or [cropItemId]), stored and awaited. */
    private fun add(farmId: Long, cropItemId: String = CAULIFLOWER): Planting {
        val planting = Planting(
            id = Planting.newId(),
            cropItemId = cropItemId,
            plantedOn = Planting.PlantedOn(FarmDate(1, Season.SPRING, 1)),
            modifiers = Planting.Modifiers(null, agriculturist = false, paddyNearWater = false),
            location = FarmLocation.OUTDOOR.raw,
            quantity = 1,
        )
        timed { plantings.add(farmId, planting) }
        return planting
    }

    private fun deps() = FarmDependencies(
        guideData = guideData,
        farmStore = store,
        feedback = composer,
        push = {},
        openItem = { opened += it },
        listDisplayOptions = listOptions,
        sprite = { SpriteResolver.resolve(context, it) },
    )

    /** My plantings alone on the Farm tab. */
    private fun showPlantings() {
        val deps = deps()
        compose.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        PlantingsScreen(deps, ShellTab.Farm)
                    }
                }
            }
        }
    }

    private fun showShell() {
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

    /** The row TalkBack stops on: the one node read "Cauliflower ×1, …". */
    private fun cauliflowerRow() = compose.onNode(hasContentDescription("Cauliflower ×1", substring = true))

    private fun customAction(name: String): () -> Boolean {
        val actions = cauliflowerRow().fetchSemanticsNode().config[SemanticsActions.CustomActions]
        return actions.first { it.label == name }.action
    }

    private fun slots(farmId: Long, id: String) = timed { store.slots(farmId, CropsDomains.PLANTINGS, id) }

    private fun indexedIds(farmId: Long): List<String> = timed { plantings.plantings(farmId).first() }.map { it.id }

    // iOS CropsPlanningTests

    /**
     * iOS `testTheListsPlantingsRowPushesMyPlantingsWithTheFarmLine`: the Crops list's "My plantings" row pushes My
     * plantings on the same tab, titled "My plantings" with the farm line; its list id and placeholder are iOS's.
     */
    @Test
    fun testTheListsPlantingsRowPushesMyPlantingsWithTheFarmLine() {
        farm()
        showShell()
        tab(ShellTab.Farm).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(CropsRoutes.crops(ShellTab.Farm)) }
        waitFor(hasTestTag(CropsListMetric.PLANTINGS_TAG))
        compose.onNodeWithTag(CropsListMetric.PLANTINGS_TAG).performScrollTo().performClick()
        waitFor(hasTestTag(PlantingsMetric.SCREEN_TAG))
        assertEquals("tab/Farm/crops/plantings", route())
        tab(ShellTab.Farm).assertExists()
        waitFor(hasContentDescription(PlantingsText.SCREEN_TITLE, substring = true) and isHeading())
        compose.onNode(hasContentDescription(FARM_LINE, substring = true) and isHeading()).assertExists()
        compose.onNodeWithText(PlantingsText.PLACEHOLDER).assertExists()
        assertEquals("crops.plantings", PlantingsModel.LIST_ID)
        // No Report: only the crop page is a ReportableScreen (LANES rule 7).
        compose.onNodeWithTag(StardewReportButtonMetric.TEST_TAG).assertDoesNotExist()
    }

    /**
     * iOS `testAPlantingRowIsOneElementWithItsActions`: one stop per planting, read "Cauliflower ×1, Ready in 12 days",
     * at least 44 dp tall, whose actions are "Mark done" and "Remove planting". Ticking writes the completed slot (the
     * row then hides under hide-completed, leaving "All done"); removing drops the index entry.
     */
    @Test
    fun testAPlantingRowIsOneElementWithItsActions() {
        val farmId = farm()
        val ticked = add(farmId)
        showPlantings()
        waitFor(hasContentDescription("Cauliflower ×1, Ready in 12 days"))
        assertEquals(1, compose.onAllNodes(hasContentDescription("Cauliflower", substring = true)).fetchSemanticsNodes().size)
        cauliflowerRow().assertHeightIsAtLeast(44.dp)
        val names = cauliflowerRow().fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertEquals(listOf(StardewComponentStrings.MARK_DONE, PlantingsText.REMOVE_ACTION), names)

        compose.runOnUiThread { customAction(StardewComponentStrings.MARK_DONE)() }
        waitUntil { slots(farmId, ticked.id).completed }
        waitFor(hasText(StardewComponentStrings.ALL_DONE))
        assertEquals("ticking is a check-off, not an edit", ticked.encode(), slots(farmId, ticked.id).textValue)

        // Show completed: the row reads "Harvested", and Remove drops its index entry.
        compose.onNodeWithText(StardewComponentStrings.ALL_DONE).performClick()
        waitFor(hasContentDescription("Cauliflower ×1, Harvested"))
        compose.runOnUiThread { customAction(PlantingsText.REMOVE_ACTION)() }
        // Remove writes the index, then clears the text: wait for the last write.
        waitUntil { slots(farmId, ticked.id).textValue == null }
        assertEquals(emptyList<String>(), indexedIds(farmId))
        assertTrue("the Harvested flag stays", slots(farmId, ticked.id).completed)
        waitFor(hasTestTag(PlantingsMetric.NONE_YET_TAG))
    }

    /** A regrowing crop's row has no box and no "Mark done": only "Remove planting". */
    @Test
    fun aRegrowingPlantingHasNoBox() {
        val farmId = farm()
        add(farmId, cropItemId = GREEN_BEAN)
        showPlantings()
        waitFor(hasContentDescription("Green Bean ×1", substring = true))
        val node = compose.onNode(hasContentDescription("Green Bean ×1", substring = true)).fetchSemanticsNode()
        assertEquals(listOf(PlantingsText.REMOVE_ACTION), node.config[SemanticsActions.CustomActions].map { it.label })
        assertFalse(node.config.contains(SemanticsProperties.StateDescription))
    }

    /** The planting row's half of iOS `testTheChipsAndThePlantingRowOpenTheirItems`: the row opens `(O)190`. */
    @Test
    fun testTheChipsAndThePlantingRowOpenTheirItems_thePlantingRow() {
        add(farm())
        showPlantings()
        waitFor(hasContentDescription("Cauliflower ×1", substring = true))
        cauliflowerRow().performClick()
        compose.waitForIdle()
        assertEquals(listOf(CAULIFLOWER), opened)
    }

    /** In the shell the row opens the crop's item page on the same tab: `tab/Today/item/(O)190`. */
    @Test
    fun aRowOpensTheCropsItemPageOnTheSameTab() {
        add(farm())
        showShell()
        tab(ShellTab.Today).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(CropsRoutes.plantings(ShellTab.Today)) }
        waitFor(hasContentDescription("Cauliflower ×1", substring = true))
        assertEquals("tab/Today/crops/plantings", route())
        cauliflowerRow().performClick()
        compose.waitForIdle()
        assertEquals("tab/Today/item/(O)190", route())
    }

    /** A long press opens the menu with "Remove planting"; choosing it drops the index entry. No confirmation (D1). */
    @Test
    fun aLongPressRemovesThePlanting() {
        val farmId = farm()
        val kept = add(farmId, cropItemId = GREEN_BEAN)
        val removed = add(farmId)
        showPlantings()
        waitFor(hasContentDescription("Cauliflower ×1", substring = true))
        compose.onNodeWithTag(PlantingsMetric.rowTag(removed.id)).performTouchInput { longClick() }
        waitFor(hasText(PlantingsText.REMOVE_ACTION))
        compose.onNodeWithText(PlantingsText.REMOVE_ACTION).performClick()
        waitUntil { indexedIds(farmId) == listOf(kept.id) }
        waitUntil { compose.onAllNodes(hasContentDescription("Cauliflower", substring = true)).fetchSemanticsNodes().isEmpty() }
        assertTrue("the long press did not open the crop", opened.isEmpty())
    }

    /**
     * ASV-541: iOS's planting row has no swipe (`PlantingsView.swift:70-73`, the accessibility action and the context
     * menu only), so a leftward swipe shows no "Remove planting" button and removes nothing: the index still lists the
     * planting and its row stays.
     */
    @Test
    fun aSwipe_showsNoRemoveButton_asIos() {
        val farmId = farm()
        val planting = add(farmId)
        showPlantings()
        waitFor(hasContentDescription("Cauliflower ×1", substring = true))
        compose.onNodeWithTag(PlantingsMetric.rowTag(planting.id)).performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasText(PlantingsText.REMOVE_ACTION)).fetchSemanticsNodes().size)
        assertEquals(listOf(planting.id), indexedIds(farmId))
        assertEquals(1, compose.onAllNodes(hasContentDescription("Cauliflower ×1", substring = true)).fetchSemanticsNodes().size)
    }

    /**
     * ASV-332's one-step rule (LANES rule 6): a loaded list with no planting draws "No plantings yet…", never its header
     * alone; one whose only planting is Harvested and hidden draws the "All done" row.
     */
    @Test
    fun aLoadedEmptyListDrawsItsEmptyRow() {
        farm()
        showPlantings()
        waitFor(hasTestTag(PlantingsMetric.NONE_YET_TAG))
        compose.onNode(hasContentDescription(PlantingsText.NONE_YET)).assertExists()
    }

    /**
     * A quick second tap acts on the first one's write (the store's fresh read under the lock), never on the row drawn:
     * two ticks sent before the row redraws end where they began. Both writes are awaited: the write count moves by two,
     * then the lock is free.
     */
    @Test
    fun twoQuickTicksEndWhereTheyBegan() {
        val farmId = farm()
        val planting = add(farmId)
        showPlantings()
        waitFor(hasContentDescription("Cauliflower ×1", substring = true))
        val before = writes.get()
        compose.runOnUiThread {
            val tick = customAction(StardewComponentStrings.MARK_DONE)
            tick()
            tick()
        }
        waitUntil { writes.get() >= before + 2 }
        lockFree()
        assertEquals(before + 2, writes.get())
        assertFalse(slots(farmId, planting.id).completed)
    }

    /**
     * Review note 4 (BACKLOG 11.1.4), with ASV-413's held-clock pattern (`SprintFiveFirstFrameTest`): only the page's
     * **first composed frame** is drawn when it is read, and that frame's bar is already "My plantings" with the farm
     * line (no "Crops" group title, no empty bar); then the rows draw below it.
     */
    @Test
    fun theFirstFrame_hasThePagesOwnTitle() {
        add(farm())
        val deps = deps()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            if (composed) {
                StardewTheme(darkTheme = false, language = "en") {
                    CompositionLocalProvider(LocalShellEnvironment provides environment) {
                        PlantingsScreen(deps, ShellTab.Farm)
                    }
                }
            }
        }
        compose.onNode(hasContentDescription(PlantingsText.SCREEN_TITLE, substring = true) and isHeading()).assertExists()
        compose.onNode(hasContentDescription(FARM_LINE, substring = true) and isHeading()).assertExists()
        compose.onNode(hasContentDescription(CropsText.SCREEN_TITLE) and isHeading()).assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        waitFor(hasContentDescription("Cauliflower ×1", substring = true))
    }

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
        const val GREEN_BEAN = "(O)188"
        const val FARM_LINE = "Pelican Farm"
    }
}
