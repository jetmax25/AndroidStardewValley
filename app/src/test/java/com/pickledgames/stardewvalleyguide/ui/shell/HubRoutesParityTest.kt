package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.SearchProviders
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import com.pickledgames.stardewvalleyguide.ui.search.SearchDestination
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-699: no way into the app ends on a placeholder. Every hub row, every [ShellLink] case (iOS `AppShellRoute`) and
 * every search result kind (`SearchRouting`) lands on its own screen, never "Coming soon". The expected routes are
 * written out here, so a row that opens another row's screen fails too.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class HubRoutesParityTest {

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
        context.getSharedPreferences("hub-routes-parity-test", Context.MODE_PRIVATE),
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
    private lateinit var columns: DetailColumns

    private val hubRows: Map<ShellTab, List<Pair<String, String>>> = mapOf(
        ShellTab.Villagers to listOf(
            "Villagers" to "tab/Villagers/villagers",
            "Gifts" to "tab/Villagers/gifts",
            "Birthdays" to "tab/Villagers/birthdays",
            "Heart Events" to "tab/Villagers/events",
            "Friendship" to "tab/Villagers/friendship",
        ),
        ShellTab.Checklists to listOf(
            "Community Center" to "tab/Checklists/communityCenter",
            "Museum" to "tab/Checklists/museum",
            "Quests" to "tab/Checklists/quests",
            "Secret Notes" to "tab/Checklists/secretNotes",
            "Raccoon Requests" to "tab/Checklists/raccoon",
            "Fishing" to "tab/Checklists/fishing",
            "Cooking" to "tab/Checklists/cooking",
            "Monsters" to "tab/Checklists/monsters",
            "Crafting" to "tab/Checklists/crafting",
            "Books" to "tab/Checklists/books",
            "Perfection" to "tab/Checklists/perfection",
            "Skills" to "tab/Checklists/skills",
            "Achievements" to "tab/Checklists/achievements",
            "Equipment" to "tab/Checklists/equipment",
        ),
        ShellTab.Farm to listOf(
            "Farm Settings" to "tab/Farm/farmSettings",
            "Farms" to "tab/Farm/farms",
            "Import from Save" to "tab/Farm/saveImport",
            "Crops" to "tab/Farm/crops",
            "Machines" to "tab/Farm/machines",
            "Animals" to "tab/Farm/animals",
            "Buildings" to "tab/Farm/buildings",
            "Fish Ponds" to "tab/Farm/fishPonds",
            "Notes & To-dos" to "tab/Farm/notes",
            "Goal Planner" to "tab/Farm/goalPlanner",
            "Crop Planner" to "tab/Farm/cropPlanner",
        ),
        ShellTab.Explore to listOf(
            "Map" to "tab/Explore/map",
            "Ginger Island" to "tab/Explore/island",
            "Cave Guide" to "tab/Explore/caveGuide",
            "Calendar" to "tab/Explore/calendar",
            "Shops" to "tab/Explore/shops",
            "Pro" to "tab/Explore/pro",
            "More" to "tab/Explore/more",
        ),
    )

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            columns = rememberDetailColumns(nav)
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(
                    LocalShellEnvironment provides environment,
                    LocalProServices provides ProServices(FakeProPurchases(), MutableStateFlow(false)),
                ) {
                    StardewShell(farmName = null, navController = nav, detailColumns = columns)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute()?.let(Uri::decode) }

    private fun select(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun assertNotComingSoon(where: String) {
        val pattern = compose.runOnIdle { nav.currentBackStackEntry?.destination?.route }.orEmpty()
        assertTrue("$where opened a Coming soon route: $pattern", "/soon/" !in pattern)
        compose.onNodeWithTag(COMING_SOON_TAG).assertDoesNotExist()
    }

    @Test
    fun everyHubRowOpensItsOwnScreen() {
        showShell()
        for ((tab, rows) in hubRows) {
            assertEquals("$tab has a row this test does not list", rows.map { it.first }, tab.hubRows.map { it.title })
            select(tab)
            for ((title, expected) in rows) {
                compose.onNode(
                    hasContentDescription(title, substring = title == "Farm Settings") and hasClickAction() and
                        hasAnyAncestor(hasTestTag(hubTestTag(tab))),
                ).performScrollTo().performClick()
                compose.waitForIdle()
                assertNotComingSoon("${tab.key} › $title")
                assertEquals("${tab.key} › $title", expected, route())
                back()
                assertEquals("back from $title", tab.rootRoute, route())
            }
        }
    }

    /** iOS `AppShellRoute`, all 11 cases. The `when` does not compile if [ShellLink] gains one. */
    private fun landing(link: ShellLink, fishId: String, cropId: String): String = when (link) {
        ShellLink.Villagers -> ShellRoutes.villagerList(ShellTab.Villagers)
        is ShellLink.Villager -> "tab/Villagers/villager/${link.name}"
        ShellLink.Fishing -> FishingRoutes.hub
        is ShellLink.Fish -> ShellRoutes.item(ShellTab.Checklists, fishId)
        ShellLink.Crops -> CropsRoutes.crops(ShellTab.Farm)
        is ShellLink.Crop -> ShellRoutes.item(ShellTab.Farm, cropId)
        ShellLink.CommunityCenter -> ChecklistsHubRoute.CommunityCenter.route
        is ShellLink.Item -> ShellRoutes.item(ShellTab.Explore, link.id)
        ShellLink.Purchases -> "tab/Explore/pro"
        ShellLink.Today -> ShellTab.Today.rootRoute
        ShellLink.Perfection -> ChecklistsHubRoute.Perfection.route
    }

    @Test
    fun everyShellLinkLandsOnItsScreen() {
        val fish = runBlocking { guideData.fish().rows.first() }
        val crop = runBlocking { guideData.crops().rows.first() }
        // An item that is neither a fish nor a crop, so it opens on Explore.
        val other = "(O)74"
        val links = listOf(
            ShellLink.Villagers, ShellLink.Villager("Abigail"), ShellLink.Fishing, ShellLink.Fish(fish.name),
            ShellLink.Crops, ShellLink.Crop(crop.name), ShellLink.CommunityCenter, ShellLink.Item(other),
            ShellLink.Today, ShellLink.Perfection, ShellLink.Purchases,
        )
        assertEquals("one link per case", 11, links.map { it.javaClass }.toSet().size)
        showShell()
        for (link in links) {
            val target = runBlocking { shellTargetOf(link, guideData) }
            compose.runOnUiThread { nav.openShellLink(target, columns, ShellNavigator(nav)) }
            compose.waitForIdle()
            assertNotComingSoon(link.toString())
            assertEquals(link.toString(), Uri.decode(landing(link, fish.itemId, crop.itemId)), route())
        }
    }

    @Test
    fun noSearchResultOpensComingSoon() {
        val entities = runBlocking { SearchProviders.all(guideData).flatMap { it.searchEntities() } }
        assertEquals("a search kind has no result to check", SearchKind.entries.toSet(), entities.map { it.kind }.toSet())
        val soon = ShellTab.entries.flatMap { tab ->
            entities.filter { SearchRouting.destination(it, tab) is SearchDestination.ComingSoon }.map { "$tab ${it.id}" }
        }
        assertTrue("results that open Coming soon: ${soon.take(20)}", soon.isEmpty())

        // And the screen each kind's route names is a real one, both with and without an item id.
        showShell()
        select(ShellTab.Explore)
        for ((key, entity) in entities.groupBy { it.kind to (it.itemId == null) }.mapValues { it.value.first() }) {
            compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, ShellNavigator(nav)) }
            compose.waitForIdle()
            assertNotComingSoon("search ${key.first} ${entity.id}")
            assertTrue("search ${entity.id} did not leave the hub", route() != ShellTab.Explore.rootRoute)
            compose.runOnUiThread { nav.popBackStack(ShellTab.Explore.rootRoute, inclusive = false) }
            compose.waitForIdle()
        }
    }
}
