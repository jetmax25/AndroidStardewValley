package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.today.TodayContent
import com.pickledgames.stardewvalleyguide.ui.today.TodaySectionActions
import com.pickledgames.stardewvalleyguide.ui.today.TodaySections
import com.pickledgames.stardewvalleyguide.ui.today.TodaySprite
import com.pickledgames.stardewvalleyguide.ui.today.todayDependencies
import com.pickledgames.stardewvalleyguide.ui.today.todayItemSprite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The shell's goldens (ASV-007, decision A4): each of the five tabs' first screens, light and
 * dark, with a current farm named "Sunny". Tall enough that every hub row is on screen. Each hub
 * draws the backdrop and its global search field (ASV-143); the field reads nothing until focused,
 * so the hubs need no ShellEnvironment. Goldens
 * live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * Today's root (ASV-136) is the Today screen over the settled state of the real [TodayViewModel]
 * with the real dependencies ([todayDependencies]) on an in-memory Sunny farm on Summer 13, Year 1
 * (Alex's birthday): a live view model can stall a Robolectric screenshot class, so the shot draws
 * the state it settled on, as `TodayScreenshotTest` does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp-xhdpi")
class ShellScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    /** Today's farm ([settledToday]); closed only after Room's thread has drained the cleared model's last queries. */
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @Test fun today_light() = capture(ShellTab.Today, dark = false)
    @Test fun today_dark() = capture(ShellTab.Today, dark = true)
    @Test fun villagers_light() = capture(ShellTab.Villagers, dark = false)
    @Test fun villagers_dark() = capture(ShellTab.Villagers, dark = true)
    @Test fun checklists_light() = capture(ShellTab.Checklists, dark = false)
    @Test fun checklists_dark() = capture(ShellTab.Checklists, dark = true)
    @Test fun farm_light() = capture(ShellTab.Farm, dark = false)
    @Test fun farm_dark() = capture(ShellTab.Farm, dark = true)
    @Test fun explore_light() = capture(ShellTab.Explore, dark = false)
    @Test fun explore_dark() = capture(ShellTab.Explore, dark = true)

    private fun capture(tab: ShellTab, dark: Boolean) {
        val today = if (tab == ShellTab.Today) settledToday() else null
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                StardewShell(
                    farmName = "Sunny Farm",
                    startTab = tab,
                    todayRoot = { today?.let { (state, sprite) -> SettledToday(state, sprite) } },
                )
            }
        }
        compose.waitForIdle()
        val appearance = if (dark) "dark" else "light"
        compose.onRoot().captureRoboImage(
            "src/test/screenshots/shell_${tab.key.lowercase()}_$appearance.png",
            roborazziOptions = SPRITES,
        )
    }

    /** Today's settled state on Sunny, Summer 13 Year 1, and the host's sprite over the shipped item graph. */
    private fun settledToday(): Pair<TodayUiState, TodaySprite> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = room.db
        val preferences = context.getSharedPreferences("shell-screenshot-today", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val guide = GuideDataTestFiles.guideData()
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
        Dispatchers.setMain(UnconfinedTestDispatcher())
        // The view model is cleared when the state is read, so its collectors stop before the next test.
        val owner = ViewModelStore()
        try {
            return runBlocking {
                val id = db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
                store.updateContext(id, FarmContext(day = 13, season = Season.SUMMER, year = 1))
                val model = owned(owner, TodayViewModel(todayDependencies(store, guide, preferences) { null }))
                withTimeout(30_000) {
                    model.state.first { it.dateText.isNotEmpty() }
                    model.waitForLoad()
                    model.state.first { it.snapshot != null && it.inSeasonLoaded && !it.isLoading }
                }
                val state = model.state.value
                assertEquals(listOf("Alex"), state.birthdays)
                state to todayItemSprite(guide.itemGraph())
            }
        } finally {
            owner.clear()
            Dispatchers.resetMain()
        }
    }

    /** [model], owned by [store], so clearing the store clears it (`onCleared`, its scope cancelled). */
    private fun owned(store: ViewModelStore, model: TodayViewModel): TodayViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = model as T
        }
        return ViewModelProvider(store, factory)[TodayViewModel::class.java]
    }

    @Composable
    private fun SettledToday(state: TodayUiState, sprite: TodaySprite) {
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

    private companion object {
        /**
         * Hubs draw many sprites nearest-neighbour; Linux CI may sample a source row of a
         * non-integer-scaled sprite differently from macOS (see `ComponentScreenshotTest.MAP_SPRITE`).
         * 0.05% of a 822 by 3000 shot is about 1,200 pixels; a changed row title alone differs by
         * several thousand, so a real change still fails.
         */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
