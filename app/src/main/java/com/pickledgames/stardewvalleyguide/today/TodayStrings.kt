package com.pickledgames.stardewvalleyguide.today

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season

/**
 * Every word the Today screen and its view model show, in one place so tests read what the screen says: iOS
 * `TodayText` (`Packages/TodayFeature/Sources/TodayFeature/TodayView.swift:177-248` at `034ccf35`), the view model's
 * strings (`TodayViewModel.swift`: loading, weekdays, the date line) and the screen's plain labels (`TodayView.swift`,
 * `TodayFeature.swift`). English constants for now: S9 moves them to string resources (decision D9). Plural forms
 * follow the iOS String Catalog's English variations (`Localizable.xcstrings`).
 */
object TodayStrings {

    // Screen labels (TodayView.swift, TodayFeature.swift)

    /** The tab's and the screen's title. */
    const val TODAY = "Today"
    const val NEXT_DAY = "Next day"
    const val BIRTHDAYS_TODAY = "Birthdays today"
    const val NO_BIRTHDAYS = "No birthdays today."
    const val IN_SEASON_NOW = "In season now"
    const val CROPS = "Crops"
    const val FISH = "Fish"
    const val FORAGE = "Forage"

    /** Under the Forage row: the list holds only items with a `forage` source, i.e. Foraging bundle items. */
    const val FORAGE_CAPTION = "Foraging bundle items only"
    const val EXPANDED = "Expanded"
    const val COLLAPSED = "Collapsed"

    /** The slider's label. */
    const val TIME = "Time"

    // View model (TodayViewModel.swift)

    /** Shown in Birthdays while the day loads (iOS `TodayViewModel.loadingText`). */
    const val LOADING = "Loading today…"

    /**
     * Android only (ASV-126): shown when a part of Today could not be read, in place of a list that would otherwise
     * look empty. iOS has no failure path (its reads cannot throw); S9 adds the translations.
     */
    const val LOAD_FAILED = "Today could not be loaded."

    fun weekday(weekday: FarmWeekday): String = when (weekday) {
        FarmWeekday.MONDAY -> "Monday"
        FarmWeekday.TUESDAY -> "Tuesday"
        FarmWeekday.WEDNESDAY -> "Wednesday"
        FarmWeekday.THURSDAY -> "Thursday"
        FarmWeekday.FRIDAY -> "Friday"
        FarmWeekday.SATURDAY -> "Saturday"
        FarmWeekday.SUNDAY -> "Sunday"
    }

    fun season(season: Season): String = when (season) {
        Season.SPRING -> "Spring"
        Season.SUMMER -> "Summer"
        Season.FALL -> "Fall"
        Season.WINTER -> "Winter"
    }

    /** "Summer 12, Year 2 · Friday". The weekday is [FarmDate.weekday]'s rule, never derived here. */
    fun dateText(date: FarmDate): String =
            "${season(date.season)} ${date.day}, Year ${date.year} · ${weekday(date.weekday)}"

    /**
     * Game time as the game shows it: `900` → "9:00 AM", `1830` → "6:30 PM", `2400` → "12:00 AM", `2600` → "2:00 AM".
     * From the digits, so it never follows the device's locale (iOS `TodayViewModel.timeText`).
     */
    fun timeText(time: Int): String {
        val hour = (time / 100) % 24
        val minute = time % 100
        val hour12 = if (hour % 12 == 0) 12 else hour % 12
        return "$hour12:${if (minute < 10) "0" else ""}$minute ${if (hour < 12) "AM" else "PM"}"
    }

    // Sections (iOS TodayText)

    /** A loved gift's second line under its birthday villager. */
    fun gift(gift: TodayGift, villager: String): String =
            if (gift.inSeason) "$villager loves it · in season" else "$villager loves it"

    const val CLOSED_TODAY = "Closed today"
    const val CART_IN_TOWN = "In town today"

    /** The cart's second line: the still-needed bundle items it may carry; null when there are none. */
    fun cartStock(cart: TodayCart): String? = when (val count = cart.stillNeededItemCount) {
        0 -> null
        1 -> "1 bundle item ${TodayCart.STOCK_LABEL}"
        else -> "$count bundle items ${TodayCart.STOCK_LABEL}"
    }

    const val QUEEN_RERUN = "Rerun"
    const val QUEEN_RERUN_DETAIL = "A recipe from an earlier episode"
    const val NEW_RECIPE = "New recipe on TV"
    const val BOOKSELLER = "The Bookseller ${TodaySection.BOOKSELLER_LABEL}"

    /** "Sunny-day schedule at 9:00 AM": the slider's game time. */
    fun time(time: Int): String = "${TodayLocations.SCHEDULE_LABEL} at ${timeText(time)}"

    fun harvest(harvest: TodayHarvest): String =
            harvest.quantity?.let { "Ready to harvest · $it planted" } ?: "Ready to harvest"

    fun daysLeft(order: TodaySpecialOrder): String =
            if (order.daysLeft == 1) "1 day left" else "${order.daysLeft} days left"

    /** "Goal: today" shows this many items; the rest are counted in a fact row (the planner lists them all). */
    const val GOAL_ITEMS_SHOWN = 5

    /** The goal items Today draws, and how many it leaves to the planner. */
    fun goalRows(items: List<TodayGoalItem>): Pair<List<TodayGoalItem>, Int> =
            items.take(GOAL_ITEMS_SHOWN) to maxOf(0, items.size - GOAL_ITEMS_SHOWN)

    /** "12 more in the Goal Planner". */
    fun goalMore(count: Int): String = "$count more in the Goal Planner"

    fun todo(todo: TodayTodo): String = if (todo.isOverdue) "Overdue" else "Due today"

    /** The plank over each section. */
    fun title(kind: TodaySectionKind): String = when (kind) {
        TodaySectionKind.BIRTHDAYS -> BIRTHDAYS_TODAY
        TodaySectionKind.FESTIVALS -> "Festivals"
        TodaySectionKind.SHOP_CLOSURES -> "Shops closed"
        TodaySectionKind.TRAVELING_CART -> "Traveling Cart"
        TodaySectionKind.QUEEN_OF_SAUCE -> "Queen of Sauce"
        TodaySectionKind.BOOKSELLER -> "Bookseller"
        TodaySectionKind.WHERE_IS_EVERYONE -> "Where is everyone"
        TodaySectionKind.BUNDLE_ITEMS -> "Bundle items in season"
        TodaySectionKind.CROPS_READY -> "Crops ready"
        TodaySectionKind.SPECIAL_ORDERS -> "Special orders"
        TodaySectionKind.TODOS -> "To-dos"
        TodaySectionKind.GOALS -> "Goal: today"
    }
}
