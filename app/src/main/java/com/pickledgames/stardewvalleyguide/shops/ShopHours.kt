package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.calendar.seasonOrNull
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import java.util.Locale

// ASV-510: "Open now?" as a pure function of the shop, its closures, the farm's day and an in-game time: iOS
// `ShopHours.swift` (`Packages/ShopsFeature/Sources/ShopsFeature/ShopHours.swift` at `034ccf35`). No clock, no store:
// the screens pass the farm's date and the time picker's value. English word for word (the iOS catalog's English
// values equal its keys).

/** The game clock, HHMM: 600 is 6:00 AM, 1330 is 1:30 PM, 2600 is 2:00 AM the next morning (iOS `ShopTime`). */
object ShopTime {
    /** The time picker's first and last stops and its step: 6:00 AM to 2:00 AM, 30 minutes. */
    const val EARLIEST = 600
    const val LATEST = 2600
    const val STEP_MINUTES = 30

    /** The picker's value when a screen opens (session only: never saved, gate G4). */
    const val DEFAULT_TIME = 900

    /** Every stop of the picker, in order: 600, 630, 700, … 2600 (41 stops). */
    val pickerValues: List<Int> = (minutes(EARLIEST)..minutes(LATEST) step STEP_MINUTES).map(::clock)

    /** "9:00 AM", "12:00 PM", "12:30 AM" (2430), "2:00 AM" (2600). Never a decimal. */
    fun text(time: Int): String {
        val hour24 = (time / 100) % 24
        val minute = time % 100
        val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
        return "$hour12:${String.format(Locale.ROOT, "%02d", minute)} ${if (hour24 < 12) "AM" else "PM"}"
    }

    /** The picker stop [steps] away from [time], kept inside the picker's range (an off-picker time starts at 9:00). */
    fun stepped(time: Int, steps: Int): Int {
        val index = pickerValues.indexOf(time).takeIf { it >= 0 }
            ?: pickerValues.indexOf(DEFAULT_TIME).takeIf { it >= 0 } ?: 0
        return pickerValues[(index + steps).coerceIn(0, pickerValues.size - 1)]
    }

    internal fun minutes(time: Int): Int = (time / 100) * 60 + time % 100
    internal fun clock(minutes: Int): Int = (minutes / 60) * 100 + minutes % 60
}

/**
 * The weekday words (iOS `ShopsCalendar`). The weekday of a day is [FarmWeekday.ofDay] (day 1 of every season is a
 * Monday), the same rule as iOS `ShopsCalendar.weekday(day:)`.
 */
object ShopsCalendar {
    /** "Monday" … "Sunday". */
    fun name(weekday: FarmWeekday): String = weekday.raw.replaceFirstChar { it.uppercaseChar() }
}

/** What a shop is doing at a given day and time (iOS `ShopStatus`). */
data class ShopStatus(
    val kind: Kind,
    /** A weather condition that may still shut it while it reads Open (the Ice Cream Stand in the rain). */
    val caveat: String? = null,
) {
    sealed interface Kind {
        /** Open now, until [closesAt]. */
        data class Open(val closesAt: Int) : Kind

        /** Open today, later: at [time]. */
        data class OpensAt(val time: Int) : Kind

        /** Shut, and why. */
        data class Closed(val reason: Reason) : Kind

        /** The weekly closure applies only in some weather (gate G1): the closure's note, never a computed Closed. */
        data class Weather(val note: String) : Kind
    }

    sealed interface Reason {
        /** A weekly day off. */
        data class DayOff(val weekday: FarmWeekday) : Reason

        /** A festival the town's shops close for: its name. */
        data class Festival(val name: String) : Reason

        /** A dated closure: its note ("Clint's check-up"). */
        data class Dated(val note: String) : Reason

        /** Past closing time. */
        data class AfterHours(val closedAt: Int) : Reason

        /** Outside the seasons it opens in: the closure's note. */
        data class OutOfSeason(val note: String) : Reason

        /** Shut for good (JojaMart once the Community Center is restored): the closure's note. */
        data class ClosedForGood(val note: String) : Reason
    }

    val isOpen: Boolean get() = kind is Kind.Open

    val isClosed: Boolean get() = kind is Kind.Closed

    /** The badge: "Open", "Closed", "Opens at 9:00 AM", "Depends on the weather". */
    val badge: String
        get() = when (kind) {
            is Kind.Open -> tr("Open")
            is Kind.OpensAt -> tr("Opens at %@", ShopTime.text(kind.time))
            is Kind.Closed -> tr("Closed")
            is Kind.Weather -> tr("Depends on the weather")
        }

    /**
     * The whole status in words: "Open until 5:00 PM", "Opens at 9:00 AM", "Closed on Wednesdays",
     * "Closed for the Egg Festival", "Closed: Clint's check-up", "Closed at 5:00 PM",
     * "Depends on the weather: The Saturday closure applies only on dry days.", then ". <caveat>" when there is one.
     */
    val text: String
        get() {
            val main = when (kind) {
                is Kind.Open -> tr("Open until %@", ShopTime.text(kind.closesAt))
                is Kind.OpensAt -> badge
                is Kind.Weather -> "$badge: ${kind.note}"
                is Kind.Closed -> when (val reason = kind.reason) {
                    is Reason.DayOff -> tr("Closed on %@s", ShopsCalendar.name(reason.weekday))
                    is Reason.Festival -> tr("Closed for the %@", reason.name)
                    is Reason.AfterHours -> tr("Closed at %@", ShopTime.text(reason.closedAt))
                    is Reason.Dated -> noted(reason.note)
                    is Reason.OutOfSeason -> noted(reason.note)
                    is Reason.ClosedForGood -> noted(reason.note)
                }
            }
            return if (caveat == null) main else "$main. $caveat"
        }

    private fun noted(note: String): String = if (note.isEmpty()) badge else "$badge: $note"
}

/**
 * "Open now?" (gate G1), built once per screen from the festivals and each shop's open weekdays
 * ([ShopsTables.openWeekdays]: the weekly days off, and the Traveling Cart's visiting days). iOS `ShopHours`.
 */
class ShopHours(
    private val festivals: List<FestivalRow>,
    private val openWeekdays: Map<String, List<FarmWeekday>>,
) {
    /**
     * The shop's status at [time] (HHMM) on [date], a [weekday]. Order: a rule that shuts it for good, a season it does
     * not open in, a dated closure (or an early close), a festival that shuts the town's shops (when its closure row
     * closes for festivals), a weekly day off, then the hours. [closures] are [ShopsTables.closures]; a shop with no
     * row never closes on a date. [ccRestored] switches the [ShopRules] read from the closures' notes. A weekly
     * closure that applies only on dry days returns [ShopStatus.Kind.Weather] with the note, never Closed.
     */
    fun status(
        shop: Shop,
        closures: List<ShopClosure>,
        weekday: FarmWeekday,
        time: Int,
        date: FarmDate,
        ccRestored: Boolean,
    ): ShopStatus {
        val closure = closures.firstOrNull { it.id == shop.id }
        val rule = ShopRules.rule(shop.id)
        if (rule.closedForGoodWhenCCRestored && ccRestored) {
            return ShopStatus(ShopStatus.Kind.Closed(ShopStatus.Reason.ClosedForGood(closure?.note ?: "")))
        }
        if (rule.onlySeason != null && date.season != rule.onlySeason) {
            return ShopStatus(ShopStatus.Kind.Closed(ShopStatus.Reason.OutOfSeason(closure?.note ?: "")))
        }
        var close = shop.close
        val extra = closure?.extraClosures?.firstOrNull { it.season == date.season && it.day == date.day }
        if (extra != null) {
            val early = rule.closesEarly.firstOrNull { it.season == date.season && it.day == date.day }
                ?: return ShopStatus(ShopStatus.Kind.Closed(ShopStatus.Reason.Dated(extra.note)))
            close = minOf(close, early.time)
        }
        if (closure?.closedOnFestivals == true) {
            val festival = festivals.firstOrNull {
                it.shopsClosed && it.seasonOrNull == date.season && date.day in it.days
            }
            if (festival != null) return ShopStatus(ShopStatus.Kind.Closed(ShopStatus.Reason.Festival(festival.name)))
        }
        val daysOff = (FarmWeekday.entries - (openWeekdays[shop.id] ?: FarmWeekday.entries).toSet()).toMutableSet()
        if (rule.dayOffOnlyWhenCCRestored != null && !ccRestored) daysOff.remove(rule.dayOffOnlyWhenCCRestored)
        if (rule.dayOffLiftedWhenCCRestored != null && ccRestored) daysOff.remove(rule.dayOffLiftedWhenCCRestored)
        var weatherNote: String? = null
        val dryDay = rule.dayOffOnlyOnDryDays
        if (dryDay != null && dryDay in daysOff && dryDay == weekday) {
            daysOff.remove(dryDay)
            weatherNote = closure?.note
        }
        if (weekday in daysOff) return ShopStatus(ShopStatus.Kind.Closed(ShopStatus.Reason.DayOff(weekday)))
        rule.weekdayClose[weekday]?.let { close = minOf(close, it) }
        if (time < shop.open) return ShopStatus(ShopStatus.Kind.OpensAt(shop.open))
        if (time >= close) return ShopStatus(ShopStatus.Kind.Closed(ShopStatus.Reason.AfterHours(close)))
        if (weatherNote != null) return ShopStatus(ShopStatus.Kind.Weather(weatherNote))
        return ShopStatus(ShopStatus.Kind.Open(close), caveat = if (rule.rainCaveat) closure?.note else null)
    }
}
