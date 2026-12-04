package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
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
 * The bundle screen's goldens (ASV-212, decision A4): [BundleScreen] for the Spring Crops Bundle on farm "Test" with
 * Parsnip checked off (a checked box, the plank at 1 / 4, the season and cart tags, the Details buttons), light and
 * dark on the Standard set; and light on the Remixed set, whose Spring Crops lists six items and says "The game uses 4
 * of these". Same size as the list's goldens (`w410dp-h1000dp-xhdpi`), where the sprites, icons and plank draw at whole
 * multiples, so they compare exactly on macOS and Linux CI. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class BundleScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("cc-bundle-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true) }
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

    @Test fun bundle_light() = capture("cc_bundle_light", dark = false)

    @Test fun bundle_dark() = capture("cc_bundle_dark", dark = true)

    @Test fun remixedPickNote_light() {
        runBlocking { farmStore.updateContext(farmId, FarmContext(remixedBundles = true)) }
        capture("cc_bundle_remixed_pick_note_light", dark = false)
    }

    private fun capture(name: String, dark: Boolean) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { BundleScreen(deps, ShellTab.Checklists, "Spring Crops Bundle") }
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(BundleScreenMetric.ROW_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
