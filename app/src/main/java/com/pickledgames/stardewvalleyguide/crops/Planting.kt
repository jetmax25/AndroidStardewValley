package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.notes.IosJson
import com.pickledgames.stardewvalleyguide.notes.IosJsonObject
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import okio.Buffer
import java.io.IOException
import java.util.UUID

/** The crops tracker domains. Raw values persisted in `tracker_progress.domain`: never change one. */
object CropsDomains {
    /**
     * My plantings (iOS `TrackerDomain.plantings`, `Planting.swift` at `034ccf35`): the [PlantingsStore.INDEX_ID] text,
     * then one text per planting under its UUID holding a [Planting] as JSON; a planting's completion flag is
     * "Harvested". Shared ([com.pickledgames.stardewvalleyguide.farm.ProgressScope]).
     */
    const val PLANTINGS = "plantings"
}

/**
 * One planting a player recorded from the calculator: iOS `Planting` at `034ccf35`
 * (`Packages/CropsFeature/Sources/CropsFeature/Planting.swift`). Stored as JSON ([encode]); every key is persisted.
 *
 * @property id a UUID string, upper case for a new one ([newId]); the planting's entity id in the store.
 * @property cropItemId the crop row's item id as the content has it.
 * @property location [FarmLocation.raw]: `outdoor`, `greenhouse` or `island`, kept as stored.
 * @property quantity how many were planted; null when not said.
 */
data class Planting(
        val id: String,
        val cropItemId: String,
        val plantedOn: PlantedOn,
        val modifiers: Modifiers,
        val location: String,
        val quantity: Int?,
) {
    /** The planting date as stored. [season] is [Season.raw]. */
    data class PlantedOn(val day: Int, val season: String, val year: Int) {
        constructor(date: FarmDate) : this(date.day, date.season.raw, date.year)

        /**
         * The date; null when the stored values are out of range or the season is unknown (iOS `GDSeason(rawValue:)`:
         * an unknown name is no season, never `Season.fromRaw`'s spring fallback).
         */
        val date: FarmDate?
            get() {
                val season = Season.entries.firstOrNull { it.raw == season } ?: return null
                if (day !in 1..FarmDate.DAYS_PER_SEASON || year < 1) return null
                return FarmDate(day = day, season = season, year = year)
            }
    }

    /** What speeds the planting up. [fertilizerId] is the `GrowthModifiers.json` row id, null for none. */
    data class Modifiers(val fertilizerId: String?, val agriculturist: Boolean, val paddyNearWater: Boolean)

    /** iOS `farmLocation`: an unknown stored value reads as outdoors. */
    val farmLocation: FarmLocation
        get() = FarmLocation.fromRaw(location) ?: FarmLocation.OUTDOOR

    /**
     * The stored text, in iOS's bytes (LANES rule 10): Swift's `JSONEncoder` with `.sortedKeys`, keys sorted at every
     * level, a null [Modifiers.fertilizerId] or [quantity] left out, strings escaped by [IosJson.quote]. Each level is
     * one [IosJsonObject.write], so the key order is that helper's (iOS: one encoder, ASV-542).
     */
    fun encode(): String = IosJsonObject.write(
            listOfNotNull(
                    "cropItemId" to IosJson.quote(cropItemId),
                    "id" to IosJson.quote(id),
                    "location" to IosJson.quote(location),
                    "modifiers" to IosJsonObject.write(
                            listOfNotNull(
                                    "agriculturist" to modifiers.agriculturist.toString(),
                                    modifiers.fertilizerId?.let { "fertilizerId" to IosJson.quote(it) },
                                    "paddyNearWater" to modifiers.paddyNearWater.toString(),
                            )
                    ),
                    "plantedOn" to IosJsonObject.write(
                            listOf(
                                    "day" to plantedOn.day.toString(),
                                    "season" to IosJson.quote(plantedOn.season),
                                    "year" to plantedOn.year.toString(),
                            )
                    ),
                    quantity?.let { "quantity" to it.toString() },
            )
    )

    companion object {
        /** A new planting id, as iOS `UUID().uuidString` (upper case). */
        fun newId(): String = UUID.randomUUID().toString().uppercase()

        /**
         * [text] as a planting, as iOS's `JSONDecoder` reads it: every key but `fertilizerId` and `quantity` required
         * with its JSON type (a quoted number is not an int, a 0 is not a bool), unknown keys ignored; null for
         * anything else.
         */
        fun decode(text: String): Planting? = try {
            JsonReader.of(Buffer().writeUtf8(text)).use { reader ->
                readPlanting(reader)?.takeIf { reader.peek() == JsonReader.Token.END_DOCUMENT }
            }
        } catch (_: IOException) {
            null
        } catch (_: JsonDataException) {
            null
        }

        private fun readPlanting(reader: JsonReader): Planting? {
            var id: String? = null
            var cropItemId: String? = null
            var location: String? = null
            var plantedOn: PlantedOn? = null
            var modifiers: Modifiers? = null
            var quantity: Int? = null
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "id" -> id = string(reader) ?: return null
                    "cropItemId" -> cropItemId = string(reader) ?: return null
                    "location" -> location = string(reader) ?: return null
                    "plantedOn" -> plantedOn = readPlantedOn(reader) ?: return null
                    "modifiers" -> modifiers = readModifiers(reader) ?: return null
                    "quantity" -> quantity = if (reader.peek() == JsonReader.Token.NULL) reader.nextNull() else int(reader) ?: return null
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            return Planting(
                    id = id ?: return null,
                    cropItemId = cropItemId ?: return null,
                    plantedOn = plantedOn ?: return null,
                    modifiers = modifiers ?: return null,
                    location = location ?: return null,
                    quantity = quantity,
            )
        }

        private fun readPlantedOn(reader: JsonReader): PlantedOn? {
            var day: Int? = null
            var season: String? = null
            var year: Int? = null
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "day" -> day = int(reader) ?: return null
                    "season" -> season = string(reader) ?: return null
                    "year" -> year = int(reader) ?: return null
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            return PlantedOn(day ?: return null, season ?: return null, year ?: return null)
        }

        private fun readModifiers(reader: JsonReader): Modifiers? {
            var fertilizerId: String? = null
            var agriculturist: Boolean? = null
            var paddyNearWater: Boolean? = null
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "fertilizerId" -> fertilizerId =
                            if (reader.peek() == JsonReader.Token.NULL) reader.nextNull() else string(reader) ?: return null
                    "agriculturist" -> agriculturist = bool(reader) ?: return null
                    "paddyNearWater" -> paddyNearWater = bool(reader) ?: return null
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            return Modifiers(fertilizerId, agriculturist ?: return null, paddyNearWater ?: return null)
        }

        // Moshi reads a number as a string and a quoted number as an int; Swift's `Codable` does neither.
        private fun string(reader: JsonReader): String? =
                if (reader.peek() == JsonReader.Token.STRING) reader.nextString() else null

        private fun int(reader: JsonReader): Int? =
                if (reader.peek() == JsonReader.Token.NUMBER) reader.nextInt() else null

        private fun bool(reader: JsonReader): Boolean? =
                if (reader.peek() == JsonReader.Token.BOOLEAN) reader.nextBoolean() else null
    }
}
