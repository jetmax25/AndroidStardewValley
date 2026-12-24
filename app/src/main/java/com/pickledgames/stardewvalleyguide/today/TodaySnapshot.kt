package com.pickledgames.stardewvalleyguide.today

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.farm.FarmDate

// Everything relevant to one farm day, as plain values: a 1:1 port of iOS `TodaySnapshot.swift` at `034ccf35`
// (`Packages/TodayFeature/Sources/TodayFeature/TodaySnapshot.swift`). [TodayAggregator] builds it from a
// [TodayDataSource]; the Today screen, reminders and widgets read it.

/** An item with its stable id (the pipeline item graph's, iOS `GDItemID`), so a row can open it. */
data class TodayItemRef(val id: String, val name: String)

/** A loved gift, and whether something can give it in the day's season. */
data class TodayGift(val item: TodayItemRef, val inSeason: Boolean)

/** A villager whose birthday is the day and who is around (`FriendshipRules.isAvailable`). */
data class TodayBirthday(
        val villagerId: String,
        val name: String,
        /** Loved gifts, those obtainable in the day's season first, each group in the source's order. */
        val lovedGifts: List<TodayGift>,
        /** Whether a gift can still be given to them that day (`FriendshipRules.canGiftToday`, through the farm's log). */
        val canGiftToday: Boolean,
)

data class TodayFestival(
        /** iOS `GDFestival.id`. */
        val id: String,
        val name: String,
)

/**
 * The Traveling Cart is in town. Its stock is random (`Shops.json` lists none), so the count is of still-needed
 * bundle items the cart can carry, never a promise it has them.
 */
data class TodayCart(
        /** Still-needed Community Center items flagged `travelingMerchant` in the bundle table. */
        val stillNeededItemCount: Int,
) {
    companion object {
        val STOCK_LABEL: String get() = tr("may be in stock")
    }
}

/** The Queen of Sauce airs: a new recipe (Sunday) or a rerun (Wednesday), as the calendar's rows say. */
data class TodayQueenOfSauce(
        /** The recipe a new episode teaches; null for a rerun (the game picks it at random). */
        val recipe: TodayItemRef?,
        val isRerun: Boolean,
)

/** Where a villager is at the snapshot's game time on a sunny day. */
data class TodayVillagerLocation(
        val villagerId: String,
        val name: String,
        /** The schedule entry's place; null before the villager's first entry of the day. */
        val location: String?,
) {
    /** The place, or "Not out yet". */
    val locationText: String
        get() = location ?: NOT_OUT_YET

    companion object {
        /** Shown for a villager whose schedule has no entry yet at that time: never dropped, never invented. */
        val NOT_OUT_YET: String get() = tr("Not out yet")
    }
}

/** "Where is everyone": every villager around, at one game time. */
data class TodayLocations(
        /** Game time, `600…2600` in 10-minute steps (`1830` = 6:30 PM, `2600` = 2:00 AM). */
        val time: Int,
        val villagers: List<TodayVillagerLocation>,
) {
    companion object {
        /** The app cannot know the weather, so the sunny-day plan is shown and labelled. */
        val SCHEDULE_LABEL: String get() = tr("Sunny-day schedule")
    }
}

/** An open Community Center bundle item. */
data class TodayBundleItem(val item: TodayItemRef, val bundleName: String)

/** A recorded planting with something to pick. */
data class TodayHarvest(
        /** The planting's id in the `plantings` domain. */
        val plantingId: String,
        val crop: TodayItemRef,
        val quantity: Int?,
)

/** A special order under way and the days left on it. */
data class TodaySpecialOrder(
        /** iOS `GDSpecialOrder.id`. */
        val id: String,
        val name: String,
        /** The stored due day ([FarmDate.absoluteDay]). */
        val dueDay: Int,
        /** [dueDay] − the day; at least 1 in a snapshot (an expired order is left out). */
        val daysLeft: Int,
)

/** An open to-do as it reads on the day. */
data class TodayTodo(
        val id: String,
        val title: String,
        val isOverdue: Boolean,
        val isDueToday: Boolean,
        val linkedItem: TodayItemRef?,
)

/**
 * One item of a goal's current-season bucket, as plain values: this package imports no goal type. The host lists these
 * only for a Pro user with a goal (the Pro check is the host's).
 */
data class TodayGoalItem(
        /** The goal kind's raw value (`communityCenter`, `perfection`, `walnutRoom`), handed back to the host's check-off. */
        val goalKind: String,
        /** "Community Center". */
        val goalTitle: String,
        /** The requirement's id within its goal (e.g. `Spring Crops Bundle|Parsnip`). */
        val id: String,
        val title: String,
        /** Its group, with any note ("Exotic Foraging Bundle · any 5 of 9"). */
        val group: String,
        val item: TodayItemRef?,
) {
    /** "Community Center · Spring Crops Bundle", the goal's title translated here ([goalTitle] stays English). */
    val subtitle: String
        get() = tr("%@ · %@", tr(goalTitle), group)
}

/** The sections, in the order the snapshot lists them (the goal's items last). */
enum class TodaySectionKind {
    BIRTHDAYS, FESTIVALS, SHOP_CLOSURES, TRAVELING_CART, QUEEN_OF_SAUCE, BOOKSELLER, WHERE_IS_EVERYONE, BUNDLE_ITEMS,
    CROPS_READY, SPECIAL_ORDERS, TODOS, GOALS
}

sealed interface TodaySection {
    val kind: TodaySectionKind

    /** Always present, empty or not: the screen keeps the "No birthdays today." line. */
    data class Birthdays(val rows: List<TodayBirthday>) : TodaySection {
        override val kind get() = TodaySectionKind.BIRTHDAYS
    }

    data class Festivals(val rows: List<TodayFestival>) : TodaySection {
        override val kind get() = TodaySectionKind.FESTIVALS
    }

    /** iOS `GDShopClosure.shopName`s. */
    data class ShopClosures(val rows: List<String>) : TodaySection {
        override val kind get() = TodaySectionKind.SHOP_CLOSURES
    }

    data class TravelingCart(val cart: TodayCart) : TodaySection {
        override val kind get() = TodaySectionKind.TRAVELING_CART
    }

    data class QueenOfSauce(val rows: List<TodayQueenOfSauce>) : TodaySection {
        override val kind get() = TodaySectionKind.QUEEN_OF_SAUCE
    }

    /** The Bookseller may visit: the data lists possible days and no day is certain. */
    data object Bookseller : TodaySection {
        override val kind get() = TodaySectionKind.BOOKSELLER
    }

    data class WhereIsEveryone(val locations: TodayLocations) : TodaySection {
        override val kind get() = TodaySectionKind.WHERE_IS_EVERYONE
    }

    data class BundleItems(val rows: List<TodayBundleItem>) : TodaySection {
        override val kind get() = TodaySectionKind.BUNDLE_ITEMS
    }

    data class CropsReady(val rows: List<TodayHarvest>) : TodaySection {
        override val kind get() = TodaySectionKind.CROPS_READY
    }

    data class SpecialOrders(val rows: List<TodaySpecialOrder>) : TodaySection {
        override val kind get() = TodaySectionKind.SPECIAL_ORDERS
    }

    data class Todos(val rows: List<TodayTodo>) : TodaySection {
        override val kind get() = TodaySectionKind.TODOS
    }

    /** "Goal: today", the active goals' items for the day's season. */
    data class Goals(val rows: List<TodayGoalItem>) : TodaySection {
        override val kind get() = TodaySectionKind.GOALS
    }

    companion object {
        /** "May visit": the Bookseller section's wording. */
        val BOOKSELLER_LABEL: String get() = tr("may visit")
    }
}

/** One farm day, at one game time. */
data class TodaySnapshot(
        val date: FarmDate,
        /** Game time "where is everyone" was read at (600…2600). */
        val time: Int,
        /** Ordered by [TodaySectionKind]; every section but Birthdays is left out when it has nothing. */
        val sections: List<TodaySection>,
) {
    val kinds: List<TodaySectionKind>
        get() = sections.map { it.kind }

    fun section(kind: TodaySectionKind): TodaySection? = sections.firstOrNull { it.kind == kind }

    private inline fun <reified T : TodaySection> find(): T? = sections.firstNotNullOfOrNull { it as? T }

    val birthdays: List<TodayBirthday>
        get() = find<TodaySection.Birthdays>()?.rows.orEmpty()

    val festivals: List<TodayFestival>
        get() = find<TodaySection.Festivals>()?.rows.orEmpty()

    val shopClosures: List<String>
        get() = find<TodaySection.ShopClosures>()?.rows.orEmpty()

    val travelingCart: TodayCart?
        get() = find<TodaySection.TravelingCart>()?.cart

    val queenOfSauce: List<TodayQueenOfSauce>
        get() = find<TodaySection.QueenOfSauce>()?.rows.orEmpty()

    val booksellerMayVisit: Boolean
        get() = section(TodaySectionKind.BOOKSELLER) != null

    val locations: TodayLocations?
        get() = find<TodaySection.WhereIsEveryone>()?.locations

    val bundleItems: List<TodayBundleItem>
        get() = find<TodaySection.BundleItems>()?.rows.orEmpty()

    val cropsReady: List<TodayHarvest>
        get() = find<TodaySection.CropsReady>()?.rows.orEmpty()

    val specialOrders: List<TodaySpecialOrder>
        get() = find<TodaySection.SpecialOrders>()?.rows.orEmpty()

    val todos: List<TodayTodo>
        get() = find<TodaySection.Todos>()?.rows.orEmpty()

    val goalItems: List<TodayGoalItem>
        get() = find<TodaySection.Goals>()?.rows.orEmpty()
}
