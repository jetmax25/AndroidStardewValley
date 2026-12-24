package com.pickledgames.stardewvalleyguide.utils

import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** The date strings the stores share with iOS (Swift's `.iso8601` strategy). The stored bytes are persisted. */
object Iso8601 {
    /** Swift reads `yyyy-MM-ddTHH:mm:ss` and a `Z` or `±hh:mm` offset; no fraction. */
    private val PATTERN = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(Z|[+-]\d{2}:\d{2})""")

    /** [instant] as Swift writes it, `2027-01-15T08:00:00Z`: UTC, whole seconds (a fraction is dropped). */
    fun format(instant: Instant): String = DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochSecond(instant.epochSecond))

    /** [text] as an instant, or null when Swift would not read it or it is no real date. */
    fun parse(text: String): Instant? {
        if (!PATTERN.matches(text)) return null
        return try {
            OffsetDateTime.parse(text).toInstant()
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
