package com.pickledgames.stardewvalleyguide.ui.today

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.today.TodayAggregator
import com.pickledgames.stardewvalleyguide.today.TodayBundleItemSource
import com.pickledgames.stardewvalleyguide.today.TodayCalendarDay
import com.pickledgames.stardewvalleyguide.today.TodayCheckOff
import com.pickledgames.stardewvalleyguide.today.TodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayDay
import com.pickledgames.stardewvalleyguide.today.TodayDependencies
import com.pickledgames.stardewvalleyguide.today.TodayGoalItem
import com.pickledgames.stardewvalleyguide.today.TodayHarvest
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import com.pickledgames.stardewvalleyguide.today.TodaySpecialOrder
import com.pickledgames.stardewvalleyguide.today.TodayTodo
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.today.TodayVillager
import com.pickledgames.stardewvalleyguide.today.TodayVillagerLocation
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Today's goldens (ASV-134, decision A4): [TodayContent] over the settled state of the real
 * [TodayViewModel], built from the shipped tables and a fixed fake day: the shipped villagers, Alex
 * loving Complete Breakfast (in season, as fixed here) and Salmon Dinner (not), and no other section.
 * Summer 13 (Alex's birthday) light and dark; Spring 1 (nobody's); the loading state before the farm's
 * first emission; Spring 1 with Forage open (12 rows, Daffodil's box done). A phone's width, tall enough
 * for the whole screen. Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug`
 * rewrites them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1400dp-xhdpi")
class TodayScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val guide = GuideDataTestFiles.guideData()

    @Test fun summer13_light() = capture("today_summer13_light", state(farm(Season.SUMMER, 13)), dark = false)
    @Test fun summer13_dark() = capture("today_summer13_dark", state(farm(Season.SUMMER, 13)), dark = true)
    @Test fun spring1_noBirthdays_light() = capture("today_spring1_no_birthdays_light", state(farm(Season.SPRING, 1)), dark = false)

    /** The view model's state before the farm's first emission: a blank date, no day. */
    @Test fun loading_light() {
        val state = state(MutableSharedFlow())
        assertEquals("", state.dateText)
        assertNull(state.snapshot)
        capture("today_loading_light", state, dark = false)
    }

    @Test fun forageOpen_light() {
        val state = state(farm(Season.SPRING, 1), expandForage = true)
        assertEquals(12, state.forage.size)
        capture("today_forage_open_light", state, dark = false)
    }

    private fun farm(season: Season, day: Int): Flow<StoredFarm?> =
            MutableStateFlow(StoredFarm(1, "Hazel", FarmContext(day = day, season = season, year = 1)))

    /** The real view model's settled state over [farm], settled as `TodayViewModelTest` settles it. */
    private fun state(farm: Flow<StoredFarm?>, expandForage: Boolean = false): TodayUiState {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val model = TodayViewModel(dependencies(farm))
            runBlocking { model.waitForLoad() }
            if (expandForage) model.setForageExpanded(true)
            return model.state.value
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun capture(name: String, state: TodayUiState, dark: Boolean) {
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
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = SPRITES)
    }

    private fun dependencies(farm: Flow<StoredFarm?>) = TodayDependencies(
            farm = farm,
            guideData = guide,
            advanceDay = {},
            loadDay = { date, _ -> TodayDay(date, TodayAggregator(FakeDay(guide)).inputs(date, listOf(TodayViewModel.DEFAULT_SLIDER_TIME))) },
            sliderPreferences = ApplicationProvider.getApplicationContext<Context>()
                    .getSharedPreferences("today-screenshot", Context.MODE_PRIVATE),
            forageCheckOff = { _, id -> TodayCheckOff(isDone = id == DAFFODIL, toggle = {}) },
            toggleTodo = {},
            toggleGoalItem = { _, _ -> },
            openVillager = {},
            openCrops = {},
            openFishing = {},
            openItem = {},
            openFestival = {},
            openSchedule = { _, _ -> },
    )

    /** The shipped villagers; Alex with two fixed loved gifts; nothing else on the day. */
    private class FakeDay(private val guide: GuideData) : TodayDataSource {
        override suspend fun gingerIslandUnlocked() = false
        override suspend fun villagers() = guide.villagers().rows.map {
            TodayVillager(it.id, it.name, it.birthday, if (it.name == "Alex") ALEX_GIFTS else emptyList())
        }
        override suspend fun canGift(villagerId: String, day: FarmDate) = true
        override suspend fun calendar(day: FarmDate) = TodayCalendarDay.EMPTY
        override suspend fun stillNeededCartItemCount() = 0
        override suspend fun villagerLocations(day: FarmDate, time: Int) = emptyList<TodayVillagerLocation>()
        override suspend fun openBundleItems() = emptyList<TodayBundleItemSource>()
        override suspend fun harvests(day: FarmDate) = emptyList<TodayHarvest>()
        override suspend fun activeSpecialOrders(day: FarmDate) = emptyList<TodaySpecialOrder>()
        override suspend fun todos(day: FarmDate) = emptyList<TodayTodo>()
        override suspend fun goalItems(day: FarmDate) = emptyList<TodayGoalItem>()
    }

    private companion object {
        val ALEX_GIFTS = listOf(
            TodayVillager.Gift(TodayItemRef("(O)201", "Complete Breakfast"), Season.entries.toSet()),
            TodayVillager.Gift(TodayItemRef("(O)212", "Salmon Dinner"), emptySet()),
        )

        /** Drawn with its box done. */
        const val DAFFODIL = "(O)18"

        /** As `ItemDetailScreenshotTest.SPRITES`: nearest-neighbour sprites may sample differently on Linux CI. */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
