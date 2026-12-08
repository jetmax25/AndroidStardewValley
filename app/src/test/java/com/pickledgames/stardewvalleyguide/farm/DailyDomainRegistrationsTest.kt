package com.pickledgames.stardewvalleyguide.farm

import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.animals.AnimalsDomains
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

    /** The real app, with the ads SDK call stubbed and the registration call counted. */
    class RecordingStardewApp : StardewApp() {
        var registrations = 0
            private set

        override fun initializeAds() = Unit

        override fun registerDailyDomains() {
            registrations++
            super.registerDailyDomains()
        }
    }
}
