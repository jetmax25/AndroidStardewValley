package com.pickledgames.stardewvalleyguide.ui.today

import com.pickledgames.stardewvalleyguide.calendar.CalendarEngine
import com.pickledgames.stardewvalleyguide.calendar.CalendarEntry
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.today.TodayBundleItem
import com.pickledgames.stardewvalleyguide.today.TodayBundleItemSource
import com.pickledgames.stardewvalleyguide.today.TodayCalendarDay
import com.pickledgames.stardewvalleyguide.today.TodayCart
import com.pickledgames.stardewvalleyguide.today.TodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayFestival
import com.pickledgames.stardewvalleyguide.today.TodayForageRow
import com.pickledgames.stardewvalleyguide.today.TodayGoalItem
import com.pickledgames.stardewvalleyguide.today.TodayHarvest
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import com.pickledgames.stardewvalleyguide.today.TodayLocations
import com.pickledgames.stardewvalleyguide.today.TodayQueenOfSauce
import com.pickledgames.stardewvalleyguide.today.TodaySection
import com.pickledgames.stardewvalleyguide.today.TodaySnapshot
import com.pickledgames.stardewvalleyguide.today.TodaySpecialOrder
import com.pickledgames.stardewvalleyguide.today.TodayStrings
import com.pickledgames.stardewvalleyguide.today.TodayTodo
import com.pickledgames.stardewvalleyguide.today.TodayUiState
import com.pickledgames.stardewvalleyguide.today.TodayVillager
import com.pickledgames.stardewvalleyguide.today.TodayVillagerLocation
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleContext
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleResolver

/** Fixed Today states with every section kind (ASV-135), shared by the sections' tests and goldens. */
internal object TodaySectionsFixtures {

    val PARSNIP = TodayItemRef("(O)24", "Parsnip")
    val STIR_FRY = TodayItemRef("(O)606", "Stir Fry")
    val GEORGE = TodaySpecialOrder("gifts-for-george", "Gifts for George", dueDay = 8, daysLeft = 1)
    val WATER = TodayTodo("water", "Water the crops", isOverdue = false, isDueToday = true, linkedItem = null)
    val SEEDS = TodayTodo("seeds", "Buy Parsnip Seeds", isOverdue = true, isDueToday = false, linkedItem = PARSNIP)
    val ABIGAIL = TodayVillagerLocation("Abigail", "Abigail", "Pierre's General Store")

    /** Seven Community Center items: Today draws five and counts two. */
    val GOALS = listOf("Parsnip", "Green Bean", "Cauliflower", "Potato", "Wild Horseradish", "Daffodil", "Leek").mapIndexed { i, name ->
        val bundle = if (i < 4) "Spring Crops Bundle" else "Spring Foraging Bundle"
        TodayGoalItem(
            goalKind = "communityCenter",
            goalTitle = "Community Center",
            id = "$bundle|$name",
            title = name,
            group = bundle,
            item = if (name == "Leek" || name == "Potato") null else TodayItemRef("goal-$i", name),
        )
    }

    /** Every section kind, in [com.pickledgames.stardewvalleyguide.today.TodaySectionKind]'s order. */
    fun allKindsSections(cartCount: Int = 3): List<TodaySection> = listOf(
        TodaySection.Birthdays(emptyList()),
        TodaySection.Festivals(listOf(TodayFestival("egg-festival", "Egg Festival"))),
        TodaySection.ShopClosures(listOf("Pierre's General Store", "Harvey's Clinic")),
        TodaySection.TravelingCart(TodayCart(stillNeededItemCount = cartCount)),
        TodaySection.QueenOfSauce(listOf(TodayQueenOfSauce(STIR_FRY, isRerun = false), TodayQueenOfSauce(null, isRerun = true))),
        TodaySection.Bookseller,
        TodaySection.WhereIsEveryone(
            TodayLocations(
                900,
                listOf(
                    ABIGAIL,
                    TodayVillagerLocation("Alex", "Alex", null),
                    TodayVillagerLocation("Caroline", "Caroline", "Town Square"),
                ),
            ),
        ),
        TodaySection.BundleItems(
            listOf(
                TodayBundleItem(PARSNIP, "Spring Crops Bundle"),
                TodayBundleItem(TodayItemRef("(O)18", "Daffodil"), "Spring Foraging Bundle"),
            ),
        ),
        TodaySection.CropsReady(
            listOf(
                TodayHarvest("planting-1", PARSNIP, quantity = 12),
                TodayHarvest("planting-2", TodayItemRef("(O)190", "Cauliflower"), quantity = null),
            ),
        ),
        TodaySection.SpecialOrders(listOf(GEORGE, TodaySpecialOrder("aquatic-overpopulation", "Aquatic Overpopulation", 12, 5))),
        TodaySection.Todos(listOf(SEEDS, WATER)),
        TodaySection.Goals(GOALS),
    )

    /** A settled Today with every section kind: Spring 7, Year 1, at 9:00 AM. */
    fun allKinds(cartCount: Int = 3): TodayUiState {
        val date = FarmDate.of(FarmContext(day = 7, season = Season.SPRING, year = 1))
        return TodayUiState(
            farmName = "Hazel Farm",
            dateText = TodayStrings.dateText(date),
            cropCount = 17,
            fishCount = 51,
            forage = listOf(TodayForageRow("(O)18", "Daffodil"), TodayForageRow("(O)16", "Wild Horseradish")),
            inSeasonLoaded = true,
            snapshot = TodaySnapshot(date, 900, allKindsSections(cartCount)),
            sliderTime = 900,
        )
    }
}

/**
 * The shipped tables read as the host's data source reads them (iOS `AppShellTodayDataSource.calendar(on:)` and
 * `villagerLocations(on:at:)` at `034ccf35`): the season calendar's day, and every villager around with where their
 * sunny-day schedule puts them (no farm flags or hearts). The farm's own records (bundles, plantings, orders, to-dos,
 * goals) are ASV-125's and empty here, so the cart has no stock line.
 */
internal class ShippedTablesTodayDataSource(private val guide: GuideData) : TodayDataSource {
    override suspend fun gingerIslandUnlocked() = false
    override suspend fun villagers() = guide.villagers().rows.map { TodayVillager(it.id, it.name, it.birthday, emptyList()) }
    override suspend fun canGift(villagerId: String, day: FarmDate) = true

    override suspend fun calendar(day: FarmDate): TodayCalendarDay {
        val engine = CalendarEngine.from(guide)
        val festivalRows = guide.festivals().rows
        val items = guide.itemGraph()
        val festivals = mutableListOf<TodayFestival>()
        val shops = mutableListOf<String>()
        var cart = false
        val queen = mutableListOf<TodayQueenOfSauce>()
        var bookseller = false
        for (entry in engine.day(day.season, day.day, day.year).entries) {
            when (entry) {
                is CalendarEntry.Festival -> {
                    festivals += TodayFestival(entry.festivalId, festivalRows.firstOrNull { it.id == entry.festivalId }?.name ?: entry.festivalId)
                    if (entry.festivalId == "desert-festival") cart = true
                }
                is CalendarEntry.ShopClosure -> shops += entry.shopName
                CalendarEntry.TravelingCart, CalendarEntry.NightMarket -> cart = true
                is CalendarEntry.QueenOfSauce -> {
                    val recipe = entry.recipeItemId?.let { id -> items.item(id)?.let { TodayItemRef(id, it.name) } }
                    queen += TodayQueenOfSauce(recipe, entry.isRerun)
                }
                CalendarEntry.Bookseller -> bookseller = true
                is CalendarEntry.Birthday, CalendarEntry.KrobusSpecial -> Unit
            }
        }
        return TodayCalendarDay(festivals, shops, cart, queen, bookseller)
    }

    override suspend fun stillNeededCartItemCount() = 0

    override suspend fun villagerLocations(day: FarmDate, time: Int): List<TodayVillagerLocation> {
        val resolver = ScheduleResolver(guide.schedules().rows)
        val context = ScheduleContext(season = day.season, dayOfMonth = day.day, weekday = day.weekday, year = day.year)
        return guide.villagers().rows
            .filter { FriendshipRules.isAvailable(it.id, today = day.absoluteDay, gingerIslandUnlocked = false) }
            .map { TodayVillagerLocation(it.id, it.name, resolver.location(it.id, time, context)?.locationName) }
    }

    override suspend fun openBundleItems() = emptyList<TodayBundleItemSource>()
    override suspend fun harvests(day: FarmDate) = emptyList<TodayHarvest>()
    override suspend fun activeSpecialOrders(day: FarmDate) = emptyList<TodaySpecialOrder>()
    override suspend fun todos(day: FarmDate) = emptyList<TodayTodo>()
    override suspend fun goalItems(day: FarmDate) = emptyList<TodayGoalItem>()
}
