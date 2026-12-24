package com.pickledgames.stardewvalleyguide.today

import com.pickledgames.stardewvalleyguide.l10n.trn
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season

/**
 * Every word the Today screen and its view model show, in one place so tests read what the screen says: iOS
 * `TodayText` (`Packages/TodayFeature/Sources/TodayFeature/TodayView.swift:177-248` at `034ccf35`), the view model's
 * strings (`TodayViewModel.swift`: loading, weekdays, the date line) and the screen's plain labels (`TodayView.swift`,
 * `TodayFeature.swift`). Each is translated when it is read (ASV-661, decision D9), keyed by iOS's own catalog key;
 * what iOS leaves English at `034ccf35` (the date line's season, the clock) stays English.
 */
object TodayStrings {

    // Screen labels (TodayView.swift, TodayFeature.swift)

    /** The tab's and the screen's title. */
    val TODAY: String get() = trc("TodayFeature", "Today")
    val NEXT_DAY: String get() = tr("Next day")
    val BIRTHDAYS_TODAY: String get() = tr("Birthdays today")
    val NO_BIRTHDAYS: String get() = tr("No birthdays today.")
    val IN_SEASON_NOW: String get() = tr("In season now")
    val CROPS: String get() = tr("Crops")
    val FISH: String get() = tr("Fish")
    val FORAGE: String get() = tr("Forage")

    /** Under the Forage row: the list holds only items with a `forage` source, i.e. Foraging bundle items. */
    val FORAGE_CAPTION: String get() = tr("Foraging bundle items only")
    val EXPANDED: String get() = tr("Expanded")
    val COLLAPSED: String get() = tr("Collapsed")

    /** The slider's label. */
    val TIME: String get() = trc("TodayFeature", "Time")

    // View model (TodayViewModel.swift)

    /** Shown in Birthdays while the day loads (iOS `TodayViewModel.loadingText`). */
    val LOADING: String get() = tr("Loading today…")

    /**
     * Android only (ASV-126): shown when a part of Today could not be read, in place of a list that would otherwise
     * look empty. iOS has no failure path (its reads cannot throw); S9 adds the translations.
     */
    val LOAD_FAILED: String get() = tr("Today could not be loaded.")

    fun weekday(weekday: FarmWeekday): String = when (weekday) {
        FarmWeekday.MONDAY -> tr("Monday")
        FarmWeekday.TUESDAY -> tr("Tuesday")
        FarmWeekday.WEDNESDAY -> tr("Wednesday")
        FarmWeekday.THURSDAY -> tr("Thursday")
        FarmWeekday.FRIDAY -> tr("Friday")
        FarmWeekday.SATURDAY -> tr("Saturday")
        FarmWeekday.SUNDAY -> tr("Sunday")
    }

    /** The season's English name: iOS leaves it English in the date line (`TodayViewModel.swift:218`). */
    fun season(season: Season): String = when (season) {
        Season.SPRING -> L("Spring")
        Season.SUMMER -> L("Summer")
        Season.FALL -> L("Fall")
        Season.WINTER -> L("Winter")
    }

    /** "Summer 12, Year 2 · Friday". The weekday is [FarmDate.weekday]'s rule, never derived here. */
    fun dateText(date: FarmDate): String =
            tr("%@ %lld, Year %lld · %@", season(date.season), date.day, date.year, weekday(date.weekday))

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
            if (gift.inSeason) tr("%@ loves it · in season", villager) else tr("%@ loves it", villager)

    val CLOSED_TODAY: String get() = tr("Closed today")
    val CART_IN_TOWN: String get() = tr("In town today")

    /** The cart's second line: the still-needed bundle items it may carry; null when there are none. */
    fun cartStock(cart: TodayCart): String? = when (val count = cart.stillNeededItemCount) {
        0 -> null
        else -> trn(count, "%lld bundle item %@", "%lld bundle items %@", count, TodayCart.STOCK_LABEL)
    }

    val QUEEN_RERUN: String get() = tr("Rerun")
    val QUEEN_RERUN_DETAIL: String get() = tr("A recipe from an earlier episode")
    val NEW_RECIPE: String get() = tr("New recipe on TV")
    val BOOKSELLER: String get() = tr("The Bookseller %@", TodaySection.BOOKSELLER_LABEL)

    /** "Sunny-day schedule at 9:00 AM": the slider's game time. */
    fun time(time: Int): String = tr("%@ at %@", TodayLocations.SCHEDULE_LABEL, timeText(time))

    fun harvest(harvest: TodayHarvest): String =
            harvest.quantity?.let { tr("Ready to harvest · %@ planted", it) } ?: tr("Ready to harvest")

    fun daysLeft(order: TodaySpecialOrder): String =
            trn(order.daysLeft, "%lld day left", "%lld days left")

    /** "Goal: today" shows this many items; the rest are counted in a fact row (the planner lists them all). */
    const val GOAL_ITEMS_SHOWN = 5

    /** The goal items Today draws, and how many it leaves to the planner. */
    fun goalRows(items: List<TodayGoalItem>): Pair<List<TodayGoalItem>, Int> =
            items.take(GOAL_ITEMS_SHOWN) to maxOf(0, items.size - GOAL_ITEMS_SHOWN)

    /** "12 more in the Goal Planner". */
    fun goalMore(count: Int): String = tr("%lld more in the Goal Planner", count)

    fun todo(todo: TodayTodo): String = if (todo.isOverdue) trc("TodayFeature", "Overdue") else tr("Due today")

    /** The plank over each section. */
    fun title(kind: TodaySectionKind): String = when (kind) {
        TodaySectionKind.BIRTHDAYS -> BIRTHDAYS_TODAY
        TodaySectionKind.FESTIVALS -> tr("Festivals")
        TodaySectionKind.SHOP_CLOSURES -> tr("Shops closed")
        TodaySectionKind.TRAVELING_CART -> tr("Traveling Cart")
        TodaySectionKind.QUEEN_OF_SAUCE -> tr("Queen of Sauce")
        TodaySectionKind.BOOKSELLER -> tr("Bookseller")
        TodaySectionKind.WHERE_IS_EVERYONE -> tr("Where is everyone")
        TodaySectionKind.BUNDLE_ITEMS -> tr("Bundle items in season")
        TodaySectionKind.CROPS_READY -> tr("Crops ready")
        TodaySectionKind.SPECIAL_ORDERS -> tr("Special orders")
        TodaySectionKind.TODOS -> tr("To-dos")
        TodaySectionKind.GOALS -> tr("Goal: today")
    }
}
