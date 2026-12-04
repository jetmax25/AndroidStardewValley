package com.pickledgames.stardewvalleyguide.ui.crops

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Crops list's goldens (ASV-420): [CropsScreen] on the Spring day-1 farm "Test" with nothing saved, light and dark
 * (the bar with its farm line, the header with the Season pills, the crop rows with their figures and last safe day),
 * and light with the Sort & filter sheet open (`captureScreenRoboImage`, as the sheet is its own window). At xhdpi the
 * 48 dp row sprite is 96 px, a whole multiple of the 16 px art, so the Mac and Linux CI draw the same pixels (LANES
 * rule 4); no threshold. Goldens live in `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class CropsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("crops-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val guideData = GuideDataTestFiles.guideData()
    private lateinit var deps: FarmDependencies

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        deps = FarmDependencies(
            guideData = guideData,
            farmStore = farmStore,
            push = {},
            openItem = {},
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
        )
    }

    @Test fun list_light() = capture("crops_list_light", dark = false)

    @Test fun list_dark() = capture("crops_list_dark", dark = true)

    @Test fun sheet_light() {
        show(dark = false)
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/crops_sheet_light.png")
    }

    private fun capture(name: String, dark: Boolean) {
        show(dark)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun show(dark: Boolean) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = ShellEnvironment(guideData, farmStore, FeedbackComposer(NoMail), farmName = MutableStateFlow("Test Farm"))
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    CropsScreen(deps, ShellTab.Farm)
                }
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(CropsListMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
