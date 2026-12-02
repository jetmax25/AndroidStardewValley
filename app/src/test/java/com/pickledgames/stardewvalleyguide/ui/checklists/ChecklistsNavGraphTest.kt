package com.pickledgames.stardewvalleyguide.ui.checklists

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
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellHubs
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellStrings
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-200: the Checklists tab's routes ([checklistsTabDestinations]), the Checklists detail pages on every tab
 * ([checklistDestinations]), the Farm hub's Fish Ponds row, and the item screen's domain button
 * ([ChecklistsRoutes.domainRoute]). Every route is asserted with [ShellNavigator.currentRoute] (the back-stack
 * route with its arguments filled in), never a screen's text, so a screen ticket that replaces a stub never edits
 * this test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class ChecklistsNavGraphTest {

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
        context.getSharedPreferences("checklists-nav-graph-test", Context.MODE_PRIVATE),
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

    @Test
    fun theSlugs_areTheHubRowsInIosOrder() {
        assertEquals(ShellHubs.checklists.map { it.title }, ChecklistsHubRoute.entries.map { it.title })
        assertEquals(
            listOf(
                "communityCenter", "museum", "quests", "secretNotes", "raccoon", "fishing", "cooking",
                "monsters", "crafting", "books", "perfection", "skills", "achievements", "equipment",
            ),
            ChecklistsHubRoute.entries.map { it.slug },
        )
        assertEquals(CommunityCenterRoutes.hub, ChecklistsHubRoute.CommunityCenter.route)
        assertEquals("tab/Checklists/communityCenter/shopping", CommunityCenterRoutes.shopping)
        assertEquals("tab/Checklists/museum", MuseumRoutes.hub)
        assertEquals("tab/Checklists/fishing", FishingRoutes.hub)
        assertEquals("tab/Checklists/cooking", CookingRoutes.hub)
        assertNull(checklistsHubRowRoute(14))
    }

    @Test
    fun eachChecklistsHubRow_opensItsRoute_andBackReturnsToTheHub() {
        showShell()
        tab(ShellTab.Checklists).performClick()
        for (row in ChecklistsHubRoute.entries) {
            compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
            hubRow(ShellTab.Checklists, row.title).performScrollTo().performClick()
            assertEquals(row.title, "tab/Checklists/${row.slug}", route())
            tab(ShellTab.Checklists).assertIsSelected()
            back()
            compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
            assertEquals(ShellTab.Checklists.rootRoute, route())
        }
    }

    @Test
    fun theShoppingList_opensOnTheChecklistsTab() {
        showShell()
        tab(ShellTab.Checklists).performClick()
        push(CommunityCenterRoutes.shopping)
        assertEquals("tab/Checklists/communityCenter/shopping", route())
    }

    @Test
    fun theDetailPages_fromTodayAndExplore_areTheTopRouteOfThatTab_andRoundTripTheirArguments() {
        showShell()
        for (shellTab in listOf(ShellTab.Today, ShellTab.Explore)) {
            tab(shellTab).performClick()
            val key = shellTab.key
            val cases = listOf(
                CommunityCenterRoutes.bundle(shellTab, "Spring Crops Bundle") to "tab/$key/bundle/Spring Crops Bundle",
                CommunityCenterRoutes.bundle(shellTab, "Chef's Bundle") to "tab/$key/bundle/Chef's Bundle",
                CommunityCenterRoutes.standardBundle(shellTab, "Chef's Bundle") to "tab/$key/bundle-record/Chef's Bundle",
                MuseumRoutes.museum(shellTab, "lostbook:1") to "tab/$key/museum/lostbook:1",
                FishingRoutes.fish(shellTab, "(O)128") to "tab/$key/fish/(O)128",
                CookingRoutes.dish(shellTab, "(O)194") to "tab/$key/dish/(O)194",
            )
            for ((pushed, expected) in cases) {
                push(pushed)
                assertEquals(expected, route())
                tab(shellTab).assertIsSelected()
            }
            // Back walks the same tab's stack.
            back()
            assertEquals("tab/$key/fish/(O)128", route())
            // Reselecting the tab returns it to its first screen.
            tab(shellTab).performClick()
        }
    }

    @Test
    fun theFarmHubsFishPondsRow_opensItsRoute_andBackReturnsToTheFarmHub() {
        showShell()
        tab(ShellTab.Farm).performClick()
        assertEquals("Fish Ponds", ShellHubs.farm[ShellHubs.FARM_FISH_PONDS_ROW].title)
        hubRow(ShellTab.Farm, "Fish Ponds").performScrollTo().performClick()
        assertEquals("tab/Farm/fishPonds", route())
        tab(ShellTab.Farm).assertIsSelected()
        back()
        compose.onNodeWithTag(hubTestTag(ShellTab.Farm)).assertIsDisplayed()
        assertEquals(ShellTab.Farm.rootRoute, route())
    }

    @Test
    fun theDomainButton_opensFishingCookingAndMuseumRoutes_andCropsStillOpensComingSoon() {
        showShell()
        tab(ShellTab.Explore).performClick()
        val cases = listOf(
            Triple("(O)128", "Fishing details", "tab/Explore/fish/(O)128"),
            Triple("(O)194", "Cooking details", "tab/Explore/dish/(O)194"),
        )
        for ((itemId, button, expected) in cases) {
            compose.runOnUiThread { navigator().openItem(ShellTab.Explore, itemId) }
            compose.waitUntil(5_000) { compose.onAllNodesWithText(button).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(button).performScrollTo().performClick()
            compose.waitUntil(5_000) { navigator().currentRoute() == expected }
            tab(ShellTab.Explore).assertIsSelected()
        }
        // Parsnip (O)24 is a crop: no Crops screen yet, so Coming soon naming the button.
        compose.runOnUiThread { navigator().openItem(ShellTab.Explore, "(O)24") }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Crops details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Crops details").performScrollTo().performClick()
        compose.waitUntil(5_000) { navigator().currentRoute() == "tab/Explore/soon/named/Crops details" }
        compose.onNodeWithText(ShellStrings.comingSoon("Crops details")).assertIsDisplayed()
    }

    @Test
    fun domainRoute_mapsFishingCookingAndMuseum_byNameOrButtonTitle_andNothingElse() {
        assertEquals("tab/Today/fish/(O)128", android.net.Uri.decode(ChecklistsRoutes.domainRoute(ShellTab.Today, "Fishing", "(O)128")))
        assertEquals(FishingRoutes.fish(ShellTab.Today, "(O)128"), ChecklistsRoutes.domainRoute(ShellTab.Today, "Fishing details", "(O)128"))
        assertEquals(CookingRoutes.dish(ShellTab.Farm, "(O)194"), ChecklistsRoutes.domainRoute(ShellTab.Farm, "Cooking", "(O)194"))
        assertEquals(MuseumRoutes.museum(ShellTab.Explore, "(O)96"), ChecklistsRoutes.domainRoute(ShellTab.Explore, "Museum details", "(O)96"))
        // ASV-300: "Equipment details" opens the item's equipment page, which resolves the item to its row.
        assertEquals("tab/Explore/equipment/item/(O)24", ChecklistsRoutes.domainRoute(ShellTab.Explore, "Equipment details", "(O)24"))
        for (other in listOf("Crops", "Crops details", "Books details")) {
            assertNull(other, ChecklistsRoutes.domainRoute(ShellTab.Explore, other, "(O)24"))
        }
    }

    @Test
    fun dependencies_comeFromTheShell_withItemsAndPushesOnTheOpenersTab() {
        lateinit var deps: ChecklistsDependencies
        compose.setContent {
            nav = rememberNavController()
            CompositionLocalProvider(LocalShellEnvironment provides environment) {
                deps = rememberChecklistsDependencies(ShellTab.Explore, ShellNavigator(nav))
                StardewTheme(darkTheme = false, language = "en") {
                    StardewShell(farmName = null, startTab = ShellTab.Explore, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        assertSame(store, deps.farmStore)
        assertSame(guideData, deps.guideData)
        assertEquals(SpriteResolver.resolve(context, "Fried_Egg"), deps.sprite("Fried_Egg"))
        compose.runOnUiThread { deps.openItem("(O)24") }
        compose.waitUntil(5_000) { navigator().currentRoute() == "tab/Explore/item/(O)24" }
        compose.runOnUiThread { deps.push(FishingRoutes.fish(ShellTab.Explore, "(O)128")) }
        assertEquals("tab/Explore/fish/(O)128", route())
    }
}
