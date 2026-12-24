package com.pickledgames.stardewvalleyguide.ads

import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ads.DetailKind.CropPage
import com.pickledgames.stardewvalleyguide.ads.DetailKind.VillagerPage
import com.pickledgames.stardewvalleyguide.ads.DetailKind.VillagerSchedule
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-606: each pop rule of the dwell tracker, over a real `NavHost` with the shell's routes and tabs. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class DetailDwellTrackerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val restoration by lazy { StateRestorationTester(compose) }
    private lateinit var nav: NavHostController
    private var time = 0L
    private val reports = mutableListOf<Pair<DetailKind, Long>>()

    private val today = ShellTab.Today
    private val villagers = ShellTab.Villagers
    private val farm = ShellTab.Farm

    private val list = ShellRoutes.villagerList(villagers)
    private val abigail = ShellRoutes.villager(villagers, "Abigail")
    private val schedule = ShellRoutes.villagerSchedule(villagers, "Abigail")
    private val events = ShellRoutes.villagerEvents(villagers, "Abigail")
    private val item = ShellRoutes.item(villagers, "(O)24")
    private val fruit = CropsRoutes.fruitItem(villagers, "628")

    @Before
    fun setUp() {
        restoration.setContent {
            val controller = rememberNavController()
            nav = controller
            NavHost(controller, startDestination = today.route) {
                ShellTab.entries.forEach { tab ->
                    navigation(route = tab.route, startDestination = tab.rootRoute) {
                        val name = listOf(navArgument(ShellRoutes.NAME) { type = NavType.StringType })
                        listOf(
                            tab.rootRoute,
                            ShellRoutes.villagerList(tab),
                            ShellRoutes.villagerPattern(tab),
                            ShellRoutes.villagerSchedulePattern(tab),
                            ShellRoutes.villagerEventsPattern(tab),
                        ).forEach { route ->
                            composable(route, arguments = if ("{" in route) name else emptyList()) { Box {} }
                        }
                        composable(ShellRoutes.itemPattern(tab)) { Box {} }
                        composable(CropsRoutes.cropPattern(tab)) { Box {} }
                        composable(CropsRoutes.fruitItemPattern(tab)) { Box {} }
                    }
                }
            }
            DisposableEffect(controller) {
                val tracker = DetailDwellTracker(controller, { time }) { kind, millis -> reports += kind to millis }
                tracker.attach()
                onDispose { tracker.detach() }
            }
        }
        compose.waitForIdle()
    }

    private fun go(vararg routes: String) = routes.forEach { route ->
        compose.runOnUiThread { nav.navigate(route) }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { nav.popBackStack() }
        compose.waitForIdle()
    }

    private fun popTo(route: String) {
        compose.runOnUiThread { nav.popBackStack(route, inclusive = false) }
        compose.waitForIdle()
    }

    /** As the tab strip selects a tab. */
    private fun select(tab: ShellTab) {
        compose.runOnUiThread { switch(tab) }
        compose.waitForIdle()
    }

    private fun switch(tab: ShellTab) {
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    private fun wait(seconds: Int) {
        time += seconds * 1_000L
    }

    private fun assertReports(vararg expected: Pair<DetailKind, Int>) =
        assertEquals(expected.map { it.first to it.second * 1_000L }, reports)

    @Test
    fun aPoppedDetailIsReportedWithItsKindAndTime() {
        select(villagers)
        go(list, abigail)
        wait(9)
        back()
        go(abigail, schedule)
        wait(8)
        back()
        assertReports(VillagerPage to 9, VillagerSchedule to 8)

        select(farm)
        go(CropsRoutes.crop(farm, "(O)24"))
        wait(7)
        back()
        assertReports(VillagerPage to 9, VillagerSchedule to 8, CropPage to 7)
    }

    @Test
    fun aScreenThatIsNotATimedDetailReportsNothing() {
        select(villagers)
        go(list, events)
        wait(30)
        back()
        assertReports()
    }

    @Test
    fun beingCoveredReportsNothingAndTheClockRestartsOnTheWayBack() {
        select(villagers)
        go(list, abigail)
        wait(30)
        go(events)
        wait(30)
        assertReports()

        back()
        wait(2)
        back()
        assertReports(VillagerPage to 2)
    }

    @Test
    fun aTabSwitchReportsNothingAndTheClockRestartsOnTheWayBack() {
        select(villagers)
        go(list, abigail)
        wait(30)
        select(farm)
        wait(30)
        assertReports()

        select(villagers)
        wait(3)
        back()
        assertReports(VillagerPage to 3)
    }

    @Test
    fun theAppLeftAndReopenedRestartsTheClock() {
        select(villagers)
        go(list, abigail)
        wait(30)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        wait(30)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        wait(4)
        back()
        assertReports(VillagerPage to 4)
    }

    @Test
    fun aPopOntoAnItemPageReportsNothing() {
        select(villagers)
        go(list, item, abigail)
        wait(30)
        back()
        go(fruit, abigail)
        wait(30)
        back()
        assertReports()
    }

    @Test
    fun aPopPastAnItemPageReportsNothing() {
        select(villagers)
        go(list, item, abigail)
        wait(30)
        popTo(list)
        assertReports()
    }

    /** The item page stays under the screen popped onto, so the pop neither lands on it nor passes it. */
    @Test
    fun aPopAboveAnItemPageIsReported() {
        select(villagers)
        go(item, abigail, schedule)
        wait(8)
        back()
        assertReports(VillagerSchedule to 8)
    }

    @Test
    fun aPopOntoTodayReportsNothing() {
        go(ShellRoutes.villager(today, "Abigail"))
        wait(30)
        back()
        assertReports()

        go(ShellRoutes.villagerList(today), ShellRoutes.villager(today, "Abigail"))
        wait(30)
        popTo(today.rootRoute)
        assertReports()
    }

    /** The shell's pop after a farm switch: the tab left is restored and popped to its root at once. */
    @Test
    fun aFarmSwitchPopReportsNothing() {
        select(villagers)
        go(list, abigail)
        wait(30)
        select(farm)
        wait(30)
        compose.runOnUiThread {
            switch(villagers)
            nav.popBackStack(villagers.rootRoute, inclusive = false)
        }
        compose.waitForIdle()
        assertReports()
    }

    @Test
    fun aPopFollowedAtOnceByAnotherScreenReportsNothing() {
        select(villagers)
        go(abigail)
        wait(30)
        compose.runOnUiThread {
            nav.popBackStack(villagers.rootRoute, inclusive = false)
            nav.navigate(list)
        }
        compose.waitForIdle()
        assertReports()

        // Nor later, when the screen popped onto is at last on top again.
        back()
        assertReports()
    }

    /** ASV-693 18.2.3: the screen popped onto is covered before it resumes, in a later frame than the pop. */
    @Test
    fun aChangeOfTopWhileAReportIsPendingDropsIt() {
        select(villagers)
        go(list, abigail)
        wait(30)
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.popBackStack() }
        compose.mainClock.advanceTimeByFrame()
        assertReports()
        compose.runOnUiThread { nav.navigate(events) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        back()
        assertReports()
    }

    /** ASV-693 18.2.3: a rotation builds the shell again, and the detail page's dwell starts over. */
    @Test
    fun aRotatedDetailPageRestartsItsDwell() {
        select(villagers)
        go(list, abigail)
        wait(30)
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        wait(4)
        back()
        assertReports(VillagerPage to 4)
    }

    @Test
    fun aPopTheAppIsLeftDuringIsNotReportedOnTheWayBack() {
        select(villagers)
        go(list, abigail)
        wait(30)
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { nav.popBackStack() }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.mainClock.autoAdvance = true
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertReports()
    }
}
