package com.pickledgames.stardewvalleyguide.ui.goals

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.goals.Goal
import com.pickledgames.stardewvalleyguide.goals.GoalDeadline
import com.pickledgames.stardewvalleyguide.goals.GoalKind
import com.pickledgames.stardewvalleyguide.goals.GoalMilestone
import com.pickledgames.stardewvalleyguide.goals.GoalPlanner
import com.pickledgames.stardewvalleyguide.goals.GoalPlannerModel
import com.pickledgames.stardewvalleyguide.goals.GoalPlannerState
import com.pickledgames.stardewvalleyguide.goals.GoalRequirement
import com.pickledgames.stardewvalleyguide.goals.GoalStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Goal Planner's goldens (ASV-612), light only: locked, a goal not planned yet (its deadline card and "Plan it"), a
 * plan with every section (At risk, the current season's checkable row, a later season's row "not in season yet", No
 * known source, Locked, Milestones) and the same at 200% text. The states are built here, with [GoalPlanner] and [GoalPlannerModel.sections],
 * so one screen holds every section. At xhdpi each sprite goes through `StardewArtScaler`, so the Mac and Linux CI draw
 * the same pixels. `./gradlew recordRoborazziDebug` rewrites them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h2000dp-xhdpi")
class GoalPlannerScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test fun locked() = capture("goal_planner_locked", state(isPro = false))

    @Test fun notPlanned() = capture("goal_planner_not_planned", state())

    @Test fun planned() {
        capture("goal_planner_planned", plannedState())
        compose.onNodeWithContentDescription(GoalStrings.NOT_YET_NOTE, substring = true).assertExists()
    }

    @Test fun planned_font200() = capture("goal_planner_planned_font200", plannedState(), fontScale = 2f)

    private fun state(isPro: Boolean = true) = GoalPlannerState(
        isPro = isPro,
        isLoading = false,
        hasLoaded = true,
        selectedKind = GoalKind.COMMUNITY_CENTER,
        draftSeason = Season.WINTER,
        draftYear = 1,
        plan = null,
        sections = emptyList(),
    )

    private fun plannedState(): GoalPlannerState {
        fun item(
            name: String, itemId: String?, group: String, seasons: Set<Season>, locked: String? = null,
        ) = GoalRequirement("$group|$name", name, itemId, group, seasons, isComplete = false, lockedReason = locked)
        val today = FarmDate(day = 1, season = Season.SPRING, year = 1)
        val plan = GoalPlanner.plan(
            Goal(GoalKind.COMMUNITY_CENTER, GoalDeadline(Season.SUMMER, 1)),
            today,
            listOf(
                item("Pufferfish", "(O)128", "Specialty Fish Bundle", setOf(Season.SUMMER)),
                item("Snow Yam", "(O)416", "Winter Foraging Bundle", setOf(Season.WINTER)),
                item("Parsnip", "(O)24", "Spring Crops Bundle", setOf(Season.SPRING)),
                item("2,500g", null, "2,500 Bundle", emptySet()),
                item("Caviar", "(O)445", "The Missing Bundle", Season.entries.toSet(), "Needs: Community Center complete"),
            ),
            listOf(GoalMilestone("m", "Walnuts found", 3, 100)),
        )
        return state().copy(plan = plan, sections = GoalPlannerModel.sections(plan, today))
    }

    private fun capture(name: String, state: GoalPlannerState, fontScale: Float = 1f) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    GoalPlannerContent(
                        state = state,
                        isFirstLoad = false,
                        farmName = "Test Farm",
                        sprite = { _, name -> name },
                        actions = NO_ACTIONS,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        val NO_ACTIONS = GoalPlannerActions({}, {}, { _, _ -> }, {}, { _, _ -> }, {}, {}, {})

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
