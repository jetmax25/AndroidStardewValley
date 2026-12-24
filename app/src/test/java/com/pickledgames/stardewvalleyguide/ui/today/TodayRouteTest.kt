package com.pickledgames.stardewvalleyguide.ui.today

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomains
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.NotesSource
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.TodayDependencies
import com.pickledgames.stardewvalleyguide.today.TodayViewModel
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * ASV-136: the host's real Today dependencies ([todayDependencies], [loadTodayDay], [todayItemSprite]) over an
 * in-memory Room farm and the shipped tables.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TodayRouteTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db

    /** The view models a test builds, cleared before [room] closes the database. */
    private val viewModels = ViewModelStore()
    private val preferences = context.getSharedPreferences("today-route-test", Context.MODE_PRIVATE)
    private val guide = GuideDataTestFiles.guideData()

    /** What the store's clock does when Next day reads it, between clearing the dailies and writing the date. */
    private var onClock: () -> Unit = {}
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined) {
        onClock()
        0L
    }

    @After
    fun clearViewModels() = viewModels.clear()

    /** A view model over the real dependencies, followed as the shown screen follows it. */
    private fun shownModel(key: String = "today"): TodayViewModel {
        val owner = object : ViewModelStoreOwner {
            override val viewModelStore = viewModels
        }
        val factory = viewModelFactory { initializer { TodayViewModel(dependencies()) } }
        val model = ViewModelProvider.create(owner, factory)[key, TodayViewModel::class]
        model.viewModelScope.launch { model.followChanges() }
        return model
    }

    private fun dependencies(): TodayDependencies = todayDependencies(store, guide, preferences) { null }

    private suspend fun farm(context: FarmContext): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Sunny", FarmType.Standard))
        store.updateContext(id, context)
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
        return store.farms().first().single { it.id == id }
    }

    private suspend fun storedDate(farmId: Long): FarmDate =
        FarmDate.of(store.farms().first().single { it.id == farmId }.context)

    // Sprites

    @Test
    fun everyVillagerNameResolvesToAFaceSprite() = runBlocking {
        val sprite = todayItemSprite(guide.itemGraph())
        val villagers = guide.villagers().rows
        assertTrue(villagers.isNotEmpty())
        val faceless = villagers.map { it.name }.filter { SpriteResolver.find(context, sprite(null, it)) == null }
        assertEquals("villagers with no face sprite", emptyList<String>(), faceless)
    }

    @Test
    fun anItemIdMapsToItsItemsJsonSpriteKey_andAnUnknownOneToTheBlankFrame() = runBlocking {
        val graph = guide.itemGraph()
        val sprite = todayItemSprite(graph)
        val breakfast = graph.item("(O)201")!!
        assertNotNull(breakfast.spriteKey)
        assertEquals(breakfast.spriteKey, sprite("(O)201", "Complete Breakfast"))
        assertNotNull("the key resolves to an exported drawable", SpriteResolver.find(context, sprite("(O)201", "x")))
        assertNull(sprite("(O)0-no-such-item", "Complete Breakfast"))
        assertNull("before the graph is read, an item draws the blank frame", todayItemSprite(null)("(O)201", "x"))
        assertEquals("Alex", todayItemSprite(null)(null, "Alex"))
    }

    // Next day

    @Test
    fun nextDayClearsTheDailiesAndWritesTheDate_evenWhenItsCallerIsCancelledHalfWay() = runBlocking {
        DailyDomains.register(DAILY)
        val farm = farm(FarmContext(day = 13, season = Season.SUMMER, year = 1))
        store.setCompleted(farm.id, DAILY, "watered", true)
        lateinit var job: Job
        // Cancel the caller after the dailies are cleared and before the date is written.
        onClock = { job.cancel() }
        job = launch { dependencies().advanceDay(farm.id) }
        job.join()
        onClock = {}
        assertTrue(job.isCancelled)
        assertEquals(emptySet<String>(), store.completedIds(farm.id, DAILY).first())
        assertEquals(FarmDate(14, Season.SUMMER, 1), storedDate(farm.id))
    }

    @Test
    fun theSameCancellationStopsABareAdvanceDayHalfWay_soTheTestAboveCanFail() = runBlocking {
        DailyDomains.register(DAILY)
        val farm = farm(FarmContext(day = 13, season = Season.SUMMER, year = 1))
        store.setCompleted(farm.id, DAILY, "watered", true)
        lateinit var job: Job
        onClock = { job.cancel() }
        job = launch { store.advanceDay(farm.id) }
        job.join()
        onClock = {}
        assertEquals(emptySet<String>(), store.completedIds(farm.id, DAILY).first())
        assertEquals("the date was never written", FarmDate(13, Season.SUMMER, 1), storedDate(farm.id))
    }

    // The day

    @Test
    fun loadDayReadsTheStoredCurrentFarm() = runBlocking {
        farm(FarmContext(day = 13, season = Season.SUMMER, year = 1))
        val day = dependencies().loadDay(FarmDate(13, Season.SUMMER, 1), ProgressScope.HOST)
        assertEquals(listOf("Alex"), day.snapshot(900).birthdays.map { it.villagerId })
    }

    @Test
    fun loadDayWithNoFarmIsAnEmptyDay() = runBlocking {
        val day = loadTodayDay(store, guide, FarmDate(13, Season.SUMMER, 1))
        assertEquals(FarmDate(13, Season.SUMMER, 1), day.date)
        assertEquals(emptyList<Any>(), day.snapshot(900).birthdays)
    }

    // Forage boxes

    @Test
    fun theBatchedForageBoxesMatchTheOneByOneBoxes_andAToggleIsStored() = runBlocking {
        val farm = farm(FarmContext.NEW_FARM_DEFAULT)
        val dependencies = dependencies()
        val ids = listOf(DAFFODIL, LEEK, "(O)0-no-such-item")
        val batched = dependencies.forageCheckOffs(farm, ids)
        assertEquals(ids.toSet(), batched.keys)
        for (id in ids) assertEquals(id, dependencies.forageCheckOff(farm, id)?.isDone, batched[id]?.isDone)
        assertNull(batched["(O)0-no-such-item"])

        assertFalse(batched.getValue(DAFFODIL)!!.isDone)
        batched.getValue(DAFFODIL)!!.toggle()
        assertTrue(dependencies.forageCheckOffs(farm, listOf(DAFFODIL)).getValue(DAFFODIL)!!.isDone)
        assertTrue(store.completedIds(farm.id, TrackerDomains.CC_STANDARD).first().isNotEmpty())
    }

    // Writes made while Today stays shown (ASV-671: a detail page beside it)

    /** Idles the main looper until [done], for what Room's own threads deliver. */
    private fun await(done: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!done()) {
            assertTrue("timed out", System.nanoTime() < deadline)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun settle() = repeat(30) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(10)
    }

    @Test
    fun aCheckOffMadeElsewhereShowsOnToday_withNoResume_andLoadsOnce() {
        val farm = runBlocking { farm(FarmContext.NEW_FARM_DEFAULT) }
        val real = dependencies()
        var emissions = 0
        room.scope(Dispatchers.Main).launch { store.currentFarmChanges().collect { emissions++ } }
        val model = shownModel()
        fun box() = model.state.value.forage.firstOrNull { it.id == DAFFODIL }?.isDone
        await { box() == false && model.state.value.snapshot != null }
        settle()
        assertEquals(0, emissions)
        runBlocking { real.forageCheckOff(farm, DAFFODIL)!!.toggle() }
        await { box() == true }
        settle()
        assertEquals("a load writes nothing, so nothing loops", 1, emissions)
    }

    /** The box was read unticked and ticked elsewhere before its write: the store writes nothing. */
    @Test
    fun aForageBoxReadBeforeAWriteElsewhereDoesNotUndoIt() = runBlocking {
        val farm = farm(FarmContext.NEW_FARM_DEFAULT)
        val dependencies = dependencies()
        val box = dependencies.forageCheckOff(farm, DAFFODIL)!!
        dependencies.forageCheckOff(farm, DAFFODIL)!!.toggle()
        box.toggle()
        assertTrue(dependencies.forageCheckOff(farm, DAFFODIL)!!.isDone)
    }

    @Test
    fun aTapOnAnOpenToDosBoxNeverUnticksOneDoneElsewhere() {
        val farm = runBlocking { farm(FarmContext.NEW_FARM_DEFAULT) }
        val todos = TodoStore(store, farm.id, today = { NotesSource.dayOf(farm) })
        val id = runBlocking { todos.add("Water", dueDay = NotesSource.dayOf(farm))!!.id }
        val model = shownModel()
        fun rows() = model.state.value.snapshot?.todos?.map { it.id }
        await { rows() == listOf(id) }
        // Done elsewhere, and the box tapped before the row has left.
        runBlocking { todos.toggleDone(id) }
        model.toggleTodo(id)
        await { rows() == emptyList<String>() }
        settle()
        assertTrue(runBlocking { todos.task(id)!!.isDone })
    }

    private companion object {
        const val DAILY = "asv136.route.daily"
        const val DAFFODIL = "(O)18"
        const val LEEK = "(O)20"
    }
}
