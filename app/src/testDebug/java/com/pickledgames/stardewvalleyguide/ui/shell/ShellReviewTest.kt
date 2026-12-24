package com.pickledgames.stardewvalleyguide.ui.shell

import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.ConsentForms
import com.pickledgames.stardewvalleyguide.ads.InterstitialAds
import com.pickledgames.stardewvalleyguide.ads.NoAdSdk
import com.pickledgames.stardewvalleyguide.checkoff.CheckSound
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.checkoff.CheckSounds
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
import com.pickledgames.stardewvalleyguide.review.FakeReviewRequester
import com.pickledgames.stardewvalleyguide.review.PerfectionMilestones
import com.pickledgames.stardewvalleyguide.review.ReviewPromptPolicy
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import com.pickledgames.stardewvalleyguide.ui.saveimport.SaveImportRoutes
import com.pickledgames.stardewvalleyguide.ui.saveimport.rememberSaveImportModel
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

/**
 * ASV-607: the review prompt as [ShellServices] wires it, over the process's real [ReviewPrompter], the app's
 * preferences and a fake Play.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = ShellReviewTest.ReviewApp::class, sdk = [35])
class ShellReviewTest {
    class ReviewApp : StardewApp() {
        val play = FakeReviewRequester()

        override fun initializeAds() = Unit

        override fun adSdk(): AdSdk = NoAdSdk

        override fun reviewRequester(): ReviewRequester = play
    }

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: ReviewApp = ApplicationProvider.getApplicationContext()
    private val preferences = app.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE)
    private val purchasing = MutableStateFlow(false)
    private lateinit var store: FarmStore
    private var farm = 0L
    private var writes = 0

    class HostActivity : ComponentActivity() {
        lateinit var services: ShellServices

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            services = build(this)
        }

        companion object {
            lateinit var build: (ComponentActivity) -> ShellServices
        }
    }

    @Before
    fun seed() {
        ConsentForms.forget()
        // The fifth launch.
        preferences.edit().clear().putInt(LaunchCounter.NUMBER_OF_LOGINS, 4).commit()
        store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        farm = room.db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        val launches = LaunchCounter()
        HostActivity.build = { activity ->
            ShellServices(activity, store, launches = launches, purchasing = purchasing)
        }
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun host() = Robolectric.buildActivity(HostActivity::class.java)

    /** A check-on that completed a bundle: a milestone. */
    private fun checkOn() {
        runBlocking { store.setCompleted(farm, "test.review", "row${writes++}", true, completedMilestone = true) }
        idle()
    }

    private fun counted(): Int = preferences.getInt(ReviewPromptPolicy.CHECKOFF_COUNT, 0)

    @Test
    fun aMilestoneLaunchesOverTheResumedActivity() {
        val controller = host().setup()

        checkOn()

        assertSame(controller.get(), app.play.launches.single())
        assertEquals("the launch number is the services'", "5", preferences.getString(ReviewPromptPolicy.CHECKOFF_SESSIONS, null))
        assertEquals(1, counted())
        controller.pause().stop().destroy()
    }

    @Test
    fun aStoppedActivityIsNotAskedButTheCheckOnCounts() {
        val controller = host().setup()
        controller.pause().stop()

        checkOn()

        assertEquals(1, counted())
        assertEquals(0, app.play.prepared)
        controller.restart().start().resume()
        idle()
        assertEquals("nothing is kept for later", 0, app.play.launches.size)
        controller.pause().stop().destroy()
    }

    @Test
    fun aPausedActivityIsNotAsked() {
        val controller = host().setup()
        controller.pause()

        checkOn()

        assertEquals(0, app.play.prepared)
        controller.stop().destroy()
    }

    @Test
    fun anImportFinishingInTheBackgroundStillRebaselines() {
        val controller = host().setup()
        controller.pause().stop().destroy()

        runBlocking { store.applyImport(farm) { setCompleted("test.review", "imported", true) } }
        idle()

        assertEquals(0, preferences.all[PerfectionMilestones.pendingKey(farm)])
    }

    @Test
    fun aRotationNeitherRepeatsNorLosesTheRequest() {
        app.play.held = true
        val controller = host().setup()
        checkOn()

        // One block on the main thread: the old activity's pause and the answer are not apart in the looper's queue,
        // so an activity wrongly taken as leaving drops the request.
        runBlocking(Dispatchers.Main.immediate) {
            controller.recreate()
            app.play.answer()
        }
        idle()

        assertEquals(1, app.play.prepared)
        assertSame(controller.get(), app.play.launches.single())
        controller.pause().stop().destroy()
    }

    @Test
    fun aReviewPreparedAfterThePlayerLeftIsDropped() {
        app.play.held = true
        val controller = host().setup()
        checkOn()

        controller.pause().stop()
        app.play.answer()
        controller.restart().start().resume()
        idle()

        assertEquals(0, app.play.launches.size)
        assertNull(preferences.getString(ReviewPromptPolicy.LAST_ASKED_VERSION, null))
        controller.pause().stop().destroy()
    }

    @Test
    fun aPurchaseInFlightHoldsThePrompt() {
        val controller = host().setup()
        purchasing.value = true
        idle()

        checkOn()

        assertEquals(0, app.play.prepared)
        controller.pause().stop().destroy()
    }

    @Test
    fun aConsentOrPrivacyFormHoldsThePrompt() {
        val controller = host().setup()
        ConsentForms.opened()
        try {
            checkOn()
            assertEquals(0, app.play.prepared)
        } finally {
            ConsentForms.closed()
        }
        checkOn()
        assertEquals(1, app.play.launches.size)
        controller.pause().stop().destroy()
    }

    @Test
    fun theProPageAndImportFromSaveHoldThePrompt() {
        lateinit var navigator: NavHostController
        lateinit var services: ShellServices
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                services = HostActivity.build(activity)
                activity.setContent {
                    val controller = rememberNavController()
                    navigator = controller
                    services.Provide(controller) {
                        NavHost(controller, startDestination = "home") {
                            composable("home") {}
                            composable(ProRoutes.pro(ShellTab.Explore)) {}
                            composable(SaveImportRoutes.saveImport(ShellTab.Farm)) {}
                        }
                    }
                }
            }
            compose.waitForIdle()
            for (route in listOf(ProRoutes.pro(ShellTab.Explore), SaveImportRoutes.saveImport(ShellTab.Farm))) {
                compose.runOnUiThread { navigator.navigate(route) }
                compose.waitForIdle()
                checkOn()
                assertEquals(route, 0, app.play.prepared)
                compose.runOnUiThread { navigator.popBackStack() }
                compose.waitForIdle()
                checkOn()
                assertEquals("$route: the quiet minute", 0, app.play.prepared)
                ShadowSystemClock.advanceBy(Duration.ofSeconds(60))
            }
            checkOn()
            assertEquals(1, app.play.launches.size)
        }
    }

    /** ASV-693 18.1.1: an import left open on the Farm tab holds the prompt while another tab is shown. */
    @Test
    fun anImportLeftOpenOnAnotherTabHoldsThePrompt() {
        lateinit var navigator: NavHostController
        lateinit var services: ShellServices
        val guideData = GuideDataTestFiles.guideData()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                services = HostActivity.build(activity)
                activity.setContent {
                    val controller = rememberNavController()
                    navigator = controller
                    services.Provide(controller) {
                        NavHost(controller, startDestination = "home") {
                            composable("home") {}
                            composable("explore") {}
                            composable(SaveImportRoutes.saveImport(ShellTab.Farm)) {
                                rememberSaveImportModel(store, guideData) {}
                            }
                        }
                    }
                }
            }
            compose.waitForIdle()
            compose.runOnUiThread { navigator.navigate(SaveImportRoutes.saveImport(ShellTab.Farm)) }
            compose.waitForIdle()
            compose.runOnUiThread { navigator.navigate("explore") }
            compose.waitForIdle()
            // Past the quiet minute, so only the open import can hold the prompt.
            ShadowSystemClock.advanceBy(Duration.ofSeconds(120))
            checkOn()
            assertEquals(0, app.play.prepared)

            // Cancel.
            compose.runOnUiThread { navigator.popBackStack() }
            compose.waitForIdle()
            compose.runOnUiThread { navigator.popBackStack() }
            compose.waitForIdle()
            ShadowSystemClock.advanceBy(Duration.ofSeconds(60))
            checkOn()
            assertEquals(1, app.play.launches.size)
        }
    }

    /** ASV-606: the quiet period opens even while the check-off sound is still waiting on the sound setting. */
    @Test
    fun aWaitingSoundNeverDelaysTheAdsQuietPeriod() {
        val frequency = AdFrequencyPolicy { 1_000_000L }
        val stuck = CheckSoundPlayer(
            flow { awaitCancellation() },
            { true },
            object : CheckSounds {
                override fun play(sound: CheckSound) = Unit

                override fun release() = Unit
            },
        )
        val interstitials = InterstitialAds(frequency)
        HostActivity.build = { activity ->
            ShellServices(activity, store, stuck, LaunchCounter(), ads = null, interstitials = interstitials)
        }
        val controller = host().setup()
        assertTrue(frequency.allows(isPro = false, launch = 10))

        checkOn()

        assertFalse(frequency.allows(isPro = false, launch = 10))
        controller.pause().stop().destroy()
    }
}
