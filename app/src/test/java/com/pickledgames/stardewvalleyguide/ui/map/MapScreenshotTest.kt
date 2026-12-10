package com.pickledgames.stardewvalleyguide.ui.map

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.map.MapFocus
import com.pickledgames.stardewvalleyguide.map.MapInputs
import com.pickledgames.stardewvalleyguide.map.MapLayer
import com.pickledgames.stardewvalleyguide.map.MapPlaces
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Map's goldens (ASV-523), over the bundled tables on a summer farm (summer 3, a Wednesday), read by ASV-522's
 * [MapPlaces] as the app reads them: `map_root_{light,dark}` (zoom 1, None), `map_layers_both_light` (zoom 1, Both at
 * 9:00 AM) and `map_focus_forage_light` (the Grape focus, `forage:backwoods:grape`, at zoom 3). Each is taken at rest,
 * once the exact pre-scaled image is drawn (sprint-7a LANES rule 4: exact on the Mac and Linux, no threshold).
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class MapScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("map-screenshot-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)

    @Before
    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    @After
    fun waitForArt() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
    }

    @Test fun root_light() = capture("map_root_light", dark = false)

    @Test fun root_dark() = capture("map_root_dark", dark = true)

    @Test fun layers_both_light() = capture("map_layers_both_light", dark = false, layers = setOf(MapLayer.VILLAGERS, MapLayer.FORAGE))

    @Test fun focus_forage_light() =
        capture("map_focus_forage_light", dark = false, focus = MapFocus("forage:backwoods:grape", MapLayer.FORAGE))

    /** The bundled inputs on summer 3, as the Map's holder reads them. */
    private fun summerInputs(): MapInputs = runBlocking {
        val id = room.db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, FarmContext.NEW_FARM_DEFAULT.copy(season = Season.SUMMER, day = 3))
        checkNotNull(MapPlaces(GuideDataTestFiles.guideData(), store, ChecklistPlayer.HOST).inputs())
    }

    private fun capture(name: String, dark: Boolean, layers: Set<MapLayer>? = null, focus: MapFocus? = null) {
        val inputs = summerInputs()
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                val state = rememberMapState(inputs, focus)
                androidx.compose.runtime.LaunchedEffect(state) { if (layers != null) state.setLayers(layers) }
                MapScreen(state, inputs.pins, MapScreenMetric.IMAGE_NAME, focus)
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(MapScreenMetric.SCROLL_TAG)).fetchSemanticsNodes().isNotEmpty() &&
                compose.onNodeWithTag(MapScreenMetric.SCROLL_TAG).fetchSemanticsNode().config[MapViewportInfo.Key].atRest
        }
        compose.waitForIdle()
        val info = compose.onNodeWithTag(MapScreenMetric.SCROLL_TAG).fetchSemanticsNode().config[MapViewportInfo.Key]
        assertEquals(if (focus != null) MapScreenMetric.FOCUS_ZOOM else 1f, info.zoom, 0f)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
