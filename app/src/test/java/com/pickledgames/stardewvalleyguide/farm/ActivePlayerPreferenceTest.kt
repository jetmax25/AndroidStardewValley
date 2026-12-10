package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-404: the viewed player's device-local preference (iOS `ActivePlayerPreference`), the host-id bridge to
 * `ProgressScope.HOST` (sprint-6a README decision 8) and the record helpers (iOS `PlayerRecord` extension).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ActivePlayerPreferenceTest {

    private val preferences = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("active-player-test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }
    private val preference = ActivePlayerPreference(preferences)

    @Test
    fun theStoredIdIsKeptEvenWhenItLeavesTheRoster() {
        assertNull("none stored: the host", preference.storedPlayerId(1L))
        preference.set(1L, "player-X")
        assertEquals("player-X", preference.storedPlayerId(1L))
        assertEquals(PlayerRecord.hostId(1L), preference.activePlayerId(1L, listOf(PlayerRecord.host(1L))))
        assertEquals("the stored id is not cleared by a read", "player-X", preference.storedPlayerId(1L))
        assertNull("each farm has its own key", preference.storedPlayerId(2L))
    }

    @Test
    fun theFallbackIsTheRostersHost_elseTheDerivedOne() {
        val storedHost = PlayerRecord(id = PlayerRecord.hostId(1L), name = "Ana", isHost = true)
        assertEquals(storedHost.id, preference.activePlayerId(1L, listOf(storedHost)))
        assertEquals("an empty roster: the derived host", "host-1", preference.activePlayerId(1L, emptyList()))
    }

    @Test
    fun theHostsRecordIdReadsAndWritesTheHostsProgressRows() {
        assertEquals(ProgressScope.HOST, PlayerRecord.progressPlayerId("host-5", 5L))
        assertEquals("another farm's host id is not this farm's host", "host-6", PlayerRecord.progressPlayerId("host-6", 5L))
        assertEquals("player-AB", PlayerRecord.progressPlayerId("player-AB", 5L))
        assertEquals("farmhand-9", PlayerRecord.progressPlayerId("farmhand-9", 5L))
        assertEquals(ProgressScope.HOST, PlayerRecord.progressPlayerId(ProgressScope.HOST, 5L))
    }

    /**
     * ASV-532 (BACKLOG 13.1.6; iOS `SDTrackerProgressService.farmhandID()` `.active`, no iOS test): the record form
     * maps any `isHost` record to the host's rows; the id form keeps mapping only the derived host id (`.pinned`).
     */
    @Test
    fun anyHostRecordMapsToTheHostsProgressRows() {
        assertEquals(ProgressScope.HOST, PlayerRecord.progressPlayerId(PlayerRecord(id = "host-x", isHost = true), 5L))
        assertEquals(ProgressScope.HOST, PlayerRecord.progressPlayerId(PlayerRecord.host(5L), 5L))
        assertEquals("player-AB", PlayerRecord.progressPlayerId(PlayerRecord(id = "player-AB"), 5L))
        assertEquals("farmhand-9", PlayerRecord.progressPlayerId(PlayerRecord(id = "farmhand-9"), 5L))
        assertEquals("the id form still maps only host-<farmId>", "host-x", PlayerRecord.progressPlayerId("host-x", 5L))
    }

    @Test
    fun aHandAddedFarmhandsIdIsPlayerPlusAnUpperCaseUuid() {
        val id = PlayerRecord.newFarmhandId()
        assertTrue(id, Regex("^player-[0-9A-F]{8}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{12}$").matches(id))
        assertTrue("never reused", id != PlayerRecord.newFarmhandId())
    }

    @Test
    fun displayNameAndIsHandAdded() {
        assertEquals("Host", PlayerRecord(id = "host-1", name = "  ", isHost = true).displayName)
        assertEquals("Player", PlayerRecord(id = "p", name = "").displayName)
        assertEquals("Ben", PlayerRecord(id = "p", name = " Ben\n").displayName)
        assertTrue(PlayerRecord(id = "p").isHandAdded)
        assertTrue(PlayerRecord(id = "p", uniqueMultiplayerId = "").isHandAdded)
        assertFalse(PlayerRecord(id = "p", uniqueMultiplayerId = "9").isHandAdded)
        assertFalse(PlayerRecord(id = "host-1", isHost = true).isHandAdded)
    }
}
