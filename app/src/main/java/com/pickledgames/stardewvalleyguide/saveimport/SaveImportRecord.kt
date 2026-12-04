package com.pickledgames.stardewvalleyguide.saveimport

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * ASV-494: what a farm remembers about its last save import (iOS `FarmStorage/SaveImportRecord.swift` at `034ccf35`).
 * Two text rows in the tracker store under [DOMAIN], no new farm column: the save's `player/UniqueMultiplayerID`
 * ([UNIQUE_MULTIPLAYER_ID]) and the import time as ISO-8601 ([LAST_IMPORTED_AT], [timestamp]). The domain is shared
 * (`ProgressScope` table), so both rows are the host's. Written only by the save-import applier (ASV-478), inside the
 * import's transaction; nothing in the app reads it yet (iOS README decision 6).
 *
 * The rows are plain text, not JSON: their bytes are exactly the strings below, as iOS stores them.
 */
class SaveImportRecord(private val store: FarmStore) {

    /** The save's `UniqueMultiplayerID` of farm [farmId]'s last import; null when it was never imported. */
    suspend fun uniqueMultiplayerId(farmId: Long): String? =
            store.slots(farmId, DOMAIN, UNIQUE_MULTIPLAYER_ID).textValue

    /** When farm [farmId] was last imported; null when never (or the text is not ISO-8601 as [timestamp] writes it). */
    suspend fun lastImportedAt(farmId: Long): Instant? =
            store.slots(farmId, DOMAIN, LAST_IMPORTED_AT).textValue?.let(::parseTimestamp)

    companion object {
        /** iOS `TrackerDomain.saveImport`. Raw value persisted: never change it. */
        const val DOMAIN = "saveImport"

        /** iOS `uniqueMultiplayerIdEntryID`. Persisted: never change it. */
        const val UNIQUE_MULTIPLAYER_ID = "uniqueMultiplayerId"

        /** iOS `lastImportedAtEntryID`. Persisted: never change it. */
        const val LAST_IMPORTED_AT = "lastImportedAt"

        /**
         * iOS `ISO8601DateFormatter`'s default (`.withInternetDateTime`): UTC, to the second, `Z` for the zone, e.g.
         * `2023-11-14T22:13:20Z`. `XXX` prints `Z` for a zero offset and reads `Z` or `±hh:mm`, as iOS does.
         */
        private val FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ssXXX")

        /** The text [LAST_IMPORTED_AT] is stored as: [date] in UTC, fractions of a second dropped. */
        fun timestamp(date: Instant): String =
                FORMAT.format(date.truncatedTo(ChronoUnit.SECONDS).atOffset(ZoneOffset.UTC))

        /** [text] read back as [timestamp] writes it; null when it is not that form (fractions included, as iOS). */
        fun parseTimestamp(text: String): Instant? =
                try {
                    OffsetDateTime.parse(text, FORMAT).toInstant()
                } catch (_: DateTimeParseException) {
                    null
                }
    }
}
