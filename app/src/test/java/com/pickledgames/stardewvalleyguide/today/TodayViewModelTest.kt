package com.pickledgames.stardewvalleyguide.today

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.advancedOneDay
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.FileGuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import java.io.IOException
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import com.pickledgames.stardewvalleyguide.ui.shell.ContentPackApplier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The current farm as `FarmStore.currentFarm()` gives it, and Next day with [advancedOneDay] (iOS `FakeFarmContext`).
 * [advanceDay] reads the farm before it suspends and writes after, as `FarmStore.advanceDay` does, so two overlapping
 * calls would lose a day.
 */
private class FakeFarm(context: FarmContext, name: String = "Hazel") {
    val flow = MutableStateFlow<StoredFarm?>(StoredFarm(1, name, context))
    var advanceGate: CompletableDeferred<Unit>? = null
    var advanceFails = false
    var advances = 0

    val current: StoredFarm get() = flow.value!!

    suspend fun advanceDay(id: Long) {
        advances++
        val farm = flow.value?.takeIf { it.id == id } ?: return
        advanceGate?.await()
        if (advanceFails) throw IOException("disk full")
        flow.value = farm.copy(context = farm.context.advancedOneDay())
    }

    fun update(context: FarmContext) {
        flow.value = current.copy(context = context)
    }

    fun switchTo(id: Long, name: String, context: FarmContext) {
        flow.value = StoredFarm(id, name, context)
    }
}

/** The villagers of the shipped tables and nothing else (iOS `GuideTodayDataSource`). */
private class GuideTodayDataSource(private val guide: GuideData) : TodayDataSource {
    override suspend fun gingerIslandUnlocked() = false
    override suspend fun villagers() = guide.villagers().rows.map { TodayVillager(it.id, it.name, it.birthday, emptyList()) }
    override suspend fun canGift(villagerId: String, day: FarmDate) = true
    override suspend fun calendar(day: FarmDate) = TodayCalendarDay.EMPTY
    override suspend fun stillNeededCartItemCount() = 0
    override suspend fun villagerLocations(day: FarmDate, time: Int) = emptyList<TodayVillagerLocation>()
    override suspend fun openBundleItems() = emptyList<TodayBundleItemSource>()
    override suspend fun harvests(day: FarmDate) = emptyList<TodayHarvest>()
    override suspend fun activeSpecialOrders(day: FarmDate) = emptyList<TodaySpecialOrder>()
    override suspend fun todos(day: FarmDate) = emptyList<TodayTodo>()
    override suspend fun goalItems(day: FarmDate) = emptyList<TodayGoalItem>()
}

/** Fixed values (iOS `StubTodayDataSource`); schedules are looked up by time, as the resolver answers them. */
private class StubTodayDataSource : TodayDataSource {
    var villagerRows: List<TodayVillager> = emptyList()

    /** villager id, name, [(time, place)] ascending. */
    var schedules: List<Triple<String, String, List<Pair<Int, String>>>> = emptyList()
    var todoRows: List<TodayTodo> = emptyList()
    var goalRows: List<TodayGoalItem> = emptyList()
    val locationTimes = mutableListOf<Int>()

    override suspend fun gingerIslandUnlocked() = false
    override suspend fun villagers() = villagerRows
    override suspend fun canGift(villagerId: String, day: FarmDate) = true
    override suspend fun calendar(day: FarmDate) = TodayCalendarDay.EMPTY
    override suspend fun stillNeededCartItemCount() = 0
    override suspend fun villagerLocations(day: FarmDate, time: Int): List<TodayVillagerLocation> {
        locationTimes += time
        return schedules.map { (id, name, entries) -> TodayVillagerLocation(id, name, entries.lastOrNull { it.first <= time }?.second) }
    }
    override suspend fun openBundleItems() = emptyList<TodayBundleItemSource>()
    override suspend fun harvests(day: FarmDate) = emptyList<TodayHarvest>()
    override suspend fun activeSpecialOrders(day: FarmDate) = emptyList<TodaySpecialOrder>()
    override suspend fun todos(day: FarmDate) = todoRows
    override suspend fun goalItems(day: FarmDate) = goalRows
}

/** A `loadDay` over [source], as the host's: every slider step gathered. */
private fun loadDay(source: TodayDataSource): suspend (FarmDate) -> TodayDay =
        { date -> TodayDay(date, TodayAggregator(source).inputs(date, TodayAggregator.sliderTimes)) }

/**
 * Holds each `loadDay` call until the test finishes it (iOS `GatedDayLoader`). The wait ignores cancellation, like
 * iOS's checked continuation, so a superseded load really lands late and only the generation check drops it.
 */
private class GatedDayLoader {
    val pending = mutableListOf<Pair<FarmDate, Continuation<TodayDayInputs>>>()

    val load: suspend (FarmDate) -> TodayDay = { date ->
        TodayDay(date, suspendCoroutine { pending += date to it })
    }

    fun finish(index: Int, inputs: TodayDayInputs) = pending[index].second.resume(inputs)
}

private fun inputs(todos: List<TodayTodo> = emptyList()) = TodayDayInputs(
        gingerIslandUnlocked = false, villagers = emptyList(), giftable = emptySet(), calendar = TodayCalendarDay.EMPTY,
        stillNeededCartItemCount = 0, locationsByTime = emptyMap(), openBundleItems = emptyList(), harvests = emptyList(),
        specialOrders = emptyList(), todos = todos,
)

private fun todo(id: String, overdue: Boolean = false, item: TodayItemRef? = null) =
        TodayTodo(id, id, isOverdue = overdue, isDueToday = !overdue, linkedItem = item)

private fun date(season: Season, day: Int, year: Int = 1) = FarmContext(day = day, season = season, year = year)

/**
 * ASV-126: ports iOS `TodayViewModelTests.swift` (`034ccf35`, lines 109-283) and the view-model cases of
 * `TodayScreenTests.swift` by name, except the UIKit-specific ones (bar title, tracking screen, window repaint,
 * caption height: ASV-134/135 own the screen). Facts come from the shipped tables and counts are literals read from
 * them, so a test never re-applies the filter it checks. Extra cases cover Next day's busy guard, re-reads on a farm
 * switch, and failing data sources (no uncaught coroutine exception: [uncaught] is checked after every test).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TodayViewModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var preferences: SharedPreferences
    private val opened = mutableListOf<String>()
    private val uncaught = mutableListOf<Throwable>()
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        preferences = context.getSharedPreferences("today-view-model-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
    }

    @After
    fun tearDown() {
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        Dispatchers.resetMain()
        assertEquals("uncaught coroutine exceptions", emptyList<Throwable>(), uncaught)
    }

    private fun dependencies(
            farm: Flow<StoredFarm?>,
            advanceDay: suspend (Long) -> Unit = {},
            load: suspend (FarmDate) -> TodayDay = loadDay(GuideTodayDataSource(guide)),
            guideData: GuideData = guide,
            forageCheckOff: suspend (StoredFarm, String) -> TodayCheckOff? = { _, _ -> null },
            changes: Flow<Unit> = emptyFlow(),
            toggleTodo: suspend (String) -> Unit = { opened += "todo:$it" },
            isTodoDone: suspend (String) -> Boolean = { false },
    ) = TodayDependencies(
            farm = farm,
            guideData = guideData,
            advanceDay = advanceDay,
            loadDay = { date, _ -> load(date) },
            sliderPreferences = preferences,
            forageCheckOff = forageCheckOff,
            changes = changes,
            toggleTodo = toggleTodo,
            isTodoDone = isTodoDone,
            toggleGoalItem = { kind, id -> opened += "goal:$kind:$id" },
            openVillager = { opened += "villager:$it" },
            openCrops = { opened += "crops" },
            openFishing = { opened += "fishing" },
            openItem = { opened += "item:$it" },
            openTodo = { opened += "editor:$it" },
            openFestival = { opened += "festival:$it" },
            openSchedule = { id, name -> opened += "schedule:$id:$name" },
    )

    private fun make(
            context: FarmContext,
            load: suspend (FarmDate) -> TodayDay = loadDay(GuideTodayDataSource(guide)),
            forageCheckOff: suspend (StoredFarm, String) -> TodayCheckOff? = { _, _ -> null },
    ): Pair<TodayViewModel, FakeFarm> {
        val farm = FakeFarm(context)
        val model = TodayViewModel(dependencies(farm.flow, farm::advanceDay, load, forageCheckOff = forageCheckOff))
        return model to farm
    }

    private fun loaded(source: TodayDataSource, context: FarmContext = date(Season.SPRING, 4)): Pair<TodayViewModel, FakeFarm> {
        val made = make(context, loadDay(source))
        settle(made.first)
        return made
    }

    private fun settle(model: TodayViewModel) = runBlocking { model.waitForLoad() }

    private val TodayViewModel.now: TodayUiState get() = state.value

    // ASV-671: writes made while Today stays shown

    @Test
    fun aChangeKeepsTheCardsShownWhileTheDayIsReadAgain() {
        val changes = MutableSharedFlow<Unit>()
        val loader = GatedDayLoader()
        val farm = FakeFarm(date(Season.SPRING, 4))
        val model = TodayViewModel(dependencies(farm.flow, load = loader.load, changes = changes))
        loader.finish(0, inputs(listOf(todo("first"))))
        settle(model)
        val following = CoroutineScope(Dispatchers.Main).launch { model.followChanges() }
        runBlocking { changes.emit(Unit) }
        assertEquals(2, loader.pending.size)
        assertEquals("kept while loading", listOf("first"), model.now.snapshot?.todos?.map { it.id })
        loader.finish(1, inputs(listOf(todo("second"))))
        settle(model)
        assertEquals(listOf("second"), model.now.snapshot?.todos?.map { it.id })
        following.cancel()
    }

    /** The row shows unchecked and the item was ticked elsewhere since: the tap asks for ticked, so writes nothing. */
    @Test
    fun aTapOnAForageBoxSetsWhatItAskedForAndNeverFlipsBlind() {
        var stored = false
        var writes = 0
        val (model, _) = make(date(Season.SPRING, 4), forageCheckOff = { _, _ ->
            TodayCheckOff(stored) {
                writes++
                stored = !stored
            }
        })
        settle(model)
        val id = model.now.forage.first().id
        assertEquals(false, model.now.forage.first().isDone)
        stored = true
        model.toggleForage(id)
        settle(model)
        assertEquals(0, writes)
        assertEquals("and the box now shows it", true, model.now.forage.first().isDone)
        model.toggleForage(id)
        settle(model)
        assertEquals(1, writes)
        assertEquals(false, stored)
    }

    /** Two taps before the first has written: the second reads after it, so one write. */
    @Test
    fun twoQuickTapsOnAForageBoxWriteOnce() {
        var stored = false
        var writes = 0
        var gate: CompletableDeferred<Unit>? = null
        val (model, _) = make(date(Season.SPRING, 4), forageCheckOff = { _, _ ->
            val read = stored
            gate?.await()
            TodayCheckOff(read) {
                writes++
                stored = !read
            }
        })
        settle(model)
        val id = model.now.forage.first().id
        val release = CompletableDeferred<Unit>().also { gate = it }
        model.toggleForage(id)
        model.toggleForage(id)
        release.complete(Unit)
        settle(model)
        assertEquals(1, writes)
        assertEquals(true, stored)
    }

    @Test
    fun twoQuickTapsOnAToDosBoxWriteOnce() {
        var done = false
        var writes = 0
        val release = CompletableDeferred<Unit>()
        val model = TodayViewModel(dependencies(
                FakeFarm(date(Season.SPRING, 4)).flow,
                toggleTodo = {
                    writes++
                    done = !done
                },
                isTodoDone = {
                    val read = done
                    release.await()
                    read
                },
        ))
        settle(model)
        model.toggleTodo("water")
        model.toggleTodo("water")
        release.complete(Unit)
        settle(model)
        assertEquals(1, writes)
        assertEquals(true, done)
    }

    // Acceptance (TodayViewModelTests)

    /** Alex: `Villagers.json` `birthday {day: 13, season: summer}`. */
    @Test
    fun alexsBirthdayThenNextDayMovesTheHeaderAndClearsHim() {
        val (model, _) = make(date(Season.SUMMER, 13))
        settle(model)
        assertEquals(listOf("Alex"), model.now.birthdays)
        assertEquals("Summer 13, Year 1 · Saturday", model.now.dateText)

        model.nextDay()
        settle(model)

        assertEquals("Summer 14, Year 1 · Sunday", model.now.dateText)
        assertEquals(emptyList<String>(), model.now.birthdays)
    }

    @Test
    fun spring28NextDayIsSummer1Monday() {
        val (model, farm) = make(date(Season.SPRING, 28))
        settle(model)
        assertEquals("Spring 28, Year 1 · Sunday", model.now.dateText)

        model.nextDay()
        settle(model)

        assertEquals("Summer 1, Year 1 · Monday", model.now.dateText)
        assertEquals(Season.SUMMER, farm.current.context.season)
    }

    @Test
    fun winter28NextDayRollsTheYear() {
        val (model, _) = make(date(Season.WINTER, 28, year = 2))
        model.nextDay()
        settle(model)
        assertEquals("Spring 1, Year 3 · Monday", model.now.dateText)
    }

    /** The ticket's own example, on the farm's weekday rule: day 1 of every season is a Monday. */
    @Test
    fun theHeaderReadsTheFarmsWeekdayRule() {
        val (model, _) = make(date(Season.SUMMER, 12, year = 2))
        assertEquals("Summer 12, Year 2 · Friday", model.now.dateText)
    }

    /** Eight years of Next day: seven names in order, never a skip at a season or a year. */
    @Test
    fun theWeekdayHoldsAcrossAYearOfNextDay() {
        val (model, _) = make(date(Season.SPRING, 1))
        val week = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        for (dayOfRun in 0 until 112 * 8) {
            assertTrue(model.now.dateText, model.now.dateText.endsWith("· ${week[dayOfRun % 7]}"))
            model.nextDay()
            settle(model)
        }
        assertEquals("Spring 1, Year 9 · Monday", model.now.dateText)
    }

    @Test
    fun forageFollowsTheSeason() {
        val (spring, _) = make(date(Season.SPRING, 1))
        settle(spring)
        assertEquals("(O)16", spring.now.forage.firstOrNull { it.name == "Wild Horseradish" }?.id)

        val (summer, _) = make(date(Season.SUMMER, 1))
        settle(summer)
        assertFalse(summer.now.forage.any { it.name == "Wild Horseradish" })
        assertEquals(
                listOf("Cactus Fruit", "Cave Carrot", "Coconut", "Grape", "Maple Syrup",
                        "Oak Resin", "Pine Tar", "Red Mushroom", "Spice Berry", "Sweet Pea"),
                summer.now.forage.map { it.name }
        )
    }

    /** Literals read from `Crops.json`, `Fish.json` and `Items.json` (`sources[].kind == "forage"`) with Python. */
    @Test
    fun countsMatchTheTablesInEverySeason() {
        val expected = listOf(
                Triple(Season.SPRING, 17, 51) to 12, Triple(Season.SUMMER, 21, 56) to 10,
                Triple(Season.FALL, 19, 56) to 13, Triple(Season.WINTER, 3, 61) to 11,
        )
        for ((counts, forage) in expected) {
            val (season, crops, fish) = counts
            val (model, _) = make(date(season, 1))
            settle(model)
            assertEquals("$season crops", crops, model.now.cropCount)
            assertEquals("$season fish", fish, model.now.fishCount)
            assertEquals("$season forage", forage, model.now.forage.size)
            assertFalse(model.now.inSeasonFailed)
        }
    }

    // Re-render

    @Test
    fun anEditRerendersWithoutAppearing() {
        val (model, farm) = make(date(Season.SPRING, 1))
        farm.update(date(Season.SUMMER, 13))
        settle(model)
        assertEquals("Summer 13, Year 1 · Saturday", model.now.dateText)
        assertEquals(listOf("Alex"), model.now.birthdays)
        assertEquals(10, model.now.forage.size)
    }

    @Test
    fun aFarmSwitchRerendersNameAndDate() {
        val (model, farm) = make(date(Season.SPRING, 1))
        farm.switchTo(2, "Second", date(Season.FALL, 14, year = 3))
        settle(model)
        assertEquals("Second Farm", model.now.farmName)
        assertEquals("Fall 14, Year 3 · Sunday", model.now.dateText)
    }

    @Test
    fun anUnnamedFarmStillHasAHeading() {
        val farm = FakeFarm(date(Season.SPRING, 1), name = "")
        val model = TodayViewModel(dependencies(farm.flow))
        assertEquals("Unnamed Farm", model.now.farmName)
    }

    /**
     * iOS `testAppearingReadsARename`: on iOS a rename posts nothing, so only the appearance shows it. Here the
     * farm flow carries a rename (Room re-emits the row), and [TodayViewModel.reload] on resume reads everything again.
     */
    @Test
    fun appearingReadsARename() {
        var loads = 0
        val source = GuideTodayDataSource(guide)
        val (model, farm) = make(date(Season.SPRING, 1), load = { loads++; loadDay(source)(it) })
        settle(model)
        assertEquals("Hazel Farm", model.now.farmName)
        farm.flow.value = farm.current.copy(name = "Renamed")
        settle(model)
        assertEquals("Renamed Farm", model.now.farmName)

        val before = loads
        model.reload()
        settle(model)
        assertEquals("resume reads the day again", before + 1, loads)
    }

    @Test
    fun forageStaysOpenAcrossADay() {
        val (model, _) = make(date(Season.SPRING, 1))
        assertFalse(model.now.isForageExpanded)
        model.setForageExpanded(true)
        model.nextDay()
        settle(model)
        assertTrue(model.now.isForageExpanded)
        model.toggleForageExpanded()
        assertFalse(model.now.isForageExpanded)
    }

    // Rows

    @Test
    fun eachRowOpensOnce() {
        val (model, _) = make(date(Season.SPRING, 1))
        model.openVillager("Alex")
        model.openCrops()
        model.openFishing()
        model.openItem("(O)16")
        assertEquals(listOf("villager:Alex", "crops", "fishing", "item:(O)16"), opened)
    }

    /** The box reads and writes through the host, and the row repaints from what the host reports after the write. */
    @Test
    fun aForageBoxTogglesThroughTheHostAndRereads() {
        val done = mutableSetOf<String>()
        val toggles = mutableListOf<String>()
        val (model, _) = make(date(Season.SPRING, 1), forageCheckOff = { _, id ->
            if (id != "(O)16") null else TodayCheckOff(id in done) { toggles += id; done += id }
        })
        settle(model)
        assertEquals(false, model.now.forage.first { it.id == "(O)16" }.isDone)
        assertNull("no record, no box", model.now.forage.first { it.id != "(O)16" }.isDone)

        model.toggleForage("(O)16")
        settle(model)

        assertEquals(listOf("(O)16"), toggles)
        assertEquals(true, model.now.forage.first { it.id == "(O)16" }.isDone)
        assertTrue("the box opens nothing", opened.isEmpty())
    }

    // Birthdays (TodayScreenTests)

    /** Kent's birthday is Spring 4 (`Villagers.json`), and he is away until Year 2 (`FriendshipRules.isAvailable`). */
    @Test
    fun kentIsNoBirthdayOnSpring4OfYear1() {
        val (model, _) = loaded(GuideTodayDataSource(guide), date(Season.SPRING, 4, year = 1))
        assertEquals(emptyList<String>(), model.now.birthdays)
        assertEquals(emptyList<TodayBirthday>(), model.now.birthdayRows)
        assertNotNull("the day loaded: the screen shows \"No birthdays today.\"", model.now.snapshot)
    }

    @Test
    fun kentIsTheBirthdayOnSpring4OfYear2WithHisLovedGifts() {
        val source = StubTodayDataSource()
        source.villagerRows = listOf(TodayVillager(
                "Kent", "Kent", Birthday(season = "spring", day = 4),
                listOf(TodayVillager.Gift(TodayItemRef("(O)649", "Fiddlehead Risotto"), setOf(Season.SUMMER)),
                        TodayVillager.Gift(TodayItemRef("(O)607", "Roasted Hazelnuts"), setOf(Season.SPRING)))
        ))
        val (model, _) = loaded(source, date(Season.SPRING, 4, year = 2))
        assertEquals(listOf("Kent"), model.now.birthdays)
        val kent = model.now.birthdayRows.first()
        assertEquals("in season first", listOf("Roasted Hazelnuts", "Fiddlehead Risotto"), kent.lovedGifts.map { it.item.name })
        assertEquals("Kent loves it · in season", TodayStrings.gift(kent.lovedGifts[0], "Kent"))
        assertEquals("Kent loves it", TodayStrings.gift(kent.lovedGifts[1], "Kent"))
        model.openItem(kent.lovedGifts[0].item.id)
        assertEquals(listOf("item:(O)607"), opened)
    }

    // Loading

    @Test
    fun theScreenShowsALoadingStateUntilTheDayLands() {
        val gate = GatedDayLoader()
        val (model, _) = make(date(Season.SPRING, 4), gate.load)
        assertEquals(1, gate.pending.size)
        assertTrue(model.now.isLoading)
        assertNull(model.now.snapshot)
        assertEquals("Loading today…", TodayStrings.LOADING)
        assertEquals("the header does not wait for the load", "Spring 4, Year 1 · Thursday", model.now.dateText)

        gate.finish(0, inputs())
        settle(model)

        assertFalse(model.now.isLoading)
        assertNotNull(model.now.snapshot)
    }

    /** Next day while a load runs: the older day's result, landing late, is dropped. */
    @Test
    fun aLoadForADayTheFarmLeftIsDropped() {
        val gate = GatedDayLoader()
        val (model, _) = make(date(Season.SPRING, 4), gate.load)
        model.nextDay()
        assertEquals(listOf(4, 5), gate.pending.map { it.first.day })

        gate.finish(1, inputs())
        settle(model)
        gate.finish(0, inputs(listOf(todo("stale"))))
        settle(model)

        assertEquals(5, model.now.snapshot!!.date.day)
        assertEquals(emptyList<TodayTodo>(), model.now.snapshot!!.todos)
        assertFalse(model.now.isLoading)
    }

    /** The ticket's case: a farm switched mid-load (to the same date) drops the first farm's late load. */
    @Test
    fun aLoadForAFarmSwitchedAwayMidLoadIsDropped() {
        val gate = GatedDayLoader()
        val (model, farm) = make(date(Season.SPRING, 4), gate.load)
        farm.switchTo(2, "Second", date(Season.SPRING, 4))
        assertEquals("the same day is read again for the new farm", 2, gate.pending.size)
        assertNull("another farm's cards are not kept", model.now.snapshot)

        gate.finish(1, inputs(listOf(todo("second"))))
        settle(model)
        gate.finish(0, inputs(listOf(todo("first"))))
        settle(model)

        assertEquals(listOf("second"), model.now.snapshot!!.todos.map { it.id })
        assertFalse(model.now.isLoading)
    }

    /** A reload of the same day on the same farm keeps the cards until the new ones land. */
    @Test
    fun aReloadOfTheSameDayKeepsTheCards() {
        val gate = GatedDayLoader()
        val (model, _) = make(date(Season.SPRING, 4), gate.load)
        gate.finish(0, inputs(listOf(todo("a"))))
        settle(model)

        model.reload()

        assertTrue(model.now.isLoading)
        assertEquals(listOf("a"), model.now.snapshot!!.todos.map { it.id })
        gate.finish(1, inputs(listOf(todo("b"))))
        settle(model)
        assertEquals(listOf("b"), model.now.snapshot!!.todos.map { it.id })
    }

    // Slider

    @Test
    fun theSliderStepsAreEveryTenMinutesFrom6AMTo2AM() {
        assertEquals(121, TodayAggregator.sliderTimes.size)
        assertEquals(600, TodayAggregator.sliderTimes.first())
        assertEquals(2600, TodayAggregator.sliderTimes.last())
        assertFalse(660 in TodayAggregator.sliderTimes)
        assertEquals(72, TodayAggregator.sliderTimes.indexOf(1800))
        val words = mapOf(600 to "6:00 AM", 900 to "9:00 AM", 1200 to "12:00 PM", 1830 to "6:30 PM", 2400 to "12:00 AM", 2600 to "2:00 AM")
        for ((time, text) in words) assertEquals(text, TodayViewModel.timeText(time))
        assertEquals("Sunny-day schedule at 9:00 AM", TodayStrings.time(900))
    }

    @Test
    fun theSliderStartsAt900AndItsTimeIsRestoredOnRelaunch() {
        val (first, _) = loaded(StubTodayDataSource())
        assertEquals(900, first.now.sliderTime)
        assertFalse(preferences.contains("today.sliderTime"))

        first.setSliderTime(1800)

        assertEquals(1800, preferences.getInt(TodayViewModel.SLIDER_TIME_KEY, 0))
        assertEquals("today.sliderTime", TodayViewModel.SLIDER_TIME_KEY)
        val (relaunched, _) = loaded(StubTodayDataSource())
        assertEquals(1800, relaunched.now.sliderTime)
    }

    @Test
    fun aStoredTimeIsSnappedToAGameTimeStep() {
        preferences.edit().putInt(TodayViewModel.SLIDER_TIME_KEY, 1347).commit()
        val (restored, _) = loaded(StubTodayDataSource())
        assertEquals(1340, restored.now.sliderTime)
        val (model, _) = loaded(StubTodayDataSource())
        model.setSliderTime(3000)
        assertEquals(2600, model.now.sliderTime)
        assertEquals(2600, preferences.getInt(TodayViewModel.SLIDER_TIME_KEY, 0))
        model.setSliderTime(1347)
        assertEquals("a move stores the snapped time", 1340, preferences.getInt(TodayViewModel.SLIDER_TIME_KEY, 0))
    }

    /** Device-wide: a farm switch keeps the time. */
    @Test
    fun theSliderKeepsItsTimeAcrossAFarmSwitch() {
        val (model, farm) = loaded(StubTodayDataSource())
        model.setSliderTime(1500)
        farm.switchTo(2, "Second", date(Season.FALL, 2, year = 3))
        settle(model)
        assertEquals(1500, model.now.sliderTime)
        assertEquals(1500, model.now.snapshot?.time)
    }

    /** Moving the slider changes a villager's place from the loaded day, without asking the data source again. */
    @Test
    fun movingTheSliderMovesAVillagerWithoutReadingTheStoresAgain() {
        val source = StubTodayDataSource()
        source.schedules = listOf(
                Triple("abigail", "Abigail", listOf(900 to "Pierre's General Store", 1800 to "Saloon")),
                Triple("harvey", "Harvey", listOf(1000 to "Clinic")),
        )
        val (model, _) = loaded(source)
        val calls = source.locationTimes.size
        var where = model.now.snapshot!!.locations!!
        assertEquals(900, where.time)
        assertEquals(listOf("Pierre's General Store", "Not out yet"), where.villagers.map { it.locationText })

        model.setSliderTime(1800)

        where = model.now.snapshot!!.locations!!
        assertEquals(1800, where.time)
        assertEquals(listOf("Saloon", "Clinic"), where.villagers.map { it.locationText })
        assertEquals("a slider move reads the loaded day", calls, source.locationTimes.size)

        model.openSchedule(where.villagers[0])
        assertEquals(listOf("schedule:abigail:Abigail"), opened)
    }

    // To-dos and taps

    @Test
    fun aTodoBoxGoesThroughTheHostAndTheDayIsReadAgain() {
        val source = StubTodayDataSource()
        source.todoRows = listOf(TodayTodo("t1", "Water crops", isOverdue = false, isDueToday = true, linkedItem = null))
        val (model, _) = loaded(source)
        assertEquals(listOf("Water crops"), model.now.snapshot?.todos?.map { it.title })
        assertEquals("Due today", TodayStrings.todo(model.now.snapshot!!.todos.first()))
        source.todoRows = emptyList()

        model.toggleTodo("t1")
        settle(model)

        assertEquals(listOf("todo:t1"), opened)
        assertEquals("the ticked to-do leaves Today", emptyList<TodayTodo>(), model.now.snapshot?.todos)
    }

    /** A to-do row's body opens the to-do's editor (no linked item) or its item; it never ticks the to-do. */
    @Test
    fun aTodoRowsBodyOpensItsEditorOrItsItemAndNeverTicks() {
        val source = StubTodayDataSource()
        source.todoRows = listOf(
                TodayTodo("t1", "Water crops", isOverdue = false, isDueToday = true, linkedItem = null),
                TodayTodo("t2", "Parsnip", isOverdue = true, isDueToday = false, linkedItem = TodayItemRef("(O)24", "Parsnip")),
        )
        val (model, _) = loaded(source)
        val rows = model.now.snapshot!!.todos
        assertEquals("overdue first", listOf("t2", "t1"), rows.map { it.id })
        assertEquals("Overdue", TodayStrings.todo(rows[0]))

        model.openTodoRow(rows[1])
        model.openTodoRow(rows[0])

        assertEquals(listOf("editor:t1", "item:(O)24"), opened)
        assertFalse("the body ticked the to-do", opened.any { it.startsWith("todo:") })
    }

    /** A "Goal: today" box hands the goal kind and requirement id to the host, then the day is read again. */
    @Test
    fun aGoalItemsBoxGoesThroughTheHostAndTheDayIsReadAgain() {
        val source = StubTodayDataSource()
        val parsnip = TodayGoalItem("communityCenter", "Community Center", "Spring Crops Bundle|Parsnip", "Parsnip",
                "Spring Crops Bundle", TodayItemRef("(O)24", "Parsnip"))
        source.goalRows = listOf(parsnip)
        val (model, _) = loaded(source)
        assertEquals(listOf(parsnip), model.now.snapshot?.goalItems)
        source.goalRows = emptyList()

        model.toggleGoalItem(parsnip)
        settle(model)

        assertEquals(listOf("goal:communityCenter:Spring Crops Bundle|Parsnip"), opened)
        assertEquals("the ticked goal item leaves Today", emptyList<TodayGoalItem>(), model.now.snapshot?.goalItems)
        assertFalse("an empty goal section is left out", model.now.snapshot!!.kinds.contains(TodaySectionKind.GOALS))
    }

    @Test
    fun theGoalCardShowsFiveItemsAndCountsTheRest() {
        val items = (1..12).map { TodayGoalItem("communityCenter", "Community Center", "b|$it", "Item $it", "Bundle", null) }
        val (shown, more) = TodayStrings.goalRows(items)
        assertEquals(items.take(5), shown)
        assertEquals(7, more)
        assertEquals("7 more in the Goal Planner", TodayStrings.goalMore(more))
        assertEquals(0, TodayStrings.goalRows(items.take(5)).second)
    }

    @Test
    fun aFestivalRowOpensItsDetail() {
        val (model, _) = loaded(StubTodayDataSource())
        model.openFestival("egg-festival")
        assertEquals(listOf("festival:egg-festival"), opened)
    }

    /** The words of the fact rows and the planks, in the aggregator's order (iOS `TodayText`). */
    @Test
    fun theSectionsSayWhatTheyAre() {
        assertEquals("In town today", TodayStrings.CART_IN_TOWN)
        assertEquals("3 bundle items may be in stock", TodayStrings.cartStock(TodayCart(3)))
        assertEquals("1 bundle item may be in stock", TodayStrings.cartStock(TodayCart(1)))
        assertNull(TodayStrings.cartStock(TodayCart(0)))
        assertEquals("The Bookseller may visit", TodayStrings.BOOKSELLER)
        assertEquals("Closed today", TodayStrings.CLOSED_TODAY)
        assertEquals("1 day left", TodayStrings.daysLeft(TodaySpecialOrder("a", "Island Ingredients", dueDay = 10, daysLeft = 1)))
        assertEquals("3 days left", TodayStrings.daysLeft(TodaySpecialOrder("a", "Island Ingredients", dueDay = 10, daysLeft = 3)))
        assertEquals(
                listOf("Birthdays today", "Festivals", "Shops closed", "Traveling Cart", "Queen of Sauce", "Bookseller",
                        "Where is everyone", "Bundle items in season", "Crops ready", "Special orders", "To-dos", "Goal: today"),
                TodaySectionKind.entries.map(TodayStrings::title)
        )
        // The assertion ASV-124 left out of its goal test (iOS TodayAggregatorTests).
        assertEquals("Goal: today", TodayStrings.title(TodaySectionKind.GOALS))
        assertEquals("Ready to harvest · 3 planted", TodayStrings.harvest(TodayHarvest("p", TodayItemRef("(O)24", "Parsnip"), 3)))
        assertEquals("Ready to harvest", TodayStrings.harvest(TodayHarvest("p", TodayItemRef("(O)24", "Parsnip"), null)))
        assertEquals("Foraging bundle items only", TodayStrings.FORAGE_CAPTION)
    }

    // Next day: one at a time (PR #53 review)

    /** Two overlapping advances would both read Spring 4 and both write Spring 5: the second tap is ignored. */
    @Test
    fun aSecondNextDayWhileOneRunsIsIgnored() {
        val (model, farm) = make(date(Season.SPRING, 4))
        settle(model)
        val gate = CompletableDeferred<Unit>()
        farm.advanceGate = gate

        model.nextDay()
        assertTrue("the screen disables Next day", model.now.isAdvancing)
        model.nextDay()
        assertEquals(1, farm.advances)

        gate.complete(Unit)
        settle(model)
        assertFalse(model.now.isAdvancing)
        assertEquals("Spring 5, Year 1 · Friday", model.now.dateText)

        farm.advanceGate = null
        model.nextDay()
        settle(model)
        assertEquals(2, farm.advances)
        assertEquals("Spring 6, Year 1 · Saturday", model.now.dateText)
    }

    // Re-reads on a farm switch (PR #61 review)

    /** A switch to a farm on the same day and season still reads the name, the boxes and the day again. */
    @Test
    fun aFarmSwitchOnTheSameDayReadsTheNewFarm() {
        var loads = 0
        val source = GuideTodayDataSource(guide)
        val (model, farm) = make(
                date(Season.SPRING, 1),
                load = { loads++; loadDay(source)(it) },
                forageCheckOff = { f, id -> if (id == "(O)16") TodayCheckOff(isDone = f.id == 2L) {} else null },
        )
        settle(model)
        assertEquals(false, model.now.forage.first { it.id == "(O)16" }.isDone)
        assertEquals(1, loads)

        farm.switchTo(2, "Second", date(Season.SPRING, 1))
        settle(model)

        assertEquals("Second Farm", model.now.farmName)
        assertEquals(true, model.now.forage.first { it.id == "(O)16" }.isDone)
        assertEquals(2, loads)
    }

    // Failing data sources never crash

    @Test
    fun failingTablesShowEmptyCountsAndSaySo() {
        val broken = GuideData(GuideDataSource { throw IOException("missing table") }, Dispatchers.Unconfined)
        val farm = FakeFarm(date(Season.SPRING, 1))
        val model = TodayViewModel(dependencies(farm.flow, farm::advanceDay, loadDay(StubTodayDataSource()), guideData = broken))
        settle(model)
        assertTrue(model.now.inSeasonFailed)
        assertEquals(0, model.now.cropCount)
        assertEquals(0, model.now.fishCount)
        assertEquals(emptyList<TodayForageRow>(), model.now.forage)
        assertEquals("the header still reads", "Spring 1, Year 1 · Monday", model.now.dateText)
        assertNotNull("the day still loads", model.now.snapshot)
    }

    /** ASV-135: the counts are not drawn before the tables are read, nor after a failed read. */
    @Test
    fun inSeasonLoadedOnlyAfterTheTablesAreRead() {
        val before = TodayViewModel(dependencies(MutableSharedFlow()))
        settle(before)
        assertFalse("before the farm emits", before.now.inSeasonLoaded)

        val (model, _) = make(date(Season.SPRING, 1))
        settle(model)
        assertTrue(model.now.inSeasonLoaded)
        assertEquals(17, model.now.cropCount)

        val broken = GuideData(GuideDataSource { throw IOException("missing table") }, Dispatchers.Unconfined)
        val farm = FakeFarm(date(Season.SPRING, 1))
        val failed = TodayViewModel(dependencies(farm.flow, farm::advanceDay, loadDay(StubTodayDataSource()), guideData = broken))
        settle(failed)
        assertFalse("after a failed read", failed.now.inSeasonLoaded)
    }

    @Test
    fun aFailingDayLoadStopsLoadingAndSaysSo() {
        var fail = true
        val source = StubTodayDataSource()
        val (model, _) = make(date(Season.SPRING, 1), load = { if (fail) throw IOException("db closed") else loadDay(source)(it) })
        settle(model)
        assertFalse(model.now.isLoading)
        assertTrue(model.now.dayFailed)
        assertNull(model.now.snapshot)
        assertEquals("Today could not be loaded.", TodayStrings.LOAD_FAILED)

        fail = false
        model.reload()
        settle(model)
        assertFalse(model.now.dayFailed)
        assertNotNull(model.now.snapshot)
    }

    @Test
    fun aFailingNextDayFreesTheButtonAndKeepsTheDate() {
        val (model, farm) = make(date(Season.SPRING, 1))
        farm.advanceFails = true
        model.nextDay()
        settle(model)
        assertFalse(model.now.isAdvancing)
        assertEquals("Spring 1, Year 1 · Monday", model.now.dateText)
    }

    @Test
    fun aFailingFarmFlowShowsTheErrorState() {
        val model = TodayViewModel(dependencies(flow { throw IOException("db corrupt") }))
        settle(model)
        assertTrue(model.now.inSeasonFailed)
        assertTrue(model.now.dayFailed)
        assertFalse(model.now.isLoading)
    }

    @Test
    fun aFailingForageWriteStillRereads() {
        val (model, _) = make(date(Season.SPRING, 1), forageCheckOff = { _, id ->
            if (id == "(O)16") TodayCheckOff(false) { throw IOException("locked") } else null
        })
        settle(model)
        model.toggleForage("(O)16")
        settle(model)
        assertEquals(false, model.now.forage.first { it.id == "(O)16" }.isDone)
    }

    /** A superseded load is cancelled: the cancellation is rethrown, never shown as a failure. */
    @Test
    fun aCancelledLoadIsNotAFailure() {
        val first = CompletableDeferred<TodayDayInputs>()
        var calls = 0
        val (model, farm) = make(date(Season.SPRING, 1), load = { date ->
            calls++
            TodayDay(date, if (calls == 1) first.await() else inputs())
        })
        farm.update(date(Season.SPRING, 2))
        settle(model)
        assertTrue("the first load was cancelled", first.isActive)
        assertFalse(model.now.dayFailed)
        assertEquals(2, model.now.snapshot!!.date.day)
    }

    // ASV-409: content packs

    /**
     * A change of the farm's content packs ([GuideData.packGeneration]) re-reads the day once (iOS
     * `dropContentSnapshots`), so the pack villager "Pack Fixture" (`Packs/test/Villagers.json`, Summer 9) joins and
     * leaves Today's birthdays; the same set again, and Next day, cost no pack reload (a day advance is one load, its own).
     */
    @Test
    fun todayReloadsOncePerChangeOfTheActiveSet() {
        val packs = GuideData(
                FileGuideDataSource(GuideDataTestFiles.assetsDir), Dispatchers.Unconfined, includeFixturePacks = true,
        )
        val source = GuideTodayDataSource(packs)
        var loads = 0
        val farm = FakeFarm(date(Season.SUMMER, 9))
        val model = TodayViewModel(dependencies(
                farm.flow, farm::advanceDay, load = { date -> loads++; loadDay(source)(date) }, guideData = packs,
        ))
        settle(model)
        assertEquals(1, loads)
        assertFalse("Pack Fixture" in model.now.birthdays)

        runBlocking { assertTrue(packs.setActivePacks(listOf("test"))) }
        settle(model)
        assertEquals(2, loads)
        assertTrue("Pack Fixture" in model.now.birthdays)

        runBlocking { assertFalse(packs.setActivePacks(listOf("test"))) }
        settle(model)
        assertEquals("the same set moves no generation", 2, loads)

        val generation = packs.packGeneration.value
        model.nextDay()
        settle(model)
        assertEquals("Next day is its own load only", 3, loads)
        assertEquals(generation, packs.packGeneration.value)
        assertEquals(10, model.now.snapshot!!.date.day)

        farm.update(date(Season.SUMMER, 9))
        settle(model)
        assertEquals(4, loads)
        runBlocking { assertTrue(packs.setActivePacks(emptyList())) }
        settle(model)
        assertEquals(5, loads)
        assertFalse("Pack Fixture" in model.now.birthdays)
    }

    // ASV-544: one load per pack change

    /** The shipped tables with the fixture packs listed, and an applier following [farm] into them, both inline. */
    private fun followedPacks(farm: FakeFarm): Pair<GuideData, CoroutineScope> {
        val packs = GuideData(
                FileGuideDataSource(GuideDataTestFiles.assetsDir), Dispatchers.Unconfined, includeFixturePacks = true,
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        ContentPackApplier(farm.flow, packs).start(scope, Dispatchers.Unconfined)
        return packs to scope
    }

    /** Waits (bounded) until [condition] holds, settling [model] between checks; returns whether it held. */
    private fun awaitState(model: TodayViewModel, condition: () -> Boolean): Boolean {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!condition() && System.nanoTime() < deadline) {
            settle(model)
            Thread.sleep(5)
        }
        settle(model)
        return condition()
    }

    /**
     * Turning the fixture pack on for the current farm, with the applier following the farm as the shell wires it, loads
     * the day once (iOS: the applier is the day hook's first subscriber, so Today's one reload sees the merged tables),
     * and that load lists "Pack Fixture" (Summer 9). The old model loaded on the farm emission and again on the
     * generation.
     */
    @Test
    fun aPackChange_loadsTheDayOnce() {
        var loads = 0
        val farm = FakeFarm(date(Season.SUMMER, 9))
        val (packs, scope) = followedPacks(farm)
        val source = GuideTodayDataSource(packs)
        try {
            val model = TodayViewModel(dependencies(
                    farm.flow, farm::advanceDay, load = { date -> loads++; loadDay(source)(date) }, guideData = packs,
            ))
            settle(model)
            assertEquals(1, loads)
            assertFalse("Pack Fixture" in model.now.birthdays)

            loads = 0
            farm.update(farm.current.context.copy(enabledPacks = listOf("test")))

            assertTrue("the pack villager joins", awaitState(model) { "Pack Fixture" in model.now.birthdays && loads >= 1 })
            assertEquals(listOf("test"), packs.activePacks)
            assertEquals("one load for the pack change", 1, loads)
        } finally {
            scope.cancel()
        }
    }

    /** A switch to a farm with other packs still loads that farm's day, with its packs. */
    @Test
    fun aFarmSwitch_stillLoadsTheNewFarm() {
        var loads = 0
        val farm = FakeFarm(date(Season.SUMMER, 9))
        val (packs, scope) = followedPacks(farm)
        val source = GuideTodayDataSource(packs)
        try {
            val model = TodayViewModel(dependencies(
                    farm.flow, farm::advanceDay, load = { date -> loads++; loadDay(source)(date) }, guideData = packs,
            ))
            settle(model)
            assertEquals(1, loads)

            loads = 0
            farm.switchTo(2, "Second", date(Season.SUMMER, 9).copy(enabledPacks = listOf("test")))

            assertTrue("the new farm's day, with its pack", awaitState(model) {
                model.now.farmName == "Second Farm" && "Pack Fixture" in model.now.birthdays
            })
            assertTrue("the switch loaded the day: $loads", loads >= 1)
            assertEquals(listOf("test"), packs.activePacks)
        } finally {
            scope.cancel()
        }
    }

    companion object {
        /** One parse of the shipped tables for the class, on the test thread. */
        private val guide = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), Dispatchers.Unconfined)
    }
}
