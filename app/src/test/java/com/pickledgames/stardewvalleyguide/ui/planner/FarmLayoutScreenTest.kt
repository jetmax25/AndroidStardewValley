package com.pickledgames.stardewvalleyguide.ui.planner

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.planner.CoverageTool
import com.pickledgames.stardewvalleyguide.planner.CropGridItem
import com.pickledgames.stardewvalleyguide.planner.CropGridRecord
import com.pickledgames.stardewvalleyguide.planner.CropGridStore
import com.pickledgames.stardewvalleyguide.planner.FarmLayoutState
import com.pickledgames.stardewvalleyguide.planner.GridPoint
import com.pickledgames.stardewvalleyguide.planner.LayoutText
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.farmDestinations
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** ASV-617: the Farm Layout over a real farm, hosted through `farmDestinations` at its route on the Farm tab. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h2000dp")
class FarmLayoutScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("farm-layout-screen-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val grid = CropGridStore(store)
    private val guideData = GuideDataTestFiles.guideData()
    private val farmId = room.db.getFarmDao().insertFarm(Farm("Hazel", FarmType.Standard))
    private val isPro = MutableStateFlow(true)
    private var paywalls = 0
    private lateinit var nav: NavHostController

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    @Test
    fun theScreenIsTitledFarmLayoutAndSaysNothingIsPlaced() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.EMPTY))
        compose.onNodeWithContentDescription("Farm Layout", substring = true).assertExists()
        compose.onNodeWithContentDescription("Hazel", substring = true).assertExists()
        compose.onNodeWithContentDescription("0 tiles watered, 0 protected").assertExists()
        compose.onNodeWithTag(FarmLayoutTags.CLEAR).assertDoesNotExist()
    }

    @Test
    fun tappingATilePlacesAndTappingAgainRemoves() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        for (point in listOf(GridPoint(14, 14), GridPoint(0, 0), GridPoint(7, 2))) {
            tapTile(point, 15, 15)
            waitFor(hasTestTag(FarmLayoutTags.item(point)))
            assertEquals(listOf(point), placed())
            tapTile(point, 15, 15)
            waitFor(hasTestTag(FarmLayoutTags.EMPTY))
            assertEquals(emptyList<GridPoint>(), placed())
        }
    }

    @Test
    fun aGridThatIsNotSquareMapsTouchesByItsOwnSides() {
        seed(CropGridRecord(10, 5, emptyList()))
        show()
        waitFor(hasContentDescription(LayoutText.GRID_LABEL))
        tapTile(GridPoint(9, 4), 10, 5)
        waitFor(hasTestTag(FarmLayoutTags.item(GridPoint(9, 4))))
        assertEquals(listOf(GridPoint(9, 4)), placed())
    }

    @Test
    @Config(qualifiers = "w410dp-h640dp")
    fun aScrollPlacesNothing() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        val before = gridTop()
        compose.onNodeWithTag(FarmLayoutTags.GRID).performTouchInput {
            swipeUp(startY = height * 0.4f, endY = height * 0.05f)
        }
        compose.waitForIdle()
        assertTrue("the page did not scroll", gridTop() < before)
        settle()
        assertEquals(emptyList<GridPoint>(), placed())
        assertNull(runBlocking { grid.load(farmId) })
    }

    /** A swipe across the grid never scrolls the page, so it must not end as a tap where the finger lifts. */
    @Test
    fun aSidewaysSwipePlacesNothing() {
        // The tool sits where the leftward swipe lifts; the rightward one lifts on an empty tile.
        val seeded = CropGridRecord(15, 15, listOf(item(CoverageTool.SPRINKLER, 2, 7)))
        seed(seeded)
        show()
        waitFor(hasTestTag(FarmLayoutTags.item(GridPoint(2, 7))))
        compose.onNodeWithTag(FarmLayoutTags.GRID).performTouchInput {
            swipeRight(startX = width * 0.2f, endX = width * 0.8f)
        }
        compose.onNodeWithTag(FarmLayoutTags.GRID).performTouchInput {
            swipeLeft(startX = width * 0.8f, endX = width * 2.5f / 15)
        }
        compose.waitForIdle()
        settle()
        assertEquals(seeded, stored())
    }

    @Test
    fun aTwoFingerGesturePlacesNothing() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        // Neither finger moves: the second one alone drops the gesture, whichever lifts first.
        for (firstUp in listOf(0, 1)) {
            compose.onNodeWithTag(FarmLayoutTags.GRID).performTouchInput {
                down(0, Offset(width * 0.3f, height * 0.3f))
                down(1, Offset(width * 0.7f, height * 0.7f))
                up(firstUp)
                up(1 - firstUp)
            }
        }
        compose.waitForIdle()
        settle()
        assertNull(runBlocking { grid.load(farmId) })
    }

    /** The system takes the gesture (a notification shade, an edge swipe): the finger never lifted. */
    @Test
    fun aCancelledGesturePlacesNothing() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        compose.onNodeWithTag(FarmLayoutTags.GRID).performTouchInput {
            down(center)
            cancel()
        }
        compose.waitForIdle()
        settle()
        assertNull(runBlocking { grid.load(farmId) })
    }

    /** A finger is never quite still: a move within the touch slop is still a tap. */
    @Test
    fun aTapThatWobblesStillPlaces() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        compose.onNodeWithTag(FarmLayoutTags.GRID).performTouchInput {
            down(Offset(width * 0.5f, height * 0.5f))
            moveBy(Offset(viewConfiguration.touchSlop / 2, 0f))
            up()
        }
        waitFor(hasTestTag(FarmLayoutTags.item(GridPoint(7, 7))))
        assertEquals(listOf(GridPoint(7, 7)), placed())
    }

    @Test
    fun oneGridNodePlusOneRowPerItem() {
        seed(CropGridRecord(15, 15, listOf(item(CoverageTool.IRIDIUM_SPRINKLER, 2, 2), item(CoverageTool.SCARECROW, 9, 9))))
        show()
        waitFor(hasTestTag(FarmLayoutTags.item(GridPoint(2, 2))))
        compose.onNodeWithTag(FarmLayoutTags.item(GridPoint(9, 9))).assertExists()
        compose.onNodeWithContentDescription("Iridium Sprinkler, waters 24 tiles, Column 3, row 3").assertExists()
        val gridNode = compose.onNodeWithTag(FarmLayoutTags.GRID).fetchSemanticsNode()
        assertEquals(0, gridNode.children.size)
        assertEquals("15 by 15", gridNode.config[SemanticsProperties.StateDescription])
        assertEquals(FarmLayoutStrings.PLACE_ON_TILE, gridNode.config[SemanticsActions.OnClick].label)
        val nodes = count(compose.onRoot().fetchSemanticsNode())
        assertTrue("$nodes nodes", nodes < 40)
    }

    @Test
    fun talkBackCanPlaceAndRemove() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        custom(hasTestTag(FarmLayoutTags.GRID), FarmLayoutStrings.PLACE_ON_TILE)
        custom(hasTestTag(FarmLayoutTags.COLUMN), "Increase")
        custom(hasTestTag(FarmLayoutTags.COLUMN), "Increase")
        custom(hasTestTag(FarmLayoutTags.ROW), "Increase")
        compose.onNodeWithTag(FarmLayoutTags.CONFIRM).performClick()
        val point = GridPoint(2, 1)
        waitFor(hasTestTag(FarmLayoutTags.item(point)))
        compose.onNodeWithTag(FarmLayoutTags.PROMPT).assertDoesNotExist()
        assertEquals(listOf(point), placed())

        // Reopened, the dialog is still on that column and row.
        custom(hasTestTag(FarmLayoutTags.GRID), FarmLayoutStrings.PLACE_ON_TILE)
        for ((tag, value) in listOf(FarmLayoutTags.COLUMN to "3", FarmLayoutTags.ROW to "2")) {
            compose.onNodeWithTag(tag).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value))
        }
        compose.onNodeWithText(FarmLayoutStrings.CANCEL).performClick()

        custom(hasTestTag(FarmLayoutTags.item(point)), LayoutText.REMOVE_TITLE)
        waitFor(hasTestTag(FarmLayoutTags.EMPTY))
        assertEquals(emptyList<GridPoint>(), placed())
    }

    /** "Place" on a tile that holds a tool would remove it (a tap does), so it is disabled. */
    @Test
    fun placeIsDisabledOnATakenTileAndTheClickOpensTheDialog() {
        seed(CropGridRecord(15, 15, listOf(item(CoverageTool.SPRINKLER, 0, 0))))
        show()
        waitFor(hasTestTag(FarmLayoutTags.item(GridPoint(0, 0))))
        val click = compose.onNodeWithTag(FarmLayoutTags.GRID).fetchSemanticsNode().config[SemanticsActions.OnClick]
        compose.runOnUiThread { click.action?.invoke() }
        compose.onNodeWithTag(FarmLayoutTags.CONFIRM).assertIsNotEnabled()
        compose.onNodeWithText(FarmLayoutStrings.TAKEN).assertExists()
    }

    @Test
    fun theSteppersResizeAndTheMenuChoosesTheTool() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        custom(hasTestTag(FarmLayoutTags.WIDTH), "Increase")
        custom(hasTestTag(FarmLayoutTags.HEIGHT), "Decrease")
        waitFor(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "16 by 14"))
        compose.onNodeWithTag(FarmLayoutTags.TOOL).performClick()
        compose.onNode(hasText("Scarecrow") and hasClickAction()).performClick()
        tapTile(GridPoint(8, 8), 16, 14)
        waitFor(hasTestTag(FarmLayoutTags.item(GridPoint(8, 8))))
        val stored = stored()
        assertEquals(16 to 14, stored.width to stored.height)
        assertEquals("scarecrow", stored.items.single().kind)
    }

    /** The tool menu's title says its value, so it has no state for TalkBack to say again. */
    @Test
    fun theToolMenuSaysItsValueOnce() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        compose.onNode(hasParent(hasTestTag(FarmLayoutTags.TOOL)))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
            .assert(hasContentDescription("${LayoutText.TOOL_TITLE}: ", substring = true))
    }

    @Test
    fun clearLayoutAsksFirst() {
        seed(CropGridRecord(15, 15, listOf(item(CoverageTool.SPRINKLER, 3, 3))))
        show()
        waitFor(hasTestTag(FarmLayoutTags.CLEAR))
        compose.onNodeWithTag(FarmLayoutTags.CLEAR).performClick()
        compose.onNodeWithText("Clear layout?").assertExists()
        compose.onNodeWithText(FarmLayoutStrings.CANCEL).performClick()
        compose.onNodeWithTag(FarmLayoutTags.PROMPT).assertDoesNotExist()
        settle()
        assertEquals(listOf(GridPoint(3, 3)), placed())

        compose.onNodeWithTag(FarmLayoutTags.CLEAR).performClick()
        compose.onNodeWithTag(FarmLayoutTags.CONFIRM).performClick()
        waitFor(hasTestTag(FarmLayoutTags.EMPTY))
        assertEquals(emptyList<GridPoint>(), placed())
    }

    /** The other farm arrives already read, so the screen never leaves: each dialog still closes, for good. */
    @Test
    fun aFarmSwitchClosesAnOpenDialog() {
        val first = FarmLayoutState(
            isLoaded = true,
            farmId = 1,
            placements = mapOf(GridPoint(3, 3) to CoverageTool.SPRINKLER),
        )
        val state = mutableStateOf(first)
        compose.setContent {
            StardewTheme(language = "en") {
                FarmLayoutContent(true, state.value, "Hazel", NO_ACTIONS)
            }
        }
        val openers = listOf(
            { compose.onNodeWithTag(FarmLayoutTags.CLEAR).performClick(); Unit },
            { custom(hasTestTag(FarmLayoutTags.GRID), FarmLayoutStrings.PLACE_ON_TILE) },
        )
        for (open in openers) {
            open()
            compose.onNodeWithTag(FarmLayoutTags.PROMPT).assertExists()
            state.value = first.copy(farmId = 2)
            compose.waitForIdle()
            compose.onNodeWithTag(FarmLayoutTags.PROMPT).assertDoesNotExist()
            state.value = first
            compose.waitForIdle()
            compose.onNodeWithTag(FarmLayoutTags.PROMPT).assertDoesNotExist()
        }
    }

    @Test
    fun anUnreadLayoutIsNotDrawnAsEmpty() {
        val release = CountDownLatch(1)
        // Built first: the shell's farm line is read at once, on the thread held next.
        val environment = environment()
        try {
            room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
            show(environment)
            compose.waitForIdle()
            compose.onNodeWithTag(FarmLayoutTags.EMPTY).assertDoesNotExist()
            compose.onNodeWithTag(FarmLayoutTags.GRID).assertDoesNotExist()
        } finally {
            release.countDown()
        }
        waitFor(hasTestTag(FarmLayoutTags.EMPTY))
    }

    /** A large layout's recount trails its placements: no old total, and no "Nothing placed yet.". */
    @Test
    fun whileCountingNoTotalIsShownAndTheRowsFollowThePlacements() {
        val state = FarmLayoutState(
            isLoaded = true,
            farmId = farmId,
            placements = mapOf(GridPoint(1, 1) to CoverageTool.DELUXE_SCARECROW),
            isCounting = true,
        )
        compose.setContent {
            StardewTheme(language = "en") {
                FarmLayoutContent(true, state, "Hazel", NO_ACTIONS)
            }
        }
        compose.onNodeWithContentDescription(FarmLayoutStrings.COUNTING).assertExists()
        compose.onNodeWithContentDescription("0 tiles watered, 0 protected").assertDoesNotExist()
        compose.onNodeWithContentDescription("Deluxe Scarecrow, Column 2, row 2").assertExists()
        compose.onNodeWithTag(FarmLayoutTags.EMPTY).assertDoesNotExist()
        compose.onNodeWithTag(FarmLayoutTags.CLEAR).assertExists()
    }

    @Test
    fun freePlayerSeesTheLockAndUnlockOpensThePaywall() {
        isPro.value = false
        show()
        waitFor(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true))
        compose.onNodeWithText(LayoutText.SCREEN_TITLE).assertExists()
        compose.onNodeWithTag(FarmLayoutTags.GRID).assertDoesNotExist()
        compose.onNodeWithContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true).performClick()
        assertEquals(1, paywalls)
        isPro.value = true
        waitFor(hasTestTag(FarmLayoutTags.GRID))
    }

    /** DECISIONS A22: the entry's holder keeps no opener while the screen is not composed. */
    @Test
    fun aHiddenScreensHolderKeepsNoNavigator() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        val entry = compose.runOnUiThread { nav.getBackStackEntry(PlannerRoutes.layout(ShellTab.Farm)) }
        val holder = compose.runOnUiThread {
            ViewModelProvider.create(entry)["farmLayout", FarmLayoutScreenHolder::class]
        }
        assertNotNull(holder.onShowPaywall)
        compose.runOnUiThread { nav.navigate(HOME) }
        compose.waitUntil(TIMEOUT) { holder.onShowPaywall == null }
    }

    @Test
    fun editsNeverCheckOff() {
        val writes = CopyOnWriteArrayList<FarmWrite>()
        room.scope().launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) { store.writes.collect { writes += it } }
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        tapTile(GridPoint(1, 1), 15, 15)
        waitFor(hasTestTag(FarmLayoutTags.item(GridPoint(1, 1))))
        tapTile(GridPoint(1, 1), 15, 15)
        waitFor(hasTestTag(FarmLayoutTags.EMPTY))
        tapTile(GridPoint(2, 2), 15, 15)
        custom(hasTestTag(FarmLayoutTags.WIDTH), "Decrease")
        waitFor(hasTestTag(FarmLayoutTags.CLEAR))
        compose.onNodeWithTag(FarmLayoutTags.CLEAR).performClick()
        compose.onNodeWithTag(FarmLayoutTags.CONFIRM).performClick()
        waitFor(hasTestTag(FarmLayoutTags.EMPTY))
        compose.waitUntil(TIMEOUT) { stored().let { it.width == 14 && it.items.isEmpty() } }
        settle()
        assertEquals(emptyList<FarmWrite>(), writes.toList())
    }

    /** The entry is popped, its ViewModel cleared, while Room is still busy: the tap is stored all the same. */
    @Test
    fun leavingAtOnceLosesNothing() {
        show()
        waitFor(hasTestTag(FarmLayoutTags.GRID))
        val release = CountDownLatch(1)
        try {
            room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
            tapTile(GridPoint(4, 4), 15, 15)
            compose.runOnUiThread { nav.popBackStack() }
            compose.waitUntil(TIMEOUT) { !exists(hasTestTag(FarmLayoutTags.GRID)) }
            compose.waitForIdle()
        } finally {
            release.countDown()
        }
        settle()
        assertEquals(listOf(GridPoint(4, 4)), placed())
    }

    private fun environment() = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope())

    private fun show(environment: ShellEnvironment = environment()) {
        val deps = FarmDependencies(
            guideData = guideData,
            farmStore = store,
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            isPro = isPro,
            onShowPaywall = { paywalls++ },
        )
        compose.setContent {
            StardewTheme(language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    nav = rememberNavController()
                    NavHost(nav, startDestination = HOME) {
                        composable(HOME) {}
                        farmDestinations(ShellTab.Farm) { deps }
                    }
                }
            }
        }
        compose.runOnUiThread { nav.navigate(PlannerRoutes.layout(ShellTab.Farm)) }
    }

    private fun tapTile(point: GridPoint, width: Int, height: Int) {
        compose.onNodeWithTag(FarmLayoutTags.GRID).performTouchInput {
            // The corner tiles are touched just inside the grid's own corners.
            val sideX = this.width.toFloat() / width
            val sideY = this.height.toFloat() / height
            fun at(index: Int, count: Int, side: Float) = when (index) {
                0 -> 2f
                count - 1 -> index * side + side - 2f
                else -> (index + 0.5f) * side
            }
            click(Offset(at(point.x, width, sideX), at(point.y, height, sideY)))
        }
    }

    private fun gridTop(): Float =
        compose.onNodeWithTag(FarmLayoutTags.GRID).fetchSemanticsNode().positionInRoot.y

    private fun count(node: SemanticsNode): Int = node.children.sumOf { 1 + count(it) }

    private fun item(tool: CoverageTool, x: Int, y: Int) = CropGridItem(tool.kind, x, y)

    private fun seed(record: CropGridRecord) = runBlocking { grid.save(farmId, record) }

    private fun stored(): CropGridRecord = runBlocking { withTimeout(TIMEOUT) { checkNotNull(grid.load(farmId)) } }

    /** The stored placements, once the model's queued writes have had Room's thread. */
    private fun placed(): List<GridPoint> {
        settle()
        return runBlocking { withTimeout(TIMEOUT) { grid.load(farmId) } }?.items.orEmpty()
            .map { GridPoint(it.x, it.y) }
    }

    private fun settle() = repeat(SETTLE_PASSES) {
        val drained = CountDownLatch(1)
        room.db.queryExecutor.execute { drained.countDown() }
        assertTrue(drained.await(20, TimeUnit.SECONDS))
        compose.waitForIdle()
    }

    private fun exists(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) { exists(matcher) }

    private fun custom(matcher: SemanticsMatcher, label: String) {
        val action = compose.onNode(matcher).fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .single { it.label == label }
        compose.runOnUiThread { action.action() }
    }

    private companion object {
        const val TIMEOUT = 20_000L
        const val SETTLE_PASSES = 10
        const val HOME = "home"
        val NO_ACTIONS = FarmLayoutActions({}, {}, {}, {}, { _, _ -> }, {}, {})
    }
}
