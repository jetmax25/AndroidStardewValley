package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
import java.text.NumberFormat
import java.util.Locale

/**
 * The app's words for the quests data, never a raw enum value on screen: iOS `QuestsText`
 * (`Packages/QuestsFeature/Sources/QuestsFeature/QuestsText.swift:6-65` at `034ccf35`) and the countdown's words
 * (`QuestsProgress.swift:49-62`). English constants for now: S9 moves them to string resources (decision D9). Plural
 * forms follow the iOS String Catalog's English variations.
 */
object QuestsStrings {

    val EXPIRED: String get() = tr("Expired")
    val LAST_DAY: String get() = tr("Last day")

    /** "5 days left" (the countdown uses it for 2 and more only). */
    fun daysLeft(days: Int): String = trn(days, "%@ day left", "%@ days left")

    /** "Due Summer 8, year 1". */
    fun due(date: FarmDate): String = tr("Due %@", date(date))

    fun season(season: Season): String = when (season) {
        Season.SPRING -> tr("Spring")
        Season.SUMMER -> tr("Summer")
        Season.FALL -> tr("Fall")
        Season.WINTER -> tr("Winter")
    }

    /** "Summer 8, year 1". */
    fun date(date: FarmDate): String = tr("%@ %@, year %@", season(date.season), date.day, date.year)

    /** "Town board", "Qi's board". */
    fun board(board: SpecialOrderBoard): String = when (board) {
        SpecialOrderBoard.TOWN -> tr("Town board")
        SpecialOrderBoard.QI -> tr("Qi's board")
    }

    /** "Town special orders", "Qi special orders": a board's list. */
    fun boardList(board: SpecialOrderBoard): String = when (board) {
        SpecialOrderBoard.TOWN -> tr("Town special orders")
        SpecialOrderBoard.QI -> tr("Qi special orders")
    }

    /** "1 day", "7 days" (iOS SVG-539: one key with a plural variation). */
    fun duration(days: Int): String = trn(days, "%lld day", "%lld days")

    /** "1,000g": en-US grouping whatever the device locale, as iOS. */
    fun gold(amount: Int): String = "${NumberFormat.getIntegerInstance(Locale.US).format(amount)}g"

    /** "Wood × 300"; the bare name for one. */
    fun quantity(count: Int, name: String): String = if (count > 1) "$name × $count" else name
}
