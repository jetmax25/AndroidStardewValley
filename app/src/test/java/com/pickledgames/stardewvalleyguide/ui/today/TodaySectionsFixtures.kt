package com.pickledgames.stardewvalleyguide.ui.today

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.today.TodayBundleItem
import com.pickledgames.stardewvalleyguide.today.TodayCart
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
import com.pickledgames.stardewvalleyguide.today.TodayVillagerLocation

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
