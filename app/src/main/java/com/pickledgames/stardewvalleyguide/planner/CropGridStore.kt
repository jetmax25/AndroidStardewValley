package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.notes.IosJson
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import okio.Buffer
import java.io.IOException

/** One tool on the stored grid. [kind] is [CoverageTool.kind], kept as text: a kind this build does not know is read. */
data class CropGridItem(val kind: String, val x: Int, val y: Int)

/** The stored layout: its size in tiles and what is placed on it. */
data class CropGridRecord(val width: Int, val height: Int, val items: List<CropGridItem>)

/**
 * A farm's layout in the tracker store (iOS `CropGridStore`, `CropGrid.swift` at `034ccf35`): one text under [LAYOUT_ID]
 * in [DOMAIN], a shared domain, in iOS's sorted-keys JSON. Every write is a text, so none is a check-off.
 *
 * No lock: the value is written whole, by one writer ([FarmLayoutModel]).
 */
class CropGridStore(private val store: FarmStore) {

    /** Farm [farmId]'s layout; null when none is stored or the text does not decode. Reading never writes. */
    suspend fun load(farmId: Long): CropGridRecord? = store.slots(farmId, DOMAIN, LAYOUT_ID).textValue?.let(::decode)

    /** Stores [record] as farm [farmId]'s layout, replacing the last one. */
    suspend fun save(farmId: Long, record: CropGridRecord) {
        store.setText(farmId, DOMAIN, LAYOUT_ID, encode(record))
    }

    /** Drops farm [farmId]'s layout. */
    suspend fun clear(farmId: Long) {
        store.setText(farmId, DOMAIN, LAYOUT_ID, null)
    }

    companion object {
        /** Persisted: never change it. */
        const val DOMAIN = "cropGrid"

        /** The one text id of the domain. Persisted: never change it. */
        const val LAYOUT_ID = "layout"

        /** The bytes iOS's `JSONEncoder` writes with sorted keys. */
        fun encode(record: CropGridRecord): String {
            val items = record.items.joinToString(",") {
                """{"kind":${IosJson.quote(it.kind)},"x":${it.x},"y":${it.y}}"""
            }
            return """{"height":${record.height},"items":[$items],"width":${record.width}}"""
        }

        /** As iOS's `JSONDecoder`: every key required, integers as numbers, unknown keys ignored; else null. */
        fun decode(json: String): CropGridRecord? = try {
            JsonReader.of(Buffer().writeUtf8(json)).use { reader ->
                var width: Int? = null
                var height: Int? = null
                var items: List<CropGridItem>? = null
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "width" -> width = reader.number()
                        "height" -> height = reader.number()
                        "items" -> items = reader.items()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                if (reader.peek() != JsonReader.Token.END_DOCUMENT) return null
                CropGridRecord(width ?: return null, height ?: return null, items ?: return null)
            }
        } catch (_: IOException) {
            null
        } catch (_: JsonDataException) {
            null
        } catch (_: NumberFormatException) {
            null
        }

        private fun JsonReader.items(): List<CropGridItem> {
            val items = mutableListOf<CropGridItem>()
            beginArray()
            while (hasNext()) {
                var kind: String? = null
                var x: Int? = null
                var y: Int? = null
                beginObject()
                while (hasNext()) {
                    when (nextName()) {
                        "kind" -> {
                            if (peek() != JsonReader.Token.STRING) throw JsonDataException("kind is not a string")
                            kind = nextString()
                        }
                        "x" -> x = number()
                        "y" -> y = number()
                        else -> skipValue()
                    }
                }
                endObject()
                items += CropGridItem(
                    kind ?: throw JsonDataException("no kind"),
                    x ?: throw JsonDataException("no x"),
                    y ?: throw JsonDataException("no y"),
                )
            }
            endArray()
            return items
        }

        /** An integer written as a number: Moshi's `nextInt` alone would take `"15"` too. */
        private fun JsonReader.number(): Int {
            if (peek() != JsonReader.Token.NUMBER) throw JsonDataException("not a number")
            return nextInt()
        }
    }
}
