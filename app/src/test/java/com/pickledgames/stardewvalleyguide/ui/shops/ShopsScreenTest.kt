package com.pickledgames.stardewvalleyguide.ui.shops

import org.junit.Assert.assertNotEquals
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.SearchStrings
import com.pickledgames.stardewvalleyguide.search.providers.ShopsSearchProvider
import com.pickledgames.stardewvalleyguide.shops.CartItemsModel
import com.pickledgames.stardewvalleyguide.shops.ShopStockModel
import com.pickledgames.stardewvalleyguide.shops.ShopTime
import com.pickledgames.stardewvalleyguide.shops.ShopsCenter
import com.pickledgames.stardewvalleyguide.shops.ShopsListModel
import com.pickledgames.stardewvalleyguide.shops.TravelingCartAlert
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Bundle
import android.os.Looper

/**
 * ASV-513 and ASV-514: the Shops list, the cart's items and a shop's page, hosted in the whole shell over the bundled
 * tables and a Room farm. ASV-514 ports iOS `ShopsScreenTests.swift:80`, `ShopsWiringTests.swift:94` and `:141`, and
 * `SearchTests.swift:690` (its cases in the stock page's region below). ASV-513 ports iOS
 * `ShopsScreenTests.swift:27` `testTheRenderedListComposesItsPartsAndItsControlsAct`, `:103`
 * `testTheRenderedCartItemsOpenTheirItems` and `SearchTests.swift:706` `testAShopNoLongerInTheTableFallsBackToShops`
 * (at `034ccf35`), plus Android-only cases: the hub row, every push on the Farm and Today tabs (sprint-6a LANES rule 5),
 * the remix note, the empty cart, the time kept across a tab switch (A13, A22) and gate G4 through the screen. Every
 * route is asserted with [ShellNavigator.currentRoute]. On Spring 5 (a Friday, Year 1) the cart is in town and a new
 * farm's open standard bundles hold 44 flagged out-of-season items (ASV-512's `theCartAlertReadsTheCentersRooms`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class ShopsScreenTest {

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
        context.getSharedPreferences("shops-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController

    @Before
    fun clearTheSavedChoices() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("shops-screen-test", Context.MODE_PRIVATE).edit().clear().commit()
    }

    // region hosts

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** A farm "Test" on [season] [day] of Year 1, the current farm. */
    private fun farm(day: Int = 5, season: Season = Season.SPRING, remixed: Boolean = false): Long = timed {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id) { it.copy(season = season, day = day, year = 1, remixedBundles = remixed) }
        id
    }

    private fun showShell() {
        val environment = ShellEnvironment(guideData, store, composer, farmName = MutableStateFlow("Test Farm"))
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

    private fun push(route: String) = compose.runOnUiThread { navigator().push(route) }

    private fun waitFor(node: SemanticsNodeInteraction) {
        compose.waitUntil(TIMEOUT) { runCatching { node.fetchSemanticsNode() }.isSuccess }
    }

    private fun exists(node: SemanticsNodeInteraction): Boolean = runCatching { node.fetchSemanticsNode() }.isSuccess

    private fun day() = compose.onNodeWithTag(ShopsListMetric.DAY_TAG)

    private fun time() = compose.onNodeWithTag(ShopsListMetric.TIME_TAG)

    private fun alert() = compose.onNodeWithTag(ShopsListMetric.CART_ALERT_TAG)

    private fun cartRow() = compose.onNodeWithTag(ShopsListMetric.CART_ITEMS_TAG)

    private fun shopRow(id: String) = compose.onNodeWithTag(StardewTrackerListMetric.rowTag(ShopsListModel.LIST_ID, id))

    private fun pierre() = shopRow(PIERRE)

    private fun melon() = compose.onNodeWithTag(CartItemsMetric.lineTag(MELON_LINE))

    /** The list's day line, once the farm is read. */
    private fun waitForTheList(dayLine: String = "Friday, Spring 5") {
        waitFor(day())
        compose.waitUntil(TIMEOUT) { text(day()) == dayLine && exists(pierre()) }
    }

    private fun label(node: SemanticsNodeInteraction): String =
        node.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString(", ")

    private fun text(node: SemanticsNodeInteraction): String =
        node.fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().joinToString(" ")

    private fun stateOf(node: SemanticsNodeInteraction): String? =
        node.fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.StateDescription) { null }

    private fun actionLabels(node: SemanticsNodeInteraction): List<String> =
        node.fetchSemanticsNode().config.getOrElseNullable(SemanticsActions.CustomActions) { null }.orEmpty().map { it.label }

    private fun runAction(node: SemanticsNodeInteraction, label: String) {
        val action = node.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
        compose.runOnUiThread { action.action() }
        compose.waitForIdle()
    }

    private val isShopRow = SemanticsMatcher("a shop row") {
        it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }
            ?.startsWith(StardewTrackerListMetric.rowTag(ShopsListModel.LIST_ID, "")) == true
    }

    private fun barHeading(title: String) = compose.onNode(isHeading() and hasContentDescription(title, substring = true))

    private fun hubRow(title: String) = compose.onNode(
        hasContentDescription(title) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Explore))),
    )

    // endregion

    /**
     * iOS `testTheRenderedListComposesItsPartsAndItsControlsAct`: the field "Search shops"; the day; the alert's text; no
     * box and no "Mark" action on any row; the one "Time" stop (9:00 AM, Increase → "Time: 9:30 AM", Decrease → 9:00 AM,
     * at least 44 dp); "Bundle items the cart can sell" (44 dp) pushes the cart's items; Pierre's row holds its status,
     * has no custom action, is at least 44 dp and pushes his stock. On Spring 6 (a Saturday) no alert and no items row.
     */
    @Test
    fun theRenderedListComposesItsPartsAndItsControlsAct() {
        val farmId = farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()

        compose.onNode(hasSetTextAction() and hasContentDescription(ShopsListModel.PLACEHOLDER)).assertExists()
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).assertExists()
        assertEquals("Friday, Spring 5", text(day()))
        assertEquals("Traveling Cart is here — 44 open bundle items can appear in its stock", label(alert()))
        compose.onAllNodes(isShopRow)
            .fetchSemanticsNodes().also { assertTrue("no shop rows", it.isNotEmpty()) }
            .forEach { node ->
                val actions = node.config.getOrElseNullable(SemanticsActions.CustomActions) { null }.orEmpty().map { it.label }
                assertTrue("a shop row offers $actions", actions.none { it.startsWith("Mark") })
                assertEquals("a shop row has a box", null, node.config.getOrElseNullable(SemanticsProperties.StateDescription) { null })
            }

        assertEquals(ShopsListModel.TIME_LABEL, label(time()))
        assertEquals("9:00 AM", stateOf(time()))
        assertEquals("Time: 9:00 AM", text(time()))
        time().assertHeightIsAtLeast(44.dp)
        runAction(time(), StardewStepperCard.INCREASE)
        compose.waitUntil(TIMEOUT) { text(time()) == "Time: 9:30 AM" }
        assertEquals("9:30 AM", stateOf(time()))
        runAction(time(), StardewStepperCard.DECREASE)
        compose.waitUntil(TIMEOUT) { stateOf(time()) == "9:00 AM" }
        assertEquals("Time: 9:00 AM", text(time()))

        cartRow().assertHeightIsAtLeast(44.dp)
        assertEquals(ShopsListModel.CART_ITEMS_ROW_TITLE, label(cartRow()))
        cartRow().performClick()
        assertEquals("tab/Explore/shops/cartItems", route())
        back()
        waitForTheList()

        val pierreLabel = label(pierre())
        assertTrue(pierreLabel, pierreLabel.startsWith("Pierre's General Store"))
        assertTrue(pierreLabel, pierreLabel.contains("Open until 5:00 PM"))
        assertEquals("a shop row has no action", emptyList<String>(), actionLabels(pierre()))
        pierre().assertHeightIsAtLeast(44.dp)
        pierre().performClick()
        assertEquals("tab/Explore/shop/pierres-general-store", route())
        back()
        waitForTheList()

        timed { store.updateContext(farmId) { it.copy(day = 6) } }
        waitForTheList("Saturday, Spring 6")
        assertFalse("an alert on Saturday", exists(alert()))
        assertFalse("the items row on Saturday", exists(cartRow()))
    }

    /**
     * iOS `testTheRenderedCartItemsOpenTheirItems`: on Spring 5 the Melon of the Summer Crops Bundle, flagged for the cart
     * and out of season, is one node naming its bundle, at least 44 dp, whose tap pushes its item page.
     */
    @Test
    fun theRenderedCartItemsOpenTheirItems() {
        farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.cartItems(ShellTab.Explore))
        barHeading(ShopsStrings.CART_ITEMS_TITLE).assertExists()
        waitFor(melon())
        assertEquals("Melon, Summer Crops Bundle", label(melon()))
        melon().performScrollTo().assertHeightIsAtLeast(44.dp)
        assertFalse("a remix note on a standard farm", exists(compose.onNode(hasText(TravelingCartAlert.REMIX_NOTE))))
        melon().performClick()
        assertEquals(ShellRoutes.item(ShellTab.Explore, MELON), route())
        assertEquals("tab/Explore/item/(O)254", route())
    }

    /** The cart's page with nothing to list (no farm: no rooms) draws the empty text, and its bar has no farm line. */
    @Test
    fun theCartItemsWithNoItemDrawTheEmptyText() {
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.cartItems(ShellTab.Explore))
        waitFor(compose.onNode(hasContentDescription(CartItemsModel.EMPTY_TEXT)))
        compose.onNode(isHeading() and hasContentDescription(ShopsStrings.CART_ITEMS_TITLE)).assertExists()
    }

    /** A remixed farm: the alert carries the remix note under its text, and so does the cart's page. */
    @Test
    fun aRemixedFarmAddsTheRemixNote() {
        farm(day = 5, remixed = true)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()
        val alertLabel = label(alert())
        assertTrue(alertLabel, alertLabel.startsWith("Traveling Cart is here — "))
        assertTrue(alertLabel, alertLabel.endsWith("\n" + TravelingCartAlert.REMIX_NOTE))
        cartRow().performClick()
        waitFor(compose.onNode(hasContentDescription(TravelingCartAlert.REMIX_NOTE)))
    }

    /**
     * iOS `ShopsViews.swift:71-74`: on a cart day whose alert counts no item (every flagged out-of-season item of the
     * farm's open standard bundles checked off), the alert shows and the items row does not.
     */
    @Test
    fun aCartDayWithNothingToBuyShowsTheAlertWithoutTheItemsRow() {
        val farmId = farm(day = 5)
        val stored = timed { store.farms().first().single { it.id == farmId } }
        val center = ShopsCenter(CommunityCenterRooms(store, guideData))
        val flagged = timed { center.standardRooms(stored).first() }.flatMap { it.bundles }.flatMap { it.items }
            .filter { it.travelingMerchant && it.seasons.isNotEmpty() && "spring" !in it.seasons }
        assertTrue(flagged.isNotEmpty())
        timed { flagged.forEach { store.setCompleted(farmId, it.key.domain, it.key.entityId, true) } }
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()
        compose.waitUntil(TIMEOUT) { exists(alert()) && label(alert()).contains(" no open bundle items ") }
        assertEquals("Traveling Cart is here — no open bundle items out of season can appear in its stock", label(alert()))
        assertFalse("the items row with nothing to list", exists(cartRow()))
    }

    /**
     * A22: the list's openers live while the list is shown and are cleared when it leaves composition (a shop pushed
     * over it), so the entry's model never pushes from a screen that is not shown; Back sets them again.
     */
    @Test
    fun theOpenersAreSetOnlyWhileTheListIsShown() {
        farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()
        val model = checkNotNull(held().loaded.value).model
        assertTrue(compose.runOnIdle { model.openStockHandler != null && model.openCartItemsHandler != null })
        pierre().performClick()
        assertEquals("tab/Explore/shop/pierres-general-store", route())
        compose.waitUntil(TIMEOUT) { model.openStockHandler == null && model.openCartItemsHandler == null }
        back()
        waitForTheList()
        assertTrue(compose.runOnIdle { model.openStockHandler != null && model.openCartItemsHandler != null })
    }

    /** The cart page's openers: set while it is shown, cleared when an item page covers it, set again on Back (A22). */
    @Test
    fun theCartOpenerIsSetOnlyWhileTheCartPageIsShown() {
        farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.cartItems(ShellTab.Explore))
        waitFor(melon())
        val model = compose.runOnIdle {
            val owner: ViewModelStoreOwner = nav.getBackStackEntry(ShopsRoutes.cartItems(ShellTab.Explore))
            val factory = viewModelFactory { initializer<CartItemsHolder> { error("no holder") } }
            checkNotNull(ViewModelProvider.create(owner, factory)[CartItemsHolder.KEY, CartItemsHolder::class].loaded.value).model
        }
        assertTrue(compose.runOnIdle { model.openItemHandler != null })
        melon().performScrollTo().performClick()
        assertEquals("tab/Explore/item/(O)254", route())
        compose.waitUntil(TIMEOUT) { model.openItemHandler == null }
        back()
        waitFor(melon())
        assertTrue(compose.runOnIdle { model.openItemHandler != null })
    }

    /** A line the item graph does not know is text: one node "<name>, <bundle>", no click action, no button role. */
    @Test
    fun anUnknownCartItemIsText() {
        farm(day = 5)
        val model = CartItemsModel.of({ null }, store, ShopsCenter(CommunityCenterRooms(store, guideData)), room.scope())
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                val state by model.state.collectAsState()
                CartItemsScreen(state, graph = null, onOpen = { error("an unknown item opened") })
            }
        }
        waitFor(melon())
        assertEquals("Melon, Summer Crops Bundle", label(melon()))
        melon().assertHasNoClickAction()
        assertEquals(null, melon().fetchSemanticsNode().config.getOrElseNullable(SemanticsProperties.Role) { null })
    }

    /**
     * The stepper's touch buttons and its slider (`setProgress`) step the time, and, as iOS's `Stepper` with both closures
     * set (`ShopsViews.swift:97`), the buttons stay enabled at 6:00 AM and 2:00 AM, where a tap changes nothing.
     */
    @Test
    fun theStepperButtonsAndSliderStepTheTimeAndStayEnabledAtTheEnds() {
        farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()
        val earlier = compose.onNodeWithTag(ShopsListMetric.EARLIER_TAG, useUnmergedTree = true)
        val later = compose.onNodeWithTag(ShopsListMetric.LATER_TAG, useUnmergedTree = true)
        later.performClick()
        compose.waitUntil(TIMEOUT) { text(time()) == "Time: 9:30 AM" }
        earlier.performClick()
        compose.waitUntil(TIMEOUT) { text(time()) == "Time: 9:00 AM" }
        time().performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        compose.waitUntil(TIMEOUT) { text(time()) == "Time: 9:30 AM" }
        time().performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        compose.waitUntil(TIMEOUT) { text(time()) == "Time: 9:00 AM" }

        repeat(6) { earlier.performClick() }
        compose.waitUntil(TIMEOUT) { stateOf(time()) == "6:00 AM" }
        earlier.assertIsEnabled()
        earlier.performClick()
        compose.waitForIdle()
        assertEquals("6:00 AM", stateOf(time()))
        // TalkBack's Decrease at the start changes nothing either (S7a close-out).
        runAction(time(), StardewStepperCard.DECREASE)
        compose.waitForIdle()
        assertEquals("6:00 AM", stateOf(time()))

        repeat(40) { runAction(time(), StardewStepperCard.INCREASE) }
        compose.waitUntil(TIMEOUT) { stateOf(time()) == "2:00 AM" }
        later.assertIsEnabled()
        later.performClick()
        compose.waitForIdle()
        assertEquals("2:00 AM", stateOf(time()))
        earlier.performClick()
        compose.waitUntil(TIMEOUT) { stateOf(time()) == "1:30 AM" }
    }

    /**
     * A13: the picked time is the screen's saved state. Stepped to 10:00 AM, then the saved state restored over a fresh
     * ViewModel store (the process recreated: no holder survives), the new model opens at 10:00 AM, not 9:00 AM.
     */
    @Test
    fun aRestoredListOpensAtTheSavedTime() {
        farm(day = 5)
        val deps = ExploreDependencies(
            guideData = guideData,
            farmStore = store,
            push = {},
            openItem = {},
            openVillager = {},
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { 0 },
        )
        val first = ViewModelStore()
        val second = ViewModelStore()
        var current = first
        var loaded: ShopsListLoaded? = null
        val restoration = StateRestorationTester(compose)
        try {
            restoration.setContent {
                val owner = remember {
                    val viewModels = current
                    object : ViewModelStoreOwner {
                        override val viewModelStore: ViewModelStore = viewModels
                    }
                }
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    loaded = rememberShopsListLoaded(deps)
                }
            }
            // Hosted with no activity work of its own, the holder's load resumes on the main looper: idle it while waiting.
            pumpUntil { loaded != null }
            val before = checkNotNull(loaded).model
            compose.runOnIdle { before.stepTime(2) }
            pumpUntil { before.time.value == 1000 }
            pumpUntil { true } // the screen's collector saves the new time

            current = second
            restoration.emulateSavedInstanceStateRestore()
            pumpUntil { loaded != null && loaded?.model !== before }
            assertEquals("the restored list's time", 1000, checkNotNull(loaded).model.time.value)
        } finally {
            compose.runOnIdle {
                first.clear()
                second.clear()
            }
        }
    }

    /** Waits for [condition], idling the main looper on each check (where a ViewModel's coroutines resume). */
    private fun pumpUntil(condition: () -> Boolean) {
        compose.waitUntil(TIMEOUT) {
            shadowOf(Looper.getMainLooper()).idle()
            condition()
        }
    }

    /** The list's holder in its own entry on Explore (the screen put it there); never creates one. */
    private fun held(): ShopsListHolder = compose.runOnIdle {
        val owner: ViewModelStoreOwner = nav.getBackStackEntry(ShopsRoutes.shops(ShellTab.Explore))
        val factory = viewModelFactory { initializer<ShopsListHolder> { error("no holder") } }
        ViewModelProvider.create(owner, factory)[ShopsListHolder.KEY, ShopsListHolder::class]
    }

    /** iOS `testFactoryReturnsController`'s Shops half: the Explore hub's "Shops" row opens the list, bar "Shops". */
    @Test
    fun theShopsHubRowOpensTheList() {
        farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        hubRow(ShopsStrings.TITLE).performScrollTo().performClick()
        assertEquals("tab/Explore/shops", route())
        compose.onNode(isHeading() and hasContentDescription("Shops, Test Farm")).assertExists()
        waitForTheList()
        tab(ShellTab.Explore).assertIsSelected()
    }

    /** iOS `SearchTests.swift:706` `testAShopNoLongerInTheTableFallsBackToShops`: `shop:nope` draws the Shops list. */
    @Test
    fun aShopNoLongerInTheTableFallsBackToShops() {
        farm(day = 5)
        val gone = SearchEntity("shop:nope", SearchKind.SHOP, "Nope", null, listOf("Shop"), null)
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { SearchRouting.open(gone, ShellTab.Explore, navigator()) }
        assertEquals("tab/Explore/shop/nope", route())
        // The shop's tables load before the page knows the id is gone: the list's bar shows once they are read.
        waitFor(compose.onNode(isHeading() and hasContentDescription("Shops, Test Farm")))
        waitForTheList()
        compose.onNode(hasSetTextAction() and hasContentDescription(ShopsListModel.PLACEHOLDER)).assertExists()
    }

    /**
     * Every push of the Shops screens on a tab that is not Explore (sprint-6a LANES rule 5): the list, a shop, the cart's
     * items and an item from them, each on the tab it was opened from.
     */
    @Test
    fun everyShopsPushStaysOnTheFarmAndTodayTabs() {
        farm(day = 5)
        showShell()
        for (shellTab in listOf(ShellTab.Farm, ShellTab.Today)) {
            val key = shellTab.key
            tab(shellTab).performClick()
            push(ShopsRoutes.shops(shellTab))
            assertEquals("tab/$key/shops", route())
            waitForTheList()
            pierre().performClick()
            assertEquals("tab/$key/shop/pierres-general-store", route())
            back()
            waitForTheList()
            cartRow().performClick()
            assertEquals("tab/$key/shops/cartItems", route())
            waitFor(melon())
            melon().performScrollTo().performClick()
            assertEquals("tab/$key/item/(O)254", route())
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())
        }
    }

    /** A13, A22: the picked time and the search survive a tab switch and Back from a shop. */
    @Test
    fun theTimeAndTheSearchSurviveATabSwitchAndBack() {
        farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()
        runAction(time(), StardewStepperCard.INCREASE)
        runAction(time(), StardewStepperCard.INCREASE)
        compose.waitUntil(TIMEOUT) { stateOf(time()) == "10:00 AM" }
        pierre().performClick()
        back()
        waitForTheList()
        assertEquals("10:00 AM", stateOf(time()))
        tab(ShellTab.Farm).performClick()
        tab(ShellTab.Explore).performClick()
        waitForTheList()
        assertEquals("Time: 10:00 AM", text(time()))
        compose.onNode(hasSetTextAction() and hasContentDescription(ShopsListModel.PLACEHOLDER)).performTextInput("pierre")
        compose.waitUntil(TIMEOUT) { !exists(shopRow("blacksmith")) }
        tab(ShellTab.Farm).performClick()
        tab(ShellTab.Explore).performClick()
        waitForTheList()
        assertFalse("the search was lost", exists(shopRow("blacksmith")))
    }

    /**
     * Gate G4 through the screen: stepping the time, a search and a sort change nothing in the farm store (no tracker
     * row, no farm context, no farm preference); the time and the search write no display choice either, and the sort
     * writes the device-wide `shops` choice only (iOS `testTheTimePickerSavesNothing`'s `savedKeys`, `ShopsViewModelTests.
     * swift:56`).
     */
    @Test
    fun theTimeTheSearchAndTheSortWriteNothingToTheFarm() {
        val farmId = farm(day = 5)
        val displayPrefs = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val farmPrefs = context.getSharedPreferences("shops-screen-test", Context.MODE_PRIVATE)
        val rowsBefore = db.getTrackerProgressDao().allRows(farmId)
        val farmsBefore = timed { store.farms().first() }
        val farmPrefsBefore = farmPrefs.all.toMap()
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()
        val displayBefore = displayPrefs.all.toMap()
        runAction(time(), StardewStepperCard.INCREASE)
        runAction(time(), StardewStepperCard.DECREASE)
        runAction(time(), StardewStepperCard.DECREASE)
        compose.waitUntil(TIMEOUT) { stateOf(time()) == "8:30 AM" }
        compose.onNode(hasSetTextAction() and hasContentDescription(ShopsListModel.PLACEHOLDER)).performTextInput("store")
        compose.waitForIdle()
        assertEquals("the time or the search wrote a display choice", displayBefore, displayPrefs.all.toMap())
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.onNode(
            hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE, substring = true) and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("a Shops control wrote the tracker", rowsBefore, db.getTrackerProgressDao().allRows(farmId))
        assertEquals("a Shops control wrote the farm", farmsBefore, timed { store.farms().first() })
        assertEquals("a Shops control wrote a farm preference", farmPrefsBefore, farmPrefs.all.toMap())
        val displayAfter = displayPrefs.all.toMap()
        assertEquals(
            "the sort wrote a display choice other than shops",
            displayBefore - ShopsListModel.LIST_ID,
            displayAfter - ShopsListModel.LIST_ID,
        )
        assertEquals(
            ListSort.ALPHABETICAL,
            ListDisplayOptionsStore(displayPrefs).options(ShopsListModel.LIST_ID).sort,
        )
    }

    /**
     * S7a close-out: a shop route's `time` is read as the picked time only when it is a stop of the picker (the only
     * times the list passes); none, a word, a time past the picker or between its stops reads as 9:00 AM.
     */
    @Test
    fun aRoutesTimeIsAPickerStopElseNineAm() {
        fun time(value: String) = ShopsRoutes.time(Bundle().apply { putString(ShopsRoutes.TIME, value) })
        assertEquals(ShopTime.DEFAULT_TIME, ShopsRoutes.time(null))
        assertEquals(ShopTime.DEFAULT_TIME, ShopsRoutes.time(Bundle()))
        assertEquals(ShopTime.DEFAULT_TIME, time("abc"))
        assertEquals(ShopTime.DEFAULT_TIME, time("9999"))
        assertEquals(ShopTime.DEFAULT_TIME, time("1015"))
        assertEquals(1000, time("1000"))
        assertEquals(600, time("600"))
        assertEquals(2600, time("2600"))
    }

    // region the stock page (ASV-514)

    private fun facts() = compose.onNodeWithTag(ShopStockMetric.FACTS_TAG)

    /** The shop page's model in the current back-stack entry (the page put it there); never creates one. */
    private fun stockModel(): ShopStockModel = compose.runOnIdle {
        val owner: ViewModelStoreOwner = checkNotNull(nav.currentBackStackEntry)
        val factory = viewModelFactory { initializer<ShopStockHolder> { error("no stock holder") } }
        checkNotNull(ViewModelProvider.create(owner, factory)[ShopStockHolder.KEY, ShopStockHolder::class].loaded.value?.model)
    }

    /** The current entry holds a Shops list holder (built only by the list's screen). */
    private fun theEntryHoldsAListHolder(): Boolean = compose.runOnIdle {
        val owner: ViewModelStoreOwner = checkNotNull(nav.currentBackStackEntry)
        val factory = viewModelFactory { initializer<ShopsListHolder> { error("no list holder") } }
        runCatching { ViewModelProvider.create(owner, factory)[ShopsListHolder.KEY, ShopsListHolder::class] }.isSuccess
    }

    private fun stockRow(model: ShopStockModel, title: String): SemanticsNodeInteraction {
        val id = model.state.value.rows.first { it.title == title }.id
        return compose.onNodeWithTag(StardewTrackerListMetric.rowTag(ShopStockModel.LIST_ID, id))
    }

    private val isStockRow = SemanticsMatcher("a stock row") {
        it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }
            ?.startsWith(StardewTrackerListMetric.rowTag(ShopStockModel.LIST_ID, "")) == true
    }

    /** The shown stock rows' titles (each row's spoken label up to its first ", "). */
    private fun stockRowTitles(): List<String> = compose.onAllNodes(isStockRow).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.ContentDescription].joinToString(", ").substringBefore(", ") }

    /** Scrolls the stock list to the row titled [title] and returns it. */
    private fun scrolledTo(model: ShopStockModel, title: String): SemanticsNodeInteraction {
        val id = model.state.value.rows.first { it.title == title }.id
        val tag = StardewTrackerListMetric.rowTag(ShopStockModel.LIST_ID, id)
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag)) }.isSuccess
        }
        return compose.onNodeWithTag(tag)
    }

    /**
     * The page's model once the page is shown (its bar heading, which sits above the list) and the farm is read; [at]
     * is the facts' status line's start, read from the model. It waits on nothing inside the lazy list (the facts card,
     * the search field), so it holds however the list is scrolled (after Back, both may be off screen).
     */
    private fun waitForTheStock(at: String = "At 9:00 AM:"): ShopStockModel {
        var model: ShopStockModel? = null
        compose.waitUntil(TIMEOUT) {
            model = runCatching { stockModel() }.getOrNull()?.takeIf { it.state.value.isLoaded && at in it.state.value.facts }
            model != null
        }
        val shown = checkNotNull(model)
        waitFor(compose.onNode(isHeading() and hasContentDescription(shown.title, substring = true)))
        return shown
    }

    private fun stockSearch() = compose.onNode(hasSetTextAction() and hasContentDescription(ShopStockModel.PLACEHOLDER))

    private fun itemTitle(name: String) = compose.onNode(isHeading() and hasText(name))

    /**
     * iOS `ShopsScreenTests.swift:80` `testTheRenderedStockDrawsItsFactsAndItsItemRowsOpenThem`: Pierre's on Spring 1
     * has the field "Search stock"; one node holds the facts text; the Parsnip Seeds node holds "20g", is at least
     * 44 dp, and both its "Open Parsnip Seeds" action and its tap push its item page; Wallpaper offers no action.
     */
    @Test
    fun theRenderedStockDrawsItsFactsAndItsItemRowsOpenThem() {
        farm(day = 1)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shop(ShellTab.Explore, PIERRE))
        val model = waitForTheStock()

        waitFor(facts())
        stockSearch().assertExists()
        barHeading("Pierre's General Store, Test Farm").assertExists()
        assertTrue(model.facts, model.facts.startsWith("Run by Pierre, "))
        assertEquals(1, compose.onAllNodes(hasContentDescription(model.facts)).fetchSemanticsNodes().size)
        assertEquals(model.facts, label(facts()))
        assertTrue("the facts card has children", facts().fetchSemanticsNode().children.isEmpty())

        val parsnip = scrolledTo(model, "Parsnip Seeds")
        val parsnipLabel = label(parsnip)
        assertTrue(parsnipLabel, parsnipLabel.startsWith("Parsnip Seeds"))
        assertTrue(parsnipLabel, parsnipLabel.contains("20g"))
        parsnip.assertHeightIsAtLeast(44.dp)
        assertEquals(listOf("Open Parsnip Seeds"), actionLabels(parsnip))
        runAction(parsnip, "Open Parsnip Seeds")
        assertEquals(ShellRoutes.item(ShellTab.Explore, PARSNIP), route())
        assertEquals("tab/Explore/item/(O)472", route())
        back()
        waitForTheStock()
        scrolledTo(model, "Parsnip Seeds").performClick()
        assertEquals("tab/Explore/item/(O)472", route())
        back()
        waitForTheStock()

        val wallpaper = scrolledTo(model, "Wallpaper")
        assertEquals("Wallpaper offers an action", emptyList<String>(), actionLabels(wallpaper))
        wallpaper.assertHasNoClickAction()
    }

    /**
     * iOS `ShopsWiringTests.swift:94` `testTheShopsHubRowOpensTheListAndARowPushesItsStock`: the hub row opens the list;
     * Pierre's row pushes his page (bar "Pierre's General Store"); Back; the cart's row pushes "Cart bundle items".
     */
    @Test
    fun theShopsHubRowOpensTheListAndARowPushesItsStock() {
        farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        hubRow(ShopsStrings.TITLE).performScrollTo().performClick()
        assertEquals("tab/Explore/shops", route())
        waitForTheList()
        pierre().performClick()
        assertEquals("tab/Explore/shop/pierres-general-store", route())
        waitFor(barHeading("Pierre's General Store, Test Farm"))
        waitForTheStock()
        back()
        waitForTheList()
        cartRow().performClick()
        assertEquals("tab/Explore/shops/cartItems", route())
        barHeading(ShopsStrings.CART_ITEMS_TITLE).assertExists()
    }

    /**
     * iOS `makeStock(shopID:time: viewModel?.time)` (`ShopsFeature.swift:84-87`): two steps on the list (10:00 AM), then
     * Pierre's row opens his page at 10:00 AM: the route carries the time and the facts read "At 10:00 AM:".
     */
    @Test
    fun aStockPageShowsTheListsPickedTime() {
        farm(day = 5)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()
        runAction(time(), StardewStepperCard.INCREASE)
        runAction(time(), StardewStepperCard.INCREASE)
        compose.waitUntil(TIMEOUT) { stateOf(time()) == "10:00 AM" }
        pierre().performClick()
        assertEquals("tab/Explore/shop/pierres-general-store?time=1000", route())
        val model = waitForTheStock(at = "At 10:00 AM:")
        waitFor(facts())
        assertEquals(1000, model.time)
        assertTrue(label(facts()), label(facts()).contains("\nAt 10:00 AM: Open until 5:00 PM"))
    }

    /** iOS `ShopsWiringTests.swift:141` `testAStockItemOpensItsItemDetail`: Parsnip Seeds opens the item titled so. */
    @Test
    fun aStockItemOpensItsItemDetail() {
        farm(day = 1)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shop(ShellTab.Explore, PIERRE))
        val model = waitForTheStock()
        scrolledTo(model, "Parsnip Seeds").performClick()
        assertEquals("tab/Explore/item/(O)472", route())
        waitFor(itemTitle("Parsnip Seeds"))
    }

    /**
     * iOS `SearchTests.swift:690` `testABlacksmithSearchReturnsTheShopAndOpensItsStock`: the result reads
     * "Blacksmith, Clint · Pelican Town, Shop" (Sprint 2's row label), and opening it pushes the Blacksmith's page on
     * the searched tab at 9:00 AM, bar "Blacksmith".
     */
    @Test
    fun aBlacksmithSearchReturnsTheShopAndOpensItsStock() {
        farm(day = 5)
        val blacksmith = runBlocking { ShopsSearchProvider(guideData).searchEntities() }
            .single { it.id == ShopsSearchProvider.ID_PREFIX + "blacksmith" }
        assertEquals("Blacksmith, Clint · Pelican Town, Shop", SearchStrings.rowLabel(blacksmith))
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { SearchRouting.open(blacksmith, ShellTab.Explore, navigator()) }
        assertEquals("tab/Explore/shop/blacksmith", route())
        waitFor(barHeading("Blacksmith, Test Farm"))
        val model = waitForTheStock(at = "At 9:00 AM:")
        assertEquals("Blacksmith", model.title)
        assertFalse("the known shop built a Shops list", theEntryHoldsAListHolder())
    }

    /**
     * Every push of the stock page on a tab that is not Explore (sprint-6a LANES rule 5): the list's row (with its
     * picked time), a search result (opened through [SearchRouting.open]), and an item from the stock, each on the tab
     * it was opened from.
     */
    @Test
    fun everyStockPushStaysOnTheFarmAndTodayTabs() {
        farm(day = 1)
        val blacksmithResult = runBlocking { ShopsSearchProvider(guideData).searchEntities() }
            .single { it.id == ShopsSearchProvider.ID_PREFIX + "blacksmith" }
        showShell()
        for (shellTab in listOf(ShellTab.Farm, ShellTab.Today)) {
            val key = shellTab.key
            tab(shellTab).performClick()
            push(ShopsRoutes.shops(shellTab))
            waitForTheList("Monday, Spring 1")
            runAction(time(), StardewStepperCard.INCREASE)
            compose.waitUntil(TIMEOUT) { stateOf(time()) == "9:30 AM" }
            pierre().performClick()
            assertEquals("tab/$key/shop/pierres-general-store?time=930", route())
            val model = waitForTheStock(at = "At 9:30 AM:")
            scrolledTo(model, "Parsnip Seeds").performClick()
            assertEquals("tab/$key/item/(O)472", route())
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())

            compose.runOnUiThread { SearchRouting.open(blacksmithResult, shellTab, navigator()) }
            assertEquals("tab/$key/shop/blacksmith", route())
            val blacksmith = waitForTheStock()
            assertEquals("Blacksmith", blacksmith.title)
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
            assertEquals(shellTab.rootRoute, route())
        }
    }

    /**
     * Gate G4 on the stock page (iOS `ShopsWiringTests.swift:114-135`, its stock half): on Pierre's, Sort & filter offers
     * "Relevant now"; choosing "Show all" and opening Parsnip Seeds leave every tracker row and the farms unchanged (the
     * choice is the device-wide list option only).
     */
    @Test
    fun theStockSheetAndAnItemWriteNothingToTheFarm() {
        val farmId = farm(day = 1)
        val rowsBefore = db.getTrackerProgressDao().allRows(farmId)
        val farmsBefore = timed { store.farms().first() }
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shop(ShellTab.Explore, PIERRE))
        val model = waitForTheStock()
        assertFalse("Show all before the choice", model.state.value.visibleRows.any { it.relevantNow == false })
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        val inSheet = hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG))
        compose.onAllNodes(hasContentDescription(TrackerListState.RELEVANT_NOW_TITLE, substring = true) and inSheet)
            .fetchSemanticsNodes().also { assertTrue("the sheet offers no Relevant now", it.isNotEmpty()) }
        compose.onNode(hasContentDescription(TrackerListState.RELEVANT_NOW_OFF_TITLE, substring = true) and inSheet)
            .performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { model.state.value.visibleRows.any { it.relevantNow == false } }
        fun sheetShown() = compose.onAllNodes(hasTestTag(StardewFilterSheetMetric.TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        if (sheetShown()) Espresso.pressBack() // Back on the sheet's own window (the activity's Back pops the page)
        compose.waitUntil(TIMEOUT) { !sheetShown() }
        assertEquals("tab/Explore/shop/pierres-general-store", route())
        scrolledTo(model, "Parsnip Seeds").performClick()
        assertEquals("tab/Explore/item/(O)472", route())
        assertEquals("a stock control wrote the tracker", rowsBefore, db.getTrackerProgressDao().allRows(farmId))
        assertEquals("a stock control wrote the farm", farmsBefore, timed { store.farms().first() })
    }

    /**
     * A22: the page's item opener lives while the page is shown and is cleared when it leaves composition (an item
     * pushed over it), so the entry's model never pushes from a page that is not shown; Back sets it again.
     */
    @Test
    fun theStockOpenerIsSetOnlyWhileThePageIsShown() {
        farm(day = 1)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shop(ShellTab.Explore, PIERRE))
        val model = waitForTheStock()
        assertTrue(compose.runOnIdle { model.openItemHandler != null })
        scrolledTo(model, "Parsnip Seeds").performClick()
        assertEquals("tab/Explore/item/(O)472", route())
        compose.waitUntil(TIMEOUT) { model.openItemHandler == null }
        back()
        waitForTheStock()
        assertTrue(compose.runOnIdle { model.openItemHandler != null })
    }

    /** A13, A22: the page's search survives Back from an item and a tab switch; its time stays the route's. */
    @Test
    fun theStockSearchSurvivesATabSwitchAndBack() {
        farm(day = 1)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shop(ShellTab.Explore, PIERRE, 1000))
        val model = waitForTheStock(at = "At 10:00 AM:")
        assertTrue("Wallpaper before the search", exists(stockRow(model, "Wallpaper")))
        stockSearch().performTextInput("parsnip")
        compose.waitUntil(TIMEOUT) { !exists(stockRow(model, "Wallpaper")) }
        assertEquals(listOf("Parsnip Seeds"), stockRowTitles())
        stockRow(model, "Parsnip Seeds").performClick()
        assertEquals("tab/Explore/item/(O)472", route())
        back()
        waitForTheStock(at = "At 10:00 AM:")
        assertEquals("parsnip", model.search.value)
        assertEquals("the search was lost on Back", listOf("Parsnip Seeds"), stockRowTitles())
        tab(ShellTab.Farm).performClick()
        tab(ShellTab.Explore).performClick()
        waitForTheStock(at = "At 10:00 AM:")
        assertTrue("a new model after a tab switch", stockModel() === model)
        assertEquals("the search was lost on a tab switch", listOf("Parsnip Seeds"), stockRowTitles())
        stockSearch().assert(hasText("parsnip"))
    }

    /**
     * A13: the page's search is the screen's saved state. Typed, then the saved state restored over a fresh ViewModel
     * store (the process recreated: no holder survives), the new model has the search back.
     */
    @Test
    fun aRestoredStockPageKeepsItsSearch() {
        farm(day = 1)
        val deps = ExploreDependencies(
            guideData = guideData,
            farmStore = store,
            push = {},
            openItem = {},
            openVillager = {},
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { 0 },
        )
        val first = ViewModelStore()
        val second = ViewModelStore()
        var current = first
        var loaded: ShopStockLoaded? = null
        val restoration = StateRestorationTester(compose)
        try {
            restoration.setContent {
                val owner = remember {
                    val viewModels = current
                    object : ViewModelStoreOwner {
                        override val viewModelStore: ViewModelStore = viewModels
                    }
                }
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    loaded = rememberShopStockLoaded(deps, PIERRE, 1000)
                }
            }
            pumpUntil { loaded?.model != null }
            val before = checkNotNull(loaded?.model)
            compose.runOnIdle { before.search.value = "parsnip" }
            pumpUntil { true } // the screen's collector saves the new search

            current = second
            restoration.emulateSavedInstanceStateRestore()
            pumpUntil { loaded?.model != null && loaded?.model !== before }
            val after = checkNotNull(loaded?.model)
            assertEquals("the restored page's search", "parsnip", after.search.value)
            assertEquals(1000, after.time)
        } finally {
            compose.runOnIdle {
                first.clear()
                second.clear()
            }
        }
    }

    // endregion

    /** ASV-702: choosing A–Z on a shop's stock page redraws the stock in name order within each section. */
    @Test
    fun choosingAToZ_onAShopsStock_reordersTheRows() {
        farm(day = 1)
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shop(ShellTab.Explore, PIERRE))
        val model = waitForTheStock()
        compose.waitUntil(TIMEOUT) { stockRowTitles().size > 1 }
        val inGame = stockRowTitles()
        val bySection = model.state.value.visibleRows.groupBy { it.sectionTitle }.values
        val aToZ = bySection.flatMap { rows -> rows.map { it.title }.sortedBy { it.lowercase() } }
        assertNotEquals("the two orders differ", inGame, aToZ.take(inGame.size))

        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.onNode(
            hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE, substring = true) and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { model.state.value.options.sort == ListSort.ALPHABETICAL }
        compose.waitForIdle()

        val shown = stockRowTitles()
        assertTrue("$shown", shown.size > 1)
        assertEquals(aToZ.take(shown.size), shown)
        val saved = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertEquals(ListSort.ALPHABETICAL, ListDisplayOptionsStore(saved).options(ShopStockModel.LIST_ID).sort)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val PIERRE = "pierres-general-store"
        const val PARSNIP = "(O)472"
        const val MELON = "(O)254"
        const val MELON_LINE = "Summer Crops Bundle/Melon"
    }
}
