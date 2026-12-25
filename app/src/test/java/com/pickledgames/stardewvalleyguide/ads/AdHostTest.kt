package com.pickledgames.stardewvalleyguide.ads

import android.graphics.Bitmap
import android.graphics.Canvas
import org.robolectric.annotation.GraphicsMode
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Looper
import android.view.ViewGroup
import androidx.compose.ui.test.onChildAt
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.pickledgames.stardewvalleyguide.R
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk.Companion.BANNER
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk.Companion.FORM
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk.Companion.INITIALIZE
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk.Companion.UPDATE
import com.pickledgames.stardewvalleyguide.managers.PurchasesManager
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.pro.ProPurchases
import com.pickledgames.stardewvalleyguide.pro.PurchaseEvent
import com.pickledgames.stardewvalleyguide.pro.PurchasesManagerTest
import com.pickledgames.stardewvalleyguide.pro.ScriptedGateway
import com.pickledgames.stardewvalleyguide.pro.owned
import com.pickledgames.stardewvalleyguide.pro.purchase
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellBanner
import com.pickledgames.stardewvalleyguide.ui.shell.ShellServices
import com.pickledgames.stardewvalleyguide.checkoff.CheckSound
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.checkoff.CheckSounds
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.flowOf
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import java.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/**
 * ASV-605: the order of the ad work and the banner (iOS `AdHostControllerTests.swift`, `034ccf35`).
 *
 * Not applicable on Android: iOS's split-view (iPad sidebar) placement and reload on a column width change, its UIKit
 * safe-area inset arithmetic (the banner is a row of the shell's column), its layout-pass repositioning, the bar-less
 * tab-bar case, and `testRemoveAd…`'s notification plumbing (Pro is a flow here). The interstitial, dwell and
 * check-off cases are ASV-606's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = PurchasesManagerTest.NoAdsSdkApp::class, sdk = [35], qualifiers = "w411dp-h891dp")
class AdHostTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: StardewApp = ApplicationProvider.getApplicationContext()
    private val preferences: SharedPreferences = app.getSharedPreferences("ad-host-test", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sdk = FakeAdSdk()
    private val isPro = MutableStateFlow(false)
    private val store = HeldPurchases()

    /** One process's memory. */
    private val startup = AdStartup(scope)

    /** Play as a test drives it: [gate] holds the answer, [onRefresh] is what the answer does. */
    private class HeldPurchases : ProPurchases {
        override val price = MutableStateFlow<String?>(null)
        override val busy = MutableStateFlow(false)
        override val events = MutableSharedFlow<PurchaseEvent>()
        var gate: CompletableDeferred<Unit>? = null
        var onRefresh: () -> Unit = {}
        var asked = 0
        var answered = 0
        var reachable = true

        override fun buy(activity: android.app.Activity) = Unit

        override fun restore() = Unit

        override suspend fun refresh(): Boolean {
            asked++
            gate?.await()
            onRefresh()
            answered++
            return reachable
        }
    }

    @Before
    fun clear() {
        preferences.edit().clear().commit()
    }

    @After
    fun stop() {
        scope.cancel()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun resumed(intent: Intent? = null): ActivityController<ComponentActivity> =
        Robolectric.buildActivity(ComponentActivity::class.java, intent).setup()

    private fun host(
        activity: ComponentActivity,
        pro: StateFlow<Boolean> = isPro,
        purchases: ProPurchases = store,
        memory: AdStartup = startup,
    ) = AdHost(activity, sdk, purchases, pro, memory).also { idle() }

    private fun start(intent: Intent? = null) = host(resumed(intent).get())

    private val everything = listOf(UPDATE, FORM, INITIALIZE, BANNER)

    // Order of work

    @Test
    fun aFreePlayersAdsFollowConsentInOrder_withTheTestUnitOnDebug() {
        start()

        assertEquals(everything, sdk.calls)
        assertEquals("ca-app-pub-3940256099942544/9214589741", sdk.banners.single().unitId)
        assertEquals(listOf(false), sdk.debugEeaAsked)
    }

    @Test
    fun theUmpEeaExtraAsksAsAnEeaDevice() {
        start(Intent(app, ComponentActivity::class.java).putExtra("ump_eea", true))

        assertEquals(listOf(true), sdk.debugEeaAsked)
    }

    @Test
    fun nothingStartsBeforeTheActivityIsResumed() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).create()
        host(controller.get())
        assertEquals(emptyList<String>(), sdk.calls)

        controller.start().resume()
        idle()

        assertEquals(everything, sdk.calls)
    }

    @Test
    fun aProPlayerDoesNoAdWorkAndPlayIsStillAskedOnceWithoutWaiting() {
        isPro.value = true
        store.gate = CompletableDeferred()

        start()
        start()

        assertEquals(1, store.asked)
        assertEquals(emptyList<String>(), sdk.calls)
    }

    @Test
    fun aSavedProPlayersUnacknowledgedPurchaseIsAcknowledged() {
        preferences.edit().putBoolean(ProEntitlement.KEY, true).commit()
        val gateway = ScriptedGateway().apply {
            connects = false
            owned = owned(purchase(acknowledged = false))
        }
        val manager = PurchasesManager(app, preferences, gateway, scope)
        idle()
        gateway.connects = true

        host(resumed().get(), pro = MutableStateFlow(true), purchases = manager)

        assertEquals(listOf("token-pro_update"), gateway.acknowledged.distinct())
        assertEquals(emptyList<String>(), sdk.calls)
    }

    @Test
    fun theEntitlementCheckCompletesBeforeAnyAdWork() {
        store.gate = CompletableDeferred()
        start()
        assertEquals("Play has not answered", emptyList<String>(), sdk.calls)

        store.gate!!.complete(Unit)
        idle()

        assertEquals(everything, sdk.calls)
    }

    @Test
    fun aPlayThatNeverAnswersIsWaitedForFiveSecondsOnly() {
        store.gate = CompletableDeferred()
        start()

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(4_900))
        assertEquals(emptyList<String>(), sdk.calls)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))

        assertEquals(everything, sdk.calls)
    }

    @Test
    fun anOwnedEntitlementNeverReachesConsent() {
        store.onRefresh = { isPro.value = true }

        start()

        assertEquals(emptyList<String>(), sdk.calls)
    }

    @Test
    fun buyingWhileConsentInfoUpdatesShowsNoForm() {
        sdk.updateGate = CompletableDeferred()
        start()

        isPro.value = true
        sdk.updateGate!!.complete(Unit)
        idle()

        assertEquals(listOf(UPDATE), sdk.calls)
    }

    @Test
    fun buyingDuringConsentStopsTheSdk() {
        sdk.formGate = CompletableDeferred()
        start()

        isPro.value = true
        sdk.formGate!!.complete(Unit)
        idle()

        assertEquals(listOf(UPDATE, FORM), sdk.calls)
    }

    @Test
    fun buyingWhileTheSdkStartsLoadsNoBanner() {
        sdk.initializeGate = CompletableDeferred()
        start()

        isPro.value = true
        sdk.initializeGate!!.complete(Unit)
        idle()

        assertEquals(listOf(UPDATE, FORM, INITIALIZE), sdk.calls)
    }

    @Test
    fun consentRunsOncePerProcess() {
        val first = resumed()
        host(first.get())
        first.pause().stop().destroy()

        start()

        assertEquals(1, store.asked)
        assertEquals(listOf(UPDATE, FORM, INITIALIZE, BANNER, INITIALIZE, BANNER), sdk.calls)
        assertEquals("the first banner died with its activity", 1, sdk.banners.first().destroys)
    }

    @Test
    fun aRotationWhileTheFormIsUpRunsConsentAgain() {
        sdk.formGate = CompletableDeferred()
        val first = resumed()
        host(first.get())
        first.pause().stop().destroy()
        idle()

        sdk.formGate = null
        start()

        assertEquals(listOf(UPDATE, FORM) + everything, sdk.calls)
    }

    @Test
    fun aRotationWhilePlayIsAskedDoesNotAskAgain() {
        store.gate = CompletableDeferred()
        val first = resumed()
        host(first.get())
        first.pause().stop().destroy()
        idle()

        start()
        assertEquals(emptyList<String>(), sdk.calls)
        store.gate!!.complete(Unit)
        idle()

        assertEquals(1, store.asked)
        assertEquals("the check outlived its first activity", 1, store.answered)
        assertEquals(everything, sdk.calls)
    }

    @Test
    fun aConsentErrorStillFollowsCanRequestAds() {
        sdk.updateError = IllegalStateException("offline")
        sdk.formError = IllegalStateException("no form")
        start()
        assertEquals(everything, sdk.calls)

        sdk.calls.clear()
        sdk.requestable = false
        host(resumed().get(), memory = AdStartup(scope))
        assertEquals("no ad may be requested", listOf(UPDATE, FORM), sdk.calls)
    }

    @Test
    fun aBrokenSdkShowsNothingAndCrashesNothing() {
        sdk.broken = true

        start()

        assertEquals(listOf(UPDATE), sdk.calls)
    }

    @Test
    fun aPlayCheckThatFailedIsAskedAgainByTheNextActivity() {
        store.reachable = false
        start()
        assertEquals("the free player's ads do not wait for a better answer", everything, sdk.calls)

        store.reachable = true
        start()
        start()

        assertEquals(2, store.asked)
    }

    @Test
    fun aPlayCheckThatThrewIsAskedAgain() {
        store.onRefresh = { error("Play broke") }
        start()
        store.onRefresh = {}

        start()

        assertEquals(2, store.asked)
    }

    @Test
    fun aSavedProPlayerDoesNotWaitForThePlayCheck() {
        isPro.value = true
        store.gate = CompletableDeferred()
        start()

        // Were the answer still awaited, ads would follow it here.
        isPro.value = false
        store.gate!!.complete(Unit)
        idle()

        assertEquals(emptyList<String>(), sdk.calls)
    }

    @Test
    fun nothingFollowsAfterHomeUntilTheActivityIsBack() {
        sdk.updateGate = CompletableDeferred()
        sdk.formGate = CompletableDeferred()
        sdk.initializeGate = CompletableDeferred()
        val controller = resumed()
        host(controller.get())

        fun leaveThenFinish(gate: CompletableDeferred<Unit>, seen: List<String>) {
            controller.pause().stop()
            gate.complete(Unit)
            idle()
            assertEquals("nothing while away", seen, sdk.calls)
            controller.restart().start().resume()
            idle()
        }
        leaveThenFinish(sdk.updateGate!!, listOf(UPDATE))
        leaveThenFinish(sdk.formGate!!, listOf(UPDATE, FORM))
        leaveThenFinish(sdk.initializeGate!!, listOf(UPDATE, FORM, INITIALIZE))

        assertEquals(everything, sdk.calls)
    }

    @Test
    fun aPurchaseWhileAwayStartsNoAdsSdk() {
        sdk.formGate = CompletableDeferred()
        val controller = resumed()
        host(controller.get())

        controller.pause().stop()
        sdk.formGate!!.complete(Unit)
        idle()
        isPro.value = true
        controller.restart().start().resume()
        idle()

        assertEquals(listOf(UPDATE, FORM), sdk.calls)
    }

    @Test
    fun aReleaseBuildAsksTheLiveUnit() {
        val activity = resumed().get()

        AdHost(activity, sdk, store, isPro, startup, debug = false)
        idle()

        assertEquals(activity.getString(R.string.banner_ad_id), sdk.banners.single().unitId)
        assertNotEquals(AdHost.DEBUG_BANNER_UNIT_ID, sdk.banners.single().unitId)
        assertTrue(
            java.io.File("src/main/res/values/strings.xml").readText()
                .contains("<string name=\"banner_ad_id\">ca-app-pub-5594325776314197/5332464105</string>"),
        )
    }

    @Test
    fun aReleaseBuildIgnoresTheUmpEeaExtra() {
        val activity = resumed(Intent(app, ComponentActivity::class.java).putExtra("ump_eea", true)).get()

        AdHost(activity, sdk, store, isPro, startup, debug = false)
        idle()

        assertEquals(listOf(false), sdk.debugEeaAsked)
    }

    @Test
    fun adsMayBeRequestedOnceTheSdkHasStarted_andNeverOnceTheyArePro() {
        sdk.initializeGate = CompletableDeferred()
        val ad = start()
        assertFalse(ad.mayRequestAds.value)

        sdk.initializeGate!!.complete(Unit)
        idle()
        assertTrue(ad.mayRequestAds.value)

        isPro.value = true
        idle()
        assertFalse(ad.mayRequestAds.value)
    }

    @Test
    fun adsMayNotBeRequestedWithoutConsent() {
        sdk.requestable = false

        assertFalse(start().mayRequestAds.value)
    }

    @Test
    fun theRealSdksCannotBeBuiltInATest() {
        assertThrows(IllegalStateException::class.java) { GmsAdSdk(app) }
    }

    // Banner

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-mdpi")
    fun theBannerIsSizedToTheWidthClearOfTheSideInsets() {
        AdHost(resumed().get(), sdk, store, isPro, startup, sideInsetsPx = { 91 })
        idle()

        assertEquals(800, sdk.banners.single().widthDp)
    }

    /** A window change re-creates the activity: its banner is asked for at the new content's width (ASV-670). */
    @Test
    @Config(qualifiers = "w1194dp-h834dp-mdpi")
    fun aResizedWindowsBannerIsSizedToTheNewContentWidth() {
        val controller = resumed()
        host(controller.get())
        assertEquals("beside the sidebar", 1194 - 320, sdk.banners.last().widthDp)

        RuntimeEnvironment.setQualifiers("w915dp-h411dp-mdpi")
        controller.recreate()
        host(controller.get())

        assertEquals("over the whole window", 915, sdk.banners.last().widthDp)
    }

    @Test
    fun fromAndroid15TheSideInsetsAreTakenOffTheWidth() {
        assertEquals(91 + 24, sideInsets(resumed().get(), landscapeInsets()))
    }

    @Test
    fun beforeAndroid15TheyAreAlreadyOutOfTheScreenWidth() {
        val activity = resumed().get()
        val insets = landscapeInsets()
        val running = Build.VERSION.SDK_INT
        // Set by hand: Robolectric's Android 14 jar is not among the build's dependencies.
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        try {
            assertEquals(0, sideInsets(activity, insets))
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", running)
        }
    }

    /** A navigation bar on the right and a cutout on the left. */
    private fun landscapeInsets(): android.view.WindowInsets = android.view.WindowInsets.Builder()
        .setInsetsIgnoringVisibility(
            android.view.WindowInsets.Type.navigationBars(),
            android.graphics.Insets.of(0, 0, 91, 0),
        )
        .setInsetsIgnoringVisibility(
            android.view.WindowInsets.Type.displayCutout(),
            android.graphics.Insets.of(24, 0, 0, 0),
        )
        .build()

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-mdpi")
    fun theBannerStandsClearOfALandscapeNavigationBar() {
        val activity = resumed().get()
        val ad = host(activity)
        shell(ad, activity)
        compose.runOnUiThread { sdk.banners.single().arrive() }
        compose.waitForIdle()
        val full = bounds(AdHost.BANNER_TAG)

        compose.runOnUiThread {
            val view = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            ViewCompat.dispatchApplyWindowInsets(
                view,
                WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 48, 0))
                    .build(),
            )
        }
        compose.waitForIdle()

        val ad48 = compose.onNodeWithTag(AdHost.BANNER_TAG).onChildAt(0).getBoundsInRoot()
        assertEquals("the ad is centred in what is left", (full.right.value - 48f) / 2, (ad48.left + ad48.right).value / 2, 1f)
    }

    /** ASV-702: an arriving banner fades in over about a second rather than popping up. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun anArrivingBannerFadesIn() {
        val activity = resumed().get()
        val ad = host(activity)
        shell(ad, activity)
        val banner = sdk.banners.single()
        banner.view.setBackgroundColor(android.graphics.Color.RED)
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { banner.arrive() }
        // The clock is held: one frame puts the arrived banner in the composition, its fade not yet run.
        idle()
        compose.mainClock.advanceTimeByFrame()

        /** How red the screen is at the banner's middle: the ad is pure red, drawn at the fade's alpha. */
        fun redness(): Int {
            val at = compose.onNodeWithTag(AdHost.BANNER_TAG).fetchSemanticsNode().boundsInRoot.center
            return compose.runOnUiThread {
                val root = activity.window.decorView
                val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bitmap))
                val pixel = bitmap.getPixel(at.x.toInt(), at.y.toInt())
                android.graphics.Color.red(pixel) - android.graphics.Color.green(pixel)
            }
        }

        compose.mainClock.advanceTimeBy(100)
        val early = redness()
        compose.mainClock.advanceTimeBy(400)
        val halfway = redness()
        compose.mainClock.advanceTimeBy(1_000)
        val done = redness()

        assertTrue("fading: $early, $halfway, $done", early < halfway && halfway < done)
        assertTrue("full by the end: $done", done > 250)
    }

    private fun shell(ad: AdHost, activity: ComponentActivity) {
        activity.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellBanner provides { ad.Banner() }) {
                    StardewShell(farmName = null, todayRoot = { Box(Modifier.fillMaxSize().testTag(CONTENT)) })
                }
            }
        }
        compose.waitForIdle()
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getBoundsInRoot()

    private fun banners() = compose.onAllNodesWithTag(AdHost.BANNER_TAG).fetchSemanticsNodes().size

    @Test
    fun noAdLeavesNoGap_andContentEndsAtTheBannerTopOnceOneArrives() {
        val activity = resumed().get()
        val ad = host(activity)
        shell(ad, activity)
        val stripTop = bounds(CONTENT).bottom
        assertEquals("nothing to show until an ad arrives", 0, banners())

        compose.runOnUiThread { sdk.banners.single().arrive() }
        compose.waitForIdle()

        val banner = bounds(AdHost.BANNER_TAG)
        compose.onNodeWithTag(AdHost.BANNER_TAG).assertHeightIsEqualTo(FakeBanner.HEIGHT.dp)
        assertEquals("the banner stands on the strip", stripTop.value, banner.bottom.value, 0.5f)
        assertEquals("content ends at the banner top", banner.top.value, bounds(CONTENT).bottom.value, 0.5f)
        assertNotNull("the ad's view is on screen", sdk.banners.single().view.parent)
    }

    @Test
    fun buyingProRemovesAndDestroysTheBannerAtOnce_andRemovingAgainIsSafe() {
        val activity = resumed().get()
        val ad = host(activity)
        shell(ad, activity)
        val stripTop = bounds(CONTENT).bottom
        val banner = sdk.banners.single()
        compose.runOnUiThread { banner.arrive() }
        compose.waitForIdle()

        compose.runOnUiThread { isPro.value = true }
        compose.waitForIdle()

        assertEquals(0, banners())
        assertEquals(1, banner.destroys)
        assertNull(banner.view.parent)
        assertEquals(stripTop.value, bounds(CONTENT).bottom.value, 0.5f)
        compose.runOnUiThread {
            ad.removeBanner()
            ad.removeBanner()
            banner.arrive()
        }
        compose.waitForIdle()
        assertEquals(1, banner.destroys)
        assertEquals("a late ad shows nothing", 0, banners())
    }

    @Test
    fun removingWithNoBannerIsSafe() {
        isPro.value = true
        val ad = start()

        ad.removeBanner()
        ad.removeBanner()

        assertTrue(sdk.banners.isEmpty())
    }

    @Test
    fun anAdArrivingWithProAlreadySavedIsNotShown() {
        val pro = MutableStateFlow(false)
        val activity = resumed().get()
        val ad = host(activity, pro = pro)
        shell(ad, activity)

        compose.runOnUiThread {
            pro.value = true
            sdk.banners.single().arrive()
        }
        compose.waitForIdle()

        assertEquals(0, banners())
    }

    @Test
    fun theBannerPausesResumesAndDiesWithItsActivity() {
        val controller = resumed()
        host(controller.get())
        val banner = sdk.banners.single()

        controller.pause()
        assertTrue(banner.paused)
        controller.resume()
        assertFalse(banner.paused)
        controller.pause().stop().destroy()

        assertEquals(1, banner.destroys)
    }

    @Test
    fun aTestPurchaseRemovesTheBannerAndTheNextStartSkipsAds() {
        val gateway = ScriptedGateway()
        val manager = PurchasesManager(app, preferences, gateway, scope)
        idle()
        // Held: SharedPreferences keeps its listener weakly, so the flow alone would stop following.
        val pro = ProEntitlement(preferences)
        val entitlement = pro.isPro

        val activity = resumed().get()
        val ad = AdHost(activity, sdk, manager, entitlement, AdStartup(scope))
        idle()
        shell(ad, activity)
        val banner = sdk.banners.single()
        compose.runOnUiThread { banner.arrive() }
        compose.waitForIdle()
        assertEquals(1, banners())

        compose.runOnUiThread { gateway.update(BillingResponseCode.OK, purchase()) }
        compose.waitForIdle()

        assertEquals(0, banners())
        assertEquals(1, banner.destroys)

        sdk.calls.clear()
        host(resumed().get(), pro = entitlement, purchases = manager, memory = AdStartup(scope))
        assertEquals("the next start does no ad work", emptyList<String>(), sdk.calls)
        assertTrue(pro.isPro.value)
    }

    // ShellServices

    private fun services(activity: ComponentActivity, ads: AdHost?): ShellServices {
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        val silent = object : CheckSounds {
            override fun play(sound: CheckSound) = Unit

            override fun release() = Unit
        }
        val checkSound = CheckSoundPlayer(flowOf(true), { false }, silent)
        return if (ads == null) ShellServices(activity, store, checkSound) else ShellServices(activity, store, checkSound, ads = ads)
    }

    @Test
    fun shellServicesProvidesTheBannerToTheShell() {
        val activity = resumed().get()
        val services = services(activity, host(activity))
        activity.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                val navController = rememberNavController()
                services.Provide(navController) {
                    StardewShell(farmName = null, navController = navController, todayRoot = {})
                }
            }
        }
        compose.waitForIdle()

        compose.runOnUiThread { sdk.banners.single().arrive() }
        compose.waitForIdle()

        assertEquals(1, banners())
    }

    /**
     * The default ads, over the app's [AdSdk] and [AdStartup.process]. Other tests that run the shell leave that
     * memory used, so this one starts a new one.
     */
    @Test
    @Config(application = FakeAdsApp::class)
    fun shellServicesStartsTheAppsAdsByDefault() {
        val fake = (ApplicationProvider.getApplicationContext<StardewApp>() as FakeAdsApp).sdk
        AdStartup.forgetProcess()

        services(resumed().get(), ads = null)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))

        assertEquals(listOf(UPDATE, FORM, INITIALIZE, BANNER), fake.calls)
    }

    class FakeAdsApp : StardewApp() {
        override fun reviewRequester(): ReviewRequester = NoReviewRequester

        val sdk = FakeAdSdk()

        override fun adSdk(): AdSdk = sdk
    }

    private companion object {
        const val CONTENT = "ad-host-test-content"
    }
}
