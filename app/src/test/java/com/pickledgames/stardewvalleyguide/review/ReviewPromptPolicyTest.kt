package com.pickledgames.stardewvalleyguide.review

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.ads.AdFrequencyPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** iOS `ReviewPromptPolicyTests`, `034ccf35`. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReviewPromptPolicyTest {
    private val preferences = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("review-policy-test", Context.MODE_PRIVATE)
    private val now = 1_800_000_000_000L

    @Before
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun policy(version: String = "8.7.2", at: Long = now) = ReviewPromptPolicy(preferences, version) { at }

    private fun ReviewPromptPolicy.asks(
        session: Int = 2,
        milestone: Boolean = false,
        lastAd: Long? = null,
        adVisible: Boolean = false,
    ) = shouldRequestReview(session, milestone, lastAd, adVisible)

    private fun ReviewPromptPolicy.recordThreshold(vararg sessions: Int) {
        repeat(ReviewPromptPolicy.MINIMUM_CHECKOFFS) { recordCheckoff(sessions[it % sessions.size]) }
    }

    /** ASV-683: version 6.1.2's own dialog was answered for good by "No thanks" or "Absolutely"; "Later" was not. */
    @Test
    fun aPlayerWhoAnsweredTheOldDialogIsNeverAsked() {
        for (key in listOf("DECLINED_REVIEW", "REVIEWED")) {
            preferences.edit().clear().putBoolean(key, true).commit()
            assertFalse(key, policy().asks(milestone = true))
            assertTrue(key, policy().isHeldBack(session = 9, lastFullScreenAdAt = null, isFullScreenAdVisible = false))
            preferences.edit().putBoolean(key, false).commit()
            assertTrue(key, policy().asks(milestone = true))
        }
    }

    @Test
    fun noPromptInFirstSessionEvenAfterMilestone() {
        val policy = policy()
        policy.recordCheckoff(1)
        assertFalse(policy.asks(session = 1, milestone = true))
        assertFalse(policy.asks(session = 0, milestone = true))
    }

    @Test
    fun noPromptWithoutPositiveMoment() {
        val policy = policy()
        policy.recordCheckoff(2)
        assertFalse(policy.asks())
    }

    @Test
    fun promptsAfterCompletingBundleOrRoom() {
        assertTrue(policy().asks(milestone = true))
    }

    @Test
    fun promptsAfterCheckoffThresholdAcrossDistinctSessions() {
        val policy = policy()
        policy.recordThreshold(2, 3, 4)
        assertEquals(10, policy.checkoffCount)
        assertEquals(3, policy.distinctCheckoffSessions)
        assertTrue(policy.asks(session = 4))
    }

    @Test
    fun checkoffsInTooFewSessionsDoNotPrompt() {
        val policy = policy()
        policy.recordThreshold(2, 3)
        assertEquals(2, policy.distinctCheckoffSessions)
        assertFalse(policy.asks(session = 3))
    }

    @Test
    fun tooFewCheckoffsDoNotPrompt() {
        val policy = policy()
        listOf(2, 3, 4).forEach(policy::recordCheckoff)
        assertFalse(policy.asks(session = 4))
    }

    @Test
    fun asksAtMostOncePerVersion() {
        val policy = policy()
        assertTrue(policy.asks(milestone = true))
        policy.markRequested()
        assertEquals("8.7.2", policy.lastAskedVersion)
        assertFalse(policy.asks(milestone = true))
        assertFalse(policy().asks(session = 9, milestone = true))
    }

    @Test
    fun asksAgainAfterVersionBump() {
        policy("8.7.2").markRequested()
        assertTrue(policy("8.8.0").asks(session = 5, milestone = true))
    }

    @Test
    fun missingVersionNeverPrompts() {
        assertFalse(policy(version = "").asks(milestone = true))
    }

    @Test
    fun noPromptRightAfterFullScreenAd() {
        val policy = policy()
        assertFalse(policy.asks(milestone = true, lastAd = now - 5_000))
        assertFalse(policy.asks(milestone = true, lastAd = now - 59_000))
    }

    @Test
    fun noPromptWhileFullScreenAdVisible() {
        assertFalse(policy().asks(milestone = true, adVisible = true))
    }

    @Test
    fun promptsOnceAdCooldownHasPassed() {
        assertTrue(policy().asks(milestone = true, lastAd = now - 60_000))
    }

    @Test
    fun interstitialSuppressedAfterReviewRequest() {
        val suppressedUntil = now + ReviewPromptPolicy.AD_SUPPRESSION_AFTER_REQUEST_MS
        fun allows(at: Long) = AdFrequencyPolicy.allowsFullScreenAd(
            isAdFree = false,
            launchCount = AdFrequencyPolicy.INTERSTITIAL_FREE_SESSIONS + 1,
            shownThisSession = 0,
            lastShownAt = null,
            now = at,
            suppressedUntil = suppressedUntil,
        )
        assertFalse(allows(now))
        assertTrue(allows(suppressedUntil))
    }

    @Test
    fun theCountsAreStoredUnderTheDeclaredKeys() {
        val policy = policy()
        listOf(2, 3, 3, 4, 5).forEach(policy::recordCheckoff)
        assertEquals(5, preferences.getInt("reviewPrompt.checkoffCount", 0))
        assertEquals("the last 3 sessions", "3,4,5", preferences.getString("reviewPrompt.checkoffSessions", null))
        assertNull(preferences.getString("reviewPrompt.lastAskedVersion", null))
        policy.markRequested()
        assertEquals("8.7.2", preferences.getString("reviewPrompt.lastAskedVersion", null))
    }
}
