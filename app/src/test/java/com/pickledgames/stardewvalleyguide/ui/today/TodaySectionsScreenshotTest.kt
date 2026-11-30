package com.pickledgames.stardewvalleyguide.ui.today

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayDependencies
import com.pickledgames.stardewvalleyguide.today.TodaySectionKind
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The sections' goldens (ASV-135, decision A4). [TodayContent] is drawn from settled states, never a
 * live view model (a live one may stall a Robolectric screenshot class):
 *
 * - Spring 13 and Spring 7, Year 1: the real [TodayViewModel] settled over a new farm in an in-memory
 *   database read by the real [FarmTodayDataSource] (ASV-125) and the shipped tables. Spring 13 is the
 *   Egg Festival with ten shops closed; Spring 7 has the cart, Stir Fry and "Where is everyone".
 * - All kinds, light and dark: [TodaySectionsFixtures.allKinds], a fixed state with every section kind
 *   (seven goal items: five rows and "2 more in the Goal Planner").
 *
 * Tall enough for the whole screen, at mdpi to keep these tall goldens small. The real days draw the
 * villagers' faces as blank frames ([NO_FACES]): a face (61×64) is scaled by a fraction into its 48 dp
 * frame, and nearest-neighbour sampling at a fraction differs on Linux CI by enough, over some 35
 * faces, to fail an exact comparison. The fixed state keeps its three faces (within the threshold).
 * `./gradlew recordRoborazziDebug` rewrites the goldens.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h6400dp-mdpi")
class TodaySectionsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("today-sections-screenshot", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guide = GuideDataTestFiles.guideData()

    @After
    fun close() = db.close()

    @Test
    fun spring13_light() {
        val state = farmDay(Season.SPRING, 13)
        val snapshot = state.snapshot!!
        assertEquals(listOf("Egg Festival"), snapshot.festivals.map { it.name })
        assertEquals(10, snapshot.shopClosures.size)
        capture("today_sections_spring13_light", state, dark = false, sprite = NO_FACES)
    }

    @Test
    fun spring7_light() {
        val state = farmDay(Season.SPRING, 7)
        val snapshot = state.snapshot!!
        assertTrue(snapshot.travelingCart != null)
        assertEquals(listOf("Stir Fry"), snapshot.queenOfSauce.map { it.recipe?.name })
        assertTrue(snapshot.locations!!.villagers.isNotEmpty())
        capture("today_sections_spring7_light", state, dark = false, sprite = NO_FACES)
    }

    @Test
    @Config(qualifiers = ALL_KINDS_SIZE)
    fun allKinds_light() {
        val state = TodaySectionsFixtures.allKinds()
        assertEquals(TodaySectionKind.entries, state.snapshot!!.kinds)
        capture("today_sections_all_kinds_light", state, dark = false)
    }

    @Test
    @Config(qualifiers = ALL_KINDS_SIZE)
    fun allKinds_dark() = capture("today_sections_dark", TodaySectionsFixtures.allKinds(), dark = true)

    /** The real view model's settled state over a new farm on [season] [day], Year 1. */
    private fun farmDay(season: Season, day: Int): TodayUiState {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val farm = runBlocking {
                val id = db.getFarmDao().insertFarm(Farm("Hazel", FarmType.Standard))
                store.updateContext(id, FarmContext(day = day, season = season, year = 1))
                store.farms().first().single { it.id == id }
            }
            val source = FarmTodayDataSource(store, guide, farm, buildDispatcher = Dispatchers.Unconfined)
            val model = TodayViewModel(
                TodayDependencies(
                    farm = MutableStateFlow(farm),
                    guideData = guide,
                    advanceDay = {},
                    loadDay = { source.day(it) },
                    sliderPreferences = preferences.also { it.edit().clear().commit() },
                    toggleTodo = {},
                    toggleGoalItem = { _, _ -> },
                    openVillager = {},
                    openCrops = {},
                    openFishing = {},
                    openItem = {},
                    openFestival = {},
                    openSchedule = { _, _ -> },
                ),
            )
            runBlocking { model.waitForLoad() }
            return model.state.value
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun capture(name: String, state: TodayUiState, dark: Boolean, sprite: TodaySprite = TodaySpriteByName) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                TodayContent(
                    state = state,
                    onNextDay = {},
                    onOpenVillager = {},
                    onOpenItem = {},
                    onOpenCrops = {},
                    onOpenFishing = {},
                    onToggleForageExpanded = {},
                    onToggleForage = {},
                    sprite = sprite,
                    sections = { TodaySections(state, TodaySectionActions(), sprite) },
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = SPRITES)
    }

    private companion object {
        /** Items keep their sprites; villagers' faces (no item id) draw a blank frame. */
        val NO_FACES: TodaySprite = { id, name -> if (id == null) null else name }

        /** The fixed state's screen is shorter than a real spring day's (which lists every open bundle item). */
        const val ALL_KINDS_SIZE = "w411dp-h2900dp-mdpi"

        /** As `TodayScreenshotTest.SPRITES`: nearest-neighbour sprites may sample differently on Linux CI. */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
