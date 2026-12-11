package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.calendar.CalendarEngineTest.Fixtures
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopClosureRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertNotNull
import java.util.Collections
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-504: iOS `CalendarTestBed` (`CalendarFeatureTests/CalendarTestBed.swift` at `034ccf35`): the Calendar model over
 * [CalendarEngineTest.Fixtures]' engine, a Room farm (current, on [start]), a fresh device-wide list store per bed and
 * a recorder for the festival list's opener. The farm, the list store and [savedExtras] are [FestivalTestBed]'s.
 * ASV-505 adds the day sheet's recorders (villagers shown, items opened, festivals shown) and the to-dos: a fixed
 * [todos] table answers `todosDue` as iOS's bed does (`todosDue` reads `todos[todoKey(season, day, year)]`, recording
 * each date asked in [todoDaysAsked]); setting [todos] is a change of the farm's to-dos, so the model re-reads (iOS
 * `model.reload()`).
 */
internal class CalendarTestBed(
    private val room: RoomTestDb,
    name: String = "calendar-test",
    start: Pair<Season, Int> = Season.SPRING to 4,
    year: Int = 1,
) {
    val farmBed = FestivalTestBed(room, name, start, year)
    val displayOptions get() = farmBed.displayOptions

    /** What the Festivals row asked the host to open. */
    var festivalListsOpened = 0
        private set

    /** The villagers a sheet row asked the host to show, in order (iOS `villagersShown`). */
    val villagersShown: MutableList<String> = CopyOnWriteArrayList()

    /** The items a sheet row asked the host to open, in order (iOS `itemsOpened`). */
    val itemsOpened: MutableList<String> = CopyOnWriteArrayList()

    /** The festivals a sheet row asked the host to show, in order (iOS `festivalsShown`). */
    val festivalsShown: MutableList<String> = CopyOnWriteArrayList()

    /** Every farm's to-dos by due date, by farm id. */
    private val todoTables = MutableStateFlow<Map<Long, Map<CalendarDate, List<CalendarTodo>>>>(emptyMap())

    /** This bed's farm's to-dos by due date (iOS `todos`); setting it re-reads the model, as a store change does. */
    var todos: Map<CalendarDate, List<CalendarTodo>>
        get() = todoTables.value[farmBed.farm].orEmpty()
        set(value) = setTodos(farmBed.farm, value)

    /** Farm [farmId]'s to-dos by due date; the model watching that farm re-reads. */
    fun setTodos(farmId: Long, todos: Map<CalendarDate, List<CalendarTodo>>) {
        todoTables.update { it + (farmId to todos) }
    }

    /** Every date the model asked `todosDue` about (iOS `todoDaysAsked`). */
    val todoDaysAsked: MutableSet<CalendarDate> = Collections.synchronizedSet(HashSet())

    /** Every date a `todosDue` call began on, recorded before it waits on [dueGate]: a held build has started. */
    val todoDaysStarted: MutableSet<CalendarDate> = Collections.synchronizedSet(HashSet())

    /** The farms whose to-dos a model is watching now (its `changes` collected: started and not completed). */
    val watchedFarms = MutableStateFlow<Set<Long>>(emptySet())

    /** While set, every `todosDue` answer waits for it (up to the bed's timeout): a model build held mid-way. */
    @Volatile
    var dueGate: CountDownLatch? = null

    /** Farm [farmId]'s fixed to-dos as a model reads them: its table, re-read on every set. */
    private fun todoSource(farmId: Long) = CalendarTodoSource(
        todoTables.map { tables -> tables[farmId].orEmpty() }
            .map { table ->
                val due: CalendarTodosDue = { season, day, year ->
                    val key = todoKey(season, day, year)
                    todoDaysStarted += key
                    dueGate?.await(FestivalTestBed.TIMEOUT, TimeUnit.MILLISECONDS)
                    todoDaysAsked += key
                    table[key].orEmpty()
                }
                due
            }
            .onStart { watchedFarms.update { it + farmId } }
            .onCompletion { watchedFarms.update { it - farmId } },
    )

    /** The model on this bed's farm, or on [farm] (another farm, the same device). */
    fun model(
        festivals: FestivalTables = FestivalTables.of(Fixtures.festivals),
        farm: Flow<StoredFarm?>? = null,
        showsFestivals: Boolean = false,
    ): CalendarModel {
        val scope = room.scope(Dispatchers.Default)
        val todos: (Long) -> CalendarTodoSource? = ::todoSource
        val model = if (farm == null) {
            CalendarModel(
                Fixtures.engine(), festivals, NOTED_SHOPS, NOTED_EVENTS, ::itemName, farmBed.store, displayOptions, scope,
                todos = todos,
            )
        } else {
            CalendarModel(
                Fixtures.engine(), festivals, NOTED_SHOPS, NOTED_EVENTS, ::itemName, farm, displayOptions, scope,
                todos = todos,
            )
        }
        model.openFestivals = { festivalListsOpened += 1 }
        model.showVillager = { villagersShown += it }
        model.openItem = { itemsOpened += it }
        // iOS `model(showsFestivals:)`: without an opener a festival is a sheet fact.
        if (showsFestivals) model.showFestival = { festivalsShown += it }
        return model
    }

    /** iOS `festivalDependencies()`: the five fixture festivals for the Festivals row. */
    fun festivalModel(): CalendarModel = model(festivals = FestivalFixtures.tables)

    /** The saved `calendar` entry's extras, read by its raw key; null when nothing is saved. */
    fun savedExtras(): Map<String, String>? = farmBed.savedExtras("calendar")

    /** Advances the farm a day, as "Next day" does (the store re-emits the farm). */
    fun advanceDay() {
        farmBed.timed { farmBed.store.advanceDay(farmBed.farm) }
    }

    companion object {
        const val TUESDAY_SHOP_NOTE = "Opens on Tuesdays too once the Community Center is done."
        const val CART_NOTE = "Parked in the forest."
        const val RECIPE_NAME = "Fried Egg Deluxe"

        /** The fixture shops, with a note on `Tuesday Shop` only (the others keep none, the negative case). */
        val NOTED_SHOPS: List<ShopClosureRow> = Fixtures.shops.map { shop ->
            shop.copy(note = if (shop.shopName == "Tuesday Shop") TUESDAY_SHOP_NOTE else null)
        }

        /** The fixture events, with a note on the cart only. */
        val NOTED_EVENTS: List<RecurringEventRow> = Fixtures.recurring.map { event ->
            event.copy(note = if (event.kind == "travelingCart") CART_NOTE else "")
        }

        /** iOS `itemName`: the year-1 recipe's name; no other fixture item has one. */
        fun itemName(id: String): String? = if (id == Fixtures.RECIPE_YEAR_1) RECIPE_NAME else null

        /** The key of a date in [todos] (iOS `todoKey`). */
        fun todoKey(season: Season, day: Int, year: Int = 1): CalendarDate = CalendarDate(season, day, year)
    }
}

/** The day numbers whose cell draws [kind] (iOS `days(showing:)`). */
internal fun CalendarModelState.days(showing: CalendarEntryKind): List<Int> =
    cells.filter { showing in it.kinds }.map { it.day }

/** The cells drawn as today (iOS `todayDays`). */
internal val CalendarModelState.todayDays: List<Int> get() = cells.filter { it.isToday }.map { it.day }

/** Waits until the open sheet's [actual] equals [expected], then asserts it (the wait's predicate is the assertion). */
internal fun <T> CalendarModel.assertSheet(expected: T, message: String = "", actual: (CalendarDaySheet?) -> T) =
    daySheet.assertEventually(expected, message, actual)

/** Chooses [choice] in the filter sheet's [kindTitle] section, as a tap there does (iOS `choose(_:in:)`). */
internal fun CalendarModel.choose(choice: String, kindTitle: String) {
    val section = menu.sections.firstOrNull { it.title == kindTitle }
    assertNotNull("no $kindTitle section", section)
    val picked = section!!.choices.firstOrNull { it.title == choice }
    assertNotNull("no $choice in $kindTitle", picked)
    picked!!.select()
}
