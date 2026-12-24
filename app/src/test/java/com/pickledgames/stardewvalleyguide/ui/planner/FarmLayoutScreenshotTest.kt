package com.pickledgames.stardewvalleyguide.ui.planner

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.planner.CoverageTool
import com.pickledgames.stardewvalleyguide.planner.FarmCoverage
import com.pickledgames.stardewvalleyguide.planner.FarmLayout
import com.pickledgames.stardewvalleyguide.planner.FarmLayoutItemRow
import com.pickledgames.stardewvalleyguide.planner.FarmLayoutState
import com.pickledgames.stardewvalleyguide.planner.GridPoint
import com.pickledgames.stardewvalleyguide.planner.GridSize
import com.pickledgames.stardewvalleyguide.planner.LayoutText
import com.pickledgames.stardewvalleyguide.planner.Placement
import com.pickledgames.stardewvalleyguide.ui.design.PlanGridCell
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlanGrid
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Farm Layout's goldens (ASV-617), light only: an empty 15 × 15, all five tools with tiles both watered and
 * protected, 30 × 30, the lock, and 200% text. `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1600dp-xhdpi")
class FarmLayoutScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test fun empty() = capture("farm_layout_empty", state(15, 15, emptyMap()))

    @Test fun mixed() = capture("farm_layout_mixed", mixedState())

    @Test fun large() = capture(
        "farm_layout_30x30",
        state(
            30, 30,
            mapOf(
                GridPoint(4, 4) to CoverageTool.SCARECROW,
                GridPoint(6, 6) to CoverageTool.IRIDIUM_SPRINKLER,
                GridPoint(29, 29) to CoverageTool.QUALITY_SPRINKLER,
                GridPoint(20, 12) to CoverageTool.SPRINKLER,
            ),
        ),
    )

    @Test fun locked() = capture("farm_layout_locked", state(15, 15, emptyMap()), isPro = false)

    @Test @Config(qualifiers = "w410dp-h2600dp-xhdpi") fun font200() = capture("farm_layout_font200", mixedState(), fontScale = 2f)

    /** 30 wide on a 360 dp phone: the grid alone, each tool's mark on its smallest tiles. */
    @Test
    @Config(qualifiers = "w360dp-h200dp-xxhdpi")
    fun smallMarks() {
        val tiles = CoverageTool.values().withIndex().associate { (n, tool) ->
            GridPoint(2 + 6 * n, 2) to PlanGridCell(mark = LayoutText.mark(tool))
        }
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewPlanGrid(30, 5, tiles, "Layout grid", "30 by 5", "", {}, { _, _ -> }, Modifier.width(336.dp))
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/farm_layout_marks_360dp.png")
    }

    private fun mixedState() = state(
        30, 15,
        mapOf(
            GridPoint(3, 7) to CoverageTool.SCARECROW,
            GridPoint(29, 2) to CoverageTool.DELUXE_SCARECROW,
            GridPoint(5, 6) to CoverageTool.IRIDIUM_SPRINKLER,
            GridPoint(13, 11) to CoverageTool.QUALITY_SPRINKLER,
            GridPoint(12, 3) to CoverageTool.SPRINKLER,
        ),
    )

    private fun state(width: Int, height: Int, placements: Map<GridPoint, CoverageTool>): FarmLayoutState {
        val size = GridSize(width, height)
        val tiles = FarmCoverage.cropTiles(FarmLayout(size, placements.map { Placement(it.value, it.key) }))
        val rows = placements.entries.sortedWith(compareBy({ it.key.y }, { it.key.x })).map { (point, tool) ->
            val covered = FarmCoverage.coverage(tool, point, size).count { it !in placements }
            FarmLayoutItemRow(point, tool, LayoutText.rowTitle(tool, covered), LayoutText.rowSubtitle(point))
        }
        return FarmLayoutState(
            isLoaded = true,
            farmId = 1,
            width = width,
            height = height,
            placements = placements,
            watered = tiles.watered,
            protected = tiles.protected,
            rows = rows,
        )
    }

    private fun capture(name: String, state: FarmLayoutState, isPro: Boolean = true, fontScale: Float = 1f) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    FarmLayoutContent(
                        isPro = isPro,
                        state = state,
                        farmName = "Test Farm",
                        actions = FarmLayoutActions({}, {}, {}, {}, { _, _ -> }, {}, {}),
                    )
                }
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
