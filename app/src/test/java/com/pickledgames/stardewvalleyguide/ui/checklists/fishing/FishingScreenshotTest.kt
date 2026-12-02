package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Fishing list's goldens (ASV-217, decision A4): [FishingScreen] on the Spring farm "Test" with the Sardine caught
 * (so a box shows checked), light and dark with nothing saved, and light with the Sort & filter sheet open (Location,
 * Weather with its Sunny and Rainy art, Time of day; `captureScreenRoboImage`, as the sheet is its own window). ASV-218:
 * the fish detail of the Pufferfish (not caught) light and dark, and the legendary Angler light, scrolled to its two
 * location pictures. Goldens
 * live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class FishingScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("fishing-screenshot-test", Context.MODE_PRIVATE),
    )
    private lateinit var deps: ChecklistsDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        // Sardine, (O)131: a Spring fish.
        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.FISH, "(O)131", true) }
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
    }

    @After
    fun closeDatabase() = db.close()

    @Test fun list_light() = capture("fishing_list_light", dark = false)

    @Test fun list_dark() = capture("fishing_list_dark", dark = true)

    @Test fun sheet_light() {
        show(dark = false)
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/fishing_sheet_light.png")
    }

    @Test fun detail_light() = captureDetail("fish_detail_light", PUFFERFISH, dark = false)

    @Test fun detail_dark() = captureDetail("fish_detail_dark", PUFFERFISH, dark = true)

    @Test fun detail_legendary_light() = captureDetail("fish_detail_legendary_light", ANGLER, dark = false, toPictures = true)

    private fun captureDetail(name: String, id: String, dark: Boolean, toPictures: Boolean = false) {
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                FishDetailScreen(deps, ShellTab.Checklists, id)
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(FishDetailMetric.SCREEN_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        if (toPictures) {
            compose.onNodeWithTag(FishDetailMetric.SCREEN_TAG)
                .performScrollToNode(hasTestTag(FishDetailMetric.PICTURE_TAG))
        }
        compose.waitForIdle()
        val options = if (toPictures) LOCATION_PICTURES else SPRITES
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    private fun capture(name: String, dark: Boolean) {
        show(dark)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun show(dark: Boolean) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                FishingScreen(deps, ShellTab.Checklists)
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(FishingListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val PUFFERFISH = "(O)128"

        /** As `TodayScreenshotTest.SPRITES`: nearest-neighbour sprites may sample differently on Linux CI (70 px seen). */
        val SPRITES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.0005f))

        /**
         * The Angler's close-up (800 x 400 art drawn 820 wide) is scaled by a non-integer factor, nearest-neighbour, and
         * Linux CI picks other source rows: 0.46% of the shot differed on the first CI run, all inside that picture.
         * This threshold applies to this one shot only.
         */
        val LOCATION_PICTURES = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.006f))
        const val ANGLER = "(O)160"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
