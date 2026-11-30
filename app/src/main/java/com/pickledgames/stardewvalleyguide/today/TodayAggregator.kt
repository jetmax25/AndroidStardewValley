package com.pickledgames.stardewvalleyguide.today

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules

/**
 * Builds a [TodaySnapshot] for a farm day: a 1:1 port of iOS `TodayAggregator` at `034ccf35`
 * (`Packages/TodayFeature/Sources/TodayFeature/TodayAggregator.swift`).
 *
 * Pure given its data source: the day is a parameter ([FarmDate]), never the device's date, and no weekday rule lives
 * here (the calendar's rows come through [TodayDataSource.calendar]). Free: no Pro check.
 *
 * - Birthdays: villagers whose birthday is the day **and** who are around ([FriendshipRules.isAvailable]: Kent from
 *   Spring 1, Year 2; Leo once Ginger Island is unlocked). The section is always present. Loved gifts obtainable in
 *   the day's season come first.
 * - Traveling Cart: present on a cart day, with the still-needed bundle items it may carry.
 * - Where is everyone: the time is clamped to `600…2600` and snapped down to a 10-minute step; a villager with no
 *   entry yet reads "Not out yet".
 * - Bundle items: open items with an item-graph source in the day's season; one with no source is never listed.
 * - Special orders: those with at least one day left.
 * - To-dos: overdue ones first, then those due that day.
 * - Goal: today: the data source's goal items, last; left out when there are none.
 * - Every section but Birthdays is left out when empty; the order is [TodaySectionKind]'s.
 *
 * The rules are one pure function over [TodayDayInputs] ([Companion.snapshot]), callable on any thread; [snapshot]
 * gathers the inputs through the data source and calls it, so both paths agree. [TodayDay] keeps a day's inputs.
 */
class TodayAggregator(private val dataSource: TodayDataSource) {

    /** The snapshot for [date], with "where is everyone" at game time [time]. */
    suspend fun snapshot(date: FarmDate, time: Int): TodaySnapshot {
        val snapped = gameTime(time)
        return snapshot(inputs(date, listOf(snapped)), date, snapped)
    }

    /** The day after [date], for reminders and widgets. */
    suspend fun snapshotForTomorrow(date: FarmDate, time: Int): TodaySnapshot = snapshot(date.adding(days = 1), time)

    /** The data source's answers for [date], with "where is everyone" at each of [times] (snapped). */
    suspend fun inputs(date: FarmDate, times: List<Int>): TodayDayInputs {
        val villagers = dataSource.villagers()
        val island = dataSource.gingerIslandUnlocked()
        val giftable = villagers
                .filter { isBirthdayAndAround(it.id, it.birthday, date, island) }
                .filter { dataSource.canGift(it.id, date) }
        val calendar = dataSource.calendar(date)
        val locations = LinkedHashMap<Int, List<TodayVillagerLocation>>()
        for (t in times.map(::gameTime)) {
            if (t !in locations) locations[t] = dataSource.villagerLocations(date, t)
        }
        return TodayDayInputs(
                gingerIslandUnlocked = island,
                villagers = villagers,
                giftable = giftable.map { it.id }.toSet(),
                calendar = calendar,
                stillNeededCartItemCount = if (calendar.travelingCart) dataSource.stillNeededCartItemCount() else 0,
                locationsByTime = locations,
                openBundleItems = dataSource.openBundleItems(),
                harvests = dataSource.harvests(date),
                specialOrders = dataSource.activeSpecialOrders(date),
                todos = dataSource.todos(date),
                goalItems = dataSource.goalItems(date),
        )
    }

    companion object {
        const val EARLIEST_TIME = 600
        const val LATEST_TIME = 2600

        /** The slider's steps: every 10-minute game time from 6:00 AM to 2:00 AM (`600, 610, …, 650, 700, …, 2600`), 121. */
        val sliderTimes: List<Int> = (EARLIEST_TIME..LATEST_TIME step 10).filter { it % 100 < 60 }

        /** The snapshot [inputs] give for [date] at game time [time]. Pure: runs on any thread. */
        fun snapshot(inputs: TodayDayInputs, date: FarmDate, time: Int): TodaySnapshot {
            val snapped = gameTime(time)
            val calendar = inputs.calendar
            val sections = mutableListOf<TodaySection>(TodaySection.Birthdays(birthdays(inputs, date)))

            if (calendar.festivals.isNotEmpty()) sections += TodaySection.Festivals(calendar.festivals)
            if (calendar.shopClosures.isNotEmpty()) sections += TodaySection.ShopClosures(calendar.shopClosures)
            if (calendar.travelingCart) {
                sections += TodaySection.TravelingCart(TodayCart(stillNeededItemCount = inputs.stillNeededCartItemCount))
            }
            if (calendar.queenOfSauce.isNotEmpty()) sections += TodaySection.QueenOfSauce(calendar.queenOfSauce)
            if (calendar.booksellerMayVisit) sections += TodaySection.Bookseller

            val villagers = inputs.locationsByTime[snapped].orEmpty()
            if (villagers.isNotEmpty()) sections += TodaySection.WhereIsEveryone(TodayLocations(snapped, villagers))

            val bundleItems = inputs.openBundleItems
                    .filter { date.season in it.seasons }
                    .map { TodayBundleItem(it.item, it.bundleName) }
            if (bundleItems.isNotEmpty()) sections += TodaySection.BundleItems(bundleItems)

            if (inputs.harvests.isNotEmpty()) sections += TodaySection.CropsReady(inputs.harvests)

            val orders = inputs.specialOrders.filter { it.daysLeft >= 1 }
            if (orders.isNotEmpty()) sections += TodaySection.SpecialOrders(orders)

            val todos = dueTodos(inputs.todos)
            if (todos.isNotEmpty()) sections += TodaySection.Todos(todos)

            // The goals' items for the day, as the host gave them (empty when not Pro or no goal: omitted).
            if (inputs.goalItems.isNotEmpty()) sections += TodaySection.Goals(inputs.goalItems)

            return TodaySnapshot(date = date, time = snapped, sections = sections)
        }

        // Rules (shared with the assistant's farm context)

        /**
         * Whether [birthday] falls on [date] and the villager is around that day. The one birthday rule Today and the
         * assistant's "what should I do today" read.
         */
        fun isBirthdayAndAround(villagerId: String, birthday: Birthday?, date: FarmDate, gingerIslandUnlocked: Boolean): Boolean =
                FriendshipRules.isBirthday(birthday, today = date.absoluteDay) &&
                        FriendshipRules.isAvailable(villagerId, today = date.absoluteDay, gingerIslandUnlocked = gingerIslandUnlocked)

        /** [time] within `600…2600`, snapped down to a 10-minute step (`1347` → `1340`; `1075` → `1050`). */
        fun gameTime(time: Int): Int {
            val clamped = time.coerceIn(EARLIEST_TIME, LATEST_TIME)
            val minutes = minOf(clamped % 100, 50) / 10 * 10
            return clamped / 100 * 100 + minutes
        }

        /** Overdue first, then due that day, each in the source's order; the rest are not Today's. */
        internal fun dueTodos(todos: List<TodayTodo>): List<TodayTodo> =
                todos.filter { it.isOverdue } + todos.filter { !it.isOverdue && it.isDueToday }

        private fun birthdays(inputs: TodayDayInputs, date: FarmDate): List<TodayBirthday> =
                inputs.villagers
                        .filter { isBirthdayAndAround(it.id, it.birthday, date, inputs.gingerIslandUnlocked) }
                        .map { villager ->
                            val gifts = villager.lovedGifts.map { TodayGift(it.item, inSeason = date.season in it.seasons) }
                            TodayBirthday(
                                    villagerId = villager.id,
                                    name = villager.name,
                                    lovedGifts = gifts.filter { it.inSeason } + gifts.filter { !it.inSeason },
                                    canGiftToday = villager.id in inputs.giftable,
                            )
                        }
    }
}

/**
 * A farm day as the Today screen holds it: the day's inputs, with "where is everyone" at every slider step, so moving
 * the slider re-reads values and never the stores.
 */
data class TodayDay(val date: FarmDate, val inputs: TodayDayInputs) {
    /** The day's snapshot with "where is everyone" at game time [time] (snapped). */
    fun snapshot(time: Int): TodaySnapshot = TodayAggregator.snapshot(inputs, date, time)
}
