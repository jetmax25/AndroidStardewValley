package com.pickledgames.stardewvalleyguide.ui.explore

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
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.FestivalSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.ShopsSearchProvider
import com.pickledgames.stardewvalleyguide.pro.ProStrings
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import kotlinx.coroutines.flow.MutableStateFlow
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarRoutes
import com.pickledgames.stardewvalleyguide.ui.caveguide.CaveGuideRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.island.IslandRoutes
import com.pickledgames.stardewvalleyguide.ui.map.MapRoutes
import com.pickledgames.stardewvalleyguide.ui.more.MoreRoutes
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellHubs
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellStrings
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shops.ShopsRoutes
import com.pickledgames.stardewvalleyguide.ui.today.todayDependencies
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-500: sprint 7's routes. The Explore hub's rows ([exploreHubRowRoute]), the Explore features' every-tab routes
 * ([exploreDestinations]), the festival and shop search results ([ExploreRoutes.searchRoute]) and Today's festival.
 * Every route is asserted with [ShellNavigator.currentRoute] (the back-stack route with its arguments filled in) and a
 * hub row by its title, never a screen's text, so the screen tickets that replace the placeholders never edit this test
 * (sprint-7a LANES rule 14). **Pro**'s row opens the Pro page (ASV-602).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class SprintSevenRoutesTest {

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
        context.getSharedPreferences("sprint-seven-routes-test", Context.MODE_PRIVATE),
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
                CompositionLocalProvider(
                    LocalShellEnvironment provides environment,
                    LocalProServices provides ProServices(FakeProPurchases(), MutableStateFlow(false)),
                ) {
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

    private fun hubRow(title: String) = compose.onNode(
        hasContentDescription(title) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore))),
    )

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    private fun open(entity: SearchEntity, shellTab: ShellTab) =
        compose.runOnUiThread { SearchRouting.open(entity, shellTab, navigator()) }

    private fun festival(id: String): SearchEntity =
        runBlocking { FestivalSearchProvider(guideData).searchEntities() }.single { it.id == FestivalSearchProvider.ID_PREFIX + id }

    private fun shop(id: String): SearchEntity =
        runBlocking { ShopsSearchProvider(guideData).searchEntities() }.single { it.id == ShopsSearchProvider.ID_PREFIX + id }

    /** Ports the Explore half of iOS `RootTabBarTests.swift:262` and `:311`, by route and row title. */
    @Test
    fun everyExploreRowOpensItsRouteOnTheExploreTab() {
        showShell()
        tab(ShellTab.Explore).performClick()
        val expected = listOf(
            0 to ("Map" to "tab/Explore/map"),
            1 to ("Ginger Island" to "tab/Explore/island"),
            2 to ("Cave Guide" to "tab/Explore/caveGuide"),
            3 to ("Calendar" to "tab/Explore/calendar"),
            4 to ("Shops" to "tab/Explore/shops"),
            6 to ("More" to "tab/Explore/more"),
        )
        for ((row, case) in expected) {
            val (title, route) = case
            assertEquals("row $row's title", title, ShellHubs.explore[row].title)
            compose.onNodeWithTag(hubTestTag(ShellTab.Explore)).assertIsDisplayed()
            hubRow(title).performScrollTo().performClick()
            assertEquals(title, route, route())
            tab(ShellTab.Explore).assertIsSelected()
            back()
            assertEquals(ShellTab.Explore.rootRoute, route())
        }
        // Pro (row 5) opens the Pro page (ASV-602).
        assertEquals("Pro", ShellHubs.explore[5].title)
        hubRow("Pro").performScrollTo().performClick()
        assertEquals("tab/Explore/pro", route())
        compose.onNodeWithText(ProStrings.PRO_TITLE).assertIsDisplayed()
        tab(ShellTab.Explore).assertIsSelected()
    }

    @Test
    fun everyExploreRouteIsOnEveryTab() {
        showShell()
        for (shellTab in ShellTab.entries) {
            tab(shellTab).performClick()
            val key = shellTab.key
            val cases = listOf(
                MapRoutes.map(shellTab) to "tab/$key/map",
                MapRoutes.mapFocus(shellTab, "forage:beach:coral", "forage") to "tab/$key/map?pin=forage:beach:coral&layer=forage",
                IslandRoutes.island(shellTab) to "tab/$key/island",
                CaveGuideRoutes.caveGuide(shellTab) to "tab/$key/caveGuide",
                CaveGuideRoutes.floor(shellTab, "mines", 81) to "tab/$key/caveGuide/floor/mines/81",
                CalendarRoutes.calendar(shellTab) to "tab/$key/calendar",
                CalendarRoutes.festival(shellTab, "luau") to "tab/$key/festival/luau",
                CalendarRoutes.festivals(shellTab) to "tab/$key/festivals",
                ShopsRoutes.shops(shellTab) to "tab/$key/shops",
                ShopsRoutes.shop(shellTab, "blacksmith") to "tab/$key/shop/blacksmith",
                MoreRoutes.more(shellTab) to "tab/$key/more",
            )
            for ((pushed, expected) in cases) {
                push(pushed)
                assertEquals(expected, route())
                tab(shellTab).assertIsSelected()
            }
            // Back walks the same tab's stack.
            back()
            assertEquals(cases[cases.size - 2].second, route())
            // Reselecting the tab returns it to its first screen.
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())
        }
    }

    /** iOS `SearchTests.swift:776` `testALuauSearchOpensTheFestivalsDetail`, the route half. */
    @Test
    fun aFestivalResultOpensItsPageOnTheSearchedTab() {
        val luau = festival("luau")
        showShell()
        for (shellTab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            tab(shellTab).performClick()
            open(luau, shellTab)
            assertEquals("tab/${shellTab.key}/festival/luau", route())
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
        }
    }

    /** iOS `SearchTests.swift:807` `testAFestivalNoLongerInTheTablesFallsBackToTheFestivalList`, the route half. */
    @Test
    fun anUnparsableFestivalIdOpensTheFestivalList() {
        val broken = SearchEntity("luau", SearchKind.FESTIVAL, "Luau", "Summer 11", listOf("Festival"), null)
        showShell()
        for (shellTab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            tab(shellTab).performClick()
            open(broken, shellTab)
            assertEquals("tab/${shellTab.key}/festivals", route())
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
        }
    }

    /** iOS `SearchTests.swift:690` `testABlacksmithSearchReturnsTheShopAndOpensItsStock`, the route half. */
    @Test
    fun aShopResultOpensItsStockOnTheSearchedTab() {
        val blacksmith = shop("blacksmith")
        showShell()
        for (shellTab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            tab(shellTab).performClick()
            open(blacksmith, shellTab)
            assertEquals("tab/${shellTab.key}/shop/blacksmith", route())
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
        }
    }

    /** iOS `SearchTests.swift:706` `testAShopNoLongerInTheTableFallsBackToShops`, the route half. */
    @Test
    fun anUnparsableShopIdOpensShops() {
        val broken = SearchEntity("blacksmith", SearchKind.SHOP, "Blacksmith", null, listOf("Shop"), null)
        showShell()
        for (shellTab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            tab(shellTab).performClick()
            open(broken, shellTab)
            assertEquals("tab/${shellTab.key}/shops", route())
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
        }
    }

    /** iOS `AppShellCoordinator.swift:668-674`: Today's `openFestival` pushes the festival's detail on Today's stack. */
    @Test
    fun todaysFestivalOpensTheFestivalRouteOnToday() {
        showShell()
        val today = todayDependencies(
            store = store,
            guideData = guideData,
            sliderPreferences = context.getSharedPreferences("sprint-seven-routes-test-today", Context.MODE_PRIVATE),
            navigator = { navigator() },
        )
        compose.runOnUiThread { today.openFestival("egg-festival") }
        assertEquals("tab/Today/festival/egg-festival", route())
        tab(ShellTab.Today).assertIsSelected()
    }
}
