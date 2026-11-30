package com.pickledgames.stardewvalleyguide.ui.itemdetail

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.itemdetail.TablePrice
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import kotlinx.coroutines.flow.MutableStateFlow
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-131: the universal item detail over the shipped tables (Parsnip `(O)24`, grown from Parsnip
 * Seeds `(O)472` in spring).
 *
 * Ports of iOS tests that apply to the item screen's own report button (`034ccf35`):
 * - `AppShellTests/ItemDetailTests.testTheReportButtonSendsTheItemContextFromThisStack`
 * - `MoreFeatureTests/FeedbackComposerTests.testReportButtonShowsItsTitleInPlaceOfTheIconAndKeepsItsLabelAndIdentifier`
 *   (the title is the words on screen and the button's TalkBack name)
 * - `MoreFeatureTests/FeedbackComposerTests.testReportButtonInstallsOnceAndLeavesOtherItemsInPlace` (one button)
 *
 * Not ported: `testReportButtonSendsTheContextAsItStandsWhenTapped` and `testReportContextFormatting`
 * (the navigation-bar report button and its `ReportIncorrectInfo.context` helper, which the item
 * screen does not use: its context is the view model's "Item: <name>"), and
 * `testTheRoundReportButtonIsACapsuleAtAnyHeight` (the schedule's floating button, S3).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ItemDetailScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farm = MutableStateFlow(FarmContext(season = Season.SUMMER))
    private val started = mutableListOf<Intent>()
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) {
                started += intent
            }

            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }

    @After
    fun closeDatabase() = db.close()

    private fun viewModel(id: String) = ItemDetailViewModel(
        id,
        farm,
        loadGraph = { guideData.itemGraph() },
        tablePrice = { TablePrice.load(guideData)(it) },
    )

    /** The screen for [id] alone, on a farm whose season is [farm]. */
    private fun show(id: String) {
        val viewModel = viewModel(id)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ItemDetailScreen(viewModel, composer, onOpenItem = {})
            }
        }
        waitFor(text = "Parsnip")
    }

    private fun waitFor(text: String? = null, description: String? = null) = compose.waitUntil(5_000) {
        (text != null && compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) ||
            (description != null && compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty())
    }


    @Test
    fun outOfSeason_showsTheMessageAndTheSwitch_andTogglingListsEverySource() {
        show("(O)24")
        compose.onNodeWithContentDescription("How to get it now").assertIsDisplayed()
        compose.onNodeWithContentDescription("Not in season in Summer. In season: Spring.").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Grow: Parsnip Seeds, Spring").assertCountEquals(0)
        compose.onNodeWithText("Show all seasons").assertIsDisplayed()
        val toggle = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        toggle.assertIsOff()
        toggle.performClick()
        toggle.assertIsOn()
        compose.onNodeWithContentDescription("Grow: Parsnip Seeds, Spring").assertIsDisplayed()
    }

    @Test
    fun inSeason_withNothingMoreToShow_hasNoSwitch() {
        farm.value = FarmContext(season = Season.SPRING)
        show("(O)24")
        waitFor(description = "Grow: Parsnip Seeds, Spring")
        compose.onAllNodesWithText("Show all seasons").assertCountEquals(0)
        compose.onAllNodesWithContentDescription("Not in season in Spring. In season: Spring.").assertCountEquals(0)
    }

    @Test
    fun aFarmSeasonChange_reReadsTheSources() {
        show("(O)24")
        compose.onNodeWithContentDescription("Not in season in Summer. In season: Spring.").assertIsDisplayed()
        farm.value = FarmContext(season = Season.SPRING)
        waitFor(description = "Grow: Parsnip Seeds, Spring")
        compose.onAllNodesWithContentDescription("Not in season in Summer. In season: Spring.").assertCountEquals(0)
        compose.onAllNodesWithText("Show all seasons").assertCountEquals(0)
    }

    @Test
    fun report_sendsTheItemContextToTheComposer() {
        show("(O)24")
        val button = compose.onNodeWithText("Report incorrect info")
        button.performScrollTo().performClick()
        assertEquals(1, started.size)
        assertEquals("Stardew Guide: Incorrect info — Item: Parsnip", started.single().getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(true, started.single().getStringExtra(Intent.EXTRA_TEXT)?.startsWith("Screen and item: Item: Parsnip"))
    }

    @Test
    fun report_isOneButton_namedByItsTitle() {
        show("(O)24")
        compose.onAllNodesWithText("Report incorrect info").assertCountEquals(1)
        compose.onNodeWithText("Report incorrect info")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun aMissingItem_saysItIsNotInTheGuide_withNoReportButton() {
        val viewModel = viewModel("(O)does-not-exist")
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ItemDetailScreen(viewModel, composer, onOpenItem = {})
            }
        }
        waitFor(description = "This item isn't in the guide.")
        compose.onAllNodesWithText("Report incorrect info").assertCountEquals(0)
        compose.onAllNodesWithContentDescription("How to get it now").assertCountEquals(0)
    }

    @Test
    fun aLinkedSource_opensThatItemOnTheSameTab_andBackReturns() {
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), context.getSharedPreferences("item-detail-test", Context.MODE_PRIVATE))
        val environment = ShellEnvironment(guideData, store, composer)
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, startTab = ShellTab.Explore, navController = nav)
                }
            }
        }
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Explore, "(O)24") }
        // No farm: a new farm's spring, when Parsnip grows.
        waitFor(description = "Grow: Parsnip Seeds, Spring")
        compose.onNodeWithContentDescription("Grow: Parsnip Seeds, Spring").performClick()
        waitFor(text = "Parsnip Seeds")
        compose.runOnIdle {
            val entry = nav.currentBackStackEntry!!
            assertEquals("tab/Explore/item/{id}", entry.destination.route)
            assertEquals("(O)472", entry.arguments?.getString("id"))
            assertEquals(ShellTab.Explore.route, entry.destination.parent?.route)
        }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor(description = "Grow: Parsnip Seeds, Spring")
        compose.runOnIdle {
            assertEquals("(O)24", nav.currentBackStackEntry?.arguments?.getString("id"))
        }
    }

    // ASV-132: "Loved by" and "Needed for"

    /** The screen for [id] alone, recording what the links open. */
    private fun showLinks(id: String, title: String, opened: MutableList<String>, villagers: MutableList<String>) {
        val viewModel = viewModel(id)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ItemDetailScreen(viewModel, composer, onOpenItem = { opened += it }, onOpenVillager = { villagers += it })
            }
        }
        waitFor(text = title)
    }

    @Test
    fun neededFor_groupTitlesAreHeadings_andALinkedRowOpensItsItem() {
        val opened = mutableListOf<String>()
        showLinks("(O)24", "Parsnip", opened, mutableListOf())
        compose.onNodeWithContentDescription("Needed for").assertExists()
        compose.onNodeWithContentDescription("Recipes")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithContentDescription("Bundles")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        // A bundle is not an item: no tap.
        compose.onNodeWithContentDescription("Spring Crops Bundle")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        compose.onNodeWithContentDescription("Parsnip Soup").performScrollTo().performClick()
        assertEquals(listOf("(O)199"), opened)
    }

    @Test
    fun lovedBy_aTileOpensItsVillager() {
        val villagers = mutableListOf<String>()
        showLinks("(O)74", "Prismatic Shard", mutableListOf(), villagers)
        compose.onNodeWithContentDescription("Loved by").assertExists()
        compose.onNodeWithContentDescription("Abigail")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performScrollTo()
            .performClick()
        assertEquals(listOf("Abigail"), villagers)
    }

    @Test
    fun nothingNeededAndNoLovers_showsTheMessageAndNoLovedByPlank() {
        showLinks("(O)433", "Coffee Bean", mutableListOf(), mutableListOf())
        compose.onNodeWithContentDescription("Nothing listed in the guide yet.").assertExists()
        compose.onAllNodesWithContentDescription("Loved by").assertCountEquals(0)
    }

    @Test
    fun aLovedByTile_opensTheVillagerOnTheSameTab() {
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), context.getSharedPreferences("item-loved-by-test", Context.MODE_PRIVATE))
        val environment = ShellEnvironment(guideData, store, composer)
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, startTab = ShellTab.Explore, navController = nav)
                }
            }
        }
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Explore, "(O)74") }
        waitFor(description = "Abigail")
        compose.onNodeWithContentDescription("Abigail").performScrollTo().performClick()
        compose.runOnIdle {
            val entry = nav.currentBackStackEntry!!
            assertEquals(ShellRoutes.villagerPattern(ShellTab.Explore), entry.destination.route)
            assertEquals("Abigail", entry.arguments?.getString(ShellRoutes.NAME))
            assertEquals(ShellTab.Explore.route, entry.destination.parent?.route)
        }
    }

    // ASV-133: "Your status" and the domain button

    @Test
    fun aStatusRow_togglesItsCheckOff_andTheDomainButton_opensComingSoonNamingIt() {
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), context.getSharedPreferences("item-status-ui-test", Context.MODE_PRIVATE))
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        val environment = ShellEnvironment(guideData, store, composer)
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, startTab = ShellTab.Explore, navController = nav)
                }
            }
        }
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Explore, "(O)128") }
        waitFor(text = "Fishing details")
        compose.onNodeWithContentDescription("Your status").assertExists()
        compose.onNodeWithContentDescription("Shipped, Not tracked yet").assertExists()

        // The whole row is the toggle (iOS `onOpen: toggle`).
        compose.onNodeWithContentDescription("Caught").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { store.completedIds(farmId, "fish").first() } == setOf("(O)128") }

        compose.onNodeWithText("Fishing details").performScrollTo().performClick()
        waitFor(text = "Coming soon: Fishing details is not in the new app yet.", description = "Coming soon: Fishing details is not in the new app yet.")
        compose.runOnIdle {
            val entry = nav.currentBackStackEntry!!
            assertEquals("tab/Explore/soon/named/{feature}", entry.destination.route)
            assertEquals("Fishing details", entry.arguments?.getString("feature"))
        }
    }
}
