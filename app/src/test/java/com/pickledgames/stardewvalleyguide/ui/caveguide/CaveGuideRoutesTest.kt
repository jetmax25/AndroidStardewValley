package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.MinesHomeModel
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-569: the Cave Guide's routes through the shell over the bundled tables. Ports by name iOS
 * `SkullCavernScreenTests.swift:58` `testActivatingEachRootRowPushesItsOwnScreen`, `MinesScreenTests.swift:87`
 * `testTheFourBrowseRowsOpenTheirOwnScreens` and `Packages/AppShell/Tests/AppShellTests/MonstersWiringTests.swift:101`
 * `testACaveGuideMonsterNameOpensItsDetailOnTheSameStack` at `034ccf35`. iOS asserts `nav.viewControllers.count` and the
 * pushed controller's title; here every push is asserted with [ShellNavigator.currentRoute] and the pushed bar's title
 * (Coming soon, until ASV-570 / 571 / 574 / 578 / 579 replace each placeholder).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class CaveGuideRoutesTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("cave-guide-routes-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private lateinit var nav: NavHostController

    @Before
    fun setUp() {
        val farm = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    private fun showShell() {
        val environment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope(), null)
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { StardewShell(farmName = null, navController = nav) }
            }
        }
        compose.waitForIdle()
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(message: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition() }
        } catch (e: Throwable) {
            fail("$message (${e::class.simpleName}: ${e.message?.take(300)})")
        }
    }

    private fun waitForBar(title: String) =
        waitFor("no bar \"$title\" (route ${route()})") {
            exists(hasContentDescription(title, substring = true) and isHeading())
        }

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun openRoot(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        push(CaveGuideRoutes.caveGuide(tab))
        waitForBar(CaveGuideRoot.TITLE)
        waitFor("the root's rows are not drawn") { exists(hasTestTag(CaveGuideRootTags.row(CaveGuideRoot.Destination.MINES))) }
    }

    /** The y of the root row [destination]'s node: rows are listed top to bottom. */
    private fun top(destination: CaveGuideRoot.Destination): Float =
        compose.onNodeWithTag(CaveGuideRootTags.row(destination)).fetchSemanticsNode().positionInRoot.y

    /**
     * iOS `testActivatingEachRootRowPushesItsOwnScreen`: the root lists "The Mines", "Skull Cavern", "Volcano Dungeon",
     * "Forge", "Secret areas" in order, and activating each pushes its own screen, whose bar title is the row's title;
     * on the Explore tab and on the Villagers tab, each on its own tab's graph.
     */
    @Test
    fun activatingEachRootRowPushesItsOwnScreen() {
        assertEquals(
            listOf("The Mines", "Skull Cavern", "Volcano Dungeon", "Forge", "Secret areas"),
            CaveGuideRoot.rows.map { it.title },
        )
        showShell()
        val routes = mapOf(
            CaveGuideRoot.Destination.MINES to "mines",
            CaveGuideRoot.Destination.SKULL_CAVERN to "skull",
            CaveGuideRoot.Destination.VOLCANO to "volcano",
            CaveGuideRoot.Destination.FORGE to "forge",
            CaveGuideRoot.Destination.SECRET_AREAS to "secretAreas",
        )
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            openRoot(tab)
            assertEquals("tab/${tab.key}/caveGuide", route())
            val tops = CaveGuideRoot.rows.map { top(it.destination) }
            assertEquals("the rows are not drawn top to bottom: $tops", tops.sorted(), tops)
            for (row in CaveGuideRoot.rows) {
                compose.onNodeWithTag(CaveGuideRootTags.row(row.destination)).performClick()
                assertEquals("${row.title} on ${tab.key}", "tab/${tab.key}/caveGuide/${routes.getValue(row.destination)}", route())
                waitForBar(row.title)
                back()
                assertEquals("tab/${tab.key}/caveGuide", route())
                waitForBar(CaveGuideRoot.TITLE)
            }
        }
    }

    /**
     * iOS `testTheFourBrowseRowsOpenTheirOwnScreens`: the Mines home's Browse rows "Floor browser", "Treasure",
     * "Resource finder" and "Prep checklist" each push their route, whose bar title is the row's title.
     */
    @Test
    fun theFourBrowseRowsOpenTheirOwnScreens() {
        assertEquals(
            listOf("Floor browser", "Treasure", "Resource finder", "Prep checklist"),
            MinesHomeModel.BROWSE_ROWS.map { it.title },
        )
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        push(CaveGuideRoutes.mines(ShellTab.Explore))
        waitForBar("The Mines")
        val expected = mapOf(
            MinesHomeModel.Destination.FLOOR_BROWSER to "tab/Explore/caveGuide/floors",
            MinesHomeModel.Destination.TREASURE to "tab/Explore/caveGuide/treasure",
            MinesHomeModel.Destination.RESOURCE_FINDER to "tab/Explore/caveGuide/finder",
            MinesHomeModel.Destination.PREP to "tab/Explore/caveGuide/prep",
        )
        for (row in MinesHomeModel.BROWSE_ROWS) {
            waitFor("${row.title}'s row is not drawn") { exists(hasTestTag(MinesHomeTags.browse(row.destination))) }
            compose.onNodeWithTag(MinesHomeTags.browse(row.destination)).performClick()
            assertEquals(row.title, expected.getValue(row.destination), route())
            waitForBar(row.title)
            back()
            assertEquals("tab/Explore/caveGuide/mines", route())
            waitForBar("The Mines")
        }
    }

    /**
     * iOS `testACaveGuideMonsterNameOpensItsDetailOnTheSameStack`: on the Mines home at floor 0 a floor row's "Show
     * Green Slime" action pushes the monster's page on the same tab, and the same on the Villagers tab; an id the
     * monster table does not hold pushes nothing (iOS `showMonster("not-a-monster")`).
     */
    @Test
    fun aMonsterNameOpensItsDetailOnTheSameStack() {
        showShell()
        for (tab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
            push(CaveGuideRoutes.mines(tab))
            waitForBar("The Mines")
            waitFor("no floor rows") { exists(hasTestTag(MinesFloorRowTags.floor(1))) }
            val show = (1..5).firstNotNullOfOrNull { floor ->
                compose.onNodeWithTag(MinesFloorRowTags.floor(floor)).fetchSemanticsNode()
                    .config.getOrNull(SemanticsActions.CustomActions).orEmpty().firstOrNull { it.label == "Show Green Slime" }
            }
            assertNotNull("no floor among the next five offers \"Show Green Slime\"", show)
            compose.runOnIdle { show!!.action() }
            compose.waitForIdle()
            assertEquals(MonstersRoutes.monster(tab, "green-slime"), route())
            back()
            assertEquals(CaveGuideRoutes.mines(tab), route())
        }
        val tables = runBlocking { CaveGuideTables.of(guideData) }
        val pushes = mutableListOf<String>()
        pushMonster(tables, ShellTab.Explore, "not-a-monster") { pushes += it }
        assertTrue("an unknown id pushed ${pushes}", pushes.isEmpty())
        pushMonster(tables, ShellTab.Explore, "green-slime") { pushes += it }
        assertEquals(listOf("tab/Explore/monster/green-slime"), pushes)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
