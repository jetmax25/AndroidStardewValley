package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * [FriendshipProgress] over a Room in-memory [FarmStore]: the exact `tracker_progress` rows it writes, and a
 * case-by-case port of iOS `FriendshipProgressTests` at `034ccf35`
 * (`Packages/FarmStorage/Tests/FarmStorageTests/FriendshipProgressTests.swift`):
 *
 * - `testTheDomainsAndTheSpouseIdArePinned`
 * - `testSettingHaleyAfterAbigailLeavesOnlyHaley`
 * - `testHeartsCapAtTenForOthersAndFourteenForTheSpouseOrRoommate`
 * - `testAStoredFourteenIsReadAsTheCapAfterTheSpouseChanges`
 * - `testNothingStoredIsNilAndZeroIsStored`
 * - `testHeartsAndSpouseOnFarmAAreAbsentOnFarmB`
 * - `testEditsNeverWriteACompletionFlag`
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FriendshipProgressTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("friendship-progress-test", Context.MODE_PRIVATE)

    /** Every [FarmStore] write reads the clock once, so this counts writes. */
    private var writes = 0
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined) { (++writes).toLong() }
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val friendship = FriendshipProgress(store, farm) { ProgressScope.HOST }

    /** Fall 13 = absolute day 68 (Year 1). */
    private val abigail = VillagerRow("Abigail", "Abigail", Birthday("fall", 13), true, true, emptyList())

    @After
    fun close() = db.close()

    /**
     * ASV-534 (DECISIONS A20): the read-only form refuses every write with [IllegalStateException] and writes no row (a
     * caller that only reads can never land a write on a player captured when it was built), and reads as the full one.
     */
    @Test
    fun aReadOnlyProgress_refusesAWrite() = runBlocking {
        val readOnly = FriendshipProgress.readOnly(store, farm, ProgressScope.HOST)

        assertThrows(IllegalStateException::class.java) { runBlocking { readOnly.setSpouse("Abigail") } }
        assertEquals(emptyList<Any>(), trackerDao.allRows(farm))
        val writes = listOf<suspend () -> Unit>(
                { readOnly.togglePartner("Abigail") },
                { readOnly.setHearts(4, "Abigail") },
                { readOnly.setDating(true, "Abigail") },
                { readOnly.setTalked(true, "Abigail") },
                { readOnly.toggleTalked("Abigail") },
                { readOnly.logGift(abigail, 1) },
        )
        writes.forEach { write -> assertThrows(IllegalStateException::class.java) { runBlocking { write() } } }
        assertEquals("no write reached the store", emptyList<Any>(), trackerDao.allRows(farm))
        assertFalse("a refused gift leaves the gift lock free", FriendshipProgress.giftLock.isLocked)
        assertFalse("a refused write leaves the friendship lock free", FriendshipProgress.lockFor(farm, ProgressScope.HOST).isLocked)

        friendship.setSpouse("Abigail")
        friendship.setHearts(12, "Abigail")
        assertEquals(friendship.spouseId().first(), readOnly.spouseId().first())
        assertEquals("Abigail", readOnly.spouseId().first())
        assertEquals(12, readOnly.storedHearts("Abigail").first())
    }

    // Rows written (ticket ASV-161)

    @Test
    fun heartsEightForAbigailStoresOneRow() = runBlocking {
        friendship.setHearts(8, "Abigail")
        val row = trackerDao.allRows(farm).single()
        assertRow(row, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail", ProgressScope.HOST)
        assertEquals("friendshipHearts", row.domain)
        assertEquals(8, row.intValue)
        assertNull(row.textValue)
        assertFalse(row.completed)
    }

    @Test
    fun setSpouseStoresTheVillagerUnderCurrent() = runBlocking {
        friendship.setSpouse("Abigail")
        val row = trackerDao.allRows(farm).single()
        assertRow(row, "spouse", "current", ProgressScope.HOST)
        assertEquals("Abigail", row.textValue)
        assertNull(row.intValue)
        assertFalse(row.completed)
    }

    @Test
    fun talkedGiftsAndDatingRows() = runBlocking {
        friendship.setTalked(true, "Abigail")
        friendship.setDating(true, "Abigail")
        assertTrue(friendship.logGift(abigail, 3))
        val rows = trackerDao.allRows(farm).associateBy { it.domain }
        assertEquals(setOf("friendshipTalked", "friendshipDating", "friendshipGifts"), rows.keys)
        rows.values.forEach { assertRow(it, it.domain, "Abigail", ProgressScope.HOST) }
        assertTrue(rows.getValue("friendshipTalked").completed)
        assertEquals("on", rows.getValue("friendshipDating").textValue)
        assertEquals("3", rows.getValue("friendshipGifts").textValue)
        // Clearing dating or talked-to empties the row, which deletes it (as iOS).
        friendship.setDating(false, "Abigail")
        friendship.setTalked(false, "Abigail")
        assertEquals(listOf("friendshipGifts"), trackerDao.allRows(farm).map { it.domain })
    }

    @Test
    fun heartsAreClampedOnWriteToTheNonPartnerCap() = runBlocking {
        // iOS clamps on write (Friendship.swift:55-57); iOS testHeartsCapAtTenForOthersAndFourteenForTheSpouseOrRoommate.
        friendship.setHearts(14, "Haley")
        assertEquals(10, trackerDao.find(farm, "friendshipHearts", "Haley", "")!!.intValue)
        assertEquals(10, friendship.storedHearts("Haley").first())
    }

    @Test
    fun aSpousesFourteenIsStoredAndReadAsTenWhileSomeoneElseIsSpouse() = runBlocking {
        // iOS testAStoredFourteenIsReadAsTheCapAfterTheSpouseChanges, plus the stored row.
        friendship.setSpouse("Abigail")
        friendship.setHearts(14, "Abigail")
        assertEquals(14, trackerDao.find(farm, "friendshipHearts", "Abigail", "")!!.intValue)
        friendship.setSpouse("Haley")
        assertEquals(10, friendship.storedHearts("Abigail").first())
        assertEquals("the stored value is kept", 14, trackerDao.find(farm, "friendshipHearts", "Abigail", "")!!.intValue)
        friendship.setSpouse("Abigail")
        assertEquals(14, friendship.storedHearts("Abigail").first())
    }

    @Test
    fun logGiftTwiceInAWeekThenTheThirdIsRefused() = runBlocking {
        // Days 1, 2, 3 = Spring 2–4, one gift week, not Abigail's birthday.
        assertTrue(friendship.logGift(abigail, 1))
        assertTrue(friendship.logGift(abigail, 2))
        assertFalse(friendship.logGift(abigail, 3))
        assertEquals("1,2", gifts())
    }

    @Test
    fun onTheBirthdayTheThirdGiftIsAccepted() = runBlocking {
        // Fall 13 Y1 = 68, a Saturday; its week is days 62…68 (Fall 7 Sunday … Fall 13).
        assertTrue(FriendshipRules.isBirthday(abigail.birthday, 68))
        assertTrue(friendship.logGift(abigail, 65))
        assertTrue(friendship.logGift(abigail, 66))
        assertTrue(friendship.logGift(abigail, 68))
        assertEquals("65,66,68", gifts())
    }

    @Test
    fun forTheSpouseTheThirdGiftIsAccepted() = runBlocking {
        friendship.setSpouse("Abigail")
        assertTrue(friendship.logGift(abigail, 1))
        assertTrue(friendship.logGift(abigail, 2))
        assertTrue(friendship.logGift(abigail, 3))
        assertEquals("1,2,3", gifts())
    }

    @Test
    fun aStampFromLastWeekIsDroppedOnTheNextWrite() = runBlocking {
        assertTrue(friendship.logGift(abigail, 4))
        assertTrue(friendship.logGift(abigail, 5))
        assertEquals("4,5", gifts())
        // Day 6 = Spring 7, a Sunday: a new gift week.
        assertTrue(friendship.logGift(abigail, 6))
        assertEquals("6", gifts())
    }

    @Test
    fun everyWriteForAFarmhandStoresTheirPlayerIdAndTheHostsStoresEmpty() = runBlocking {
        for ((player, progress) in listOf("farmhand-1" to FriendshipProgress(store, farm, "farmhand-1") { "farmhand-1" },
                ProgressScope.HOST to friendship)) {
            progress.setHearts(5, "Abigail")
            progress.setSpouse("Abigail")
            progress.setDating(true, "Abigail")
            progress.setTalked(true, "Abigail")
            assertTrue(progress.logGift(abigail, 1))
            val rows = trackerDao.allRows(farm).filter { it.playerId == player }
            assertEquals(
                    setOf("friendshipHearts", "spouse", "friendshipDating", "friendshipTalked", "friendshipGifts"),
                    rows.map { it.domain }.toSet()
            )
            assertEquals(5, rows.size)
        }
        assertEquals(10, trackerDao.allRows(farm).size)
        // Each player reads only their own rows.
        val farmhand = FriendshipProgress(store, farm, "farmhand-1") { "farmhand-1" }
        farmhand.setSpouse("Haley")
        assertEquals("Haley", farmhand.spouseId().first())
        assertEquals("Abigail", friendship.spouseId().first())
    }

    // iOS FriendshipProgressTests

    @Test
    fun theDomainsAndTheSpouseIdArePinned() {
        // iOS testTheDomainsAndTheSpouseIdArePinned
        assertEquals("friendshipHearts", TrackerDomains.FRIENDSHIP_HEARTS)
        assertEquals("spouse", TrackerDomains.SPOUSE)
        assertEquals("current", FriendshipProgress.SPOUSE_ENTRY_ID)
        listOf(TrackerDomains.FRIENDSHIP_HEARTS, TrackerDomains.SPOUSE, TrackerDomains.FRIENDSHIP_TALKED,
                TrackerDomains.FRIENDSHIP_GIFTS, TrackerDomains.FRIENDSHIP_DATING).forEach {
            assertEquals("$it is per-player", ProgressScope.PER_PLAYER, ProgressScope.of(it))
        }
    }

    @Test
    fun settingHaleyAfterAbigailLeavesOnlyHaley() = runBlocking {
        // iOS testSettingHaleyAfterAbigailLeavesOnlyHaley
        friendship.setSpouse("Abigail")
        assertTrue(friendship.isPartner("Abigail").first())
        friendship.setSpouse("Haley")
        assertEquals("Haley", friendship.spouseId().first())
        assertFalse(friendship.isPartner("Abigail").first())
        assertEquals("Haley", store.slots(farm, TrackerDomains.SPOUSE, "current").textValue)
        friendship.setSpouse(null)
        assertNull(friendship.spouseId().first())
    }

    @Test
    fun heartsCapAtTenForOthersAndFourteenForTheSpouseOrRoommate() = runBlocking {
        // iOS testHeartsCapAtTenForOthersAndFourteenForTheSpouseOrRoommate
        friendship.setHearts(14, "Abigail")
        assertEquals(10, friendship.storedHearts("Abigail").first())
        assertEquals(10, store.slots(farm, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail").intValue)

        friendship.setSpouse("Abigail")
        assertEquals(14, friendship.cap("Abigail").first())
        friendship.setHearts(20, "Abigail")
        assertEquals(14, friendship.storedHearts("Abigail").first())
        friendship.setHearts(-3, "Abigail")
        assertEquals(0, friendship.storedHearts("Abigail").first())

        friendship.setSpouse("Krobus")
        assertEquals(14, friendship.cap("Krobus").first())
        assertEquals(10, friendship.cap("Abigail").first())
    }

    @Test
    fun aStoredFourteenIsReadAsTheCapAfterTheSpouseChanges() = runBlocking {
        // iOS testAStoredFourteenIsReadAsTheCapAfterTheSpouseChanges
        friendship.setSpouse("Abigail")
        friendship.setHearts(14, "Abigail")
        friendship.setSpouse("Haley")
        assertEquals(10, friendship.storedHearts("Abigail").first())
        friendship.setSpouse("Abigail")
        assertEquals(14, friendship.storedHearts("Abigail").first())
    }

    @Test
    fun nothingStoredIsNilAndZeroIsStored() = runBlocking {
        // iOS testNothingStoredIsNilAndZeroIsStored
        assertNull(friendship.storedHearts("Sam").first())
        friendship.setHearts(0, "Sam")
        assertEquals(0, friendship.storedHearts("Sam").first())
        friendship.setHearts(null, "Sam")
        assertNull(friendship.storedHearts("Sam").first())
    }

    @Test
    fun heartsAndSpouseOnFarmAAreAbsentOnFarmB() = runBlocking {
        // iOS testHeartsAndSpouseOnFarmAAreAbsentOnFarmB
        friendship.setSpouse("Abigail")
        friendship.setHearts(12, "Abigail")
        friendship.setHearts(4, "Sam")

        val b = FriendshipProgress.readOnly(store, farmDao.insertFarm(Farm("B", FarmType.Standard)), ProgressScope.HOST)
        assertNull(b.spouseId().first())
        assertNull(b.storedHearts("Abigail").first())
        assertNull(b.storedHearts("Sam").first())

        assertEquals("Abigail", friendship.spouseId().first())
        assertEquals(12, friendship.storedHearts("Abigail").first())
        assertEquals(4, friendship.storedHearts("Sam").first())
    }

    @Test
    fun editsNeverWriteACompletionFlag() = runBlocking {
        // iOS testEditsNeverWriteACompletionFlag: 2 value writes and 2 text writes, no completion flag.
        friendship.setHearts(5, "Sam")
        friendship.setSpouse("Sam")
        assertTrue(trackerDao.allRows(farm).none { it.completed })
        friendship.setHearts(null, "Sam")
        friendship.setSpouse(null)
        assertEquals(4, writes)
        assertEquals(emptyList<TrackerProgressEntry>(), trackerDao.allRows(farm))
    }

    // ASV-533 (BACKLOG 13.3.2): the spouse read-and-writes under FriendshipProgress.lockFor, on two real threads.

    /**
     * Two [FriendshipProgress] instances of one farm and player each toggle Abigail as partner once, on two real
     * threads, each over its own [FarmStore] with its own one-thread `io` on a database this test opens (A15's
     * no-live-collector case; never `RoomTestDb.io`, one thread, which would queue them). A query callback holds each
     * spouse read until both have read (the gate of `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`):
     * without the lock both reads are held there together, both read "no partner" and both write Abigail. Under the
     * lock the second read waits for the first write (the first reader's gate times out), so the partner is set and
     * cleared again.
     */
    @Test
    fun twoPartnerTogglesOnTwoThreads_endWithNoPartner() {
        val reads = CountDownLatch(2)
        racing({ _, domain -> if (domain == TrackerDomains.SPOUSE) hold(reads, 1_000) }) { db, stores ->
            val farm = db.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            val results = onTwoThreads(
                    { FriendshipProgress(stores[0], farm) { ProgressScope.HOST }.togglePartner("Abigail") },
                    { FriendshipProgress(stores[1], farm) { ProgressScope.HOST }.togglePartner("Abigail") }
            )
            assertNull(runBlocking { stores[0].slots(farm, TrackerDomains.SPOUSE, FriendshipProgress.SPOUSE_ENTRY_ID) }.textValue)
            assertEquals(setOf(true, false), results.toSet())
        }
    }

    /**
     * One thread clears Abigail as partner ([FriendshipProgress.togglePartner]) while the other ticks her 14-heart
     * event through [HeartEventProgress.toggleIf] with the spouse-only gate; a query callback holds each spouse read
     * until both have read (or 100 ms), so both have started. Each store has its own named `io` thread, so the
     * callback records whose spouse read came first. Repeated [RACE_ROUNDS] times: in every run where the clear read
     * first, the event is never left seen with no spouse (the tick reads the spouse after the clear wrote it). Without
     * the lock both read Abigail, so the tick lands after the clear.
     */
    @Test
    fun aPartnerClearAndASpouseOnlyTick_onTwoThreads_neverLeaveTheEventSeenWithNoSpouse() {
        val reads = AtomicReference(CountDownLatch(0))
        val first = AtomicReference<String?>(null)
        racing({ thread, domain ->
            if (domain == TrackerDomains.SPOUSE) {
                first.compareAndSet(null, thread)
                hold(reads.get(), 100)
            }
        }) { db, stores ->
            var clearFirst = 0
            repeat(RACE_ROUNDS) { round ->
                val farm = db.getFarmDao().insertFarm(Farm("Race $round", FarmType.Standard))
                runBlocking { FriendshipProgress(stores[0], farm) { ProgressScope.HOST }.setSpouse("Abigail") }
                reads.set(CountDownLatch(2))
                first.set(null)
                onTwoThreads(
                        { FriendshipProgress(stores[0], farm) { ProgressScope.HOST }.togglePartner("Abigail") },
                        { HeartEventProgress(stores[1], farm, ProgressScope.HOST) { ProgressScope.HOST }.toggleIf(ABIGAIL_14) { seen, spouse -> seen || spouse == "Abigail" } }
                )
                val spouse = runBlocking { stores[0].slots(farm, TrackerDomains.SPOUSE, FriendshipProgress.SPOUSE_ENTRY_ID) }
                val seen = runBlocking {
                    stores[0].slots(farm, TrackerDomains.VILLAGER_EVENT_IDS, HeartEventProgress.entityId(ABIGAIL_14))
                }.completed
                assertNull("round $round", spouse.textValue)
                if (first.get() == IO_NAMES[0]) {
                    clearFirst++
                    assertFalse("round $round: the clear read first, yet the event is seen with no spouse", seen)
                }
            }
            assertTrue("no run had the clear's read first", clearFirst > 0)
        }
    }

    /** Counts [reads] down and waits for the other reader, at most [millis]. */
    private fun hold(reads: CountDownLatch, millis: Long) {
        if (reads.count == 0L) return
        reads.countDown()
        reads.await(millis, TimeUnit.MILLISECONDS)
    }

    /**
     * A database this test opens, whose row reads (`TrackerProgressDao.find`) call [onRead] with the reading thread's
     * name (without the coroutine debug suffix " @coroutine#N") and the domain, and two [FarmStore]s over it, each on its
     * own one-thread `io` named [IO_NAMES]. Closed after [body] returns, when nothing collects from it.
     */
    private fun racing(onRead: (thread: String, domain: Any?) -> Unit, body: (StardewDatabase, List<FarmStore>) -> Unit) {
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
                .allowMainThreadQueries()
                .setQueryCallback({ sql, args ->
                    if (sql.startsWith(ROW_READ)) onRead(Thread.currentThread().name.substringBefore(" @"), args.getOrNull(1))
                }, Runnable::run)
                .build()
        val ios = IO_NAMES.map { name -> Executors.newSingleThreadExecutor { Thread(it, name) } }
        try {
            body(racing, ios.map { FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, it.asCoroutineDispatcher()) })
        } finally {
            ios.forEach(ExecutorService::shutdownNow)
            racing.close()
        }
    }

    /** Runs [a] and [b] together, each on its own real thread, released at once; their results in order. */
    private fun <A, B> onTwoThreads(a: suspend () -> A, b: suspend () -> B): List<Any?> {
        val pool = Executors.newFixedThreadPool(2)
        try {
            val start = CountDownLatch(1)
            val calls = listOf(
                    pool.submit<Any?> { start.await(); runBlocking { a() } },
                    pool.submit<Any?> { start.await(); runBlocking { b() } }
            )
            start.countDown()
            return calls.map { it.get(10, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
    }

    private suspend fun gifts(): String? = store.slots(farm, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail").textValue

    private fun assertRow(row: TrackerProgressEntry, domain: String, entityId: String, playerId: String) {
        assertEquals(farm, row.farmId)
        assertEquals(domain, row.domain)
        assertEquals(entityId, row.entityId)
        assertEquals(playerId, row.playerId)
    }

    private companion object {
        /** `TrackerProgressDao.find`: the row read of a spouse read and of every row write. */
        const val ROW_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ?"

        /** The clear's store's `io` thread, then the tick's. */
        val IO_NAMES = listOf("friendship-race-clear", "friendship-race-tick")

        /** Abigail's 14-heart event (spouse-only, gate G2). */
        const val ABIGAIL_14 = 154

        const val RACE_ROUNDS = 50
    }
}
