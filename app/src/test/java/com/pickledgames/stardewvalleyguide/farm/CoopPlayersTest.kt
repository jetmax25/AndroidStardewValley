package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.saveimport.FarmImportDiff
import com.pickledgames.stardewvalleyguide.saveimport.FarmhandImport
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportApplier
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ASV-405: [CoopPlayers], the co-op players service: iOS `CoopSwitcherStorageTests.swift` (`testRemovingTheViewedPlayer…`,
 * `testAddingTheViewedPlayerHere…`) ported by name, the service's own rules (`InMemoryCoopPlayerService`), the store's
 * one-way tombstone (iOS `CoopRosterTests.swift` `testNoWriteOrDailyResetClearsATombstone`, moved from ASV-404) and the
 * three races of LANES rule 2.
 *
 * The race tests open their own database (a query callback gates the interleaving) and give every racing [FarmStore] a
 * thread pool of its own as `io`, never [RoomTestDb.io], which is one thread and would queue the second writer behind
 * the first. Each racer is its own [FarmStore] and [CoopPlayers] (two screens on two tabs), so only the process-wide
 * lock ([CoopPlayers.lockFor]) can order them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CoopPlayersTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("coop-players-test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }
    private val preference = ActivePlayerPreference(preferences)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, preference, room.scope())
    private val farm = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val hostId = PlayerRecord.hostId(farm)

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    // iOS CoopSwitcherStorageTests

    /** A roster write never leaves a stale viewed player: removing the viewed player here reads the host at once. */
    @Test
    fun testRemovingTheViewedPlayerReadsTheHostAtOnce() = runBlocking<Unit> {
        val viewed = coop.viewedPlayer()
        val ben = coop.addPlayer(farm, "Ben")
        store.setValue(farm, HEARTS, "abigail", 6, ProgressScope.HOST)
        store.setValue(farm, HEARTS, "abigail", 2, ben.id)
        assertTrue(coop.setViewedPlayer(farm, ben.id))
        withTimeout(5_000) { viewed.first { it == ben.id } }
        assertEquals("warm: Ben", 2, hearts(coop.viewedPlayerId(farm)))

        coop.removePlayer(farm, ben.id)

        assertEquals("the host, not a stale Ben", ProgressScope.HOST, viewed.value)
        assertEquals(6, hearts(coop.viewedPlayerId(farm)))
        assertNull(preference.storedPlayerId(farm))
    }

    /** The viewed player is stored before their row exists here (read as the host), then added here: read at once. */
    @Test
    fun testAddingTheViewedPlayerHereIsReadAtOnce() = runBlocking<Unit> {
        // ASV-631: this service's writes and roster reads run on the calling thread, so Room's thread can be held
        // across the add. Then only the add's own publish can bring the player in: the rows' re-query cannot run.
        val direct = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
        val coop = CoopPlayers(direct, preference, room.scope())
        val id = "player-added-here"
        val viewed = coop.viewedPlayer()
        // The flow reads the farm on Room's thread before it listens for roster writes. Viewing Ben and then the host
        // again, each awaited, proves it is listening before the add.
        val ben = coop.addPlayer(farm, "Ben")
        assertTrue(coop.setViewedPlayer(farm, ben.id))
        withTimeout(5_000) { viewed.first { it == ben.id } }
        assertTrue(coop.setViewedPlayer(farm, hostId))
        withTimeout(5_000) { viewed.first { it == ProgressScope.HOST } }
        preference.set(farm, id)
        store.setValue(farm, HEARTS, "abigail", 6, ProgressScope.HOST)
        assertEquals("not on the roster yet: the host", 6, hearts(coop.viewedPlayerId(farm)))
        assertEquals(ProgressScope.HOST, viewed.value)

        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        room.io.dispatch(EmptyCoroutineContext, Runnable { held.countDown(); release.await(10, TimeUnit.SECONDS) })
        try {
            assertTrue("Room's thread was not held", held.await(5, TimeUnit.SECONDS))
            coop.addPlayer(farm, PlayerRecord(id = id, name = "Dana"))
            assertEquals("Dana, not a stale host", id, viewed.value)
        } finally {
            release.countDown()
        }
        store.setValue(farm, HEARTS, "abigail", 1, coop.viewedPlayerId(farm))

        assertEquals(1, hearts(coop.viewedPlayerId(farm)))
        assertEquals(6, hearts(ProgressScope.HOST))
    }

    // The shell's viewed player (review of #214, note 1)

    /**
     * A re-created shell (a rotation re-creates `ShellActivity`) builds a new service and seeds its viewed player from
     * the read before its first frame ([CoopPlayers.currentViewed]): the farmhand at once, never a host placeholder.
     * Without the seed the flow starts as the host and waits for two Room reads.
     */
    @Test
    fun aRecreatedShellReadsTheViewedFarmhandAtOnce() = runBlocking<Unit> {
        val ben = coop.addPlayer(farm, "Ben")
        assertTrue(coop.setViewedPlayer(farm, ben.id))

        val recreated = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val seed = recreated.currentViewed()
        assertEquals(CoopPlayers.Viewed(farm, ben.id), seed)
        val viewed = recreated.viewedPlayer(seed)

        assertEquals("the farmhand from the first frame", ben.id, viewed.value)
        assertTrue("one flow per service", viewed === recreated.viewedPlayer())
        assertEquals(ben.id, withTimeout(5_000) { viewed.first { it == ben.id } })
    }

    /** After a farm switch the shell's viewed player is never the previous farm's player, then the new farm's. */
    @Test
    fun aFarmSwitchNeverCarriesThePreviousFarmsPlayer() = runBlocking<Unit> {
        val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
        val ben = coop.addPlayer(farm, "Ben")
        assertTrue(coop.setViewedPlayer(farm, ben.id))
        val cy = coop.addPlayer(farmB, "Cy")
        assertTrue(coop.setViewedPlayer(farmB, cy.id))
        val viewed = coop.viewedPlayer()
        withTimeout(5_000) { viewed.first { it == ben.id } }

        store.selectFarm(farmB)
        shadowOf(Looper.getMainLooper()).idle() // the preference listener FarmStore.currentFarm follows

        assertTrue("not farm A's Ben: ${viewed.value}", viewed.value != ben.id)
        withTimeout(5_000) { viewed.first { it == cy.id } }
    }

    // The service's rules

    @Test
    fun renamingKeepsTheIdAndTrimsTheName() = runBlocking<Unit> {
        val ben = coop.addPlayer(farm, "  Ben \n")
        assertEquals("Ben", ben.name)
        assertTrue(ben.id.startsWith("player-"))
        assertEquals("an upper-case UUID", ben.id.removePrefix("player-").uppercase(), ben.id.removePrefix("player-"))

        coop.renamePlayer(farm, ben.id, " Benjamin ")

        assertEquals(listOf(hostId, ben.id), coop.players(farm).first().map { it.id })
        assertEquals("Benjamin", coop.players(farm).first()[1].name)
        assertEquals(
                "{\"isHost\":false,\"name\":\"Benjamin\"}",
                store.slots(farm, CoopRoster.DOMAIN, ben.id).textValue
        )
        refused(CoopRoster.WriteError.UNKNOWN_ID) { coop.renamePlayer(farm, "player-nobody", "X") }
    }

    /**
     * ASV-532 (BACKLOG 13.1.6; iOS `SDTrackerProgressService.farmhandID()` `.active`, no iOS test): a farm whose only
     * host row is stored off the derived id is viewed as the host, so it reads and writes the host's rows (`""`).
     */
    @Test
    fun aHostRowOffTheDerivedId_isViewedAsTheHost() = runBlocking<Unit> {
        // checkAdd refuses an isHost record off the derived id, so the row is written past the service.
        store.setText(farm, CoopRoster.DOMAIN, "host-x", CoopRoster.encode(PlayerRecord(id = "host-x", name = "Ana", isHost = true)))
        coop.addPlayer(farm, "Ben")
        assertEquals("host-x", coop.players(farm).first().first().id)

        assertEquals(ProgressScope.HOST, coop.viewedPlayerId(farm))
        assertEquals(ProgressScope.HOST, coop.viewedPlayer(farm).first())
    }

    /**
     * ASV-532 (BACKLOG 13.1.6; iOS `SDCoopPlayerService.renamePlayer`, no iOS test): a second `isHost` row is refused
     * with `SECOND_HOST` and its row is not written; the derived host is still renamed.
     */
    @Test
    fun renamingASecondHostRow_isRefusedAndWritesNothing() = runBlocking<Unit> {
        coop.renamePlayer(farm, hostId, "Ana")
        val second = CoopRoster.encode(PlayerRecord(id = "host-x", name = "Old", isHost = true))
        store.setText(farm, CoopRoster.DOMAIN, "host-x", second)
        assertTrue("host-x is on the roster", coop.players(farm).first().any { it.id == "host-x" })

        refused(CoopRoster.WriteError.SECOND_HOST) { coop.renamePlayer(farm, "host-x", "Mira") }

        assertEquals(second, store.slots(farm, CoopRoster.DOMAIN, "host-x").textValue)
        coop.renamePlayer(farm, hostId, "Mira")
        assertEquals("Mira", coop.players(farm).first().first { it.id == hostId }.name)
    }

    @Test
    fun theHostCannotBeRemoved() = runBlocking<Unit> {
        coop.addPlayer(farm, "Ben")
        refused(CoopRoster.WriteError.REMOVING_HOST) { coop.removePlayer(farm, hostId) }
        coop.renamePlayer(farm, hostId, "Ana")
        refused(CoopRoster.WriteError.REMOVING_HOST) { coop.removePlayer(farm, hostId) }
        refused(CoopRoster.WriteError.UNKNOWN_ID) { coop.removePlayer(farm, "player-nobody") }
        assertNull("the store refuses the host too", store.deletePlayerRows(farm, hostId))
        assertNull(store.deletePlayerRows(farm, ProgressScope.HOST))
        assertEquals(listOf("Ana", "Ben"), coop.players(farm).first().map { it.name })
    }

    @Test
    fun playerCountFollowsAThirdPlayerAndARemoveBackToOne() = runBlocking<Unit> {
        store.updateContext(farm) { it.copy(playerCount = 4) }
        coop.renamePlayer(farm, hostId, "Ana")
        assertEquals("a single-player farm keeps its stepper", 4, playerCount())

        val ben = coop.addPlayer(farm, "Ben")
        assertEquals(2, playerCount())
        val cy = coop.addPlayer(farm, "Cy")
        assertEquals("a third player", 3, playerCount())
        coop.removePlayer(farm, cy.id)
        assertEquals(2, playerCount())
        coop.removePlayer(farm, ben.id)
        assertEquals("back to one", 1, playerCount())
    }

    @Test
    fun theViewedPlayerOfFarmAIsNotFarmBs() = runBlocking<Unit> {
        val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
        val ben = coop.addPlayer(farm, "Ben")
        assertTrue(coop.setViewedPlayer(farm, ben.id))

        assertEquals(ben.id, coop.viewedPlayerId(farm))
        assertEquals(ProgressScope.HOST, coop.viewedPlayerId(farmB))
        assertEquals(ProgressScope.HOST, coop.viewedPlayer(farmB).first())
        assertFalse("not on B's roster: refused, nothing changes", coop.setViewedPlayer(farmB, ben.id))
        assertNull(preference.storedPlayerId(farmB))

        // The shell's flow follows the current farm.
        val viewed = coop.viewedPlayer()
        withTimeout(5_000) { viewed.first { it == ben.id } }
        store.selectFarm(farmB)
        shadowOf(Looper.getMainLooper()).idle() // the preference listener FarmStore.currentFarm follows
        withTimeout(5_000) { viewed.first { it == ProgressScope.HOST } }
    }

    @Test
    fun aRefusedSwitchChangesNothingAndTheHostIsStoredAsNoPreference() = runBlocking<Unit> {
        val ben = coop.addPlayer(farm, "Ben")
        assertTrue(coop.setViewedPlayer(farm, ben.id))
        assertFalse(coop.setViewedPlayer(farm, "player-gone"))
        assertEquals(ben.id, preference.storedPlayerId(farm))
        assertTrue(coop.setViewedPlayer(farm, hostId))
        assertNull(preference.storedPlayerId(farm))
    }

    @Test
    fun anyPlayerHasCompletedIsTrueWhenOnlyAFarmhandDidIt() = runBlocking<Unit> {
        assertFalse(coop.anyPlayerHasCompleted(farm, SHIPPED, "24"))
        val ben = coop.addPlayer(farm, "Ben")
        store.setCompleted(farm, SHIPPED, "24", true, ben.id)

        assertFalse("the host has not", store.slots(farm, SHIPPED, "24", ProgressScope.HOST).completed)
        assertTrue(coop.anyPlayerHasCompleted(farm, SHIPPED, "24"))
        assertFalse(coop.anyPlayerHasCompleted(farm, SHIPPED, "16"))

        // A single-player farm reads the viewed store (an unknown viewed player reads as the host).
        val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
        preference.set(farmB, "player-ghost")
        store.setCompleted(farmB, SHIPPED, "24", true, ProgressScope.HOST)
        assertTrue(coop.anyPlayerHasCompleted(farmB, SHIPPED, "24"))
    }

    /**
     * iOS `CoopRosterTests.swift` `testNoWriteOrDailyResetClearsATombstone`: the store's write path keeps a removed
     * player's roster row completed whatever a write asks. Without the guard in `FarmStore.write`, `setCompleted(false)`
     * brings Ben back.
     */
    @Test
    fun testNoWriteOrDailyResetClearsATombstone() = runBlocking<Unit> {
        val ben = coop.addPlayer(farm, "Ben")
        coop.removePlayer(farm, ben.id)
        val attempts: List<Pair<String, suspend () -> Unit>> = listOf(
                "setCompleted(false)" to { store.setCompleted(farm, CoopRoster.DOMAIN, ben.id, false) },
                "toggleCompleted" to { store.toggleCompleted(farm, CoopRoster.DOMAIN, ben.id) },
                "toggleCompletedIf" to { store.toggleCompletedIf(farm, CoopRoster.DOMAIN, ben.id) { true } },
                "setText(null)" to { store.setText(farm, CoopRoster.DOMAIN, ben.id, null) },
                "setValue(null)" to { store.setValue(farm, CoopRoster.DOMAIN, ben.id, null) },
                "advanceDay" to { store.advanceDay(farm) }
        )
        for ((name, attempt) in attempts) {
            attempt()
            assertTrue("still removed after $name", store.slots(farm, CoopRoster.DOMAIN, ben.id).completed)
            assertEquals("after $name", listOf(hostId), coop.players(farm).first().map { it.id })
        }
        refused(CoopRoster.WriteError.REMOVED_ID) { coop.addPlayer(farm, ben.copy(name = "Ben again")) }
    }

    // Races (LANES rule 2)

    /**
     * A roster add and Farm Settings' day step at once: both the new day and the new `playerCount` are stored. The add
     * writes the count through `FarmStore.updateContext(farmId) { ctx -> … }`, reading the roster inside the farm-row
     * transaction, so it decides from the day step's row.
     *
     * The gate: the add's first statement after it read the farm row is held until the day step has finished (or 1 s);
     * the day step starts only once the add has reached that point. Correct, the add holds the farm-row transaction
     * there, so the day step waits for it and then reads the new count. A service that read the context before its
     * roster write and stored that whole context afterwards reads day 1, lets the day step store day 2, then stores
     * day 1 back: `day` reads 1, not 2.
     */
    @Test
    fun aRosterAddRacingAFarmSettingsDayStep_keepsBoth() {
        val dayThread = "day-io"
        val armed = AtomicBoolean(false)
        val addReadTheFarm = AtomicBoolean(false)
        val held = AtomicBoolean(false)
        val addAtGate = CountDownLatch(1)
        val dayDone = CountDownLatch(1)
        race(onQuery = { sql ->
            val onDay = Thread.currentThread().name.startsWith(dayThread)
            when {
                !armed.get() || onDay -> Unit
                sql.startsWith(FARM_ROW_READ) -> addReadTheFarm.set(true)
                sql.startsWith(ROSTER_READ) && addReadTheFarm.get() && held.compareAndSet(false, true) -> {
                    addAtGate.countDown()
                    dayDone.await(1, TimeUnit.SECONDS)
                }
            }
        }) { racing ->
            val farmId = racing.db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val adder = racing.coop("add-io")
            val dayStore = racing.store(dayThread)
            runBlocking { adder.addPlayer(farmId, "Ben") }
            armed.set(true)

            val add = racing.pool.submit { runBlocking { adder.addPlayer(farmId, "Cy") } }
            assertTrue("the add reached the gate", addAtGate.await(10, TimeUnit.SECONDS))
            runBlocking { dayStore.updateContext(farmId) { it.copy(day = it.day + 1) } }
            dayDone.countDown()
            add.get(10, TimeUnit.SECONDS)

            val stored = FarmContext.of(racing.db.getFarmDao().farmById(farmId)!!)
            assertEquals("the day step", 2, stored.day)
            assertEquals("the third player", 3, stored.playerCount)
        }
    }

    /**
     * Two adds at once, one place left under [CoopRoster.ROW_LIMIT]: one is stored, the other refused as full. The gate
     * holds each roster read until both adds have read (or 1 s). Under the lock the second add reads after the first
     * wrote; without it both read 63 farmhands, both pass `checkAdd` and the roster ends with 65.
     */
    @Test
    fun twoConcurrentAddsPastTheLimitAddOnlyUpToIt() {
        val armed = AtomicBoolean(false)
        val reads = CountDownLatch(2)
        race(onQuery = { sql ->
            if (armed.get() && sql.startsWith(ROSTER_READ) && reads.count > 0) {
                reads.countDown()
                reads.await(1, TimeUnit.SECONDS)
            }
        }) { racing ->
            val farmId = racing.db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val one = racing.coop("one-io")
            val two = racing.coop("two-io")
            runBlocking { repeat(CoopRoster.ROW_LIMIT - 1) { one.addPlayer(farmId, PlayerRecord("player-$it")) } }
            armed.set(true)

            val start = CountDownLatch(1)
            val calls = listOf(one, two).map { coop ->
                racing.pool.submit<CoopRoster.WriteError?> {
                    start.await()
                    try {
                        runBlocking { coop.addPlayer(farmId, "Late") }
                        null
                    } catch (e: CoopWriteException) {
                        e.error
                    }
                }
            }
            start.countDown()
            val results = calls.map { it.get(10, TimeUnit.SECONDS) }

            assertEquals(listOf(null, CoopRoster.WriteError.FULL), results.sortedBy { it?.ordinal ?: -1 })
            val players = runBlocking { one.players(farmId).first() }
            assertEquals(CoopRoster.ROW_LIMIT + 1, players.size)
            assertEquals(1, players.count { it.name == "Late" })
            assertEquals(CoopPlayerCount.GAME_LIMIT, FarmContext.of(racing.db.getFarmDao().farmById(farmId)!!).playerCount)
        }
    }

    /**
     * A remove and a rename of the same player at once: the tombstone is the row's last write, the roster reads the host
     * alone, and a rename that returned was stored before the removal. Each racer's store stamps its own clock (the
     * remove 1 000, the rename 2 000), so `updatedAt` names the row's last writer.
     *
     * The gate: each roster read is held until both have read (or 1 s); then the rename's write is held until the
     * remove has returned (or 1 s). Under the lock the rename either went first or reads Ben gone and is refused.
     * Without it both read Ben live, the remove tombstones the row, and the rename then writes the removed player's row
     * (`updatedAt` 2 000) and returns as if it had renamed a live player.
     */
    @Test
    fun aRemoveRacingARenameLeavesTheTombstone() {
        val armed = AtomicBoolean(false)
        val reads = CountDownLatch(2)
        val renameWriteHeld = AtomicBoolean(false)
        val removed = CountDownLatch(1)
        race(onQuery = { sql ->
            if (armed.get()) {
                if (sql.startsWith(ROSTER_READ) && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                } else if (sql.startsWith("BEGIN") && Thread.currentThread().name.startsWith("rename-io") &&
                        renameWriteHeld.compareAndSet(false, true)) {
                    removed.await(1, TimeUnit.SECONDS)
                }
            }
        }) { racing ->
            val farmId = racing.db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val remover = racing.coop("remove-io", clock = { REMOVE_CLOCK })
            val renamer = racing.coop("rename-io", clock = { RENAME_CLOCK })
            val ben = runBlocking { remover.addPlayer(farmId, "Ben") }
            armed.set(true)

            val start = CountDownLatch(1)
            val remove = racing.pool.submit {
                start.await()
                runBlocking { remover.removePlayer(farmId, ben.id) }
                removed.countDown()
            }
            val rename = racing.pool.submit<CoopRoster.WriteError?> {
                start.await()
                try {
                    runBlocking { renamer.renamePlayer(farmId, ben.id, "Benjamin") }
                    null
                } catch (e: CoopWriteException) {
                    e.error
                }
            }
            start.countDown()
            remove.get(10, TimeUnit.SECONDS)
            val renameResult = rename.get(10, TimeUnit.SECONDS)

            val row = racing.db.getTrackerProgressDao().find(farmId, CoopRoster.DOMAIN, ben.id, ProgressScope.HOST)!!
            assertTrue("the tombstone", row.completed)
            assertEquals("the tombstone is the row's last write", REMOVE_CLOCK, row.updatedAt)
            if (renameResult == null) assertTrue(row.textValue!!.contains("Benjamin"))
            else assertEquals(CoopRoster.WriteError.UNKNOWN_ID, renameResult)
            assertEquals(listOf(PlayerRecord.hostId(farmId)), runBlocking { renamer.players(farmId).first() }.map { it.id })
        }
    }

    /**
     * ASV-549 (BACKLOG 14.1.4): an Add Player racing a save import never leaves more than [CoopRoster.ROW_LIMIT] live
     * farmhands. The import adds its farmhands inside its own transaction without the roster lock
     * ([SaveImportApplier.apply], its block cannot suspend), so only Room's transaction can order the two.
     *
     * The roster holds `ROW_LIMIT - 1` farmhands. The import (a store on [Dispatchers.IO], never [RoomTestDb.io]) adds
     * one more and is held at [SaveImportApplier.PLAYER_COUNT_CHECKPOINT], its transaction open. Add Player is started
     * on a second real thread (its store's `add-io` pool); once it has sent its first statement and is still running
     * after [WAIT_MS], the gate is released. The database is a WAL file, so a read outside a transaction is not queued
     * behind the import's. The add's read, check and write are one transaction: it waits for the import's commit, reads
     * `ROW_LIMIT` farmhands and is refused [CoopRoster.WriteError.FULL]. With the old check outside the transaction
     * (`rosterWrite`: `store.rows`, `checkAdd`, `store.setText`) it reads `ROW_LIMIT - 1` from the last commit, passes,
     * waits for the import only at its write and stores a farmhand past the limit: `ROW_LIMIT + 1` live rows. Counted
     * from the rows, since [CoopRoster.players] reads at most `ROW_LIMIT + 1` players.
     */
    @Test
    fun anAddPlayerRacingAnImport_neverPassesTheRowLimit() {
        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        val addBegun = CountDownLatch(1)
        race(onQuery = {
            if (held.count == 0L && Thread.currentThread().name.startsWith(ADD_THREAD)) addBegun.countDown()
        }, walFile = "asv549-add-import-race.db") { racing ->
            val farmId = racing.db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val adder = racing.coop(ADD_THREAD)
            runBlocking { repeat(CoopRoster.ROW_LIMIT - 1) { adder.addPlayer(farmId, PlayerRecord("player-$it")) } }
            val importStore = FarmStore(racing.db.getFarmDao(), racing.db.getTrackerProgressDao(), preferences, Dispatchers.IO)
            importStore.importHooks = object : ImportHooks {
                override fun checkpoint(point: String) {
                    if (point != SaveImportApplier.PLAYER_COUNT_CHECKPOINT) return
                    held.countDown()
                    release.await(GATE_SECONDS, TimeUnit.SECONDS)
                }
            }
            val applier = SaveImportApplier(importStore, GuideDataTestFiles.guideData())
            val farmhand = FarmhandImport("Ann", ANN_UMID, FarmhandImport.Status.New, FarmImportDiff())
            try {
                val import = racing.pool.submit {
                    runBlocking { applier.apply(FarmImportDiff(), emptySet(), farmId, "-1", listOf(farmhand)) }
                }
                assertTrue("the import reached its checkpoint", held.await(MAPPING_SECONDS, TimeUnit.SECONDS))
                val add = racing.pool.submit<CoopRoster.WriteError?> {
                    try {
                        runBlocking { adder.addPlayer(farmId, "Late") }
                        null
                    } catch (e: CoopWriteException) {
                        e.error
                    }
                }
                assertTrue("the add began", addBegun.await(GATE_SECONDS, TimeUnit.SECONDS))
                try {
                    add.get(WAIT_MS, TimeUnit.MILLISECONDS)
                    fail("the add finished while the import's transaction was open")
                } catch (e: TimeoutException) {
                    // Held behind the import, as expected.
                }
                release.countDown()
                import.get(GATE_SECONDS, TimeUnit.SECONDS)
                val added = add.get(GATE_SECONDS, TimeUnit.SECONDS)

                val hostId = PlayerRecord.hostId(farmId)
                val live = racing.db.getTrackerProgressDao().allRows(farmId)
                        .filter { it.domain == CoopRoster.DOMAIN && !it.completed && it.entityId != hostId }
                assertEquals("live farmhands", CoopRoster.ROW_LIMIT, live.size)
                assertEquals(CoopRoster.WriteError.FULL, added)
                assertTrue("the import's farmhand", live.any { it.entityId == PlayerRecord.farmhandId(ANN_UMID) })
            } finally {
                release.countDown()
                importStore.importHooks = null
            }
        }
    }

    // Helpers

    private suspend fun hearts(playerId: String): Int? = store.slots(farm, HEARTS, "abigail", playerId).intValue

    private fun playerCount(): Int = FarmContext.of(db.getFarmDao().farmById(farm)!!).playerCount

    private suspend fun refused(error: CoopRoster.WriteError, write: suspend () -> Unit) {
        try {
            write()
            fail("expected $error")
        } catch (e: CoopWriteException) {
            assertEquals(error, e.error)
        }
    }

    /**
     * A database of its own whose every statement passes [onQuery] first (on the thread that runs it): in memory (one
     * connection), or, given a [walFile] name, a WAL file, where a read outside a transaction is not queued behind
     * another thread's open transaction (ASV-549).
     */
    private class Racing(private val context: Context, onQuery: (String) -> Unit, private val walFile: String? = null) {
        val db: StardewDatabase = (
                if (walFile == null) Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
                else Room.databaseBuilder(context, StardewDatabase::class.java, walFile.also { context.deleteDatabase(it) })
                        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                )
                .allowMainThreadQueries()
                .setQueryCallback({ sql, _ -> onQuery(sql) }, Runnable::run)
                .build()
        val pool: ExecutorService = Executors.newFixedThreadPool(2)
        private val executors = Collections.synchronizedList(ArrayList<ExecutorService>())
        private val scopes = Collections.synchronizedList(ArrayList<CoroutineScope>())
        private val preferences = context.getSharedPreferences("coop-players-race", Context.MODE_PRIVATE)

        /** A store whose writes run on two threads named [threadName]-…, never [RoomTestDb.io]. */
        fun store(threadName: String, clock: () -> Long = System::currentTimeMillis): FarmStore {
            var n = 0
            val io = Executors.newFixedThreadPool(2) { task -> Thread(task, "$threadName-${n++}").apply { isDaemon = true } }
            executors += io
            return FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, io.asCoroutineDispatcher(), clock)
        }

        fun coop(threadName: String, clock: () -> Long = System::currentTimeMillis): CoopPlayers =
                CoopPlayers(store(threadName, clock), ActivePlayerPreference(preferences),
                        CoroutineScope(SupervisorJob() + Dispatchers.Unconfined).also { scopes += it })

        fun close() {
            scopes.forEach { it.cancel() }
            pool.shutdownNow()
            executors.forEach { it.shutdownNow() }
            db.close()
            walFile?.let { context.deleteDatabase(it) }
            preferences.edit().clear().commit()
        }
    }

    private fun race(onQuery: (String) -> Unit, walFile: String? = null, body: (Racing) -> Unit) {
        val racing = Racing(context, onQuery, walFile)
        try {
            body(racing)
        } finally {
            racing.close()
        }
    }

    private companion object {
        const val HEARTS = TrackerDomains.FRIENDSHIP_HEARTS
        const val SHIPPED = "shipped"

        /** `FarmDao.farmById`, the read inside `updateContextAtomically`. */
        const val FARM_ROW_READ = "SELECT * FROM Farm"

        /** `TrackerProgressDao.rowsOfDomainNow`, every roster read of the service. */
        const val ROSTER_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? ORDER BY"

        const val REMOVE_CLOCK = 1_000L
        const val RENAME_CLOCK = 2_000L

        /** ASV-549's race: the adder's store threads, the imported farmhand's id, and the bounded waits. */
        const val ADD_THREAD = "add-io"
        const val ANN_UMID = "5549"
        const val GATE_SECONDS = 10L
        const val MAPPING_SECONDS = 60L
        const val WAIT_MS = 500L
    }
}
