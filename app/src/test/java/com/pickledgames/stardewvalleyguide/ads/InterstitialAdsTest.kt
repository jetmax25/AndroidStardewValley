package com.pickledgames.stardewvalleyguide.ads

import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checkoff.CheckSound
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.checkoff.CheckSounds
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.pro.LaunchCounter
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellServices
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import java.time.Duration
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

/**
 * ASV-606: the shell's interstitials over a fake SDK (iOS `AdManager`, `034ccf35`), and `ShellServices`' wiring of
 * them. No test makes a real ad request.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class InterstitialAdsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private var time = 0L
    private val dice = Dice()
    private val sdk = FakeAdSdk().apply { fillsInterstitials = true }
    private val isPro = MutableStateFlow(false)
    private val ads = InterstitialAds(AdFrequencyPolicy { time }, dice, debug = true)
    private var upsells = 0
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @After
    fun tearDown() = scope.cancel()

    private val shows: List<FakeInterstitial> get() = sdk.interstitials.filter { it.shows > 0 }

    /** A detail left after [seconds] in launch [launch], the dice chosen to show an ad and no upsell. */
    private fun exit(
        kind: DetailKind = DetailKind.VillagerPage,
        seconds: Long = 7,
        launch: Int = 4,
        activity: ComponentActivity = compose.activity,
        millis: Long = seconds * 1_000,
        upsell: Boolean = false,
    ) {
        dice.next(0, if (upsell) 0 else 1)
        compose.runOnUiThread { ads.onDetailLeft(kind, millis, launch, activity) { upsells++ } }
    }

    /** The ad on screen is seen and closed. */
    private fun watch() = compose.runOnUiThread {
        shows.last().appear()
        shows.last().close()
    }

    private fun preload() = compose.runOnUiThread { ads.preload(sdk, isPro) }

    /** Past the gap and the two exits passed over after an ad. */
    private fun passOver() {
        time += 180_000
        exit()
        exit()
    }

    @Test
    fun underSevenSecondsNeverAttemptsAndSevenDoes() {
        preload()
        exit(millis = 6_999)
        assertEquals(0, shows.size)

        exit(millis = 7_000)
        assertEquals(1, shows.size)
    }

    @Test
    fun aFreePlayersFourthLaunchShowsAnAdAndTheFirstThreeNever() {
        preload()
        for (launch in 1..3) exit(launch = launch)
        assertEquals(0, shows.size)

        exit(launch = 4)
        assertEquals(1, shows.size)
    }

    @Test
    fun aProPlayerIsNeverAskedForAnAdOrShownOne() {
        isPro.value = true
        preload()
        exit()
        assertEquals(0, sdk.interstitialLoads.size)
        assertEquals(0, shows.size)
    }

    @Test
    fun proBoughtJustBeforeTheExitShowsNothing() {
        preload()
        isPro.value = true
        exit()
        exit(upsell = true)
        assertEquals(0, shows.size)
        assertEquals(0, upsells)
    }

    @Test
    fun anAdThatArrivesAfterProOrAfterADiscardIsDropped() {
        sdk.fillsInterstitials = false
        preload()
        compose.runOnUiThread { ads.discard() }
        compose.runOnUiThread { sdk.interstitialLoads.forEach { it.arrive() } }
        exit()
        assertEquals(0, shows.size)

        preload()
        assertEquals("loaded afresh", 4, sdk.interstitialLoads.size)
        isPro.value = true
        compose.runOnUiThread { sdk.interstitialLoads.drop(2).forEach { it.arrive() } }
        isPro.value = false
        exit()
        assertEquals(0, shows.size)
    }

    @Test
    fun preloadingAgainLoadsNothingAlreadyLoadedOrLoading() {
        sdk.fillsInterstitials = false
        preload()
        preload()
        assertEquals(2, sdk.interstitialLoads.size)
        compose.runOnUiThread { sdk.interstitialLoads.forEach { it.arrive() } }
        preload()
        assertEquals(2, sdk.interstitialLoads.size)

        compose.runOnUiThread { ads.discard() }
        preload()
        compose.runOnUiThread { sdk.interstitialLoads.drop(2).forEach { it.fail() } }
        preload()
        assertEquals("a failed load is asked again", 6, sdk.interstitialLoads.size)
    }

    @Test
    fun theKindsMapToTheirPlacementsAndUnits() {
        assertEquals(AdPlacement.Villager, AdPlacement.of(DetailKind.VillagerPage))
        assertEquals(AdPlacement.Villager, AdPlacement.of(DetailKind.VillagerSchedule))
        assertEquals(AdPlacement.Crop, AdPlacement.of(DetailKind.CropPage))

        val live = InterstitialAds(AdFrequencyPolicy { time }, dice, debug = false)
        compose.runOnUiThread { live.preload(sdk, isPro) }
        assertEquals(
            listOf("ca-app-pub-5594325776314197/6267368292", "ca-app-pub-5594325776314197/7443050293"),
            sdk.interstitialLoads.map { it.unitId },
        )
    }

    @Test
    fun aDebugBuildAsksOnlyForGooglesTestUnit() {
        preload()
        assertEquals(List(2) { "ca-app-pub-3940256099942544/1033173712" }, sdk.interstitialLoads.map { it.unitId })
    }

    @Test
    fun aCropPagesExitShowsTheCropAd() {
        sdk.fillsInterstitials = false
        preload()
        compose.runOnUiThread { sdk.interstitialLoads.forEach { it.arrive() } }
        exit(DetailKind.CropPage)
        assertEquals(listOf(0, 1), sdk.interstitials.map { it.shows })
    }

    @Test
    fun theUpsellStandsInForTheAdAtMostTwiceASessionAndCountsAgainstTheCaps() {
        preload()
        exit(upsell = true)
        assertEquals(1, upsells)
        assertEquals(0, shows.size)
        exit(upsell = true)
        assertEquals("within 180 s of the upsell", 1, upsells)

        passOver()
        exit(upsell = true)
        assertEquals(2, upsells)

        passOver()
        exit(upsell = true)
        assertEquals("the third is an ad", 2, upsells)
        assertEquals(1, shows.size)

        watch()
        passOver()
        exit()
        assertEquals("two upsells and an ad are the session's three", 1, shows.size)
    }

    @Test
    fun aCheckOffStartsTheQuietPeriodAndAnImportDoesNot() {
        preload()
        val checkOff = FarmWrite.CheckOff(1, "fish", "1", "", checked = false, changed = false, completedMilestone = false)
        for (write in listOf(checkOff, FarmWrite.QuietOnly)) {
            compose.runOnUiThread { ads.onWrite(write) }
            time += 119_000
            exit()
            assertEquals("$write", 0, shows.size)
            time += 1_000
        }
        compose.runOnUiThread { ads.onWrite(FarmWrite.Imported(1)) }
        exit()
        assertEquals(1, shows.size)
    }

    @Test
    fun theTwoExitsAfterAnAdArePassedOver() {
        preload()
        exit()
        watch()
        time += 180_000
        exit()
        exit()
        assertEquals(1, shows.size)
        exit()
        assertEquals(2, shows.size)
    }

    @Test
    fun aChosenExitWithNoAdLoadedMakesTheNextNeedNoRoll() {
        sdk.fillsInterstitials = false
        preload()
        exit()
        compose.runOnUiThread { sdk.interstitialLoads.forEach { it.arrive() } }
        dice.next(3, 1)
        compose.runOnUiThread { ads.onDetailLeft(DetailKind.VillagerPage, 7_000, 4, compose.activity) {} }
        assertEquals(1, shows.size)
    }

    @Test
    fun anUnchosenExitShowsNothing() {
        preload()
        dice.next(1)
        compose.runOnUiThread { ads.onDetailLeft(DetailKind.VillagerPage, 7_000, 4, compose.activity) {} }
        assertEquals(0, shows.size)
    }

    @Test
    fun anAdOlderThan55MinutesIsReloadedNotShown() {
        preload()
        time += 3_300_001
        exit()
        assertEquals(0, shows.size)
        assertEquals(3, sdk.interstitialLoads.size)

        exit()
        assertEquals(1, shows.size)
        assertSame(sdk.interstitials.last(), shows.single())
    }

    @Test
    fun itIsShowingFromTheCallUntilTheAdIsGoneThenTheNextLoads() {
        preload()
        assertFalse(ads.isShowingFullScreenAd.value)
        exit()
        assertTrue(ads.isShowingFullScreenAd.value)
        time += 180_000
        exit(DetailKind.CropPage)
        exit(DetailKind.CropPage)
        exit(DetailKind.CropPage)
        assertEquals("nothing over the ad on screen", 1, shows.size)

        time = 500_000
        watch()
        assertFalse(ads.isShowingFullScreenAd.value)
        assertEquals(500_000L, ads.lastFullScreenAdAt)
        assertEquals(3, sdk.interstitialLoads.size)
    }

    @Test
    fun nothingShowsAfterThePlayerHasLeftTheApp() {
        val away = Robolectric.buildActivity(ComponentActivity::class.java).setup().pause()
        preload()
        exit(activity = away.get())
        exit(activity = away.get(), upsell = true)
        assertEquals(0, shows.size)
        assertEquals(0, upsells)
        away.stop().destroy()
    }

    @Test
    fun aSuppressionHoldsAdsBack() {
        preload()
        compose.runOnUiThread { ads.suppress(60) }
        time += 59_000
        exit()
        assertEquals(0, shows.size)
        time += 1_000
        exit()
        assertEquals(1, shows.size)
    }

    /** A seeded `Random`: about one exit in four gets something, about a quarter of those the upsell. */
    @Test
    fun theOddsOverASeededRun() {
        val random = Random(606)
        var pro = 0
        compose.runOnUiThread {
            repeat(2_000) {
                val one = InterstitialAds(AdFrequencyPolicy { 0 }, random, debug = true)
                one.preload(sdk, isPro)
                one.onDetailLeft(DetailKind.VillagerPage, 7_000, 4, compose.activity) { pro++ }
            }
        }
        val chosen = shows.size + pro
        assertTrue("$chosen chosen", chosen in 420..580)
        assertTrue("$pro upsells of $chosen", pro * 4 in chosen - 120..chosen + 120)
    }

    @Test
    fun recreatingTheActivityKeepsTheCapsAndTheQuietPeriod() {
        val controller: ActivityController<ComponentActivity> =
            Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val store = store()
        // What the app hands each activity: the same ads, so the same counts.
        val first = compose.runOnUiThread { ShellServices(controller.get(), store, silent(), ads = null) }
        preload()
        repeat(2) {
            exit(activity = controller.get())
            watch()
            passOver()
        }
        compose.runOnUiThread { ads.onWrite(FarmWrite.QuietOnly) }

        controller.recreate()
        val second = compose.runOnUiThread { ShellServices(controller.get(), store, silent(), ads = null) }
        assertSame(InterstitialAds.process, first.interstitials)
        assertSame(first.interstitials, second.interstitials)
        preload()
        exit(activity = controller.get())
        assertEquals("still quiet", 2, shows.size)

        time += 120_000
        exit(activity = controller.get())
        assertEquals(3, shows.size)
        watch()
        controller.recreate()
        passOver()
        exit(activity = controller.get())
        assertEquals("a fourth", 3, shows.size)
        controller.pause().stop().destroy()
    }

    @Test
    fun theShellLoadsOnceAdsMayBeRequestedAndShowsAfterADetail() {
        val shell = shell(priorLaunches = 3)
        assertEquals(2, sdk.interstitialLoads.size)

        shell.leaveAVillager(seconds = 6)
        assertEquals(0, shows.size)
        shell.leaveAVillager(seconds = 7)
        assertEquals(1, shows.size)
    }

    @Test
    fun theShellLoadsNothingUntilTheSdkHasStarted() {
        val started = CompletableDeferred<Unit>()
        sdk.initializeGate = started
        shell(priorLaunches = 3)
        assertEquals(0, sdk.interstitialLoads.size)

        compose.runOnUiThread { started.complete(Unit) }
        compose.waitForIdle()
        assertEquals(2, sdk.interstitialLoads.size)
    }

    @Test
    fun theShellCountsItsOwnLaunch() {
        val shell = shell(priorLaunches = 2)
        shell.leaveAVillager(seconds = 7)
        assertEquals(0, shows.size)
    }

    @Test
    fun aCheckOffInTheStoreHoldsTheShellsAdsBack() {
        val shell = shell(priorLaunches = 3)
        compose.runOnUiThread { shell.store.noteCheckOff() }
        compose.waitForIdle()
        shell.leaveAVillager(seconds = 7)
        assertEquals(0, shows.size)

        time += 120_000
        shell.leaveAVillager(seconds = 7)
        assertEquals(1, shows.size)
    }

    @Test
    fun theShellsUpsellOpensTheProPage() {
        val shell = shell(priorLaunches = 3)
        shell.leaveAVillager(seconds = 7, upsell = true)
        assertEquals(ProRoutes.pro(ShellTab.Explore), compose.runOnIdle { ShellNavigator(shell.nav()).currentRoute() })
        assertEquals(0, shows.size)
    }

    @Test
    fun theShellDropsItsAdsOnceThePlayerHasPro() {
        shell(priorLaunches = 3)
        isPro.value = true
        compose.waitForIdle()
        isPro.value = false
        exit()
        assertEquals(0, shows.size)
    }

    private class Shell(val store: FarmStore, val nav: () -> NavHostController, private val leave: (Long, Boolean) -> Unit) {
        fun leaveAVillager(seconds: Long, upsell: Boolean = false) = leave(seconds, upsell)
    }

    private fun store() = FarmStore(
        room.db.getFarmDao(),
        room.db.getTrackerProgressDao(),
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("interstitials", Context.MODE_PRIVATE),
        room.io,
    )

    private fun silent() = CheckSoundPlayer(
        flowOf(true),
        { true },
        object : CheckSounds {
            override fun play(sound: CheckSound) = Unit
            override fun release() = Unit
        },
    )

    /** The activity's `ShellServices` around a `NavHost` of the routes a test walks, ads already allowed. */
    private fun shell(priorLaunches: Int): Shell {
        val activity = compose.activity
        val preferences = activity.getSharedPreferences("com.pickledgames.stardewvalleyguide", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        activity.getSharedPreferences(com.pickledgames.stardewvalleyguide.StardewApp.PREFS, Context.MODE_PRIVATE)
            .edit().putInt(LaunchCounter.NUMBER_OF_LOGINS, priorLaunches).commit()
        val store = store()
        lateinit var nav: NavHostController
        val services = compose.runOnUiThread {
            val host = AdHost(
                activity, sdk, FakeProPurchases(), isPro, AdStartup(scope), debug = true, sideInsetsPx = { 0 },
            )
            ShellServices(activity, store, silent(), LaunchCounter(), host, ads)
        }
        compose.setContent {
            val controller = rememberNavController()
            nav = controller
            services.Provide(controller) {
                NavHost(controller, startDestination = ShellTab.Villagers.route) {
                    listOf(ShellTab.Villagers, ShellTab.Explore).forEach { tab ->
                        navigation(route = tab.route, startDestination = tab.rootRoute) {
                            composable(tab.rootRoute) { Box {} }
                            composable(ShellRoutes.villagerPattern(tab)) { Box {} }
                            composable(CropsRoutes.cropPattern(tab)) { Box {} }
                            composable(ProRoutes.pro(tab)) { Box {} }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        return Shell(store, { nav }) { seconds, upsell ->
            compose.runOnUiThread { nav.navigate(ShellRoutes.villager(ShellTab.Villagers, "Abigail")) }
            compose.waitForIdle()
            ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))
            dice.next(0, if (upsell) 0 else 1)
            compose.runOnUiThread { nav.popBackStack() }
            compose.waitForIdle()
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    /** Rolls what a test scripted, then misses. */
    private class Dice : Random() {
        private val rolls = ArrayDeque<Int>()

        fun next(vararg values: Int) {
            rolls.clear()
            values.forEach(rolls::addLast)
        }

        override fun nextBits(bitCount: Int): Int = 0

        override fun nextInt(until: Int): Int = rolls.removeFirstOrNull() ?: (until - 1)
    }
}
