package com.pickledgames.stardewvalleyguide.ui.map

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtScaler
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.map.MapFixture
import com.pickledgames.stardewvalleyguide.map.MapFocus
import com.pickledgames.stardewvalleyguide.map.MapInputs
import com.pickledgames.stardewvalleyguide.map.MapLayer
import com.pickledgames.stardewvalleyguide.map.MapVillager
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.FileNotFoundException
import java.io.InputStream

/**
 * ASV-523: the Map screen. The screen halves of iOS `MapScreenTests` (`Packages/MapFeature/Tests/MapFeatureTests/
 * MapFeatureTests.swift` at `034ccf35`) and `testFactoryReturnsController`, the "Map" half of iOS
 * `ChecklistHeaderTests.testOtherScreensKeepTheirTitles`, plus Android-only cases: the every-tab route, the viewed
 * player (DECISIONS A20), the empty map when the pins table cannot be read, A13 across a tab switch, and the gestures.
 * The iOS window is 390 × 844 pt; this one is 390 × 844 dp at 1 px per dp.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w390dp-h844dp-mdpi")
class MapScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val preferences = context.getSharedPreferences("map-screen-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private lateinit var nav: NavHostController

    @Before
    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    // region hosts

    private fun farm(change: (FarmContext) -> FarmContext = { it }): Long = runBlocking {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, change(FarmContext.NEW_FARM_DEFAULT))
        id
    }

    private fun summer3(): Long = farm { it.copy(season = Season.SUMMER, day = 3) }

    /** The bundled tables, with `MapPins.json` replaced by [mapPins] (null: the table cannot be read). */
    private fun guideData(mapPins: String? = FIXTURE_PINS_JSON): GuideData {
        val files = FileGuideDataSource(GuideDataTestFiles.assetsDir)
        return GuideData(
            object : GuideDataSource {
                override fun open(path: String): InputStream = when {
                    path != "MapPins.json" -> files.open(path)
                    mapPins == null -> throw FileNotFoundException(path)
                    else -> mapPins.byteInputStream()
                }

                override fun list(path: String): List<String> = files.list(path)
            },
        )
    }

    private fun showShell(guideData: GuideData = guideData(), coop: CoopTestPlayers? = null) {
        val environment = shellTestEnvironment(guideData, store, coop?.coop)
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    /** iOS `MapScreenTests.deps`: summer, Pierre, Grape named; the times in words, as the ticket's criteria. */
    private fun inputs(location: (String, Int) -> String? = { _, _ -> "pierres-general-store" }) = MapInputs(
        pins = MapFixture.pins,
        season = Season.SUMMER,
        villagers = listOf(MapVillager("Pierre", "Pierre")),
        villagerLocation = location,
        itemName = { if (it == "(O)398") "Grape" else null },
        timeTitle = ScheduleTime::display,
    )

    /** The screen alone over [inputs] (iOS `host(vc)`), its viewport kept by the test. */
    private fun showScreen(inputs: MapInputs, focus: MapFocus? = null): MapViewport {
        lateinit var viewport: MapViewport
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                viewport = rememberMapViewport()
                MapScreen(rememberMapState(inputs, focus), inputs.pins, MapScreenMetric.IMAGE_NAME, viewport = viewport)
            }
        }
        compose.waitForIdle()
        return viewport
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun scroll() = compose.onNodeWithTag(MapScreenMetric.SCROLL_TAG)

    private fun waitForMap() = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasTestTag(MapScreenMetric.SCROLL_TAG)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun info(): MapViewportInfo = scroll().fetchSemanticsNode().config[MapViewportInfo.Key]()

    private val isPin = SemanticsMatcher("a map pin") {
        it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("map_pin_") == true
    }

    private fun pinTags(): List<String> =
        compose.onAllNodes(isPin).fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag] }.sorted()

    private fun pin(id: String) = compose.onNodeWithTag(MapScreenMetric.pinTag(id))

    /** A pin's centre in the viewport's own pixels: unclipped (a pin may be partly off the map). */
    private fun centre(pin: SemanticsNodeInteraction): Offset {
        val node = pin.fetchSemanticsNode()
        val origin = scroll().fetchSemanticsNode().positionInRoot
        return node.positionInRoot - origin + Offset(node.size.width / 2f, node.size.height / 2f)
    }

    private fun pill(title: String) = compose.onNode(hasContentDescription(title) and hasClickAction() and hasAnyAncestor(hasContentDescription("Layers")))

    private fun timeMenu(chosen: String) = compose.onNode(hasContentDescription("Time: $chosen") and hasClickAction())

    private fun chooseTime(from: String, to: String) {
        // ASV-693 18.1.5: the name says the time; no state says it again.
        timeMenu(from).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(to).performClick()
        compose.waitForIdle()
    }

    private fun assertClose(message: String, expected: Offset, actual: Offset) {
        assertEquals("$message x", expected.x, actual.x, 0.5f)
        assertEquals("$message y", expected.y, actual.y, 0.5f)
    }

    // endregion

    /** iOS `testFactoryReturnsController` and the "Map" half of `testOtherScreensKeepTheirTitles`. */
    @Test
    fun theMapHubRowOpensTheMap() {
        summer3()
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.onNode(hasContentDescription("Map") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore))))
            .performScrollTo().performClick()
        assertEquals("tab/Explore/map", route())
        waitForMap()
        // The bar's one heading reads the title alone: no farm line (the farm is "Test Farm").
        compose.onNode(isHeading() and hasContentDescription("Map")).assertIsDisplayed()
        assertTrue(compose.onAllNodes(isHeading() and hasContentDescription("Map, Test Farm")).fetchSemanticsNodes().isEmpty())
        scroll().assertIsDisplayed()
        tab(ShellTab.Explore).assertIsSelected()
    }

    /** iOS `testMakeWithAFocusOpensZoomedOnThatPin`. */
    @Test
    fun aFocusOpensZoomedOnThatPin() {
        summer3()
        showShell()
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.mapFocus(ShellTab.Explore, "forage:beach:coral", "forage"))
        waitForMap()
        compose.waitUntil(TIMEOUT) { info().zoom == MapScreenMetric.FOCUS_ZOOM }
        val focused = info()
        assertEquals(MapScreenMetric.FOCUS_ZOOM, focused.zoom, 0.001f)
        val point = focused.imagePoint(0.2, 0.9)
        assertTrue("${focused.visibleImageRect} does not contain $point", focused.visibleImageRect.contains(point))
        val other = focused.imagePoint(0.8, 0.1)
        assertFalse("zoomed in, so a far pin is off screen", focused.visibleImageRect.contains(other))
        // The focus's layer is on: the Forage pill alone is selected.
        pill("Forage").assertIsSelected()
        pill("None").assertIsNotSelected()
        pill("Both").assertIsNotSelected()

        back()
        push(MapRoutes.map(ShellTab.Explore))
        waitForMap()
        assertEquals(1f, info().zoom, 0.001f)
        pill("None").assertIsSelected()
    }

    /** iOS `testVillagerPinsAppearAndStayAnchoredWhileZooming`. */
    @Test
    fun villagerPinsAppearAndStayAnchoredWhileZooming() {
        val viewport = showScreen(inputs())
        assertEquals("opens on None", emptyList<String>(), pinTags())
        pill("Villagers").performClick()
        compose.waitForIdle()
        assertEquals(listOf("map_pin_location:pierres-general-store"), pinTags())
        val pierre = pin("location:pierres-general-store")
        pierre.assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Pierre")))
        pierre.assertHasNoClickAction()

        val before = info()
        val atOne = centre(pierre)
        assertClose("on the image point", before.screenPoint(0.5, 0.25), atOne)
        val imageBefore = (atOne + before.pan) / before.zoom
        assertClose("the image point, unzoomed", before.imagePoint(0.5, 0.25), imageBefore)

        compose.runOnUiThread { viewport.zoomTo(2.5f) }
        compose.waitForIdle()
        val after = info()
        assertEquals(2.5f, after.zoom, 0.001f)
        val atTwoAndAHalf = centre(pierre)
        assertClose("the same image point after zooming", imageBefore, (atTwoAndAHalf + after.pan) / after.zoom)
        assertClose("at the zoomed point, less the pan", after.screenPoint(0.5, 0.25), atTwoAndAHalf)
    }

    /** The screen half of iOS `testLayerAndTimeChoicesRedrawThePins`. */
    @Test
    fun layerAndTimeChoicesRedrawThePins() {
        val times = mutableListOf<Int>()
        showScreen(
            inputs { _, time ->
                times += time
                if (time >= 1200) "trailer" else "pierres-general-store"
            },
        )
        pill("None").assertIsSelected()
        timeMenu("9:00 AM").assertIsDisplayed()

        pill("Forage").performClick()
        compose.waitForIdle()
        assertEquals(listOf("map_pin_forage:backwoods:grape", "map_pin_forage:beach:coral"), pinTags())
        assertTrue("the villagers layer is off", times.isEmpty())

        pill("Both").performClick()
        compose.waitForIdle()
        assertTrue("map_pin_location:pierres-general-store" in pinTags())
        assertEquals(3, pinTags().size)
        assertEquals(900, times.last())

        chooseTime("9:00 AM", "1:00 PM")
        assertEquals(1300, times.last())
        assertEquals(
            listOf("map_pin_forage:backwoods:grape", "map_pin_forage:beach:coral", "map_pin_location:trailer"),
            pinTags(),
        )
        timeMenu("1:00 PM").assertIsDisplayed()

        pill("None").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), pinTags())
    }

    /** iOS `testLayersAndTimeAreNotSaved` (gate G4): a new visit opens on None at 9:00 AM, and nothing is saved. */
    @Test
    fun layersAndTimeAreNotSaved() {
        summer3()
        val listOptions = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val prefs = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
        val listBefore = listOptions.all.keys.toSet()
        val prefsBefore = prefs.all.keys.toSet()
        showShell()
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.map(ShellTab.Explore))
        waitForMap()
        pill("Both").performClick()
        compose.waitForIdle()
        chooseTime("9:00 AM", "3:00 PM")
        pill("Both").assertIsSelected()
        timeMenu("3:00 PM").assertIsDisplayed()

        back()
        assertEquals(ShellTab.Explore.rootRoute, route())
        push(MapRoutes.map(ShellTab.Explore))
        waitForMap()
        pill("None").assertIsSelected()
        pill("Both").assertIsNotSelected()
        timeMenu("9:00 AM").assertIsDisplayed()
        assertEquals(listBefore, listOptions.all.keys.toSet())
        assertEquals(prefsBefore, prefs.all.keys.toSet())
    }

    /** Android only (DECISIONS A13): layers, time and zoom are screen state, kept across a tab switch. */
    @Test
    fun layersTimeAndZoomSurviveATabSwitch() {
        summer3()
        showShell()
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.mapFocus(ShellTab.Explore, "forage:beach:coral", "forage"))
        waitForMap()
        compose.waitUntil(TIMEOUT) { info().zoom == MapScreenMetric.FOCUS_ZOOM }
        // A pinch moves off the focus: the switch back must not centre the focus again.
        scroll().performTouchInput {
            pinch(center - Offset(10f, 0f), center - Offset(60f, 0f), center + Offset(10f, 0f), center + Offset(60f, 0f))
        }
        compose.waitForIdle()
        val zoom = info().zoom
        val pan = info().pan
        assertTrue("pinched past the focus zoom: $zoom", zoom > MapScreenMetric.FOCUS_ZOOM)
        pill("Villagers").performClick()
        compose.waitForIdle()
        chooseTime("9:00 AM", "3:00 PM")

        tab(ShellTab.Today).performClick()
        compose.waitForIdle()
        tab(ShellTab.Explore).performClick()
        waitForMap()
        pill("Villagers").assertIsSelected()
        timeMenu("3:00 PM").assertIsDisplayed()
        assertEquals("the focus is applied once, not again", zoom, info().zoom, 0.001f)
        assertEquals(pan, info().pan)
    }

    @Test
    fun theMapOpensOnEveryTab() {
        summer3()
        showShell()
        for (shellTab in listOf(ShellTab.Today, ShellTab.Villagers)) {
            tab(shellTab).performClick()
            push(MapRoutes.map(shellTab))
            assertEquals("tab/${shellTab.key}/map", route())
            waitForMap()
            compose.onNode(isHeading() and hasContentDescription("Map")).assertIsDisplayed()
            pill("None").assertIsSelected()
            tab(shellTab).assertIsSelected()
            back()
        }
    }

    /**
     * DECISIONS A20 through the screen: on summer 3 (a Wednesday) Haley is at the town square at 11:00 AM with 6 hearts
     * with Alex, else at the beach (the bundled `Schedules`, as `MapPlacesTest`). Only the viewed farmhand has those
     * hearts; a switch to the host while the map is open reads the inputs again and moves her pin.
     */
    @Test
    fun theViewedPlayerIsReadOnOpen() {
        val farmId = summer3()
        val coop = CoopTestPlayers(store, preferences, room.scope())
        coop.farmhandViewed(farmId, FARMHAND)
        runBlocking { FriendshipProgress(store, farmId, FARMHAND) { FARMHAND }.setHearts(6, "Alex") }
        showShell(GuideDataTestFiles.guideData(), coop)
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.map(ShellTab.Explore))
        waitForMap()
        pill("Villagers").performClick()
        compose.waitForIdle()
        chooseTime("9:00 AM", "11:00 AM")
        val haley = hasContentDescription("Haley", substring = true) and isPin
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(haley and hasTestTag("map_pin_location:town-square")).fetchSemanticsNodes().isNotEmpty() }

        coop.view(farmId, PlayerRecord.hostId(farmId))
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(haley and hasTestTag("map_pin_location:beach")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(compose.onAllNodes(haley and hasTestTag("map_pin_location:town-square")).fetchSemanticsNodes().isEmpty())
        // The layers and time are kept over the new inputs.
        pill("Villagers").assertIsSelected()
        timeMenu("11:00 AM").assertIsDisplayed()
    }

    /** Android only: a farm switch reads the inputs again (the season: Grape is a summer pin). */
    @Test
    fun aFarmSwitchRedrawsThePins() {
        val spring = farm()
        val summer = summer3()
        runBlocking { store.selectFarm(spring) }
        showShell()
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.map(ShellTab.Explore))
        waitForMap()
        pill("Forage").performClick()
        compose.waitUntil(TIMEOUT) { pinTags() == listOf("map_pin_forage:backwoods:leek", "map_pin_forage:beach:coral") }
        runBlocking { store.selectFarm(summer) }
        compose.waitUntil(TIMEOUT) { pinTags() == listOf("map_pin_forage:backwoods:grape", "map_pin_forage:beach:coral") }
    }

    /** Android only: with no pins table the map is drawn with no pins, as iOS draws it over an empty `MapPins`. */
    @Test
    fun aPinsTableThatCannotBeReadDrawsTheEmptyMap() {
        summer3()
        showShell(guideData(mapPins = null))
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.map(ShellTab.Explore))
        waitForMap()
        scroll().assertIsDisplayed()
        pill("Both").performClick()
        compose.waitForIdle()
        pill("Both").assertIsSelected()
        timeMenu("9:00 AM").assertIsDisplayed()
        assertEquals(emptyList<String>(), pinTags())
    }

    /** Android only: with no farm yet the map is drawn too, with no pins (nothing on it reads a farm). */
    @Test
    fun withNoFarmTheEmptyMapIsDrawn() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.map(ShellTab.Explore))
        waitForMap()
        pill("Forage").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), pinTags())
    }

    /**
     * Android only: a pinch zooms within 1…8, and a zoom set back to 1 keeps the content in view (the pan clamped). A
     * double tap does nothing (iOS's scroll view has no double-tap zoom; DECISIONS D1).
     */
    @Test
    fun aPinchZoomsWithinOneToEightAndADoubleTapDoesNothing() {
        val viewport = showScreen(inputs())
        scroll().performTouchInput { doubleClick(center) }
        compose.waitForIdle()
        assertEquals("a double tap does not zoom", 1f, info().zoom, 0.001f)
        scroll().performTouchInput {
            pinch(center - Offset(10f, 0f), center - Offset(150f, 0f), center + Offset(10f, 0f), center + Offset(150f, 0f))
        }
        compose.waitForIdle()
        val pinched = info().zoom
        assertTrue("zoomed in: $pinched", pinched > 2f && pinched <= 8f)
        compose.runOnUiThread { viewport.zoomTo(100f) }
        compose.waitForIdle()
        assertEquals("at most 8", 8f, info().zoom, 0.001f)
        scroll().performTouchInput { doubleClick(center) }
        compose.waitForIdle()
        assertEquals("a double tap does not zoom out either", 8f, info().zoom, 0.001f)
        compose.runOnUiThread { viewport.zoomTo(1f) }
        compose.waitForIdle()
        assertEquals(1f, info().zoom, 0.001f)
        assertEquals("the pan is clamped to the content", Offset.Zero, info().pan)
    }

    /**
     * Android only (LANES rule 4): the exact rest frame is not redone while a finger is down. Zoomed to 2 and at rest, a
     * drag moves the map; until the finger lifts the image is the scaled draw (not at rest), and after it lifts the rest
     * frame for the new pan is drawn.
     */
    @Test
    fun theRestFrameWaitsForTheFingerToLift() {
        compose.registerIdlingResource(artIdle)
        val viewport = showScreen(inputs())
        compose.runOnUiThread { viewport.zoomTo(2f) }
        compose.waitUntil(TIMEOUT) { info().atRest }
        val before = info().pan
        scroll().performTouchInput {
            down(center)
            moveBy(Offset(-40f, -40f))
            moveBy(Offset(-40f, -40f))
        }
        compose.waitForIdle()
        assertTrue("the drag moved the map", info().pan != before)
        assertFalse("no rest frame while the finger is down", info().atRest)
        scroll().performTouchInput { up() }
        compose.waitUntil(TIMEOUT) { info().atRest }
    }

    /** The names of a pin stacked with several villagers are read as one TalkBack stop, joined ", " (iOS `accessibilityLabel`). */
    @Test
    fun aStackedPinReadsItsNamesJoined() {
        showScreen(
            inputs().let { base ->
                MapInputs(
                    pins = base.pins,
                    season = base.season,
                    villagers = listOf(MapVillager("Pierre", "Pierre"), MapVillager("Caroline", "Caroline"), MapVillager("Abigail", "Abigail")),
                    villagerLocation = { _, _ -> "pierres-general-store" },
                    timeTitle = ScheduleTime::display,
                )
            },
        )
        pill("Villagers").performClick()
        compose.waitForIdle()
        pin("location:pierres-general-store").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Abigail, Caroline, Pierre")),
        )
        compose.onNodeWithText("Abigail\nCaroline\nPierre", useUnmergedTree = true).assertExists()
    }

    /** A focus on a pin the table does not hold opens the plain map at zoom 1 on the focus's layer (iOS `applyFocusOnce`). */
    @Test
    fun anUnknownFocusPinOpensThePlainMap() {
        summer3()
        showShell()
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.mapFocus(ShellTab.Explore, "forage:nowhere:nothing", "forage"))
        waitForMap()
        compose.waitForIdle()
        assertEquals("not zoomed onto any pin", 1f, info().zoom, 0.001f)
        assertEquals(Offset.Zero, info().pan)
        pill("Forage").assertIsSelected()
    }

    /** A layer word the map does not know is no focus: the plain Map, on None at zoom 1. */
    @Test
    fun anUnknownLayerWordOpensThePlainMap() {
        summer3()
        showShell()
        tab(ShellTab.Explore).performClick()
        push(MapRoutes.mapFocus(ShellTab.Explore, "forage:beach:coral", "trees"))
        waitForMap()
        compose.waitForIdle()
        assertEquals(1f, info().zoom, 0.001f)
        pill("None").assertIsSelected()
        assertEquals(emptyList<String>(), pinTags())
    }

    /**
     * The Time menu's 21 hours all can be picked on a phone: the last, 2:00 AM, starts below the drop-down's visible
     * part, and the drop-down scrolls to it (iOS's menu scrolls).
     */
    @Test
    fun theLastHourCanBePickedOnAPhone() {
        showScreen(inputs())
        timeMenu("9:00 AM").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2:00 AM").assertIsNotDisplayed()
        compose.onNodeWithText("2:00 AM").performScrollTo().performClick()
        compose.waitForIdle()
        timeMenu("2:00 AM").assertIsDisplayed()
    }

    /**
     * Android only (LANES rule 4): the window [scaledWindow] cuts is exactly that part of the full integer pre-scale
     * ([StardewArtScaler.scale]), wherever the image sits against the viewport.
     */
    @Test
    fun theWindowIsTheFullPrescaleCut() {
        val source = IntArray(7 * 5) { it * 7919 }
        val viewport = IntSize(20, 16)
        for (draw in listOf(IntRect(-9, -4, 23, 19), IntRect(3, 2, 16, 11), IntRect(-40, -30, 10, 8))) {
            val full = StardewArtScaler.scale(source, 7, 5, draw.width, draw.height)
            val (pixels, at) = checkNotNull(scaledWindow(source, 7, 5, draw, viewport))
            assertEquals(IntRect(maxOf(0, draw.left), maxOf(0, draw.top), minOf(20, draw.right), minOf(16, draw.bottom)), at)
            for (y in at.top until at.bottom) {
                for (x in at.left until at.right) {
                    assertEquals("$draw at ($x, $y)", full[(y - draw.top) * draw.width + x - draw.left], pixels[(y - at.top) * at.width + x - at.left])
                }
            }
        }
        assertEquals("nothing on screen", null, scaledWindow(source, 7, 5, IntRect(30, 0, 40, 5), viewport))
    }

    /**
     * ASV-702: zoomed in, a drag pans the map the way the finger went, carrying its pins with it; a drag far past an
     * edge stops at the edge.
     */
    @Test
    fun aDragPansTheZoomedMapAndItsPins_andStopsAtTheEdge() {
        val viewport = showScreen(inputs())
        pill("Villagers").performClick()
        compose.runOnUiThread { viewport.zoomTo(3f) }
        compose.waitForIdle()
        fun drag(by: Offset) {
            scroll().performTouchInput {
                down(center)
                moveBy(by / 2f)
                moveBy(by / 2f)
                up()
            }
            compose.waitForIdle()
        }
        // Start from the top left corner, so there is content to the right and below.
        repeat(3) { drag(Offset(2000f, 2000f)) }
        val corner = info().pan
        val pinTag = pinTags().first()
        val pinBefore = compose.onNodeWithTag(pinTag).fetchSemanticsNode().positionInRoot

        drag(Offset(-100f, -60f))

        // The finger's own distance, on each axis, against the way it went; the pin moves with the map.
        assertClose("panned by the drag", corner + Offset(100f, 60f), info().pan)
        val pinMoved = compose.onNodeWithTag(pinTag).fetchSemanticsNode().positionInRoot - pinBefore
        assertClose("the pin moved with the map", Offset(-100f, -60f), pinMoved)

        repeat(3) { drag(Offset(2000f, 2000f)) }
        assertClose("back at the corner, no further", corner, info().pan)
        repeat(6) { drag(Offset(-2000f, -2000f)) }
        val size = info().size
        val far = Offset(size.width * 2f, size.height * 2f)
        assertClose("stops at the far corner", far, info().pan)
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
        const val FARMHAND = "farmhand-1"

        /** iOS `MapFixture.pins` as a `MapPins` table (ASV-521's [MapFixture]). */
        val FIXTURE_PINS_JSON: String = """
            {"table": "MapPins", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15", "generatedBy": "fixture",
             "meta": {"image": {"name": "Rotated Map", "width": 538, "height": 818}, "offMap": ["calico-desert"]},
             "rows": [
              {"id": "location:pierres-general-store", "kind": "location", "locationId": "pierres-general-store", "itemId": null, "text": null, "area": null, "x": 0.5, "y": 0.25, "seasons": []},
              {"id": "location:trailer", "kind": "location", "locationId": "trailer", "itemId": null, "text": null, "area": null, "x": 0.4, "y": 0.3, "seasons": []},
              {"id": "forage:backwoods:grape", "kind": "forage", "locationId": null, "itemId": "(O)398", "text": null, "area": "backwoods", "x": 0.8, "y": 0.4, "seasons": ["summer"]},
              {"id": "forage:backwoods:leek", "kind": "forage", "locationId": null, "itemId": "(O)20", "text": null, "area": "backwoods", "x": 0.8, "y": 0.4, "seasons": ["spring"]},
              {"id": "forage:beach:coral", "kind": "forage", "locationId": null, "itemId": null, "text": "Coral", "area": "beach", "x": 0.2, "y": 0.9, "seasons": ["spring", "summer", "fall", "winter"]}
             ]}
        """.trimIndent()
    }
}
