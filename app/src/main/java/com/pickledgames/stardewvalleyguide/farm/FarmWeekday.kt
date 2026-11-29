package com.pickledgames.stardewvalleyguide.farm

/**
 * A day of the week: the one weekday type for the app. It ports both iOS enums at `034ccf35`, which share this order:
 * `GDWeekday` (`Packages/GuideData/Sources/GuideData/GDCalendar.swift:9`, raw strings as the content tables spell
 * them, e.g. `Schedules.json` `condition.weekdays`) and `FarmStorage.FarmWeekday`
 * (`Packages/FarmStorage/Sources/FarmStorage/FarmContext.swift:8`, raw value = [ordinal]).
 *
 * Day 1 of every season is a Monday, so day `d` (1…28) is `entries[(d - 1) % 7]` ([ofDay]).
 * [raw] is the content tables' spelling: never change it.
 */
enum class FarmWeekday(val raw: String) {
    MONDAY("monday"),
    TUESDAY("tuesday"),
    WEDNESDAY("wednesday"),
    THURSDAY("thursday"),
    FRIDAY("friday"),
    SATURDAY("saturday"),
    SUNDAY("sunday");

    companion object {
        /** As iOS `GDWeekday(rawValue:)`: null for a spelling the tables do not use. */
        fun fromRaw(raw: String): FarmWeekday? = entries.firstOrNull { it.raw == raw }

        /** The weekday of day [day] (1…28) of any season: `(day - 1) % 7`. */
        fun ofDay(day: Int): FarmWeekday {
            require(day >= 1) { "day of month starts at 1, got $day" }
            return entries[(day - 1) % 7]
        }
    }
}
