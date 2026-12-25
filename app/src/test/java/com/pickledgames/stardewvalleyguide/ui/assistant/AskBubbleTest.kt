package com.pickledgames.stardewvalleyguide.ui.assistant

import org.junit.Assert.assertFalse
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.key
import android.app.Application
import android.content.Context
import android.os.Looper
import android.view.View
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy
import com.pickledgames.stardewvalleyguide.ads.AdHost
import com.pickledgames.stardewvalleyguide.ads.AdStartup
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk
import com.pickledgames.stardewvalleyguide.ads.InterstitialAds
import com.pickledgames.stardewvalleyguide.assistant.AppDestination
import com.pickledgames.stardewvalleyguide.assistant.AssistantEngine
import com.pickledgames.stardewvalleyguide.assistant.AssistantLink
import com.pickledgames.stardewvalleyguide.assistant.AssistantReplyPayload
import com.pickledgames.stardewvalleyguide.checkoff.CheckSound
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.checkoff.CheckSounds
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
import com.pickledgames.stardewvalleyguide.review.FullScreenAds
import com.pickledgames.stardewvalleyguide.review.PerfectionMilestones
import com.pickledgames.stardewvalleyguide.review.ReviewPromptPolicy
import com.pickledgames.stardewvalleyguide.review.ReviewPrompter
import com.pickledgames.stardewvalleyguide.review.ReviewSuppression
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarDaySheetMetric
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import com.pickledgames.stardewvalleyguide.ui.shell.DetailColumnMetric
import com.pickledgames.stardewvalleyguide.ui.shell.DetailColumns
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellBanner
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellServices
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.WithShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.openDeepLink
import androidx.lifecycle.Lifecycle
import com.pickledgames.stardewvalleyguide.assistant.KnowledgeBundle
import com.pickledgames.stardewvalleyguide.assistant.KnowledgeSource
import com.pickledgames.stardewvalleyguide.ui.shell.rememberDetailColumns
import com.pickledgames.stardewvalleyguide.ui.shell.shellTestEnvironment
import com.pickledgames.stardewvalleyguide.widgets.WidgetDeepLink
import java.time.Duration
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock

/**
 * The Ask bubble and the links of the chat over the real shell (ASV-682; iOS `AssistantBubblePlacementTests` and the
 * opened routes of `AssistantRouteTests`).
 *
 * Not applicable on Android: the large content viewer, an iOS accessibility control.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AskBubbleTest {
    @get:Rule(order = 0) val reset = L10nReset()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule(order = RoomTestDb.ORDER) val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("ask-bubble-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    }
    private val engine = FakeAssistantEngine()
    private lateinit var nav: NavHostController
    private lateinit var columns: DetailColumns
    private var banner by mutableStateOf(false)
    private val restoration by lazy { StateRestorationTester(compose) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sdk = FakeAdSdk().apply { fillsInterstitials = true }
    private val pro = MutableStateFlow(false)
    private var adClock = 0L

    /** The shell's own services over a fake ad SDK: every placement and upsell roll answers "show the ad". */
    private fun adServices(): ShellServices {
        val rolls = object : Random() {
            private var calls = 0
            override fun nextBits(bitCount: Int) = 0

            // Alternately the placement roll (0: show) and the upsell roll (1: the ad, not the Pro page).
            override fun nextInt(until: Int) = calls++ % 2
        }
        val interstitials = InterstitialAds(AdFrequencyPolicy { adClock }, rolls, debug = true)
        val prompter = ReviewPrompter(
            ReviewPromptPolicy(preferences, "1") { adClock },
            PerfectionMilestones(preferences),
            requester = { null },
            ads = object : FullScreenAds {
                override val isShowing = false
                override val lastActivityAt: Long? = null
                override fun suppress(millis: Long) = Unit
            },
            isFormShowing = { false },
            ReviewSuppression { adClock },
            scope,
        )
        context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
            .edit().putInt(LaunchCounter.NUMBER_OF_LOGINS, 3).commit()
        val silent = object : CheckSounds {
            override fun play(sound: CheckSound) = Unit
            override fun release() = Unit
        }
        val activity = compose.activity
        val ads = AdHost(activity, sdk, FakeProPurchases(), pro, AdStartup(scope), debug = true)
        return ShellServices(
            activity, store, CheckSoundPlayer(flowOf(false), { false }, silent), LaunchCounter(), ads, interstitials,
            prompter, purchasing = null,
        )
    }

    private fun shows() = sdk.interstitials.count { it.shows > 0 }

    /** The player stays on the page long enough for it to count, then leaves it by Back. */
    private fun readThenLeave(seconds: Long = 10) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))
        adClock += seconds * 1_000
        back()
    }

    private fun showShell(
        startTab: ShellTab = ShellTab.Today,
        fake: AssistantEngine? = engine,
        services: (() -> ShellServices)? = null,
    ) {
        val id = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, id).commit()
        val environment = shellTestEnvironment(GuideDataTestFiles.guideData(), store)
        val built = services?.let { compose.runOnUiThread(it) }
        restoration.setContent {
            nav = rememberNavController()
            columns = rememberDetailColumns(nav)
            val shell = @Composable {
                StardewShell(farmName = null, navController = nav, startTab = startTab, detailColumns = columns)
            }
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(
                    LocalProServices provides ProServices(FakeProPurchases(), pro),
                    LocalAssistantEngine provides fake,
                    LocalShellBanner provides {
                        if (banner) Box(Modifier.fillMaxWidth().height(50.dp).testTag(BANNER))
                    },
                ) {
                    WithShellEnvironment(environment) {
                        if (built != null) built.Provide(nav, columns, shell) else shell()
                    }
                }
            }
        }
        compose.waitForIdle()
        if (built != null) {
            compose.waitUntil(TIMEOUT) {
                shadowOf(Looper.getMainLooper()).idle()
                sdk.interstitials.isNotEmpty()
            }
        }
    }

    private fun handleTop(): Float =
        compose.onNodeWithTag(CalendarDaySheetMetric.HANDLE_TAG).fetchSemanticsNode().positionOnScreen.y

    /** The window the sheet is drawn in. */
    private fun sheetWindow(): View = compose.runOnUiThread { WindowInspector.getGlobalWindowViews().last() }

    private fun dispatchInsets(view: View, type: Int, top: Int = 0, right: Int = 0, bottom: Int = 0) {
        compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(
                view,
                WindowInsetsCompat.Builder().setInsets(type, Insets.of(0, top, right, bottom)).setVisible(type, true).build(),
            )
        }
        compose.waitForIdle()
    }

    private fun lowestRow(within: SemanticsMatcher = hasScrollToNodeAction()): Float = compose
        .onAllNodes(hasClickAction() and hasAnyAncestor(within))
        .fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }

    /** The list scrolled to its very end, once its rows are read: where its last row ends, in px. */
    private fun scrollToEnd(list: SemanticsMatcher = hasScrollToNodeAction()): Float {
        val scroller = compose.onAllNodes(list).onFirst()
        compose.waitUntil(TIMEOUT) {
            shadowOf(Looper.getMainLooper()).idle()
            scroller.performTouchInput { swipeUp(durationMillis = 100) }
            compose.waitForIdle()
            val range = scroller.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            range.value() > 0f && range.value() >= range.maxValue()
        }
        return lowestRow(list)
    }

    private fun bubble() = compose.onNodeWithTag(AskBubbleMetric.TAG)

    private fun bubbles() = compose.onAllNodesWithTag(AskBubbleMetric.TAG).fetchSemanticsNodes().size

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun push(route: String) {
        compose.runOnUiThread { ShellNavigator(nav, columns).push(route) }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun select(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    private fun sheets() = compose.onAllNodesWithTag(AssistantTags.ROOT).fetchSemanticsNodes().size

    private fun openChat() {
        bubble().performClick()
        compose.waitForIdle()
    }

    private fun ask(question: String) {
        compose.onNodeWithTag(AssistantTags.FIELD).performTextInput(question)
        compose.onNodeWithTag(AssistantTags.SEND).performClick()
        compose.waitForIdle()
    }

    /** A reply with one link; tapping it is the test's act. */
    private fun follow(label: String, destination: AppDestination) {
        engine.reply = { AssistantReplyPayload("here", links = listOf(AssistantLink(label, label, destination))) }
        openChat()
        ask("q")
        val before = route()
        compose.onNodeWithText(label).performClick()
        // The target is read from the guide tables off the main thread.
        compose.waitUntil(TIMEOUT) { route() != before }
        compose.waitForIdle()
    }

    // The button itself

    @Test
    fun aScreenReaderNamesIt_andItClicks() {
        var clicks = 0
        compose.setContent { StardewTheme(darkTheme = false, language = "en") { AskBubble({ clicks++ }) } }
        val node = bubble().fetchSemanticsNode()
        assertEquals(listOf("Open guide assistant"), node.config.getOrNull(SemanticsProperties.ContentDescription))
        assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        bubble().performClick()
        assertEquals(1, clicks)
    }

    @Test
    @Config(qualifiers = "de-w320dp-h640dp", fontScale = 2f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun atTheLargestTextSizes_itKeeps56dpOfHeight_andItsWordIsWhole() = everyLanguageShowsTheWholeWord()

    @Test
    @Config(qualifiers = "w320dp-h640dp", fontScale = 1f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun itsWordIsWholeInEveryLanguage() = everyLanguageShowsTheWholeWord()

    @Test
    @Config(qualifiers = "w320dp-h640dp", fontScale = 1.3f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun itsWordIsWholeInEveryLanguage_withLargeText() = everyLanguageShowsTheWholeWord()

    /** ASV-705: "Preguntar" and "Perguntar" were cut at iOS's 120 dp, a width iOS itself never imposes. */
    private fun everyLanguageShowsTheWholeWord() {
        var language by mutableStateOf("en")
        var layout: TextLayoutResult? = null
        compose.setContent {
            key(language) {
                StardewTheme(darkTheme = false, language = language) { AskBubble({}, onLabelLayout = { layout = it }) }
            }
        }
        for (next in listOf("en", "de", "es", "fr", "ja", "pt-BR", "zh-Hans")) {
            compose.runOnIdle {
                // English is what is drawn at the start.
                if (next != "en") {
                    L10nTestAssets.use(next)
                    layout = null
                    language = next
                }
            }
            compose.waitForIdle()
            val label = checkNotNull(layout) { next }
            assertFalse("$next: cut", label.isLineEllipsized(0) || label.hasVisualOverflow)
            val bounds = bubble().getBoundsInRoot()
            assertEquals(next, 56f, (bounds.bottom - bounds.top).value, 0.5f)
            assertTrue("$next: $bounds", bounds.right - bounds.left in 56.dp..300.dp)
        }
    }

    @Test
    fun itsWordsStopGrowingAtTheCap() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Column {
                    for (scale in listOf(1f, AskBubbleMetric.MAXIMUM_FONT_SCALE, 2f)) {
                        val density = LocalDensity.current.density
                        CompositionLocalProvider(LocalDensity provides Density(density, scale)) { AskBubble({}) }
                    }
                }
            }
        }
        val widths = compose.onAllNodesWithTag(AskBubbleMetric.TAG).fetchSemanticsNodes().map { it.size.width }
        assertTrue("it grows up to the cap: $widths", widths[1] > widths[0])
        assertEquals("and no further: $widths", widths[1], widths[2])
    }

    // Over the shell

    @Test
    fun itStandsOverTheStrip_andOverABanner() {
        showShell()
        val strip = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Today.key)).getBoundsInRoot()
        val width = compose.onRoot().getBoundsInRoot().right
        var bounds = bubble().getBoundsInRoot()
        assertEquals("trailing", 16f, (width - bounds.right).value, 0.5f)
        assertTrue("12 dp above the strip: $bounds over $strip", bounds.bottom <= strip.top - 12.dp)
        banner = true
        compose.waitForIdle()
        val top = compose.onNodeWithTag(BANNER).getBoundsInRoot().top
        bounds = bubble().getBoundsInRoot()
        assertEquals("above the banner", 12f, (top - bounds.bottom).value, 0.5f)
    }

    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun besideTheSidebar_itStaysAtTheTrailingBottom() {
        showShell()
        val root = compose.onRoot().getBoundsInRoot()
        val bounds = bubble().getBoundsInRoot()
        assertEquals(16f, (root.right - bounds.right).value, 0.5f)
        assertEquals(12f, (root.bottom - bounds.bottom).value, 0.5f)
    }

    @Test
    fun itIsGoneOnTheProPage_andBackWhenThePageIsLeft() {
        showShell()
        compose.runOnUiThread { ShellNavigator(nav, columns).openPro() }
        compose.waitForIdle()
        assertEquals(0, bubbles())
        back()
        assertEquals(1, bubbles())
        compose.runOnUiThread { ShellNavigator(nav, columns).openPro() }
        compose.waitForIdle()
        select(ShellTab.Farm)
        assertEquals("another tab", 1, bubbles())
    }

    @Test
    fun aListsLastRowScrollsClearOfIt() {
        showShell(ShellTab.Villagers)
        for (list in listOf(ShellRoutes.gifts(ShellTab.Villagers), ShellRoutes.friendshipList(ShellTab.Villagers))) {
            push(list)
            val scroller = compose.onAllNodes(hasScrollToNodeAction()).onFirst()
            // The rows come from the store off the main thread: scroll step by step until the list is at its end.
            compose.waitUntil(TIMEOUT) {
                shadowOf(Looper.getMainLooper()).idle()
                scroller.performTouchInput { swipeUp(durationMillis = 100) }
                compose.waitForIdle()
                val range = scroller.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
                range.value() > 0f && range.value() >= range.maxValue()
            }
            val top = bubble().getBoundsInRoot().top
            val lowest = compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasScrollToNodeAction()))
                .fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
            val density = compose.activity.resources.displayMetrics.density
            assertTrue("$list: a row ends at ${lowest / density} under the bubble at $top", lowest / density <= top.value)
            back()
        }
    }

    // The sheet

    @Test
    fun aTapOpensOneSheet_andCloseEndsTheConversation() {
        showShell()
        assertEquals(0, sheets())
        openChat()
        assertEquals(1, sheets())
        // At half height the composer is on screen, not below it.
        compose.onNodeWithTag(AssistantTags.SEND).assertIsDisplayed()
        ask("q")
        compose.onNodeWithText("Close").performClick()
        compose.waitForIdle()
        assertEquals(0, sheets())
        openChat()
        assertEquals("a fresh chat", 0, compose.onAllNodesWithText("ok").fetchSemanticsNodes().size)
    }

    @Test
    fun aRestoredShellKeepsTheChatItsConversationAndTheDraft() {
        showShell()
        openChat()
        ask("kept question")
        compose.onNodeWithTag(AssistantTags.FIELD).performTextInput("half typed")
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        assertEquals(1, sheets())
        compose.onNodeWithText("kept question").assertExists()
        compose.onNodeWithText("half typed").assertExists()
    }

    // Links

    @Test
    fun aFishLink_closesTheSheet_andLandsOnTheFishOverItsList() {
        showShell()
        follow("Catfish", AppDestination("checklist", 1, mapOf("Fish" to "Catfish")))
        assertEquals(0, sheets())
        val page = route()!!
        assertEquals(ShellRoutes.item(ShellTab.Checklists, "(O)143"), page)
        // The item page the fish's list row opens, with its way on to the fishing page.
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Fishing details").fetchSemanticsNodes().isNotEmpty() }
        back()
        assertEquals(FishingRoutes.hub, route())
        back()
        assertEquals(ShellTab.Checklists.rootRoute, route())
    }

    @Test
    fun aLinkReplacesTheTabsStack() {
        showShell(ShellTab.Villagers)
        push(ShellRoutes.villager(ShellTab.Villagers, "Leah"))
        follow("Abigail", AppDestination("villager", 0, mapOf("Villager" to "Abigail")))
        assertEquals("tab/Villagers/villager/Abigail", route())
        back()
        assertEquals(ShellRoutes.villagerList(ShellTab.Villagers), route())
        back()
        assertEquals("Leah's page is gone", ShellTab.Villagers.rootRoute, route())
    }

    @Test
    fun anUnknownItemOpensTheExploreHub_andAPurchaseLinkThePro() {
        showShell()
        follow("nothing", AppDestination("item", 0, mapOf("Item" to "(O)999999")))
        assertEquals(ShellTab.Explore.rootRoute, route())
        follow("buy", AppDestination("purchase", 0, emptyMap()))
        assertEquals(ProRoutes.pro(ShellTab.Explore), route())
        assertEquals(0, bubbles())
    }

    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun onAWideWindow_aVillagerLinkPutsTheListAndThePageSideBySide() {
        showShell()
        follow("Abigail", AppDestination("villager", 0, mapOf("Villager" to "Abigail")))
        assertEquals(ShellRoutes.villagerList(ShellTab.Villagers), route())
        compose.onNodeWithTag(DetailColumnMetric.CLOSE_TAG).assertExists()
        assertEquals("tab/Villagers/villager/Abigail", compose.runOnIdle { columns.currentRoute(ShellTab.Villagers) })
    }

    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun theProPageBesideAnOpenDetailHidesIt() {
        showShell()
        follow("Abigail", AppDestination("villager", 0, mapOf("Villager" to "Abigail")))
        assertEquals(1, bubbles())
        compose.runOnUiThread { ShellNavigator(nav, columns).openPro() }
        compose.waitForIdle()
        assertEquals(0, bubbles())
    }

    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun aFishLinkOnAWideWindow_opensItsPageBesideTheList() {
        showShell()
        follow("Catfish", AppDestination("checklist", 1, mapOf("Fish" to "Catfish")))
        assertEquals(FishingRoutes.hub, route())
        assertEquals(
            ShellRoutes.item(ShellTab.Checklists, "(O)143"),
            compose.runOnIdle { columns.currentRoute(ShellTab.Checklists) },
        )
    }

    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun aProPageInTheDetailColumnHidesIt() {
        showShell()
        follow("Abigail", AppDestination("villager", 0, mapOf("Villager" to "Abigail")))
        compose.runOnUiThread { columns.controller(ShellTab.Villagers).navigate(ProRoutes.pro(ShellTab.Villagers)) }
        compose.waitForIdle()
        assertEquals(0, bubbles())
    }

    @Test
    fun aDeepLinkClosesTheChat_andDropsItsConversation() {
        showShell(ShellTab.Farm)
        openChat()
        ask("q")
        compose.runOnUiThread { nav.openDeepLink(WidgetDeepLink.Host.PERFECTION, columns) }
        compose.waitForIdle()
        assertEquals(0, sheets())
        assertEquals(ChecklistsHubRoute.Perfection.route, route())
        openChat()
        assertEquals("a fresh chat", 0, compose.onAllNodesWithText("ok").fetchSemanticsNodes().size)
    }

    @Test
    fun besideACutoutOrASideBar_itKeepsItsGapFromTheSafeArea() {
        showShell()
        val width = compose.onRoot().getBoundsInRoot().right
        dispatchInsets(compose.activity.window.decorView, WindowInsetsCompat.Type.displayCutout(), right = 100)
        val density = compose.activity.resources.displayMetrics.density
        assertEquals(100 / density + 16f, (width - bubble().getBoundsInRoot().right).value, 0.5f)
    }

    @Test
    fun aListScrolledToItsEndDoesNotShiftUnderTheProPage() {
        showShell(ShellTab.Villagers)
        push(ShellRoutes.gifts(ShellTab.Villagers))
        val before = scrollToEnd()
        push(ProRoutes.pro(ShellTab.Villagers))
        assertEquals(0, bubbles())
        back()
        assertEquals(before, lowestRow(), 0.5f)
    }

    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun besideAnOpenDetail_onlyTheColumnUnderItLeavesRoom() {
        showShell(ShellTab.Villagers)
        push(ShellRoutes.gifts(ShellTab.Villagers))
        push(ShellRoutes.villager(ShellTab.Villagers, "Abigail"))
        compose.onNodeWithTag(DetailColumnMetric.CLOSE_TAG).assertExists()
        val density = compose.activity.resources.displayMetrics.density
        val bottom = compose.onRoot().getBoundsInRoot().bottom.value
        val list = hasScrollToNodeAction() and hasAnyAncestor(hasTestTag(DetailColumnMetric.CONTENT_TAG))
        val detail = hasScrollToNodeAction() and hasAnyAncestor(hasTestTag(DetailColumnMetric.TAG))
        val listEnd = scrollToEnd(list)
        assertTrue("the list keeps no room: $listEnd of $bottom", listEnd / density > bottom - 40f)
        val detailEnd = scrollToEnd(detail)
        val top = bubble().getBoundsInRoot().top.value
        assertTrue("the detail ends over the bubble: ${detailEnd / density} at $top", detailEnd / density <= top)
    }

    @Test
    fun theNewestReplyIsScrolledTo() {
        showShell()
        engine.reply = { AssistantReplyPayload("answer to $it\nline\nline\nline\nline\nline\nline") }
        openChat()
        repeat(4) { ask("question $it") }
        compose.onNodeWithText("answer to question 3", substring = true).assertIsDisplayed()
    }

    @Test
    fun theSheetGrowsForTheKeyboard() {
        showShell()
        openChat()
        val half = handleTop()
        val sheet = sheetWindow()
        dispatchInsets(sheet, WindowInsetsCompat.Type.ime(), bottom = 600)
        assertTrue("from $half to ${handleTop()}", handleTop() < half / 2)
    }

    @Test
    fun atFullHeightTheHandleIsBelowTheStatusBar() {
        showShell()
        openChat()
        dispatchInsets(sheetWindow(), WindowInsetsCompat.Type.statusBars(), top = 120)
        compose.onNodeWithTag(CalendarDaySheetMetric.HANDLE_TAG)
            .performSemanticsAction(SemanticsActions.Expand)
        compose.waitForIdle()
        assertTrue("the handle at ${handleTop()} px", handleTop() >= 120f)
        compose.onNodeWithTag(AssistantTags.SEND).assertIsDisplayed()
    }

    @Test
    fun theKeyboardTakesIt() {
        showShell()
        assertEquals(1, bubbles())
        compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(
                compose.activity.window.decorView,
                WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 900)).build(),
            )
        }
        compose.waitForIdle()
        assertEquals(0, bubbles())
    }

    /**
     * ASV-683: the chat asks the process's one bundle. A bundle put there holds one chunk no shipped guide has, so a chat
     * that built its own could not answer with it.
     */
    @Test
    fun withNoEngineHandedIn_theProcesssOneBundleAnswers() {
        val chunk = """{"schema_version":1,"chunks":[{"id":"1","corpus":"wiki","data_type":"page","title":"Qzxvbn",
            "heading_path":["Qzxvbn"],"body":"Qzxvbn grows only in this test.","source_path":"p","source_url":"u",
            "entity_slugs":[]}]}"""
        AssistantKnowledge.use(
            context,
            KnowledgeBundle(
                KnowledgeSource { name ->
                    val json = if (name == KnowledgeBundle.CHUNKS) chunk else """{"schema_version":1,"entities":[]}"""
                    json.byteInputStream()
                },
            ),
        )
        showShell(fake = null)
        openChat()
        ask("qzxvbn")
        compose.waitUntil(TIMEOUT) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.onAllNodesWithText("grows only in this test", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun withNoEngineHandedIn_theBundledGuidesAnswer() {
        showShell(fake = null)
        openChat()
        ask("What does Abigail love?")
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodesWithText("Abigail loves:", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    // Ads (BACKLOG 18.1.2)

    @Test
    fun backFromACropLink_showsNoAd_thoughBackFromTheCropPageDoes() {
        showShell(services = ::adServices)
        follow("Melon", AppDestination("farm", 0, mapOf("Crop" to "Melon")))
        assertEquals(ShellRoutes.item(ShellTab.Farm, "(O)254"), route())
        assertEquals("opening the chat and a link shows none", 0, shows())
        readThenLeave()
        assertEquals("an item page is not timed", 0, shows())
        // The control: the crop's own page is timed, as before.
        push(CropsRoutes.crop(ShellTab.Farm, "(O)254"))
        readThenLeave()
        assertEquals(1, shows())
    }

    @Test
    fun aProPlayerSeesNone() {
        showShell(services = ::adServices)
        compose.runOnUiThread { pro.value = true }
        compose.waitForIdle()
        follow("Melon", AppDestination("farm", 0, mapOf("Crop" to "Melon")))
        // Off the item page onto the list, so that the crop page is left for the list too.
        readThenLeave()
        push(CropsRoutes.crop(ShellTab.Farm, "(O)254"))
        readThenLeave()
        assertEquals(0, shows())
    }

    @Test
    fun aLinkThatTakesATimedPageOff_isNotThePlayerLeavingIt() {
        showShell(ShellTab.Explore, services = ::adServices)
        push(ShellRoutes.villager(ShellTab.Explore, "Leah"))
        ShadowSystemClock.advanceBy(Duration.ofSeconds(10))
        adClock += 10_000
        // To the tab's root: the one landing where the pop is the last move, so a timed page would be reported.
        follow("nothing", AppDestination("item", 0, mapOf("Item" to "(O)999999")))
        assertEquals(ShellTab.Explore.rootRoute, route())
        compose.waitForIdle()
        assertEquals(0, shows())
    }

    /**
     * ASV-683 (iOS `show(on:)`'s `dwell.forget`): a deep link takes a timed page off the stack, so it forgets the page.
     * The link is opened with the activity below STARTED: there the screen under the page gets no ON_STOP to drop the
     * pending report, so only the forgetting keeps Back from Perfection from reporting it.
     */
    @Test
    fun aDeepLinkThatTakesATimedPageOff_isNotThePlayerLeavingIt() {
        showShell(ShellTab.Checklists, services = ::adServices)
        push(ShellRoutes.villager(ShellTab.Checklists, "Leah"))
        ShadowSystemClock.advanceBy(Duration.ofSeconds(10))
        adClock += 10_000
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.runOnUiThread { nav.openDeepLink(WidgetDeepLink.Host.PERFECTION, columns) }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertEquals(ChecklistsHubRoute.Perfection.route, route())
        back()
        assertEquals(ShellTab.Checklists.rootRoute, route())
        assertEquals(0, shows())
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val BANNER = "banner_stand_in"
    }
}
