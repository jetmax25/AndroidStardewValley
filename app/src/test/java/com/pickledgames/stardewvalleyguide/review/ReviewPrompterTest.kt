package com.pickledgames.stardewvalleyguide.review

import android.app.Activity
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy
import com.pickledgames.stardewvalleyguide.ads.AdStartup
import com.pickledgames.stardewvalleyguide.ads.DetailKind
import com.pickledgames.stardewvalleyguide.ads.InterstitialAds
import com.pickledgames.stardewvalleyguide.ads.ConsentForms
import com.pickledgames.stardewvalleyguide.ads.FakeAdSdk
import com.pickledgames.stardewvalleyguide.ads.UmpPrivacyOptions
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** iOS `ReviewPromptSuppressionTests` and the review cases of `ShellHostViewControllerTests`, `034ccf35`. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReviewPrompterTest {
    private val harness = ReviewHarness()
    private val prompter = harness.prompter
    private val suppression = harness.suppression
    private val clock = harness.clock
    private val policy = harness.policy

    @Before
    fun noFormLeftUp() = ConsentForms.forget()

    private fun checkOn(milestone: Boolean = true) = harness.checkOn(milestone)

    private fun pending(farmId: Long = 1): Int? =
        harness.preferences.all[PerfectionMilestones.pendingKey(farmId)] as Int?

    /** A crossing to 50 pending on farm 1. */
    private fun leaveCrossing() {
        harness.milestones.observe(1, 10)
        harness.milestones.observe(1, 55)
        assertEquals(50, pending())
    }

    @Test
    fun theTenthCheckOnInTheThirdSessionAsks() {
        listOf(2, 2, 2, 2, 3, 3, 3, 3, 4).forEach {
            prompter.session = it
            checkOn(milestone = false)
        }
        assertEquals("nine are too few", 0, harness.requests)
        checkOn(milestone = false)
        assertEquals(1, harness.requests)
        assertEquals("8.7.2", policy.lastAskedVersion)
    }

    @Test
    fun onlyAChangedCheckOnCounts() {
        prompter.onWrite(checkOff(checked = false, milestone = true))
        prompter.onWrite(checkOff(changed = false, milestone = true))
        prompter.onWrite(FarmWrite.QuietOnly)
        prompter.onWrite(FarmWrite.Imported(1))
        assertEquals(0, policy.checkoffCount)
        assertEquals(0, harness.play.prepared)
    }

    @Test
    fun eachReasonHoldsAMilestoneRequestWhileActive() {
        for (reason in ReviewSuppression.Reason.values()) {
            val each = ReviewHarness("review-$reason")
            each.suppression.set(reason, true)
            each.checkOn(milestone = true)
            assertEquals("$reason holds the request", 0, each.play.prepared)
            assertEquals("$reason: the check-on still counts", 1, each.policy.checkoffCount)
            assertNull("$reason: the ask is not spent", each.policy.lastAskedVersion)
        }
    }

    @Test
    fun theProPageAndSaveImportScreensHoldTheRequest() {
        prompter.screen(isProPage = true, isSaveImport = false)
        checkOn()
        prompter.screen(isProPage = false, isSaveImport = true)
        clock.advance(120)
        checkOn()
        assertEquals(0, harness.play.prepared)
        prompter.screen(isProPage = false, isSaveImport = false)
        clock.advance(59)
        checkOn()
        assertEquals("inside the quiet minute", 0, harness.play.prepared)
        clock.advance(1)
        checkOn()
        assertEquals(1, harness.requests)
    }

    @Test
    fun theQuietPeriodHoldsForNSecondsThenReleases() {
        assertEquals(60_000, ReviewSuppression.QUIET_PERIOD_MS)
        suppression.set(ReviewSuppression.Reason.PAYWALL, true)
        clock.advance(30)
        suppression.set(ReviewSuppression.Reason.PAYWALL, false)
        clock.advance(59)
        checkOn()
        assertEquals("59 s after the paywall closed", 0, harness.requests)
        clock.advance(1)
        checkOn()
        assertEquals("60 s after: asks", 1, harness.requests)
        assertEquals(2, policy.checkoffCount)
    }

    @Test
    fun overlappingReasonsHoldUntilTheLastEnds() {
        suppression.set(ReviewSuppression.Reason.SAVE_IMPORT, true)
        suppression.set(ReviewSuppression.Reason.PURCHASE, true)
        suppression.set(ReviewSuppression.Reason.PURCHASE, true)
        suppression.set(ReviewSuppression.Reason.SAVE_IMPORT, false)
        clock.advance(120)
        assertTrue("the purchase is still in flight", suppression.isSuppressed)
        suppression.set(ReviewSuppression.Reason.PURCHASE, false)
        clock.advance(60)
        checkOn()
        assertEquals(1, harness.requests)
    }

    @Test
    fun aStalePurchaseStopsHoldingAfterTheCap() {
        assertEquals(600_000, ReviewSuppression.PURCHASE_CAP_MS)
        suppression.set(ReviewSuppression.Reason.PURCHASE, true)
        clock.advance(599)
        assertTrue(suppression.isSuppressed)
        clock.advance(1)
        assertTrue("the cap ends it; the quiet period follows", suppression.isSuppressed)
        clock.advance(60)
        assertFalse(suppression.isSuppressed)
        suppression.set(ReviewSuppression.Reason.PAYWALL, true)
        clock.advance(10_000)
        assertTrue("only a purchase is capped", suppression.isSuppressed)
    }

    @Test
    fun aLatePurchaseResultOrASecondResultStillStartsTheQuietPeriod() {
        suppression.set(ReviewSuppression.Reason.PURCHASE, true)
        clock.advance(720)
        assertFalse("past the cap and its quiet minute", suppression.isSuppressed)
        suppression.set(ReviewSuppression.Reason.PURCHASE, false)
        checkOn()
        assertEquals("the late result starts the quiet minute", 0, harness.requests)
        clock.advance(30)
        suppression.set(ReviewSuppression.Reason.PURCHASE, false)
        clock.advance(59)
        checkOn()
        assertEquals("the second result restarted it", 0, harness.requests)
        clock.advance(1)
        suppression.set(ReviewSuppression.Reason.PAYWALL, false)
        checkOn()
        assertEquals("a paywall already closed is a re-read, not an end", 1, harness.requests)
    }

    @Test
    fun aPurchaseInFlightIsFollowedUntilItsResult() {
        val busy = MutableStateFlow(false)
        prompter.followPurchases(busy)
        assertFalse("no result yet: the first value starts nothing", suppression.isSuppressed)
        busy.value = true
        checkOn()
        assertEquals(0, harness.requests)
        clock.advance(300)
        busy.value = false
        checkOn()
        assertEquals("held for the quiet minute after", 0, harness.requests)
        clock.advance(60)
        checkOn()
        assertEquals(1, harness.requests)
    }

    @Test
    fun aHeldBackCheckOnKeepsAPendingCrossingForTheNextOne() {
        leaveCrossing()
        suppression.set(ReviewSuppression.Reason.PURCHASE, true)
        suppression.set(ReviewSuppression.Reason.PURCHASE, false)
        checkOn(milestone = false)
        assertEquals("held back: no ask", 0, harness.requests)
        assertEquals("the check-on still counts", 1, policy.checkoffCount)
        assertEquals("the crossing is still pending", 50, pending())
        clock.advance(60)
        checkOn(milestone = false)
        assertEquals("the next check-on that can ask carries it", 1, harness.requests)
        assertNull(pending())
        harness.preferences.edit().remove(ReviewPromptPolicy.LAST_ASKED_VERSION).commit()
        checkOn(milestone = false)
        assertEquals("the threshold asks once", 1, harness.requests)
    }

    /** Each hold-back keeps both the ask and the pending crossing (iOS `testIsAskHeldBackNamesEveryHoldBack`). */
    @Test
    fun everyHoldBackKeepsTheCrossing() {
        leaveCrossing()
        fun assertHeld(why: String, hold: () -> Unit, release: () -> Unit) {
            hold()
            checkOn(milestone = false)
            assertEquals(why, 0, harness.play.prepared)
            assertEquals(why, 50, pending())
            release()
        }
        assertHeld("the first session", { prompter.session = 1 }, { prompter.session = 2 })
        assertHeld("an ad on screen", { harness.ads.isShowing = true }, { harness.ads.isShowing = false })
        assertHeld("an ad 59 s ago", { harness.ads.lastActivityAt = clock.now - 59_000 }, {
            harness.ads.lastActivityAt = clock.now - 60_000
        })
        assertHeld("a consent form", { harness.formShowing = true }, { harness.formShowing = false })
        assertHeld("no resumed activity", { prompter.paused(harness.screen, leaving = true) }, {
            prompter.resumed(harness.screen)
        })
        for (reason in ReviewSuppression.Reason.values()) {
            assertHeld("$reason in flight", { suppression.set(reason, true) }, { suppression.set(reason, false) })
            assertHeld("$reason: the quiet minute", {}, { clock.advance(60) })
        }
        checkOn(milestone = false)
        assertEquals("nothing holds it", 1, harness.requests)
    }

    @Test
    fun theVersionsAskBeingSpentIsNotAHoldBack() {
        leaveCrossing()
        policy.markRequested()
        checkOn(milestone = false)
        assertNull("the crossing is consumed", pending())
        assertEquals(0, harness.play.prepared)
    }

    @Test
    fun aMilestoneRequestsOnceAndHoldsAds() {
        checkOn()
        checkOn()
        assertEquals(1, harness.play.prepared)
        assertEquals(1, harness.requests)
        assertEquals(listOf(60_000L, 60_000L), harness.ads.suppressions)
    }

    @Test
    fun aSecondCheckOnWhilePlayPreparesAsksNothingMore() {
        harness.play.held = true
        checkOn()
        checkOn()
        assertEquals(1, harness.play.prepared)
        harness.play.answer()
        prompter.launch(Activity())
        assertEquals(1, harness.requests)
    }

    @Test
    fun aReviewPlayCouldNotPrepareIsNotSpent() {
        harness.play.fails = true
        checkOn()
        assertNull(policy.lastAskedVersion)
        harness.play.fails = false
        checkOn()
        assertEquals("the next check-on asks again", 1, harness.requests)
    }

    @Test
    fun aRequesterThatThrowsIsIgnored() {
        val prompter = ReviewPrompter(
            policy, harness.milestones, { error("no Play") }, harness.ads, { false }, suppression,
            CoroutineScope(Dispatchers.Unconfined),
        )
        prompter.session = 2
        prompter.resumed(this)
        prompter.onWrite(checkOff(milestone = true))
        assertEquals(1, policy.checkoffCount)
        assertNull(policy.lastAskedVersion)
    }

    @Test
    fun nothingIsAskedAfterThePlayerLeaves() {
        harness.play.held = true
        checkOn()
        prompter.paused(harness.screen, leaving = true)
        harness.play.answer()
        assertNull(prompter.ready.value)
        prompter.resumed(harness.screen)
        prompter.launch(Activity())
        assertEquals(0, harness.requests)
        assertNull("the version's ask is not used up", policy.lastAskedVersion)
    }

    /** ASV-693 18.1.3: leave and return before Play answers. */
    @Test
    fun aReviewAskedForBeforeThePlayerLeftIsDroppedEvenWhenTheyAreBack() {
        harness.play.held = true
        checkOn()
        prompter.paused(harness.screen, leaving = true)
        prompter.resumed(harness.screen)
        harness.play.answer()
        prompter.launch(Activity())
        assertEquals(0, harness.requests)
        assertNull("the version's ask is not used up", policy.lastAskedVersion)

        harness.play.held = false
        checkOn()
        assertEquals("the next check-on asks again", 1, harness.requests)
    }

    @Test
    fun aReviewWaitingWhenThePlayerLeavesIsDropped() {
        prompter.onWrite(checkOff(milestone = true))
        prompter.paused(harness.screen, leaving = true)
        prompter.resumed(harness.screen)
        prompter.launch(Activity())
        assertEquals(0, harness.requests)
    }

    @Test
    fun aRotationLaunchesOnceOverTheNewActivity() {
        harness.play.held = true
        checkOn()
        prompter.paused(harness.screen, leaving = false)
        val recreated = Any()
        prompter.resumed(recreated)
        harness.play.answer()
        val activity = Activity()
        prompter.launch(activity)
        prompter.launch(activity)
        assertEquals(1, harness.requests)
        assertSame(activity, harness.play.launches.single())
    }

    @Test
    fun anAdThatCameUpWhilePlayPreparedKeepsThePromptAway() {
        harness.play.held = true
        checkOn()
        harness.ads.isShowing = true
        harness.play.answer()
        prompter.launch(Activity())
        assertEquals(0, harness.requests)
        assertNull(policy.lastAskedVersion)
    }

    @Test
    fun aFormThatCameUpWhilePlayPreparedKeepsThePromptAway() {
        harness.play.held = true
        checkOn()
        harness.formShowing = true
        harness.play.answer()
        prompter.launch(Activity())
        assertEquals(0, harness.requests)
    }

    /** The signal the prompt reads while UMP's consent form is up. */
    @Test
    fun theConsentFormSaysItIsShowing() = runBlocking {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val sdk = FakeAdSdk().apply { formGate = CompletableDeferred() }
        val startup = AdStartup(CoroutineScope(Dispatchers.Unconfined))
        val pass = launch(Dispatchers.Unconfined) { startup.consent(activity, sdk, false) { false } }
        assertTrue(ConsentForms.isShowing)
        sdk.formGate!!.complete(Unit)
        pass.join()
        assertFalse(ConsentForms.isShowing)
    }

    @Test
    fun aConsentPassCutShortStopsSayingSo() = runBlocking {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val sdk = FakeAdSdk().apply { formGate = CompletableDeferred() }
        val startup = AdStartup(CoroutineScope(Dispatchers.Unconfined))
        val pass = launch(Dispatchers.Unconfined) { startup.consent(activity, sdk, false) { false } }
        pass.cancelAndJoin()
        assertFalse(ConsentForms.isShowing)
    }

    @Test
    fun thePrivacyFormSaysItIsShowing() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val sdk = FakeAdSdk()
        val options = UmpPrivacyOptions(sdk)
        options.present(activity) {}
        options.present(activity) {}
        assertTrue(ConsentForms.isShowing)
        sdk.privacyForms.single()(null)
        assertFalse(ConsentForms.isShowing)

        sdk.broken = true
        options.present(activity) {}
        assertFalse("a form that never came up", ConsentForms.isShowing)
    }

    @Test
    fun theRealRequesterRefusesToRunUnderRobolectric() {
        val refused = assertThrows(IllegalStateException::class.java) {
            PlayReviewRequester(ApplicationProvider.getApplicationContext())
        }
        assertTrue(refused.message!!.contains("StardewApp.reviewRequester()"))
    }

    // ASV-606's interstitials as the prompt reads them.

    private fun interstitials(random: Random = Random.Default): Pair<InterstitialAds, AdFrequencyPolicy> {
        val frequency = AdFrequencyPolicy { clock.now }
        return InterstitialAds(frequency, random, debug = true) to frequency
    }

    /** `InterstitialAds.suppress` takes seconds. */
    @Test
    fun theAdsAreHeldBackForSixtySecondsNotSixtyThousand() {
        val (ads, frequency) = interstitials()
        InterstitialFullScreenAds(ads).suppress(ReviewPromptPolicy.AD_SUPPRESSION_AFTER_REQUEST_MS)
        clock.advance(59)
        assertFalse(frequency.allows(isPro = false, launch = 10))
        clock.advance(1)
        assertTrue(frequency.allows(isPro = false, launch = 10))
    }

    @Test
    fun anInterstitialOnScreenAndItsCooldownHoldThePrompt() {
        val (ads, _) = interstitials(
            object : Random() {
                // The first roll chooses the placement, the second passes the upsell over.
                private var rolls = 0
                override fun nextBits(bitCount: Int) = 0
                override fun nextInt(until: Int) = if (rolls++ == 0) 0 else 1
            },
        )
        val sdk = FakeAdSdk().apply { fillsInterstitials = true }
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val prompter = ReviewPrompter(
            policy, harness.milestones, { harness.play }, InterstitialFullScreenAds(ads), { false }, suppression,
            CoroutineScope(Dispatchers.Unconfined),
        )
        prompter.session = 2
        prompter.resumed(this)

        ads.preload(sdk, MutableStateFlow(false))
        ads.onDetailLeft(DetailKind.VillagerPage, 7_000, 4, activity) {}
        val shown = sdk.interstitials.single { it.shows == 1 }
        prompter.onWrite(checkOff(milestone = true))
        assertEquals("on screen", 0, harness.play.prepared)

        shown.appear()
        clock.advance(300)
        shown.close()
        clock.advance(59)
        prompter.onWrite(checkOff(milestone = true))
        assertEquals("closed 59 s ago", 0, harness.play.prepared)
        clock.advance(1)
        prompter.onWrite(checkOff(milestone = true))
        assertEquals(1, harness.play.prepared)
    }

    @Test
    fun theProcessPrompterReadsTheProcessInterstitials() {
        val ads = ReviewPrompter.get(ApplicationProvider.getApplicationContext()).ads
        assertSame(InterstitialAds.process, (ads as InterstitialFullScreenAds).interstitials)
    }
}
