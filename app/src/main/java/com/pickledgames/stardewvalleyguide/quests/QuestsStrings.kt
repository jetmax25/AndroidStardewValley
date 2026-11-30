package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import java.text.NumberFormat
import java.util.Locale

/**
 * The app's words for the quests data, never a raw enum value on screen: iOS `QuestsText`
 * (`Packages/QuestsFeature/Sources/QuestsFeature/QuestsText.swift:6-65` at `034ccf35`) and the countdown's words
 * (`QuestsProgress.swift:49-62`). English constants for now: S9 moves them to string resources (decision D9). Plural
 * forms follow the iOS String Catalog's English variations.
 */
object QuestsStrings {

    const val EXPIRED = "Expired"
    const val LAST_DAY = "Last day"

    /** "5 days left" (the countdown uses it for 2 and more only). */
    fun daysLeft(days: Int): String = "$days days left"

    /** "Due Summer 8, year 1". */
    fun due(date: FarmDate): String = "Due ${date(date)}"

    fun season(season: Season): String = when (season) {
        Season.SPRING -> "Spring"
        Season.SUMMER -> "Summer"
        Season.FALL -> "Fall"
        Season.WINTER -> "Winter"
    }

    /** "Summer 8, year 1". */
    fun date(date: FarmDate): String = "${season(date.season)} ${date.day}, year ${date.year}"

    /** "Town board", "Qi's board". */
    fun board(board: SpecialOrderBoard): String = when (board) {
        SpecialOrderBoard.TOWN -> "Town board"
        SpecialOrderBoard.QI -> "Qi's board"
    }

    /** "Town special orders", "Qi special orders": a board's list. */
    fun boardList(board: SpecialOrderBoard): String = when (board) {
        SpecialOrderBoard.TOWN -> "Town special orders"
        SpecialOrderBoard.QI -> "Qi special orders"
    }

    /** "1 day", "7 days" (iOS SVG-539: one key with a plural variation). */
    fun duration(days: Int): String = if (days == 1) "1 day" else "$days days"

    /** "1,000g": en-US grouping whatever the device locale, as iOS. */
    fun gold(amount: Int): String = "${NumberFormat.getIntegerInstance(Locale.US).format(amount)}g"

    /** "Wood × 300"; the bare name for one. */
    fun quantity(count: Int, name: String): String = if (count > 1) "$name × $count" else name
}
