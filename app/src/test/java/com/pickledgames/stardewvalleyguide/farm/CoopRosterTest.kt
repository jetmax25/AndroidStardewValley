package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-404: iOS `FarmStorageTests/CoopRosterTests.swift` at `034ccf35`, ported by name. The roster reads from
 * `coopPlayer` rows with a derived host (`host-<farmId>`, sprint-6a README decision 8); the active player is
 * device-local; the farm's own progress columns are per-player. `testNoWriteOrDailyResetClearsATombstone` is ASV-405's
 * (the store's tombstone guard).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CoopRosterTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val farmId = 42L
    private val hostId = "host-42"
    private val rows = LinkedHashMap<String, TrackerSlots>()
    private val preferences = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("coop-roster-test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }

    private fun write(record: PlayerRecord, removed: Boolean = false) {
        rows[record.id] = TrackerSlots(completed = removed, textValue = CoopRoster.encode(record))
    }

    private fun setText(id: String, text: String) {
        rows[id] = TrackerSlots(textValue = text)
    }

    private fun players() = CoopRoster.players(farmId, rows)

    // Host identity

    @Test
    fun testTheHostIDIsDerivedFromTheFarmUUID() {
        assertEquals("host-42", PlayerRecord.hostId(farmId))
        assertEquals("two devices holding the same farm id name the same host",
                PlayerRecord.hostId(farmId), PlayerRecord.hostId("42".toLong()))
        assertNotEquals(PlayerRecord.hostId(farmId), PlayerRecord.hostId(43L))
        assertEquals(PlayerRecord(id = "host-42", name = "", isHost = true), PlayerRecord.host(farmId))
    }

    // Roster reads

    @Test
    fun testAnImportedFarmhandsIDIsDerivedFromItsMultiplayerID() {
        assertEquals("farmhand--5713268417227356204", PlayerRecord.farmhandId("-5713268417227356204"))
        assertEquals(PlayerRecord.farmhandId("111"), PlayerRecord.farmhandId("111"))
        assertFalse(PlayerRecord.farmhandId("111").startsWith("host-"))
    }

    @Test
    fun testAFarmWithNoRosterRowsHasExactlyItsDerivedHost() {
        assertEquals(listOf(PlayerRecord.host(farmId)), players())
        assertTrue("reading never writes the host", rows.isEmpty())
    }

    @Test
    fun testStoredHostAndFarmhandsReadHostFirstThenById() {
        val host = PlayerRecord(id = hostId, name = "Ana", isHost = true, uniqueMultiplayerId = "-123")
        val ben = PlayerRecord(id = "p-b", name = "Ben", uniqueMultiplayerId = "456")
        val cy = PlayerRecord(id = "p-a", name = "Cy")
        listOf(ben, cy, host).forEach { write(it) }
        assertEquals(listOf(host, cy, ben), players())
    }

    @Test
    fun testARemovedFarmhandIsHiddenAndARemovedHostFallsBackToTheDerivedOne() {
        write(PlayerRecord(id = hostId, name = "Ana", isHost = true), removed = true)
        write(PlayerRecord(id = "p-b", name = "Ben"), removed = true)
        assertEquals(listOf(PlayerRecord.host(farmId)), players())
    }

    @Test
    fun testAFarmhandAloneStillReadsTheDerivedHostFirst() {
        val ben = PlayerRecord(id = "p-b", name = "Ben")
        write(ben)
        assertEquals(listOf(PlayerRecord.host(farmId), ben), players())
    }

    @Test
    fun testAnUnreadableRowIsSkippedAndMissingKeysTakeDefaults() {
        setText("p-bad", "not json")
        setText("p-min", "{}")
        setText("p-new", """{"name":"Dee","futureKey":7}""")
        // Beyond iOS's cases: a key of the wrong type is unreadable, as Swift's JSONDecoder refuses it.
        setText("p-num", """{"name":7}""")
        setText("p-arr", "[]")
        assertEquals(
                listOf(PlayerRecord.host(farmId), PlayerRecord(id = "p-min"), PlayerRecord(id = "p-new", name = "Dee")),
                players()
        )
    }

    @Test
    fun testTheRowTextIsSortedKeyJSONWithoutTheId() {
        assertEquals(
                """{"isHost":false,"name":"Ben","uniqueMultiplayerID":"42"}""",
                CoopRoster.encode(PlayerRecord(id = "p-1", name = "Ben", isHost = false, uniqueMultiplayerId = "42"))
        )
        assertEquals(
                PlayerRecord(id = "p-1", name = "Ben"),
                CoopRoster.decode("p-1", CoopRoster.encode(PlayerRecord(id = "p-1", name = "Ben")))
        )
        // LANES rule 10: a nil key is left out and `/` is escaped as Swift's JSONEncoder does.
        assertEquals("""{"isHost":true,"name":"A\/B \"C\" \\ \n"}""",
                CoopRoster.encode(PlayerRecord(id = hostId, name = "A/B \"C\" \\ \n", isHost = true)))
        assertEquals(PlayerRecord(id = hostId, name = "A/B \"C\" \\ \n", isHost = true),
                CoopRoster.decode(hostId, CoopRoster.encode(PlayerRecord(id = hostId, name = "A/B \"C\" \\ \n", isHost = true))))
    }

    /**
     * ASV-542 (LANES rule 10): every escaped character written as Swift's `JSONEncoder` with `.sortedKeys` writes it,
     * with and without the optional key. These exact strings passed against the hand-written escaper this ticket
     * deleted (bytes unchanged), and a row text already stored in those bytes still decodes.
     */
    @Test
    fun encode_writesIosBytes_forEveryEscapedCharacter() {
        val name = "A/B \"C\" \\ \n\r\t\b\u000C\u0001é"
        val withId = """{"isHost":true,"name":"A\/B \"C\" \\ \n\r\t\b\f\u0001é","uniqueMultiplayerID":"42"}"""
        val withoutId = """{"isHost":true,"name":"A\/B \"C\" \\ \n\r\t\b\f\u0001é"}"""
        val record = PlayerRecord(id = hostId, name = name, isHost = true, uniqueMultiplayerId = "42")
        assertEquals(withId, CoopRoster.encode(record))
        assertEquals(withoutId, CoopRoster.encode(record.copy(uniqueMultiplayerId = null)))
        assertEquals(
                """{"isHost":false,"name":"Ben\u001f"}""",
                CoopRoster.encode(PlayerRecord(id = "p-1", name = "Ben\u001F", isHost = false))
        )
        // Rows already stored in these bytes read back.
        assertEquals(record, CoopRoster.decode(hostId, withId))
        assertEquals(record.copy(uniqueMultiplayerId = null), CoopRoster.decode(hostId, withoutId))
    }

    /** iOS R52: the read looks at no more than `rowLimit` rows, and stays fast at many times that. */
    @Test
    fun testTheReadIsBoundedByTheRowLimit() {
        for (index in 0 until CoopRoster.ROW_LIMIT * 10) {
            write(PlayerRecord(id = "p-%05d".format(index), name = "P$index"))
        }
        val start = System.nanoTime()
        val players = players()
        assertTrue((System.nanoTime() - start) / 1e9 < 2)
        assertEquals("the derived host plus at most rowLimit rows", CoopRoster.ROW_LIMIT + 1, players.size)
        assertEquals("p-%05d".format(CoopRoster.ROW_LIMIT - 1), players.last().id)
    }

    /** 100 tombstones and 100 unreadable rows sort before three live farmhands: all three still read. */
    @Test
    fun testTombstonesAndUnreadableRowsNeverUseUpTheCap() {
        for (index in 0 until 100) {
            write(PlayerRecord(id = "a-%03d".format(index), name = "Gone"), removed = true)
            setText("b-%03d".format(index), "not json")
        }
        val live = listOf("c-1", "c-2", "c-3").map { PlayerRecord(id = it, name = it) }
        live.forEach { write(it) }
        assertEquals(listOf(PlayerRecord.host(farmId)) + live, players())
    }

    /** The stored host row (its name) reads even when rowLimit × 2 farmhands' ids sort before `host-…`. */
    @Test
    fun testTheStoredHostRowIsNeverDroppedByTheCap() {
        for (index in 0 until CoopRoster.ROW_LIMIT * 2) {
            write(PlayerRecord(id = "a-%04d".format(index)))
        }
        val host = PlayerRecord(id = hostId, name = "Ana", isHost = true)
        write(host)
        val players = players()
        assertEquals(host, players.first())
        assertEquals(CoopRoster.ROW_LIMIT + 1, players.size)
        assertEquals(1, players.count { it.isHost })
    }

    /** A row under the host id that claims not to be the host still reads as the one host, never a second player. */
    @Test
    fun testARowUnderTheHostIDReadsAsTheHost() {
        write(PlayerRecord(id = hostId, name = "Ana", isHost = false))
        assertEquals(listOf(PlayerRecord(id = hostId, name = "Ana", isHost = true)), players())
    }

    /** iOS R52: the scan stops at `scanLimit` rows, quickly, however many tombstones there are. */
    @Test
    fun testTheScanIsBoundedEvenWhenEveryRowIsATombstone() {
        for (index in 0 until CoopRoster.SCAN_LIMIT + 50) {
            write(PlayerRecord(id = "a-%05d".format(index)), removed = true)
        }
        write(PlayerRecord(id = "z-live"))
        val start = System.nanoTime()
        val players = players()
        assertTrue((System.nanoTime() - start) / 1e9 < 5)
        assertEquals("past the scan bound: not read, never a hang", listOf(PlayerRecord.host(farmId)), players)
    }

    // Write checks: one host, never a farmhand under the host id

    @Test
    fun testTheWriteCheckForbidsASecondHostAndAFarmhandUnderTheHostID() {
        fun check(record: PlayerRecord) = CoopRoster.checkAdd(record, farmId, rows)
        assertEquals(CoopRoster.WriteError.FARMHAND_USES_HOST_ID, check(PlayerRecord(id = hostId, name = "Ben")))
        assertEquals(CoopRoster.WriteError.SECOND_HOST, check(PlayerRecord(id = "p-x", name = "Ana", isHost = true)))
        assertEquals(CoopRoster.WriteError.EMPTY_ID, check(PlayerRecord(id = "")))
        assertNull("the derived host may be named", check(PlayerRecord(id = hostId, name = "Ana", isHost = true)))
        write(PlayerRecord(id = hostId, name = "Ana", isHost = true))
        assertEquals("a host row is renamed",
                CoopRoster.WriteError.DUPLICATE_ID, check(PlayerRecord(id = hostId, name = "Ana", isHost = true)))
        assertNull(check(PlayerRecord(id = "p-b", name = "Ben")))
        write(PlayerRecord(id = "p-b", name = "Ben"))
        assertEquals(CoopRoster.WriteError.DUPLICATE_ID, check(PlayerRecord(id = "p-b", name = "Ben")))
        write(PlayerRecord(id = "p-c", name = "Cy"), removed = true)
        assertEquals("ids are never reused",
                CoopRoster.WriteError.REMOVED_ID, check(PlayerRecord(id = "p-c", name = "Cy")))
    }

    @Test
    fun testTheWriteCheckRefusesPastTheRowLimit() {
        for (index in 0 until CoopRoster.ROW_LIMIT) {
            write(PlayerRecord(id = "p-%03d".format(index)))
        }
        assertEquals(CoopRoster.WriteError.FULL, CoopRoster.checkAdd(PlayerRecord(id = "p-new"), farmId, rows))
    }

    // A farmhand's column rows (iOS's columns are Android's tracker domains, ASV-008)

    @Test
    fun testAFarmhandsColumnRowsArePerPlayerUnderTheColumnNames() {
        val columns = listOf(TrackerDomains.FISH, TrackerDomains.COOKED_DISHES, TrackerDomains.VILLAGER_EVENT_IDS)
        assertEquals(listOf("fish", "eventIds", "villagerEventIds"), columns)
        for (column in columns) {
            assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(column))
            assertEquals("a farmhand's rows are stored under its id", "p-b", ProgressScope.storedPlayerId(column, "p-b"))
        }
        assertEquals(ProgressScope.SHARED, ProgressScope.of(TrackerDomains.COOP_PLAYER))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of("friendshipHearts"))
    }

    // Active player (device-local)

    @Test
    fun testTheActivePlayerIsDeviceLocalAndFallsBackToTheHost() {
        val preference = ActivePlayerPreference(preferences)
        val host = PlayerRecord.host(farmId)
        val ben = PlayerRecord(id = "p-b", name = "Ben")
        assertEquals("persisted key: never change it", "coop.activePlayerId.42", ActivePlayerPreference.key(farmId))

        assertEquals("unset → host", host.id, preference.activePlayerId(farmId, listOf(host, ben)))
        preference.set(farmId, ben.id)
        assertEquals("p-b", preferences.getString(ActivePlayerPreference.key(farmId), null))
        assertEquals("p-b", preference.activePlayerId(farmId, listOf(host, ben)))
        assertEquals("a removed player → host", host.id, preference.activePlayerId(farmId, listOf(host)))
        val otherFarm = 7L
        assertEquals("another farm has its own key", PlayerRecord.hostId(otherFarm),
                preference.activePlayerId(otherFarm, listOf(PlayerRecord.host(otherFarm), ben)))
        preference.set(farmId, null)
        assertNull(preferences.getString(ActivePlayerPreference.key(farmId), null))
        assertEquals(host.id, preference.activePlayerId(farmId, listOf(host, ben)))
    }

    // Scope basics

    /**
     * The farm's own columns are the game's per-player lists, stored on the Farmer (`player/fishCaught`,
     * `player/recipesCooked`, `player/eventsSeen`); Android keeps them as these tracker domains (ASV-008).
     */
    @Test
    fun testTheFarmProgressColumnsArePerPlayer() {
        val columns = listOf(TrackerDomains.FISH, TrackerDomains.COOKED_DISHES, TrackerDomains.VILLAGER_EVENT_IDS)
        assertEquals(listOf(ProgressScope.PER_PLAYER, ProgressScope.PER_PLAYER, ProgressScope.PER_PLAYER),
                columns.map { ProgressScope.of(it) })
        assertTrue(columns.all { ProgressScope.isClassified(it) })
    }

    @Test
    fun testAnUnclassifiedDomainReadsSharedAndSaysSo() {
        assertEquals("kept in the host's storage", ProgressScope.SHARED, ProgressScope.of("notADomain"))
        assertFalse(ProgressScope.isClassified("notADomain"))
        assertTrue(ProgressScope.isClassified(TrackerDomains.COOP_PLAYER))
        assertEquals("the roster is farm data", ProgressScope.SHARED, ProgressScope.of("coopPlayer"))
        assertEquals("coopPlayer", CoopRoster.DOMAIN)
        assertTrue(CoopRoster.isTombstoneDomain("coopPlayer"))
        assertFalse(CoopRoster.isTombstoneDomain(TrackerDomains.FISH))
    }

    // Android: the read over FarmStore's shared rows

    /**
     * The roster is the farm's `coopPlayer` rows as `FarmStore.progress` reads them: shared, so a row written while a
     * farmhand is viewing lands under `playerId = ""` and reads for everyone; the stored text is iOS's bytes.
     */
    @Test
    fun theRosterReadsFromTheFarmStoresSharedRows() = runBlocking {
        val db = room.db
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
        val farm = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
        val host = PlayerRecord(id = PlayerRecord.hostId(farm), name = "Ana", isHost = true)
        val ben = PlayerRecord(id = "player-B", name = "Ben", uniqueMultiplayerId = "9")
        store.setText(farm, CoopRoster.DOMAIN, host.id, CoopRoster.encode(host))
        store.setText(farm, CoopRoster.DOMAIN, ben.id, CoopRoster.encode(ben), playerId = ben.id)
        store.setText(farm, CoopRoster.DOMAIN, "player-C", CoopRoster.encode(PlayerRecord(id = "player-C")))
        store.setCompleted(farm, CoopRoster.DOMAIN, "player-C", true)

        val stored = db.getTrackerProgressDao().allRows(farm)
        assertTrue("shared: every row under the host's playerId", stored.all { it.playerId == ProgressScope.HOST })
        assertEquals("""{"isHost":false,"name":"Ben","uniqueMultiplayerID":"9"}""",
                stored.single { it.entityId == ben.id }.textValue)
        val rows = store.progress(farm, CoopRoster.DOMAIN, playerId = ben.id).first()
        assertEquals(listOf(host, ben), CoopRoster.players(farm, rows))
    }
}
