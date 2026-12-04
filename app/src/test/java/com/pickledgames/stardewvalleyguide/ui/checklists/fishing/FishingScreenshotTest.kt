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
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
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

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("fishing-screenshot-test", Context.MODE_PRIVATE),
        room.io,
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
            // ASV-352: a composer, so the detail pages draw their bar Report as the shell's do.
            feedback = FeedbackComposer(NoMail),
        )
    }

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

    /**
     * 400 dp at xhdpi is 800 px, the Angler close-up's own width (800 x 400), so the picture draws 1:1 and Linux CI
     * samples the same pixels as the Mac (ASV-335, backlog 9.2.6). At the class's 410 dp it drew 820 wide, a
     * non-integer scale that needed a 0.6% threshold for this shot. Both pictures now match Linux CI exactly; the only
     * pixels CI draws differently are the stats block's small scaled sprites (183 px on the first run), so the shot is
     * held to the same [SPRITES] threshold as the other detail shots.
     */
    @Test
    @Config(qualifiers = "w400dp-h1000dp-xhdpi")
    fun detail_legendary_light() = captureDetail("fish_detail_legendary_light", ANGLER, dark = false, toPictures = true)

    private fun captureDetail(name: String, id: String, dark: Boolean, toPictures: Boolean = false) {
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { FishDetailScreen(deps, ShellTab.Checklists, id) }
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
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", roborazziOptions = SPRITES)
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
                WithTestShell(deps.farmStore, deps.guideData) { FishingScreen(deps, ShellTab.Checklists) }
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

        const val ANGLER = "(O)160"

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
