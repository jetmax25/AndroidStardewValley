package com.pickledgames.stardewvalleyguide.feedback

import com.pickledgames.stardewvalleyguide.database.LegacyUnmappedEntry
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.models.Farm
import com.squareup.moshi.JsonWriter
import okio.Buffer
import okio.DeflaterSink
import okio.buffer
import java.util.zip.Deflater

/**
 * A copy of what the player has saved, for a feedback submission (ASV-711, iOS SVG-567): every farm with its settings
 * and progress, never the guide content the app ships. The field names are the iPhone export's, so one reader serves
 * both. Reading it back into the app is not supported.
 *
 * [isUnsaved]: the saved database could not be opened (ASV-700), so these are the farms of the throwaway one.
 */
data class FarmDataExport(val currentFarmId: Long?, val farms: List<FarmRecord>, val isUnsaved: Boolean = false) {

    /**
     * One farm: its row, every tracker row (progress, co-op players, notes, to-dos, the last import) and every old
     * checklist id that maps to nothing.
     */
    data class FarmRecord(val farm: Farm, val entries: List<TrackerProgressEntry>, val legacy: List<LegacyUnmappedEntry>)

    /**
     * Compact JSON as raw DEFLATE (no header), within [limit] bytes. Over it, farms other than the current one are left
     * out, last first, and listed. Null when the current farm alone is over it.
     */
    fun compressed(limit: Int = LIMIT): ByteArray? {
        val kept = farms.toMutableList()
        val omitted = mutableListOf<Long>()
        while (true) {
            val bytes = compress(kept, omitted)
            if (bytes.size <= limit) return bytes
            val last = kept.indexOfLast { it.farm.id != currentFarmId }
            if (last < 0) return null
            omitted += kept.removeAt(last).farm.id
        }
    }

    private fun compress(farms: List<FarmRecord>, omitted: List<Long>): ByteArray {
        val out = Buffer()
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        try {
            JsonWriter.of(DeflaterSink(out, deflater).buffer()).use { json ->
                json.beginObject()
                json.name("version").value(VERSION)
                json.name("currentFarmID").value(currentFarmId?.toString().orEmpty())
                if (isUnsaved) json.name("isUnsaved").value(true)
                json.name("omittedFarmIDs").strings(omitted.map(Long::toString))
                json.name("farms").beginArray()
                farms.forEach { json.farm(it) }
                json.endArray().endObject()
            }
        } finally {
            deflater.end()
        }
        return out.readByteArray()
    }

    private fun JsonWriter.farm(record: FarmRecord) {
        val farm = record.farm
        beginObject()
        name("id").value(farm.id.toString())
        name("name").value(farm.name)
        name("context").beginObject()
        name("day").value(farm.day)
        name("season").value(farm.season)
        name("year").value(farm.year)
        name("farmType").value(farm.farmType.type)
        name("route").value(farm.route)
        name("remixedBundles").value(farm.remixedBundles)
        name("gingerIslandUnlocked").value(farm.gingerIslandUnlocked)
        name("playerCount").value(farm.playerCount)
        name("enabledPacks").strings(farm.enabledPacks)
        endObject()
        name("entries").beginArray()
        for (entry in record.entries) {
            beginObject()
            name("domain").value(entry.domain)
            name("id").value(entry.entityId)
            if (entry.playerId.isNotEmpty()) name("playerID").value(entry.playerId)
            name("completed").value(entry.completed)
            entry.intValue?.let { name("value").value(it) }
            entry.textValue?.let { name("text").value(it) }
            endObject()
        }
        endArray()
        if (record.legacy.isNotEmpty()) {
            name("legacy").beginArray()
            for (entry in record.legacy) {
                beginObject().name("column").value(entry.v4Column).name("id").value(entry.v4Id).endObject()
            }
            endArray()
        }
        endObject()
    }

    private fun JsonWriter.strings(values: List<String>) {
        beginArray()
        values.forEach { value(it) }
        endArray()
    }

    companion object {
        /** Raised when a field changes meaning. */
        const val VERSION = 1

        /** The most `firebase/firestore.rules` accepts. */
        const val LIMIT = 700_000
    }
}
