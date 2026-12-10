package com.pickledgames.stardewvalleyguide.crops

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * ASV-418: [PlantingsStore] over a Room [FarmStore]: iOS `CropsPlanningTests` at `034ccf35`
 * (`testAPlantingIsKeptPerFarm`, `testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID`) at the store level (the
 * calculator that adds plantings is ASV-422), the stored bytes, the Harvested flag and the per-farm lock.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PlantingsStoreTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("plantings-store-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val plantings = PlantingsStore(store)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))

    private fun planting(
            id: String = Planting.newId(),
            cropItemId: String = "(O)190",
            fertilizerId: String? = null,
            location: FarmLocation = FarmLocation.OUTDOOR,
            quantity: Int? = null,
    ) = Planting(
            id = id,
            cropItemId = cropItemId,
            plantedOn = Planting.PlantedOn(FarmDate(day = 1, season = Season.SPRING, year = 1)),
            modifiers = Planting.Modifiers(fertilizerId, agriculturist = false, paddyNearWater = false),
            location = location.raw,
            quantity = quantity,
    )

    private suspend fun text(id: String, farmId: Long = farm): String? =
            store.slots(farmId, CropsDomains.PLANTINGS, id).textValue

    @Test
    fun theDomainIsPlantingsAndShared() {
        assertEquals("plantings", CropsDomains.PLANTINGS)
        assertEquals(ProgressScope.SHARED, ProgressScope.of(CropsDomains.PLANTINGS))
        assertEquals("index", PlantingsStore.INDEX_ID)
    }

    @Test
    fun testAPlantingIsKeptPerFarm() = runBlocking {
        val other = farmDao.insertFarm(Farm("B", FarmType.Standard))
        val planting = planting(quantity = 1)
        plantings.add(farm, planting)

        assertEquals(listOf(planting), plantings.plantings(farm).first())
        assertEquals("the other farm has none", emptyList<Planting>(), plantings.plantings(other).first())
        assertEquals("back on farm A, still there", listOf(planting), plantings.plantings(farm).first())
        assertEquals("adding is an edit", emptySet<String>(), plantings.harvestedIds(farm).first())
    }

    @Test
    fun testThePlantingFormatIsTheIndexAndOneJSONTextPerUUID() = runBlocking {
        val planting = planting(fertilizerId = "(O)465", quantity = 12)
        plantings.add(farm, planting)
        UUID.fromString(planting.id)
        assertEquals("a new id is upper case, as `UUID().uuidString`", planting.id.uppercase(), planting.id)
        assertEquals("[\"${planting.id}\"]", text("index"))
        assertEquals(
                "{\"cropItemId\":\"(O)190\",\"id\":\"${planting.id}\",\"location\":\"outdoor\"," +
                        "\"modifiers\":{\"agriculturist\":false,\"fertilizerId\":\"(O)465\",\"paddyNearWater\":false}," +
                        "\"plantedOn\":{\"day\":1,\"season\":\"spring\",\"year\":1},\"quantity\":12}",
                text(planting.id),
        )

        // A literal written by an older build decodes; an index id with no planting is skipped.
        store.setText(farm, CropsDomains.PLANTINGS, "index", "[\"gone\",\"${planting.id}\"]")
        assertEquals(listOf(planting.id), plantings.plantings(farm).first().map { it.id })
        plantings.remove(farm, planting.id)
        assertNull(text("index"))
        assertNull(text(planting.id))
    }

    /**
     * ASV-542 (LANES rule 10): the stored text in Swift's `JSONEncoder` `.sortedKeys` bytes, keys sorted at every level
     * and `/` as `\/`, with and without the optional keys. These exact strings passed against the hand-built `encode`
     * this ticket replaced (bytes unchanged), and text already stored in those bytes still decodes.
     */
    @Test
    fun encode_writesIosBytes_withAndWithoutTheOptionalKeys() {
        val full = Planting(
                id = "6F9619FF-8B86-D011-B42D-00C04FC964FF",
                cropItemId = "(O)190/x",
                plantedOn = Planting.PlantedOn(FarmDate(day = 3, season = Season.SUMMER, year = 2)),
                modifiers = Planting.Modifiers("(O)465", agriculturist = true, paddyNearWater = false),
                location = FarmLocation.ISLAND.raw,
                quantity = 12,
        )
        val fullText = """{"cropItemId":"(O)190\/x","id":"6F9619FF-8B86-D011-B42D-00C04FC964FF","location":"island",""" +
                """"modifiers":{"agriculturist":true,"fertilizerId":"(O)465","paddyNearWater":false},""" +
                """"plantedOn":{"day":3,"season":"summer","year":2},"quantity":12}"""
        assertEquals(fullText, full.encode())
        assertEquals(full, Planting.decode(fullText))

        val bare = full.copy(modifiers = Planting.Modifiers(null, agriculturist = false, paddyNearWater = true), quantity = null)
        val bareText = """{"cropItemId":"(O)190\/x","id":"6F9619FF-8B86-D011-B42D-00C04FC964FF","location":"island",""" +
                """"modifiers":{"agriculturist":false,"paddyNearWater":true},""" +
                """"plantedOn":{"day":3,"season":"summer","year":2}}"""
        assertEquals(bareText, bare.encode())
        assertEquals(bare, Planting.decode(bareText))
    }

    @Test
    fun aPlantingWithNoFertilizerOrQuantityLeavesThoseKeysOut() = runBlocking {
        val planting = planting(id = "A", location = FarmLocation.GREENHOUSE)
        plantings.add(farm, planting)
        assertEquals(
                "{\"cropItemId\":\"(O)190\",\"id\":\"A\",\"location\":\"greenhouse\"," +
                        "\"modifiers\":{\"agriculturist\":false,\"paddyNearWater\":false}," +
                        "\"plantedOn\":{\"day\":1,\"season\":\"spring\",\"year\":1}}",
                text("A"),
        )
        assertEquals(listOf(planting), plantings.plantings(farm).first())
    }

    /** The ASV-415 review: the stored location is [FarmLocation.raw], one of the three iOS strings. */
    @Test
    fun theStoredLocationsAreOutdoorGreenhouseAndIsland() = runBlocking {
        for ((location, raw) in listOf(
                FarmLocation.OUTDOOR to "outdoor", FarmLocation.GREENHOUSE to "greenhouse", FarmLocation.ISLAND to "island",
        )) {
            val planting = planting(location = location)
            plantings.add(farm, planting)
            assertTrue(raw, text(planting.id)!!.contains(",\"location\":\"$raw\","))
            assertEquals(location, plantings.plantings(farm).first().last().farmLocation)
        }
    }

    /** LANES rule 10: `/` is written `\/`, as Swift's `JSONEncoder`; Moshi would leave it bare. */
    @Test
    fun aSlashIsEscapedAsIosWritesIt() = runBlocking {
        val planting = planting(id = "A", cropItemId = "(O)a/b")
        plantings.add(farm, planting)
        assertTrue(text("A")!!.startsWith("{\"cropItemId\":\"(O)a\\/b\","))
        assertEquals(listOf(planting), plantings.plantings(farm).first())
    }

    @Test
    fun removeLeavesTheCompletedFlag() = runBlocking {
        val planting = planting()
        plantings.add(farm, planting)
        plantings.setHarvested(farm, planting.id, true)
        assertTrue(plantings.isHarvested(farm, planting.id).first())

        plantings.remove(farm, planting.id)
        val slots = store.slots(farm, CropsDomains.PLANTINGS, planting.id)
        assertNull(slots.textValue)
        assertTrue("the Harvested flag stays, unread", slots.completed)
        assertEquals(emptyList<Planting>(), plantings.plantings(farm).first())
    }

    @Test
    fun setHarvestedIsTheCompletedSlot() = runBlocking {
        val planting = planting()
        plantings.add(farm, planting)
        assertFalse(plantings.isHarvested(farm, planting.id).first())
        plantings.setHarvested(farm, planting.id, true)
        assertEquals(setOf(planting.id), store.completedIds(farm, CropsDomains.PLANTINGS).first())
        plantings.setHarvested(farm, planting.id, false)
        assertFalse(plantings.isHarvested(farm, planting.id).first())
        assertEquals(planting.encode(), text(planting.id))
    }

    @Test
    fun anUnreadableIdIsSkippedAndPrunedOnTheNextWrite() = runBlocking {
        val a = planting(id = "A")
        val b = planting(id = "B")
        plantings.add(farm, a)
        plantings.add(farm, b)
        store.setText(farm, CropsDomains.PLANTINGS, "bad", "{\"id\":\"bad\"}") // a key missing: not a planting
        store.setText(farm, CropsDomains.PLANTINGS, "index", "[\"A\",\"bad\",\"missing\",\"index\",\"B\"]")
        assertEquals(listOf(a, b), plantings.plantings(farm).first())

        val c = planting(id = "C")
        plantings.add(farm, c)
        assertEquals("[\"A\",\"B\",\"C\"]", text("index"))
        assertEquals(listOf(a, b, c), plantings.plantings(farm).first())
    }

    @Test
    fun anIndexThatIsNotAnArrayOfStringsReadsAsNone() = runBlocking {
        plantings.add(farm, planting(id = "A"))
        for (index in listOf("{}", "[1]", "not json", "[\"A\"] x")) {
            store.setText(farm, CropsDomains.PLANTINGS, "index", index)
            assertEquals(index, emptyList<Planting>(), plantings.plantings(farm).first())
        }
    }

    /** iOS `Codable`: a wrong JSON type or a missing required key is unreadable; unknown keys and nulls are fine. */
    @Test
    fun decodeReadsAsSwiftsDecoderDoes() {
        val good = planting(id = "A", fertilizerId = "(O)465", quantity = 3)
        assertEquals(good, Planting.decode(good.encode()))
        val nulls = "{\"cropItemId\":\"x\",\"id\":\"A\",\"location\":\"outdoor\",\"extra\":[1]," +
                "\"modifiers\":{\"agriculturist\":true,\"fertilizerId\":null,\"paddyNearWater\":false}," +
                "\"plantedOn\":{\"day\":3,\"season\":\"summer\",\"year\":2},\"quantity\":null}"
        assertEquals(
                Planting("A", "x", Planting.PlantedOn(3, "summer", 2), Planting.Modifiers(null, true, false), "outdoor", null),
                Planting.decode(nulls),
        )
        for (bad in listOf(
                nulls.replace("\"day\":3", "\"day\":\"3\""),
                nulls.replace("\"agriculturist\":true", "\"agriculturist\":1"),
                nulls.replace("\"id\":\"A\",", ""),
                nulls.replace("\"cropItemId\":\"x\"", "\"cropItemId\":7"),
                nulls.replace(",\"paddyNearWater\":false", ""),
                "$nulls x",
                "[]",
        )) {
            assertNull(bad, Planting.decode(bad))
        }
    }

    /** The `tracker_progress` flow emits on any write of the domain; the plantings list emits only when it changes. */
    @Test
    fun aHarvestedTickDoesNotReEmitThePlantings() = runBlocking {
        val planting = planting()
        plantings.add(farm, planting)
        val seen = mutableListOf<List<Planting>>()
        val job = room.scope(Dispatchers.IO).launch { plantings.plantings(farm).collect { synchronized(seen) { seen += it } } }
        withTimeout(10_000) { while (synchronized(seen) { seen.isEmpty() }) delay(10) }
        plantings.setHarvested(farm, planting.id, true)
        val second = planting(id = "B")
        plantings.add(farm, second)
        withTimeout(10_000) { while (synchronized(seen) { seen.size < 2 }) delay(10) }
        job.cancel()
        assertEquals(listOf(listOf(planting), listOf(planting, second)), synchronized(seen) { seen.toList() })
    }

    /**
     * The lock: two stores on one farm add at once on two real threads. A Room query callback holds each fresh domain
     * read inside `add` until both writers have read (`HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`).
     * Under the per-farm lock the second `add` reads only after the first wrote its index, so both ids end in it.
     * Without the lock both read an empty index and each writes only its own id: the second write drops the first.
     *
     * Its own database (two threads, a query callback) and `io` on a two-thread pool, never [RoomTestDb.io] (one
     * thread, which would queue the second writer behind the first).
     */
    @Test
    fun twoAddsOnTwoThreadsKeepBothInTheIndex() {
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
                .allowMainThreadQueries()
                .setQueryCallback({ sql, _ ->
                    if (sql.startsWith(DOMAIN_READ) && reads.count > 0) {
                        reads.countDown()
                        reads.await(1, TimeUnit.SECONDS)
                    }
                }, Runnable::run)
                .build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingFarm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            val ids = listOf("A", "B")
            val calls = ids.map { id ->
                // One store per writer, as two screens on two tabs: they share only the process-wide lock.
                val writer = PlantingsStore(
                        FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO),
                )
                pool.submit { runBlocking(Dispatchers.IO) { writer.add(racingFarm, planting(id = id)) } }
            }
            calls.forEach { it.get(20, TimeUnit.SECONDS) }

            val reader = PlantingsStore(FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO))
            val stored = runBlocking { reader.plantings(racingFarm).first().map { it.id } }
            assertEquals(ids.toSet(), stored.toSet())
            assertEquals(2, stored.size)
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    private companion object {
        /** `TrackerProgressDao.observeDomain`, the fresh read inside [PlantingsStore.add]. */
        const val DOMAIN_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND playerId = ?"
    }
}
