package com.pickledgames.stardewvalleyguide.villagers.schedule

/**
 * Game time in the 12-hour in-game form, "h:mm a" (gate G3): `1330` → "1:30 PM", `2400` → "12:00 AM",
 * `2530` → "1:30 AM". iOS `ScheduleTime` (`ScheduleResolver.swift` at `034ccf35`). Built from the digits, not a
 * locale formatter, so it never changes with the device's locale.
 *
 * Public API: ASV-125 ("Where is everyone") reads [display]. Keep it stable.
 */
object ScheduleTime {
    fun display(time: Int): String {
        val hour = (time / 100) % 24
        val minute = time % 100
        val hour12 = if (hour % 12 == 0) 12 else hour % 12
        val suffix = if (hour < 12) "AM" else "PM"
        return "$hour12:${if (minute < 10) "0" else ""}$minute $suffix"
    }
}
