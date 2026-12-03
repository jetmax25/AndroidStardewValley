package com.pickledgames.stardewvalleyguide.ui.farm

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.providers.AnimalSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.BuildingsSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.MachineSearchProvider
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalsRoutes
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesRoutes
import com.pickledgames.stardewvalleyguide.ui.notes.NotesRoutes
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellHubs
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.today.todayDependencies
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-400: sprint 6's routes. The Farm hub's rows ([farmHubRowRoute]), the Farm features' every-tab routes
 * ([farmDestinations]), the machine, animal and building-upgrade search results, an item's "Crops details" and Today's
 * Crops and to-do callbacks. Every route is asserted with [ShellNavigator.currentRoute] (the back-stack route with its
 * arguments filled in), never a screen's text, so the screen tickets that replace the placeholders never edit this test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class SprintSixRoutesTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("sprint-six-routes-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(guideData, store, composer)
    private lateinit var nav: NavHostController

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun navigator() = ShellNavigator(nav)

    private fun route(): String? = compose.runOnIdle { navigator().currentRoute() }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hubRow(tab: ShellTab, title: String) = compose.onNode(
        hasContentDescription(title) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(tab))),
    )

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    private fun searchEntity(entities: List<SearchEntity>, id: String): SearchEntity = entities.single { it.id == id }

    @Test
    fun theFarmHubRows_openTheirRoutesOnTheFarmTab_andFishPondsKeepsItsOwn() {
        showShell()
        tab(ShellTab.Farm).performClick()
        val expected = listOf(
            "Farm Settings" to "tab/Farm/farmSettings",
            "Farms" to "tab/Farm/farms",
            "Import from Save" to "tab/Farm/saveImport",
            "Crops" to "tab/Farm/crops",
            "Machines" to "tab/Farm/machines",
            "Animals" to "tab/Farm/animals",
            "Buildings" to "tab/Farm/buildings",
            "Fish Ponds" to "tab/Farm/fishPonds",
            "Notes & To-dos" to "tab/Farm/notes",
        )
        assertEquals(expected.map { it.first }, ShellHubs.farm.take(expected.size).map { it.title })
        for ((title, route) in expected) {
            compose.onNodeWithTag(hubTestTag(ShellTab.Farm)).assertIsDisplayed()
            // Farm Settings' content description carries the current farm too; with no farm it is the title alone.
            hubRow(ShellTab.Farm, title).performScrollTo().performClick()
            assertEquals(title, route, route())
            tab(ShellTab.Farm).assertIsSelected()
            back()
            assertEquals(ShellTab.Farm.rootRoute, route())
        }
    }

    @Test
    fun theEveryTabPages_pushOnTodayChecklistsAndExplore_andLandOnTheirOwnPattern() {
        showShell()
        for (shellTab in listOf(ShellTab.Today, ShellTab.Checklists, ShellTab.Explore)) {
            tab(shellTab).performClick()
            val key = shellTab.key
            val cases = listOf(
                CropsRoutes.crop(shellTab, "(O)24") to "tab/$key/crop/(O)24",
                CropsRoutes.crops(shellTab) to "tab/$key/crops",
                MachinesRoutes.machine(shellTab, "(BC)12") to "tab/$key/machine/(BC)12",
                AnimalsRoutes.animal(shellTab, "chicken") to "tab/$key/animal/chicken",
                BuildingsRoutes.upgrade(shellTab, "building:coop") to "tab/$key/upgrade/building:coop",
                BuildingsRoutes.buildings(shellTab) to "tab/$key/buildings",
                NotesRoutes.todo(shellTab) to "tab/$key/todo/new",
            )
            for ((pushed, expected) in cases) {
                push(pushed)
                assertEquals(expected, route())
                tab(shellTab).assertIsSelected()
            }
            // Back walks the same tab's stack.
            back()
            assertEquals("tab/$key/buildings", route())
            // Reselecting the tab returns it to its first screen.
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())
        }
    }

    @Test
    fun machineAnimalAndUpgradeSearchResults_openTheirPagesOnTheSearchedTab() {
        val machines = runBlocking { MachineSearchProvider(guideData).searchEntities() }
        val animals = runBlocking { AnimalSearchProvider(guideData).searchEntities() }
        val upgrades = runBlocking { BuildingsSearchProvider(guideData).searchEntities() }
        val animalId = animals.first().id.removePrefix(AnimalSearchProvider.ID_PREFIX)
        showShell()
        for (shellTab in listOf(ShellTab.Checklists, ShellTab.Explore)) {
            tab(shellTab).performClick()
            val key = shellTab.key
            val cases = listOf(
                searchEntity(machines, "machine:(BC)12") to "tab/$key/machine/(BC)12",
                searchEntity(animals, "animal:$animalId") to "tab/$key/animal/$animalId",
                searchEntity(upgrades, "upgrade:building:coop") to "tab/$key/upgrade/building:coop",
            )
            for ((entity, expected) in cases) {
                compose.runOnUiThread { SearchRouting.open(entity, shellTab, navigator()) }
                assertEquals(entity.id, expected, route())
                tab(shellTab).assertIsSelected()
            }
            tab(shellTab).performClick()
        }
    }

    @Test
    fun parsnipsCropsDetails_opensItsCropPage() {
        showShell()
        tab(ShellTab.Checklists).performClick()
        compose.runOnUiThread { navigator().openItem(ShellTab.Checklists, "(O)24") }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Crops details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Crops details").performScrollTo().performClick()
        compose.waitUntil(5_000) { navigator().currentRoute() == "tab/Checklists/crop/(O)24" }
        tab(ShellTab.Checklists).assertIsSelected()
    }

    @Test
    fun todaysCropsAndTodoCallbacks_pushOnTheTodayTab() {
        showShell()
        val today = todayDependencies(
            store = store,
            guideData = guideData,
            sliderPreferences = context.getSharedPreferences("sprint-six-routes-test-today", Context.MODE_PRIVATE),
            navigator = { navigator() },
        )
        compose.runOnUiThread { today.openCrops() }
        assertEquals("tab/Today/crops", route())
        tab(ShellTab.Today).assertIsSelected()
        compose.runOnUiThread { today.openTodo("x") }
        assertEquals("tab/Today/todo/x", route())
        tab(ShellTab.Today).assertIsSelected()
    }

    @Test
    fun farmDependencies_comeFromTheShell_withItemsAndPushesOnTheOpenersTab() {
        lateinit var deps: FarmDependencies
        compose.setContent {
            nav = rememberNavController()
            CompositionLocalProvider(LocalShellEnvironment provides environment) {
                deps = rememberFarmDependencies(ShellTab.Explore, ShellNavigator(nav))
                StardewTheme(darkTheme = false, language = "en") {
                    StardewShell(farmName = null, startTab = ShellTab.Explore, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        assertSame(store, deps.farmStore)
        assertSame(guideData, deps.guideData)
        assertSame(composer, deps.feedback)
        compose.runOnUiThread { deps.openItem("(O)24") }
        compose.waitUntil(5_000) { navigator().currentRoute() == "tab/Explore/item/(O)24" }
        compose.runOnUiThread { deps.push(CropsRoutes.crops(ShellTab.Explore)) }
        assertEquals("tab/Explore/crops", route())
    }
}
