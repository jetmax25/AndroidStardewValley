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
import com.pickledgames.stardewvalleyguide.testing.WideWindows

/**
 * The split shell's goldens (ASV-670): Today and the Villagers and Farm hubs beside the sidebar on a tablet, and Today
 * on an unfolded foldable. Hosted as `ShellScreenshotTest` hosts the tabs, with its settled Today.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = WideWindows.TABLET)
class SplitShellScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @Test fun today_tablet() = capture(ShellTab.Today, "split_today_tablet")

    @Test fun villagersHub_tablet() = capture(ShellTab.Villagers, "split_villagers_hub_tablet")

    @Test fun farmHub_tablet() = capture(ShellTab.Farm, "split_farm_hub_tablet")

    @Test
    @Config(qualifiers = WideWindows.FOLDABLE)
    fun today_foldable() = capture(ShellTab.Today, "split_today_foldable")

    private fun capture(tab: ShellTab, name: String) {
        val today = if (tab == ShellTab.Today) settledToday() else null
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewShell(
                    farmName = "Sunny Farm",
                    startTab = tab,
                    todayRoot = { today?.let { (state, sprite) -> SettledToday(state, sprite) } },
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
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
        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
