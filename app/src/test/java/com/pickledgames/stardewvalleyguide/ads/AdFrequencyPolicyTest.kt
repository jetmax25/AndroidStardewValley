package com.pickledgames.stardewvalleyguide.ads

import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy.Companion.INTERSTITIAL_FREE_SESSIONS
import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy.Companion.MAX_INTERSTITIALS_PER_SESSION
import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy.Companion.MIN_SECONDS_BETWEEN_INTERSTITIALS
import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy.Companion.QUIET_SECONDS_AFTER_CHECK_OFF
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-606: the port of iOS `AdFrequencyPolicyTests.swift` (`034ccf35`), and the policy's own state. The ad-unit cases
 * are [AdPlacement]'s.
 */
class AdFrequencyPolicyTest {

    private val now = 1_800_000_000_000L
    private val returning = INTERSTITIAL_FREE_SESSIONS + 1

    private fun allows(isAdFree: Boolean = false, launch: Int = returning, shown: Int = 0, lastShownAt: Long? = null) =
        AdFrequencyPolicy.allowsFullScreenAd(isAdFree, launch, shown, lastShownAt, now)

    @Test
    fun aReturningUserWithNoHistoryIsAllowed() {
        assertTrue(allows())
    }

    @Test
    fun adFreeIsNeverAllowed() {
        assertFalse(allows(isAdFree = true))
        assertFalse(allows(isAdFree = true, launch = 100))
    }

    @Test
    fun theFirstThreeLaunchesShowNoFullScreenAds() {
        assertEquals(3, INTERSTITIAL_FREE_SESSIONS)
        for (launch in 0..3) assertFalse("launch $launch", allows(launch = launch))
        assertTrue(allows(launch = 4))
    }

    @Test
    fun aCheckOffSuppressesFullScreenAdsForTheQuietPeriod() {
        val until = now + QUIET_SECONDS_AFTER_CHECK_OFF * 1_000
        fun at(seconds: Long) =
            AdFrequencyPolicy.allowsFullScreenAd(false, returning, 0, null, now + seconds * 1_000, until)
        assertFalse(at(119))
        assertTrue(at(121))
    }

    @Test
    fun theSessionCap() {
        assertTrue(allows(shown = MAX_INTERSTITIALS_PER_SESSION - 1))
        assertFalse(allows(shown = MAX_INTERSTITIALS_PER_SESSION))
    }

    @Test
    fun theMinimumSpacing() {
        val gap = MIN_SECONDS_BETWEEN_INTERSTITIALS * 1_000
        assertFalse(allows(shown = 1, lastShownAt = now - (gap - 1_000)))
        assertTrue(allows(shown = 1, lastShownAt = now - gap))
    }

    /** Update these only with the owner's approval. */
    @Test
    fun theDocumentedFrequencyValues() {
        assertEquals(3, INTERSTITIAL_FREE_SESSIONS)
        assertEquals(3, MAX_INTERSTITIALS_PER_SESSION)
        assertEquals(180L, MIN_SECONDS_BETWEEN_INTERSTITIALS)
        assertEquals(120L, QUIET_SECONDS_AFTER_CHECK_OFF)
        assertEquals(7L, AdFrequencyPolicy.MINIMUM_DETAIL_DWELL_SECONDS)
        assertEquals(3, AdFrequencyPolicy.PLACEMENT_ODDS)
        assertEquals(4, AdFrequencyPolicy.UPSELL_ODDS)
        assertEquals(2, AdFrequencyPolicy.MAX_UPGRADE_PROMPTS_PER_SESSION)
        assertEquals(3_300L, AdFrequencyPolicy.MAX_LOADED_AD_AGE_SECONDS)
    }

    @Test
    fun recordedShowingsCountAgainstTheSpacingAndTheCap() {
        var time = 0L
        val policy = AdFrequencyPolicy { time }
        repeat(3) { showing ->
            assertTrue("showing $showing", policy.allows(false, returning))
            policy.recordShown()
            time += 179_999
            assertFalse(policy.allows(false, returning))
            time += 1
        }
        assertFalse(policy.allows(false, returning))
    }

    @Test
    fun suppressionOnlyEverExtends() {
        var time = 0L
        val policy = AdFrequencyPolicy { time }
        policy.suppress(120)
        policy.suppress(60)
        time = 119_000
        assertFalse(policy.allows(false, returning))
        time = 120_000
        assertTrue(policy.allows(false, returning))

        policy.suppress(10)
        policy.suppress(60)
        time = 179_999
        assertFalse(policy.allows(false, returning))
    }

    @Test
    fun theUpsellIsOneInFourAndTwiceASession() {
        val policy = AdFrequencyPolicy { 0 }
        assertFalse(policy.takeUpsell(Fixed(1)))
        assertFalse(policy.takeUpsell(Fixed(3)))
        assertTrue(policy.takeUpsell(Fixed(0)))
        assertTrue(policy.takeUpsell(Fixed(0)))
        assertFalse(policy.takeUpsell(Fixed(0)))
    }

    private class Fixed(private val value: Int) : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextInt(until: Int): Int = value.also { check(it < until) }
    }
}
