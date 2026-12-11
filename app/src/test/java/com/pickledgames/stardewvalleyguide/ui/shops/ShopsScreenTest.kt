package com.pickledgames.stardewvalleyguide.ui.shops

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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.pickledgames.stardewvalleyguide.shops.CartItemsModel
import com.pickledgames.stardewvalleyguide.shops.ShopsCenter
import com.pickledgames.stardewvalleyguide.shops.ShopsListModel
import com.pickledgames.stardewvalleyguide.shops.TravelingCartAlert
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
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
import android.os.Looper

/**
 * ASV-513: the Shops list and the cart's items, hosted in the whole shell over the bundled tables and a Room farm.
 * Ports iOS `ShopsScreenTests.swift:27` `testTheRenderedListComposesItsPartsAndItsControlsAct`, `:103`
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
        compose.onNode(isHeading() and hasContentDescription("Shops, Test Farm")).assertExists()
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
     * row, no farm context); the sort is the device-wide list choice only.
     */
    @Test
    fun theTimeTheSearchAndTheSortWriteNothingToTheFarm() {
        val farmId = farm(day = 5)
        val rowsBefore = db.getTrackerProgressDao().allRows(farmId)
        val farmsBefore = timed { store.farms().first() }
        showShell()
        tab(ShellTab.Explore).performClick()
        push(ShopsRoutes.shops(ShellTab.Explore))
        waitForTheList()
        runAction(time(), StardewStepperCard.INCREASE)
        runAction(time(), StardewStepperCard.DECREASE)
        runAction(time(), StardewStepperCard.DECREASE)
        compose.waitUntil(TIMEOUT) { stateOf(time()) == "8:30 AM" }
        compose.onNode(hasSetTextAction() and hasContentDescription(ShopsListModel.PLACEHOLDER)).performTextInput("store")
        compose.onNodeWithContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true).performClick()
        compose.onNode(
            hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE, substring = true) and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals("a Shops control wrote the tracker", rowsBefore, db.getTrackerProgressDao().allRows(farmId))
        assertEquals("a Shops control wrote the farm", farmsBefore, timed { store.farms().first() })
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val PIERRE = "pierres-general-store"
        const val MELON = "(O)254"
        const val MELON_LINE = "Summer Crops Bundle/Melon"
    }
}
