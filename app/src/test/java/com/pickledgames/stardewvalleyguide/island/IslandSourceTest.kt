package com.pickledgames.stardewvalleyguide.island

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * ASV-580: [IslandSource] over a Room `FarmStore` and [IslandFixtures]: one progress read for the four domains, a farm
 * switch that never pairs one farm's Ginger Island flag with another farm's rows, the toggle's one-transaction write on
 * two real threads (sprint-6a LANES rule 2), the player resolved at write time (A20) and the item-name fallback (iOS
 * `IslandFeatureDependencies.name(of:)`).
 *
 * The co-op and item cases run on [RoomTestDb]; the read-count, farm-switch and race cases each open their own database
 * (a query callback, as `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`), never [RoomTestDb.io]; their
 * source's scope is cancelled and joined before the database closes (A15).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class IslandSourceTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences: SharedPreferences =
        context.getSharedPreferences("island-source-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    /**
     * The four domains are one `progressByDomain` query: one read when the source opens, and one more per progress
     * change, whatever the domain. A context edit re-emits without a new progress read.
     */
    @Test
    fun oneProgressByDomainReadPerEmission() {
        val reads = AtomicInteger()
        val domainsRead = Collections.synchronizedList(mutableListOf<List<Any?>>())
        ownDatabase({ sql, args ->
            if (sql.startsWith(DOMAINS_READ)) {
                reads.incrementAndGet()
                domainsRead += args
            }
        }) { db, store, scope ->
            val farm = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val source = IslandSource(IslandFixtures.tables, store, ChecklistPlayer.HOST, scope)
            source.snapshots.await("first snapshot", true) { it.farmId == farm }
            assertEquals("reads on open", 1, reads.get())
            assertTrue("one read names all four domains", domainsRead.single().containsAll(IslandDomains.ALL))

            var expected = 1
            for ((domain, id) in listOf(
                IslandDomains.WALNUTS to "shrine", IslandDomains.PARROT_UNLOCKS to "west",
                IslandDomains.FIELD_OFFICE to "bat.(O)827", IslandDomains.JOURNAL_SCRAPS to "scrap-1",
            )) {
                timed { source.toggle(domain, id) }
                source.snapshots.await(domain, true) { it.isCompleted(domain, id) }
                expected++
                assertEquals("reads after ticking $domain", expected, reads.get())
            }
            timed { store.updateContext(farm) { it.copy(gingerIslandUnlocked = true, day = 9) } }
            source.snapshots.await("context edit", true to 9) { it.gingerIslandUnlocked to it.context.day }
            assertEquals("a context edit read the progress again", expected, reads.get())
        }
    }

    /**
     * LANES rule 6: until the first progress read has answered, [IslandSource.snapshots] is null (the screens draw only
     * their header), never an empty or no-farm snapshot. The read is held at a gate for a second; then the farm's
     * snapshot arrives.
     */
    @Test
    fun theSnapshotIsNullUntilTheFirstReadAnswers() {
        val gate = CountDownLatch(1)
        ownDatabase({ sql, _ -> if (sql.startsWith(DOMAINS_READ)) gate.await(10, TimeUnit.SECONDS) }) { db, store, scope ->
            val farm = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val source = IslandSource(IslandFixtures.tables, store, ChecklistPlayer.HOST, scope)
            try {
                val end = System.currentTimeMillis() + 1_000
                while (System.currentTimeMillis() < end) {
                    assertEquals("a snapshot before the first read answered", null, source.snapshots.value)
                    Thread.sleep(10)
                }
            } finally {
                gate.countDown()
            }
            source.snapshots.await("loaded", farm) { it.farmId }
        }
    }

    /**
     * Farm A (island on, "shrine" found) switches to farm B (island off, "dig" found) while B's progress read is held:
     * for a second the source must still show A whole (never B's flag with A's rows); then B whole. Every snapshot it
     * ever emits is one of the two farms', flag and rows together.
     */
    @Test
    fun aFarmSwitchEmitsTheNewFarmsFlagAndRowsTogether() {
        val gate = CountDownLatch(1)
        val gated = AtomicLong(-1L) // Set on the test thread, read on Room's query threads.
        ownDatabase({ sql, args ->
            if (sql.startsWith(PROGRESS_READ) && args.firstOrNull()?.toString() == gated.get().toString()) {
                gate.await(10, TimeUnit.SECONDS)
            }
        }) { db, store, scope ->
            val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
            timed {
                store.setCompleted(farmA, IslandDomains.WALNUTS, "shrine", true)
                store.setCompleted(farmB, IslandDomains.WALNUTS, "dig", true)
            }
            gated.set(farmB)
            val islandOn = FarmContext.NEW_FARM_DEFAULT.copy(gingerIslandUnlocked = true)
            val farm = MutableStateFlow<StoredFarm?>(StoredFarm(farmA, "A", islandOn))
            val source = IslandSource(IslandFixtures.tables, store, ChecklistPlayer.HOST, scope, farm = farm)
            val seen = Collections.synchronizedList(mutableListOf<Triple<Long?, Boolean, Set<String>>>())
            scope.launch { source.snapshots.collect { s -> s?.let { seen += Triple(it.farmId, it.gingerIslandUnlocked, it.walnuts) } } }
            val a = Triple<Long?, Boolean, Set<String>>(farmA, true, setOf("shrine"))
            val b = Triple<Long?, Boolean, Set<String>>(farmB, false, setOf("dig"))
            source.snapshots.await("farm A", a) { Triple(it.farmId, it.gingerIslandUnlocked, it.walnuts) }

            farm.value = StoredFarm(farmB, "B", FarmContext.NEW_FARM_DEFAULT)
            try {
                val end = System.currentTimeMillis() + 1_000
                while (System.currentTimeMillis() < end) {
                    val now = source.snapshots.value?.let { Triple(it.farmId, it.gingerIslandUnlocked, it.walnuts) }
                    assertEquals("B's flag drawn before B's rows were read", a, now)
                    Thread.sleep(10)
                }
            } finally {
                gate.countDown() // A failure above must not leave B's read held while the scope is joined.
            }
            source.snapshots.await("farm B", b) { Triple(it.farmId, it.gingerIslandUnlocked, it.walnuts) }
            assertEquals("a snapshot mixed two farms", emptyList<Any>(), seen.toList().filter { it != a && it != b })
        }
    }

    /**
     * The toggle's one-row transaction ([FarmStore.toggleCompleted]; no lock, LANES rule 2): two toggles of one walnut on
     * two real threads, a query callback holding each row read until both have read. In one transaction the second
     * read waits for the first write, so the walnut is flipped twice and ends unfound (no row). A read taken before
     * the write's transaction lets both read "unfound" and both write "found".
     */
    @Test
    fun twoTogglesOnTwoThreadsEndWhereTheyBegan() {
        val reads = CountDownLatch(2)
        ownDatabase({ sql, _ ->
            if (sql.startsWith(ROW_READ) && reads.count > 0) {
                reads.countDown()
                reads.await(1, TimeUnit.SECONDS)
            }
        }) { db, store, scope ->
            val farm = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val source = IslandSource(IslandFixtures.tables, store, ChecklistPlayer.HOST, scope)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val start = CountDownLatch(1)
                val calls = List(2) {
                    pool.submit {
                        start.await()
                        runBlocking { source.toggle(IslandDomains.WALNUTS, "shrine") }
                    }
                }
                start.countDown()
                calls.forEach { it.get(10, TimeUnit.SECONDS) }
            } finally {
                pool.shutdownNow()
            }
            assertEquals("both toggles read the row", 0L, reads.count)
            assertEquals(emptyList<Any>(), db.getTrackerProgressDao().allRows(farm).filter { it.completed })
        }
    }

    /**
     * `journalScraps` is per player: the source is read while viewing the host, then the viewed player switches to the
     * farmhand Sam and the scrap is ticked at once (no read in between). The write asks the player at write time, so
     * it lands on Sam's row, never the host's; the snapshot then follows Sam, and the host's scrap stays unticked.
     */
    @Test
    fun aToggleAfterASwitchWritesTheNewlyViewedPlayer() {
        val store = roomStore()
        val farm = timed { store.createFarm("A", FarmType.Standard) }
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam = timed { coop.addPlayer(farm, "Sam") }
        val source = IslandSource(IslandFixtures.tables, store, ChecklistPlayer(coop), room.scope(Dispatchers.Default))
        source.snapshots.await("viewing the host", ProgressScope.HOST) { it.playerId }

        timed {
            assertTrue(coop.setViewedPlayer(farm, sam.id))
            source.toggle(IslandDomains.JOURNAL_SCRAPS, "scrap-1")
        }
        assertEquals(
            listOf(Triple("scrap-1", sam.id, true)),
            rows(farm, IslandDomains.JOURNAL_SCRAPS).map { Triple(it.entityId, it.playerId, it.completed) },
        )
        source.snapshots.await("viewing Sam", sam.id to setOf("scrap-1")) { it.playerId to it.journalScraps }
        timed { assertTrue(coop.setViewedPlayer(farm, PlayerRecord.hostId(farm))) }
        source.snapshots.await("back on the host", ProgressScope.HOST to emptySet<String>()) { it.playerId to it.journalScraps }
    }

    /** `walnuts` is shared: ticked while viewing a farmhand, it lands on the host's row and reads found for both. */
    @Test
    fun aSharedToggleLandsOnTheHostsRow() {
        val store = roomStore()
        val farm = timed { store.createFarm("A", FarmType.Standard) }
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam = timed { coop.addPlayer(farm, "Sam") }
        timed { assertTrue(coop.setViewedPlayer(farm, sam.id)) }
        val source = IslandSource(IslandFixtures.tables, store, ChecklistPlayer(coop), room.scope(Dispatchers.Default))
        source.snapshots.await("viewing Sam", sam.id) { it.playerId }

        timed { source.toggle(IslandDomains.WALNUTS, "shrine") }
        assertEquals(
            listOf(Triple("shrine", ProgressScope.HOST, true)),
            rows(farm, IslandDomains.WALNUTS).map { Triple(it.entityId, it.playerId, it.completed) },
        )
        source.snapshots.await("found, viewing Sam", setOf("shrine")) { it.walnuts }
        assertEquals(3, source.snapshots.value?.counter(IslandFixtures.tables)?.found)
        timed { assertTrue(coop.setViewedPlayer(farm, PlayerRecord.hostId(farm))) }
        source.snapshots.await("found, viewing the host", ProgressScope.HOST to setOf("shrine")) { it.playerId to it.walnuts }
    }

    /** iOS `name(of:)`: the item graph's name, else the raw id, never an invented name; with no farm, nothing found. */
    @Test
    fun anItemWithNoNameShowsItsRawId() {
        val store = roomStore()
        val fixtures = IslandSource(
            IslandFixtures.tables, store, ChecklistPlayer.HOST, room.scope(), IslandFixtures.names::get,
        )
        assertEquals("Banana", fixtures.itemName(IslandFixtures.BANANA))
        assertEquals("(O)99999", fixtures.itemName("(O)99999"))

        val bundled = timed {
            IslandSource.load(GuideDataTestFiles.guideData(), store, ChecklistPlayer.HOST, room.scope(Dispatchers.Default))
        }
        assertEquals("Banana", bundled.itemName("(O)91"))
        assertEquals("(O)99999", bundled.itemName("(O)99999"))
        assertEquals(64, bundled.tables.walnuts.size)
        bundled.snapshots.await("no farm", IslandSnapshot.NO_FARM) { it }
        assertEquals("Found 0 of 130 walnuts", bundled.snapshots.value?.counter(bundled.tables)?.foundText)
    }

    private fun roomStore() = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)

    private fun rows(farm: Long, domain: String) =
        room.db.getTrackerProgressDao().allRows(farm).filter { it.domain == domain }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /**
     * A database of this test's own with [callback] on every query, a store whose writes run on `Dispatchers.IO` (never
     * [RoomTestDb.io]) and a scope for the source; the scope is cancelled and joined, then the database closed.
     */
    private fun ownDatabase(
        callback: (String, List<Any?>) -> Unit,
        body: (StardewDatabase, FarmStore, CoroutineScope) -> Unit,
    ) {
        val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args -> callback(sql, args) }, Runnable::run)
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            body(db, FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.IO), scope)
        } finally {
            runBlocking { withTimeout(TIMEOUT) { scope.coroutineContext.job.cancelAndJoin() } }
            db.close()
        }
    }

    /** Waits (bounded, idling the main looper) until [actual] of the loaded snapshot equals [expected], then asserts it. */
    private fun <T> StateFlow<IslandSnapshot?>.await(message: String, expected: T, actual: (IslandSnapshot) -> T) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            if (value?.let(actual) == expected || System.currentTimeMillis() >= end) break
            Thread.sleep(10)
        }
        assertEquals(message, expected, value?.let(actual))
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** `TrackerProgressDao.observeDomains`: the source's one progress read. */
        const val DOMAINS_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain IN ("

        /** Any farm's progress read (its first argument is the farm id). */
        const val PROGRESS_READ = "SELECT * FROM tracker_progress WHERE farmId = ?"

        /** `TrackerProgressDao.find`, the row read inside `writeSlots`. */
        const val ROW_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ?"
    }
}
