package com.pickledgames.stardewvalleyguide.ui.calendar

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.calendar.CalendarEngine
import com.pickledgames.stardewvalleyguide.calendar.CalendarModel
import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Calendar's goldens (ASV-506) over the real tables, on a new farm's date (Spring 1, year 1): `calendar_root_light`
 * and `calendar_root_dark` (the controls row, the Festivals row, Upcoming, "Spring · Year 1" with "Next season" alone,
 * the grid with day 1 outlined),, `calendar_root_paged_light` (Summer, with "Previous season", "Next season" and
 * "Back to today"), `calendar_root_narrow_large_text_light` (the grid at 320 dp, text twice the size), and ASV-507's
 * `calendar_day_sheet_light` / `calendar_day_sheet_dark` (Spring 7's sheet over the grid). The farm is the model's no-farm default, so no database is opened; every kind is shown (a fresh
 * options file). The kind sprites are scaled by `StardewArtScaler`'s integer pre-scale, so the shots are exact on every
 * platform: no threshold. `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1120dp-xhdpi")
class CalendarScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("calendar-screenshot-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After
    fun tearDown() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
        scope.cancel()
        prefs.edit().clear().commit()
    }

    @Test fun root_light() = capture("calendar_root_light", dark = false)

    @Test fun root_dark() = capture("calendar_root_dark", dark = true)

    /**
     * ASV-507: Spring 7's sheet over the Calendar (the Queen of Sauce's recipe row, the facts' one card, "Done"), open
     * at half the window (iOS `.medium`), its backdrop filling the sheet below the content. `captureScreenRoboImage`: the
     * sheet is its own window.
     */
    @Test fun day_sheet_light() = capture("calendar_day_sheet_light", dark = false, openDay = SHEET_DAY)

    @Test fun day_sheet_dark() = capture("calendar_day_sheet_dark", dark = true, openDay = SHEET_DAY)

    /** Taller: the paged header's buttons take a second line, and the grid's last week must show. */
    @Test
    @Config(qualifiers = "w411dp-h1240dp-xhdpi")
    fun root_paged_light() = capture("calendar_root_paged_light", dark = false, paged = true)

    /**
     * The grid alone at 320 dp and twice the text size (linear, as `atTheLargestTextSizeTheSeasonButtonsFitTheScreen`):
     * the weekday heads, the day numbers and "+n" overflow their cells, so each shrinks (`CalendarFittingText`, iOS
     * `minimumScaleFactor(0.5)`) and stays on one line.
     */
    @Test
    @Config(qualifiers = "w320dp-h3000dp-xhdpi")
    fun narrow_large_text_light() =
        capture("calendar_root_narrow_large_text_light", dark = false, fontScale = 2f, onlyGrid = true)

    private fun capture(
        name: String,
        dark: Boolean,
        paged: Boolean = false,
        fontScale: Float? = null,
        onlyGrid: Boolean = false,
        openDay: Int? = null,
    ) {
        val guideData = GuideDataTestFiles.guideData()
        val model = runBlocking {
            val tables = CalendarTables(guideData)
            val items = guideData.itemGraph()
            CalendarModel(
                engine = CalendarEngine.from(guideData),
                festivals = FestivalTables.load(guideData),
                shopClosures = tables.shopClosures(),
                recurringEvents = tables.recurringEvents(),
                itemName = { id -> items.item(id)?.name },
                farm = flowOf(null),
                displayOptions = ListDisplayOptionsStore(prefs),
                scope = scope,
            )
        }
        // Paging needs the farm's date read first.
        compose.waitUntil(TIMEOUT) { model.state.value.isLoaded }
        if (paged) model.showNextSeason()
        if (openDay != null) model.select(openDay)
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale ?: density.fontScale)) {
                StardewTheme(darkTheme = dark, language = "en") { CalendarScreen(model, farmName = "Home Farm", coop = null) }
            }
        }
        compose.waitUntil(TIMEOUT) {
            val state = model.state.value
            state.isLoaded && state.isPagedAway == paged &&
                compose.onAllNodes(hasTestTag(CalendarScreenMetric.GRID_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        if (openDay != null) {
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasTestTag(CalendarDaySheetMetric.SHEET_TAG)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            captureScreenRoboImage("src/test/screenshots/$name.png")
            return
        }
        compose.waitForIdle()
        val shot = if (onlyGrid) compose.onNodeWithTag(CalendarScreenMetric.GRID_TAG) else compose.onRoot()
        shot.captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** Spring 7, year 1: the Queen of Sauce's first recipe and the Traveling Cart. */
        const val SHEET_DAY = 7

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
