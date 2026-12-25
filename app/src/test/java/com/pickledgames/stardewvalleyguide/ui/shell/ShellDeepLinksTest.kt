package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import com.pickledgames.stardewvalleyguide.widgets.WidgetDeepLink
import java.util.Collections
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.content.ActivityNotFoundException
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.pickledgames.stardewvalleyguide.feedback.FeedbackKind
import com.pickledgames.stardewvalleyguide.ui.more.MoreRoutes
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.performScrollToNode
import com.pickledgames.stardewvalleyguide.testing.WideWindows
import com.pickledgames.stardewvalleyguide.ui.more.MoreScreenTest
import com.pickledgames.stardewvalleyguide.more.MoreTags
import com.pickledgames.stardewvalleyguide.more.MoreStrings
import com.pickledgames.stardewvalleyguide.ui.caveguide.CaveGuideRoutes
import com.pickledgames.stardewvalleyguide.ui.caveguide.PrepChecklistTags

/**
 * ASV-625 (iOS `WidgetSnapshotWiringTests` routing cases): where [openDeepLink] lands, what [deepLinkOf] accepts, and
 * that a link taken after a farm switch leaves no screen of the old farm behind.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1400dp")
class ShellDeepLinksTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("shell-deep-links-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private var noMailApp = false
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) {
                if (noMailApp) throw ActivityNotFoundException()
            }

            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(GuideDataTestFiles.guideData(), store, composer)
    private lateinit var nav: NavHostController
    private lateinit var columns: DetailColumns
    private val tester by lazy { StateRestorationTester(compose) }

    private val home = db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
    private val beach = db.getFarmDao().insertFarm(Farm("Beach", FarmType.Beach))
    private val keys: MutableList<ShellProgressKey> = Collections.synchronizedList(mutableListOf())

    @After
    fun clear() {
        ShellProgressKeys.onRead = null
        preferences.edit().clear().commit()
    }

    private fun showShell() {
        ShellProgressKeys.onRead = { keys += it }
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, home).commit()
        tester.setContent {
            nav = rememberNavController()
            columns = rememberDetailColumns(nav)
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(
                    LocalShellEnvironment provides environment,
                    LocalProServices provides ProServices(FakeProPurchases(), MutableStateFlow(false)),
                ) {
                    StardewShell(farmName = null, navController = nav, detailColumns = columns)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun select(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    private fun push(route: String) {
        compose.runOnUiThread { ShellNavigator(nav).push(route) }
        compose.waitForIdle()
    }

    private fun open(link: WidgetDeepLink.Host) {
        compose.runOnUiThread { nav.openDeepLink(link, columns, composer) }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun switchToBeach() {
        preferences.edit().putLong(FarmStore.SELECTED_FARM_ID, beach).commit()
        val end = System.currentTimeMillis() + TIMEOUT
        while (keys.lastOrNull()?.farmId != beach) {
            compose.waitForIdle()
            check(System.currentTimeMillis() < end) { "The switch was never read: ${keys.toList()}" }
            Thread.sleep(10)
        }
        compose.waitForIdle()
    }

    @Test
    fun todayAndPerfectionRoutesLandOnTheirScreens() {
        showShell()
        push(ShellRoutes.villager(ShellTab.Today, "Abigail"))

        open(WidgetDeepLink.Host.TODAY)
        assertEquals(ShellTab.Today.rootRoute, route())

        open(WidgetDeepLink.Host.PERFECTION)
        assertEquals(ChecklistsHubRoute.Perfection.route, route())
        back()
        assertEquals("over the Checklists hub", ShellTab.Checklists.rootRoute, route())
    }

    /** From a screen on the tab itself: popped to its root, not stacked on. */
    @Test
    fun aLinkOntoTheShownTab_dropsItsPushedScreens() {
        showShell()
        select(ShellTab.Checklists)
        push(ShellRoutes.comingSoon(ShellTab.Checklists, "Pushed"))

        open(WidgetDeepLink.Host.PERFECTION)
        back()
        assertEquals(ShellTab.Checklists.rootRoute, route())

        select(ShellTab.Today)
        push(ShellRoutes.villager(ShellTab.Today, "Abigail"))
        open(WidgetDeepLink.Host.TODAY)
        assertEquals(ShellTab.Today.rootRoute, route())
    }

    /**
     * ASV-687: a link that leaves the page closes its "Email Not Available" alert, so the saved alert never comes up on
     * another page.
     */
    @Test
    fun aLinkAwayFromAnOpenAlertClosesIt() {
        noMailApp = true
        showShell()
        push(MoreRoutes.more(ShellTab.Today))
        compose.runOnUiThread { composer.present(FeedbackKind.GENERAL) }
        compose.onNodeWithText(FeedbackComposer.EMAIL_NOT_AVAILABLE).assertIsDisplayed()

        open(WidgetDeepLink.Host.PERFECTION)

        assertEquals(ChecklistsHubRoute.Perfection.route, route())
        assertNull("the alert is still pending", composer.alertMessage)
    }

    /**
     * ASV-687: in a wide window the page stands in a detail column, which a link takes off while its back stack entry
     * is still resumed; the alert closes all the same.
     */
    @Test
    @Config(qualifiers = WideWindows.TABLET)
    fun aLinkClosesTheAlertOfAPageInTheDetailColumn() {
        noMailApp = true
        showShell()
        compose.runOnUiThread { ShellNavigator(nav, columns).openItem(ShellTab.Today, "(O)24") }
        compose.waitForIdle()
        assertEquals("the item stands in the column", ShellTab.Today.rootRoute, route())
        compose.runOnUiThread { composer.present(FeedbackKind.DATA_ISSUE, "Item: Parsnip") }
        waitForText(FeedbackComposer.EMAIL_NOT_AVAILABLE)

        open(WidgetDeepLink.Host.PERFECTION)

        assertNull("the alert is still pending", composer.alertMessage)
        push(MoreRoutes.more(ShellTab.Checklists))
        compose.onNodeWithText(FeedbackComposer.EMAIL_NOT_AVAILABLE).assertDoesNotExist()
    }

    /** ASV-687: the privacy alert is saved with its page, so it stays through a restore, and a link clears the save. */
    @Test
    @Config(application = MoreScreenTest.ConsentApp::class)
    fun aLinkAwayFromThePrivacyAlertClosesItForGood() {
        val sdk = ApplicationProvider.getApplicationContext<MoreScreenTest.ConsentApp>().sdk
        sdk.privacyOptionsRequired = true
        showShell()
        select(ShellTab.Explore)
        push(MoreRoutes.more(ShellTab.Explore))
        waitForTag(MoreTags.ROOT)
        compose.onNodeWithTag(MoreTags.ROOT).performScrollToNode(hasTestTag(MoreTags.PRIVACY_OPTIONS))
        compose.onNodeWithTag(MoreTags.PRIVACY_OPTIONS).performClick()
        compose.waitForIdle()
        compose.runOnUiThread { sdk.privacyForms.last()(IllegalStateException("UMP 1")) }
        waitForText(MoreStrings.PRIVACY_UNAVAILABLE_TITLE)
        tester.emulateSavedInstanceStateRestore()
        waitForText(MoreStrings.PRIVACY_UNAVAILABLE_TITLE)

        open(WidgetDeepLink.Host.TODAY)
        select(ShellTab.Explore)

        assertEquals("the tab keeps its page", MoreRoutes.more(ShellTab.Explore), route())
        waitForTag(MoreTags.ROOT)
        compose.onNodeWithText(MoreStrings.PRIVACY_UNAVAILABLE_TITLE).assertDoesNotExist()
    }

    /** ASV-687: a link closes any [com.pickledgames.stardewvalleyguide.ui.design.StardewAlert], as its Cancel would. */
    @Test
    fun aLinkAwayFromTheAddItemPromptClosesItForGood() {
        showShell()
        select(ShellTab.Explore)
        push(CaveGuideRoutes.prep(ShellTab.Explore))
        waitForTag(PrepChecklistTags.LIST)
        compose.waitUntil(TIMEOUT) {
            runCatching { compose.onNodeWithTag(PrepChecklistTags.LIST).performScrollToNode(hasTestTag(PrepChecklistTags.ADD)) }.isSuccess
        }
        compose.onNodeWithTag(PrepChecklistTags.ADD).performClick()
        waitForTag(PrepChecklistTags.PROMPT)

        open(WidgetDeepLink.Host.TODAY)
        select(ShellTab.Explore)

        assertEquals("the tab keeps its page", CaveGuideRoutes.prep(ShellTab.Explore), route())
        waitForTag(PrepChecklistTags.LIST)
        compose.onNodeWithTag(PrepChecklistTags.PROMPT).assertDoesNotExist()
    }

    private fun waitForTag(tag: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForText(text: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun aStardewguideLinkGoesToTheRouter() {
        showShell()
        open(deepLinkOf(view("stardewguide://paywall"))!!)
        assertEquals("tab/Explore/pro", route())
    }

    @Test
    fun aPerfectionLinkAfterAFarmSwitch_neverBringsTheOldFarmsScreenBack() {
        showShell()
        select(ShellTab.Checklists)
        push(ShellRoutes.comingSoon(ShellTab.Checklists, "Old farm's screen"))
        select(ShellTab.Farm)
        switchToBeach()

        open(WidgetDeepLink.Host.PERFECTION)
        assertEquals(ChecklistsHubRoute.Perfection.route, route())
        back()
        assertEquals(ShellTab.Checklists.rootRoute, route())
        select(ShellTab.Farm)
        select(ShellTab.Checklists)
        assertEquals(ShellTab.Checklists.rootRoute, route())
    }

    @Test
    fun aTodayLinkAfterAFarmSwitch_neverBringsTheOldFarmsScreenBack() {
        showShell()
        push(ShellRoutes.villager(ShellTab.Today, "Abigail"))
        select(ShellTab.Farm)
        switchToBeach()

        open(WidgetDeepLink.Host.TODAY)
        assertEquals(ShellTab.Today.rootRoute, route())
        push(ShellRoutes.villager(ShellTab.Today, "Leah"))
        select(ShellTab.Farm)
        select(ShellTab.Today)
        assertEquals("the new farm's page stays", "tab/Today/villager/Leah", route())
    }

    @Test
    fun onlyAStardewguideViewIntentIsALink() {
        assertEquals(WidgetDeepLink.Host.PERFECTION, deepLinkOf(view("stardewguide://perfection")))
        assertNull(deepLinkOf(null))
        assertNull(deepLinkOf(Intent(Intent.ACTION_VIEW)))
        assertNull(deepLinkOf(view("https://example.com/paywall")))
        assertNull(deepLinkOf(view("file:///sdcard/Farm_1")))
        assertNull(deepLinkOf(view("stardewguide://paywall").setAction(Intent.ACTION_MAIN)))
        assertNull(
            "from Recents",
            deepLinkOf(view("stardewguide://paywall").addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)),
        )
    }

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
