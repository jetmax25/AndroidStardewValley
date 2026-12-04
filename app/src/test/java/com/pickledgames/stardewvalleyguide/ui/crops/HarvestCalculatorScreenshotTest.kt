package com.pickledgames.stardewvalleyguide.ui.crops

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The harvest calculator's goldens (ASV-423): Blueberry planted Summer 1, year 1, light and dark
 * (`harvest_calculator_light`, `harvest_calculator_dark`), tall enough for the whole page. The page draws no sprite of
 * its own (the chips are buttons of words, as iOS's); the planks' sign art and the switches are drawn as on every other
 * golden since ASV-452. Exact, no threshold (LANES rule 4). `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1900dp-xhdpi")
class HarvestCalculatorScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val store = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        context.getSharedPreferences("harvest-calculator-screenshot-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() },
        room.io,
    )
    private val guideData = GuideDataTestFiles.guideData()
    private lateinit var deps: FarmDependencies

    @Before
    fun setUp() {
        runBlocking {
            val id = store.createFarm("Pelican", FarmType.Standard)
            store.updateContext(id) { it.copy(day = 1, season = Season.SUMMER, year = 1) }
        }
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = FarmDependencies(
            guideData = guideData,
            farmStore = store,
            feedback = FeedbackComposer(NoMail),
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
        )
    }

    @Test fun harvestCalculator_light() = capture("harvest_calculator_light", dark = false)

    @Test fun harvestCalculator_dark() = capture("harvest_calculator_dark", dark = true)

    private fun capture(name: String, dark: Boolean) {
        compose.registerIdlingResource(artIdle)
        val environment = ShellEnvironment(guideData, store, FeedbackComposer(NoMail), MutableStateFlow("Pelican Farm"))
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    HarvestCalculatorScreen(deps, ShellTab.Farm, BLUEBERRY)
                }
            }
        }
        waitFor(hasTestTag(HarvestCalculatorMetric.SCREEN_TAG))
        waitFor(hasTestTag(HarvestCalculatorMetric.BEST_USE_ROW_TAG))
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    /** Waits until a node matches [matcher] (the plural fetch: a wait never throws on a missing node). */
    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val BLUEBERRY = "(O)258"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
