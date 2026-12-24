package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.view.InputEvent
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.setContent
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ads.AdHost
import com.pickledgames.stardewvalleyguide.ads.AdStartup
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk
import com.pickledgames.stardewvalleyguide.checkoff.CheckSound
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.checkoff.CheckSounds
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.pro.ProPurchases
import com.pickledgames.stardewvalleyguide.pro.PurchaseEvent
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.review.FullScreenAds
import com.pickledgames.stardewvalleyguide.review.PerfectionMilestones
import com.pickledgames.stardewvalleyguide.review.ReviewPromptPolicy
import com.pickledgames.stardewvalleyguide.review.ReviewPrompter
import com.pickledgames.stardewvalleyguide.review.ReviewSuppression
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.SearchProviders
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.testing.resizeWindow
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.today.TodayTags
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridMetric
import com.pickledgames.stardewvalleyguide.widgets.WidgetDeepLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/**
 * The split shell (ASV-670), ports of iOS `SplitShellTests.swift` and `SplitShellHostTests.swift` at `034ccf35` over
 * the real [StardewShell], in a tablet window unless a test names another.
 *
 * Not applicable on Android: the stack-instance identity assertions (UIKit moves the same view controllers; here the
 * NavHost stays where it is), `testAFramePinnedContentScreenStandsBesideTheSidebar`,
 * `testInThePortraitOverlayTheBannerStaysOffTheSidebar` and `testGoingFromSidebarAwayToTiledLaysTheBannerOutAgain`
 * (no overlay or hideable sidebar).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Real text widths: the legacy shadows measure a character as a pixel.
@Config(application = Application::class, sdk = [35], qualifiers = WideWindows.TABLET)
class SplitShellTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences: SharedPreferences =
        context.getSharedPreferences("split-shell-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var scenario: ActivityScenario<out ComponentActivity>? = null
    private lateinit var activity: ComponentActivity
    private lateinit var nav: NavHostController
    private var dialog by mutableStateOf(false)
    private var sheet by mutableStateOf(false)
    private val restore = mutableListOf<() -> Unit>()

    @After
    fun close() {
        scenario?.close()
        restore.forEach { it() }
    }

    // Hosting

    /** The whole shell in a [ComponentActivity], with a dialog and a sheet a test can raise over it. */
    @OptIn(ExperimentalMaterial3Api::class)
    private fun showShell(
        environment: ShellEnvironment = shellTestEnvironment(guideData, store),
        pro: ProServices? = ProServices(StillPurchases(), MutableStateFlow(false)),
        prepare: (ComponentActivity) -> Unit = {},
        wrap: @androidx.compose.runtime.Composable (ComponentActivity, NavHostController, @androidx.compose.runtime.Composable () -> Unit) -> Unit =
            { _, _, content -> content() },
    ) {
        val launched = ActivityScenario.launch(ComponentActivity::class.java)
        scenario = launched
        launched.onActivity { host ->
            activity = host
            prepare(host)
            host.setContent {
                nav = rememberNavController()
                StardewTheme(darkTheme = false, language = L10n.language) {
                    CompositionLocalProvider(LocalProServices provides pro) {
                        WithShellEnvironment(environment) {
                            wrap(host, nav) { StardewShell(farmName = null, navController = nav) }
                            if (dialog) Dialog({ dialog = false }) { Text("a dialog") }
                            if (sheet) ModalBottomSheet({ sheet = false }) { Text("a sheet") }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun row(tab: ShellTab) = compose.onNodeWithTag(StardewSidebarMetric.rowTag(tab.key))

    private fun tapRow(tab: ShellTab) {
        row(tab).performClick()
        compose.waitForIdle()
    }

    private fun push(route: String) {
        compose.runOnUiThread { ShellNavigator(nav).push(route) }
        compose.waitForIdle()
    }

    private fun nodes(matcher: SemanticsMatcher, unmerged: Boolean = false): List<SemanticsNode> =
        compose.onAllNodes(matcher, unmerged).fetchSemanticsNodes()

    private fun exists(matcher: SemanticsMatcher) = nodes(matcher).isNotEmpty()

    /** Only the row of [tab] is selected. */
    private fun assertSelected(tab: ShellTab) {
        compose.waitForIdle()
        ShellTab.entries.forEach { if (it == tab) row(it).assertIsSelected() else row(it).assertIsNotSelected() }
    }

    /**
     * A key press through the input pipeline of the window that would get it: the last window added, so a dialog's
     * or a sheet's while one is up, as on a device.
     */
    private fun press(code: Int, meta: Int = KeyEvent.META_CTRL_ON) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            scenario!!.onActivity {
                val window = WindowInspector.getGlobalWindowViews().last()
                val event = KeyEvent(0L, 0L, action, code, 0, meta)
                ReflectionHelpers.callInstanceMethod<Unit>(
                    window.parent,
                    "dispatchInputEvent",
                    ClassParameter.from(InputEvent::class.java, event),
                )
            }
            compose.waitForIdle()
        }
    }

    private val numberKeys = listOf(
        KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_5,
    )

    // The layouts

    @Test
    fun theSidebarListsTheFiveSectionsInTabOrder_andThereIsNoStrip() {
        showShell()
        val rows = ShellTab.entries.map { it to row(it).getBoundsInRoot() }
        rows.zipWithNext { (_, above), (_, below) -> assertTrue("in tab order", above.bottom <= below.top) }
        ShellTab.entries.forEach { tab ->
            compose.onNode(hasText(tab.title) and hasAnyAncestor(hasTestTag(StardewSidebarMetric.rowTag(tab.key))), true)
                .assertIsDisplayed()
            val config = row(tab).fetchSemanticsNode().config
            assertEquals(Role.Tab, config.getOrNull(SemanticsProperties.Role))
        }
        assertSelected(ShellTab.Today)
        assertFalse("no wood strip", exists(hasTestTag("wood_tab_strip")))
        val sidebar = compose.onNodeWithTag(StardewSidebarMetric.TAG).fetchSemanticsNode()
        assertEquals("read as one group, before the content", true, sidebar.config.getOrNull(SemanticsProperties.IsTraversalGroup))
        assertEquals(320.dp.value, compose.onNodeWithTag(StardewSidebarMetric.TAG).getBoundsInRoot().right.value, 0.5f)
        // Read as one group, before the content: a screen reader does not weave the rows into the page.
        assertTrue(sidebar.config.getOrNull(SemanticsProperties.IsTraversalGroup) == true)
    }

    @Test
    @Config(qualifiers = WideWindows.FOLDABLE)
    fun anUnfoldedFoldableHasTheNarrowSidebar() {
        showShell()
        assertEquals(240f, compose.onNodeWithTag(StardewSidebarMetric.TAG).getBoundsInRoot().right.value, 0.5f)
    }

    @Test
    @Config(qualifiers = WideWindows.PHONE_LANDSCAPE)
    fun aPhoneInLandscapeKeepsTheStrip_andIgnoresTheKeys() {
        showShell()
        assertFalse(exists(hasTestTag(StardewSidebarMetric.TAG)))
        assertTrue(exists(hasTestTag("wood_tab_strip")))
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        // A page with no text field: the keys are heard by nothing but the shell.
        push(ShellRoutes.comingSoon(ShellTab.Farm, "Locked"))
        press(KeyEvent.KEYCODE_2)
        press(KeyEvent.KEYCODE_F)
        assertEquals("tab/Farm/soon/named/Locked", route())
    }

    // Selection and taps

    @Test
    fun selectingARowHighlightsIt_andShowsItsSection() {
        showShell()
        listOf(ShellTab.Farm, ShellTab.Villagers, ShellTab.Explore, ShellTab.Checklists, ShellTab.Today).forEach {
            tapRow(it)
            assertEquals(it.rootRoute, route())
            assertSelected(it)
        }
    }

    /** iOS `testATapOnTheChosenRowPopsToTheHub`: another row keeps the section's stack, the chosen row pops it. */
    @Test
    fun aTapOnTheChosenRowPopsToTheHub() {
        showShell()
        tapRow(ShellTab.Villagers)
        push(ShellRoutes.villager(ShellTab.Villagers, "Abigail"))
        tapRow(ShellTab.Farm)
        assertEquals(ShellTab.Farm.rootRoute, route())
        tapRow(ShellTab.Villagers)
        assertEquals("leaving and returning pops nothing", "tab/Villagers/villager/Abigail", route())
        tapRow(ShellTab.Villagers)
        assertEquals(ShellTab.Villagers.rootRoute, route())
    }

    @Test
    fun everyHubSearchRouteSelectsItsSidebarRow() {
        showShell()
        val entities = runBlocking { SearchProviders.all(guideData).flatMap { it.searchEntities() } }
        val perKind = entities.distinctBy { it.kind }
        assertEquals(SearchKind.entries.toSet(), perKind.map { it.kind }.toSet())
        for (tab in ShellTab.entries.filter { it != ShellTab.Today }) {
            for (entity in perKind) {
                tapRow(tab)
                if (route() != tab.rootRoute) tapRow(tab)
                compose.runOnUiThread { SearchRouting.open(entity, tab, ShellNavigator(nav)) }
                compose.waitForIdle()
                assertTrue("${entity.kind} from $tab pushes", route() != tab.rootRoute)
                assertSelected(tab)
            }
        }
    }

    @Test
    fun aDeepLinkSelectsItsRow() {
        showShell()
        listOf(
            WidgetDeepLink.Host.PERFECTION to ShellTab.Checklists,
            WidgetDeepLink.Host.TODAY to ShellTab.Today,
            WidgetDeepLink.Host.PAYWALL to ShellTab.Explore,
        ).forEach { (link, tab) ->
            compose.runOnUiThread { nav.openDeepLink(link) }
            assertSelected(tab)
        }
    }

    // Keys

    @Test
    fun ctrlOneToFiveSelectTheSections_withNothingFocused() {
        showShell()
        for (index in ShellTab.entries.indices.reversed()) {
            press(numberKeys[index])
            assertEquals(ShellTab.entries[index].rootRoute, route())
            assertSelected(ShellTab.entries[index])
        }
    }

    /** As iOS `selectSectionCommand`: the key only selects, so the chosen section keeps its pushed screen. */
    @Test
    fun ctrlTheChosenNumberKeepsThePushedScreen_andAnotherNumberKeepsTheStack() {
        showShell()
        tapRow(ShellTab.Villagers)
        push(ShellRoutes.villager(ShellTab.Villagers, "Abigail"))
        press(KeyEvent.KEYCODE_2)
        assertEquals("tab/Villagers/villager/Abigail", route())
        press(KeyEvent.KEYCODE_4)
        press(KeyEvent.KEYCODE_2)
        assertEquals("tab/Villagers/villager/Abigail", route())
    }

    @Test
    fun aNumberOrAnFWithoutCtrlAloneDoesNothing() {
        showShell()
        tapRow(ShellTab.Farm)
        for (meta in listOf(0, KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON, KeyEvent.META_ALT_ON)) {
            press(KeyEvent.KEYCODE_2, meta)
            press(KeyEvent.KEYCODE_F, meta)
            assertEquals(ShellTab.Farm.rootRoute, route())
        }
        assertFalse("the search did not come up", exists(hasText(ShellStrings.CANCEL_SEARCH)))
    }

    /** iOS `testHubSearchIsOfferedOnEveryHubButToday`. */
    @Test
    fun ctrlFFocusesTheSearchOnEveryHubButToday() {
        showShell()
        push(ShellRoutes.comingSoon(ShellTab.Today, "Locked"))
        press(KeyEvent.KEYCODE_F)
        assertEquals("Today has no hub search, so nothing moves", "tab/Today/soon/named/Locked", route())
        assertFalse(exists(hasSetTextAction()))
        for (tab in ShellTab.entries.filter { it != ShellTab.Today }) {
            tapRow(tab)
            press(KeyEvent.KEYCODE_F)
            compose.onNode(hasSetTextAction()).assertIsFocused()
            compose.onNodeWithText(ShellStrings.CANCEL_SEARCH).assertIsDisplayed()
        }
    }

    /** iOS `testFocusingTheHubSearchPopsToTheHubAndActivatesIt`; the text field keeps its own keys meanwhile. */
    @Test
    fun ctrlFPopsToTheHubAndFocusesItsSearch() {
        showShell()
        tapRow(ShellTab.Villagers)
        push(ShellRoutes.villager(ShellTab.Villagers, "Abigail"))
        press(KeyEvent.KEYCODE_F)
        assertEquals(ShellTab.Villagers.rootRoute, route())
        compose.onNode(hasSetTextAction()).assertIsFocused()

        press(KeyEvent.KEYCODE_1, meta = 0)
        press(KeyEvent.KEYCODE_F, meta = 0)
        assertEquals("plain keys are typed", "1f", typed())
        assertEquals(ShellTab.Villagers.rootRoute, route())
    }

    private fun typed(): String? =
        compose.onNode(hasSetTextAction()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    @Test
    fun theKeysAreIgnoredWhileADialogIsUp() = ignoredWhile { dialog = it }

    @Test
    fun theKeysAreIgnoredWhileASheetIsUp() = ignoredWhile { sheet = it }

    private fun ignoredWhile(show: (Boolean) -> Unit) {
        showShell()
        tapRow(ShellTab.Farm)
        compose.runOnUiThread { show(true) }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_2)
        press(KeyEvent.KEYCODE_F)
        assertEquals(ShellTab.Farm.rootRoute, route())
        compose.runOnUiThread { show(false) }
        compose.waitForIdle()
        assertFalse("nothing was left pending", exists(hasText(ShellStrings.CANCEL_SEARCH)))
        press(KeyEvent.KEYCODE_2)
        assertEquals("heard again once it is gone", ShellTab.Villagers.rootRoute, route())
    }

    /**
     * iOS `testThePaywallOnSplitSuppressesAndLeavingItReleases`: the Pro page is seen on the split shell, holding the
     * review prompt until it is left. Unlike iOS, where ⌘1 leaves it, Ctrl is ignored on the paywall here.
     */
    @Test
    fun thePaywallOnSplitIsSeen_ignoresTheKeys_andIsReleasedOnLeaving() {
        var time = 1_000_000L
        val suppression = ReviewSuppression { time }
        val prompter = ReviewPrompter(
            ReviewPromptPolicy(preferences, "1") { time },
            PerfectionMilestones(preferences),
            requester = { null },
            ads = object : FullScreenAds {
                override val isShowing = false
                override val lastActivityAt: Long? = null
                override fun suppress(millis: Long) = Unit
            },
            isFormShowing = { false },
            suppression,
            scope,
        )
        val silent = object : CheckSounds {
            override fun play(sound: CheckSound) = Unit

            override fun release() = Unit
        }
        var services: ShellServices? = null
        showShell(pro = ProServices(StillPurchases(), MutableStateFlow(false))) { host, navController, content ->
            val built = services ?: ShellServices(
                host, store, CheckSoundPlayer(flowOf(false), { false }, silent), ads = null, review = prompter,
                purchasing = null,
            ).also { services = it }
            built.Provide(navController, content)
        }
        assertFalse(suppression.isSuppressed)
        compose.runOnUiThread { ShellNavigator(nav).openPro() }
        assertSelected(ShellTab.Explore)
        assertTrue("the Pro page on the split holds the prompt", suppression.isSuppressed)
        press(KeyEvent.KEYCODE_1)
        press(KeyEvent.KEYCODE_F)
        assertEquals("tab/Explore/pro", route())

        tapRow(ShellTab.Today)
        time += ReviewSuppression.QUIET_PERIOD_MS
        compose.waitForIdle()
        assertFalse(suppression.isSuppressed)
    }

    // Co-op

    /**
     * iOS `testCoopBarItemsWorkInTheSecondaryColumn`: the switcher works beside the sidebar, and a sidebar tap is the
     * strip's: a tab the switch left behind comes back at its root.
     */
    @Test
    fun theCoopSwitcherWorks_andASidebarTapPopsTheStaleTab() {
        val farm = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam: PlayerRecord = runBlocking { withTimeout(TIMEOUT) { coop.addPlayer(farm, "Sam") } }
        showShell(liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope(), coop))
        tapRow(ShellTab.Checklists)
        push(ShellRoutes.comingSoon(ShellTab.Checklists, "Locked"))
        tapRow(ShellTab.Today)

        val chip = hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG)
        compose.waitUntil(TIMEOUT) { nodes(chip, unmerged = true).size == 1 }
        compose.onNode(chip, useUnmergedTree = true).performClick()
        val id = PlayerRecord.progressPlayerId(sam.id, farm)
        val menu = nodes(SemanticsMatcher("a menu row") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(StardewPlayerSwitcherMetric.rowTag("")) == true
        }, unmerged = true)
        assertEquals("the menu offers both", 2, menu.size)
        compose.onNode(hasTestTag(StardewPlayerSwitcherMetric.rowTag(id)), useUnmergedTree = true).performClick()
        compose.waitUntil(TIMEOUT) {
            nodes(chip, unmerged = true).single().config.getOrNull(SemanticsProperties.StateDescription) == "Sam"
        }
        compose.waitForIdle()

        tapRow(ShellTab.Checklists)
        assertEquals(ShellTab.Checklists.rootRoute, route())
    }

    // Rotation, fold and split screen

    /** Seams of the real [ShellActivity], which re-creates itself from saved state on a window change. */
    private fun useShellActivity() {
        val saved = listOf(
            ShellActivity.farmStoreProvider, ShellActivity.guideDataProvider, ShellActivity.farmDayStart,
            ShellActivity.farmDayStopped, ShellActivity.spriteWarmUp, ShellActivity.backdropPrewarm,
        )
        @Suppress("UNCHECKED_CAST")
        restore += {
            ShellActivity.farmStoreProvider = saved[0] as (Context) -> FarmStore
            ShellActivity.guideDataProvider = saved[1] as (Context) -> com.pickledgames.stardewvalleyguide.guidedata.GuideData
            ShellActivity.farmDayStart = saved[2] as (CoroutineScope, FarmStore, CoopPlayers, kotlinx.coroutines.flow.StateFlow<Boolean>, Context) -> Unit
            ShellActivity.farmDayStopped = saved[3] as (Boolean) -> Unit
            ShellActivity.spriteWarmUp = saved[4] as (Context) -> Unit
            ShellActivity.backdropPrewarm = saved[5] as (Context, androidx.compose.ui.unit.IntSize, Boolean) -> Unit
        }
        ShellActivity.farmStoreProvider = { store }
        ShellActivity.guideDataProvider = { guideData }
        ShellActivity.farmDayStart = { _, _, _, _, _ -> }
        ShellActivity.farmDayStopped = {}
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
    }

    private fun shellRoute(launched: ActivityScenario<ShellActivity>): String? {
        compose.waitForIdle()
        var route: String? = null
        launched.onActivity { route = it.navigator?.currentRoute() }
        return route
    }

    /** The page's one scrolling list. */
    private fun list() = compose.onNode(hasScrollToNodeAction())

    /** The words and place of everything named inside the list: the scroll position as it is seen. */
    private fun seen(): List<Pair<String, DpRect>> {
        val inList = SemanticsMatcher("named") { it.config.contains(SemanticsProperties.ContentDescription) } and
            hasAnyAncestor(hasScrollToNodeAction())
        val density = context.resources.displayMetrics.density
        return nodes(inList).map { node ->
            val bounds = node.boundsInRoot
            node.config[SemanticsProperties.ContentDescription].first() to DpRect(
                (bounds.left / density).dp, (bounds.top / density).dp,
                (bounds.right / density).dp, (bounds.bottom / density).dp,
            )
        }
    }

    /**
     * Ports `testMovingToSplitAndBackKeepsEveryStackInstanceAndTheSection`,
     * `testASizeClassRoundTripKeepsTheSectionAndItsStack` and `testARotationSizedChangeKeepsTheSplitAndItsChildren`:
     * a villager's page, scrolled, over the scrolled grid. Fails when the NavHost's place in the composition differs
     * between the two layouts: the route survives that, the scroll positions do not.
     */
    @Test
    fun aSizeRoundTripKeepsTheSectionAndItsStack() {
        useShellActivity()
        val launched = ActivityScenario.launch(ShellActivity::class.java)
        scenario = launched
        compose.waitForIdle()
        tapRow(ShellTab.Villagers)
        val hubRow = hasContentDescription("Villagers") and hasClickAction() and
            hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Villagers)))
        compose.onNode(hubRow).performClick()
        val tiles = hasTestTag(VillagersGridMetric.TILE_TAG)
        compose.waitUntil(TIMEOUT) { exists(tiles) }
        list().performScrollToIndex(3)
        compose.waitForIdle()
        val grid = seen()
        val gridRoute = shellRoute(launched)
        val tile = nodes(tiles).map { it.config[SemanticsProperties.ContentDescription].first() }[1]
        compose.onNode(tiles and hasContentDescription(tile)).performClick()
        compose.waitUntil(TIMEOUT) { shellRoute(launched) != gridRoute }
        val page = shellRoute(launched)
        // The page's late rows ("Show on map" among them) are in before anything is measured.
        compose.waitUntil(TIMEOUT) { exists(hasTestTag(VillagerDetailMetric.SHOW_ON_MAP_TAG)) }
        val top = seen()
        // The buttons at the top: an item there from the page's first frame. Further down, the villager page lands
        // elsewhere after any re-creation (rows that arrive late), in either layout: not this ticket's.
        list().performScrollToIndex(1)
        compose.waitForIdle()
        val scrolled = seen()
        assertNotEquals("the page scrolled", top, scrolled)

        launched.resizeWindow(WideWindows.PHONE_LANDSCAPE)
        compose.waitForIdle()
        assertTrue("tabs on the phone", exists(hasTestTag("wood_tab_strip")))
        assertFalse(exists(hasTestTag(StardewSidebarMetric.TAG)))
        assertEquals(page, shellRoute(launched))
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Villagers.key)).assertIsSelected()
        // The position is checked here too: a NavHost that moved would miss the saved state on the phone, and still find
        // it again back on the tablet, where the registry had kept it.
        val where = scrolled.take(3).map { it.first }
        runCatching { compose.waitUntil(TIMEOUT) { seen().take(3).map { it.first } == where } }
        assertEquals("the page's scroll position on the phone", where, seen().take(3).map { it.first })

        launched.resizeWindow(WideWindows.TABLET)
        compose.waitForIdle()
        assertEquals(page, shellRoute(launched))
        assertSelected(ShellTab.Villagers)
        runCatching { compose.waitUntil(TIMEOUT) { seen() == scrolled } }
        assertEquals("the page's scroll position", scrolled, seen())

        launched.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(TIMEOUT) { shellRoute(launched) == gridRoute && exists(tiles) }
        compose.waitForIdle()
        assertEquals("the grid's scroll position", grid, seen())
    }

    // Banner and insets

    private fun dispatchInsets(insets: WindowInsetsCompat) {
        scenario!!.onActivity {
            val view = it.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        compose.waitForIdle()
    }

    private class StillPurchases : ProPurchases {
        override val price = MutableStateFlow<String?>(null)
        override val busy = MutableStateFlow(false)
        override val events = MutableSharedFlow<PurchaseEvent>()

        override fun buy(activity: Activity) = Unit

        override fun restore() = Unit

        override suspend fun refresh(): Boolean = true
    }

    /** The shell with a fake ad SDK's banner, arrived: no request leaves the test. */
    private fun showShellWithBanner(): FakeAdSdk {
        val sdk = FakeAdSdk()
        var ad by mutableStateOf<AdHost?>(null)
        showShell(
            prepare = { host ->
                ad = AdHost(host, sdk, StillPurchases(), MutableStateFlow(false), AdStartup(scope), debug = true)
            },
        ) { _, _, content ->
            CompositionLocalProvider(LocalShellBanner provides { ad?.Banner() }) {
                content()
            }
        }
        compose.waitUntil(TIMEOUT) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            sdk.banners.isNotEmpty()
        }
        compose.runOnUiThread { sdk.banners.single().arrive() }
        compose.waitForIdle()
        return sdk
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getBoundsInRoot()

    /**
     * iOS `testTheBannerSitsWithinTheSecondaryColumn`: the banner is asked for at the content's width, stands on the
     * bottom edge beside the sidebar, and the screens end at its top.
     */
    @Test
    fun theBannerSpansTheContentArea_neverUnderTheSidebar() {
        val sdk = showShellWithBanner()
        assertEquals("asked for at the content's width", 1194 - 320, sdk.banners.single().widthDp)
        val banner = bounds(AdHost.BANNER_TAG)
        val sidebar = bounds(StardewSidebarMetric.TAG)
        assertEquals(sidebar.right.value, banner.left.value, 0.5f)
        assertEquals(1194f, banner.right.value, 0.5f)
        assertEquals("on the bottom edge", 834f, banner.bottom.value, 0.5f)
        assertEquals("the screen ends at the banner", banner.top.value, bounds(TodayTags.SCREEN).bottom.value, 0.5f)
    }

    /**
     * A status bar, a navigation bar, a cutout on each side and the keyboard: the sidebar keeps clear of the start
     * cutout and the bars, and ends above the keyboard; the content keeps clear of the end cutout and the navigation
     * bar, and ends at the keyboard's top; the banner stays on the navigation bar, under the keyboard.
     */
    @Test
    @Config(qualifiers = "w1194dp-h834dp-mdpi")
    fun theSidebarContentAndBannerKeepClearOfTheBarsTheCutoutsAndTheKeyboard() {
        showShellWithBanner()
        tapRow(ShellTab.Farm)
        val bars = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(32, 0, 40, 0))
        dispatchInsets(bars.build())
        val hub = hubTestTag(ShellTab.Farm)
        assertEquals("the rows' width, past the cutout", 352f, bounds(StardewSidebarMetric.TAG).right.value, 0.5f)
        assertTrue(row(ShellTab.Today).getBoundsInRoot().left >= 32.dp)
        assertTrue(row(ShellTab.Today).getBoundsInRoot().top >= 24.dp)
        assertEquals("no second start inset", 352f, bounds(hub).left.value, 0.5f)
        assertEquals(352f, bounds(AdHost.BANNER_TAG).left.value, 0.5f)
        assertEquals(1194f - 40f, bounds(AdHost.BANNER_TAG).right.value, 0.5f)
        assertEquals(1194f - 40f, bounds(hub).right.value, 0.5f)
        assertEquals("above the navigation bar", 834f - 48f, bounds(AdHost.BANNER_TAG).bottom.value, 0.5f)
        assertEquals(bounds(AdHost.BANNER_TAG).top.value, bounds(hub).bottom.value, 0.5f)

        dispatchInsets(bars.setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 650)).build())
        assertEquals("the screens end at the keyboard", 834f - 650f, bounds(hub).bottom.value, 0.5f)
        assertEquals("the banner does not ride on it", 834f - 48f, bounds(AdHost.BANNER_TAG).bottom.value, 0.5f)
        row(ShellTab.Explore).performScrollTo()
        assertTrue("every row can be reached above it", row(ShellTab.Explore).getBoundsInRoot().bottom <= (834 - 650).dp)
    }

    // Large text

    @Test
    @Config(qualifiers = WideWindows.FOLDABLE, fontScale = 2f)
    fun largeTextBreaksNoWord() {
        L10nTestAssets.use("de")
        showShell()
        ShellTab.entries.forEach { tab ->
            val title = trc("AppShell", tab.title)
            val text = compose.onNode(
                hasText(title) and hasAnyAncestor(hasTestTag(StardewSidebarMetric.rowTag(tab.key))),
                useUnmergedTree = true,
            ).fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            text.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            val layout = layouts.single()
            assertFalse("$title is cut off", layout.didOverflowHeight)
            for (line in 0 until layout.lineCount) {
                assertTrue("$title is cut off", layout.getLineRight(line) <= layout.size.width + 1)
            }
            for (line in 0 until layout.lineCount - 1) {
                val end = layout.getLineEnd(line)
                assertTrue("$title breaks inside a word at $end", title[end - 1] == ' ' || title[end] == ' ')
            }
            assertTrue("$title is inside its row", text.boundsInRoot.right <= row(tab).fetchSemanticsNode().boundsInRoot.right)
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
