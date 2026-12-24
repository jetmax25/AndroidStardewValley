package com.pickledgames.stardewvalleyguide.assistant

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
import kotlin.coroutines.CoroutineContext

/** iOS `AssistantTodayContextTests` at `034ccf35`, over an in-memory Room farm and the real tables. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AssistantFarmContextTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val app: Context = ApplicationProvider.getApplicationContext()
    private val preferences = app.getSharedPreferences("assistant-context-test", Context.MODE_PRIVATE)
    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    }
    private val guideData = GuideDataTestFiles.guideData()
    private val coop by lazy { CoopPlayers(store, ActivePlayerPreference(preferences), room.scope()) }
    private val source by lazy { AssistantFarmContext(store, guideData, ChecklistPlayer(coop)) }

    private fun farm(
        day: Int = 4,
        season: Season = Season.SPRING,
        year: Int = 2,
        island: Boolean = false,
        route: FarmRoute = FarmRoute.COMMUNITY_CENTER,
    ): Long = runBlocking {
        val id = room.db.getFarmDao().insertFarm(Farm("Hazel", FarmType.Standard))
        store.updateContext(
            id,
            FarmContext(day = day, season = season, year = year, gingerIslandUnlocked = island, route = route),
        )
        id
    }

    /** Every row of the farm and tracker tables. */
    fun dump(): List<String> = listOf("farms", "tracker_progress").flatMap { table ->
        val tables = room.db.query("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }.toList()
        }
        val name = tables.single { it.equals(table, ignoreCase = true) || it.equals(table.dropLast(1), ignoreCase = true) }
        room.db.query("SELECT * FROM $name", null).use { cursor ->
            generateSequence {
                if (cursor.moveToNext()) (0 until cursor.columnCount).joinToString("|") { "${cursor.getString(it)}" } else null
            }.toList()
        }
    }

    private fun read(): AssistantTodayContext = runBlocking { source.context()!! }

    private fun setContext(farmId: Long, change: (FarmContext) -> FarmContext) = runBlocking {
        store.updateContext(farmId, change)
    }

    @Test
    fun testSpring4Year2ListsKentsBirthdayWithLovedGiftIDs() {
        farm()
        val context = read()
        assertEquals("Spring 4, Year 2", context.dateText)
        assertEquals("Hazel Farm", context.farmName)
        val kent = context.birthdays.single { it.name == "Kent" }
        assertFalse(kent.lovedGifts.isEmpty())
        val graph = runBlocking { guideData.itemGraph() }
        for (gift in kent.lovedGifts) assertEquals(gift.name, graph.item(gift.id)?.name)
        assertTrue("Kent" in context.notGiftedThisWeek)
    }

    @Test
    fun testSpring4Year1OmitsKent() {
        farm(year = 1)
        val context = read()
        assertFalse("Kent" in context.notGiftedThisWeek)
        assertTrue(context.birthdays.isEmpty())
    }

    @Test
    fun testTheBundleItemsFollowTheFarmSeason() {
        val id = farm()
        val spring = read().bundleItems
        setContext(id) { it.copy(season = Season.SUMMER) }
        val summer = read().bundleItems
        assertFalse(spring.isEmpty())
        assertFalse(summer.isEmpty())
        assertNotEquals(spring.map { it.item.id }, summer.map { it.item.id })
        assertTrue(spring.any { it.item.id == EEL })
        assertFalse(summer.any { it.item.id == EEL })
        val graph = runBlocking { guideData.itemGraph() }
        assertTrue(spring.all { graph.sources(it.item.id, Season.SPRING).isNotEmpty() })
        assertTrue(summer.all { graph.sources(it.item.id, Season.SUMMER).isNotEmpty() })
    }

    @Test
    fun testAnOpenFishBundleItemIsFlaggedAndADoneOneIsGone() {
        val id = farm()
        val eel = read().bundleItems.first { it.item.id == EEL }
        assertTrue(eel.isFish)
        assertEquals("Eel", eel.item.name)
        assertEquals("Night Fishing Bundle", eel.bundleName)
        assertFalse(read().bundleItems.first { it.item.name == "Daffodil" }.isFish)

        runBlocking { store.setCompleted(id, TrackerDomains.CC_STANDARD, "night-fishing-bundle.$EEL", true) }
        assertFalse(read().bundleItems.any { it.item.id == EEL })
    }

    @Test
    fun testSeasonOnlyItemsLeadYearRoundOnes() {
        farm()
        val items = read().bundleItems
        val graph = runBlocking { guideData.itemGraph() }
        fun yearRound(row: AssistantTodayContext.BundleItem) =
            graph.sources(row.item.id, Season.SPRING).any { it.seasons.isEmpty() || it.seasons.size == 4 }
        val first = items.indexOfFirst(::yearRound)
        assertTrue(first > 0)
        assertTrue(items.drop(first).all(::yearRound))
        assertTrue(items.indexOfFirst { it.item.name == "Eel" } < items.indexOfFirst { it.item.name == "Chub" })
    }

    @Test
    fun testARemixedFarmListsTheBundlesItsSlotsHold() {
        val id = farm(season = Season.SUMMER)
        val standard = read().bundleItems.map { it.item.id }
        assertTrue(COCONUT in standard)
        assertFalse(HOPS in standard)

        setContext(id) { it.copy(remixedBundles = true) }
        runBlocking {
            store.setText(id, CommunityCenterSlots.CC_REMIX, "slot.craft-room-6", "wild-medicine-bundle")
        }
        val untouched = dump()
        val remixed = read().bundleItems
        assertEquals("a remixed farm's read writes nothing", untouched, dump())
        assertEquals("Wild Medicine Bundle", remixed.first { it.item.id == HOPS }.bundleName)
        assertFalse(remixed.any { it.item.id == COCONUT })

        runBlocking { store.setCompleted(id, TrackerDomains.CC_REMIXED, "wild-medicine-bundle.$HOPS", true) }
        val before = dump()
        assertFalse(read().bundleItems.any { it.item.id == HOPS })

        assertEquals(before, dump())
        runBlocking {
            assertEquals(
                "wild-medicine-bundle",
                store.progress(id, CommunityCenterSlots.CC_REMIX).first().getValue("slot.craft-room-6").textValue,
            )
            assertEquals(setOf("wild-medicine-bundle.$HOPS"), store.completedIds(id, TrackerDomains.CC_REMIXED).first())
        }
    }

    @Test
    fun testTheJojaRouteListsNoBundleItems() {
        farm(route = FarmRoute.JOJA)
        assertTrue(read().bundleItems.isEmpty())
    }

    @Test
    fun testOpenToDosOverdueFirstAndDoneOnesGone() {
        val id = farm()
        val today = FarmDate(4, Season.SPRING, 2).absoluteDay
        var next = 0
        val todos = TodoStore(store, id, today = { today }, newId = { "t${next++}" })
        runBlocking {
            todos.add("Someday")
            todos.add("Water crops", dueDay = today, repeat = TodoRepeat.NONE)
            todos.add("Ship parsnips", linkedEntityId = "(O)24", dueDay = today - 1)
            todos.toggleDone(todos.add("Done already")!!.id)
        }

        val read = read().todos
        assertEquals(listOf("Ship parsnips", "Water crops", "Someday"), read.map { it.title })
        assertTrue(read[0].isOverdue)
        assertTrue(read[1].isDueToday)
        assertFalse(read[2].isDueToday)
        assertEquals(AssistantTodayContext.Item("(O)24", "Parsnip"), read[0].linkedItem)
    }

    @Test
    fun testNotGiftedSkipsAwayVillagersAndThisWeeksGifts() {
        val id = farm()
        val today = FarmDate(4, Season.SPRING, 2).absoluteDay
        runBlocking {
            store.setText(id, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail", "$today")
            store.setValue(id, TrackerDomains.FRIENDSHIP_HEARTS, "Haley", 6)
            store.setValue(id, TrackerDomains.FRIENDSHIP_HEARTS, "Sam", 2)
        }

        val names = read().notGiftedThisWeek
        assertFalse("Leo" in names)
        assertFalse("Abigail" in names)
        assertEquals(listOf("Haley", "Sam"), names.take(2))
        assertEquals("then by name", names.drop(2).sorted(), names.drop(2))
        assertTrue("Kent" in names)

        setContext(id) { it.copy(gingerIslandUnlocked = true) }
        assertTrue("Leo" in read().notGiftedThisWeek)
    }

    @Test
    fun heartsAreClampedBeforeTheyAreOrdered() {
        val id = farm()
        runBlocking {
            store.setValue(id, TrackerDomains.FRIENDSHIP_HEARTS, "Sam", 99)
            store.setValue(id, TrackerDomains.FRIENDSHIP_HEARTS, "Haley", 10)
        }
        assertEquals(listOf("Haley", "Sam"), read().notGiftedThisWeek.take(2))
    }

    @Test
    fun theContextIsBuiltOnTheDispatcher() {
        farm()
        var dispatched = 0
        val recording = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched++
                Dispatchers.Default.dispatch(context, block)
            }
        }
        runBlocking { AssistantFarmContext(store, guideData, ChecklistPlayer(coop), recording).context() }
        assertTrue(dispatched > 0)
    }

    @Test
    fun theViewedPlayersGiftsAndHeartsAreRead() {
        val id = farm()
        val today = FarmDate(4, Season.SPRING, 2).absoluteDay
        val farmhand = runBlocking { coop.addPlayer(id, "Robin") }
        val player = PlayerRecord.progressPlayerId(farmhand.id, id)
        runBlocking {
            store.setText(id, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail", "$today")
            store.setText(id, TrackerDomains.FRIENDSHIP_GIFTS, "Sam", "$today", player)
            store.setValue(id, TrackerDomains.FRIENDSHIP_HEARTS, "Haley", 6, player)
        }
        assertFalse("Abigail" in read().notGiftedThisWeek)
        assertTrue("Sam" in read().notGiftedThisWeek)

        runBlocking { coop.setViewedPlayer(id, farmhand.id) }
        val names = read().notGiftedThisWeek
        assertTrue("Abigail" in names)
        assertFalse("Sam" in names)
        assertEquals("Haley", names.first())
    }

    @Test
    fun testReadingTheContextWritesNothing() {
        val id = farm()
        val today = FarmDate(4, Season.SPRING, 2).absoluteDay
        runBlocking {
            TodoStore(store, id, today = { today }).add("Water crops", repeat = TodoRepeat.DAILY)
            store.setValue(id, TrackerDomains.FRIENDSHIP_HEARTS, "Haley", 99)
            store.setText(id, TrackerDomains.FRIENDSHIP_GIFTS, "Abigail", "0,$today")
        }
        val before = dump()
        val preferencesBefore = preferences.all.toMap()
        assertTrue(before.size > 1)

        read()

        assertEquals(before, dump())
        assertEquals(preferencesBefore, preferences.all)
    }

    @Test
    fun testNoFarmIsNil() {
        assertNull(runBlocking { source.context() })
    }

    private companion object {
        const val EEL = "(O)148"
        const val HOPS = "(O)304"
        const val COCONUT = "(O)88"
    }
}
