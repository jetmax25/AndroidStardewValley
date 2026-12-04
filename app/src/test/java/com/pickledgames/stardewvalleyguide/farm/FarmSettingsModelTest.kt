package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.guidedata.ContentPack
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.farm.FarmSettingsStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-403: [FarmSettingsModel], ported by name from iOS `FarmSettingsViewModelTests` and `FarmSettingsContentPackTests`
 * (`Packages/FarmCreationFeature/Tests/FarmCreationFeatureTests/FarmCreationFeatureTests.swift` at `034ccf35`), plus two
 * races (LANES rules 2 and 13). ASV-406: the Co-op section, iOS `FarmSettingsCoopTests` by name, and the add-limit race.
 *
 * iOS's stub service counts `update` calls; here a write is an `UPDATE Farm` statement, counted by a query callback on
 * a database the test opens itself ([writesDb]); its store's `io` is a two-thread pool, never [RoomTestDb.io]. The
 * ASV-406 tests collect the Co-op model's state on [writesDb] ([shown]), so [writesDb] keeps A15 the way [RoomTestDb]
 * does: Room's queries and transactions run on [roomThreads], a two-thread pool this test owns, and teardown cancels
 * [scope], idles the main looper, then shuts the pool down and waits for every query handed to it before the database
 * closes; a query handed after that is dropped ([roomExecutor]), never run against a closed database. The ASV-403
 * tests that read the model's state ([room]) collect it on [RoomTestDb.scope], over the rule's database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmSettingsModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("farm-settings-model-test", Context.MODE_PRIVATE)

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    // The writes database: every farm-row write counted, the farm-row reads gated in the race tests.

    private val writes = AtomicInteger(0)
    private var gate: CountDownLatch? = null
    private var rosterGate: CountDownLatch? = null

    /** Runs on every roster read, on the reading thread (the reload race's hold). */
    @Volatile private var onRosterRead: (() -> Unit)? = null
    private val roomThreads: ExecutorService = daemonPool(ROOM_THREAD)

    /** [roomThreads], dropping any task handed after teardown shut it down (the database is closed by then). */
    private val roomExecutor = Executor { task ->
        try {
            roomThreads.execute(task)
        } catch (_: RejectedExecutionException) {
            // Handed after teardown: nothing may run against the closed database.
        }
    }
    private val writesDb = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor(roomExecutor)
        .setTransactionExecutor(roomExecutor)
        .setQueryCallback({ sql, _ ->
            if (sql.startsWith(FARM_WRITE)) writes.incrementAndGet()
            val reads = gate
            if (reads != null && sql.startsWith(FARM_READ) && reads.count > 0) {
                reads.countDown()
                reads.await(1, TimeUnit.SECONDS)
            }
            if (sql.startsWith(ROSTER_READ)) onRosterRead?.invoke()
            val rosterReads = rosterGate
            if (rosterReads != null && sql.startsWith(ROSTER_READ) && rosterReads.count > 0) {
                rosterReads.countDown()
                rosterReads.await(1, TimeUnit.SECONDS)
            }
        }, Runnable::run)
        .build()
    private val pool = daemonPool("farm-settings-race")
    private val io = daemonPool("farm-settings-io")
    private val racerPools = ArrayList<ExecutorService>()
    private val store = FarmStore(writesDb.getFarmDao(), writesDb.getTrackerProgressDao(), preferences, io.asCoroutineDispatcher())
    private val farm = writesDb.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val model = FarmSettingsModel(store, { listOf(PACK, OTHER) }, scope)

    /**
     * A15 for [writesDb]: the collectors stop ([scope]), the main looper runs what they posted, the store pools and
     * Room's pool finish what they were handed (anything handed later is dropped), and only then the database closes.
     */
    @After
    fun close() {
        try {
            scope.cancel()
            shadowOf(Looper.getMainLooper()).idle()
            val pools = listOf(pool, io) + racerPools + roomThreads
            pools.forEach { it.shutdown() }
            val stuck = pools.filterNot { it.awaitTermination(DRAIN_SECONDS, TimeUnit.SECONDS) }
            // A pool still running is interrupted, and its threads are daemons, so it can never keep the test JVM alive.
            stuck.forEach { it.shutdownNow() }
            check(stuck.isEmpty()) { "${stuck.size} pool(s) still ran after $DRAIN_SECONDS s" }
        } finally {
            writesDb.close()
            preferences.edit().clear().commit()
            coopPreferences.edit().clear().commit()
        }
    }

    private fun stored(): FarmContext = FarmContext.of(writesDb.getFarmDao().farmById(farm)!!)

    private fun set(change: FarmSettingsChange) = runBlocking { model.set(change).join() }

    private fun setPack(id: String, on: Boolean) = runBlocking { model.setPack(id, on).join() }

    @Test
    fun testSeasonAndDaySaveThroughTheService() {
        set(FarmSettingsChange.SeasonChange(Season.WINTER))
        set(FarmSettingsChange.Day(28))

        assertEquals(2, writes.get())
        assertEquals(Season.WINTER, stored().season)
        assertEquals(28, stored().day)
    }

    @Test
    fun testStepperRangesMatchTheRules() {
        assertEquals(1..28, FarmSettingsModel.DAY_RANGE)
        assertEquals(1, FarmSettingsModel.YEAR_RANGE.first)
        assertEquals(99_999, FarmSettingsModel.YEAR_RANGE.last)
        assertEquals(1..8, FarmSettingsModel.PLAYER_COUNT_RANGE)
    }

    @Test
    fun testOutOfRangeValuesCannotBeSaved() {
        set(FarmSettingsChange.Day(0))
        set(FarmSettingsChange.Day(29))
        set(FarmSettingsChange.Year(0))
        set(FarmSettingsChange.PlayerCount(0))
        set(FarmSettingsChange.PlayerCount(9))

        assertEquals(28, stored().day)
        assertEquals(1, stored().year)
        assertEquals(8, stored().playerCount)
        // A step past either end is clamped the same way: the year stepper stops at 99,999.
        set(FarmSettingsChange.Year(99_999))
        set(FarmSettingsChange.YearStep(up = true))
        set(FarmSettingsChange.DayStep(up = true))
        assertEquals(99_999, stored().year)
        assertEquals(28, stored().day)
    }

    @Test
    fun testNoChangeSavesNothing() {
        set(FarmSettingsChange.Day(1))
        set(FarmSettingsChange.DayStep(up = false))
        set(FarmSettingsChange.SeasonChange(Season.SPRING))
        set(FarmSettingsChange.RouteChange(FarmRoute.COMMUNITY_CENTER))

        assertEquals(0, writes.get())
    }

    /** iOS `reload()` on appear: here the state follows the current farm, so a switch shows the other farm's date. */
    @Test
    fun testReloadPicksUpAnotherFarm() {
        val (roomStore, home) = roomFarm()
        val other = room.db.getFarmDao().insertFarm(Farm("Other", FarmType.Beach, season = Season.FALL.raw))
        val shown = FarmSettingsModel(roomStore, { emptyList() }, room.scope())
        assertEquals(Season.SPRING, firstState(shown) { it.farmId == home }.context.season)

        runBlocking { roomStore.selectFarm(other) }

        assertEquals(Season.FALL, firstState(shown) { it.farmId == other }.context.season)
    }

    @Test
    fun testAPackSwitchWritesTheFarmsSortedListAndClearsIt() {
        assertFalse(stored().enabledPacks.contains("test"))

        setPack("test", on = true)
        setPack("sve", on = true)
        setPack("test", on = true)
        assertEquals(listOf("sve", "test"), stored().enabledPacks)
        assertEquals("turning on a pack already on saves nothing", 2, writes.get())

        setPack("test", on = false)
        setPack("sve", on = false)
        assertEquals(emptyList<String>(), stored().enabledPacks)
    }

    /** Another farm's packs show after a switch: the screen reads the current farm's list. */
    @Test
    fun testReloadShowsAnotherFarmsPacks() {
        val (roomStore, home) = roomFarm()
        val other = room.db.getFarmDao().insertFarm(Farm("Other", FarmType.Standard, enabledPacks = listOf("test")))
        val shown = FarmSettingsModel(roomStore, { listOf(PACK) }, room.scope())
        assertFalse(firstState(shown) { it.farmId == home }.isPackOn("test"))

        runBlocking { roomStore.selectFarm(other) }
        val switched = firstState(shown) { it.farmId == other }
        assertTrue(switched.isPackOn("test"))
        assertEquals(listOf(PACK), switched.packs)

        runBlocking { roomStore.selectFarm(home) }
        assertFalse(firstState(shown) { it.farmId == home }.isPackOn("test"))
    }

    /** iOS `farmRows`: the Players stepper only while the roster has at most one player. */
    @Test
    fun theFarmRowsHideThePlayersStepperWithMoreThanOnePlayer() {
        val all = listOf(
            FarmSettingsRow.FARM_TYPE, FarmSettingsRow.ROUTE, FarmSettingsRow.REMIXED_BUNDLES,
            FarmSettingsRow.GINGER_ISLAND_UNLOCKED, FarmSettingsRow.PLAYER_COUNT,
        )
        assertEquals(all, FarmSettingsModel.farmRows(players = 1))
        assertEquals(all, FarmSettingsModel.farmRows(players = 0))
        assertEquals(all.dropLast(1), FarmSettingsModel.farmRows(players = 2))
    }

    // ASV-406: iOS FarmSettingsCoopTests (`FarmCreationFeatureTests/FarmSettingsCoopTests.swift` at `034ccf35`), by name.
    // The roster is the farm's `coopPlayer` rows in the writes database, written through [CoopPlayers] (the iOS test's
    // `InMemoryCoopPlayerService`); iOS's `service.updates` is [writes], each `UPDATE Farm` statement.

    private val coopPreferences = context.getSharedPreferences("farm-settings-coop-test", Context.MODE_PRIVATE)
    private val coop = CoopPlayers(store, ActivePlayerPreference(coopPreferences), scope)
    private val coopModel = FarmSettingsModel(store, { emptyList() }, scope, coop = coop)
    private val baseRows = listOf(
        FarmSettingsRow.FARM_TYPE, FarmSettingsRow.ROUTE, FarmSettingsRow.REMIXED_BUNDLES,
        FarmSettingsRow.GINGER_ISLAND_UNLOCKED,
    )

    /** The roster as stored now. */
    private fun roster(): List<PlayerRecord> = runBlocking { CoopRoster.players(farm, store.rows(farm, CoopRoster.DOMAIN)) }

    /**
     * [coopModel]'s state once it shows the roster and the farm as stored now (iOS reads `viewModel.players` after each
     * synchronous write; here the state follows the store). Collected on [scope], cancelled before the database closes.
     */
    private fun shown(model: FarmSettingsModel = coopModel): FarmSettingsState {
        scope.launch { model.state.collect {} }
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            val state = model.state.value
            val players = if (model === coopModel) roster() else emptyList()
            if (state != null && state.players == players && state.context == stored()) return state
            check(System.currentTimeMillis() < deadline) { "timed out; last state $state" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private fun join(job: kotlinx.coroutines.Job) = runBlocking { job.join() }

    /** An imported farmhand's row written straight into the roster (a save import or another device), not by hand. */
    private fun imported(umid: String, name: String) = runBlocking {
        val record = PlayerRecord(PlayerRecord.farmhandId(umid), name, uniqueMultiplayerId = umid)
        store.setText(farm, CoopRoster.DOMAIN, record.id, CoopRoster.encode(record))
    }

    /**
     * The role caption follows whether the host has a name, not what the name says: a host really called "Host" is
     * captioned, a blank one is not, a farmhand always is.
     */
    @Test
    fun testTheHostCaptionFollowsABlankNameNotTheWordHost() {
        val hostId = PlayerRecord.hostId(farm)
        val unnamed = PlayerRecord(hostId, "  ", isHost = true)
        val calledHost = PlayerRecord(hostId, PlayerRecord.UNNAMED_HOST_NAME, isHost = true)
        val mira = PlayerRecord(hostId, "Mira", isHost = true)
        val ben = PlayerRecord("player-ben", "Ben")
        assertNull(FarmSettingsStrings.role(unnamed))
        assertEquals(PlayerRecord.UNNAMED_HOST_NAME, FarmSettingsStrings.spoken(unnamed))
        assertNotNull("named \"Host\": still the host's caption", FarmSettingsStrings.role(calledHost))
        assertNotNull(FarmSettingsStrings.role(mira))
        assertNotNull(FarmSettingsStrings.role(ben))
        assertNotEquals("farmhand, not host", FarmSettingsStrings.role(ben), FarmSettingsStrings.role(mira))
        assertEquals("Ben, farmhand", FarmSettingsStrings.spoken(ben))
        assertEquals("Mira, host", FarmSettingsStrings.spoken(mira))
    }

    /** With two players, adding a third writes `playerCount == 3` and the stepper is not a row. */
    @Test
    fun testAddingAThirdPlayerWritesThreeAndHidesTheStepper() {
        runBlocking { coop.addPlayer(farm, "Ben") }
        join(coopModel.reload())
        assertEquals("reload applies the rule to the roster it finds", 2, stored().playerCount)
        writes.set(0)

        join(coopModel.addPlayer(" Ana "))

        val state = shown()
        assertEquals("the host first", "Host", state.players.first().displayName)
        assertEquals("trimmed; ids order the rest", listOf("Ana", "Ben"), state.players.drop(1).map { it.displayName }.sorted())
        assertEquals(3, stored().playerCount)
        assertEquals("one context write per roster change", 1, writes.get())
        assertEquals("no stepper with more than one player", baseRows, state.farmRows)
        assertFalse(state.farmRows.contains(FarmSettingsRow.PLAYER_COUNT))
    }

    /** Removing back to one player shows the stepper again, at 1. */
    @Test
    fun testRemovingBackToOnePlayerShowsTheStepperAtOne() {
        join(coopModel.addPlayer("Ben"))
        join(coopModel.addPlayer("Ana"))
        assertEquals(3, stored().playerCount)

        for (player in shown().players.filter { !it.isHost }) join(coopModel.removePlayer(player.id))

        val state = shown()
        assertEquals(1, state.players.size)
        assertEquals(1, stored().playerCount)
        assertEquals(baseRows + FarmSettingsRow.PLAYER_COUNT, state.farmRows)
        assertNull(coopModel.rosterError.value)
    }

    /**
     * A single-player farm's settings are as before: the stepper is a row, its range is 1…8, the value the user set
     * stays (no write on load or reload), and the stepper still writes. Without a roster there is no Co-op section.
     */
    @Test
    fun testASinglePlayerFarmsSettingsAreUnchanged() {
        for (shownModel in listOf(model, coopModel)) {
            runBlocking { store.updateContext(farm) { it.copy(playerCount = 4) } }
            writes.set(0)
            join(shownModel.reload())
            val state = shown(shownModel)
            assertEquals(baseRows + FarmSettingsRow.PLAYER_COUNT, state.farmRows)
            assertEquals(1..8, FarmSettingsModel.PLAYER_COUNT_RANGE)
            assertEquals("loading a single-player farm writes nothing", 0, writes.get())
            assertEquals(4, state.context.playerCount)
            join(shownModel.set(FarmSettingsChange.PlayerCount(5)))
            assertEquals(5, stored().playerCount)
        }
        assertFalse(shown(model).showsCoop)
        assertTrue(shown(coopModel).showsCoop)
    }

    /**
     * 8 players is the game's limit: "Add Player" stops there. A farm imported with more (the roster takes up to 65)
     * reads `playerCount` 8, with no stepper and no add.
     */
    @Test
    fun testAddStopsAtTheGamesLimitAndALargerImportReadsEight() {
        for (index in 1..7) join(coopModel.addPlayer("P$index"))
        assertEquals(8, shown().players.size)
        assertFalse(shown().canAddPlayer)
        join(coopModel.addPlayer("Ninth"))
        assertEquals("no ninth player by hand", 8, roster().size)
        assertEquals(8, stored().playerCount)

        for (index in 9..10) {
            runBlocking {
                coop.addPlayer(farm, PlayerRecord("farmhand-$index", "Import $index", uniqueMultiplayerId = "$index"))
            }
        }
        join(coopModel.reload())
        val state = shown()
        assertEquals(10, state.players.size)
        assertEquals("clamped to the game's limit", 8, stored().playerCount)
        assertFalse(state.farmRows.contains(FarmSettingsRow.PLAYER_COUNT))
        assertFalse(state.canAddPlayer)
    }

    @Test
    fun testRenameKeepsTheCountAndTheHostCannotBeRemoved() {
        join(coopModel.addPlayer("Ben"))
        val host = shown().players.first()
        val ben = shown().players[1]
        join(coopModel.renamePlayer(ben.id, "Benny"))
        join(coopModel.renamePlayer(host.id, "Mira"))
        assertEquals(listOf("Mira", "Benny"), shown().players.map { it.displayName })
        assertEquals(2, stored().playerCount)

        join(coopModel.removePlayer(host.id))
        assertEquals("The host can't be removed.", coopModel.rosterError.value)
        assertEquals(2, shown().players.size)
    }

    /**
     * Players a save import (or another device) wrote straight into the roster rows are counted when the settings
     * screen reloads (iOS `reload()` on appear; here [FarmSettingsModel.reload], which the screen runs on appear).
     */
    @Test
    fun testReloadAppliesTheRuleToPlayersAddedElsewhere() {
        assertTrue(shown().farmRows.contains(FarmSettingsRow.PLAYER_COUNT))
        imported("111111", "Ben")
        imported("222222", "Ana")
        assertEquals("rows written straight: the count is not yet applied", 1, stored().playerCount)

        join(coopModel.reload())

        assertEquals(3, stored().playerCount)
        assertFalse(shown().farmRows.contains(FarmSettingsRow.PLAYER_COUNT))
    }

    /**
     * A hand-added "Ben" next to the save's "ben" is named, with what to do; distinct names, or two imported players,
     * are not.
     */
    @Test
    fun testAHandAddedPlayerNamedLikeAnImportedOneIsWarnedAbout() {
        join(coopModel.addPlayer("Ana"))
        runBlocking { coop.addPlayer(farm, PlayerRecord("farmhand-111111", "Ben", uniqueMultiplayerId = "111111")) }
        join(coopModel.reload())
        assertNull(shown().duplicateWarning)

        join(coopModel.addPlayer("ben"))
        val warning = checkNotNull(shown().duplicateWarning)
        assertTrue(warning, warning.startsWith("ben is listed twice"))
        assertTrue(warning, warning.contains("remove the other"))
        assertFalse(warning.contains("Ana"))
    }

    /**
     * Roster writes never check anything off: after an add, a rename and a remove the only completion flag stored is
     * the removed player's roster tombstone.
     */
    @Test
    fun rosterWritesSetNoCompletionFlagButTheTombstone() {
        join(coopModel.addPlayer("Ben"))
        val ben = shown().players[1]
        join(coopModel.renamePlayer(ben.id, "Benny"))
        join(coopModel.removePlayer(ben.id))

        val completed = writesDb.getTrackerProgressDao().rowsOfDomainNow(farm, CoopRoster.DOMAIN).filter { it.completed }
        assertEquals(listOf(ben.id), completed.map { it.entityId })
        val others = writesDb.query("SELECT COUNT(*) FROM tracker_progress WHERE completed = 1 AND domain != ?", arrayOf(CoopRoster.DOMAIN))
        others.use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    /**
     * The reload's player-count write and a Day step at once: both the new day and the count are stored. `reload()`
     * decides inside `FarmStore.updateContext(farmId) { ctx -> … }`, from the `ctx` and the roster rows that
     * transaction reads, so it decides from the day step's row.
     *
     * The gate: the reload's first roster read (its check, after it read the farm) is held until the day step has been
     * stored (or 1 s); the day step starts only once the reload has reached that point. A reload that wrote the context
     * it read before, `updateContext(id) { farm.context.copy(playerCount = …) }`, stores day 1 back over the day step's
     * day 2: `day` reads 1, not 2.
     */
    @Test
    fun aReloadCountRacingADayStep_keepsBoth() {
        imported("111111", "Ben")
        imported("222222", "Ana")
        assertEquals(1, stored().playerCount)
        val dayIo = daemonPool("farm-settings-day").also { racerPools += it }
        val dayStore = FarmStore(writesDb.getFarmDao(), writesDb.getTrackerProgressDao(), preferences, dayIo.asCoroutineDispatcher())
        val held = AtomicBoolean(false)
        val reloadAtGate = CountDownLatch(1)
        val dayDone = CountDownLatch(1)
        onRosterRead = {
            if (held.compareAndSet(false, true)) {
                reloadAtGate.countDown()
                dayDone.await(1, TimeUnit.SECONDS)
            }
        }

        val reload = pool.submit { runBlocking { coopModel.reload().join() } }
        assertTrue("the reload reached the gate", reloadAtGate.await(10, TimeUnit.SECONDS))
        runBlocking { dayStore.updateContext(farm) { it.copy(day = it.day + 1) } }
        dayDone.countDown()
        reload.get(10, TimeUnit.SECONDS)
        onRosterRead = null

        assertEquals("the day step", 2, stored().day)
        assertEquals("the reload's count", 3, stored().playerCount)
    }

    /**
     * The reload counts the roster as its transaction reads it, not as its check read it: a farmhand added between the
     * check and the transaction is counted. The reload's check reads 3 players (count 1, so it goes on to write); the
     * reload is then held at the hand-off of its farm-row write to its store's thread ([gatedStore]: the first task
     * that store is handed after the check's roster read), outside any transaction and holding no connection; a third
     * farmhand is written straight into the roster meanwhile; then the reload's transaction stores 4. A reload that
     * counted the roster its check read (`playerCount(players, …)` in the transaction) stores 3; the same mistake lets
     * a remove that committed 3 players and a count of 3 in between be overwritten with the check's 4.
     *
     * Not held at `BEGIN … TRANSACTION`: with Room 2.8.5 the query callback reports `BEGIN` after the transaction took
     * the connection, so a write waiting there would wait for the reload (tried: it read 3 with and without the fix).
     */
    @Test
    fun aReloadCountsTheRosterItsTransactionReads() {
        imported("111111", "Ben")
        imported("222222", "Ana")
        assertEquals(1, stored().playerCount)
        val checked = AtomicBoolean(false)
        val held = AtomicBoolean(false)
        val reloadAtGate = CountDownLatch(1)
        val added = CountDownLatch(1)
        val reloadStore = gatedStore { task ->
            if (checked.get() && held.compareAndSet(false, true)) {
                reloadAtGate.countDown()
                added.await(10, TimeUnit.SECONDS)
            }
            task.run()
        }
        val reloader = FarmSettingsModel(
            reloadStore, { emptyList() }, scope, coop = CoopPlayers(reloadStore, ActivePlayerPreference(coopPreferences), scope),
        )
        onRosterRead = { checked.set(true) }

        val reload = pool.submit { runBlocking { reloader.reload().join() } }
        assertTrue("the reload reached its write", reloadAtGate.await(10, TimeUnit.SECONDS))
        onRosterRead = null
        val record = PlayerRecord(PlayerRecord.farmhandId("333333"), "Cy", uniqueMultiplayerId = "333333")
        // Straight to the rows through a store of its own, while the reload waits outside its transaction.
        runBlocking { adderStore().setText(farm, CoopRoster.DOMAIN, record.id, CoopRoster.encode(record)) }
        added.countDown()
        reload.get(10, TimeUnit.SECONDS)

        assertEquals(4, roster().size)
        assertEquals("the roster the transaction read", 4, stored().playerCount)
    }

    /** A store whose thread pool runs each task through [run] (on a pool thread), so a test can hold one hand-off. */
    private fun gatedStore(run: (Runnable) -> Unit): FarmStore {
        val gatedIo = daemonPool("farm-settings-gated").also { racerPools += it }
        val dispatcher = Executor { task -> gatedIo.execute { run(task) } }.asCoroutineDispatcher()
        return FarmStore(writesDb.getFarmDao(), writesDb.getTrackerProgressDao(), preferences, dispatcher)
    }

    /** A store of its own pool, so a write made while a reload holds one of [io]'s threads never waits for it. */
    private fun adderStore(): FarmStore {
        val adderIo = daemonPool("farm-settings-adder").also { racerPools += it }
        return FarmStore(writesDb.getFarmDao(), writesDb.getTrackerProgressDao(), preferences, adderIo.asCoroutineDispatcher())
    }

    /**
     * Two "Add Player" taps at 7 players, from two pages on two threads (each its own [FarmStore], [CoopPlayers] and
     * model, as two tabs), stop at 8: the limit is checked inside the process-wide add lock
     * ([FarmSettingsModel.addLockFor]). The gate holds each roster read until both adds have read (or 1 s). Without the
     * lock both read 7 players, both pass `canAdd`, and the roster ends with 9.
     */
    @Test
    fun twoAddsAtSevenPlayersOnTwoThreads_stopAtEight() {
        for (index in 1..6) runBlocking { coop.addPlayer(farm, "P$index") }
        assertEquals(7, roster().size)
        val racers = (0..1).map {
            val racerIo = daemonPool("farm-settings-racer").also { pool -> racerPools += pool }
            val racerStore = FarmStore(writesDb.getFarmDao(), writesDb.getTrackerProgressDao(), preferences, racerIo.asCoroutineDispatcher())
            FarmSettingsModel(racerStore, { emptyList() }, scope, coop = CoopPlayers(racerStore, ActivePlayerPreference(coopPreferences), scope))
        }
        rosterGate = CountDownLatch(2)
        val start = CountDownLatch(1)
        val calls = racers.mapIndexed { i, racer -> pool.submit { start.await(); runBlocking { racer.addPlayer("Racer $i").join() } } }
        start.countDown()
        calls.forEach { it.get(10, TimeUnit.SECONDS) }
        rosterGate = null

        assertEquals(8, roster().size)
        assertEquals(8, stored().playerCount)
    }

    // Races (LANES rule 2): two writers on two real threads, each farm-row read held until both have read.

    /**
     * Two Day steps at once land two days later: each step is `ctx.day + 1` on the context the write's transaction
     * read. Fails (day 2) when the model writes the context it read before the write, `updateContext(id,
     * change.applyTo(read))`: both writers read day 1 (the gate holds each read until both have read) and both store 2.
     */
    @Test
    fun twoDayStepsOnTwoThreads_landTwoDaysLater() {
        race({ model.set(FarmSettingsChange.DayStep(up = true)) }, { model.set(FarmSettingsChange.DayStep(up = true)) })

        assertEquals(FarmContext.NEW_FARM_DEFAULT.copy(day = 3), stored())
    }

    /**
     * A pack switch racing a Day step keeps both: each write changes its one field of the context its transaction read.
     * Fails (one of the two lost) when the model writes the context it read before the write, as above.
     */
    @Test
    fun aPackSwitchRacingADayStep_keepsBoth() {
        race({ model.setPack("test", on = true) }, { model.set(FarmSettingsChange.DayStep(up = true)) })

        assertEquals(FarmContext.NEW_FARM_DEFAULT.copy(day = 2, enabledPacks = listOf("test")), stored())
    }

    /** Starts [a] and [b] together on the two pool threads and waits for both writes to be stored. */
    private fun race(a: () -> kotlinx.coroutines.Job, b: () -> kotlinx.coroutines.Job) {
        gate = CountDownLatch(2)
        val start = CountDownLatch(1)
        val calls = listOf(a, b).map { write -> pool.submit { start.await(); runBlocking { write().join() } } }
        start.countDown()
        calls.forEach { it.get(10, TimeUnit.SECONDS) }
    }

    // The state tests' farm, over the rule's database.

    private fun roomFarm(): Pair<FarmStore, Long> {
        val roomPreferences = context.getSharedPreferences("farm-settings-model-room-test", Context.MODE_PRIVATE)
        roomPreferences.edit().clear().commit()
        val roomStore = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), roomPreferences, room.io)
        val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        roomPreferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, home).commit()
        return roomStore to home
    }

    /**
     * Collects [model]'s state, as the open screen does, and runs the main looper (the selection's listener posts there)
     * until a state passes [accept], for at most ten seconds.
     */
    private fun firstState(model: FarmSettingsModel, accept: (FarmSettingsState) -> Boolean): FarmSettingsState {
        room.scope().launch { model.state.collect {} }
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            model.state.value?.takeIf(accept)?.let { return it }
            check(System.currentTimeMillis() < deadline) { "timed out; last state ${model.state.value}" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private companion object {
        /** `FarmDao.updateContext`, the farm-row write inside `updateContextAtomically`. */
        const val FARM_WRITE = "UPDATE Farm SET day = "

        /** Every farm-row read: the write's fresh read of the current farm and the transaction's `farmById`. */
        const val FARM_READ = "SELECT * FROM Farm"

        /** A two-thread pool of daemon threads named [name]: a test that leaves one blocked never holds the JVM open. */
        fun daemonPool(name: String): ExecutorService =
            Executors.newFixedThreadPool(2) { task -> Thread(task, name).apply { isDaemon = true } }

        /** The longest teardown waits for a pool to finish what it was handed. */
        const val DRAIN_SECONDS = 30L

        /** Every roster read (`TrackerProgressDao.rowsOfDomainNow`): the add's limit check and the service's own read. */
        const val ROSTER_READ = "SELECT * FROM tracker_progress WHERE farmId"

        /** The name of [roomThreads]' threads. */
        const val ROOM_THREAD = "farm-settings-writes-db"

        val PACK = ContentPack("test", "Test Fixture Pack", "1.0.0", "Fixture", "1.6.15", isFixture = true)
        val OTHER = ContentPack("sve", "Expanded", "1.0.0", "Someone", "1.6.15", isFixture = false)
    }
}
