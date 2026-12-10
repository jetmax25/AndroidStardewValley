package com.pickledgames.stardewvalleyguide.calendar

/**
 * Which entry kinds the calendar shows: one toggle per [CalendarEntryKind], all on by default. A port of iOS
 * `CalendarFilters` at `034ccf35` (`Packages/CalendarFeature/Sources/CalendarFeature/CalendarFilters.swift`).
 *
 * A plain value kept device-wide in the `calendar` list's `ListDisplayOptions.extras`; there is no tracker domain.
 *
 * Extras encoding: key `filter.<kind.raw>`, value `"off"` for a hidden kind. A shown kind has no key, so an empty map
 * (a list never filtered) means everything on, and a kind added later starts on. Any other value reads as on. The keys
 * and the `"off"` value are iOS's persisted bytes: never change them.
 */
data class CalendarFilters(
    /** The kinds the calendar hides. */
    val hidden: Set<CalendarEntryKind> = emptySet(),
) {
    fun isEnabled(kind: CalendarEntryKind): Boolean = kind !in hidden

    /** This filter set with [kind] shown ([enabled]) or hidden (iOS `setEnabled(_:for:)`). */
    fun withEnabled(kind: CalendarEntryKind, enabled: Boolean): CalendarFilters =
        CalendarFilters(if (enabled) hidden - kind else hidden + kind)

    /** The `filter.<kind>` keys alone: one `"off"` entry per hidden kind. */
    val extras: Map<String, String> get() = encodedInto(emptyMap())

    /**
     * [extras] with this filter set written in: a hidden kind's key set to `"off"`, a shown kind's key removed, every
     * key that is not a `filter.<kind>` key kept as it was.
     */
    fun encodedInto(extras: Map<String, String>): Map<String, String> {
        val result = LinkedHashMap(extras)
        for (kind in CalendarEntryKind.entries) {
            if (isEnabled(kind)) result.remove(key(kind)) else result[key(kind)] = OFF_VALUE
        }
        return result
    }

    /** [day] with the hidden kinds' entries removed; the day itself when nothing is hidden. */
    fun apply(day: CalendarDay): CalendarDay {
        if (hidden.isEmpty()) return day
        return day.copy(entries = day.entries.filter { isEnabled(it.kind) })
    }

    companion object {
        const val KEY_PREFIX = "filter."
        const val OFF_VALUE = "off"

        /** The extras key of [kind]'s toggle: `filter.<kind.raw>`. */
        fun key(kind: CalendarEntryKind): String = KEY_PREFIX + kind.raw

        /** Reads the `filter.<kind>` keys of [extras], ignoring every other key (iOS `init(extras:)`). */
        fun fromExtras(extras: Map<String, String>): CalendarFilters =
            CalendarFilters(CalendarEntryKind.entries.filter { extras[key(it)] == OFF_VALUE }.toSet())
    }
}
