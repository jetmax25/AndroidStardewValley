package com.pickledgames.stardewvalleyguide.ui.itemdetail

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailViewModel
import com.pickledgames.stardewvalleyguide.itemdetail.TablePrice
import com.pickledgames.stardewvalleyguide.map.MapFocus
import com.pickledgames.stardewvalleyguide.map.MapLayer
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.TodoGroup
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.notes.TodoRecord
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.notes.TodosListModel
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
 * ASV-430 ports `AppShellTests/NotesWiringTests` `testAddToTodoOnItemDetailAddsOneToDoUnderNoDate` and
 * `testAddToTodoIsHiddenForAnUnsourcedItem` through the shell's own wiring (the current farm's `TodoStore`).
 *
 * ASV-524 ports `ItemDetailViewModelTests.testShowOnMapAppearsOnlyWithALinkAndRunsIt` and checks "Show on map"'s place
 * (iOS `ItemDetailView.buttons`).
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

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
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
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), context.getSharedPreferences("item-detail-test", Context.MODE_PRIVATE), room.io)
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
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), context.getSharedPreferences("item-loved-by-test", Context.MODE_PRIVATE), room.io)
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
    fun aStatusRow_togglesItsCheckOff_andTheDomainButton_opensItsDomainRoute() {
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), context.getSharedPreferences("item-status-ui-test", Context.MODE_PRIVATE), room.io)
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
        // ASV-200: the fish's own route on the opener's tab (the route only, so the Fishing screen ticket never edits this).
        compose.waitUntil(5_000) { ShellNavigator(nav).currentRoute() == "tab/Explore/fish/(O)128" }
        compose.runOnIdle { assertEquals("tab/Explore/fish/(O)128", ShellNavigator(nav).currentRoute()) }
    }

    // ASV-430: "Add to to-do", through the shell's wiring on the current farm

    /**
     * A store on [Dispatchers.IO] (LANES rule 2): two adds run their reads and writes on two threads, so only the
     * store's lock keeps a quick second tap from adding a second to-do.
     */
    private fun ioStore(name: String) =
        FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), context.getSharedPreferences(name, Context.MODE_PRIVATE), Dispatchers.IO)

    /** The shell on Explore with [id]'s page pushed, over [store]. */
    private fun openInShell(store: FarmStore, id: String) {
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
        compose.runOnUiThread { ShellNavigator(nav).openItem(ShellTab.Explore, id) }
    }

    /** Farm [farmId]'s to-dos as stored. */
    private fun storedTodos(store: FarmStore, farmId: Long): List<TodoRecord> =
        runBlocking { withTimeout(TIMEOUT) { TodoStore(store, farmId, today = { 0 }).all() } }

    /** Two taps in one frame, before either add has read the store; returns once both adds have finished. */
    private fun tapTwice(farmId: Long) {
        val tap = compose.onNodeWithTag(ItemDetailTags.ADD_TO_TODO).performScrollTo()
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread {
            tap()
            tap()
        }
        // The adds resume on the main thread, so this waits by polling, never by blocking it. The lock hands itself
        // from the first add to the queued second, so it reads unlocked only once both are done.
        val lock = TodoStore.lockFor(farmId, TodoStore.DOMAIN)
        compose.waitUntil(10_000) { !lock.isLocked }
        compose.waitForIdle()
        compose.waitUntil(10_000) { !lock.isLocked }
    }

    @Test
    fun testAddToTodoOnItemDetailAddsOneToDoUnderNoDate() {
        val store = ioStore("item-add-to-todo-test")
        val farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        openInShell(store, "(O)24")
        waitFor(text = "Add to to-do")

        tapTwice(farmId)

        waitFor(text = "Added")
        compose.onAllNodesWithText("Add to to-do").assertCountEquals(0)
        compose.onNodeWithTag(ItemDetailTags.ADD_TO_TODO)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        val todos = storedTodos(store, farmId)
        assertEquals("a duplicate or no to-do", listOf("Parsnip"), todos.map { it.title })
        assertEquals("(O)24", todos.single().linkedEntityId)
        assertNull(todos.single().dueDay)
        val today = runBlocking { withTimeout(TIMEOUT) { NotesSource.dayOf(store.currentFarm().first()) } }
        assertEquals(TodoGroup.NO_DATE, TodosListModel.group(todos.single().state(today), today))
    }

    /** G1 / R12: an `(UNSOURCED)` item (in the shipped graph) has no "Add to to-do", even on a farm. */
    @Test
    fun testAddToTodoIsHiddenForAnUnsourcedItem() {
        assertNotNull("the fixture id left the shipped graph", runBlocking { guideData.itemGraph().item("(UNSOURCED)Goby") })
        val store = ioStore("item-add-to-todo-unsourced-test")
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        openInShell(store, "(UNSOURCED)Goby")
        waitFor(text = "Report incorrect info")
        compose.onAllNodesWithTag(ItemDetailTags.ADD_TO_TODO).assertCountEquals(0)
        compose.onAllNodesWithText("Add to to-do").assertCountEquals(0)
    }

    /** No farm, no store: the button is hidden rather than adding to a farm that does not exist. */
    @Test
    fun noFarm_hasNoAddToTodo() {
        openInShell(ioStore("item-add-to-todo-no-farm-test"), "(O)24")
        waitFor(text = "Report incorrect info")
        compose.onAllNodesWithTag(ItemDetailTags.ADD_TO_TODO).assertCountEquals(0)
    }

    /** A14: a farm switch re-reads "Added" from the new farm's store, and the next add goes there, not to the old farm. */
    @Test
    fun aFarmSwitch_readsAndAddsOnTheNewFarm() {
        val store = ioStore("item-add-to-todo-switch-test")
        val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
        val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
        openInShell(store, "(O)24")
        waitFor(text = "Add to to-do")
        tapTwice(farmA)
        waitFor(text = "Added")

        runBlocking { withTimeout(TIMEOUT) { store.selectFarm(farmB) } }
        waitFor(text = "Add to to-do")
        tapTwice(farmB)
        waitFor(text = "Added")

        assertEquals(listOf("(O)24"), storedTodos(store, farmA).map { it.linkedEntityId })
        assertEquals(listOf("(O)24"), storedTodos(store, farmB).map { it.linkedEntityId })
    }

    // ASV-524: "Show on map"

    /** Grape `(O)398` with "Add to to-do" shown and, when [domain] is set, its domain button ("<domain> details"). */
    private fun mapViewModel(domain: String?) = ItemDetailViewModel(
        "(O)398",
        farm,
        loadGraph = { guideData.itemGraph() },
        tablePrice = { TablePrice.load(guideData)(it) },
        domainName = { domain },
        todoLink = flowOf(TodoLink(isAdded = { false }, addDue = { _, _, _ -> })),
    )

    private fun boundsOf(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    /**
     * iOS `ItemDetailViewModelTests.testShowOnMapAppearsOnlyWithALinkAndRunsIt`: with no focus there is no "Show on
     * map"; with one it shows, and one tap gives that focus once.
     */
    @Test
    fun showOnMapAppearsOnlyWithALinkAndRunsIt() {
        val viewModel = mapViewModel(domain = null)
        val grape = MapFocus("forage:backwoods:grape", MapLayer.FORAGE)
        var focus by mutableStateOf<MapFocus?>(null)
        val shown = mutableListOf<MapFocus>()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ItemDetailScreen(viewModel, composer, onOpenItem = {}, mapFocus = focus, onShowOnMap = { shown += it })
            }
        }
        waitFor(text = "Add to to-do")
        compose.onAllNodesWithTag(ItemDetailTags.SHOW_ON_MAP).assertCountEquals(0)
        compose.onAllNodesWithText(ItemDetailStrings.SHOW_ON_MAP).assertCountEquals(0)

        focus = grape
        waitFor(text = ItemDetailStrings.SHOW_ON_MAP)
        compose.onNodeWithTag(ItemDetailTags.SHOW_ON_MAP)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performScrollTo()
            .performClick()
        compose.waitForIdle()
        assertEquals(listOf(grape), shown)
    }

    /**
     * iOS `ItemDetailView.buttons`: with a domain button, "Show on map" is alone on its line, the column's width, above
     * "Add to to-do" and the domain button; with none, it takes the domain button's place beside "Add to to-do".
     */
    @Test
    fun showOnMapSitsAsIOSDoes() {
        val withDomain = mapViewModel(domain = "Crops")
        val withoutDomain = mapViewModel(domain = null)
        var viewModel by mutableStateOf(withDomain)
        val focus = MapFocus("forage:backwoods:grape", MapLayer.FORAGE)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                ItemDetailScreen(viewModel, composer, onOpenItem = {}, mapFocus = focus)
            }
        }
        waitFor(text = "Crops details")
        waitFor(text = "Add to to-do")
        val map = boundsOf(ItemDetailTags.SHOW_ON_MAP)
        val todo = boundsOf(ItemDetailTags.ADD_TO_TODO)
        val domain = compose.onNodeWithText("Crops details").fetchSemanticsNode().boundsInRoot
        assertEquals("the to-do and domain buttons share a line", todo.top, domain.top, 0.5f)
        assertTrue("Show on map ($map) is above the pair ($todo)", map.bottom <= todo.top)
        assertEquals("Show on map spans the pair's line", domain.right - todo.left, map.width, 0.5f)

        viewModel = withoutDomain
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Crops details").fetchSemanticsNodes().isEmpty() }
        waitFor(text = "Add to to-do")
        compose.waitForIdle()
        val alone = boundsOf(ItemDetailTags.SHOW_ON_MAP)
        val todoAlone = boundsOf(ItemDetailTags.ADD_TO_TODO)
        assertEquals("Show on map shares the to-do button's line", todoAlone.top, alone.top, 0.5f)
        assertTrue("beside it, after it", alone.left >= todoAlone.right)
    }

    private companion object {
        /** ASV-531: the bound on a blocking store call from the test thread, so a held lock fails instead of hanging. */
        const val TIMEOUT = 10_000L
    }
}
