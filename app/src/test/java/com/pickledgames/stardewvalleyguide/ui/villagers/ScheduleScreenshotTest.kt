package com.pickledgames.stardewvalleyguide.ui.villagers

import android.app.Application
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleResolver
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleScreenModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Schedule screen's goldens (ASV-174, decision A4): Abigail on the farm "Test" on Summer 3 (a Wednesday), light and
 * dark (`schedule_{light,dark}`: Summer and Wed on, her Wednesday card); light with the Sort & filter sheet open
 * (`schedule_sheet_light`: Weather, Variants, Bus repaired, Green Rain, Married to Abigail; `captureScreenRoboImage`, as
 * the sheet is its own window); and light with Rain on (`schedule_alternatives_light`: her two rainy-day options with
 * "or (game picks)" between). Since ASV-351 the bar carries the Report button (text only). Goldens live in
 * `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 *
 * The screen draws no sprite (its pills carry no art, and the cards are text), so no nearest-neighbour sample can land on
 * a pixel edge and every golden compares exactly; the backdrop is the blurred art every list screen's goldens already
 * compare exactly.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class ScheduleScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val schedules = runBlocking { GuideDataTestFiles.guideData().schedules().rows }

    /** Nothing left decoding when the screen goes away: a stuck [StardewArtCache] would stall later screenshot tests. */
    @After
    fun waitForArt() {
        compose.waitUntil(ART_TIMEOUT_MS) { StardewArtCache.isIdle }
    }

    @Test fun light() = capture("schedule_light", dark = false)

    @Test fun dark() = capture("schedule_dark", dark = true)

    @Test fun alternatives_light() = capture("schedule_alternatives_light", dark = false) { it.setRain(true) }

    @Test fun sheet_light() {
        show(dark = false)
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true) and hasClickAction())
            .performClick()
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodesWithTag(StardewFilterSheetMetric.TEST_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/schedule_sheet_light.png")
    }

    private fun capture(name: String, dark: Boolean, change: (ScheduleScreenModel) -> Unit = {}) {
        show(dark, change)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun show(dark: Boolean, change: (ScheduleScreenModel) -> Unit = {}) {
        compose.registerIdlingResource(artIdle)
        val model = ScheduleScreenModel(
            villagerId = ABIGAIL,
            villagerName = ABIGAIL,
            resolver = ScheduleResolver(schedules),
            farm = FarmContext(season = Season.SUMMER, day = 3),
        ).also(change)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                ScheduleList(model = model, title = ScheduleStrings.title(ABIGAIL), farmName = FARM, onReport = {})
            }
        }
        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodesWithTag(ScheduleMetric.LIST_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private companion object {
        const val ABIGAIL = "Abigail"
        const val FARM = "Test Farm"
        const val TIMEOUT_MS = 5_000L
        const val ART_TIMEOUT_MS = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
