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
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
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
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(GuideDataTestFiles.guideData(), store, composer)
    private lateinit var nav: NavHostController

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
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, home).commit()
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(
                    LocalShellEnvironment provides environment,
                    LocalProServices provides ProServices(FakeProPurchases(), MutableStateFlow(false)),
                ) {
                    StardewShell(farmName = null, navController = nav)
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
        compose.runOnUiThread { nav.openDeepLink(link) }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun switchToBeach() {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, beach).commit()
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
