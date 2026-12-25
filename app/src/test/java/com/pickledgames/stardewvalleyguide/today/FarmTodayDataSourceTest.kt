package com.pickledgames.stardewvalleyguide.today

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crops.CropsDomains
import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoRepeat
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.notes.TodoToggle
import com.pickledgames.stardewvalleyguide.quests.QuestsDomains
import com.pickledgames.stardewvalleyguide.quests.specialOrderRows
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * ASV-125: the farm data source over an in-memory Room farm and the real bundled tables (iOS `AppShellTodayDataSource`
 * at `034ccf35`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmTodayDataSourceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("farm-today-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()

    @After
    fun close() = db.close()

    private suspend fun farm(context: FarmContext = FarmContext.NEW_FARM_DEFAULT): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, context)
        return store.farms().first().single { it.id == id }
    }

    private suspend fun source(farm: StoredFarm? = null) = FarmTodayDataSource(store, guideData, farm ?: farm())

    private fun day(season: Season, day: Int, year: Int = 1) = FarmDate(day, season, year)

    private suspend fun snapshot(date: FarmDate, time: Int = 900, farm: StoredFarm? = null): TodaySnapshot =
            source(farm).day(date).snapshot(time)

    // Birthdays

    @Test
    fun summer13ListsAlexWithHisLovedGiftsInSeasonFirst() = runBlocking {
        val snapshot = snapshot(day(Season.SUMMER, 13))
        val alex = snapshot.birthdays.single()
        assertEquals("Alex", alex.villagerId)
        assertEquals("Alex", alex.name)
        assertTrue(alex.canGiftToday)

        val graph = guideData.itemGraph()
        val loved = graph.lovedGiftItems("Alex")
        assertTrue(loved.isNotEmpty())
        assertEquals(loved.map { it.id }.toSet(), alex.lovedGifts.map { it.item.id }.toSet())
        val inSeason = alex.lovedGifts.takeWhile { it.inSeason }
        assertTrue("in-season gifts come first", alex.lovedGifts.drop(inSeason.size).none { it.inSeason })
        for (gift in alex.lovedGifts) {
            val item = graph.item(gift.item.id)!!
            assertEquals(gift.item.name, item.name)
            assertEquals(Season.SUMMER in FarmTodayDataSource.seasons(item), gift.inSeason)
        }
    }

    @Test
    fun kentsBirthdayIsListedFromYearTwo() = runBlocking {
        val year1 = snapshot(day(Season.SPRING, 4, 1))
        assertEquals(emptyList<String>(), year1.birthdays.map { it.villagerId })
        assertFalse(year1.locations!!.villagers.any { it.villagerId == "Kent" })

        val year2 = snapshot(day(Season.SPRING, 4, 2))
        assertEquals(listOf("Kent"), year2.birthdays.map { it.villagerId })
        assertTrue(year2.locations!!.villagers.any { it.villagerId == "Kent" })
    }

    @Test
    fun aGiftLoggedTodayClosesTheBirthdayGift() = runBlocking {
        val farm = farm()
        val date = day(Season.SUMMER, 13)
        store.setText(farm.id, TrackerDomains.FRIENDSHIP_GIFTS, "Alex", date.absoluteDay.toString())
        assertFalse(snapshot(date, farm = farm).birthdays.single().canGiftToday)
    }

    // Calendar

    @Test
    fun spring13IsTheEggFestivalWithTenClosures() = runBlocking {
        val snapshot = snapshot(day(Season.SPRING, 13))
        assertEquals(listOf(TodayFestival("egg-festival", "Egg Festival")), snapshot.festivals)
        assertEquals(
                listOf(
                        "Adventurer's Guild", "Blacksmith", "Carpenter's Shop", "Fish Shop", "Harvey's Clinic", "JojaMart",
                        "Marnie's Ranch", "Pierre's General Store", "The Stardrop Saloon", "Wizard's Tower",
                ),
                snapshot.shopClosures,
        )
    }

    @Test
    fun theCartComesOnItsDaysTheNightMarketAndTheDesertFestival() = runBlocking {
        val source = source()
        assertNotNull("Spring 5, a Friday", source.day(day(Season.SPRING, 5)).snapshot(900).travelingCart)
        assertNull("Spring 6, a Saturday", source.day(day(Season.SPRING, 6)).snapshot(900).travelingCart)
        assertNotNull("Winter 15, the Night Market", source.day(day(Season.WINTER, 15)).snapshot(900).travelingCart)
        val desert = source.day(day(Season.SPRING, 16)).snapshot(900)
        assertEquals(listOf(FarmTodayDataSource.DESERT_FESTIVAL_ID), desert.festivals.map { it.id })
        assertNotNull("Spring 16, a Tuesday at the Desert Festival", desert.travelingCart)
    }

    @Test
    fun theCartCountsStillNeededTravelingMerchantItems() = runBlocking {
        val farm = farm()
        val expected = guideData.bundles().rows.filter { it.variant == "standard" }
                .flatMap { b -> b.items.filter { it.travelingMerchant }.mapNotNull { it.itemId } }.toSet().size
        val cart = snapshot(day(Season.SPRING, 5), farm = farm).travelingCart!!
        assertTrue(cart.stillNeededItemCount > 0)
        assertEquals(expected, cart.stillNeededItemCount)
        assertEquals(cart.stillNeededItemCount, source(farm).stillNeededCartItemCount())
    }

    @Test
    fun spring7QueenOfSauceTeachesStirFry() = runBlocking {
        assertEquals(
                listOf(TodayQueenOfSauce(TodayItemRef("(O)606", "Stir Fry"), isRerun = false)),
                snapshot(day(Season.SPRING, 7)).queenOfSauce,
        )
    }

    // Where is everyone

    @Test
    fun spring1PierreIsAtHisShopAt900AndAbigailIsNotOutYetAt600() = runBlocking {
        val day = source().day(day(Season.SPRING, 1))
        assertEquals(TodayAggregator.sliderTimes.toSet(), day.inputs.locationsByTime.keys)
        assertEquals(121, day.inputs.locationsByTime.size)

        val at900 = day.snapshot(900).locations!!
        assertEquals(900, at900.time)
        assertEquals("Pierre's General Store", at900.villagers.single { it.villagerId == "Pierre" }.location)

        val at600 = day.snapshot(600).locations!!
        val abigail = at600.villagers.single { it.villagerId == "Abigail" }
        assertNull(abigail.location)
        assertEquals(TodayVillagerLocation.NOT_OUT_YET, abigail.locationText)
        assertEquals("everyone around is listed at every time", at900.villagers.map { it.villagerId }, at600.villagers.map { it.villagerId })
    }

    @Test
    fun theAggregatorOverTheSourceAgreesWithTheBuiltDay() = runBlocking {
        val farm = farm()
        val date = day(Season.SUMMER, 13)
        val viaAggregator = TodayAggregator(source(farm)).snapshot(date, 1230)
        assertEquals(viaAggregator, source(farm).day(date).snapshot(1230))
    }

    // Bundle items

    @Test
    fun spring1BundleItemsListParsnipUntilItIsChecked() = runBlocking {
        val farm = farm()
        val parsnip = snapshot(day(Season.SPRING, 1), farm = farm).bundleItems.single { it.item.id == "(O)24" }
        assertEquals(TodayBundleItem(TodayItemRef("(O)24", "Parsnip"), "Spring Crops Bundle"), parsnip)

        store.setCompleted(farm.id, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true)
        assertFalse(snapshot(day(Season.SPRING, 1), farm = farm).bundleItems.any { it.item.id == "(O)24" })
    }

    // Special orders (ASV-251)

    @Test
    fun aStoredDueDayListsTheOrderWithItsDaysLeft() = runBlocking {
        val farm = farm()
        val fall2 = day(Season.FALL, 2)
        assertEquals("no value, no order", emptyList<TodaySpecialOrder>(), source(farm).activeSpecialOrders(fall2))

        store.setValue(farm.id, QuestsDomains.ACTIVE_SPECIAL_ORDER, "a-curious-substance", 63)
        val order = source(farm).activeSpecialOrders(fall2).single()
        assertEquals("a-curious-substance", order.id)
        assertEquals(63, order.dueDay)
        assertEquals(6, order.daysLeft)
        assertEquals(order.name, guideData.specialOrderRows().single { it.id == "a-curious-substance" }.name)
        assertEquals(listOf(order), snapshot(fall2, farm = farm).specialOrders)
    }

    @Test
    fun anExpiredOrderIsReadButLeftOutOfTheSnapshot() = runBlocking {
        val farm = farm()
        val date = FarmDate(absoluteDay = 63)
        store.setValue(farm.id, QuestsDomains.ACTIVE_SPECIAL_ORDER, "a-curious-substance", 63)
        assertEquals(0, source(farm).activeSpecialOrders(date).single().daysLeft)
        assertEquals(emptyList<TodaySpecialOrder>(), snapshot(date, farm = farm).specialOrders)
    }

    /**
     * Two orders under way keep the loader's order (board, then in-game order: Island Ingredients is the town board's
     * 1st, A Curious Substance its 17th), not the store's (by id), the order they were started in or their due days.
     */
    @Test
    fun twoOrdersKeepTheLoadersOrder() = runBlocking {
        val farm = farm()
        val fall2 = day(Season.FALL, 2)
        store.setValue(farm.id, QuestsDomains.ACTIVE_SPECIAL_ORDER, "a-curious-substance", 60)
        store.setValue(farm.id, QuestsDomains.ACTIVE_SPECIAL_ORDER, "island-ingredients", 70)
        val expected = guideData.specialOrderRows().map { it.id }.filter { it == "a-curious-substance" || it == "island-ingredients" }
        assertEquals("the loader's own order", listOf("island-ingredients", "a-curious-substance"), expected)

        assertEquals(expected, source(farm).activeSpecialOrders(fall2).map { it.id })
        assertEquals(expected, snapshot(fall2, farm = farm).specialOrders.map { it.id })
    }

    @Test
    fun aFailingStoreGivesNoOrders() = runBlocking {
        val farm = farm()
        store.setValue(farm.id, QuestsDomains.ACTIVE_SPECIAL_ORDER, "a-curious-substance", 63)
        val source = FarmTodayDataSource(store, guideData, farm)
        db.close()
        assertEquals(emptyList<TodaySpecialOrder>(), source.activeSpecialOrders(day(Season.FALL, 2)))
        assertEquals(emptyList<TodaySpecialOrder>(), source.day(day(Season.FALL, 2)).snapshot(900).specialOrders)
    }

    // Crops ready (ASV-418)

    /** ASV-702: a day the bundled Bookseller table names reaches Today through the real calendar. */
    @Test
    fun spring11MayBringTheBookseller_andSpring10Not() = runBlocking {
        assertTrue(snapshot(day(Season.SPRING, 11)).booksellerMayVisit)
        assertFalse(snapshot(day(Season.SPRING, 10)).booksellerMayVisit)
    }

    private fun planting(id: String, cropItemId: String, plantedOn: FarmDate, quantity: Int? = null) = Planting(
            id = id,
            cropItemId = cropItemId,
            plantedOn = Planting.PlantedOn(plantedOn),
            modifiers = Planting.Modifiers(fertilizerId = null, agriculturist = false, paddyNearWater = false),
            location = "outdoor",
            quantity = quantity,
    )

    /** iOS `testPlantingsReadyFollowTheirHarvestDays`: Parsnip takes 4 days, Green Bean 10 and regrows every 3. */
    @Test
    fun testPlantingsReadyFollowTheirHarvestDays() = runBlocking {
        val farm = farm()
        val plantings = PlantingsStore(store)
        plantings.add(farm.id, planting("parsnip", "(O)24", day(Season.SPRING, 8), quantity = 10))
        plantings.add(farm.id, planting("harvested", "(O)24", day(Season.SPRING, 8)))
        plantings.add(farm.id, planting("bean", "(O)188", day(Season.SPRING, 1)))
        plantings.setHarvested(farm.id, "harvested", true)
        val source = source(farm)
        val ready = { d: Int -> runBlocking { source.day(day(Season.SPRING, d)).snapshot(900).cropsReady.map { it.plantingId } } }

        assertEquals("Green Bean's first harvest; the parsnips are a day off", listOf("bean"), ready(11))
        assertEquals(listOf("parsnip"), ready(12))
        assertEquals("left in the field: still ready", listOf("parsnip"), ready(13))
        assertEquals("the bean's next harvest date", listOf("parsnip", "bean"), ready(14))
        val parsnip = source.day(day(Season.SPRING, 12)).snapshot(900).cropsReady.first()
        assertEquals(TodayHarvest("parsnip", TodayItemRef("(O)24", "Parsnip"), 10), parsnip)
    }

    @Test
    fun aPlantingOfAnUnknownCropOrAnUnreadableRowIsSkipped() = runBlocking {
        val farm = farm()
        val plantings = PlantingsStore(store)
        plantings.add(farm.id, planting("unknown", "(O)999999", day(Season.SPRING, 1)))
        plantings.add(farm.id, planting("parsnip", "(O)24", day(Season.SPRING, 1)))
        plantings.add(farm.id, planting("badSeason", "(O)24", day(Season.SPRING, 1)).copy(
                plantedOn = Planting.PlantedOn(1, "Spring", 1)))
        store.setText(farm.id, CropsDomains.PLANTINGS, "broken", "{")
        store.setText(farm.id, CropsDomains.PLANTINGS, PlantingsStore.INDEX_ID,
                "[\"unknown\",\"broken\",\"parsnip\",\"badSeason\"]")

        val date = day(Season.SPRING, 5)
        assertEquals(listOf("parsnip"), source(farm).harvests(date).map { it.plantingId })
        assertEquals(listOf("parsnip"), snapshot(date, farm = farm).cropsReady.map { it.plantingId })
    }

    @Test
    fun aFailingStoreGivesNoCropsReady() = runBlocking {
        val farm = farm()
        PlantingsStore(store).add(farm.id, planting("parsnip", "(O)24", day(Season.SPRING, 1)))
        val source = FarmTodayDataSource(store, guideData, farm)
        db.close()
        assertEquals(emptyList<TodayHarvest>(), source.harvests(day(Season.SPRING, 5)))
    }

    // To-dos (ASV-429)

    /** Farm [farm]'s to-do store, its today the farm's own day. */
    private fun todoStore(farm: StoredFarm) = TodoStore(store, farm.id, today = { FarmDate.of(farm.context).absoluteDay })

    /** [runBlocking] that fails after [TODO_TIMEOUT] instead of hanging the run on a held to-do lock. */
    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TODO_TIMEOUT) { block() } }

    @Test
    fun testOverdueAndDueToDosAppearAndADoneOneDoesNot() = blocking {
        val farm = farm(FarmContext(day = 10, season = Season.SPRING, year = 1))
        val todos = todoStore(farm)
        val today = day(Season.SPRING, 10).absoluteDay
        todos.add("Someday")
        todos.add("Water crops", dueDay = today)
        todos.add("Ship parsnips", linkedEntityId = PARSNIP, dueDay = today - 1)
        todos.add("Pet the cat", repeat = TodoRepeat.WEEKLY)
        val done = todos.add("Done already", dueDay = today)!!
        assertEquals(TodoToggle.TICKED, todos.toggleDone(done.id))

        val shown = snapshot(day(Season.SPRING, 10), farm = farm).todos
        assertEquals(listOf("Ship parsnips", "Water crops", "Pet the cat"), shown.map { it.title })
        assertTrue(shown[0].isOverdue)
        assertEquals("Parsnip", shown[0].linkedItem?.name)
        assertTrue("a never-ticked weekly task with no due day reads due today", shown[2].isDueToday)
    }

    @Test
    fun openToDosRankOverdueThenDueTodayThenTheRest_eachInTheStoresOrder() = blocking {
        val farm = farm(FarmContext(day = 10, season = Season.SPRING, year = 1))
        val todos = todoStore(farm)
        val today = day(Season.SPRING, 10).absoluteDay
        todos.add("Later A", dueDay = today + 3)
        todos.add("Due A", dueDay = today)
        todos.add("Late A", dueDay = today - 2)
        todos.add("Someday")
        todos.add("Due B", dueDay = today)
        todos.add("Late B", dueDay = today - 1)
        todos.add("Later B", dueDay = today + 1)

        val entries = source(farm).todos(day(Season.SPRING, 10))
        assertEquals(
                listOf("Late A", "Late B", "Due A", "Due B", "Later A", "Someday", "Later B"),
                entries.map { it.title },
        )
        assertEquals(listOf(true, true, false, false, false, false, false), entries.map { it.isOverdue })
        assertEquals(listOf(false, false, true, true, false, false, false), entries.map { it.isDueToday })
        assertEquals("the aggregator keeps the overdue and due ones", entries.take(4),
                snapshot(day(Season.SPRING, 10), farm = farm).todos)
    }

    @Test
    fun aNeverTickedWeeklyToDoShowsTodayAndSevenDaysLater_andNotBetweenOrBefore() = blocking {
        val farm = farm(FarmContext(day = 10, season = Season.SPRING, year = 1))
        todoStore(farm).add("Pet the cat", repeat = TodoRepeat.WEEKLY)
        val source = source(farm)
        fun titlesOn(spring: Int) = blocking { source.day(day(Season.SPRING, spring)).snapshot(900).todos.map { it.title } }

        assertEquals(listOf("Pet the cat"), titlesOn(10))
        assertEquals(listOf("Pet the cat"), titlesOn(17))
        assertEquals(listOf("Pet the cat"), titlesOn(24))
        assertEquals(emptyList<String>(), titlesOn(11))
        assertEquals(emptyList<String>(), titlesOn(16))
        assertEquals("never before the farm's own day", emptyList<String>(), titlesOn(3))
    }

    @Test
    fun anItemLinkResolvesToItsItem_andABundleOrQuestLinkToNone() = blocking {
        val farm = farm(FarmContext(day = 10, season = Season.SPRING, year = 1))
        val todos = todoStore(farm)
        val today = day(Season.SPRING, 10).absoluteDay
        todos.add("Ship parsnips", linkedEntityId = PARSNIP, dueDay = today)
        todos.add("Finish the bundle", linkedEntityId = "bundle:Spring Crops", dueDay = today)
        todos.add("Do the quest", linkedEntityId = "quest:1", dueDay = today)
        todos.add("Unknown item", linkedEntityId = "(O)0-no-such-item", dueDay = today)

        val entries = source(farm).todos(day(Season.SPRING, 10)).associateBy { it.title }
        assertEquals(TodayItemRef(PARSNIP, "Parsnip"), entries.getValue("Ship parsnips").linkedItem)
        assertNull(entries.getValue("Finish the bundle").linkedItem)
        assertNull(entries.getValue("Do the quest").linkedItem)
        assertNull(entries.getValue("Unknown item").linkedItem)
    }

    @Test
    fun aFailingStoreGivesNoToDos() = blocking {
        val farm = farm(FarmContext(day = 10, season = Season.SPRING, year = 1))
        todoStore(farm).add("Water crops", dueDay = day(Season.SPRING, 10).absoluteDay)
        val source = FarmTodayDataSource(store, guideData, farm)
        db.close()
        assertEquals(emptyList<TodayTodo>(), source.todos(day(Season.SPRING, 10)))
    }

    // Stores that ship later

    @Test
    fun laterStoresAreEmpty() = runBlocking {
        val source = source()
        val date = day(Season.SPRING, 1)
        assertEquals(emptyList<TodayHarvest>(), source.harvests(date))
        assertEquals(emptyList<TodayTodo>(), source.todos(date))
        assertEquals(emptyList<TodayGoalItem>(), source.goalItems(date))
    }

    // Threads and errors

    @Test
    fun buildRunsOffTheMainThread() = runBlocking {
        val source = source()
        val seen = mutableListOf<Boolean>()
        source.day(day(Season.SPRING, 1)) { onMain -> synchronized(seen) { seen += onMain } }
        assertEquals(listOf(false), seen)

        // The probe itself tells the main thread apart: a build called here, on the test's main thread, reports it.
        val gathered = source.gather(day(Season.SPRING, 1))
        FarmTodayDataSource.build(gathered, day(Season.SPRING, 1)) { seen += it }
        assertEquals(listOf(false, true), seen)
    }

    @Test
    fun aFailingStoreGivesEmptyAnswersInsteadOfThrowing() = runBlocking {
        val farm = farm()
        val source = FarmTodayDataSource(store, guideData, farm)
        db.close()
        val snapshot = source.day(day(Season.SUMMER, 13)).snapshot(900)
        assertEquals(emptyList<TodayBundleItem>(), snapshot.bundleItems)
        assertFalse("a failed gift read is not giftable", snapshot.birthdays.single().canGiftToday)
        assertEquals("the tables still answer", "Alex", snapshot.birthdays.single().villagerId)
    }

    @Test
    fun failedHeartsAndEventsSeenReadsStillResolveTheSchedules() = runBlocking {
        val farm = farm()
        val source = FarmTodayDataSource(store, guideData, farm)
        // Every farm read now fails: hearts and heart events seen fall back to none, not to no resolver.
        db.close()
        val at900 = source.day(day(Season.SPRING, 1)).snapshot(900).locations!!
        assertEquals("Pierre's General Store", at900.villagers.single { it.villagerId == "Pierre" }.location)
    }

    @Test
    fun aFailedItemGraphBlanksOnlyTheQueenOfSauceRecipe() = runBlocking {
        // Museum.json feeds only the item graph: without it the graph fails and the calendar's other tables answer.
        val tables = GuideDataTestFiles.assetsDir
        val noGraph = GuideData(GuideDataSource { path ->
            if (path == "Museum.json") throw java.io.IOException("no museum") else File(tables, path).inputStream()
        })
        val source = FarmTodayDataSource(store, noGraph, farm())
        val spring7 = source.day(day(Season.SPRING, 7)).snapshot(900)
        assertEquals(listOf(TodayQueenOfSauce(null, isRerun = false)), spring7.queenOfSauce)
        val spring13 = source.day(day(Season.SPRING, 13)).snapshot(900)
        assertEquals(listOf(TodayFestival("egg-festival", "Egg Festival")), spring13.festivals)
        assertEquals(10, spring13.shopClosures.size)
    }

    private companion object {
        const val PARSNIP = "(O)24"
        const val TODO_TIMEOUT = 10_000L
    }
}
