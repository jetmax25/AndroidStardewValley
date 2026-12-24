package com.pickledgames.stardewvalleyguide.ui.planner

import android.app.Application
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled
import com.pickledgames.stardewvalleyguide.planner.PlanDraft
import com.pickledgames.stardewvalleyguide.planner.PlanText
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanRow
import com.pickledgames.stardewvalleyguide.planner.SeasonPlanState
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewProGate
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Crop Planner's goldens (ASV-616), light only: the root, the locked Season Plan, an empty plan, a two-line plan with
 * "Commit to farm", the editor, and the two-line plan at 200% text. The states are built here.
 * `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1800dp-xhdpi")
class SeasonPlanScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun root() = capture("crop_planner_root") { CropPlannerContent("Test Farm", {}, {}) }

    @Test
    fun locked() = capture("season_plan_locked") {
        page {
            StardewProGate(
                isPro = false,
                featureName = PlanText.FEATURE_NAME,
                onShowPaywall = {},
                modifier = Modifier.padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
            ) {}
        }
    }

    @Test
    fun empty() = capture("season_plan_empty") { plan(state()) }

    @Test
    fun twoLines() = capture("season_plan_two_lines") { plan(twoLineState()) }

    @Test
    fun twoLines_font200() = capture("season_plan_two_lines_font200", fontScale = 2f) { plan(twoLineState()) }

    @Test
    fun editor() = capture("season_plan_editor") {
        PlantingEditorContent(
            state(),
            FarmCalcBundled.catalog.fertilizers,
            PlantingEditorActions({}, {}, {}),
        )
    }

    private fun state() = SeasonPlanState(
        isLoaded = true,
        isPro = true,
        farmId = 1,
        draft = PlanDraft(cropItemId = "(O)24"),
        cropChoices = listOf("(O)24" to "Parsnip"),
    )

    private fun twoLineState() = state().copy(
        rows = listOf(
            SeasonPlanRow(
                0, "10 Parsnip", "Planted Spring 1 · 1 harvest: Spring 5 · seed 200g · profit 150g", 150, 200, 350,
            ),
            SeasonPlanRow(
                1, "5 Potato", "Planted Spring 1 · 1 harvest: Spring 7 · seed 250g · profit 250g", 250, 250, 500,
            ),
        ),
        totalProfit = 400,
        totalSeedCost = 450,
        totalRevenue = 850,
        canCommit = true,
    )

    @Composable
    private fun page(content: @Composable () -> Unit) =
        PlannerPage(CropPlannerStrings.SEASON_PLAN, "Test Farm", Modifier, content)

    @Composable
    private fun plan(state: SeasonPlanState) = page {
        SeasonPlanContent(
            state = state,
            actions = SeasonPlanActions({}, {}, {}, {}, {}, {}),
            onAddPlanting = {},
            onAskRemove = {},
            modifier = Modifier.padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
        )
    }

    private fun capture(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) { content() }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
