package com.pickledgames.stardewvalleyguide.farm

import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.ads.AdSdk
import com.pickledgames.stardewvalleyguide.ads.NoAdSdk
import com.pickledgames.stardewvalleyguide.animals.AnimalsDomains
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideDomains
import com.pickledgames.stardewvalleyguide.review.NoReviewRequester
import com.pickledgames.stardewvalleyguide.review.ReviewRequester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The daily-reset domains are registered from [StardewApp.onCreate], once (ASV-121). Iterates
 * [DailyDomainRegistrations.DOMAINS], so a domain a later ticket adds there is covered without editing this test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = DailyDomainRegistrationsTest.RecordingStardewApp::class, sdk = [35])
class DailyDomainRegistrationsTest {

    @Test
    fun appStartRegistersEveryDomainOnce() {
        val app = ApplicationProvider.getApplicationContext<RecordingStardewApp>()
        assertEquals("registerAll() runs exactly once per process", 1, app.registrations)
        DailyDomainRegistrations.DOMAINS.forEach { domain ->
            assertTrue("$domain is registered after app start", domain in DailyDomains.all)
        }
        assertEquals(
                "DOMAINS lists each domain once",
                DailyDomainRegistrations.DOMAINS.size, DailyDomainRegistrations.DOMAINS.toSet().size
        )
    }

    /**
     * Ports iOS `AnimalsWiringTests.testTheCoordinatorRegistersTheAnimalChoresAsDaily` (ASV-465): today's chores clear on
     * Next day; the roster and the Animals texts (kept inside, last-collected days) do not.
     */
    @Test
    fun theAnimalChoresAreDailyAndTheRosterAndAnimalsTextsAreNot() {
        ApplicationProvider.getApplicationContext<RecordingStardewApp>()
        assertTrue(AnimalsDomains.ANIMAL_CHORES in DailyDomainRegistrations.DOMAINS)
        assertTrue("animalChores" in DailyDomains.all)
        assertFalse(AnimalsDomains.ANIMAL_ROSTER in DailyDomainRegistrations.DOMAINS)
        assertFalse(AnimalsDomains.ANIMALS in DailyDomainRegistrations.DOMAINS)
        assertFalse("animals" in DailyDomains.all)
        assertFalse("animalRoster" in DailyDomains.all)
    }

    /**
     * Ports iOS `SkullCavernProgressTests.testRegisterDailyCoversLuckOnly` and
     * `CaveGuideWiringTests.testTheCoordinatorRegistersTheCaveGuidesDailyDomains` (ASV-562): the Mines prep checks and
     * today's Skull Cavern luck clear on Next day; the Mines, the Skull Cavern kit, the Volcano and the secret areas
     * survive a day.
     */
    @Test
    fun theCaveGuidesPrepAndLuckAreDailyAndItsOtherDomainsAreNot() {
        ApplicationProvider.getApplicationContext<RecordingStardewApp>()
        assertTrue("minesPrep" in DailyDomains.all)
        assertTrue("skullLuck" in DailyDomains.all)
        listOf(
            CaveGuideDomains.MINES, CaveGuideDomains.SKULL_CAVERN, CaveGuideDomains.VOLCANO, CaveGuideDomains.CAVE_AREAS,
        ).forEach { domain ->
            assertFalse("$domain must survive a day", domain in DailyDomainRegistrations.DOMAINS)
            assertFalse("$domain must survive a day", domain in DailyDomains.all)
        }
    }

    /** The real app, with the ads SDK call stubbed and the registration call counted. */
    class RecordingStardewApp : StardewApp() {
        override fun reviewRequester(): ReviewRequester = NoReviewRequester

        var registrations = 0
            private set

        override fun initializeAds() = Unit

        override fun adSdk(): AdSdk = NoAdSdk

        override fun registerDailyDomains() {
            registrations++
            super.registerDailyDomains()
        }
    }
}
