package com.pickledgames.stardewvalleyguide.ui.perfection

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.ShippedProgress
import com.pickledgames.stardewvalleyguide.skills.SkillsData
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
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
 * The Perfection screen's goldens (ASV-320, decision A4) on farm "Test": a fresh farm light and dark, and light with a
 * few categories ticked (Farming at 10, two friends at 10 hearts, Parsnip shipped, one dish cooked). Goldens live in
 * `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1600dp-xhdpi")
class PerfectionScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = room.db
    private val guideData: GuideData = GuideDataTestFiles.guideData()
    private val farmStore = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("perfection-screenshot-test", Context.MODE_PRIVATE),
        room.io,
    )
    private lateinit var deps: ChecklistsDependencies
    private var farmId: Long = 0

    @Before
    fun setUp() {
        val preferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        deps = ChecklistsDependencies(
            farmStore = farmStore,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard, day = 1, season = "spring"))
    }

    @Test fun fresh_light() = capture("perfection_light", dark = false)

    @Test fun fresh_dark() = capture("perfection_dark", dark = true)

    @Test fun progress_light() {
        runBlocking {
            SkillsProgress(farmStore, farmId, SkillsData.load(guideData).professions).setLevel("farming", SkillsProgress.MAX_LEVEL)
            farmStore.setValue(farmId, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail", 10)
            farmStore.setValue(farmId, TrackerDomains.FRIENDSHIP_HEARTS, "Linus", 10)
            ShippedProgress(farmStore, farmId).toggle("parsnip")
            val dish = Dish.of(CookingModel.dishRows(guideData).first(), isCompleted = false).entityId
            farmStore.toggleCompleted(farmId, TrackerDomains.COOKED_DISHES, dish)
        }
        capture("perfection_progress_light", dark = false, farmer = "5 / 25")
    }

    private fun capture(name: String, dark: Boolean, farmer: String = "0 / 25") {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        val environment = shellTestEnvironment(deps.guideData, farmStore)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") {
                WithShellEnvironment(environment) { PerfectionScreen(deps) }
            }
        }
        val row = PerfectionTags.category(PerfectionCategoryKind.FARMER_LEVEL)
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(PerfectionTags.NEXT_STEP)).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasTestTag(row)).fetchSemanticsNodes().any { node ->
                    node.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }
                        ?.joinToString().orEmpty().contains(farmer)
                }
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
