package com.pickledgames.stardewvalleyguide.villagers

import android.app.Application
import android.content.Context
import androidx.room.InvalidationTracker
import androidx.room.Room
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-347: [HeartEventsModel.forFarm] over a Room in-memory [FarmStore]. The Heart Events list holds one Room observer
 * of `tracker_progress` (counted through Room's [InvalidationTracker]), not one per villager; its states are the ones
 * the per-villager reads gave; and a tick (from the model or [HeartEventProgress]) reads the seen flag inside its write,
 * so two quick taps leave the event as it was.
 *
 * Kept apart from [HeartEventsModelTest], which runs on plain JUnit with fake flows: these need Robolectric and Room.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class HeartEventsModelRoomTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("heart-events-room-test", Context.MODE_PRIVATE)
    private val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val guideData = GuideDataTestFiles.guideData()

    /** Writes run on Room's one thread ([RoomTestDb.io]), so two writes handed to it queue in order. */
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    @Test
    fun theHeartEventsListHoldsOneProgressObserver() {
        open(HeartEventsModel.forFarm(guideData, store, farmId, writePlayer = { ProgressScope.HOST }))
        assertEquals("tracker_progress observers", 1L, observers("tracker_progress"))
        assertEquals("Farm observers (Ginger Island)", 1L, observers("Farm"))
    }

    @Test
    fun oneVillagersHeartEventsListHoldsOneProgressObserver() {
        open(HeartEventsModel.forFarm(guideData, store, farmId, villagerName = "Abigail", writePlayer = { ProgressScope.HOST }))
        assertEquals("tracker_progress observers", 1L, observers("tracker_progress"))
        assertEquals("Farm observers (Ginger Island)", 1L, observers("Farm"))
    }

    /** The control: the per-villager reads [HeartEventsModel.forFarm] made before ASV-347 held one per villager. */
    @Test
    fun thePerVillagerReadsHeldMoreThanOneObserverPerVillager() {
        open(perVillagerModel(null))
        val withEvents = runBlocking { guideData.villagers().rows.count { it.events.isNotEmpty() } }
        assertTrue(observers("tracker_progress") > withEvents)
    }

    @Test
    fun theOneReadGivesTheSameStatesAsThePerVillagerReads() = runBlocking {
        val friendship = FriendshipProgress(store, farmId) { ProgressScope.HOST }
        friendship.setSpouse("Abigail")
        friendship.setHearts(14, "Abigail")
        friendship.setHearts(4, "Sam")
        friendship.setHearts(7, "Krobus")
        // A value above the cap (stored while someone else was the spouse): read clamped to 10 by both.
        store.setValue(farmId, TrackerDomains.FRIENDSHIP_HEARTS, "Sebastian", 13)
        val events = HeartEventProgress(store, farmId, ProgressScope.HOST) { ProgressScope.HOST }
        events.setSeen(133, true)
        events.setSeen(18, true)
        store.setCompleted(farmId, TrackerDomains.VILLAGER_EVENT_IDS, "legacy-key", true) // not a number: ignored
        HeartEventProgress(store, farmId, "p2") { "p2" }.setSeen(16, true) // a farmhand's: not the host's
        FriendshipProgress(store, farmId, "p2") { "p2" }.setHearts(9, "Alex")

        for (villager in listOf(null, "Abigail", "Sebastian", "Alex")) {
            val now = HeartEventsModel.forFarm(guideData, store, farmId, villagerName = villager, writePlayer = { ProgressScope.HOST })
            val before = perVillagerModel(villager)
            for (only in listOf(false, true)) for (relevant in listOf(true, false)) {
                listOf(now, before).forEach { it.showOnlyIncomplete.value = only; it.relevantNow.value = relevant }
                assertEquals("list $villager, missing $only, relevant $relevant", before.state.first(), now.state.first())
            }
        }
        assertEquals(mapOf("Abigail" to 14, "Sam" to 4, "Krobus" to 7, "Sebastian" to 10),
                HeartEventsModel.forFarm(guideData, store, farmId, writePlayer = { ProgressScope.HOST }).state.first().storedHearts)
    }

    /**
     * The model's tick reads the seen flag inside its write: two taps on the same row, both started before either
     * wrote, flip it twice. Deciding from the row as drawn (or from a read made before the write) wrote "seen" twice.
     */
    @Test
    fun aDoubleTapOnTheListFlipsTheEventTwice() = runBlocking {
        val model = HeartEventsModel.forFarm(guideData, store, farmId, writePlayer = { ProgressScope.HOST })
        val event = model.state.first().villagers.flatMap { it.events }.first { it.id == 133 }
        repeat(ROUNDS) { round ->
            val taps = List(2) { async { model.toggle(event) } }.awaitAll()
            assertEquals(listOf(true, true), taps)
            assertFalse("round $round", HeartEventProgress.readOnly(store, farmId, ProgressScope.HOST).isSeen(133).first())
        }
        assertEquals(emptyList<Any>(), db.getTrackerProgressDao().allRows(farmId))
    }

    /** A double tap on a locked event (Leo, island locked) writes nothing, the gate read with the flag. */
    @Test
    fun aLockedEventStaysUnseenUnderADoubleTap() = runBlocking {
        val model = HeartEventsModel.forFarm(guideData, store, farmId, writePlayer = { ProgressScope.HOST })
        val leo = guideData.villagers().rows.first { it.id == HeartEventsModel.ISLAND_VILLAGER_ID }.events.first()
        val row = HeartEventRow.of(leo, guideData.villagers().rows.first { it.id == "Leo" }, isSeen = false)
        val taps = List(2) { async { model.toggle(row) } }.awaitAll()
        assertEquals(listOf(false, false), taps)
        assertEquals(emptyList<Any>(), db.getTrackerProgressDao().allRows(farmId))
    }

    /**
     * [HeartEventProgress.toggle]'s lock: the read and the write are one transaction ([FarmStore.toggleCompletedIf]).
     * Two toggles handed to Room's thread together each read what the other wrote, so the event ends where it began.
     * A read in one call and a write in the next (no lock) let both read "unseen" and both write "seen".
     */
    @Test
    fun twoConcurrentTogglesEndWhereTheyBegan() = runBlocking {
        val events = HeartEventProgress(store, farmId, ProgressScope.HOST) { ProgressScope.HOST }
        repeat(ROUNDS) { round ->
            val results = List(2) { async { events.toggle(133) } }.awaitAll()
            assertEquals("round $round", setOf(true, false), results.toSet())
            assertFalse("round $round", events.isSeen(133).first())
        }
        assertEquals(emptyList<Any>(), db.getTrackerProgressDao().allRows(farmId))
    }

    /**
     * The lock under [FarmStore.toggleCompletedIf]: `@Transaction` on `TrackerProgressDao.writeSlots`. Two toggles on
     * two threads, a query callback holding each row read until both have started (as ASV-333's
     * `twoFirstFarmInsertsAtOnce_makeOneFarm`): in one transaction the second read waits for the first write, so the
     * event is flipped twice and ends unseen. Without `@Transaction` both read no row and both insert one, and the
     * second insert breaks the table's unique index.
     *
     * Its own database (two threads, a query callback), not [RoomTestDb]: nothing collects from it, and it is closed
     * after both calls have returned (A15's no-live-collector case).
     */
    @Test
    fun twoTogglesOnTwoThreadsEndWhereTheyBegan() {
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                if (sql.startsWith(ROW_READ) && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        val io = Executors.newFixedThreadPool(2)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val racingStore = FarmStore(
                racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, io.asCoroutineDispatcher(),
            )
            val events = HeartEventProgress(racingStore, farm, ProgressScope.HOST) { ProgressScope.HOST }
            val start = CountDownLatch(1)
            val calls = List(2) {
                pool.submit<Boolean> {
                    start.await()
                    runBlocking { events.toggle(133) }
                }
            }
            start.countDown()
            val results = calls.map { it.get(10, TimeUnit.SECONDS) }

            assertEquals(setOf(true, false), results.toSet())
            assertEquals(emptyList<Any>(), racing.getTrackerProgressDao().allRows(farm))
        } finally {
            pool.shutdownNow()
            io.shutdownNow()
            racing.close()
        }
    }

    /**
     * ASV-533 (BACKLOG 13.3.1): the spouse-only gate (G2) is decided from the spouse of the player the tick lands on,
     * read inside the write, never from the drawn player's. The host's spouse is Abigail and the farmhand Sam has
     * none; the model is built for the host and its state drawn (Abigail's 14-heart event tickable), then the write
     * player switches to Sam. The tick is refused and writes nothing; once Sam's own spouse is Abigail it lands on
     * Sam's row. The host's rows are never touched. Deterministic: one write at a time, no timing.
     */
    @Test
    fun aSpouseOnlyEvent_afterASwitch_isDecidedForTheWritePlayer() = runBlocking {
        FriendshipProgress(store, farmId) { ProgressScope.HOST }.setSpouse("Abigail")
        var writer = ProgressScope.HOST
        val model = HeartEventsModel.forFarm(guideData, store, farmId, writePlayer = { writer })
        val drawn = model.state.first()
        val event = drawn.villagers.flatMap { it.events }.first { it.villagerId == "Abigail" && it.spouseOnly }
        assertEquals("drawn for the host, whose spouse is Abigail", "Abigail", drawn.spouseId)
        assertTrue(drawn.canTick(event))
        val hostRows = hostRows()

        writer = SAM
        assertFalse("Sam has no spouse", model.toggle(event))
        assertEquals(emptyList<Any>(), samRows(TrackerDomains.VILLAGER_EVENT_IDS))
        assertEquals(hostRows, hostRows())

        FriendshipProgress(store, farmId, SAM) { SAM }.setSpouse("Abigail")
        assertTrue("Sam's spouse is Abigail", model.toggle(event))
        assertEquals(
                listOf(HeartEventProgress.entityId(event.id)),
                samRows(TrackerDomains.VILLAGER_EVENT_IDS).filter { it.completed }.map { it.entityId }
        )
        assertEquals(hostRows, hostRows())
    }

    /**
     * ASV-533: iOS `HeartEventGatingTests.testAFourteenHeartEventIsTickableOnlyForThePartnerUnlessTicked` over Room
     * (one farm, no co-op): Abigail's 14-heart event is locked with no spouse and with another spouse, tickable once
     * Abigail is the spouse, and can still be unticked after the spouse is cleared.
     */
    @Test
    fun aSpouseOnlyEvent_followsTheSpouseOfOneFarm() = runBlocking {
        val model = HeartEventsModel.forFarm(guideData, store, farmId, writePlayer = { ProgressScope.HOST })
        val friendship = FriendshipProgress(store, farmId) { ProgressScope.HOST }
        val event = model.state.first().villagers.flatMap { it.events }
                .first { it.villagerId == "Abigail" && it.spouseOnly }
        val seen = HeartEventProgress.readOnly(store, farmId, ProgressScope.HOST)

        assertEquals(HeartEventsModel.PARTNER_LOCK, model.state.first().lockReason(event))
        assertFalse(model.toggle(event))
        assertFalse("an event this farm cannot see was ticked", seen.isSeen(event.id).first())

        friendship.setSpouse("Haley")
        val haley = model.state.first()
        assertEquals("another's spouse", HeartEventsModel.PARTNER_LOCK, haley.lockReason(haley.current(event)))
        assertFalse(model.toggle(event))
        assertFalse(seen.isSeen(event.id).first())

        friendship.setSpouse("Abigail")
        val abigail = model.state.first()
        assertNull(abigail.lockReason(abigail.current(event)))
        assertTrue(model.toggle(abigail.current(event)))
        assertTrue(seen.isSeen(event.id).first())

        friendship.setSpouse(null)
        val none = model.state.first()
        assertNull("a tick could not be undone", none.lockReason(none.current(event)))
        assertTrue(model.toggle(none.current(event)))
        assertFalse(seen.isSeen(event.id).first())
    }

    private fun hostRows() = db.getTrackerProgressDao().allRows(farmId).filter { it.playerId == ProgressScope.HOST }

    private fun samRows(domain: String) =
            db.getTrackerProgressDao().allRows(farmId).filter { it.playerId == SAM && it.domain == domain }

    /** Collects [model]'s state, as the open list does, until its first state. */
    private fun open(model: HeartEventsModel) {
        val latest = MutableStateFlow<HeartEventsState?>(null)
        room.scope().launch { model.state.collect { latest.value = it } }
        runBlocking { withTimeout(10_000) { latest.filterNotNull().first() } }
    }

    /** The model as [HeartEventsModel.forFarm] built it before ASV-347: one stored-hearts read per villager. */
    private fun perVillagerModel(villager: String?): HeartEventsModel {
        val events = HeartEventProgress(store, farmId, ProgressScope.HOST) { ProgressScope.HOST }
        val friendship = FriendshipProgress(store, farmId) { ProgressScope.HOST }
        val rows: List<VillagerRow> = runBlocking { guideData.villagers().rows }
        val ids = rows.filter { it.events.isNotEmpty() }.map { it.id }
        val hearts: Flow<Map<String, Int>> = combine(ids.map { id -> friendship.storedHearts(id).map { id to it } }) { pairs ->
            pairs.mapNotNull { (id, h) -> h?.let { id to it } }.toMap()
        }
        val island = store.farms().map { farms -> farms.firstOrNull { it.id == farmId }?.context?.gingerIslandUnlocked == true }
        return HeartEventsModel(flowOf(rows), events.seenIds(), friendship.spouseId(), hearts, island, events::setSeen, villager)
    }

    /** Room's live observer count for [table], read from its [InvalidationTracker] (no public accessor). */
    private fun observers(table: String): Long {
        val tracker = db.invalidationTracker
        val implementation = field(InvalidationTracker::class.java, "implementation").get(tracker)!!
        val states = field(implementation.javaClass, "observedTableStates").get(implementation)!!
        val counts = field(states.javaClass, "tableObserversCount").get(states) as LongArray

        @Suppress("UNCHECKED_CAST")
        val ids = field(implementation.javaClass, "tableIdLookup").get(implementation) as Map<String, Int>
        return synchronized(counts) { counts[ids.getValue(table.lowercase())] }
    }

    private fun field(type: Class<*>, name: String) = type.getDeclaredField(name).apply { isAccessible = true }

    private companion object {
        const val ROUNDS = 5

        /** A farmhand's player id (the farmhand "Sam"), never the host's. */
        const val SAM = "farmhand-sam"

        /** `TrackerProgressDao.find`, the row read inside `writeSlots`. */
        const val ROW_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ?"
    }
}
