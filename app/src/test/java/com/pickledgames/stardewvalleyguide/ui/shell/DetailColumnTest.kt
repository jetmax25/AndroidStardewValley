package com.pickledgames.stardewvalleyguide.ui.shell

import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailStrings
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import android.view.InputEvent
import android.view.KeyEvent
import android.view.inspector.WindowInspector
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy
import com.pickledgames.stardewvalleyguide.ads.AdHost
import com.pickledgames.stardewvalleyguide.ads.AdStartup
import com.pickledgames.stardewvalleyguide.ads.DetailDwellTracker
import com.pickledgames.stardewvalleyguide.ads.DetailKind
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk
import com.pickledgames.stardewvalleyguide.ads.InterstitialAds
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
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
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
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
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.BundleScreenMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterListMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingDetailMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerDetailMetric
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagerRelationshipTags
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersGridMetric
import com.pickledgames.stardewvalleyguide.widgets.WidgetDeepLink
import java.time.Duration
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/**
 * The detail column (ASV-671): iOS `DetailColumnWiringTests.swift` and `DetailColumnHostTests.swift` at `034ccf35`, by
 * behaviour, over the real [StardewShell] in a tablet window.
 *
 * Not applicable on Android: the host tests' view-controller identity assertions (a column's controller and its saved
 * state stand in for them), and `testTheCoopChromeIsInTheColumnToo` (every pushed page draws its own bar).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = WideWindows.TABLET)
class DetailColumnTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences: SharedPreferences =
        context.getSharedPreferences("detail-column-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var scenario: ActivityScenario<out ComponentActivity>? = null
    private lateinit var nav: NavHostController
    private lateinit var columns: DetailColumns
    private val restore = mutableListOf<() -> Unit>()

    /** Above 1 the shell reads its window as that much narrower, with no re-creation. */
    private var narrowing by mutableStateOf(1f)

    /** The dwell clock of the column trackers, and what they reported. */
    private var time = 0L
    private val reports = mutableListOf<Pair<DetailKind, Long>>()

    @After
    fun close() {
        scenario?.close()
        restore.forEach { it() }
    }

    // Hosting

    private fun farm(name: String = "Home"): Long {
        val id = room.db.getFarmDao().insertFarm(Farm(name, FarmType.Standard))
        if (!preferences.contains(FarmRepository.SELECTED_FARM_ID)) {
            preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
        }
        return id
    }

    private fun showShell(environment: ShellEnvironment = shellTestEnvironment(guideData, store)) {
        val launched = ActivityScenario.launch(ComponentActivity::class.java)
        scenario = launched
        val dwell: DetailDwellFactory = { controller, under ->
            DetailDwellTracker(controller, { time }, under) { kind, millis -> reports += kind to millis }
        }
        launched.onActivity { host ->
            host.setContent {
                nav = rememberNavController()
                columns = rememberDetailColumns(nav)
                val density = LocalDensity.current
                StardewTheme(darkTheme = false, language = L10n.language) {
                    CompositionLocalProvider(
                        LocalDensity provides Density(density.density * narrowing, density.fontScale),
                        LocalShellDwell provides dwell,
                        LocalProServices provides ProServices(FakeProPurchases(), MutableStateFlow(false)),
                    ) {
                        WithShellEnvironment(environment) {
                            StardewShell(farmName = null, navController = nav, detailColumns = columns)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** The real [ShellActivity], which re-creates itself from saved state on a window change. */
    private fun showActivity(): ActivityScenario<ShellActivity> {
        val saved = listOf(
            ShellActivity.farmStoreProvider, ShellActivity.guideDataProvider, ShellActivity.farmDayStart,
            ShellActivity.farmDayStopped, ShellActivity.spriteWarmUp, ShellActivity.backdropPrewarm,
        )
        @Suppress("UNCHECKED_CAST")
        restore += {
            ShellActivity.farmStoreProvider = saved[0] as (Context) -> FarmStore
            ShellActivity.guideDataProvider = saved[1] as (Context) -> com.pickledgames.stardewvalleyguide.guidedata.GuideData
            ShellActivity.farmDayStart = saved[2] as
                (kotlinx.coroutines.CoroutineScope, FarmStore, CoopPlayers, kotlinx.coroutines.flow.StateFlow<Boolean>, Context) -> Unit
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
        val launched = ActivityScenario.launch(ShellActivity::class.java)
        scenario = launched
        compose.waitForIdle()
        return launched
    }

    // What is shown

    private fun content(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun column(tab: ShellTab): String? = compose.runOnIdle { columns.currentRoute(tab) }

    private val inContent = hasAnyAncestor(hasTestTag(DetailColumnMetric.CONTENT_TAG))
    private val inColumn = hasAnyAncestor(hasTestTag(DetailColumnMetric.TAG))
    private val tiles = hasTestTag(VillagersGridMetric.TILE_TAG)

    private fun nodes(matcher: SemanticsMatcher, unmerged: Boolean = false): List<SemanticsNode> =
        compose.onAllNodes(matcher, unmerged).fetchSemanticsNodes()

    private fun exists(matcher: SemanticsMatcher) = nodes(matcher).isNotEmpty()

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) { exists(matcher) }

    private fun run(block: () -> Unit) {
        compose.runOnUiThread(block)
        compose.waitForIdle()
    }

    private fun push(route: String) = run { ShellNavigator(nav, columns).push(route) }

    private fun tapRow(tab: ShellTab) {
        compose.onNodeWithTag(StardewSidebarMetric.rowTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    private fun back() {
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** The column page's list, scrolled until [matcher] is in it. */
    private fun scrollColumnTo(matcher: SemanticsMatcher) {
        val list = hasScrollToNodeAction() and inColumn
        waitFor(list)
        compose.onNode(list).performScrollToNode(matcher)
        compose.waitForIdle()
    }

    private fun tapClose() {
        compose.onNodeWithTag(DetailColumnMetric.CLOSE_TAG).performClick()
        compose.waitForIdle()
    }

    private fun press(code: Int) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            scenario!!.onActivity {
                val window = WindowInspector.getGlobalWindowViews().last()
                val event = KeyEvent(0L, 0L, action, code, 0, KeyEvent.META_CTRL_ON)
                ReflectionHelpers.callInstanceMethod<Unit>(
                    window.parent, "dispatchInputEvent", ClassParameter.from(InputEvent::class.java, event),
                )
            }
            compose.waitForIdle()
        }
    }

    private val villagerList = ShellTab.Villagers.rootRoute
    private val villagers = ShellTab.Villagers

    private fun villager(name: String) = ShellRoutes.villager(villagers, name)

    /** The Villagers grid, pushed from the hub. */
    private fun openGrid() {
        tapRow(villagers)
        push(ShellRoutes.villagerList(villagers))
        waitFor(tiles)
    }

    private fun tileNames() = nodes(tiles).map { it.config[SemanticsProperties.ContentDescription].first() }

    private fun tapTile(name: String) {
        compose.onNode(tiles and hasContentDescription(name)).performClick()
        compose.waitForIdle()
    }

    /** The grid with the first tile's villager beside it, returning that villager's column route. */
    private fun openFirstBesideGrid(): String {
        openGrid()
        tapTile(tileNames().first())
        return checkNotNull(column(villagers)) { "nothing beside the list" }
    }

    // What opens beside the list

    @Test
    fun aVillagerTileOpensBesideTheList() {
        showShell()
        openGrid()
        val grid = content()
        val name = tileNames().first()
        tapTile(name)
        assertEquals("the list stays", grid, content())
        assertTrue(column(villagers)!!.startsWith("tab/Villagers/villager/"))
        assertTrue("both are on screen", exists(tiles and inContent))
        val list = compose.onNodeWithTag(DetailColumnMetric.CONTENT_TAG).getBoundsInRoot()
        val detail = compose.onNodeWithTag(DetailColumnMetric.TAG).getBoundsInRoot()
        assertEquals("side by side", list.right.value, detail.left.value, 0.5f)
        assertEquals(1194f, detail.right.value, 0.5f)
        assertEquals(360f, detail.right.value - detail.left.value, 0.5f)
        assertTrue("Close leads the column", exists(hasText("Close") and inColumn))
    }

    @Test
    fun anItemAndABundleOpenBesideTheList() {
        farm()
        showShell()
        tapRow(ShellTab.Checklists)
        push(CommunityCenterRoutes.hub)
        val row = hasTestTag(CommunityCenterListMetric.ROW_TAG)
        waitFor(row)
        val list = content()
        compose.onAllNodes(row).onFirst().performClick()
        compose.waitForIdle()
        assertEquals(list, content())
        assertTrue(column(ShellTab.Checklists)!!.startsWith("tab/Checklists/bundle/"))
        run { ShellNavigator(nav, columns).openItem(ShellTab.Checklists, "(O)24") }
        assertEquals(list, content())
        assertEquals("tab/Checklists/item/(O)24", column(ShellTab.Checklists))
        // Every other screen still opens in the content column, and the detail stays.
        push(ShellRoutes.comingSoon(ShellTab.Checklists, "Locked"))
        assertEquals("tab/Checklists/soon/named/Locked", content())
        assertEquals("tab/Checklists/item/(O)24", column(ShellTab.Checklists))
    }

    /** iOS `testASearchResultOpensBesideTheList`; Back order: the column, then the search. */
    @Test
    fun searchResultsOpenBeside_andBackClosesTheColumnBeforeTheSearch() {
        showShell()
        val entities = runBlocking { SearchProviders.all(guideData).flatMap { it.searchEntities() } }
        val villagerResult = entities.first { it.kind == SearchKind.VILLAGER }
        tapRow(villagers)
        press(KeyEvent.KEYCODE_F)
        compose.onNode(hasSetTextAction()).performTextInput(villagerResult.title)
        compose.waitForIdle()
        run { SearchRouting.open(villagerResult, villagers, ShellNavigator(nav, columns)) }
        assertEquals(villagerList, content())
        assertTrue(column(villagers)!!.startsWith("tab/Villagers/villager/"))
        back()
        assertNull("the column closed first", column(villagers))
        assertTrue("the search is still up", exists(hasText(ShellStrings.CANCEL_SEARCH)))
        back()
        assertFalse(exists(hasText(ShellStrings.CANCEL_SEARCH)))

        val bundle = entities.first { it.kind == SearchKind.BUNDLE }
        tapRow(ShellTab.Checklists)
        run { SearchRouting.open(bundle, ShellTab.Checklists, ShellNavigator(nav, columns)) }
        assertEquals(ShellTab.Checklists.rootRoute, content())
        assertTrue(column(ShellTab.Checklists)!!.startsWith("tab/Checklists/bundle-record/"))
    }

    @Test
    fun aDetailFromTheColumnPushesThere_andASecondFromTheListReplacesIt() {
        showShell()
        val first = openFirstBesideGrid()
        val grid = content()
        val schedule = hasContentDescription("Schedule") and hasClickAction() and inColumn
        scrollColumnTo(hasContentDescription("Schedule"))
        compose.onNode(schedule).performClick()
        compose.waitForIdle()
        assertEquals("$first/schedule", column(villagers))
        assertEquals(grid, content())
        assertFalse("no Close over a pushed page", exists(hasTestTag(DetailColumnMetric.CLOSE_TAG)))
        back()
        assertEquals(first, column(villagers))

        // The page under it loads again off the main thread.
        waitFor(schedule)
        compose.onNode(schedule).performClick()
        compose.waitForIdle()
        tapTile(tileNames()[1])
        val second = column(villagers)
        assertNotEquals(first, second)
        back()
        assertNull("the second replaced everything under it", column(villagers))
        assertEquals(grid, content())
    }

    /** The column first, then the content; Close empties the column and leaves the content alone. */
    @Test
    fun backPopsTheColumnThenTheContent_andCloseEmptiesIt() {
        showShell()
        openFirstBesideGrid()
        val grid = content()
        tapClose()
        assertNull(column(villagers))
        assertEquals(grid, content())
        assertFalse(exists(hasTestTag(DetailColumnMetric.CLOSE_TAG)))
        assertEquals(1194f, compose.onNodeWithTag(DetailColumnMetric.CONTENT_TAG).getBoundsInRoot().right.value, 0.5f)

        tapTile(tileNames().first())
        back()
        assertNull(column(villagers))
        assertEquals(grid, content())
        back()
        assertEquals(villagerList, content())
    }

    /** iOS `testGoingBackPastItsOpenerClosesTheDetail`, by a content page's own "go back" (cooking's toggle). */
    @Test
    fun aContentPagesOwnBackLeavesItsStack_andTakesTheDetailItOpened() {
        farm()
        showShell()
        tapRow(ShellTab.Checklists)
        push(CookingRoutes.hub)
        val dish = runBlocking { CookingModel.dishRows(guideData).first() }
        push(CookingRoutes.dish(ShellTab.Checklists, dish.id))
        waitFor(hasTestTag(CookingDetailMetric.LIST_TAG))
        compose.onNodeWithTag(CookingDetailMetric.LIST_TAG)
            .performScrollToNode(hasTestTag(CookingDetailMetric.TOGGLE_TAG))
        run { ShellNavigator(nav, columns).openItem(ShellTab.Checklists, "(O)24") }
        assertEquals("tab/Checklists/item/(O)24", column(ShellTab.Checklists))
        compose.onNode(hasTestTag(CookingDetailMetric.TOGGLE_TAG) and inContent).performClick()
        compose.waitUntil(TIMEOUT) { content() == CookingRoutes.hub }
        compose.waitForIdle()
        assertNull("its opener left", column(ShellTab.Checklists))
    }

    @Test
    fun eachSectionKeepsItsOwnDetail_andAReTapClosesIt() {
        showShell()
        val abigail = openFirstBesideGrid()
        tapRow(ShellTab.Farm)
        assertNull(column(ShellTab.Farm))
        push(ShellRoutes.comingSoon(ShellTab.Farm, "Locked"))
        run { ShellNavigator(nav, columns).openItem(ShellTab.Farm, "(O)24") }
        tapRow(villagers)
        assertEquals(abigail, column(villagers))
        assertEquals("tab/Farm/item/(O)24", column(ShellTab.Farm))
        tapRow(villagers)
        assertEquals(villagerList, content())
        assertNull(column(villagers))
        assertEquals("the other section's is kept", "tab/Farm/item/(O)24", column(ShellTab.Farm))

        // Opened from the hub itself, no screen leaves with the re-tap: the tap closes it.
        run { ShellNavigator(nav, columns).openVillager(villagers, "Abigail") }
        assertTrue(column(villagers) != null)
        tapRow(villagers)
        assertNull("opened on the hub", column(villagers))
    }

    /** ASV-670's keys, with a detail open: the number only selects; Ctrl+F pops to the hub. */
    @Test
    fun theKeysStillBehaveWithADetailOpen() {
        showShell()
        val abigail = openFirstBesideGrid()
        val grid = content()
        press(KeyEvent.KEYCODE_2)
        assertEquals(grid, content())
        assertEquals(abigail, column(villagers))
        press(KeyEvent.KEYCODE_1)
        press(KeyEvent.KEYCODE_2)
        assertEquals(grid, content())
        assertEquals(abigail, column(villagers))
        press(KeyEvent.KEYCODE_F)
        assertEquals(villagerList, content())
        assertNull("its list left", column(villagers))
        compose.onNode(hasSetTextAction()).assertExists()
    }

    /** The content column is read and reached before the detail column. */
    @Test
    fun theListComesBeforeTheDetail() {
        showShell()
        openFirstBesideGrid()
        val list = compose.onNodeWithTag(DetailColumnMetric.CONTENT_TAG).fetchSemanticsNode()
        val detail = compose.onNodeWithTag(DetailColumnMetric.TAG).fetchSemanticsNode()
        assertTrue(list.config.getOrNull(SemanticsProperties.IsTraversalGroup) == true)
        assertTrue(detail.config.getOrNull(SemanticsProperties.IsTraversalGroup) == true)
        val siblings = list.parent!!.children.map { it.id }
        assertTrue(siblings.indexOf(list.id) < siblings.indexOf(detail.id))
    }

    /** A predictive back: cancelled it moves nothing; finished it pops the column first. */
    @Test
    fun predictiveBackActsOnTheColumnFirst() {
        showShell()
        val abigail = openFirstBesideGrid()
        val grid = content()
        fun gesture(finish: Boolean) {
            scenario!!.onActivity {
                val dispatcher = it.onBackPressedDispatcher
                dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
                dispatcher.dispatchOnBackProgressed(BackEventCompat(100f, 0f, 0.5f, BackEventCompat.EDGE_LEFT))
                if (finish) dispatcher.onBackPressed() else dispatcher.dispatchOnBackCancelled()
            }
            compose.waitForIdle()
        }
        gesture(finish = false)
        assertEquals(abigail, column(villagers))
        assertEquals(grid, content())
        gesture(finish = true)
        assertNull(column(villagers))
        assertEquals(grid, content())
        gesture(finish = true)
        assertEquals(villagerList, content())
    }

    /** Folded, the column covers the content: a link, the Pro page and Ctrl+F close it, so what they show is seen. */
    @Test
    fun whatMustBeSeenClosesACoveringDetail() {
        showShell()
        fun openAndFold(tab: ShellTab) {
            run { narrowing = 1f }
            tapRow(tab)
            run { ShellNavigator(nav, columns).openItem(tab, "(O)24") }
            assertEquals("tab/${tab.key}/item/(O)24", column(tab))
            // 1194 dp of pixels read as 796 dp: still split, with no room for the column.
            run { narrowing = 1.5f }
            assertEquals("kept, over the content", "tab/${tab.key}/item/(O)24", column(tab))
        }

        openAndFold(villagers)
        press(KeyEvent.KEYCODE_F)
        assertNull("Ctrl+F", column(villagers))
        compose.onNode(hasSetTextAction()).assertExists()

        openAndFold(ShellTab.Explore)
        run { ShellNavigator(nav, columns).openPro() }
        assertEquals(ProRoutes.pro(ShellTab.Explore), content())
        assertNull("the Pro page", column(ShellTab.Explore))

        openAndFold(ShellTab.Checklists)
        run { nav.openDeepLink(WidgetDeepLink.Host.PERFECTION, columns) }
        assertNull("a link", column(ShellTab.Checklists))
    }

    // Ads, the review prompt and the banner, over the shell's own services

    /**
     * iOS `testTheBannerSpansTheContentAndTheDetail` and `testAShownDetailLeavesThePaywallCheckAlone`, and the ad rules
     * over the column: page after page left in it shows one interstitial inside the gap. No real request leaves the test.
     */
    @Test
    fun theServicesBeside_oneAdInTheGap_theBannerAcross_thePaywallCheckAlone() {
        val sdk = FakeAdSdk().apply { fillsInterstitials = true }
        var now = 0L
        val rolls = object : Random() {
            private var calls = 0
            override fun nextBits(bitCount: Int) = 0

            // Alternately the placement roll (0: show) and the upsell roll (1: the ad, not the Pro page).
            override fun nextInt(until: Int) = calls++ % 2
        }
        val interstitials = InterstitialAds(AdFrequencyPolicy { now }, rolls, debug = true)
        val suppression = ReviewSuppression { now }
        val prompter = ReviewPrompter(
            ReviewPromptPolicy(preferences, "1") { now },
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
        context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
            .edit().putInt(LaunchCounter.NUMBER_OF_LOGINS, 3).commit()
        val silent = object : CheckSounds {
            override fun play(sound: CheckSound) = Unit
            override fun release() = Unit
        }
        val pro = MutableStateFlow(false)
        val launched = ActivityScenario.launch(ComponentActivity::class.java)
        scenario = launched
        launched.onActivity { host ->
            val ads = AdHost(host, sdk, FakeProPurchases(), pro, AdStartup(scope), debug = true)
            val services = ShellServices(
                host, store, CheckSoundPlayer(flowOf(false), { false }, silent), LaunchCounter(), ads, interstitials,
                prompter, purchasing = null,
            )
            host.setContent {
                nav = rememberNavController()
                columns = rememberDetailColumns(nav)
                StardewTheme(darkTheme = false, language = L10n.language) {
                    CompositionLocalProvider(LocalProServices provides ProServices(FakeProPurchases(), pro)) {
                        WithShellEnvironment(shellTestEnvironment(guideData, store)) {
                            services.Provide(nav, columns) {
                                StardewShell(farmName = null, navController = nav, detailColumns = columns)
                            }
                        }
                    }
                }
            }
        }
        compose.waitUntil(TIMEOUT) {
            shadowOf(Looper.getMainLooper()).idle()
            sdk.banners.isNotEmpty() && sdk.interstitials.isNotEmpty()
        }
        run { sdk.banners.single().arrive() }

        openFirstBesideGrid()
        val banner = compose.onNodeWithTag(AdHost.BANNER_TAG).getBoundsInRoot()
        assertEquals(320f, banner.left.value, 0.5f)
        assertEquals(1194f, banner.right.value, 0.5f)
        assertEquals(banner.top.value, compose.onNodeWithTag(DetailColumnMetric.CONTENT_TAG).getBoundsInRoot().bottom.value, 0.5f)
        assertEquals(banner.top.value, compose.onNodeWithTag(DetailColumnMetric.TAG).getBoundsInRoot().bottom.value, 0.5f)

        fun shows() = sdk.interstitials.count { it.shows > 0 }
        val names = tileNames()
        fun leaveAfter(seconds: Long, next: String) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))
            now += seconds * 1_000
            tapTile(next)
        }
        leaveAfter(8, names[1])
        assertEquals("the page left in the column shows an ad", 1, shows())
        run {
            val ad = sdk.interstitials.first { it.shows > 0 }
            ad.appear()
            ad.close()
        }
        repeat(6) { leaveAfter(8, names[it % 2]) }
        assertEquals("no other inside 180 s", 1, shows())
        assertFalse("a detail is not the paywall", suppression.isSuppressed)
        run { ShellNavigator(nav, columns).openPro() }
        assertTrue("the Pro page holds the prompt with a detail beside it", column(villagers) != null)
        assertTrue(suppression.isSuppressed)
    }

    // Switches

    @Test
    fun aFarmSwitchClosesEverySectionsDetail_andReportsNothing() {
        val home = farm()
        val beach = farm("Beach")
        showShell(liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope()))
        openFirstBesideGrid()
        tapRow(ShellTab.Farm)
        run { ShellNavigator(nav, columns).openItem(ShellTab.Farm, "(O)24") }
        tapRow(villagers)
        assertTrue(column(villagers) != null && column(ShellTab.Farm) != null && home != beach)
        time = 10_000
        runBlocking { store.selectFarm(beach) }
        compose.waitUntil(TIMEOUT) { column(villagers) == null }
        compose.waitForIdle()
        assertNull(column(ShellTab.Farm))
        assertEquals(emptyList<Any>(), reports)
    }

    @Test
    fun aPlayerSwitchClosesTheDetail_andReportsNothing() {
        val farm = farm()
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam: PlayerRecord = runBlocking { withTimeout(TIMEOUT) { coop.addPlayer(farm, "Sam") } }
        showShell(liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope(), coop))
        openFirstBesideGrid()
        time = 10_000
        runBlocking { coop.setViewedPlayer(farm, PlayerRecord.progressPlayerId(sam.id, farm)) }
        compose.waitUntil(TIMEOUT) { column(villagers) == null }
        assertEquals(emptyList<Any>(), reports)
    }

    // Links, the Pro page

    @Test
    fun aDeepLinkReplacesItsSectionsDetail_andReportsNothing() {
        showShell()
        tapRow(ShellTab.Checklists)
        run { ShellNavigator(nav, columns).openItem(ShellTab.Checklists, "(O)24") }
        openFirstBesideGrid()
        val abigail = column(villagers)
        time = 10_000
        run { nav.openDeepLink(WidgetDeepLink.Host.PERFECTION, columns) }
        assertNull(column(ShellTab.Checklists))
        assertEquals("another section's stays", abigail, column(villagers))
        assertEquals(emptyList<Any>(), reports)
    }

    @Test
    fun theProPageCountsAsShownWithADetailOpen() {
        showShell()
        tapRow(ShellTab.Explore)
        run { ShellNavigator(nav, columns).openItem(ShellTab.Explore, "(O)24") }
        assertTrue(column(ShellTab.Explore) != null)
        run { ShellNavigator(nav, columns).openPro() }
        assertEquals("the content column's top", ProRoutes.pro(ShellTab.Explore), content())
        assertEquals("kept beside it, as iOS", "tab/Explore/item/(O)24", column(ShellTab.Explore))
    }

    // Narrow windows

    @Test
    @Config(qualifiers = WideWindows.FOLDABLE)
    fun aWindowWithoutRoomPushesEveryKind() = everyKindPushes { tapRow(villagers) }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xhdpi")
    fun theTabBarPushesEveryKind() = everyKindPushes {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(villagers.key)).performClick()
        compose.waitForIdle()
    }

    private fun everyKindPushes(select: () -> Unit) {
        showShell()
        // The column is a section's: its routes have to be opened from it.
        select()
        for (route in listOf(
            villager("Abigail"),
            ShellRoutes.item(villagers, "(O)24"),
            CommunityCenterRoutes.bundle(villagers, "Spring Crops Bundle"),
        )) {
            push(route)
            assertNull(route, column(villagers))
            assertNotEquals(villagerList, content())
            run { nav.popBackStack() }
        }
    }

    // Folding and rotation

    /** The page's one scrolling list in [where], and the named things inside it: the scroll position as it is seen. */
    private fun seen(where: SemanticsMatcher): List<String> = nodes(
        SemanticsMatcher("named") { it.config.contains(SemanticsProperties.ContentDescription) } and
            hasAnyAncestor(hasScrollToNodeAction()) and where,
    ).map { it.config[SemanticsProperties.ContentDescription].first() }

    private fun activityColumn(launched: ActivityScenario<ShellActivity>, tab: ShellTab): String? {
        compose.waitForIdle()
        var route: String? = null
        launched.onActivity { route = it.detailColumns?.currentRoute(tab) }
        return route
    }

    private fun activityContent(launched: ActivityScenario<ShellActivity>): String? {
        compose.waitForIdle()
        var route: String? = null
        launched.onActivity { route = it.navigator?.currentRoute() }
        return route
    }

    /**
     * Ports `testGoingCompactFoldsTheDetailOntoItsSection` and `testARotationKeepsTheDetail`: tablet, phone, tablet,
     * each a re-creation, over a villager's page with its schedule pushed. Page, back stack and scroll on every step;
     * the list beside keeps its own scroll; a second section's column, never shown in between, is kept too.
     */
    @Test
    fun foldAndUnfoldKeepTheDetail() {
        val launched = showActivity()
        tapRow(ShellTab.Farm)
        launched.onActivity { it.navigator!!.openItem(ShellTab.Farm, "(O)24") }
        compose.waitForIdle()
        tapRow(villagers)
        launched.onActivity { it.navigator!!.push(ShellRoutes.villagerList(villagers)) }
        waitFor(tiles)
        compose.onNode(hasScrollToNodeAction() and inContent).performScrollToIndex(3)
        compose.waitForIdle()
        val list = activityContent(launched)
        tapTile(tileNames()[1])
        // Beside the column, as it is compared with after each unfold.
        val grid = seen(inContent)
        val page = activityColumn(launched, villagers)!!
        val pageList = hasScrollToNodeAction() and inColumn
        waitFor(pageList)
        // Index 1: further down, this page lands elsewhere when its width changes, in the content column too.
        compose.onNode(pageList).performScrollToIndex(1)
        compose.waitForIdle()
        val scrolled = seen(inColumn)

        fun awaitSeen(step: String) {
            val where = scrolled.take(3)
            runCatching { compose.waitUntil(TIMEOUT) { seen(inColumn).take(3) == where } }
            assertEquals("$step: the page's scroll", where, seen(inColumn).take(3))
        }

        for (round in 1..2) {
            launched.resizeWindow(WideWindows.PHONE_LANDSCAPE)
            compose.waitForIdle()
            assertTrue(exists(hasTestTag("wood_tab_strip")))
            assertEquals("round $round folded", page, activityColumn(launched, villagers))
            assertEquals(list, activityContent(launched))
            val detail = compose.onNodeWithTag(DetailColumnMetric.TAG).getBoundsInRoot()
            assertEquals("over the content, full width", 915f, detail.right.value - detail.left.value, 0.5f)
            assertFalse("the list under it is not read", exists(tiles))
            assertTrue("Close stays", exists(hasTestTag(DetailColumnMetric.CLOSE_TAG)))
            awaitSeen("round $round folded")

            launched.resizeWindow(WideWindows.TABLET)
            compose.waitForIdle()
            assertEquals("round $round unfolded", page, activityColumn(launched, villagers))
            assertEquals(list, activityContent(launched))
            assertEquals(360f, compose.onNodeWithTag(DetailColumnMetric.TAG).getBoundsInRoot().let { (it.right - it.left).value }, 0.5f)
            awaitSeen("round $round unfolded")
            runCatching { compose.waitUntil(TIMEOUT) { seen(inContent) == grid } }
            assertEquals("round $round: the list's scroll", grid, seen(inContent))
        }
        assertEquals("tab/Farm/item/(O)24", activityColumn(launched, ShellTab.Farm))

        // A schedule pushed in the column, folded: Back pops it, then closes the column, then pops the content.
        val schedule = hasContentDescription("Schedule") and hasClickAction() and inColumn
        scrollColumnTo(hasContentDescription("Schedule"))
        compose.onNode(schedule).performClick()
        compose.waitForIdle()
        launched.resizeWindow(WideWindows.PHONE_LANDSCAPE)
        compose.waitForIdle()
        assertEquals("$page/schedule", activityColumn(launched, villagers))
        back()
        assertEquals(page, activityColumn(launched, villagers))
        assertEquals(list, activityContent(launched))
        back()
        assertNull(activityColumn(launched, villagers))
        assertEquals(list, activityContent(launched))
        waitFor(tiles)
        back()
        assertEquals(villagerList, activityContent(launched))
    }

    /** A detail pushed on a narrow window stays on the content stack when it widens. */
    @Test
    @Config(qualifiers = WideWindows.PHONE_LANDSCAPE)
    fun aPagePushedOnThePhoneStaysInTheContentWhenUnfolded() {
        val launched = showActivity()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(villagers.key)).performClick()
        launched.onActivity { it.navigator!!.openVillager(villagers, "Abigail") }
        compose.waitForIdle()
        launched.resizeWindow(WideWindows.TABLET)
        compose.waitForIdle()
        assertEquals(villager("Abigail"), activityContent(launched))
        assertNull(activityColumn(launched, villagers))
    }

    /** Covering the content, the column takes the touches that miss its page's controls. */
    @Test
    fun aTapOnACoveringDetailDoesNotReachTheListUnderIt() {
        showShell()
        openGrid()
        val grid = content()
        run { ShellNavigator(nav, columns).openItem(villagers, "(O)24") }
        // A page with blank space where the tiles are under it.
        run { ShellNavigator(columns.controller(villagers), columns, villagers).openComingSoon(villagers, "Locked") }
        run { narrowing = 1.5f }
        val page = column(villagers)
        compose.onNodeWithTag(DetailColumnMetric.TAG).performTouchInput {
            for (x in 1..9) for (y in 2..8) click(Offset(width * x / 10f, height * y / 10f))
        }
        compose.waitForIdle()
        assertEquals(page, column(villagers))
        assertEquals(grid, content())
    }

    /** ASV-693's late-rows restore, in the column: a re-created page comes back to the same gifts. */
    @Test
    fun aReCreatedColumnPageKeepsADeepScroll() {
        val launched = showActivity()
        tapRow(villagers)
        launched.onActivity { it.navigator!!.push(ShellRoutes.villagerList(villagers)) }
        waitFor(tiles)
        tapTile(tileNames()[1])
        val pageList = hasScrollToNodeAction() and inColumn
        // The late rows ("Show on map", the Friendship cards) are in before anything is measured.
        waitFor(hasTestTag(VillagerDetailMetric.SHOW_ON_MAP_TAG))
        waitFor(hasTestTag(VillagerRelationshipTags.HEARTS))
        compose.waitForIdle()
        compose.onNode(pageList).performScrollToIndex(8)
        compose.waitForIdle()
        val scrolled = seen(inColumn)
        launched.recreate()
        compose.waitForIdle()
        runCatching { compose.waitUntil(TIMEOUT) { seen(inColumn) == scrolled } }
        assertEquals(scrolled, seen(inColumn))
    }

    /** ASV-673: a gift opened from a scrolled villager page in the column, and Back to the same gift. */
    @Test
    fun backFromAGiftOpenedInTheColumnFindsTheSameGift() {
        val launched = showActivity()
        tapRow(villagers)
        launched.onActivity { it.navigator!!.push(ShellRoutes.villagerList(villagers)) }
        waitFor(tiles)
        tapTile(tileNames()[1])
        fun page() = activityColumn(launched, villagers)
        val villagerPage = page()
        // The late rows are in before anything is measured.
        waitFor(hasTestTag(VillagerDetailMetric.SHOW_ON_MAP_TAG))
        waitFor(hasTestTag(VillagerRelationshipTags.HEARTS))
        compose.waitForIdle()
        compose.onNode(hasScrollToIndexAction() and inColumn).performScrollToIndex(8)
        compose.waitForIdle()
        val gift = SemanticsMatcher("a gift tile") { node ->
            node.config.getOrElse(SemanticsActions.CustomActions) { emptyList() }
                .any { it.label == VillagerDetailStrings.GAVE_GIFT_TODAY } &&
                SemanticsActions.OnClick in node.config
        } and inColumn
        fun onScreen(node: SemanticsNode) = node.boundsInRoot.height > 0
        val name = nodes(gift).first(::onScreen).config[SemanticsProperties.ContentDescription].first()
        val same = gift and hasContentDescription(name)
        val before = nodes(same).first(::onScreen).boundsInRoot
        compose.onNode(same).performClick()
        compose.waitForIdle()
        assertTrue("the item's page: ${page()}", page()!!.startsWith("tab/Villagers/item/"))

        launched.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(villagerPage, page())
        runCatching { compose.waitUntil(TIMEOUT) { nodes(same).any { it.boundsInRoot == before } } }
        assertEquals(before, nodes(same).single().boundsInRoot)
    }

    // Two pages, one store

    @Test
    fun aCheckOffInTheColumnUpdatesTheList() {
        farm()
        showShell()
        tapRow(ShellTab.Checklists)
        push(CommunityCenterRoutes.hub)
        val listRow = hasTestTag(CommunityCenterListMetric.ROW_TAG) and inContent
        val pageRow = hasTestTag(BundleScreenMetric.ROW_TAG) and inColumn
        waitFor(listRow)
        compose.onAllNodes(listRow).onFirst().performClick()
        waitFor(pageRow)
        fun states(matcher: SemanticsMatcher) = nodes(matcher).map { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull() to
                (node.config.getOrNull(SemanticsProperties.StateDescription) to
                    node.config.getOrNull(SemanticsProperties.Selected))
        }
        val listBefore = states(listRow)
        // The first bundle's plank, which speaks its count.
        fun plank() = nodes(SemanticsMatcher("a plank") { SemanticsProperties.Heading in it.config } and inContent)
            .map { it.config.getOrNull(SemanticsProperties.ContentDescription) ?: it.config.getOrNull(SemanticsProperties.Text) }
        val countsBefore = plank()
        val pageBefore = states(pageRow)
        compose.onAllNodes(pageRow).onFirst().performClick()
        compose.waitUntil(TIMEOUT) { states(pageRow) != pageBefore }
        runCatching { compose.waitUntil(TIMEOUT) { states(listRow) != listBefore } }
        assertNotEquals("the list beside follows", listBefore, states(listRow))
        assertNotEquals("and its count", countsBefore, plank())

        // And the other way: the second item's box in the list, while its bundle stands beside.
        val pageAfter = states(pageRow)
        val toggle = nodes(listRow)[1].config[SemanticsActions.CustomActions].first()
        run { toggle.action() }
        runCatching { compose.waitUntil(TIMEOUT) { states(pageRow) != pageAfter } }
        assertNotEquals("the page beside follows", pageAfter, states(pageRow))
    }

    /** ASV-672: the list beside goes from two columns to one and back, with the row at its top still there. */
    @Test
    fun aDetailBesideATwoColumnListKeepsItsTopRow() {
        farm()
        showShell()
        tapRow(ShellTab.Checklists)
        push(CommunityCenterRoutes.hub)
        val row = hasTestTag(CommunityCenterListMetric.ROW_TAG) and inContent
        waitFor(row)
        val list = hasScrollToIndexAction() and inContent
        compose.onNode(list).performScrollToIndex(12)
        compose.waitForIdle()
        fun listTop() = compose.onNode(list).getBoundsInRoot().top.value
        fun name(node: SemanticsNode) = node.config[SemanticsProperties.ContentDescription].first()
        fun top(node: SemanticsNode) = node.positionInRoot.y
        fun shown() = nodes(row).filter { it.boundsInRoot.height > 0 }
        val density = context.resources.displayMetrics.density
        val first = shown().filter { top(it) >= listTop() * density }.minWith(compareBy({ top(it) }, { it.positionInRoot.x }))
        val name = name(first)
        val before = top(first)
        fun beside() = shown().count { kotlin.math.abs(top(it) - top(shown().first { n -> name(n) == name })) < 1f }
        assertEquals("two columns", 2, beside())
        fun assertStill(step: String) {
            compose.waitForIdle()
            val now = top(shown().first { name(it) == name })
            assertEquals("$step: $name stays at the top", before, now, 8 * density)
        }

        compose.onNode(row and hasContentDescription(name)).performClick()
        waitFor(hasTestTag(BundleScreenMetric.ROW_TAG) and inColumn)
        assertStill("opened")
        assertEquals("one column", 1, beside())
        tapClose()
        assertStill("closed")
        assertEquals("two columns again", 2, beside())
    }

    // Dwell

    @Test
    fun leavingTheColumnByReplaceCloseBackAndReTapReportsThePage() {
        showShell()
        openFirstBesideGrid()
        time = 8_000
        tapTile(tileNames()[1])
        assertEquals("replaced", listOf(DetailKind.VillagerPage to 8_000L), reports.toList())
        time = 17_000
        tapClose()
        assertEquals(DetailKind.VillagerPage to 9_000L, reports[1])
        tapTile(tileNames().first())
        time = 24_000
        back()
        assertEquals(DetailKind.VillagerPage to 7_000L, reports[2])
        tapTile(tileNames().first())
        time = 35_000
        tapRow(villagers)
        assertEquals(DetailKind.VillagerPage to 11_000L, reports[3])
        assertEquals("once each", 4, reports.size)
    }

    /** Off screen, a section's page is not timed: its clock starts again when the section is chosen. */
    @Test
    fun timeAwayFromTheSectionIsNotCounted() {
        showShell()
        openFirstBesideGrid()
        tapRow(ShellTab.Farm)
        time = 60_000
        tapRow(villagers)
        time = 61_000
        tapClose()
        assertEquals(listOf(DetailKind.VillagerPage to 1_000L), reports.toList())
    }

    /** iOS: nothing is shown onto Today's root, nor while the content column's top is the Pro page. */
    @Test
    fun noReportBesideTodayOrTheProPage() {
        showShell()
        run { ShellNavigator(nav, columns).openVillager(ShellTab.Today, "Abigail") }
        assertEquals(ShellTab.Today.rootRoute, content())
        time = 10_000
        run { ShellNavigator(nav, columns).openVillager(ShellTab.Today, "Sam") }
        tapClose()
        tapRow(ShellTab.Explore)
        run { ShellNavigator(nav, columns).openVillager(ShellTab.Explore, "Abigail") }
        run { ShellNavigator(nav, columns).openPro() }
        time = 30_000
        tapClose()
        assertEquals(emptyList<Any>(), reports)
    }

    @Test
    fun aPaywallTapUncoversTheProPage_byNavigatorAndByLink() {
        showShell()
        tapRow(ShellTab.Explore)
        run { ShellNavigator(nav, columns).openPro() }
        run { ShellNavigator(nav, columns).openItem(ShellTab.Explore, "(O)24") }
        assertTrue("beside Pro", column(ShellTab.Explore) != null)
        run { narrowing = 1.5f }
        assertTrue("now over it", column(ShellTab.Explore) != null)
        run { ShellNavigator(nav, columns).openPro() }
        assertNull(column(ShellTab.Explore))
        assertEquals(ProRoutes.pro(ShellTab.Explore), content())

        run { narrowing = 1f }
        run { ShellNavigator(nav, columns).openItem(ShellTab.Explore, "(O)24") }
        run { narrowing = 1.5f }
        assertTrue("over it again", column(ShellTab.Explore) != null)
        run { nav.openDeepLink(WidgetDeepLink.Host.PAYWALL, columns) }
        assertNull(column(ShellTab.Explore))
        assertEquals(ProRoutes.pro(ShellTab.Explore), content())
    }

    @Test
    fun theDetailColumnIsATitledPaneOnlyWhileItIsOpen() {
        showShell()
        openGrid()
        val pane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Details") and
            hasTestTag(DetailColumnMetric.TAG)
        assertFalse(exists(pane))
        openFirstBesideGrid()
        assertTrue(exists(pane))
        tapClose()
        assertFalse(exists(pane))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
