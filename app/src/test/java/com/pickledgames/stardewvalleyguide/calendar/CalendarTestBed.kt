package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.calendar.CalendarEngineTest.Fixtures
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopClosureRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import org.junit.Assert.assertNotNull

/**
 * ASV-504: iOS `CalendarTestBed` (`CalendarFeatureTests/CalendarTestBed.swift` at `034ccf35`): the Calendar model over
 * [CalendarEngineTest.Fixtures]' engine, a Room farm (current, on [start]), a fresh device-wide list store per bed and
 * a recorder for the festival list's opener. The farm, the list store and [savedExtras] are [FestivalTestBed]'s.
 * ASV-505 adds the day sheet's recorders (villagers shown, items opened, festivals shown) and the to-dos.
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

    /** The model on this bed's farm, or on [farm] (another farm, the same device). */
    fun model(
        festivals: FestivalTables = FestivalTables.of(Fixtures.festivals),
        farm: Flow<StoredFarm?>? = null,
    ): CalendarModel {
        val scope = room.scope(Dispatchers.Default)
        val model = if (farm == null) {
            CalendarModel(
                Fixtures.engine(), festivals, NOTED_SHOPS, NOTED_EVENTS, ::itemName, farmBed.store, displayOptions, scope,
            )
        } else {
            CalendarModel(Fixtures.engine(), festivals, NOTED_SHOPS, NOTED_EVENTS, ::itemName, farm, displayOptions, scope)
        }
        model.openFestivals = { festivalListsOpened += 1 }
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
    }
}

/** The day numbers whose cell draws [kind] (iOS `days(showing:)`). */
internal fun CalendarModelState.days(showing: CalendarEntryKind): List<Int> =
    cells.filter { showing in it.kinds }.map { it.day }

/** The cells drawn as today (iOS `todayDays`). */
internal val CalendarModelState.todayDays: List<Int> get() = cells.filter { it.isToday }.map { it.day }

/** Chooses [choice] in the filter sheet's [kindTitle] section, as a tap there does (iOS `choose(_:in:)`). */
internal fun CalendarModel.choose(choice: String, kindTitle: String) {
    val section = menu.sections.firstOrNull { it.title == kindTitle }
    assertNotNull("no $kindTitle section", section)
    val picked = section!!.choices.firstOrNull { it.title == choice }
    assertNotNull("no $choice in $kindTitle", picked)
    picked!!.select()
}
