package com.pickledgames.stardewvalleyguide.calendar

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FestivalBringItem
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.FestivalStock
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.robolectric.Shadows.shadowOf

/**
 * The five hand-built festivals of iOS `FestivalFixtures` (`CalendarFeatureTests/FestivalFixtures.swift:10-60` at
 * `034ccf35`), shaped like the real table, so the list order and the words are pinned apart from the generated content.
 * The prize shops (`:62-74`), the other item ids and the names (`:11-27`) are ASV-503's.
 */
internal object FestivalFixtures {
    const val STRAWBERRY_SEEDS = "(O)745"
    const val LANTERN = "(F)1"
    const val PIE_RECIPE = "(O)900"
    const val CALICO_EGG = "(O)CalicoEgg"
    const val GOLDEN_TAG = "(UNSOURCED)GoldenTag"
    const val CHEAP = "(O)10"
    const val MIDDLE = "(O)20"
    const val DEAR = "(O)30"
    const val TENT = "(UNSOURCED)TentKit"
    const val HAT = "(H)1"
    const val BAIT = "(O)40"

    /** iOS `itemNames`: the item graph's names of the fixture ids. */
    val itemNames: Map<String, String> = mapOf(
        STRAWBERRY_SEEDS to "Strawberry Seeds", LANTERN to "Lantern", PIE_RECIPE to "Pie", CALICO_EGG to "Calico Egg",
        GOLDEN_TAG to "Golden Tag", CHEAP to "Cheap Thing", MIDDLE to "Middle Thing", DEAR to "Dear Thing",
        TENT to "Tent Kit", HAT to "Bucket Hat", BAIT to "Bait",
    )

    val egg = FestivalRow(
        id = "egg-festival", name = "Egg Festival", season = "spring", days = listOf(13),
        startTime = "09:00", endTime = "14:00", location = "Pelican Town square", summary = "Eggs in the square.",
        shopsClosed = true, inGameOrder = 1, minigameTips = listOf("Find nine eggs.", "Start on the left."),
        bringList = listOf(FestivalBringItem("other", listOf(STRAWBERRY_SEEDS), "Gold for seeds", "Plant by the 16th.")),
        shopStock = listOf(
            FestivalStock(STRAWBERRY_SEEDS, "item", 100, limit = null, currencyItemId = null),
            FestivalStock(PIE_RECIPE, "recipe", 2000, limit = 1, currencyItemId = null),
            FestivalStock(LANTERN, "item", 5, limit = null, currencyItemId = CALICO_EGG),
        ),
    )
    val desert = FestivalRow(
        id = "desert-festival", name = "Desert Festival", season = "spring", days = listOf(15, 16, 17),
        startTime = "10:00", endTime = "02:00", location = "The Calico Desert", summary = "", shopsClosed = false,
        inGameOrder = 2, minigameTips = emptyList(), bringList = emptyList(), shopStock = emptyList(),
    )
    val luau = FestivalRow(
        id = "luau", name = "Luau", season = "summer", days = listOf(11), startTime = "09:00", endTime = "14:00",
        location = "The Beach", summary = "A potluck soup on the beach.", shopsClosed = true, inGameOrder = 3,
        minigameTips = emptyList(),
        bringList = listOf(FestivalBringItem("luauSoup", emptyList(), "One good uncooked item", null)),
        shopStock = emptyList(),
    )
    val derby = FestivalRow(
        id = "trout-derby", name = "Trout Derby", season = "summer", days = listOf(20, 21), startTime = "06:10",
        endTime = "02:00", location = "The river", summary = "", shopsClosed = false, inGameOrder = 4,
        minigameTips = emptyList(), bringList = emptyList(), shopStock = emptyList(),
    )
    val winterStar = FestivalRow(
        id = "feast-of-the-winter-star", name = "Feast of the Winter Star", season = "winter", days = listOf(25),
        startTime = "09:00", endTime = "14:00", location = "Pelican Town", summary = "", shopsClosed = true,
        inGameOrder = 5, minigameTips = emptyList(), bringList = emptyList(), shopStock = emptyList(),
    )
    val festivals: List<FestivalRow> = listOf(egg, desert, luau, derby, winterStar)

    val calicoShop = PrizeShopRow(
        "calicoEgg", desert.id, CALICO_EGG, PrizeShopMode.BUY,
        listOf(
            PrizeShopStock(CHEAP, cost = 10, quantity = 1, limit = null, rotating = false),
            PrizeShopStock(MIDDLE, cost = 20, quantity = 1, limit = 10, rotating = false),
            PrizeShopStock(DEAR, cost = 30, quantity = 1, limit = null, rotating = true),
        ),
    )
    val derbyShop = PrizeShopRow(
        "goldenTag", derby.id, GOLDEN_TAG, PrizeShopMode.SEQUENCE,
        listOf(
            PrizeShopStock(TENT, cost = 1, quantity = 1, limit = 1, rotating = false),
            PrizeShopStock(HAT, cost = 1, quantity = 1, limit = 1, rotating = false),
            PrizeShopStock(BAIT, cost = 1, quantity = 20, limit = null, rotating = false),
        ),
    )
    val prizeShops: List<PrizeShopRow> = listOf(calicoShop, derbyShop)

    val tables: FestivalTables = FestivalTables(festivals, prizeShops)
}

/**
 * A Room [FarmStore] with one farm (current) on [start], the device-wide list choices and the festivals the list asked
 * the host to open: the half of iOS `CalendarTestBed` the festival list reads (`festivalList()`, `setDate`,
 * `savedExtras`). Every wait is bounded.
 */
internal class FestivalTestBed(
    private val room: RoomTestDb,
    name: String,
    start: Pair<Season, Int> = Season.SPRING to 4,
    year: Int = 1,
) {
    private val context: Context = ApplicationProvider.getApplicationContext()
    val preferences = context.getSharedPreferences("$name-farm", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listPreferences = context.getSharedPreferences("$name-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    val displayOptions = ListDisplayOptionsStore(listPreferences)
    val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    val farm: Long = timed { store.createFarm("A", FarmType.Standard) }
    val festivalsShown = mutableListOf<String>()

    init {
        setDate(start.first, start.second, year)
    }

    fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** The items the pages asked the host to open, in order (iOS `itemsOpened`). */
    val itemsOpened = mutableListOf<String>()

    /**
     * Festival [id]'s page over [tables] and this bed's store, item names from [FestivalFixtures.itemNames] (iOS
     * `detail(_:)`); fails for an id the tables do not hold.
     */
    fun detail(
        id: String,
        tables: FestivalTables = FestivalFixtures.tables,
        player: ChecklistPlayer = ChecklistPlayer.HOST,
        itemName: (String) -> String? = FestivalFixtures.itemNames::get,
    ): FestivalDetailModel =
        checkNotNull(FestivalDetailModel.of(id, tables, store, player, itemName, room.scope(Dispatchers.Default))) { id }
            .also { model -> model.openItem = { itemsOpened += it } }

    fun festivalList(tables: FestivalTables = FestivalFixtures.tables): FestivalsListModel =
        FestivalsListModel(tables, store, displayOptions, room.scope(Dispatchers.Default)).also { model ->
            model.openFestival = { festivalsShown += it }
        }

    /** Moves the farm to [season] [day], [year] (iOS `setDate`: the farm's context, which the store re-emits). */
    fun setDate(season: Season, day: Int, year: Int = 1) {
        timed { store.updateContext(farm) { it.copy(season = season, day = day, year = year) } }
    }

    /** The saved entry's extras for [listId], read from its raw key (iOS `savedExtras`); null when nothing is saved. */
    fun savedExtras(listId: String): Map<String, String>? =
        listPreferences.getString(listId, null)?.let { checkNotNull(ListDisplayOptionsStore.decode(it)).extras }

    companion object {
        const val TIMEOUT = 10_000L
    }
}

/**
 * Waits (bounded, idling the main looper, which carries the store's farm selection) until [actual] of the state equals
 * [expected], then asserts it: the wait's predicate is the assertion's own condition.
 */
internal fun <S, T> StateFlow<S>.assertEventually(expected: T, message: String = "", actual: (S) -> T) {
    val end = System.currentTimeMillis() + FestivalTestBed.TIMEOUT
    while (true) {
        shadowOf(Looper.getMainLooper()).idle()
        if (actual(value) == expected || System.currentTimeMillis() >= end) break
        Thread.sleep(10)
    }
    assertEquals(message, expected, actual(value))
}
