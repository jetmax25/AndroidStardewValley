package com.pickledgames.stardewvalleyguide.ui.island

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandFixtures
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.island.IslandText
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewReportButtonMetric
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellHubs
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-586: the Ginger Island root as drawn. Ports by name iOS `IslandScreenTests.swift:23, 41, 265, 292, 309` and
 * `Packages/AppShell/Tests/AppShellTests/IslandWiringTests.swift:39, 58, 73, 102, 116` at `034ccf35`.
 *
 * The screen's own cases host the root alone over ASV-580's fixture tables ([IslandFixtures], fixture total 106), as
 * iOS hosts `WalnutRows` over its `IslandTestBed`; the routing and wiring cases run the shell ([StardewShell]) over the
 * bundled tables (130 walnuts, 11 unlocks, 4 collections, 11 scraps) and assert every push with
 * [ShellNavigator.currentRoute]. Until ASV-587 / 588 the four pushed screens are Coming soon bars titled as their rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class IslandRootScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("island-root-screen-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    /** The app's list options file, which the routes' dependencies read: cleared so every choice is the default. */
    private val listPreferences = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    private val store by lazy { FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io) }
    private val coop by lazy { CoopPlayers(store, ActivePlayerPreference(preferences), room.scope()) }
    private var farm = 0L
    private val tables by lazy { runBlocking { IslandTables.of(guideData) } }

    private lateinit var nav: NavHostController

    /** What the hosted root asked to push and to open. */
    private val pushed = mutableListOf<String>()
    private val opened = mutableListOf<String>()

    @Before
    fun setUp() {
        farm = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
        listPreferences.edit().clear().commit()
    }

    // Helpers

    private fun waitFor(message: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(TIMEOUT) { condition() }
        } catch (e: Throwable) {
            fail("$message (${e::class.simpleName}: ${e.message?.take(300)})")
        }
    }

    private fun exists(matcher: SemanticsMatcher): Boolean = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun exists(tag: String): Boolean = exists(hasTestTag(tag))

    private fun shows(label: String): Boolean = exists(hasContentDescription(label)) || exists(hasText(label))

    private fun barIs(title: String): Boolean = exists(hasContentDescription(title, substring = true) and isHeading())

    private fun described(tag: String): String? = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes()
        .singleOrNull()?.config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()

    private fun stateOf(tag: String): String? = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes()
        .singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)

    private fun heightDp(node: SemanticsNodeInteraction): Float =
        node.fetchSemanticsNode().size.height / context.resources.displayMetrics.density

    private fun actionNames(tag: String): List<String> = compose.onNodeWithTag(tag).fetchSemanticsNode()
        .config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    private fun performAction(tag: String, name: String) {
        val action = compose.onNodeWithTag(tag).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.CustomActions).orEmpty().first { it.label == name }
        compose.runOnIdle { action.action() }
        compose.waitForIdle()
    }

    /** A walnut row's one TalkBack stop activated (its box is the row's only touch target). */
    private fun tick(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun list() = compose.onNodeWithTag(IslandRootTags.LIST)

    /** Scrolls the root's list until [tag]'s node is composed. */
    private fun scrollTo(tag: String) {
        list().performScrollToNode(hasTestTag(tag))
        compose.waitForIdle()
    }

    private fun field() = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(IslandRootTags.LIST)))

    private fun fieldText(): String = field().fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun completed(domain: String, playerId: String = ProgressScope.HOST): Set<String> =
        runBlocking { withTimeout(TIMEOUT) { store.completedIds(farm, domain, playerId).first() } }

    private fun setCompleted(domain: String, id: String, playerId: String = ProgressScope.HOST) =
        runBlocking { withTimeout(TIMEOUT) { store.setCompleted(farm, domain, id, true, playerId) } }

    private fun setGingerIsland(on: Boolean) =
        runBlocking { withTimeout(TIMEOUT) { store.updateContext(farm) { it.copy(gingerIslandUnlocked = on) } } }

    private fun deps(
        backStackEntry: (String) -> ViewModelStoreOwner? = { null },
        data: GuideData = guideData,
    ) = ExploreDependencies(
        guideData = data,
        farmStore = store,
        push = { pushed += it },
        openItem = { opened += it },
        openVillager = {},
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { 0 },
        backStackEntry = backStackEntry,
    )

    // The root, hosted alone over the fixture tables (iOS `IslandScreenTests`' `IslandTestBed`)

    private fun showFixtureRoot(onModelBuilt: (WalnutTrackerModel) -> Unit = {}) {
        val source = IslandSource(
            IslandFixtures.tables, store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default), IslandFixtures.names::get,
        )
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps()
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) {
                    IslandRootScreen(source, deps, ShellTab.Explore, onModelBuilt = onModelBuilt)
                }
            }
        }
        waitFor("the root did not load") { exists(ISLAND_COUNTER_TAG) }
    }

    /** A model over the same fixture source, for the rows the screen should draw. */
    private fun fixtureRows(): List<com.pickledgames.stardewvalleyguide.island.WalnutRow> {
        val scope = room.scope(Dispatchers.Default)
        val source = IslandSource(IslandFixtures.tables, store, ChecklistPlayer.HOST, scope, IslandFixtures.names::get)
        val model = WalnutTrackerModel(source, ListDisplayOptionsStore(listPreferences), scope)
        return runBlocking { withTimeout(TIMEOUT) { model.state.first { it.isLoaded } } }.rows
    }

    /**
     * iOS `testTheRenderedWalnutScreenComposesEveryPartAndItsControlsAct`: the search field "Search walnuts", the
     * "Group by" pills, the banner (the fixture farm is locked), the counter card, the parrot row, the planks and every
     * row; the "Needs" badge only where West is needed; "Method" regroups; activating a row ticks its box and the counter
     * follows; a search matching nothing draws the shared no-matches row, whose tap clears the search; an unlocked
     * island draws no banner.
     */
    @Test
    fun theRenderedWalnutScreenComposesEveryPartAndItsControlsAct() {
        val rows = fixtureRows()
        showFixtureRoot()
        compose.onNode(hasText(WalnutTrackerModel.PLACEHOLDER) and hasAnyAncestor(hasTestTag(IslandRootTags.LIST)))
            .assertExists()
        field().assertExists()
        for (text in listOf(
            IslandText.LOCKED_BANNER, "Found 0 of 106 walnuts", "Spent 0 · Available 0", "Qi's Walnut Room: 0 / 100",
            "Parrot unlocks, 0 of 3 bought", "Anywhere", "Island East", "Island West",
        )) {
            assertTrue("no $text", shows(text))
        }
        for (row in rows) {
            assertEquals(row.id, row.accessibilityLabel, described(walnutRowTag(row.id)))
        }
        // The "Needs" badge is drawn on the rows that need West, and only there.
        assertTrue(
            described(walnutRowTag("crystals"))!!.startsWith("A lion plays a memory game., Puzzles · 3 walnuts, Needs: Island West"),
        )
        assertEquals("Dig by the beach rocks., Digging · 1 walnut, Solution hidden", described(walnutRowTag("dig")))
        // The pills are drawn, 44 dp tall, and "Method" regroups.
        val area = compose.onNode(hasContentDescription(WalnutTrackerModel.AREA_TITLE) and hasClickAction())
        val method = compose.onNode(hasContentDescription(WalnutTrackerModel.METHOD_TITLE) and hasClickAction())
        assertTrue("Area is under 44 dp", heightDp(area) >= 44f)
        assertTrue("Method is under 44 dp", heightDp(method) >= 44f)
        method.performClick()
        waitFor("the method planks were not drawn") { shows("Minigames") }
        // Activating a row ticks its box; the counter follows.
        assertEquals(StardewComponentStrings.NOT_DONE, stateOf(walnutRowTag("shrine")))
        tick(walnutRowTag("shrine"))
        waitFor("the box did not reach the store") { "shrine" in completed(IslandDomains.WALNUTS) }
        waitFor("the counter did not follow") { shows("Found 3 of 106 walnuts") }
        assertEquals(StardewComponentStrings.DONE, stateOf(walnutRowTag("shrine")))
        // A search with no walnut shows the shared no-matches row; its tap clears it.
        field().performTextInput("zzz")
        waitFor("no no-matches row") { exists(hasText(ListEmptyState.NoMatches.message)) }
        compose.onNode(hasText(ListEmptyState.NoMatches.message) and hasClickAction()).performClick()
        waitFor("the search was not cleared") { fieldText() == "" }
        waitFor("the rows did not come back") { exists(walnutRowTag("dig")) }
        // Unlocked island: no banner.
        setGingerIsland(true)
        waitFor("the banner stayed") { !exists(IslandRootTags.LOCKED_BANNER) }
        assertTrue(shows("Found 3 of 106 walnuts"))
    }

    /**
     * iOS `testTheFieldOfficeHintIsDrawnOnTheWalnutCounterOnly`, the root's half (the Parrot unlocks' counter is
     * ASV-587's): the hint line is drawn on the walnut screen's counter once a reward is earned, never before.
     */
    @Test
    fun theFieldOfficeHintIsDrawnOnTheWalnutCounterOnly() {
        val hint = "Field Office rewards earned: 1 walnut — check the matching walnut rows"
        showFixtureRoot()
        assertTrue("the hint was drawn before any reward", !shows(hint))
        setCompleted(IslandDomains.FIELD_OFFICE, "bat.(O)827")
        waitFor("the earned hint was not drawn") {
            exists(hasText(hint) and hasAnyAncestor(hasTestTag(ISLAND_COUNTER_TAG)))
        }
    }

    // The shell over the bundled tables (iOS `IslandWiringTests`, the routing cases of `IslandScreenTests`)

    private fun showShell(withCoop: Boolean = false) {
        val environment = liveShellEnvironment(
            guideData, store, FeedbackComposer(NoMail), room.scope(), if (withCoop) coop else null,
        )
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

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun waitForBar(title: String) = waitFor("no bar \"$title\" (route ${route()})") { barIs(title) }

    /** Opens the root on [shellTab] and waits for its counter. */
    private fun openRoot(shellTab: ShellTab = ShellTab.Explore) {
        tab(shellTab).performClick()
        push(IslandRoutes.island(shellTab))
        waitForBar(WalnutTrackerModel.SCREEN_NAME)
        waitFor("the root on $shellTab did not load") { exists(ISLAND_COUNTER_TAG) }
    }

    /** The group's one source on [shellTab], from the holder in the group's entry. */
    private fun groupSource(shellTab: ShellTab = ShellTab.Explore): IslandSource {
        var source: IslandSource? = null
        waitFor("no group source on $shellTab") {
            source = compose.runOnIdle {
                navigator().backStackEntry(IslandRoutes.group(shellTab))
                    ?.takeIf { IslandSourceHolder.KEY in it.viewModelStore.keys() }
                    ?.let { ViewModelProvider(it)[IslandSourceHolder.KEY, IslandSourceHolder::class.java].source.value }
            }
            source != null
        }
        return source!!
    }

    private fun browseLabel(destination: WalnutTrackerModel.Destination): String? = described(IslandRootTags.browse(destination))

    /**
     * iOS `testTheRootIsTheWalnutTrackerAndItsParrotRowPushesTheUnlocks`: the root's bar is "Ginger Island"; its
     * "Parrot unlocks" row (here over the bundled 11 unlocks) pushes `island/parrotUnlocks` on the same tab, bar
     * "Parrot unlocks".
     */
    @Test
    fun theRootIsTheWalnutTrackerAndItsParrotRowPushesTheUnlocks() {
        showShell()
        openRoot()
        assertEquals("tab/Explore/island", route())
        assertEquals("Parrot unlocks, 0 of 11 bought", browseLabel(WalnutTrackerModel.Destination.PARROT_UNLOCKS))
        compose.onNodeWithTag(IslandRootTags.PARROT_UNLOCKS).performClick()
        assertEquals("tab/Explore/island/parrotUnlocks", route())
        waitForBar("Parrot unlocks")
    }

    /**
     * iOS `testActivatingEachBrowseRowPushesItsOwnScreen`: each header row, "<title>, <subtitle>", pushes its own screen,
     * whose bar title is the row's title; Back returns to the root.
     */
    @Test
    fun activatingEachBrowseRowPushesItsOwnScreen() {
        showShell()
        openRoot()
        val expected = mapOf(
            WalnutTrackerModel.Destination.PARROT_UNLOCKS to ("tab/Explore/island/parrotUnlocks" to "0 of 11 bought"),
            WalnutTrackerModel.Destination.TRADER to ("tab/Explore/island/trader" to "23 trades"),
            WalnutTrackerModel.Destination.FIELD_OFFICE to ("tab/Explore/island/fieldOffice" to "0 of 4 collections complete"),
            WalnutTrackerModel.Destination.JOURNAL_SCRAPS to ("tab/Explore/island/journalScraps" to "0 of 11 found"),
        )
        for (row in WalnutTrackerModel.browseRows) {
            val (pushedRoute, subtitle) = expected.getValue(row.destination)
            waitFor("${row.title}'s row is not drawn") { exists(IslandRootTags.browse(row.destination)) }
            assertEquals("${row.title}, $subtitle", browseLabel(row.destination))
            compose.onNodeWithTag(IslandRootTags.browse(row.destination)).performClick()
            assertEquals(row.title, pushedRoute, route())
            waitForBar(row.title)
            back()
            assertEquals("tab/Explore/island", route())
            waitForBar(WalnutTrackerModel.SCREEN_NAME)
        }
    }

    /**
     * iOS `testTheRootRereadsTheStoreWhenAPushedScreenIsPoppedBackTo`: a Field Office donation made while the pushed
     * screen is open shows on the root's hint and its header subtitle after Back (here by construction: the group's
     * source is a flow over the store, and the root redraws from it when shown again).
     */
    @Test
    fun theRootRereadsTheStoreWhenAPushedScreenIsPoppedBackTo() {
        showShell()
        openRoot()
        val hint = "Field Office rewards earned: 1 walnut — check the matching walnut rows"
        assertTrue(!shows(hint))
        assertEquals("Field Office, 0 of 4 collections complete", browseLabel(WalnutTrackerModel.Destination.FIELD_OFFICE))

        compose.onNodeWithTag(IslandRootTags.FIELD_OFFICE).performClick()
        waitForBar(WalnutTrackerModel.FIELD_OFFICE_TITLE)
        setCompleted(IslandDomains.FIELD_OFFICE, "bat.(O)827")
        back()
        assertEquals("tab/Explore/island", route())

        waitFor("the hint did not follow") { exists(hasText(hint) and hasAnyAncestor(hasTestTag(ISLAND_COUNTER_TAG))) }
        waitFor("the subtitle did not follow") {
            browseLabel(WalnutTrackerModel.Destination.FIELD_OFFICE) == "Field Office, 1 of 4 collections complete"
        }
    }

    /**
     * iOS `testTheDefaultDependenciesCarryTheBundledTables`, the walnut half ("Earned 0 of 11 walnuts" is ASV-583's):
     * the route's group source carries the bundled tables, so the counter reads "Found 0 of 130 walnuts".
     */
    @Test
    fun theDefaultDependenciesCarryTheBundledTables() {
        showShell()
        openRoot()
        val source = groupSource()
        assertEquals(tables, source.tables)
        assertTrue(source.tables.walnuts.isNotEmpty())
        assertTrue(source.tables.parrotUnlocks.isNotEmpty())
        waitFor("no bundled counter") { shows("Found 0 of 130 walnuts") }
    }

    /**
     * iOS `testTheGingerIslandHubRowOpensTheWalnutTracker`: the Explore hub's "Ginger Island" row (icon
     * `Mango_Sticky_Rice`) opens `tab/Explore/island`, bar "Ginger Island".
     */
    @Test
    fun theGingerIslandHubRowOpensTheWalnutTracker() {
        val row = ShellHubs.explore.single { it.title == "Ginger Island" }
        assertEquals("Mango_Sticky_Rice", row.icon)
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.onNode(
            hasContentDescription("Ginger Island") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore))),
        ).performClick()
        assertEquals("tab/Explore/island", route())
        waitForBar("Ginger Island")
        waitFor("the walnut tracker was not drawn") { exists(ISLAND_COUNTER_TAG) }
    }

    /**
     * iOS `testTheBoxesAreCheckOffsAndNothingElseIs`: a reveal, the "Method" pill and a search write no completion
     * row; ticking banana-shrine (3 walnuts) and buying islandNorth (1 walnut) through the group's source reach the
     * store and the counter reads "Spent 1 · Available 2" (sprint-7a LANES rule 17: the completion flags are asserted;
     * the S8 hook is not wired yet).
     */
    @Test
    fun theBoxesAreCheckOffsAndNothingElseIs() {
        showShell()
        openRoot()
        val shrine = walnutRowTag("banana-shrine")
        scrollTo(shrine)
        performAction(shrine, WalnutTrackerModel.REVEAL_TITLE)
        list().performScrollToNode(hasContentDescription(WalnutTrackerModel.METHOD_TITLE))
        compose.onNode(hasContentDescription(WalnutTrackerModel.METHOD_TITLE) and hasClickAction()).performClick()
        field().performTextInput("banana")
        compose.waitForIdle()
        assertEquals("a view choice wrote a walnut", emptySet<String>(), completed(IslandDomains.WALNUTS))
        assertEquals("a view choice wrote an unlock", emptySet<String>(), completed(IslandDomains.PARROT_UNLOCKS))
        field().performTextReplacement("")
        scrollTo(shrine)
        tick(shrine)
        waitFor("the box did not reach the real store") { "banana-shrine" in completed(IslandDomains.WALNUTS) }
        runBlocking { withTimeout(TIMEOUT) { groupSource().toggle(IslandDomains.PARROT_UNLOCKS, "islandNorth") } }
        assertEquals(setOf("islandNorth"), completed(IslandDomains.PARROT_UNLOCKS))
        list().performScrollToNode(hasTestTag(ISLAND_COUNTER_TAG))
        waitFor("the counter did not follow") { shows("Spent 1 · Available 2") }
    }

    /**
     * iOS `testAWalnutItemChipOpensTheSharedItemDetail`: banana-shrine's chip is named by the item graph ("Open
     * Banana") and opens the shared item detail on the same tab, `tab/Explore/item/(O)91`.
     */
    @Test
    fun aWalnutItemChipOpensTheSharedItemDetail() {
        showShell()
        openRoot()
        val shrine = walnutRowTag("banana-shrine")
        scrollTo(shrine)
        assertTrue(actionNames(shrine).toString(), "Open Banana" in actionNames(shrine))
        performAction(shrine, "Open Banana")
        assertEquals("tab/Explore/item/(O)91", route())
    }

    /** iOS `testTheLockedBannerReadsTheFarmsGingerIslandFlag`: the banner follows the farm's Ginger Island flag. */
    @Test
    fun theLockedBannerReadsTheFarmsGingerIslandFlag() {
        setGingerIsland(false)
        showShell()
        openRoot()
        waitFor("no banner on a locked farm") { exists(IslandRootTags.LOCKED_BANNER) }
        assertEquals(IslandText.LOCKED_BANNER, described(IslandRootTags.LOCKED_BANNER))
        setGingerIsland(true)
        waitFor("the banner stayed on an unlocked farm") { !exists(IslandRootTags.LOCKED_BANNER) }
    }

    /**
     * Sprint-6a LANES rule 5: the root is on every tab; on Explore and on Villagers it draws and its parrot row pushes
     * on that tab.
     */
    @Test
    fun theRootWorksOnEveryTab() {
        showShell()
        for (shellTab in listOf(ShellTab.Explore, ShellTab.Villagers)) {
            openRoot(shellTab)
            assertEquals("tab/${shellTab.key}/island", route())
            waitFor("no bundled counter on $shellTab") { shows("Found 0 of 130 walnuts") }
            compose.onNodeWithTag(IslandRootTags.PARROT_UNLOCKS).performClick()
            assertEquals("tab/${shellTab.key}/island/parrotUnlocks", route())
            waitForBar("Parrot unlocks")
        }
    }

    /**
     * A20: on a co-op farm the root's bar shows the switcher. After switching to the farmhand Sam, a scrap ticked through
     * the group's source lands on Sam's row (the player looked up at write time), the root's "Journal Scraps" subtitle
     * reads Sam's rows, and switching back to the host reads the host's (none).
     */
    @Test
    fun aScrapTickAfterASwitchWritesTheViewedPlayersRow() {
        val sam = runBlocking { withTimeout(TIMEOUT) { PlayerRecord.progressPlayerId(coop.addPlayer(farm, "Sam").id, farm) } }
        showShell(withCoop = true)
        openRoot()
        waitFor("no switcher on a co-op farm") {
            compose.onAllNodes(hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        view(sam)
        val source = groupSource()
        waitFor("the source did not follow the switch") { source.snapshots.value?.playerId == sam }
        runBlocking { withTimeout(TIMEOUT) { source.toggle(IslandDomains.JOURNAL_SCRAPS, "scrap-1") } }
        assertEquals(setOf("scrap-1"), completed(IslandDomains.JOURNAL_SCRAPS, sam))
        assertEquals(emptySet<String>(), completed(IslandDomains.JOURNAL_SCRAPS))
        waitFor("the subtitle does not read Sam's rows") {
            browseLabel(WalnutTrackerModel.Destination.JOURNAL_SCRAPS) == "Journal Scraps, 1 of 11 found"
        }
        view(ProgressScope.HOST)
        waitFor("the subtitle does not read the host's rows") {
            browseLabel(WalnutTrackerModel.Destination.JOURNAL_SCRAPS) == "Journal Scraps, 0 of 11 found"
        }
    }

    /** Views [progressId]'s player on this device, as the switcher does, and waits until the farm's flow has it. */
    private fun view(progressId: String) = runBlocking {
        withTimeout(TIMEOUT) {
            val record = coop.players(farm).first().single { PlayerRecord.progressPlayerId(it.id, farm) == progressId }
            coop.setViewedPlayer(farm, record.id)
            coop.viewedPlayer(farm).first { it == progressId }
        }
    }

    /**
     * As ASV-259's: the root reads its group's ViewModel store once, on first composition, and never again however often
     * it redraws, so a group entry destroyed under a fading screen (whose store Navigation then refuses with a throw) is
     * never touched. Here the "entry" throws on any later read; a walnut write makes the root redraw.
     */
    @Test
    fun aPageRedrawnAfterItsGroupEntryIsDestroyedNeverReadsThatEntryAgain() {
        val group = DestroyableOwner()
        val deps = deps(backStackEntry = { route -> if (route == IslandRoutes.group(ShellTab.Explore)) group else null })
        val environment = shellTestEnvironment(guideData, store)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { IslandRootScreen(deps, ShellTab.Explore) }
            }
        }
        waitFor("the root did not load") { shows("Found 0 of 130 walnuts") }
        assertEquals(1, group.reads)
        group.destroyed = true

        setCompleted(IslandDomains.WALNUTS, "banana-shrine")
        waitFor("the root did not redraw") { shows("Found 3 of 130 walnuts") }
        compose.waitForIdle()

        assertEquals(1, group.reads)
    }

    // Review of #364: what the first cut left unpinned

    /**
     * The model (and its scope) is built once per visit: keying it on the farm id (null until Room answers) built it twice,
     * and the loaded list fell back to the header and lost its scroll state in between.
     */
    @Test
    fun theModelIsBuiltOncePerVisit() {
        var built = 0
        showFixtureRoot(onModelBuilt = { built++ })
        compose.waitForIdle()
        assertEquals("the model was rebuilt while the root loaded", 1, built)
    }

    /** A table that fails to load draws the failure row under the bar and crashes nothing (ASV-537, 13.4.3). */
    @Test
    fun aSourceThatFailsToLoadDrawsTheFailureRow() {
        val broken = GuideData(GuideDataSource { path -> throw IOException("unreadable: $path") })
        val environment = shellTestEnvironment(guideData, store)
        val deps = deps(data = broken)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                WithShellEnvironment(environment) { IslandRootScreen(deps, ShellTab.Explore) }
            }
        }
        waitFor("no failure row") { exists(IslandRootTags.LOAD_FAILED) }
        assertEquals(IslandRootStrings.LOAD_FAILED, described(IslandRootTags.LOAD_FAILED))
        assertTrue("a counter was drawn", !exists(ISLAND_COUNTER_TAG))
        assertTrue("the list header (an inert Sort & filter) was drawn under the failure row", !exists(IslandRootTags.LIST))
        assertTrue("a search field was drawn under the failure row", !exists(hasSetTextAction()))
    }

    /** A13: the search typed on the root is saved with the screen, so it survives a pushed screen and Back. */
    @Test
    fun theSearchIsRestoredAfterBack() {
        showShell()
        openRoot()
        field().performTextInput("banana")
        compose.waitForIdle()
        compose.onNodeWithTag(IslandRootTags.PARROT_UNLOCKS).performClick()
        waitForBar("Parrot unlocks")
        back()
        waitForBar(WalnutTrackerModel.SCREEN_NAME)
        waitFor("the search was lost") { exists(ISLAND_COUNTER_TAG) && fieldText() == "banana" }
    }

    /** The bar carries the farm line, no Report button (IslandFeature has no `ReportableScreen`), and "Sort & filter" opens the sheet. */
    @Test
    fun theBarHasTheFarmLineAndNoReportAndSortAndFilterOpensTheSheet() {
        showFixtureRoot()
        assertTrue("no farm line", exists(hasContentDescription("Ginger Island, Home Farm") and isHeading()))
        assertTrue("a Report button", !exists(hasContentDescription(StardewReportButtonMetric.LABEL)) && !exists(StardewReportButtonMetric.TEST_TAG))
        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true) and hasClickAction()).performClick()
        waitFor("Sort & filter opened no sheet") { exists(StardewFilterSheetMetric.TEST_TAG) }
    }

    /** Each time the root comes into view it re-reads its saved choices (iOS `viewWillAppear` → `menu.reload()`). */
    @Test
    fun theRootRereadsItsSavedChoicesWhenItResumes() {
        var model: WalnutTrackerModel? = null
        showFixtureRoot(onModelBuilt = { model = it })
        val scenario = compose.activityRule.scenario
        assertEquals(ListSort.IN_GAME, model!!.menu.options.value.sort)
        scenario.moveToState(Lifecycle.State.STARTED)
        ListDisplayOptionsStore(listPreferences).save(ListDisplayOptions(sort = ListSort.ALPHABETICAL), WalnutTrackerModel.LIST_ID)
        compose.waitForIdle()
        assertEquals("a covered root read the store", ListSort.IN_GAME, model!!.menu.options.value.sort)
        scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("the root did not re-read its saved sort") { model!!.menu.options.value.sort == ListSort.ALPHABETICAL }
    }

    /** "All done" shows the found rows and leaves a typed search alone (iOS `resolve(.allDone)`; only no-matches clears it). */
    @Test
    fun theAllDoneRowKeepsATypedSearch() {
        ListDisplayOptionsStore(listPreferences).save(ListDisplayOptions(showCompleted = false), WalnutTrackerModel.LIST_ID)
        showFixtureRoot()
        field().performTextInput("Altar")
        waitFor("the search did not narrow the list") { !exists(walnutRowTag("dig")) && exists(walnutRowTag("shrine")) }
        tick(walnutRowTag("shrine"))
        waitFor("no all-done row") { exists(hasText(ListEmptyState.AllDone.message)) }
        compose.onNode(hasText(ListEmptyState.AllDone.message) and hasClickAction()).performClick()
        waitFor("the found row did not come back") { exists(walnutRowTag("shrine")) }
        assertEquals("Altar", fieldText())
    }

    private class DestroyableOwner : ViewModelStoreOwner {
        private val store = ViewModelStore()
        var reads = 0
        var destroyed = false
        override val viewModelStore: ViewModelStore
            get() {
                check(!destroyed) { "You cannot access the NavBackStackEntry's ViewModels after it is destroyed" }
                reads += 1
                return store
            }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
