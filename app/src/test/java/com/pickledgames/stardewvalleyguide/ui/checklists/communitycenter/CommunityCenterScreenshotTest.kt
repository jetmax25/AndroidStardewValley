package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterListModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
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
 * The Community Center list's goldens (ASV-211, decision A4): [CommunityCenterScreen] on farm "Test" with Parsnip
 * checked off (so a box shows checked and the Spring Crops plank reads 1 / 4), light and dark on the Standard set; light
 * on the Remixed set (the Remixed line and the slots' "Change"); light with Spring and Missing chosen; and, light and
 * dark, the Joja state (ASV-213) with Bridge Repair checked (the plank reads 115,000g). Same size as
 * the Museum list's (`w410dp-h1000dp-xhdpi`), where the row sprites, the plank and the coin draw at whole multiples
 * (tie-free), so the goldens compare exactly on macOS and Linux CI. Goldens live in `app/src/test/screenshots/`;
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class CommunityCenterScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("cc-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var options: ListDisplayOptionsStore
    private lateinit var deps: ChecklistsDependencies
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        options = ListDisplayOptionsStore(preferences)
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        runBlocking { farmStore.setCompleted(farmId, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true) }
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = GuideDataTestFiles.guideData(),
            listDisplayOptions = options,
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
    }

    @Test fun list_light() = capture("cc_list_light", dark = false)

    @Test fun list_dark() = capture("cc_list_dark", dark = true)

    @Test fun remixed_light() {
        runBlocking { farmStore.updateContext(farmId, FarmContext(remixedBundles = true)) }
        capture("cc_list_remixed_light", dark = false)
    }

    @Test fun springMissing_light() {
        options.save(
            ListDisplayOptions(showCompleted = false).withExtra(CommunityCenterListModel.SEASON_EXTRA, Season.SPRING.raw),
            CommunityCenterListModel.LIST_ID,
        )
        capture("cc_list_spring_missing_light", dark = false)
    }

    @Test fun joja_light() = captureJoja("cc_joja_light", dark = false)

    @Test fun joja_dark() = captureJoja("cc_joja_dark", dark = true)

    private fun captureJoja(name: String, dark: Boolean) {
        runBlocking {
            farmStore.updateContext(farmId, FarmContext(route = FarmRoute.JOJA))
            farmStore.setCompleted(farmId, TrackerDomains.JOJA, "joja-bridge", true)
        }
        capture(name, dark, rowTag = JojaChecklistMetric.ROW_TAG)
    }

    private fun capture(name: String, dark: Boolean, rowTag: String = CommunityCenterListMetric.ROW_TAG) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithTestShell(deps.farmStore, deps.guideData) { CommunityCenterScreen(deps, ShellTab.Checklists) }
            }
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithTag(rowTag).fetchSemanticsNodes().isNotEmpty()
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
