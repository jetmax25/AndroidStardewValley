package com.pickledgames.stardewvalleyguide.ui.today

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.today.TodayAggregator
import com.pickledgames.stardewvalleyguide.today.TodaySectionKind
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Today's sections over fixed states (ASV-135): their words, which rows act and how, and the time slider. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class TodaySectionsTest {

    @get:Rule
    val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show(initial: TodayUiState): () -> TodayUiState {
        var state by mutableStateOf(initial)
        val actions = TodaySectionActions(
            onOpenFestival = { calls += "festival:$it" },
            onOpenItem = { calls += "item:$it" },
            onOpenSchedule = { calls += "schedule:${it.villagerId}" },
            onToggleTodo = { calls += "toggleTodo:$it" },
            onOpenTodoRow = { calls += "openTodo:${it.id}" },
            onToggleGoalItem = { calls += "toggleGoal:${it.id}" },
            onSliderTime = {
                calls += "time:$it"
                state = state.copy(sliderTime = it)
            },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                TodayContent(
                    state = state,
                    onNextDay = {},
                    onOpenVillager = {},
                    onOpenItem = {},
                    onOpenCrops = {},
                    onOpenFishing = {},
                    onToggleForageExpanded = {},
                    onToggleForage = {},
                    sections = { TodaySections(state, actions, TodaySpriteByName) },
                )
            }
        }
        return { state }
    }

    private fun description(tag: String, text: String) =
        compose.onNodeWithTag(tag).assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(text)))

    @Test
    fun sliderMovedToTheStepFor1830ReadsItsTime() {
        val state = show(TodaySectionsFixtures.allKinds())
        val step = TodayAggregator.sliderTimes.indexOf(1830)
        assertEquals(75, step)
        compose.onNodeWithTag(TodayTags.TIME_SLIDER).performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
            it(step.toFloat())
        }
        compose.waitForIdle()
        assertEquals(1830, state().sliderTime)
        assertEquals(listOf("time:1830"), calls)
        compose.onNodeWithText("Sunny-day schedule at 6:30 PM").assertExists()
        compose.onNodeWithTag(TodayTags.TIME_SLIDER)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "6:30 PM"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(TodayStrings.TIME)))
    }

    @Test
    fun sliderStartsAtTheStoredTime() {
        show(TodaySectionsFixtures.allKinds())
        compose.onNodeWithText("Sunny-day schedule at 9:00 AM").assertExists()
        compose.onNodeWithTag(TodayTags.TIME_SLIDER)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "9:00 AM"))
    }

    @Test
    fun aClosureRowHasNoClick() {
        show(TodaySectionsFixtures.allKinds())
        val noClick = SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick)
        description(TodayTags.closure("Pierre's General Store"), "Pierre's General Store, ${TodayStrings.CLOSED_TODAY}")
            .assert(noClick)
        // Every other static fact too.
        listOf(TodayTags.CART, TodayTags.queenOfSauce(1), TodayTags.BOOKSELLER, TodayTags.specialOrder("gifts-for-george"), TodayTags.GOAL_MORE)
            .forEach { compose.onNodeWithTag(it).assert(noClick) }
    }

    @Test
    fun cartWithOneItemReadsSingular() {
        show(TodaySectionsFixtures.allKinds(cartCount = 1))
        description(TodayTags.CART, "In town today, 1 bundle item may be in stock")
    }

    @Test
    fun cartWithSeveralItemsReadsPlural() {
        show(TodaySectionsFixtures.allKinds(cartCount = 3))
        description(TodayTags.CART, "In town today, 3 bundle items may be in stock")
    }

    @Test
    fun cartWithNoItemsHasNoSecondLine() {
        show(TodaySectionsFixtures.allKinds(cartCount = 0))
        description(TodayTags.CART, "In town today")
    }

    @Test
    fun oneDayLeftReadsSingular() {
        show(TodaySectionsFixtures.allKinds())
        description(TodayTags.specialOrder("gifts-for-george"), "Gifts for George, 1 day left")
        description(TodayTags.specialOrder("aquatic-overpopulation"), "Aquatic Overpopulation, 5 days left")
    }

    @Test
    fun rowsReadTheirWords() {
        show(TodaySectionsFixtures.allKinds())
        description(TodayTags.queenOfSauce(0), "Stir Fry, New recipe on TV")
        description(TodayTags.queenOfSauce(1), "Rerun, A recipe from an earlier episode")
        description(TodayTags.BOOKSELLER, "The Bookseller may visit")
        description(TodayTags.where("Abigail"), "Abigail, Pierre's General Store")
        description(TodayTags.where("Alex"), "Alex, Not out yet")
        description(TodayTags.bundleItem("(O)24"), "Parsnip, Spring Crops Bundle")
        description(TodayTags.harvest("planting-1"), "Parsnip, Ready to harvest · 12 planted")
        description(TodayTags.harvest("planting-2"), "Cauliflower, Ready to harvest")
        description(TodayTags.todo("seeds"), "Buy Parsnip Seeds, Overdue")
        description(TodayTags.todo("water"), "Water the crops, Due today")
        description(TodayTags.goal("communityCenter", "Spring Crops Bundle|Parsnip"), "Parsnip, Community Center · Spring Crops Bundle")
    }

    @Test
    fun sevenGoalItemsShowFiveAndCountTwo() {
        show(TodaySectionsFixtures.allKinds())
        TodaySectionsFixtures.GOALS.take(5).forEach { compose.onNodeWithTag(TodayTags.goal(it.goalKind, it.id)).assertExists() }
        TodaySectionsFixtures.GOALS.drop(5).forEach { compose.onNodeWithTag(TodayTags.goal(it.goalKind, it.id)).assertDoesNotExist() }
        description(TodayTags.GOAL_MORE, "2 more in the Goal Planner")
    }

    @Test
    fun sectionsFollowTheSnapshotOrderUnderTheirPlanks() {
        show(TodaySectionsFixtures.allKinds())
        val kinds = TodaySectionKind.entries.drop(1)
        val tops = kinds.map { compose.onNodeWithTag(TodayTags.section(it)).fetchSemanticsNode().boundsInRoot.top }
        assertEquals(tops.sorted(), tops)
        kinds.forEach { compose.onNodeWithText(TodayStrings.title(it), useUnmergedTree = true).assertExists() }
        compose.onNodeWithTag(TodayTags.section(TodaySectionKind.BIRTHDAYS)).assertDoesNotExist()
    }

    @Test
    fun noSnapshotNoSections() {
        show(TodaySectionsFixtures.allKinds().copy(snapshot = null))
        TodaySectionKind.entries.forEach { compose.onNodeWithTag(TodayTags.section(it)).assertDoesNotExist() }
    }

    @Test
    fun rowsOpenWhatTheyName() {
        show(TodaySectionsFixtures.allKinds())
        listOf(
            TodayTags.festival("egg-festival"),
            TodayTags.queenOfSauce(0),
            TodayTags.where("Abigail"),
            TodayTags.bundleItem("(O)18"),
            TodayTags.harvest("planting-2"),
            TodayTags.todo("seeds"),
            TodayTags.goal("communityCenter", "Spring Crops Bundle|Parsnip"),
        ).forEach { compose.onNodeWithTag(it).performScrollTo().performClick() }
        compose.waitForIdle()
        assertEquals(
            listOf(
                "festival:egg-festival", "item:(O)606", "schedule:Abigail", "item:(O)18", "item:(O)190",
                "openTodo:seeds", "item:goal-0",
            ),
            calls,
        )
    }

    @Test
    fun aGoalItemWithoutAnItemOpensNothing() {
        show(TodaySectionsFixtures.allKinds())
        val potato = TodaySectionsFixtures.GOALS[3]
        compose.onNodeWithTag(TodayTags.goal(potato.goalKind, potato.id))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun boxesToggleWithoutOpening() {
        show(TodaySectionsFixtures.allKinds())
        // The box is the row's first child: the row's side padding, then a 44 dp box.
        val boxCentre = StardewSpace.xs + 22.dp
        listOf(TodayTags.todo("water"), TodayTags.goal("communityCenter", "Spring Crops Bundle|Green Bean")).forEach { tag ->
            compose.onNodeWithTag(tag).performScrollTo().performTouchInput { click(Offset(boxCentre.toPx(), centerY)) }
        }
        compose.waitForIdle()
        assertEquals(listOf("toggleTodo:water", "toggleGoal:Spring Crops Bundle|Green Bean"), calls)
        assertTrue(calls.none { it.startsWith("item:") || it.startsWith("openTodo:") })
    }
}
