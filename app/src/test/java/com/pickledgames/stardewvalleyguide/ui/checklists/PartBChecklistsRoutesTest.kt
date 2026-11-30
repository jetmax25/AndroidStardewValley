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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.extras.ExtrasRoutes
import com.pickledgames.stardewvalleyguide.ui.extras.FishPondsRoutes
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsRoutes
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNotesRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-240: part B's hub rows (Quests, Secret Notes, Raccoon Requests, Crafting, Books), its detail routes on every
 * tab (crafting, quest, secret note, book, Fish Ponds), its search kinds and the item screen's "Books details".
 * Every route is asserted with [ShellNavigator.currentRoute] (the back-stack route with its arguments filled in),
 * never a screen's text, so a screen ticket that replaces a Coming soon never edits this test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class PartBChecklistsRoutesTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("part-b-checklists-routes-test", Context.MODE_PRIVATE),
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(guideData, store, composer)
    private lateinit var nav: NavHostController

    @After
    fun closeDatabase() = db.close()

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
    fun partBsHubRows_openTheirRoutes_andBackReturnsToTheHub() {
        showShell()
        tab(ShellTab.Checklists).performClick()
        val rows = listOf(
            "Quests" to "tab/Checklists/quests",
            "Secret Notes" to "tab/Checklists/secretNotes",
            "Raccoon Requests" to "tab/Checklists/raccoon",
            "Crafting" to "tab/Checklists/crafting",
            "Books" to "tab/Checklists/books",
        )
        for ((title, expected) in rows) {
            compose.onNodeWithTag(hubTestTag(ShellTab.Checklists)).assertIsDisplayed()
            hubRow(ShellTab.Checklists, title).performScrollTo().performClick()
            assertEquals(title, expected, route())
            tab(ShellTab.Checklists).assertIsSelected()
            back()
            assertEquals(ShellTab.Checklists.rootRoute, route())
        }
        assertEquals("tab/Checklists/quests", QuestsRoutes.hub)
        assertEquals("tab/Checklists/secretNotes", SecretNotesRoutes.hub)
        assertEquals("tab/Checklists/crafting", CraftingRoutes.hub)
        assertEquals("tab/Checklists/books", ExtrasRoutes.books)
        assertEquals("tab/Checklists/raccoon", ExtrasRoutes.raccoon)
    }

    @Test
    fun theFarmHubsFishPondsRow_stillOpensItsRoute() {
        showShell()
        tab(ShellTab.Farm).performClick()
        hubRow(ShellTab.Farm, "Fish Ponds").performScrollTo().performClick()
        assertEquals("tab/Farm/fishPonds", route())
        assertEquals(FishPondsRoutes.hub(ShellTab.Farm), ChecklistsRoutes.fishPonds(ShellTab.Farm))
    }

    @Test
    fun partBsDetailRoutes_pushOnTodayExploreAndFarm_andRoundTripTheirArguments() {
        showShell()
        for (shellTab in listOf(ShellTab.Today, ShellTab.Explore, ShellTab.Farm)) {
            tab(shellTab).performClick()
            val key = shellTab.key
            val cases = listOf(
                CraftingRoutes.recipe(shellTab, "(BC)10") to "tab/$key/crafting/(BC)10",
                QuestsRoutes.quest(shellTab, "a-dark-reagent") to "tab/$key/quest/a-dark-reagent",
                SecretNotesRoutes.note(shellTab, "note-1") to "tab/$key/secretNote/note-1",
                ExtrasRoutes.book(shellTab, "price-catalogue") to "tab/$key/book/price-catalogue",
                FishPondsRoutes.hub(shellTab) to "tab/$key/fishPonds",
                FishPondsRoutes.list(shellTab, "all") to "tab/$key/fishPonds/list/all",
                FishPondsRoutes.pond(shellTab, "goby") to "tab/$key/fishPonds/pond/goby",
            )
            for ((pushed, expected) in cases) {
                push(pushed)
                assertEquals(expected, route())
                tab(shellTab).assertIsSelected()
            }
            back()
            assertEquals("tab/$key/fishPonds/list/all", route())
            tab(shellTab).performClick()
        }
        assertEquals("tab/Today/quest/a%20b%2Fc", QuestsRoutes.quest(ShellTab.Today, "a b/c"))
    }

    @Test
    fun partBsChecklistsOnlyPages_openOnTheChecklistsTab_besideTheirDetailRoutes() {
        showShell()
        tab(ShellTab.Checklists).performClick()
        val cases = listOf(
            CraftingRoutes.materials to "tab/Checklists/crafting/materials",
            CraftingRoutes.recipe(ShellTab.Checklists, "(BC)10") to "tab/Checklists/crafting/(BC)10",
            QuestsRoutes.orders("qi") to "tab/Checklists/quests/orders/qi",
            ExtrasRoutes.raccoonRequest("request-1") to "tab/Checklists/raccoon/request-1",
            SecretNotesRoutes.museum to "tab/Checklists/museum",
            CraftingRoutes.villager(ShellTab.Checklists, "Robin") to "tab/Checklists/villager/Robin",
        )
        for ((pushed, expected) in cases) {
            push(pushed)
            assertEquals(expected, route())
        }
    }

    @Test
    fun partBsSearchResults_openTheirRoutes_onTheSearchedTab() {
        showShell()
        val results = listOf(
            SearchEntity("crafting:(BC)10", SearchKind.CRAFTING, "Furnace", null, emptyList(), null) to "crafting/(BC)10",
            SearchEntity("quest:a-curious-substance", SearchKind.QUEST, "A Curious Substance", null, emptyList(), null) to
                "quest/a-curious-substance",
            SearchEntity("secretNote:note-3", SearchKind.SECRET_NOTE, "Secret Note #3", null, emptyList(), null) to
                "secretNote/note-3",
        )
        for (shellTab in listOf(ShellTab.Explore, ShellTab.Farm)) {
            tab(shellTab).performClick()
            for ((entity, expected) in results) {
                compose.runOnUiThread { SearchRouting.open(entity, shellTab, navigator()) }
                assertEquals(entity.id, "tab/${shellTab.key}/$expected", route())
            }
            tab(shellTab).performClick()
        }
    }

    @Test
    fun theBooksDetailsButton_opensTheBooksPage() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { navigator().openItem(ShellTab.Explore, "(UNSOURCED)PriceCatalogue") }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Books details").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Books details").performScrollTo().performClick()
        compose.waitUntil(5_000) { navigator().currentRoute() == "tab/Explore/book/price-catalogue" }
        tab(ShellTab.Explore).assertIsSelected()
    }

    @Test
    fun domainRoute_booksMapsEveryBooksRowsItemToItsId_andNothingElse() {
        val rows = runBlocking { guideData.untypedTable("Books.json").rows }
        assertEquals(26, rows.size)
        for (row in rows) {
            val itemId = row["itemId"] as String
            assertEquals(itemId, ExtrasRoutes.book(ShellTab.Today, row["id"] as String), ChecklistsRoutes.domainRoute(ShellTab.Today, "Books details", itemId))
        }
        assertEquals("tab/Explore/book/price-catalogue", ChecklistsRoutes.domainRoute(ShellTab.Explore, "Books", "(UNSOURCED)PriceCatalogue"))
        for (notABook in listOf("(O)24", "(UNSOURCED)", "PriceCatalogue", "(UNSOURCED)priceCatalogue")) {
            assertNull(notABook, ChecklistsRoutes.domainRoute(ShellTab.Today, "Books details", notABook))
        }
        assertEquals(ShellRoutes.villager(ShellTab.Today, "Robin"), CraftingRoutes.villager(ShellTab.Today, "Robin"))
    }
}
