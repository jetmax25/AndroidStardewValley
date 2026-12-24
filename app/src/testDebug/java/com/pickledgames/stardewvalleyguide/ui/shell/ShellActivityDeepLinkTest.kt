package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.day.FarmDayFollow
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/** ASV-625: widget and notification taps reaching the debug shell. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class ShellActivityDeepLinkTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("shell-deep-link-test", Context.MODE_PRIVATE)
    private var controller: ActivityController<ShellActivity>? = null

    @Before
    fun seams() {
        preferences.edit().clear().commit()
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        ShellActivity.farmStoreProvider = { store }
        ShellActivity.guideDataProvider = { GuideDataTestFiles.guideData() }
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
        ShellActivity.farmDayStart = { _, _, _, _, _ -> }
        ShellActivity.farmDayStopped = {}
    }

    @After
    fun restore() {
        controller?.pause()?.stop()?.destroy()
        ShellActivity.farmStoreProvider = { (it.applicationContext as StardewApp).component.farmStore() }
        ShellActivity.guideDataProvider = { (it.applicationContext as StardewApp).component.guideData() }
        ShellActivity.spriteWarmUp = SpriteResolver::warmUp
        ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
        ShellActivity.farmDayStart = FarmDayFollow::start
        ShellActivity.farmDayStopped = FarmDayFollow::stopped
        preferences.edit().clear().commit()
    }

    private fun storeFarm() {
        val farm = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farm).commit()
    }

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .setClass(context, ShellActivity::class.java)

    private fun launch(url: String) {
        controller = Robolectric.buildActivity(ShellActivity::class.java, view(url)).setup()
        compose.waitForIdle()
    }

    private fun route(): String? = compose.runOnIdle { controller!!.get().navigator?.currentRoute() }

    private fun selectTab(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    @Test
    fun aColdStartWithAPerfectionLink_landsOnPerfection() {
        storeFarm()
        launch("stardewguide://perfection")
        assertEquals(ChecklistsHubRoute.Perfection.route, route())
    }

    @Test
    fun aColdStartWithNoFarmYet_stillOpensTheLink() {
        launch("stardewguide://perfection")
        assertEquals(ChecklistsHubRoute.Perfection.route, route())
    }

    @Test
    fun aNewTodayLink_returnsToToday() {
        storeFarm()
        launch("stardewguide://perfection")

        controller!!.newIntent(view("stardewguide://today"))
        compose.waitForIdle()
        assertEquals(ShellTab.Today.rootRoute, route())

        // The same link again, after the player moved on, opens again.
        selectTab(ShellTab.Farm)
        controller!!.newIntent(view("stardewguide://today"))
        compose.waitForIdle()
        assertEquals(ShellTab.Today.rootRoute, route())
    }

    @Test
    fun aRecreation_doesNotReplayTheLink() {
        storeFarm()
        launch("stardewguide://perfection")
        selectTab(ShellTab.Farm)

        controller!!.recreate()
        compose.waitForIdle()
        assertEquals(ShellTab.Farm.rootRoute, route())
    }

    @Test
    fun aStardewguideViewIntentForThePackage_resolvesToTheShell() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("stardewguide://today")).setPackage(context.packageName)
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        assertEquals(ShellActivity::class.java.name, resolved?.activityInfo?.name)
    }
}
