package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import java.util.Locale

// ASV-502: iOS `FestivalText.swift` at `034ccf35` (`Packages/CalendarFeature/Sources/CalendarFeature/`): the words the
// festival screens show and the date arithmetic behind "in N days". English word for word (the iOS catalog's English
// values equal its keys); no raw value reaches the screen.

/** When a festival next happens, seen from the farm's date (iOS `FestivalOccurrence`, `FestivalText.swift:9-40`). */
data class FestivalOccurrence(
    /** Days from the farm's day to the festival's first day: 0 while it runs (any of its days). */
    val daysUntil: Int,
    /** The farm year of that occurrence: this year, or the next once this year's has ended. */
    val year: Int,
    /** This year's festival has ended (its last day is before the farm's day). */
    val isPastThisYear: Boolean,
) {
    companion object {
        /** Seasons are 28 days, so a year is 112. */
        const val DAYS_PER_YEAR: Int = CalendarEngine.DAYS_PER_SEASON * 4

        fun of(festival: FestivalRow, today: FarmContext): FestivalOccurrence {
            val season = festival.seasonOrNull
            val now = index(today.season, today.day)
            val first = index(season, festival.days.firstOrNull() ?: 1)
            val last = index(season, festival.days.lastOrNull() ?: festival.days.firstOrNull() ?: 1)
            val isPast = last < now
            return when {
                now in first..last -> FestivalOccurrence(0, today.year, isPast)
                first > now -> FestivalOccurrence(first - now, today.year, isPast)
                else -> FestivalOccurrence(DAYS_PER_YEAR - now + first, today.year + 1, isPast)
            }
        }

        /** The day of the year, 0-based; an unknown season counts as spring (iOS `?? 0`). */
        fun index(season: Season?, day: Int): Int =
            (season?.ordinal ?: 0) * CalendarEngine.DAYS_PER_SEASON + day - 1
    }
}

/** iOS `FestivalText` (`FestivalText.swift:42-96`). */
object FestivalText {
    /** "Summer 11"; a festival of several days "Spring 15–17" (an en dash). */
    fun dates(festival: FestivalRow): String {
        val season = festival.seasonOrNull?.let(CalendarText::season) ?: festival.season
        val first = festival.days.firstOrNull() ?: return season
        val last = festival.days.last()
        return if (last != first) "$season $first–$last" else "$season $first"
    }

    /** "Today", "Tomorrow", "in 5 days"; "Next year, in 98 days" once this year's has passed. */
    fun countdown(occurrence: FestivalOccurrence, todayYear: Int): String {
        val days = when (occurrence.daysUntil) {
            0 -> trc("CalendarFeature", "Today")
            1 -> tr("Tomorrow")
            else -> tr("in %@ days", occurrence.daysUntil)
        }
        if (occurrence.year <= todayYear) return days
        val lowered = days.take(1).lowercase(Locale.ROOT) + days.drop(1)
        return tr("Next year, %@", lowered)
    }

    /** `"09:00"` → "9am", `"23:50"` → "11:50pm", `"00:00"` → "midnight", `"12:00"` → "noon". */
    fun clock(hhmm: String): String {
        // Swift `split(separator:)` drops empty parts and `compactMap { Int($0) }` drops what is not a number.
        val parts = hhmm.split(':').filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
        if (parts.size != 2) return hhmm
        val (hour, minute) = parts
        if (minute == 0 && hour == 0) return "midnight"
        if (minute == 0 && hour == 12) return "noon"
        val twelve = if (hour % 12 == 0) 12 else hour % 12
        val suffix = if (hour < 12) "am" else "pm"
        // iOS `String(format: "%d:%02d%@", …)`: the minutes as two digits.
        return if (minute == 0) "$twelve$suffix" else String.format(Locale.ROOT, "%d:%02d%s", twelve, minute, suffix)
    }

    /**
     * "9am–2pm"; an end before the start is after midnight: "10am–2am (next day)". The two `"HH:MM"` strings are
     * compared as strings, as iOS does ([FestivalRow.endTime]); an end of `"00:00"` is midnight, never the next day.
     */
    fun hours(festival: FestivalRow): String {
        val range = "${clock(festival.startTime)}–${clock(festival.endTime)}"
        val endsNextDay = festival.endTime < festival.startTime && festival.endTime != "00:00"
        return if (endsNextDay) tr("%@ (next day)", range) else range
    }

    /** A bring entry's heading (iOS `purpose(_:)`). */
    fun purposeHeading(purpose: FestivalBringPurpose): String = when (purpose) {
        FestivalBringPurpose.EGG_HUNT -> tr("For the egg hunt")
        FestivalBringPurpose.LUAU_SOUP -> tr("For the potluck soup")
        FestivalBringPurpose.GRANGE_DISPLAY -> tr("For the Grange display")
        FestivalBringPurpose.OTHER -> tr("Before you go")
    }

    /** "Calico Eggs" from "Calico Egg"; a name ending in "s" stays. */
    fun plural(name: String): String = if (name.endsWith("s")) name else name + "s"
}
