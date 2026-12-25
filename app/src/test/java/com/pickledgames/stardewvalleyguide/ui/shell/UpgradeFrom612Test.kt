package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.AdStartup
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk
import com.pickledgames.stardewvalleyguide.database.SeedDatabases
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.migration.TrackerKey
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import com.pickledgames.stardewvalleyguide.ui.design.StardewBackdropBlur
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * ASV-683: a version 6.1.2 install (database v3, as released, and v4; its preferences) updated and opened from the launcher. The real
 * application, database and migration; only the ads SDK and Play's review are fakes.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(application = UpgradeFrom612Test.UpgradedApp::class, sdk = [35])
class UpgradeFrom612Test(private val seed: SeedDatabases.Seed) {

    class UpgradedApp : StardewApp() {
        val ads = FakeAdSdk().apply { fillsInterstitials = true }

        override fun adSdk(): AdSdk = ads

        override fun initializeAds() = error("the old screens' ads start")

        override fun reviewRequester(): ReviewRequester = NoReviewRequester
    }

    private val app: UpgradedApp = ApplicationProvider.getApplicationContext()
    private val preferences = app.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private var controller: ActivityController<ShellActivity>? = null
    private val timeout = ShellActivity.firstFarmTimeoutMillis

    @Before
    fun install() {
        SeedDatabases.install(app, seed.resource, DATABASE)
        preferences.edit()
            .putLong(SELECTED_FARM_ID, 2)
            .putBoolean("is_pro", true)
            .putInt(LaunchCounter.NUMBER_OF_LOGINS, 7)
            .commit()
        AdStartup.forgetProcess()
        ShellActivity.spriteWarmUp = {}
        ShellActivity.backdropPrewarm = { _, _, _ -> }
        ShellActivity.firstFarmTimeoutMillis = TIMEOUT
        // The process's own counter may have counted in an earlier test.
        ShellActivity.shellServicesProvider = { activity, store -> ShellServices(activity, store, launches = LaunchCounter()) }
    }

    @After
    fun restore() {
        controller?.pause()?.stop()?.destroy()
        shadowOf(Looper.getMainLooper()).idle()
        ShellActivity.spriteWarmUp = SpriteResolver::warmUp
        ShellActivity.backdropPrewarm = { c, size, dark -> StardewBackdropBlur.prewarm(c, size, dark) }
        ShellActivity.firstFarmTimeoutMillis = timeout
        ShellActivity.shellServicesProvider = { activity, store -> ShellServices(activity, store) }
        AdStartup.forgetProcess()
    }

    /** What the home screen does: the launcher's intent, whose component is the alias of [ShellActivity]. */
    private fun launchFromTheLauncher(): ShellActivity {
        val intent = checkNotNull(app.packageManager.getLaunchIntentForPackage(app.packageName))
        val target = app.packageManager.getActivityInfo(checkNotNull(intent.component), 0).targetActivity
        assertEquals(ShellActivity::class.java.name, target)
        val started = Robolectric.buildActivity(ShellActivity::class.java, Intent(intent).setComponent(ComponentName(app, ShellActivity::class.java)))
        controller = started.setup()
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        return started.get()
    }

    @Test
    fun everyFarmAndTickIsKept_farmTwoIsCurrent_andAProOwnerIsAskedForNoAd() {
        val farmsBefore = farmRows()

        val activity = launchFromTheLauncher()

        val store = app.component.farmStore()
        val farms = runBlocking { store.farms().first() }
        assertEquals("no extra farm", 2, farms.size)
        assertEquals("names and types as 6.1.2 stored them", farmsBefore, farmRows())
        assertEquals(farmsBefore.map { it.first to it.second }, farms.map { it.id to it.name })
        assertEquals(farmsBefore.map { it.third }, farms.map { it.context.farmType.type })
        val map = V4IdMap.fromAssets(app)
        for ((id, ids) in listOf(1L to seed.farm1, 2L to seed.farm2)) {
            val ticked = ticks(id)
            val expected = SeedDatabases.keys(map, ids)
            assertTrue("the seed ticks something", expected.isNotEmpty())
            assertEquals("farm $id", expected, ticked)
        }

        assertEquals(2L, preferences.getLong(SELECTED_FARM_ID, -1))
        assertEquals(farms.single { it.id == 2L }.displayName, activity.shellFarmName?.value)
        assertTrue("Pro is kept", preferences.getBoolean("is_pro", false))
        assertEquals("one launch, counted once", 8, preferences.getInt(LaunchCounter.NUMBER_OF_LOGINS, 0))
        assertNull("the old screens are not started", shadowOf(app).nextStartedActivity)

        assertEquals("no consent, SDK start or banner", emptyList<String>(), app.ads.calls)
        assertTrue("no interstitial asked for", app.ads.interstitialLoads.isEmpty())
    }

    /** The control for the last two asserts above: the same launch by a free player reaches the fake SDK. */
    @Test
    fun theSameLaunchByAFreePlayer_asksForAds() {
        preferences.edit().putBoolean("is_pro", false).commit()

        launchFromTheLauncher()

        assertTrue("calls: ${app.ads.calls}", FakeAdSdk.UPDATE in app.ads.calls)
    }

    private fun <T> raw(block: (SQLiteDatabase) -> T): T =
        SQLiteDatabase.openDatabase(app.getDatabasePath(DATABASE).path, null, SQLiteDatabase.OPEN_READWRITE).use(block)

    private fun farmRows(): List<Triple<Long, String, String>> = raw { db ->
        db.rawQuery("SELECT id, name, farmType FROM Farm ORDER BY id", null).use { c ->
            buildList { while (c.moveToNext()) add(Triple(c.getLong(0), c.getString(1), c.getString(2))) }
        }
    }

    private fun ticks(farm: Long): Set<TrackerKey> = raw { db ->
        val query = "SELECT domain, entityId FROM tracker_progress WHERE farmId = ? AND completed = 1"
        db.rawQuery(query, arrayOf(farm.toString())).use { c ->
            buildSet { while (c.moveToNext()) add(TrackerKey(c.getString(0), c.getString(1))) }
        }
    }

    companion object {
        private const val DATABASE = "STARDEW"

        /** 6.1.2's key, spelled out: the update must read what that version wrote. */
        private const val SELECTED_FARM_ID = "FarmRepository_SELECTED_FARM_ID"
        private const val TIMEOUT = 30_000L

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun seeds(): List<SeedDatabases.Seed> = SeedDatabases.all
    }
}
