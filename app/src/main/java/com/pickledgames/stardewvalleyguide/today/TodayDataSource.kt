package com.pickledgames.stardewvalleyguide.today

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.Birthday

// What the Today aggregator reads: a 1:1 port of iOS `TodayDataSource.swift` at `034ccf35`
// (`Packages/TodayFeature/Sources/TodayFeature/TodayDataSource.swift`).

/**
 * A villager as the aggregator needs them: who, their birthday, and their loved gifts with the seasons something can
 * give each one (empty: no source in the item graph).
 */
data class TodayVillager(
        /** iOS `GDVillager.id`. */
        val id: String,
        val name: String,
        val birthday: Birthday?,
        val lovedGifts: List<Gift>,
) {
    data class Gift(val item: TodayItemRef, val seasons: Set<Season>)
}

/**
 * One calendar day as the season calendar's engine reads it (the real source implements this over the calendar
 * engine): the aggregator applies no weekday rule of its own.
 */
data class TodayCalendarDay(
        val festivals: List<TodayFestival>,
        val shopClosures: List<String>,
        /** The cart is in town: its weekly days, and the festivals it comes to (Desert Festival, Night Market). */
        val travelingCart: Boolean,
        val queenOfSauce: List<TodayQueenOfSauce>,
        /** One of the Bookseller's possible days. */
        val booksellerMayVisit: Boolean,
) {
    companion object {
        val EMPTY = TodayCalendarDay(
                festivals = emptyList(), shopClosures = emptyList(), travelingCart = false,
                queenOfSauce = emptyList(), booksellerMayVisit = false
        )
    }
}

/** An open Community Center bundle item, with the seasons its item-graph sources give it in (empty: no source). */
data class TodayBundleItemSource(val item: TodayItemRef, val bundleName: String, val seasons: Set<Season>)

/**
 * What the aggregator reads, as plain values. The real source (ASV-125) implements it over the farm store and the
 * bundled tables. Every answer is for the `day` it is asked about, never the device's date. iOS runs these on the main
 * actor; here they suspend, so an implementation picks its own dispatcher.
 */
interface TodayDataSource {
    /** A farm fact `FriendshipRules.isAvailable` reads (Leo). */
    suspend fun gingerIslandUnlocked(): Boolean

    suspend fun villagers(): List<TodayVillager>

    /** Whether a gift can still be given to the villager on [day]. */
    suspend fun canGift(villagerId: String, day: FarmDate): Boolean

    suspend fun calendar(day: FarmDate): TodayCalendarDay

    /** Still-needed bundle items the Traveling Cart can carry. */
    suspend fun stillNeededCartItemCount(): Int

    /**
     * Every villager around on [day] (availability already applied) and where their sunny-day schedule puts them at
     * game time [time]; `location` null before their first entry.
     */
    suspend fun villagerLocations(day: FarmDate, time: Int): List<TodayVillagerLocation>

    /** The farm's open bundle items, whatever the season. */
    suspend fun openBundleItems(): List<TodayBundleItemSource>

    /** Recorded plantings with something to pick on [day]. */
    suspend fun harvests(day: FarmDate): List<TodayHarvest>

    /** Special orders under way, with the days left as of [day]. */
    suspend fun activeSpecialOrders(day: FarmDate): List<TodaySpecialOrder>

    /** Open to-dos as they read on [day], with their overdue and due-that-day flags. */
    suspend fun todos(day: FarmDate): List<TodayTodo>

    /**
     * The items of the farm's goals planned into [day]'s season. Empty when there is no goal, and when the user is not
     * Pro: the host decides that; this package never checks Pro.
     */
    suspend fun goalItems(day: FarmDate): List<TodayGoalItem>
}

/**
 * Everything a [TodayDataSource] answers for one day, as plain values. Gathered once, then aggregated anywhere:
 * [TodayAggregator.snapshot] over these inputs is pure, so the Today screen builds a day off the main thread and a
 * slider move re-reads these values instead of the stores.
 */
data class TodayDayInputs(
        val gingerIslandUnlocked: Boolean,
        val villagers: List<TodayVillager>,
        /** The villagers a gift can still be given to on the day ([TodayDataSource.canGift]). Only the day's birthday villagers are asked. */
        val giftable: Set<String>,
        val calendar: TodayCalendarDay,
        val stillNeededCartItemCount: Int,
        /** "Where is everyone" at each game time gathered, keyed by the snapped time ([TodayAggregator.gameTime]). */
        val locationsByTime: Map<Int, List<TodayVillagerLocation>>,
        val openBundleItems: List<TodayBundleItemSource>,
        val harvests: List<TodayHarvest>,
        val specialOrders: List<TodaySpecialOrder>,
        val todos: List<TodayTodo>,
        /** [TodayDataSource.goalItems]. */
        val goalItems: List<TodayGoalItem> = emptyList(),
)
