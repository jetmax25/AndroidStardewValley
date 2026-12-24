package com.pickledgames.stardewvalleyguide.ui.today

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayDay
import com.pickledgames.stardewvalleyguide.today.TodayDependencies
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-671: the shown Today screen reads the day again on a stored write; a stopped one does not. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TodayChangesTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var loads = 0

    private val owner = object : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }

    private fun move(state: Lifecycle.State) {
        compose.runOnUiThread { owner.registry.currentState = state }
        compose.waitForIdle()
    }

    private fun write() {
        compose.runOnUiThread { assertTrue(changes.tryEmit(Unit)) }
        compose.waitForIdle()
    }

    @Test
    fun aWriteReadsTheDayAgainOnlyWhileTodayIsShown() {
        val model = TodayViewModel(
            TodayDependencies(
                farm = MutableStateFlow(StoredFarm(1, "Hazel", FarmContext.NEW_FARM_DEFAULT)),
                guideData = GuideDataTestFiles.guideData(),
                advanceDay = {},
                loadDay = { date, _ ->
                    loads++
                    TodayDay(date, FarmTodayDataSource.EMPTY_INPUTS)
                },
                sliderPreferences = context.getSharedPreferences("today-changes-test", Context.MODE_PRIVATE),
                toggleTodo = {},
                toggleGoalItem = { _, _ -> },
                openVillager = {},
                openCrops = {},
                openFishing = {},
                openItem = {},
                openFestival = {},
                openSchedule = { _, _ -> },
                changes = changes,
            ),
        )
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                StardewTheme(darkTheme = false, language = "en") { TodayScreen(model) }
            }
        }
        compose.waitForIdle()
        var before = loads
        write()
        assertEquals("a write beside the shown screen", before + 1, loads)

        move(Lifecycle.State.CREATED)
        before = loads
        write()
        assertEquals("a stopped screen", before, loads)

        move(Lifecycle.State.RESUMED)
        assertTrue("shown again", loads > before)
        before = loads
        write()
        assertEquals("and follows writes again", before + 1, loads)
    }
}
