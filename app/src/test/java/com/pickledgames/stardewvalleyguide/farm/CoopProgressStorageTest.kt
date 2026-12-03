package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-405: iOS `StardewValleyGuideTests/CoopProgressStorageTests.swift` at `034ccf35`, the seven cases the ticket names,
 * ported by name. Per-player progress on a co-op farm through [FarmStore] and [CoopPlayers]: the host's rows use
 * [ProgressScope.HOST] (iOS `playerId == nil`), a farmhand's per-player rows their id, shared rows are the farm's.
 * Every write looks up the viewed player at write time ([CoopPlayers.viewedPlayerId]), as iOS's tracker resolves it on
 * each call. iOS keeps the host's fish, dishes and heart events in farm columns; here they are rows of their domains
 * under the host's `""`, so the expected dumps list them as rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CoopProgressStorageTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("coop-progress-storage-test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }
    private val preference = ActivePlayerPreference(preferences)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, preference, room.scope())

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun newFarm(): Long = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))

    /** Every tracker row of [farm] as `domain|entity|done|int|text|player` (and `|uuid`), sorted. */
    private fun dump(farm: Long, uuids: Boolean = false): List<String> = db.getTrackerProgressDao().allRows(farm).map {
        "${it.domain}|${it.entityId}|${it.completed}|${it.intValue}|${it.textValue}|${it.playerId}" +
                (if (uuids) "|${it.uuid}" else "")
    }.sorted()

    private fun rows(farm: Long, player: String): Int =
            db.getTrackerProgressDao().allRows(farm).count { it.playerId == player && it.domain != CoopRoster.DOMAIN }

    // Writes as the viewed player, looked up at write time.

    private suspend fun setValue(farm: Long, domain: String, id: String, value: Int?) =
            store.setValue(farm, domain, id, value, coop.viewedPlayerId(farm))

    private suspend fun value(farm: Long, domain: String, id: String): Int? =
            store.slots(farm, domain, id, coop.viewedPlayerId(farm)).intValue

    private suspend fun setCompleted(farm: Long, domain: String, id: String, done: Boolean) =
            store.setCompleted(farm, domain, id, done, coop.viewedPlayerId(farm))

    private suspend fun isCompleted(farm: Long, domain: String, id: String): Boolean =
            store.slots(farm, domain, id, coop.viewedPlayerId(farm)).completed

    private suspend fun refused(error: CoopRoster.WriteError, write: suspend () -> Unit) {
        try {
            write()
            fail("expected $error")
        } catch (e: CoopWriteException) {
            assertEquals(error, e.error)
        }
    }

    // AC1: two players

    /** Friendship hearts and fish caught are per-player, the museum is shared. */
    @Test
    fun testOnePlayersHeartsAndFishAreNotAnothersButAMuseumDonationIs() = runBlocking<Unit> {
        val farm = newFarm()
        val hostId = PlayerRecord.hostId(farm)
        setValue(farm, HEARTS, "abigail", 8)
        setCompleted(farm, FISH, "Carp", true)
        coop.addPlayer(farm, PlayerRecord(id = "p-b", name = "Ben"))
        assertTrue(coop.setViewedPlayer(farm, "p-b"))

        assertNull("the host's hearts are not Ben's", value(farm, HEARTS, "abigail"))
        assertFalse("the host's fish are not Ben's", isCompleted(farm, FISH, "Carp"))
        setValue(farm, HEARTS, "abigail", 2)
        setCompleted(farm, FISH, "Pufferfish", true)
        setCompleted(farm, MUSEUM, "60", true)

        assertTrue(coop.setViewedPlayer(farm, hostId))
        assertNull("the host clears it", preference.storedPlayerId(farm))
        assertEquals(8, value(farm, HEARTS, "abigail"))
        assertTrue(isCompleted(farm, FISH, "Carp"))
        assertFalse(isCompleted(farm, FISH, "Pufferfish"))
        assertTrue("Ben's donation is the farm's", isCompleted(farm, MUSEUM, "60"))
        val rows = dump(farm)
        assertTrue("Ben's fish: a row of his", "fish|Pufferfish|true|null|null|p-b" in rows)
        assertTrue("fish|Carp|true|null|null|" in rows)
        assertTrue("friendshipHearts|abigail|false|2|null|p-b" in rows)
        assertTrue("friendshipHearts|abigail|false|8|null|" in rows)
        assertTrue("museum|60|true|null|null|" in rows)

        // A pinned read reads one player whatever the device views (co-op Perfection).
        assertEquals(2, store.slots(farm, HEARTS, "abigail", "p-b").intValue)
        assertEquals(8, store.slots(farm, HEARTS, "abigail", PlayerRecord.progressPlayerId(hostId, farm)).intValue)
        assertTrue(store.slots(farm, FISH, "Pufferfish", "p-b").completed)
        assertFalse(store.slots(farm, FISH, "Carp", "p-b").completed)
    }

    // AC2: a single-player farm writes today's rows

    /**
     * The rows the pre-co-op store wrote for these writes (all under the host's `""`), whether nothing is stored for
     * the viewed player or the host's id is; no roster row.
     */
    @Test
    fun testASinglePlayerFarmReadsAndWritesTodaysRows() = runBlocking<Unit> {
        for (storeHostId in listOf(false, true)) {
            val farm = newFarm()
            if (storeHostId) preference.set(farm, PlayerRecord.hostId(farm))
            setValue(farm, HEARTS, "abigail", 8)
            setCompleted(farm, SHIPPED, "24", true)
            setCompleted(farm, WALNUTS, "w1", true)
            store.setText(farm, NOTE, "n1", "hello", coop.viewedPlayerId(farm))
            setCompleted(farm, FISH, "Carp", true)
            setCompleted(farm, TrackerDomains.COOKED_DISHES, "194", true)
            setCompleted(farm, TrackerDomains.VILLAGER_EVENT_IDS, "7", true)

            val expected = listOf(
                    "eventIds|194|true|null|null|", "fish|Carp|true|null|null|",
                    "friendshipHearts|abigail|false|8|null|", "note|n1|false|null|hello|",
                    "shipped|24|true|null|null|", "villagerEventIds|7|true|null|null|", "walnuts|w1|true|null|null|"
            )
            assertEquals("storeHostId=$storeHostId", expected, dump(farm))
            assertEquals(listOf(PlayerRecord.host(farm)), coop.players(farm).first())
            assertEquals(8, value(farm, HEARTS, "abigail"))
            assertTrue(isCompleted(farm, FISH, "Carp"))
        }
    }

    // AC4: removing a player

    @Test
    fun testRemovingAPlayerDeletesExactlyTheirRows() = runBlocking<Unit> {
        val farm = newFarm()
        val hostId = PlayerRecord.hostId(farm)
        val farmB = newFarm()
        store.setValue(farmB, HEARTS, "abigail", 5, "p-b")
        setValue(farm, HEARTS, "abigail", 8)
        setCompleted(farm, WALNUTS, "w1", true)
        store.setText(farm, NOTE, "n1", "shared note")
        coop.addPlayer(farm, PlayerRecord(id = "p-a", name = "Ana"))
        coop.addPlayer(farm, PlayerRecord(id = "p-b", name = "Ben"))
        for (player in listOf("p-a", "p-b")) {
            assertTrue(coop.setViewedPlayer(farm, player))
            setValue(farm, HEARTS, "abigail", 3)
            setCompleted(farm, SHIPPED, "24", true)
            setCompleted(farm, FISH, "Carp", true)
            setCompleted(farm, TrackerDomains.COOKED_DISHES, "194", true)
        }
        val beforeHost = rows(farm, ProgressScope.HOST)
        val beforeA = rows(farm, "p-a")
        assertEquals(4, rows(farm, "p-b"))
        // With uuids every row of Ben's (and his roster row, entity p-b) holds "|p-b|".
        val others = dump(farm, uuids = true).filter { "|p-b|" !in it }

        assertEquals(4, coop.removePlayer(farm, "p-b"))

        assertEquals(0, rows(farm, "p-b"))
        assertEquals(beforeA, rows(farm, "p-a"))
        assertEquals("host + shared rows: same count", beforeHost, rows(farm, ProgressScope.HOST))
        assertEquals("the host's, Ana's and the shared rows are untouched", others,
                dump(farm, uuids = true).filter { "|p-b|" !in it })
        assertTrue("Ben's roster row is a tombstone", store.slots(farm, CoopRoster.DOMAIN, "p-b").completed)
        assertEquals(listOf(hostId, "p-a"), coop.players(farm).first().map { it.id })
        assertTrue("no farm deleted", listOf(farm, farmB).all { db.getFarmDao().farmById(it) != null })
        assertEquals("another farm's p-b is not this one's", 5, store.slots(farmB, HEARTS, "abigail", "p-b").intValue)
        assertNull("this device viewed Ben: it views the host again", preference.storedPlayerId(farm))
        refused(CoopRoster.WriteError.REMOVING_HOST) { coop.removePlayer(farm, hostId) }
        refused(CoopRoster.WriteError.REMOVED_ID) { coop.addPlayer(farm, PlayerRecord(id = "p-b", name = "Ben again")) }
    }

    // N2: the write path

    @Test
    fun testTheWritePathForbidsASecondHostAndAFarmhandUnderTheHostID() = runBlocking<Unit> {
        val farm = newFarm()
        val hostId = PlayerRecord.hostId(farm)
        refused(CoopRoster.WriteError.FARMHAND_USES_HOST_ID) { coop.addPlayer(farm, PlayerRecord(id = hostId, name = "Ben")) }
        refused(CoopRoster.WriteError.SECOND_HOST) {
            coop.addPlayer(farm, PlayerRecord(id = "p-x", name = "Ana", isHost = true))
        }
        coop.addPlayer(farm, PlayerRecord(id = hostId, name = "Ana", isHost = true))
        coop.renamePlayer(farm, hostId, "Anna")
        assertEquals(listOf(PlayerRecord(id = hostId, name = "Anna", isHost = true)), coop.players(farm).first())
        assertEquals(1, dump(farm).count { it.startsWith("coopPlayer") })
    }

    // N3: the tombstone

    @Test
    fun testNoResetOrClearBringsARemovedPlayerBack() = runBlocking<Unit> {
        val farm = newFarm()
        coop.addPlayer(farm, PlayerRecord(id = "p-b", name = "Ben"))
        coop.removePlayer(farm, "p-b")
        val attempts: List<Pair<String, suspend () -> Unit>> = listOf(
                "setCompleted(false)" to { store.setCompleted(farm, CoopRoster.DOMAIN, "p-b", false) },
                "toggle" to { store.toggleCompleted(farm, CoopRoster.DOMAIN, "p-b") },
                "setText(nil)" to { store.setText(farm, CoopRoster.DOMAIN, "p-b", null) },
                "resetDaily" to { resetDailyDomains(db.getTrackerProgressDao(), farm, setOf(CoopRoster.DOMAIN), 1L) },
                "advanceDay" to { store.advanceDay(farm) }
        )
        for ((name, attempt) in attempts) {
            attempt()
            assertTrue("still removed after $name", store.slots(farm, CoopRoster.DOMAIN, "p-b").completed)
        }
        assertEquals(listOf(PlayerRecord.hostId(farm)), coop.players(farm).first().map { it.id })
    }

    // D4: a day advance clears every player's daily flags

    @Test
    fun testADayAdvanceClearsEveryPlayersDailyFlags() = runBlocking<Unit> {
        val farm = newFarm()
        val hostId = PlayerRecord.hostId(farm)
        DailyDomains.register(TrackerDomains.FRIENDSHIP_TALKED)
        coop.addPlayer(farm, PlayerRecord(id = "p-b", name = "Ben"))
        setCompleted(farm, TrackerDomains.FRIENDSHIP_TALKED, "abigail", true)
        setValue(farm, HEARTS, "abigail", 8)
        assertTrue(coop.setViewedPlayer(farm, "p-b"))
        setCompleted(farm, TrackerDomains.FRIENDSHIP_TALKED, "abigail", true)
        assertTrue("friendshipTalked|abigail|true|null|null|p-b" in dump(farm))

        store.advanceDay(farm)

        assertFalse("both players' flags cleared", dump(farm).any { it.startsWith("friendshipTalked") })
        assertTrue(coop.setViewedPlayer(farm, hostId))
        assertEquals("values stay", 8, value(farm, HEARTS, "abigail"))
        assertEquals("the roster is not daily", listOf(hostId, "p-b"), coop.players(farm).first().map { it.id })
    }

    // Read-time fallback

    /** The device views a player whose roster row has not arrived (or was removed elsewhere): the host's rows. */
    @Test
    fun testAnUnknownActivePlayerReadsAsTheHost() = runBlocking<Unit> {
        val farm = newFarm()
        preference.set(farm, "p-ghost")
        setValue(farm, HEARTS, "abigail", 8)
        setCompleted(farm, FISH, "Carp", true)
        assertEquals(listOf("fish|Carp|true|null|null|", "friendshipHearts|abigail|false|8|null|"), dump(farm))
        assertEquals(ProgressScope.HOST, coop.viewedPlayer(farm).first())
        assertEquals("left for when the row arrives", "p-ghost", preference.storedPlayerId(farm))
    }

    private companion object {
        const val HEARTS = TrackerDomains.FRIENDSHIP_HEARTS
        const val FISH = TrackerDomains.FISH
        const val MUSEUM = TrackerDomains.MUSEUM
        const val SHIPPED = "shipped"
        const val WALNUTS = "walnuts"
        const val NOTE = "note"
    }
}
