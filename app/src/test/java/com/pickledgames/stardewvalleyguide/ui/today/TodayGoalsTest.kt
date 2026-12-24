package com.pickledgames.stardewvalleyguide.ui.today

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.goals.GoalCheckOff
import com.pickledgames.stardewvalleyguide.goals.GoalData
import com.pickledgames.stardewvalleyguide.goals.GoalKind
import com.pickledgames.stardewvalleyguide.goals.GoalPlanner
import com.pickledgames.stardewvalleyguide.goals.GoalStore
import com.pickledgames.stardewvalleyguide.goals.Goal
import com.pickledgames.stardewvalleyguide.goals.GoalRequirement
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayGoalItem
import com.pickledgames.stardewvalleyguide.today.TodaySectionKind
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.Collections

/**
 * ASV-613: "Goal: today" over the real stores and tables, on a farm at Spring 1, Year 1: the Today cases of iOS
 * `GoalPlannerScreenWiringTests` (at `034ccf35`), through the host's own [todayDependencies].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class TodayGoalsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("today-goals-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmId = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
    private val guideData = GuideDataTestFiles.guideData()
    private val goals = GoalStore(store, farmId)
    private val isPro = MutableStateFlow(true)
    private val spring1 = FarmDate(1, com.pickledgames.stardewvalleyguide.farm.Season.SPRING, 1)
    private lateinit var viewModel: TodayViewModel

    @Before
    fun selectTheFarm() = blocking { store.selectFarm(farmId) }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        todayPreferences(context).edit().clear().commit()
    }

    // region helpers

    /** [runBlocking] that fails after [TIMEOUT] instead of hanging the run. */
    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private suspend fun farm(): StoredFarm = store.farms().first().single { it.id == farmId }

    private fun plan(kind: GoalKind) = blocking {
        goals.add(kind.raw, kind.defaultDeadline?.season, kind.defaultDeadline?.year)
    }

    /** The requirements of [kind]'s plan in Spring, Year 1, as [player] has them. */
    private suspend fun todays(kind: GoalKind, player: ChecklistPlayer = ChecklistPlayer.HOST): List<GoalRequirement> {
        val data = GoalData(store, guideData, farm(), player)
        val plan = GoalPlanner.plan(Goal(kind), spring1, data.requirements(kind), data.milestones(kind))
        return GoalPlanner.todayItems(plan, spring1)
    }

    private fun show(player: ChecklistPlayer = ChecklistPlayer.HOST) {
        compose.setContent {
            viewModel = viewModel(key = "today-goals-test") {
                TodayViewModel(
                    todayDependencies(
                        store, guideData, todayPreferences(context),
                        viewedPlayer = player.viewed(store), player = player, isPro = isPro,
                    ) { null },
                )
            }
            StardewTheme(darkTheme = false, language = "en") { TodayScreen(viewModel) }
        }
        compose.waitForIdle()
        waitForDay()
    }

    /** Fetching nodes runs the main looper, which the view model's loads resume on; reading its state alone does not. */
    private fun waitForDay() = compose.waitUntil(TIMEOUT) {
        nodes(TodayTags.LOADING).isEmpty() && viewModel.state.value.let { !it.isLoading && it.snapshot != null }
    }

    private fun goalItems(): List<TodayGoalItem> = viewModel.state.value.snapshot?.goalItems.orEmpty()

    private fun nodes(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes()

    private fun waitFor(tag: String) = compose.waitUntil(TIMEOUT) { nodes(tag).isNotEmpty() }

    private fun waitGone(tag: String) = compose.waitUntil(TIMEOUT) { nodes(tag).isEmpty() }

    /** Taps the box of a Today row: the row's side padding, then its 44 dp box. */
    private fun tapBox(tag: String) {
        val boxCentre = StardewSpace.xs + 22.dp
        compose.onNodeWithTag(tag).performScrollTo().performTouchInput { click(Offset(boxCentre.toPx(), centerY)) }
    }

    private suspend fun done(domain: String, player: String = ProgressScope.HOST) =
        store.completedIds(farmId, domain, player).first()

    // endregion

    @Test
    fun sectionIsEmptyWhenNotProAndAppearsOnUnlock() {
        plan(GoalKind.COMMUNITY_CENTER)
        isPro.value = false
        show()
        assertEquals(emptyList<TodayGoalItem>(), goalItems())
        assertTrue(nodes(TodayTags.section(TodaySectionKind.GOALS)).isEmpty())

        isPro.value = true

        waitFor(TodayTags.section(TodaySectionKind.GOALS))
        assertTrue(goalItems().any { it.id == PARSNIP && it.goalKind == "communityCenter" })
        assertTrue(goalItems().all { it.goalTitle == "Community Center" })
    }

    @Test
    fun noGoalMeansNoSection() {
        show()
        assertEquals(emptyList<TodayGoalItem>(), goalItems())
        assertTrue(nodes(TodayTags.section(TodaySectionKind.GOALS)).isEmpty())

        // The same screen shows the section once there is a goal (the resume reload).
        plan(GoalKind.COMMUNITY_CENTER)
        compose.runOnIdle { viewModel.reload() }
        waitFor(TodayTags.section(TodaySectionKind.GOALS))
    }

    @Test
    fun goalBoxLeavesTodayAndThePlan() {
        plan(GoalKind.COMMUNITY_CENTER)
        show()
        waitFor(TodayTags.section(TodaySectionKind.GOALS))
        val id = goalItems().first().id
        val row = TodayTags.goal("communityCenter", id)

        tapBox(row)

        waitGone(row)
        waitForDay()
        assertFalse(goalItems().any { it.id == id })
        blocking {
            assertEquals(1, done(TrackerDomains.CC_STANDARD).size)
            assertFalse(todays(GoalKind.COMMUNITY_CENTER).any { it.id == id })
        }
    }

    @Test
    fun sixItemsShowFiveAndOneMore() {
        plan(GoalKind.PERFECTION)
        blocking {
            val checkOff = GoalCheckOff(store, guideData)
            todays(GoalKind.PERFECTION).drop(6).forEach { checkOff(farm(), GoalKind.PERFECTION, it.id) }
            assertEquals(6, todays(GoalKind.PERFECTION).size)
        }
        show()

        waitFor(TodayTags.GOAL_MORE)
        val shown = goalItems().map { nodes(TodayTags.goal(it.goalKind, it.id)).size }
        assertEquals(listOf(1, 1, 1, 1, 1, 0), shown)
        compose.onNodeWithText("1 more in the Goal Planner", useUnmergedTree = true).assertExists()
    }

    /** The Walnut Room is chosen first and is last in [GoalKind]: the stored order decides, not the kinds'. */
    @Test
    fun goalsComeOldestFirst() {
        blocking {
            store.updateContext(farmId) { it.copy(gingerIslandUnlocked = true) }
            val first = IslandTables.of(guideData).parrotUnlocks
            first.forEach { store.setCompleted(farmId, IslandDomains.PARROT_UNLOCKS, it.id, true) }
        }
        plan(GoalKind.WALNUT_ROOM)
        plan(GoalKind.COMMUNITY_CENTER)
        show()

        waitFor(TodayTags.section(TodaySectionKind.GOALS))
        val kinds = goalItems().map { it.goalKind }
        assertEquals(listOf("walnutRoom", "communityCenter"), kinds.distinct())
        assertEquals("the goals are interleaved", kinds.sortedByDescending { it }, kinds)
    }

    /** A co-op farmhand viewed: the rows are read from their progress, and a tick is written as theirs. */
    @Test
    fun aFarmhandsGoalItemsAreReadAndTickedAsTheirs() {
        val coop = CoopTestPlayers(store, preferences, room.scope())
        val player = coop.farmhandViewed(farmId, "farmhand")
        plan(GoalKind.PERFECTION)
        val (hostsOnly, theirs, next) = blocking {
            val rows = todays(GoalKind.PERFECTION).filter { it.id.startsWith("produceShipped|") }.take(3)
            val (first, second, third) = rows.map { it.id.substringAfter('|') }
            store.setCompleted(farmId, PerfectionTrackers.SHIPPED, first, true)
            store.setCompleted(farmId, PerfectionTrackers.SHIPPED, second, true, player.forWrite(farmId))
            Triple(first, second, third)
        }
        show(player)

        waitFor(TodayTags.goal("perfection", "produceShipped|$hostsOnly"))
        assertTrue(nodes(TodayTags.goal("perfection", "produceShipped|$theirs")).isEmpty())

        val row = TodayTags.goal("perfection", "produceShipped|$next")
        tapBox(row)

        waitGone(row)
        blocking {
            assertEquals(setOf(theirs, next), done(PerfectionTrackers.SHIPPED, player.forWrite(farmId)))
            assertEquals(setOf(hostsOnly), done(PerfectionTrackers.SHIPPED))
        }
    }

    /** [TodayRoute] itself, over the shell's environment and the saved Pro flag: the farmhand's goal items. */
    @Test
    fun theRouteShowsAndTicksTheViewedFarmhandsGoalItemsWithPro() {
        val appPreferences = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
        appPreferences.edit().putBoolean(ProEntitlement.KEY, true).commit()
        try {
            val coop = CoopTestPlayers(store, preferences, room.scope())
            val player = coop.farmhandViewed(farmId, "farmhand")
            plan(GoalKind.PERFECTION)
            val (hostsOnly, theirs, next) = blocking {
                val rows = todays(GoalKind.PERFECTION).filter { it.id.startsWith("produceShipped|") }.take(3)
                val (first, second, third) = rows.map { it.id.substringAfter('|') }
                store.setCompleted(farmId, PerfectionTrackers.SHIPPED, first, true)
                store.setCompleted(farmId, PerfectionTrackers.SHIPPED, second, true, player.forWrite(farmId))
                Triple(first, second, third)
            }
            val environment = shellTestEnvironment(guideData, store, coop.coop)
            compose.setContent {
                val navController = rememberNavController()
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewTheme(darkTheme = false, language = "en") { TodayRoute(ShellNavigator(navController)) }
                }
            }

            waitFor(TodayTags.goal("perfection", "produceShipped|$hostsOnly"))
            assertTrue(nodes(TodayTags.goal("perfection", "produceShipped|$theirs")).isEmpty())

            val row = TodayTags.goal("perfection", "produceShipped|$next")
            tapBox(row)

            waitGone(row)
            blocking {
                assertEquals(setOf(theirs, next), done(PerfectionTrackers.SHIPPED, player.forWrite(farmId)))
                assertEquals(setOf(hostsOnly), done(PerfectionTrackers.SHIPPED))
            }
        } finally {
            appPreferences.edit().clear().commit()
        }
    }

    @Test
    fun goalPlanningIsOffTheMainThread() {
        plan(GoalKind.COMMUNITY_CENTER)
        val onMain = Collections.synchronizedList(mutableListOf<Boolean>())
        val day = runBlocking {
            FarmTodayDataSource(store, guideData, farm(), isPro = true, goalProbe = { onMain += it }).day(spring1)
        }
        assertEquals(listOf(false), onMain.toList())
        assertTrue(day.snapshot(900).goalItems.isNotEmpty())
    }

    @Test
    fun aFailedGoalReadEmptiesOnlyThisSection() {
        plan(GoalKind.WALNUT_ROOM)
        val assets = GuideDataTestFiles.assetsDir
        val noWalnuts = GuideData(GuideDataSource { path ->
            if (path == "Walnuts.json") throw IOException("no walnuts") else File(assets, path).inputStream()
        })
        val snapshot = blocking {
            FarmTodayDataSource(store, noWalnuts, farm(), isPro = true).day(spring1).snapshot(900)
        }
        assertEquals(emptyList<TodayGoalItem>(), snapshot.goalItems)
        assertTrue(snapshot.bundleItems.isNotEmpty())
    }

    private companion object {
        const val TIMEOUT = 20_000L
        const val PARSNIP = "Spring Crops Bundle|Parsnip"
    }
}
